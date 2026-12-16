# XOYO Launcher — audit hiệu năng và kiến trúc Rust

## Trạng thái và phạm vi

- Nhánh: `arena/9cd34858-xoyo-launcher-android`; mã được khảo sát tại commit `5a78651` (commit báo cáo này có thể đứng sau).
- Đây là **giai đoạn 1 — audit tĩnh**, không phải xác nhận đã kiểm tra từng dòng trong toàn bộ 1.834 tệp. Đã thống kê toàn bộ tệp Git theo phần mở rộng, lập bản đồ module và đọc trọng điểm các đường startup, JVM, JNI, tải tệp, log, mod và kiểm thử. Chưa rà soát hết mọi dependency bắc cầu, giấy phép, nhánh lỗi, tương tác hoặc thực thi trên Android. Cần tiếp tục audit trước từng thay đổi.
- Phân biệt: **[Q]** quan sát trực tiếp từ mã; **[H]** giả thuyết cần profiling; **[M]** số đo với điều kiện nêu rõ; **[P]** đề xuất/chưa triển khai.
- Không có thiết bị Android, JDK, Rust hoặc Android SDK trong môi trường khảo sát này. Không chạy build/test, profiler, đo RAM/CPU hoặc benchmark Android trong lượt này. Báo cáo không tuyên bố cải thiện hiệu năng.
- Tài liệu kế thừa: [`docs/ARCHITECTURE.md`](../ARCHITECTURE.md), [`docs/PERFORMANCE.md`](../PERFORMANCE.md), [`NOTICE.md`](../../NOTICE.md). Tài liệu cũ có thể mô tả thời điểm khác; nếu mâu thuẫn phải đối chiếu mã hiện hành. Tham chiếu bên dưới đều tương đối từ thư mục gốc repo.

## 1. Hiện trạng repository [Q]

`git ls-files`: 1.834 tệp, trong đó 1.028 `.kt`, 112 `.java`, 13 `.rs` (12 trong PetLib và 1 thử nghiệm độc lập), 42 `.c`, 35 `.h`, 202 `.xml`. Đây là **số tệp**, không phải tỷ lệ mã, thời gian CPU hay mức sử dụng theo ngôn ngữ. Binaries đóng gói cũng tồn tại (`.so`, `.jar`, `.aar`); chúng chưa được audit nội bộ.

| Khu vực | Hiện trạng và bằng chứng |
|---|---|
| Android app | `ZalithLauncher/`: UI Compose, ViewModel, tài khoản, cài game/mod, điều phối tải, phiên bản, game, file manager, thiết lập, v.v. `settings.gradle.kts` là danh sách module chính thức. |
| UI/thành phần | `LayerController`, `CardGrid`, `ColorPicker`, `Guide`, `InputMap`; `Terracotta` liên quan multiplayer; không nên chuyển UI/lifecycle sang Rust. |
| Java/LWJGL | `LWJGL/3.3.3`, `LWJGL/3.4.1`, `LWJGL/patches`, runtime launcher và các cầu Java/native trong `ZalithLauncher/src/main/java/` phục vụ Java Edition. |
| Native hiện có | C tại `ZalithLauncher/src/main/jni/`, dùng **ndk-build/Android.mk**, không phải CMake hiện hành; bao gồm bridge JVM/GLFW, EGL, loader và Vulkan check. Xem `Android.mk`, `bridge/NativeLibraryLoader.java`. |
| Rust hiện có | `PetLib/rust/Cargo.toml`, `src/` và `PetLib/build.gradle.kts`: render/animation preview skin/cape, `cdylib` + `rlib`, giao tiếp JNI qua `PetLibNative.java`; `PetController.kt` có `HandlerThread`. Không phải engine xử lý download/log toàn launcher. |
| ABI/build | app compileSdk 37 theo `ZalithLauncher/build.gradle.kts`, minSdk 26, targetSdk 34, Java 17; NDK `25.2.9519653`, `-Darch=arm64` đóng gói ARM64. `PetLib/build.gradle.kts` hiện yêu cầu cả **4** Rust targets và chạy cargo-ndk cho cả 4, kể cả khi APK chọn ARM64; cơ hội giảm *thời gian build*, không chứng minh cải thiện runtime. Giữ hỗ trợ ABI khác cho đến khi có quyết định riêng. |
| Tiến trình | `ZalithLauncher/src/main/AndroidManifest.xml`: mặc định + `:game`, `:jvm`, `:filemanager`. Static state, native library và cache có phạm vi tiến trình; `ZLApplication.onCreate()` chạy theo tiến trình Android, cần đo trước khi tối ưu khởi tạo. Không giả định singleton dùng chung giữa chúng. |
| Dependency quan trọng | `gradle/libs.versions.toml`: Compose/Material, coroutines, Ktor/OkHttp, Room, Coil/GIF, Media3, Hilt, nén và hash; PetLib Rust dùng `glam`, `image`, `jni`. Cần kiểm tra licenses, phiên bản, size và hành vi khi cân nhắc thêm thư viện native. |
| Android lifecycle | `ui/activities/SplashActivity.kt`, `MainActivity.kt`, `VMActivity.kt`; `game/launch/GameService.kt`, `keepalive/`; quyền, service, UI, SAF và foreground policy phải do Android/Kotlin quản lý. |

