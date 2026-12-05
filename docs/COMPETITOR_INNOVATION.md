# Ý tưởng cải tiến và chấm điểm

Thang điểm 1–10 cho từng tiêu chí: Originality (O), Usefulness (U), Feasibility (F), Performance Impact (P — điểm cao
nghĩa là ít ảnh hưởng xấu), Android Compatibility (A), Reliability (R), Maintenance Cost (M — điểm cao nghĩa là ít tốn
công bảo trì), UX Improvement (X).

Phân loại: **S** triển khai ngay, **A** giá trị cao làm sau, **B** để sau, **C** chưa cần, **Reject** không phù hợp.

Điểm trong bảng là đánh giá của kỹ sư dựa trên kiến trúc XOYO hiện tại, không phải kết quả đo.

## 1. Bảng 34 ý tưởng

| # | Ý tưởng | Nguồn cảm hứng | O | U | F | P | A | R | M | X | Tổng | Hạng |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Kiểm tra sức khỏe mod tĩnh: trùng id, thiếu phụ thuộc, phụ thuộc bị tắt, sai loader, jar hỏng | HMCL, Prism, XMCL | 7 | 10 | 9 | 9 | 10 | 9 | 8 | 9 | 71 | **S** |
| 2 | Gợi ý sửa lỗi theo từng phát hiện (cài mod nào, bật mod nào, tải lại tệp nào) | HMCL, ATLauncher | 6 | 9 | 9 | 10 | 10 | 9 | 8 | 9 | 70 | **S** |
| 3 | Chẩn đoán crash từ log với luật cục bộ, không gửi dữ liệu lên mạng | Pojav, HMCL | 6 | 10 | 8 | 9 | 10 | 8 | 8 | 9 | 68 | **S** (đã có nền) |
| 4 | Báo cáo phiên chơi sau khi thoát: FPS trung bình, khựng hình, RAM đỉnh | Cryogenic | 8 | 8 | 6 | 7 | 8 | 7 | 6 | 8 | 58 | A |
| 5 | Đo thời gian khởi động launcher theo từng giai đoạn và hiển thị cho người dùng | Không launcher nào làm rõ | 8 | 7 | 8 | 8 | 9 | 8 | 7 | 6 | 61 | A |
| 6 | Preset hiệu năng theo RAM thiết bị + tham số JVM G1 đã điều chỉnh cho điện thoại | HMCL, Prism | 7 | 9 | 9 | 8 | 9 | 8 | 8 | 8 | 66 | **S** (đã có) |
| 7 | Đo RAM nền của launcher khi mở danh sách mod lớn (benchmark nội bộ) | XMCL | 7 | 6 | 7 | 8 | 9 | 8 | 7 | 5 | 57 | B |
| 8 | Cache metadata mod theo (đường dẫn, kích thước, thời gian sửa) để quét lại nhanh | XMCL | 4 | 8 | 9 | 9 | 10 | 9 | 8 | 7 | 64 | A |
| 9 | Phát hiện mod không tương thích phiên bản Minecraft từ metadata (không chỉ loader) | Prism | 5 | 8 | 7 | 10 | 10 | 8 | 8 | 7 | 63 | A |
| 10 | So sánh hai instance mod (diff danh sách mod) | Prism | 6 | 7 | 8 | 10 | 10 | 9 | 8 | 7 | 64 | A |
| 11 | Xuất/nhập danh sách mod kèm phiên bản để tái tạo instance | Prism, Modrinth | 4 | 8 | 8 | 9 | 9 | 8 | 7 | 7 | 60 | A |
| 12 | Snapshot instance trước khi cập nhật mod, khôi phục một chạm | Prism, ATLauncher | 5 | 9 | 6 | 7 | 9 | 7 | 6 | 8 | 57 | B |
| 13 | Kiểm tra dung lượng trống trước khi tải/cài và cảnh báo sớm | HMCL | 3 | 8 | 10 | 10 | 10 | 9 | 9 | 6 | 65 | **S** (một phần đã có) |
| 14 | Tải lại tệp hỏng bằng checksum thay vì tải lại cả instance | HMCL | 4 | 8 | 7 | 9 | 9 | 8 | 7 | 7 | 59 | B |
| 15 | Chế độ offline rõ ràng: mọi thao tác quản lý mod/instance không cần mạng | Modrinth | 3 | 9 | 9 | 10 | 10 | 9 | 9 | 8 | 67 | A |
| 16 | HUD FPS/RAM trong game, bật/tắt theo từng instance | Cryogenic | 6 | 7 | 6 | 6 | 7 | 6 | 5 | 8 | 51 | B |
| 17 | Overlay điều khiển nhanh (đổi độ sáng, chụp màn hình, ghi hình) | Cryogenic | 5 | 7 | 6 | 6 | 7 | 6 | 5 | 8 | 50 | B |
| 18 | Nhập layout điều khiển từ FCL/ZL2 | FCL | 6 | 8 | 6 | 9 | 8 | 7 | 6 | 7 | 54 | B |
| 19 | Trình chỉnh layout điều khiển có kiểm tra chồng lấn/ngoài màn hình | Zalith | 4 | 8 | 5 | 7 | 9 | 7 | 6 | 8 | 54 | B |
| 20 | Hệ plugin tiện ích có sandbox và hợp đồng API | Cryogenic | 8 | 8 | 4 | 5 | 6 | 5 | 3 | 8 | 47 | C |
| 21 | Theme engine đầy đủ (màu, hình nền, bo góc, kiểu chữ) | Zalith, FCL | 5 | 6 | 6 | 7 | 9 | 7 | 5 | 7 | 52 | B |
| 22 | Đồng bộ cài đặt giữa các thiết bị qua tài khoản | Modrinth | 6 | 6 | 4 | 7 | 7 | 6 | 4 | 6 | 46 | C |
| 23 | AI Crash Analyzer gọi API ngoài | Yêu cầu brief | 5 | 7 | 6 | 8 | 8 | 5 | 4 | 7 | 50 | C (ưu tiên luật cục bộ) |
| 24 | Phân tích log không gửi dữ liệu lên mạng (offline, luật cục bộ) | XOYO | 8 | 9 | 9 | 10 | 10 | 9 | 8 | 9 | 72 | **S** (đã có nền) |
| 25 | Trình phát nhạc dùng chung launcher + trong game | Cryogenic/Hyper | 7 | 6 | 5 | 5 | 7 | 5 | 4 | 7 | 46 | C |
| 26 | Tích hợp "Rust Edition"/renderer thay thế | Hyper | 8 | 5 | 2 | 4 | 4 | 3 | 2 | 5 | 33 | Reject (chưa khả thi) |
| 27 | Gợi ý mod theo RAM/thiết bị khi cài modpack | ATLauncher | 5 | 7 | 5 | 8 | 8 | 6 | 5 | 7 | 51 | B |
| 28 | Cảnh báo mod có lỗi bảo mật/đã bị bỏ rơi từ metadata nguồn | Prism, Modrinth | 5 | 6 | 4 | 9 | 8 | 6 | 4 | 6 | 48 | C |
| 29 | Quản lý nhiều tài khoản Microsoft với nhãn và thứ tự ưu tiên | Prism | 3 | 8 | 8 | 9 | 9 | 8 | 7 | 8 | 60 | A |
| 30 | Nhật ký thao tác người dùng (audit log cục bộ) để hoàn tác xoá mod | XOYO | 6 | 7 | 7 | 9 | 9 | 8 | 7 | 6 | 59 | A |
| 31 | Kiểm tra tính tương thích Java với phiên bản (Java 8/17/21) trước khi chạy | Prism, HMCL | 3 | 9 | 8 | 10 | 9 | 9 | 8 | 8 | 64 | A |
| 32 | Cảnh báo phiên bản Minecraft không khớp giữa mod và instance | Prism | 4 | 8 | 7 | 10 | 10 | 8 | 8 | 7 | 62 | A |
| 33 | Trang tổng quan sức khỏe hệ thống: RAM, dung lượng, Java, renderer, mod | XOYO | 6 | 8 | 8 | 9 | 9 | 8 | 7 | 8 | 63 | A |
| 34 | Hướng dẫn trong app theo ngữ cảnh lỗi (guide ngắn, không rời màn hình) | Zalith Guide | 5 | 7 | 7 | 9 | 9 | 8 | 6 | 8 | 59 | B |

