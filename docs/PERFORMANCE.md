# PERFORMANCE.md: tối ưu XOYO Launcher

Trạng thái: **chưa có số đo trên máy thật.** Mọi chỉ số về thời gian khởi động, RAM, CPU, frame và rò rỉ bộ nhớ đều ghi `NOT TESTED`. Không có số nào được ước lượng hay suy ra.

Nhánh: `work/download-tai-nguyen` (PR #2). Commit gốc: `03ed29e`.

---

## 1. Gỡ bỏ Rust Edition và Starling (đã làm)

Đã xóa toàn bộ thành phần Starling và Rust Edition. Java Edition không đổi.

| Thành phần | Nội dung đã xóa |
|---|---|
| Engine | `StarlingEngine/` (8289 file, khoảng 135 MB trên đĩa) |
| Kotlin | `ui/…/rust/` (7 file: RustEdition, RustEditionDialog, RustEditionDownloadCard, RustInput, RustControlOverlay, RustInstaller, RustInstallDialog) |
| Java | `io/github/juanluci/starling/` (11 file) |
| Tài nguyên | `src/main/rust-res/`; 33 khóa `rust_*` trong `values/` và `values-vi/` |
| Script | `.github/scripts/make_starling_assets.py` |
| Manifest | 5 khai báo: GameActivity, LauncherActivity, DiagnosticsActivity, WorkService, UpdateProvider |
| Gradle | `res.srcDirs("src/main/rust-res")` trong `build.gradle.kts` |
| ProGuard | 1 luật giữ lớp Starling |
| Cài đặt | khóa `launcherHomeEdition` (`LauncherSettings.kt`, bảng 3.3 của SPEC) |
| CI | job `starling-native`, job `starling-kit`, bước tải và sao chép artifact Starling, các kiểm tra APK chỉ dành cho Starling. Cài NDK 28.2 và Rust 1.99.1 cũng bỏ. |
| Giao diện | Chip Rust và mục cài Rust trên thẻ trang chủ; nút Rust trên trang chọn phiên bản. Trang chủ và trang chọn phiên bản khôi phục về trạng thái trước Rust Edition (lấy từ commit `8c7bfea^`, không có thay đổi không liên quan Rust nào sau commit đó trên file trang chủ). Trang chọn phiên bản giữ thay đổi lưới của `8e953d3`. |
| Giấy phép | Mục "Starling (Rust Edition)" trong `NOTICE.md` |

**Giữ lại có chủ đích:** `PetLib/` là module Rust cho animation model skin ở sảnh. Đây là tính năng đã được yêu cầu ở vòng trước, và không thuộc Starling hay Rust Edition. Nếu muốn gỡ luôn, cần duyệt riêng. Hiện CI vẫn cài Rust và cargo-ndk 25.2 cho PetLib.

Kiểm tra sau khi gỡ (grep trên toàn repo, không tính `SPEC.md`):
- `starling`, `rust-res`, `juanluci`, `RustEdition`, `launcherHomeEdition`: 0 kết quả.
- `SPEC.md` còn tham chiếu trong lịch sử §7 và ghi chú §2.5. Đây là chủ đích.

---

## 2. Kiểm tra mã để tìm điểm nóng

Đã đọc mã, không chạy profiler.

| Hạng mục | Kết quả | Quyết định |
|---|---|---|
| `listFiles()` trong composable | 7 màn hình (`OpenFolder`, `ContentCenterScreen`, `FileSelectorScreen`, `VersionExportScreen`, `ResourcePackManageScreen`, `SavesManagerScreen`, `ShadersManagerScreen`). Mọi chỗ đều nằm trong `LaunchedEffect` hoặc `withContext(Dispatchers.IO)`. | Không đổi. I/O đã ở luồng nền. |
| `runBlocking` | 1 chỗ: `OfflineYggdrasilServer.getPort()`, gọi từ đường khởi chạy game (`GameLauncher`, `LaunchArgs`), không phải luồng UI. | Không đổi. |
| Khởi tạo `Application.onCreate` | Đồng bộ: `MMKV.initialize`, `loadAllSettings`, `initializeData`, `Fishnet.init`, `Logger.initialize`. Có thứ tự phụ thuộc giữa các bước. | Chưa đổi. Cần trace trên máy để biết bước nào đáng dời. |
| JNA trong assets | 7 phiên bản `runtimes/jna/5.13.0`…`5.19.1`, mỗi phiên bản khoảng 550–572 KB. Build chỉ lọc theo ABI, không lọc theo phiên bản. `UnpackJnaTask` giải nén cả 7. | Chưa đổi. Chưa biết phiên bản Minecraft nào cần bản JNA nào. Bỏ bớt có thể làm hỏng bản cũ hoặc mới. |
| `Regex(` | 47 chỗ compile trong hàm | Chưa đổi. Lợi ích nhỏ, cần đo trước khi sửa hàng loạt. |

Đây là các điểm nóng tiềm năng. Không có điểm nào được xác nhận là nút thắt bằng số liệu.

---

## 3. Phương pháp đo (sẽ dùng khi có máy thật)

- Thiết bị: ghi model, Android version, RAM, và tình trạng pin/nhiệt. Dùng cùng một thiết bị cho cả baseline và sau tối ưu.
- Bản đo: cùng commit gốc (`03ed29e`) và cùng commit sau tối ưu, cùng loại APK debug arm64.
- Dữ liệu: cùng một thư mục game và cùng số phiên bản đã cài.
- Khởi động lạnh và ấm: đo tách riêng. Lặp ít nhất 5 lần mỗi kịch bản, lấy trung vị.
- Công cụ: Android Profiler, Perfetto, Macrobenchmark cho khởi động và scroll; `dumpsys meminfo` cho RAM; `dumpsys gfxinfo` cho frame.
- Lặp mở và đóng app ít nhất 20 chu kỳ để tìm rò rỉ bộ nhớ.

---

## 4. Bảng so sánh

Mục tiêu lấy từ yêu cầu. Cột "Kết quả" chỉ điền khi có số đo.

| Chỉ số | Mục tiêu | Baseline | Sau tối ưu | Kết quả |
|---|---|---|---|---|
| Khởi động lạnh | giảm 25% | NOT TESTED | NOT TESTED | NOT TESTED |
| Khởi động ấm | giảm 30% | NOT TESTED | NOT TESTED | NOT TESTED |
| RAM khi rảnh | giảm 20% | NOT TESTED | NOT TESTED | NOT TESTED |
| RAM đỉnh | giảm 15% | NOT TESTED | NOT TESTED | NOT TESTED |
| CPU khi rảnh | giảm 30% | NOT TESTED | NOT TESTED | NOT TESTED |
| Frame ≤ 16,7 ms | ≥ 90% | NOT TESTED | NOT TESTED | NOT TESTED |
| Dung lượng APK | giảm 10% nếu có thể | 267M (run `46658840338`, `03ed29e`) | 212M (run `47213440160`, `bce0efb`) | **-20,6%** (đo bằng `ls -lh`, APK debug arm64) |
| I/O đĩa không cần thiết | giảm 25% | NOT TESTED | NOT TESTED | NOT TESTED |
| Rò rỉ bộ nhớ | 0 lần lặp lại được | NOT TESTED | NOT TESTED | NOT TESTED |

---

## 5. Kích thước APK

Đo từ log bước "Thống kê APK" của CI, cùng cấu hình `-Darch=arm64`, APK debug arm64.

| Lần đo | Run | Commit | Kích thước |
|---|---|---|---|
| Baseline (có Starling) | `46658840338` | `03ed29e` | 267M |
| Sau khi gỡ Starling | `47213440160` (attempt 2) | `bce0efb` | 212M |

Mức giảm 20,6% đến từ việc gỡ Starling (`libhorizon_android.so`, dex của Starling, assets kit). Đây không phải tối ưu runtime. Đo bằng `ls -lh` nên độ chính xác khoảng 1 MB.

Lần chạy đầu của `bce0efb` thất bại do không tải được plugin Gradle `foojay-resolver` (lỗi mạng của runner, không liên quan thay đổi). Chạy lại job một lần thì xanh. Settings không đổi.

## 6. Điểm nghẽn còn lại

1. Chưa có profile thật. Đây là việc đầu tiên khi có máy.
2. Khởi tạo đồng bộ trong `ZLApplication.onCreate`. Cần trace để biết bước nào chặn lâu.
3. JNA: 7 phiên bản được giải nén và đóng gói. Có thể giảm dung lượng và thời gian giải nén nếu ánh xạ được phiên bản Minecraft sang phiên bản JNA.
4. `Regex(` 47 chỗ compile trong hàm. Chỉ đáng sửa nếu profile cho thấy chúng nóng.
5. Hiệu năng khi chạy game (FPS, khựng hình) không thuộc phạm vi đo của tài liệu này. Đã có thay đổi GC và mesa ở commit `7b1307c`, chưa đo.

---

## 7. Đợt tối ưu sâu, 2026-12-07 (đọc mã, chưa đo)

Vẫn **NOT TESTED** cho mọi chỉ số thời gian, RAM, CPU, frame. Không máy thật, không profiler, Gradle không chạy được trong môi trường này nên chưa biên dịch. Mọi thay đổi dưới đây chờ CI xanh.

### 7.1 Thay đổi đã làm

| File | Thay đổi | Lý do (từ mã, chưa đo) |
|---|---|---|
| `game/performance/DeviceStats.kt` | Hoist `Regex("\\s+")` thành hằng `WHITESPACE` (dùng trong `parseCpuLine` và `readGpuBusyTotals`). | Hai hàm này chạy mỗi giây khi lớp phủ hiệu năng bật, mỗi lần compile lại regex. |
| `game/performance/DeviceStats.kt` | `readThermalCelsius` nhớ danh sách thermal zone theo từ khóa (`thermalZonesOf`, `ConcurrentHashMap`). Trước đây mỗi giây quét `/sys/class/thermal` và đọc `type` của mọi zone, hai lần (cpu và gpu). Giờ chỉ đọc `temp` của zone đã khớp. | Loại cảm biến không đổi khi máy chạy. Lỗi đọc không được nhớ (ném ra, trả null như cũ). |
| `game/account/AccountUtils.kt` | Hoist regex của `isValidPassportId` thành `PASSPORT_ID_REGEX`. | Compile lại mỗi lần gọi. Tần suất thấp, sửa cho nhất quán. |
| `utils/string/StringUtils.kt` | Hoist regex của `stripColorCodes` thành `COLOR_CODE_REGEX`. | Gọi khi render danh sách server. Tần suất thấp, sửa cho nhất quán. |

Hành vi không đổi: cùng kết quả đọc, cùng cách null khi không đọc được.

### 7.2 Đã kiểm tra và không đổi

- Bitmap nền (`viewmodel/BackgroundGlassBlur.kt`): đã dùng `inSampleSize` và cache khung mẫu. Không thấy lỗi rõ.
- `runBlocking` chỉ 1 chỗ, ngoài luồng UI (`OfflineYggdrasilServer.getPort`). Không đổi.
- `GlobalScope`: 0 chỗ.
- Vòng `while (true)` trong UI: đa số có `delay`, hoặc gắn lifecycle (`repeatOnLifecycle` cho hiệu ứng tiêu đề). Vòng đọc FPS mỗi giây đã chỉ đọc số liệu khi có mục bật. Không đổi.
- Regex còn lại compile trong hàm (`ForgeVersions`, `OptiFineVersions`, `WorldBackup`, `GameLauncher` một lần khi khởi chạy, `ZLNativeInvoker` nhánh lỗi, `VersionsManageElements`): tần suất thấp hoặc một lần. Không đổi, cần profile trước.

### 7.3 Chưa làm, và vì sao

1. **JNA: 7 phiên bản được giải nén và đóng gói.** Đây là thay đổi build (`build.gradle.kts`, `UnpackJnaTask`), cần người duyệt theo SPEC §2.3. Chưa biết phiên bản Minecraft nào cần bản JNA nào, nên không lọc được an toàn.
2. **`ZLApplication.onCreate` khởi tạo đồng bộ.** Cần trace trên máy để biết bước nào chặn lâu. Đoán không đúng là cách làm bị cấm.
3. **Tham số JVM và GC.** Không đổi thêm trong đợt này. Thay đổi GC ở commit `c555b4d` đã có, chưa đo. Theo yêu cầu, không tăng RAM cấp phát và không tự sửa tham số JVM của người dùng.
4. **Chuyển trang bằng lò xo** (`SwapClock`): cần thử trên máy trước khi đổi.
5. **Video nền blur mỗi khung trên API 31+:** giữ nguyên, đã ghi từ trước.

### 7.4 Việc cần máy thật để xác nhận

- Biên dịch và unit test của 4 file trên (CI).
- Thời gian khởi động lạnh và ấm, RAM, CPU, frame, rò rỉ (phương pháp ở mục 3).
- So sánh CPU của lớp phủ hiệu năng có bật CPU/GPU trước và sau 7.1, cùng thiết bị.