### Các luồng quan trọng hiện tại

1. **Mở app**: Android tạo `ZLApplication` (`TLSSecurity`, settings/MMKV, logger, accounts/path); sau đó `SplashActivity` điều phối khởi tạo và vào `MainActivity`. Nghiên cứu *cold/warm* và từng process trước khi dời việc nền.
2. **Tải/cài**: `game/version/download/TaskBatch.kt` kiểm tra tệp, `game/download/engine/BatchDownloader.kt` điều phối; `Fetcher.kt` và `FileSink.kt` tải, checksum, tệp tạm, resume/retry và thay thế đích. Cần bảo toàn tính toàn vẹn khi mạng, ghi đĩa hoặc tiến trình lỗi.
3. **Khởi chạy**: `GameLaunchFlow.kt` → `GameLauncher.kt`/`JvmLauncher.kt` → JNI/native/JVM và `VMActivity` trong `:game`; có xác thực, renderer, kiểm tra/tải phụ thuộc. Không đồng nhất thời gian bấm nút, thời gian tạo JVM và khung hình đầu tiên.
4. **Log**: `ui/screens/game/elements/LogBox.kt` nhận log qua `LoggerBridge`, buffer, định kỳ xử lý nền `Dispatchers.Default`, sau đó cập nhật UI trên Main; `log_parser/LogParseCore.kt` và `Highlighter.kt` tô màu mức log/thời gian/quote/URL/số/package/stack trace. Tối đa 2.048 dòng **hiển thị**, không chứng minh buffer đầu vào có giới hạn.
5. **Mod**: `game/version/mod/AllModReader.kt` liệt kê tệp và 8 worker, các reader phân tích metadata; `ModFingerprints.kt` tính SHA-1 và chiều dài đã lọc ở lần đọc đầu, Murmur2 lần hai; cache theo đường dẫn/kích thước/mtime.

## 2. Bảng ngôn ngữ và trách nhiệm đề xuất [P]