## 2. Lựa chọn triển khai đợt này

Tiêu chí chọn: giá trị người dùng cao, không cần native/API ngoài, không phá vỡ kiến trúc, có thể kiểm thử bằng unit test
thuần Kotlin, và không trùng với phần đã có (`game/performance` đã có preset, chẩn đoán log, đo khựng hình).

**Chọn #1 + #2 (một module "Mod Health")**:

- Đây là điểm đau phổ biến nhất khi chơi mod trên Android: game crash vì hai bản mod trùng id hoặc thiếu thư viện.
- Toàn bộ logic đọc metadata có thể kiểm thử mà không cần thiết bị.
- Không thêm dependency mới (`gson`, `toml4j` đã có trong dự án).
- Không sửa định dạng dữ liệu, không đổi API công khai, không đụng native.

**Loại khỏi đợt này:**

- #3/#24 đã có nền trong `game/performance/LauncherDiagnostics.kt` (chẩn đoán log).
- #6 đã có trong `game/performance/PerformancePresets.kt`.
- #16, #17, #20, #26 cần thay đổi lớn hoặc native, rủi ro cao, chưa có cách kiểm chứng trong môi trường hiện tại.
- #23 (AI) không cần thiết khi luật cục bộ đã xử lý được phần lớn trường hợp; gọi API ngoài còn ảnh hưởng quyền riêng tư.

## 3. Ghi chú về chi phí bảo trì

Mỗi luật chẩn đoán mới là một dòng chi phí: định dạng metadata của Fabric/Quilt/Forge/NeoForge có thể thay đổi.
Vì vậy bộ phân tích được viết phòng thủ (mọi lỗi đọc → "không đọc được", không ném exception), và mỗi luật có test riêng.
Khi thêm luật mới, bắt buộc thêm test tương ứng.
