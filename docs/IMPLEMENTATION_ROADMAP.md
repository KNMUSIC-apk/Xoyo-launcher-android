# Kế hoạch và trạng thái triển khai

- Cập nhật: 2026-12-05
- Nhánh làm việc: `xoyo/innovation` (tách từ `freebuff/xoyo-work`)
- Phạm vi đợt này: một tính năng hoàn chỉnh, có test và build xanh.

## 1. Trạng thái các giai đoạn

| Giai đoạn | Nội dung | Trạng thái |
|---|---|---|
| 0 | Audit mã nguồn XOYO: kiến trúc, tính năng đã có, khoảng trống | ✅ |
| 1 | Nghiên cứu 13 launcher | ✅ [COMPETITOR_RESEARCH.md](COMPETITOR_RESEARCH.md) |
| 2 | Phân tích khoảng trống và chấm 46 ý tưởng | ✅ [COMPETITOR_INNOVATION.md](COMPETITOR_INNOVATION.md) |
| 3 | Chọn tính năng S hạng nhất: Sức khỏe mod (#16, 9.1/10) | ✅ |
| 4 | Thiết kế và triển khai module `game/modhealth` | ✅ |
| 5 | Nối vào giao diện Mods, thêm chuỗi tiếng Anh và tiếng Việt | ✅ |
| 6 | Test đơn vị, chạy toàn bộ test, build APK | ✅ (xem mục 4) |
| 7 | Tài liệu, ghi công giấy phép | ✅ |
| 8 | Các tính năng S/A tiếp theo | ⏳ mục 6 |

## 2. Tính năng: Sức khỏe mod

### Vấn đề

Launcher Android hiện chỉ báo lỗi **sau khi** game crash. Người dùng không biết mod nào thiếu phụ thuộc,
mod nào trùng id, mod nào dành cho Forge nhưng đang chạy Fabric. Prism kiểm tra lúc khởi chạy trên PC;
các launcher Android chưa có.

### Cách hoạt động

1. Người dùng mở **Nội dung → Mod** của phiên bản đang chọn và bấm **Kiểm tra mod**.
2. `ModHealthScanner` liệt kê file `.jar`, `.zip`, `.litemod` (kể cả file `.disabled`) trong thư mục mod.
3. Với mỗi file, chỉ đọc tối đa 1 MB của một trong các metadata theo thứ tự:
   `quilt.mod.json` → `fabric.mod.json` → `META-INF/neoforge.mods.toml` →
   `META-INF/mods.toml` → `mcmod.info`.
4. `ModMetadataParsers` lấy id, tên, phiên bản, khoảng Minecraft và các phụ thuộc.
5. `ModHealthAnalyzer` so với mod loader và phiên bản Minecraft của instance, trả về danh sách vấn đề.
6. Thẻ trong màn hình hiển thị số file đã quét, số vấn đề và từng vấn đề kèm file liên quan.

### Các luật

| Luật | Mức | Điều kiện |
|---|---|---|
| `DUPLICATE_ID` | WARNING | Hai file khác nhau khai báo cùng một mod id |
| `MISSING_DEPENDENCY` | CRITICAL | Phụ thuộc bắt buộc không có trong instance |
| `DEPENDENCY_VERSION` | WARNING | Có mod nhưng phiên bản không thỏa khoảng yêu cầu |
| `DISABLED_DEPENDENCY` | WARNING | Phụ thuộc chỉ có ở file `.disabled` |
| `LOADER_MISMATCH` | WARNING | Mod Forge trong instance Fabric/Quilt, hoặc ngược lại |
| `MC_VERSION_MISMATCH` | WARNING | Khoảng Minecraft của mod không chứa phiên bản instance |
| `UNREADABLE_MOD` | WARNING | File không mở được như zip |
| `NO_METADATA` | INFO | File mở được nhưng không có metadata đã biết |
| `NO_MODS` | INFO | Thư mục mod trống hoặc chưa cài mod |

Id do môi trường cung cấp (`minecraft`, `java`, `fabricloader`, `forge`, `neoforge`,
`quilt_loader`...) không bị báo thiếu. Mod Fabric được coi là hợp lệ trên Quilt. Khi không xác định
được loader của instance, không báo `LOADER_MISMATCH`.

### Khoảng phiên bản

`VersionRange` hỗ trợ:

- Fabric/Quilt: `>=1.20 <1.21`, `~1.20.1`, `^1.20`, `1.20.x`, `1.*`, nhiều lựa chọn `||`.
- Forge/NeoForge: `[1.20,1.21)`, `[1.20.1]`, `[1.20,)`, `(,1.21]`, `(1.20,1.21)`.
- So sánh semver: `1.20 < 1.20.0` là bằng nhau, `1.20.1-rc1 < 1.20.1`, `1.9 < 1.10`.
- Phiên bản snapshot (`24w14a`) không so sánh được: bộ phân tích **bỏ qua** thay vì báo sai.

### Tệp thay đổi

Mới:

- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/modhealth/VersionRange.kt`
- `.../game/modhealth/ModHealthModels.kt`
- `.../game/modhealth/ModMetadataParsers.kt`
- `.../game/modhealth/ModHealthAnalyzer.kt`
- `.../game/modhealth/ModHealthScanner.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/content/hub/ModHealthCard.kt`
- `ZalithLauncher/src/test/java/com/movtery/zalithlauncher/game/modhealth/VersionRangeTest.kt`
- `.../ModHealthAnalyzerTest.kt`
- `.../ModHealthScannerTest.kt`
- `docs/COMPETITOR_RESEARCH.md`, `docs/COMPETITOR_INNOVATION.md`, `docs/IMPLEMENTATION_ROADMAP.md`
- `THIRD_PARTY_NOTICES.md`

Sửa:

- `ui/screens/content/hub/ContentCenterScreen.kt`: thêm thẻ Sức khỏe mod khi đang xem Mod.
- `res/values/strings.xml`, `res/values-vi/strings.xml`: 17 chuỗi mỗi ngôn ngữ.

Không thêm dependency, không thêm quyền Android, không thêm khóa cài đặt, không đổi dữ liệu người dùng.

## 3. Hiệu năng

- Không chạy gì ở nền. Chỉ quét khi người dùng bấm nút.
- Mỗi file chỉ đọc tối đa 1 MB metadata, dừng ở metadata đầu tiên tìm thấy.
- Tối đa 2.000 file mỗi lần quét.
- Kết quả nằm trong bộ nhớ của màn hình; đổi phiên bản sẽ xóa kết quả cũ.
- Không thêm animation; thẻ dùng `BackgroundCard` và `Button` sẵn có (đã có phản hồi nhấn).
- Chi phí bộ nhớ tỉ lệ với số vấn đề, không tỉ lệ với kích thước mod.

**Chưa đo CPU/RAM trên thiết bị thật.** Môi trường này không có thiết bị Android hay emulator, nên
không có số đo trước/sau. Không đưa ra con số ước lượng thay cho đo đạc.

## 4. Kiểm chứng đã chạy

| Kiểm tra | Lệnh | Kết quả |
|---|---|---|
| Test riêng module mới | `./gradlew :ZalithLauncher:testDebugUnitTest --tests "com.movtery.zalithlauncher.game.modhealth.*"` | ✅ 32 test, 0 lỗi (16 analyzer, 9 version range, 7 scanner) |
| Toàn bộ test đơn vị | `./gradlew testDebugUnitTest` | ✅ 216 test, 0 failure, 0 error, 4 skip (các test đã `@Ignore` từ trước) |
| Build APK debug | `./gradlew :ZalithLauncher:assembleDebug -Darch=arm64` | ✅ BUILD SUCCESSFUL, APK `ZalithLauncher/build/outputs/apk/debug/XoyoLauncher-Debug-0.1.0-arm64-v8a.apk` |

Ghi chú môi trường: VM 8 GB cần Gradle heap 3 GB và `--max-workers=2`; lần chạy mặc định 4 GB bị
OOM killer dừng daemon giữa bước đóng gói. Đây là giới hạn của máy build, không phải lỗi mã nguồn.
APK không được cài lên thiết bị trong môi trường này.

## 5. Giới hạn đã biết

- Chưa chạy trên thiết bị/emulator: chưa xác minh giao diện thực tế, chưa đo thời gian quét trên
  modpack lớn.
- Bộ đọc khoảng phiên bản bao phủ các dạng phổ biến, không phải toàn bộ đặc tả semver của Fabric
  (ví dụ `>=1.20-` hoặc biểu thức lồng nhau).
- Jar khai báo nhiều mod: lấy tên/phiên bản của mod đầu tiên, nhưng vẫn ghi nhận mọi id để kiểm tra
  phụ thuộc.
- Chưa có nút sửa tự động (cài mod thiếu, tắt mod trùng). Đây là các ý tưởng #18 và #26.
- Chưa phát hiện xung đột hành vi (hai mod cùng sửa một class) — cần đọc bytecode, để sau.

## 6. Việc tiếp theo

| Thứ tự | Ý tưởng | Tiêu chí hoàn thành |
|---|---|---|
| 1 | #3 Điểm sức khỏe instance | Tổng hợp #16 + dung lượng đĩa + RAM; có test cho công thức điểm |
| 2 | #15 Cảnh báo áp lực RAM trước khi chạy | Dùng `DeviceStats`; cảnh báo trước khi gọi launch, có đường bỏ qua |
| 3 | #18 Cài mod thiếu một nút | Tìm đúng project/phiên bản qua API sẵn có; không tải nếu người dùng không xác nhận |
| 4 | #19 Quét resource pack/shader | Cùng khung analyzer; test pack.mcmeta sai và trùng tên |
| 5 | #26 Gợi ý bật/tắt mod theo log | Nối `LauncherDiagnostics` với danh sách mod; không tự tắt mod |

Mỗi mục phải: có test cho logic thuần, build debug xanh, không thêm dependency nếu không cần,
và cập nhật tài liệu này cùng `THIRD_PARTY_NOTICES.md` nếu dùng nguồn mới.

## 7. Cách hoàn tác

Xóa package `game/modhealth`, file `ModHealthCard.kt`, ba file test tương ứng, hai khối chuỗi
`mod_health_*`, và khối `if (key.kind == ContentKind.MODS ...)` trong `ContentCenterScreen.kt`.
Không có migration dữ liệu, không có khóa cài đặt, không có file người dùng bị sửa.