| Ngôn ngữ | Vai trò | Không làm |
|---|---|---|
| Rust | Lõi tác vụ thuần CPU/I/O **sau khi đo**: quét log theo lô, fingerprint, parser metadata có giới hạn, cấu trúc dữ liệu và thuật toán khác nếu thắng benchmark. Quản lý tài nguyên *thuộc core Rust* bằng ownership/RAII. | Không coi Rust là scheduler Android, không tự đụng UI, token, SAF URI hay JVM nội bộ; không thay các luồng chỉ vì khác ngôn ngữ. |
| Kotlin | UI Compose, lifecycle, Activity/Service, quyền/SAF, coroutine, điều phối hủy và giới hạn đồng thời, cache ứng dụng, điều phối download Android; adapter JNI và fallback. | Không gọi hàm native nặng trên Main. |
| Java | JVM/runtime Minecraft, mod loader và các API/binary Java tương thích; lớp Java JNI sẵn có nếu cần. | Không viết lại hệ sinh thái Minecraft nếu không có lý do đo được. |
| C/C++ | Giữ cầu JVM/GLFW/EGL/renderer, hooks NDK hiện có; sửa có mục tiêu với test tương thích. | Không thay bridge nhạy cảm chỉ để đổi ngôn ngữ; không thêm JNI tầng trung gian. |
| JS/TS | Chỉ nếu thực sự có UI web phục vụ yêu cầu riêng. | Không thêm web runtime vào core chỉ vì kiến trúc đa ngôn ngữ. |

**Rust là lõi có chọn lọc**: mục tiêu là gom các công việc CPU-bound có lợi thành core dùng lại, không phải số lượng dòng Rust hay thay Android lifecycle bằng native. Không cần màn hình optimizer mới.

## 3. Điểm nóng và rủi ro ưu tiên

Các nhận định dưới đây là [Q] về cấu trúc mã + [H] về tác động; **chưa có profile Android**.

| Ưu tiên | Khu vực / bằng chứng | Giả thuyết và đo trước khi quyết định |
|---|---|---|
| P0 | `LogParseCore.matchTime` gọi `Regex.find(text, start)`; `Highlighter.highlightInternal` thử tại nhiều vị trí. | `find` có thể tìm tiếp phần còn lại rồi mới bị bỏ nếu không bắt đầu tại `start`, gây quét lặp ở dòng dài. Đo số ký tự, p50/p95 và allocation; so Kotlin khớp neo tại vị trí với Rust xử lý cả lô. Chỉ tốn khi log đang được xử lý. |
| P0 | `LogBox.kt`: buffer đồng bộ, flush mặc định 200 ms (`GameSettings.kt`), tô màu nền và cập nhật danh sách Main. | Nếu log vào nhanh hơn xử lý, buffer chưa thấy giới hạn có thể tăng; cần đo tốc độ vào/ra, đỉnh byte buffer, độ trễ UI và RSS/PSS. Kiểm tra lifecycle/cancel/race và chính sách mất dữ liệu trước mọi giới hạn. |
| P1 | `AllModReader.kt`: 8 worker nhưng tạo danh sách task và `Channel.UNLIMITED`; `BatchDownloader.kt`: semaphore giới hạn kết nối nhưng `requests.map { launch(...) }` vẫn tạo job cho mỗi request. | Với hàng nghìn tệp/job, có thể tốn RAM và scheduler dù I/O có giới hạn. So worker pool/hàng đợi bounded với phiên bản cũ, test retry, cancellation, thứ tự, thống kê và lỗi. Không cần Rust để sửa nếu Kotlin đủ tốt. |
| P1 | `ModFingerprints.kt`, `MurmurHash2Incremental.kt`: quét tệp hai lần theo yêu cầu chiều dài lọc; `ConcurrentHashMap` cache chưa thấy giới hạn trong thành phần này. | CPU vòng byte/IO và cache có thể đáng đo với modpack lớn. Benchmark cache lạnh/nóng, storage chậm, tính đúng hash/khi file đổi trong lúc đọc, hủy giữa vòng hai; không hứa một lượt nếu thuật toán cần chiều dài trước. Rust chỉ thay khi thắng toàn pipeline. |
| P1 | `ZLApplication.kt` + manifest nhiều process; Coil singleton và `BackgroundImageLoader` bổ sung (`LauncherElements.kt`); `LauncherScreen.kt` vẽ lớp blur ảnh tĩnh. | Có thể phát sinh khởi tạo/cache/lớp ảnh riêng theo process hoặc tải GPU khi animation; cần trace từng process, PSS/heap và frame time. Chưa kết luận là leak hoặc nhân đôi mọi bitmap. |
| P2 | `game/launch/handler/JVMHandler.kt`: vòng `while` vẽ AWT trên `Dispatchers.Default`, tái sử dụng buffer. | Đo CPU khi AWT tĩnh/không hiển thị và nhịp frame/khóa Surface, rồi đánh giá throttling/lifecycle mà không phá Java UI. Không áp dụng bừa cho game render chính. |
| P2 | `FileSink.kt`, `Fetcher.kt`, `BatchDownloader.kt`: I/O, SHA-1, retry và resume. | Chi phí có thể do mạng/đĩa hơn là CPU; `MessageDigest` có thể đã dùng triển khai tối ưu của hệ thống. Benchmark từng bước và toàn bộ trên thiết bị; không viết lại network, TLS hoặc atomic replacement trước khi có dữ liệu. |
| P2 | Parser mod/modpack, nén và API lưu trữ. | Có thể bị chi phối bởi unzip/đọc đĩa/thư viện Java. Đo nhiều kích thước pack; đối chiếu schema, giới hạn archive và Unicode/SAF. Không tự đưa đường dẫn không tin cậy vào Rust mà bỏ kiểm tra. |

