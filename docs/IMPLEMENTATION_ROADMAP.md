# Lộ trình triển khai

Cập nhật: 2026-12-05. Nhánh làm việc: `xoyo/innovation-v2`, đặt trên `work/download-tai-nguyen` (đầu PR #2).
Nhánh `main` chỉ chứa khung ban đầu (29 tệp); mọi thay đổi dưới đây nằm trên cây mã của bản launcher đầy đủ.

## Trạng thái tổng quan

| Giai đoạn | Nội dung | Trạng thái |
|---|---|---|
| 0 | Kiểm tra repo, xác định nhánh thật (PR #2), đối chiếu tài liệu | Hoàn tất |
| 1 | Nghiên cứu 13 launcher, ghi giấy phép và bài học | Hoàn tất — `docs/COMPETITOR_RESEARCH.md` |
| 2 | 34 ý tưởng, chấm điểm 8 tiêu chí, chọn việc làm | Hoàn tất — `docs/COMPETITOR_INNOVATION.md` |
| 3 | Mod Health: bộ phân tích tĩnh metadata mod | Hoàn tất, đã kiểm thử logic |
| 4 | UI Mod Health trong trình quản lý mod | Đã viết, **chưa biên dịch** (xem mục 4) |
| 5 | Chẩn đoán log có gợi ý hành động | Chưa làm (đã có nền `LauncherDiagnostics`) |
| 6 | Cache metadata mod, diff instance, snapshot trước cập nhật | Chưa làm |
| 7 | Đo hiệu năng launcher trên thiết bị thật | Chưa làm — cần thiết bị |

## 1. Những gì đã triển khai

### Mod Health — kiểm tra tĩnh trước khi chạy game

Thư mục: `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/version/mod/health/`

| Tệp | Vai trò |
|---|---|
| `ModFileInfo.kt` | Mô hình dữ liệu: id mod, loader, phụ thuộc (bắt buộc/tuỳ chọn, phía client/server), trạng thái bật/tắt |
| `ModJarInspector.kt` | Đọc `fabric.mod.json`, `quilt.mod.json`, `META-INF/mods.toml`, `META-INF/neoforge.mods.toml`, `mcmod.info`, `litemod.json` |
| `ModHealthAnalyzer.kt` | Các luật: trùng id, trùng tên tệp, thiếu phụ thuộc, phụ thuộc bị tắt, sai loader, jar hỏng, quét thư mục |
| `ModHealthDialog.kt` (ui) | Hiển thị kết quả, nút quét lại, màu theo mức độ |

Điểm tích hợp:

- Nút mới trong thanh công cụ màn quản lý mod, cạnh nút làm mới.
- Quét chạy trên `Dispatchers.IO`, giao diện cập nhật trên main thread.
- Chuỗi tiếng Việt và tiếng Anh được thêm cùng lúc (`mods_health_*`).

Hành vi:

- Chỉ đọc metadata, **không giải nén, không nạp mã mod**.
- Mọi lỗi đọc tệp → báo "không đọc được", không làm hỏng lần quét.
- Mod chỉ dành cho server (`environment: "server"`, `side = "SERVER"`) không bị coi là thiếu phụ thuộc trên client.
- Phụ thuộc tuỳ chọn (Fabric `recommends`, Quilt `optional`) không bị báo thiếu.
- Quilt chấp nhận mod Fabric; các cặp loader khác bị báo lệch.

## 2. Kiểm thử đã chạy

Bộ test: `ZalithLauncher/src/test/java/com/movtery/zalithlauncher/game/version/mod/health/ModHealthAnalyzerTest.kt`
(10 test). Môi trường cloud không có Android SDK nên không chạy được Gradle của dự án; thay vào đó logic thuần được
biên dịch bằng Kotlin 2.0.21 + JDK 17 với đúng các thư viện dự án dùng (`gson 2.15.0`, `toml4j 0.7.2`, JUnit 4.13.2).

Kết quả: `OK (10 tests)`.

Trong quá trình chạy, một lỗi thật đã được phát hiện và sửa: file `.jar.disabled` bị coi là không đọc được vì kiểm tra
đuôi tệp trước khi bỏ hậu tố `.disabled`. Sau khi sửa, cả 10 test đều qua (gồm test phụ thuộc đang bị tắt).

## 3. Việc còn lại của Mod Health

- Chạy `./gradlew testDebugUnitTest assembleDebug` trên CI/máy có Android SDK để xác nhận phần UI biên dịch.
- Xem giao diện trên thiết bị thật ở 3 kích thước màn hình; đặc biệt dialog khi có nhiều vấn đề.
- Cân nhắc thêm hành động ngay trong dialog (bật mod phụ thuộc, mở thư mục mod). Hiện tại mới hiển thị vấn đề.

## 4. Giới hạn của môi trường hiện tại

- Không có Android SDK/JDK sẵn; đã tải JDK và Kotlin compiler vào `.tools/` (không commit) để kiểm thử logic.
- Không thể chạy emulator hay thiết bị thật → **chưa xác minh giao diện**, chỉ kiểm tra cú pháp Kotlin của tệp dialog
  (không có lỗi cú pháp; các lỗi còn lại là "unresolved reference" do thiếu thư viện Compose, đúng như dự kiến).
- Không thể build APK đầy đủ (cần NDK 25.2, Rust target Android, Android SDK 37).
- Chưa đo CPU/RAM trước/sau: tính năng chỉ đọc metadata khi người dùng bấm nút, không chạy nền, nên không ảnh hưởng
  khởi động; nhưng đây là suy luận từ thiết kế, **không phải số đo**.

## 5. Đề xuất thứ tự tiếp theo

1. Chạy CI cho PR mới; sửa lỗi biên dịch UI nếu có.
2. Bổ sung cache metadata (ý tưởng #8) để lần quét thứ hai gần như tức thời trên thư viện mod lớn.
3. Bổ sung kiểm tra phiên bản Minecraft của mod so với instance (ý tưởng #9/#32).
4. Chẩn đoán log có gợi ý hành động, dùng lại `DiagnosticFinding` sẵn có (#2/#3).
5. Snapshot instance trước khi cập nhật mod (#12) — cần thiết kế nơi lưu và giới hạn dung lượng.

## 6. Nguyên tắc giữ nguyên

- Không đổi `applicationId`, namespace, khóa cài đặt, NavKey.
- Không thêm dependency mới cho tính năng này.
- Không sửa native, không đụng `LWJGL/**`, `LayerController/**`.
- Mọi chuỗi mới có bản tiếng Việt.