Không có bằng chứng rằng các mục trên gây lỗi hay giảm hiệu năng ở mọi thiết bị. `runCatching` trong vòng reader của `AllModReader.kt` có thể bắt cả `CancellationException` từ reader trước khi vòng ngoài xử lý: cần kiểm thử đường hủy thực tế trước khi sửa/đánh giá mức độ ảnh hưởng.

## 4. Kiến trúc đích / ranh giới JNI [P — chưa xây dựng]

```text
Android UI / Activity / Service / SAF / lifecycle (Kotlin)
              │ suspend + hủy + điều phối tài nguyên, không Main
              ▼
 Core facade theo tác vụ (Kotlin): capability / lựa chọn / fallback / metric
              │ một lệnh/lô, data contract có version + giới hạn kích thước
              ▼ JNI trực tiếp, không thêm cầu C++
 libxoyo_core.so (Rust cdylib)  ── lõi Rust rlib thuần (test/fuzz/bench)
   ├─ log scanner theo lô [đề xuất đầu tiên]
   ├─ fingerprint / metadata [chỉ nếu benchmark thắng]
   └─ cache & worker budget theo process [chỉ khi thực sự cần]
              │ kết quả có mã lỗi, khoảng offset, version
              ▼
 Kotlin dựng AnnotatedString / lưu DB / cập nhật UI

Độc lập: PetLib Rust preview ─ JNI hiện tại ─ Kotlin UI
Java Edition + mod loader ─ cầu Java/C/NDK hiện tại ─ JVM / renderer
```

- Một crate `xoyo-core` tách biệt PetLib là **đề xuất**, không tồn tại hiện tại; PetLib vẫn sở hữu preview, không gom bằng cách copy module hoặc gắn log vào JNI render. `rlib` để test lõi và `cdylib` cho Android; cân nhắc UniFFI chỉ nếu chi phí và size chứng minh có lợi, trước mắt JNI trực tiếp theo mẫu dự án.
- API theo **batch**, không JNI cho từng ký tự/dòng nhỏ; định dạng spans rõ `(loại, startUtf16, endUtf16)` và ranh giới per-line, không nhầm offset UTF-8/UTF-16. Trả dữ liệu có giới hạn, kiểm tra overflow; corpus phải bao gồm tiếng Việt, emoji, surrogate và chuỗi lỗi/quotes/URL/stack trace.
- Kotlin chịu trách nhiệm scheduling/hủy, kết quả có version; API native hỗ trợ cancellation có kiểm soát, không giữ JNIEnv qua thread, không lock mảng JVM trong I/O. Đối tượng/FD native được đóng đúng một lần; nếu dùng FD từ SAF phải xác định `dup`, offset, seekability, quyền và bên sở hữu — không truyền URI/path tùy tiện, không copy toàn bộ file mặc định.
- Không để Rust panic unwind qua JNI; chuyển lỗi có cấu trúc và fallback Kotlin khi library thiếu/sai ABI/lỗi. Native handle có ownership/lifecycle rõ; không giữ Context, `Activity`, `View`, mật khẩu hay log trong native global. Tránh runtime/thread pool Tokio riêng nếu chưa đo; cấu hình budget theo thiết bị và tránh oversubscription giữa process/JVM.
- Cache cần giới hạn byte, invalidation khi thay file, trim-memory, kiểm thử race; trạng thái cache/tài nguyên **không** được coi là shared giữa process. Không gửi log hay PII ra mạng trong benchmark.

## 5. Chọn chuyển / giữ nguyên

| Ứng viên | Quyết định audit | Điều kiện được tích hợp |
|---|---|---|
| Quét/tô màu log | **Ưu tiên thử nghiệm**, chưa được bật trong app | Golden + differential test toàn bộ `Highlighter`, Unicode/UTF-16, log dài, phân lô/hủy, fallback khi không load lib; Rust + JNI + dựng spans nhanh hơn Kotlin tối ưu trên ARM64, không tăng jank/PSS đáng kể. |
| Murmur2/scan fingerprint | **Ứng viên thứ hai**, không chuyển ngay | Bằng chứng CPU-bound sau khi tách IO; kiểm tra SHA-1 và CurseForge tương đương byte-for-byte, file đổi/short-read, hủy, cache, 32-bit limits; benchmark end-to-end. |
| Metadata mod/modpack | **Nghiên cứu sau**, chưa chuyển | Chỉ chuyển phần đọc/giải mã thuần nếu định dạng và phụ thuộc được bao phủ, có kiểm thử archive độc hại và tốc độ thực tế. |
| Công cụ tải tài nguyên | Giữ Kotlin/Ktor hiện tại | Rust chỉ cho kernel đã đo, không thay resume/TLS/retry/atomicity theo giả định. |
| Task, process, cache | Kotlin/Android chịu trách nhiệm điều phối | Rust sở hữu cấu trúc và tài nguyên native của nó; lifecycle, service và ràng buộc nền vẫn theo Android. |
| `PetLib` | Giữ Rust hiện tại | Profiling và chỉnh độc lập, không thay preview đang chạy. |
| UI, permission, settings, Room, Activity/Service, JVM/renderer, JNI C | Giữ Kotlin/Java/C hiện tại | Chỉ sửa riêng nếu có bug/test/trace chỉ ra lợi ích; không phá ABI hoặc Java Edition. |
| JS/TS/CMake | Không thêm | Chỉ quyết định theo nhu cầu thật; C hiện build bằng ndk-build. |

## 6. Baseline và phương pháp đo

### Đã có [M] — không phải tốc độ launcher

Thử nghiệm `experiments/log-scanner/` chạy GitHub Actions [49795291360](https://github.com/KNMUSIC-apk/Xoyo-launcher-android/actions/runs/49795291360): chỉ mức log ASCII, 1.169.999 byte log tổng hợp, 7.000 spans trùng nhau; trung vị Kotlin 4,091 ms và Rust 1,709 ms/quét, 5 lượt × 25 lần, làm nóng 10 lần/tiến trình. Rust/Kotlin 0,418. Không bao gồm Unicode, full highlighter, JVM Android, JNI, cấp phát spans, UI, dữ liệu/thiết bị thực tế. **Không dùng tỷ lệ này làm kết quả trước/sau của app.**

### Các tiêu chí bắt buộc — hiện chưa có số liệu [P]

| Chỉ số | Trước | Sau | Thu thập / định nghĩa |
|---|---:|---:|---|
| RAM/PSS tổng và từng `main`, `:game`, `:jvm` | Chưa đo | Chưa đo | `adb shell dumpsys meminfo <pid>` / profiler, Java + native heap và peak; không cộng RSS thay PSS, không lấy một tiến trình làm tổng. |
| CPU / scheduling | Chưa đo | Chưa đo | Perfetto / Android Studio CPU, theo process + thread, tỉ lệ và thời gian CPU trong khoảng xác định; ghi tốc độ CPU/nhiệt. |
| Launcher cold / warm startup | Chưa đo | Chưa đo | Macrobenchmark/Perfetto, TTID/TTFD (định nghĩa rõ mốc); tách cold/warm, không xóa dữ liệu hay cache người dùng. |
| Tải tài nguyên / khởi chạy Minecraft | Chưa đo | Chưa đo | mốc bấm → chuẩn bị → JVM → frame đầu; cache lạnh/nóng, mạng được kiểm soát, phiên bản/modpack cố định. |
| Allocations / GC | Chưa đo | Chưa đo | Java/Kotlin allocation profiler + GC events, native heap/allocations riêng; chi phí sao chép JNI và buffer. |
| Log throughput / latency / jank | Chưa đo | Chưa đo | cùng lô dòng tổng hợp có ASCII/Unicode, p50/p95/p99, bytes/s, peak queue, số bản sao JNI, frame times và RSS/PSS. |
| Ổn định / crash / leak | Chưa đo | Chưa đo | unit/differential/fuzz + thiết bị soak, native tombstone, lifecycle/cancel và OOM; tỷ lệ crash cần số lần chạy đủ lớn, không suy ra từ một test CI. |
| Dung lượng APK/SO | Chưa đo | Chưa đo | so APK cùng ABI và build variant, thư viện sau strip; ghi cả kích thước cài đặt. |

**Protocol đề xuất:** ít nhất một máy ARM64 RAM thấp và một máy tầm trung, cùng Android/phiên bản, cùng APK variant, nhiệt/nguồn/cài đặt và dữ liệu tổng hợp. Chạy xen kẽ A/B, tối thiểu 30 lần cho startup và 5 phiên tải/log, báo median + p95 và độ phân tán, warm-up, pin/nhiệt, điều kiện mạng/cache. Số lần là điểm bắt đầu, không phải cỡ mẫu thống kê đã được chứng minh. Đặt ngưỡng theo baseline thiết bị; không nhận thay đổi gây regression correctness/crash, và không quảng bá tăng FPS. Benchmark trong phòng không thay test game thực tế. Không ghi token, đường dẫn cá nhân, địa chỉ server hoặc log thật lên CI; nếu thu thập chẩn đoán phải xin phép và ẩn thông tin nhạy cảm.

## 7. Kế hoạch theo giai đoạn và cổng kiểm tra

0. **Chốt audit/baseline**: lập danh sách thiết bị, dữ liệu giả, phương pháp và phiên bản; lặp lại build/test ARM64 trên đúng commit, ghi các giá trị bảng trên. Audit dependency/license và các process tiếp tục được mở rộng. Nếu thiếu thiết bị thì đánh dấu BLOCKED, không tự suy diễn.
1. **Thử Kotlin log trước**: test hiện trạng/golden (spans, Unicode, đường lỗi), đo regex neo và batch/lifecycle; sửa từng thay đổi nhỏ và benchmark trước/sau. So sánh với bản hiện tại, không xóa chức năng.
2. **Thiết kế core + Rust log độc lập**: đặc tả batch/UTF-16/lỗi/hủy/giới hạn; implement scanner hoàn chỉnh trong crate thực với unit, property/differential/fuzz; ARM64 cross-compile. Chưa thay UI cho tới khi parity đạt.
3. **JNI + fallback**: tích hợp sau cờ thử nghiệm nội bộ và kill switch, lỗi/tải ABI thiếu quay về Kotlin; test lifecycle, leak, multiple processes, package và cancellation. Không đưa log/token thật ra khỏi máy.
4. **Benchmark Android A/B**: đo full pipeline có JNI + `AnnotatedString` + UI, memory/CPU/jank/startup và tính đúng; chỉ bật mặc định nếu có cải thiện lặp lại, không lỗi/không regression, số liệu được lưu. Nếu không, giữ Kotlin và bỏ/không bật đường Rust.
5. **Mở rộng có chọn lọc**: fingerprint rồi metadata dựa trên profile; từng module có test, đo, rollback độc lập. Không chuyển download/JVM/C bridge vì mục tiêu thẩm mỹ kiến trúc.
6. **Hardening**: test tất cả ABI đang hỗ trợ, ARM64 ít nhất API 26 và Android mới, các loader/renderer, modpack lớn, lỗi mạng/hết đĩa, background/foreground, low-memory/process death, leak/soak, bảo mật file và license. Không gọi giai đoạn hoàn thành chỉ bởi CI xanh.
7. **Bàn giao tài liệu**: contract ABI/JNI/version, format dữ liệu, ownership/hủy, build/toolchain, fallback, license, benchmark trước/sau, quyết định có/không bật và các giới hạn.

**Cổng mỗi giai đoạn:** build + test liên quan và smoke trên target được hỗ trợ; nếu fail phải dừng và sửa. Môi trường hiện không cho kiểm thử Android, nên chưa bắt đầu giai đoạn triển khai. Không tạo mã lõi giả/TODO hoặc giả số liệu.

## 8. Build, dependency và kiểm thử hiện có

Theo `README.md` và `.github/workflows/xoyo-ci.yml`:

```sh
# Cần JDK 17, Android SDK compileSdk 37, NDK 25.2.9519653,
# rustup + cargo-ndk + bốn Android Rust targets theo PetLib/build.gradle.kts.
./gradlew testDebugUnitTest assembleDebug -Darch=arm64 --stacktrace
# Chỉ microbenchmark log trên máy host có rustc, kotlinc và Java:
python3 experiments/log-scanner/run.py
```

Các thư viện Rust của PetLib ở `PetLib/rust/Cargo.toml`/`Cargo.lock`. CI cài Rust stable và `cargo install cargo-ndk --locked` chưa cố định version công cụ; cần đánh giá pin/cập nhật bảo mật để tái lập build, xác thực provenance/checksum, không tùy tiện thay phiên bản. Dùng workflow hiện tại `xoyo-ci.yml` với `publish=false`, `benchmark_only=false` để build; `benchmark_only=true` chỉ là host microbenchmark, **không build APK**. Không release/merge trong audit.

Có unit tests cho downloader/resume, phiên bản, control, hiệu năng, hash, home và PetLib Rust; chưa thấy Macrobenchmark/Baseline Profile qua tìm kiếm repo. Test hash được đánh dấu ignore theo tài liệu cũ cần kiểm tra lại trạng thái và thay fixture trước khi dựa vào chúng. Chưa chạy tests trong lượt audit; lần build debug thành công trước đó ở [49297420014](https://github.com/KNMUSIC-apk/Xoyo-launcher-android/actions/runs/49297420014) là commit `00c6e4d`, **không xác nhận build commit audit này**.

## 9. Thay đổi và vấn đề còn tồn tại

- Lượt này chỉ thêm báo cáo; không sửa tính năng/renderer/core, không xóa mã. Không có Rust Core mới hoặc kết quả trước/sau Android.
- Chưa đo CPU/RAM/startup/download/game launch/allocation/GC/crash/leak; chưa test trên thiết bị/Android ARM64. Chưa thể xếp hạng điểm nóng theo tác động thực tế hoặc xác nhận nguồn gây lag.
- Chưa phân tích toàn bộ code, dependency bắc cầu hoặc licenses của binaries. Cần audit sâu theo từng module và trường hợp lỗi trước khi di chuyển.
- Nghi vấn buffer không giới hạn, số job chờ, cache, cancellation, khởi tạo theo process và CPU AWT chỉ là **mục cần tái hiện/profiling**, không phải lỗi đã chứng minh.
- Benchmark mức log hiện chỉ là prototype ASCII host; không có JNI, không phải full highlighter và không được liên kết vào app. Không trình bày tỷ số này như mức cải thiện thực tế.
- Chưa cài/verify công cụ build trong workspace; chưa chạy CI cho báo cáo này. Các mốc triển khai 1–7 đang chờ số liệu thiết bị và đồng ý theo từng thay đổi.
