# Ý tưởng, chấm điểm và lựa chọn

- Ngày: 2026-12-05
- Cơ sở: [COMPETITOR_RESEARCH.md](COMPETITOR_RESEARCH.md) và audit mã nguồn XOYO.
- Nguyên tắc: không thêm tính năng chỉ để launcher phức tạp hơn. Điểm cao nhưng không phù hợp
  mục tiêu (bảo mật, chi phí bảo trì) vẫn bị loại.

## 1. Cách chấm

Mỗi ý tưởng được chấm 1–10 theo tám tiêu chí. Điểm trung bình là trung bình cộng.

| Ký hiệu | Tiêu chí | Nghĩa |
|---|---|---|
| O | Originality | Mức độ khác biệt so với 13 launcher đã khảo sát |
| U | Usefulness | Người dùng thật có cần không |
| F | Feasibility | Làm được trong kiến trúc hiện tại, không cần thư viện mới |
| P | Performance impact | 10 = gần như không tốn CPU/RAM/đĩa |
| A | Android compatibility | Chạy được từ API 26, nhiều kích thước màn hình |
| R | Reliability | Kết quả đúng, không báo sai, có đường lui khi lỗi |
| M | Maintenance cost | 10 = ít phải sửa về sau |
| UX | UX improvement | Cải thiện trải nghiệm đo được |

Phân loại: **S** ≥ 8.5 (làm ngay) · **A** 7.5–8.4 (giá trị cao) · **B** 6.5–7.4 (làm sau) ·
**C** 5.0–6.4 (chưa cần) · **Reject** (không phù hợp).

## 2. Danh sách 46 ý tưởng

Trạng thái: ✅ đã có trong XOYO · 🆕 làm trong đợt này · 💡 đề xuất.

### UI/UX

| # | Ý tưởng | O | U | F | P | A | R | M | UX | TB | Loại | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Sidebar → thanh dưới theo chiều rộng màn hình | 4 | 8 | 10 | 9 | 10 | 9 | 9 | 9 | 8.5 | S | ✅ |
| 2 | Command palette tìm hành động | 7 | 5 | 8 | 9 | 10 | 8 | 8 | 7 | 7.8 | A | 💡 |
| 3 | Dashboard điểm sức khỏe instance | 7 | 9 | 9 | 9 | 10 | 9 | 8 | 9 | 8.8 | S | 💡 |
| 4 | Onboarding kiểm tra thiết bị | 6 | 7 | 9 | 10 | 10 | 8 | 8 | 8 | 8.3 | A | 💡 |
| 5 | Theme engine + palette | 5 | 7 | 10 | 9 | 10 | 9 | 8 | 8 | 8.3 | A | ✅ |
| 6 | Tôn trọng giảm chuyển động | 5 | 5 | 10 | 10 | 10 | 9 | 9 | 7 | 8.1 | A | ✅ |
| 7 | Nền riêng cho từng instance | 5 | 5 | 10 | 9 | 10 | 9 | 9 | 7 | 8.0 | A | ✅ |
| 8 | Ghim và sắp xếp instance | 4 | 7 | 10 | 10 | 10 | 9 | 9 | 8 | 8.4 | A | ✅ |

### Hiệu năng

| # | Ý tưởng | O | U | F | P | A | R | M | UX | TB | Loại | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 9 | Preset hiệu năng theo RAM thiết bị | 6 | 9 | 9 | 9 | 10 | 9 | 8 | 8 | 8.5 | S | ✅ |
| 10 | Phát hiện giật từ mẫu FPS | 8 | 6 | 9 | 10 | 10 | 8 | 8 | 6 | 8.1 | A | ✅ |
| 11 | Số liệu thiết bị thật (RAM/CPU/nhiệt) | 5 | 7 | 9 | 10 | 10 | 9 | 8 | 7 | 8.1 | A | ✅ |
| 12 | Cố vấn JVM args theo thiết bị | 6 | 8 | 8 | 9 | 10 | 7 | 6 | 8 | 7.8 | A | 💡 |
| 13 | Mirror dự phòng khi tải | 4 | 8 | 9 | 9 | 10 | 8 | 7 | 7 | 7.8 | A | ✅ (một phần) |
| 14 | Baseline profile, khởi động lười | 5 | 7 | 8 | 10 | 10 | 7 | 6 | 6 | 7.4 | B | 💡 |
| 15 | Cảnh báo áp lực RAM trước khi chạy | 7 | 8 | 9 | 10 | 10 | 9 | 8 | 8 | 8.6 | S | 💡 |

### Quản lý nội dung

| # | Ý tưởng | O | U | F | P | A | R | M | UX | TB | Loại | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 16 | Sức khỏe mod: thiếu phụ thuộc, trùng id, sai loader | 9 | 10 | 9 | 9 | 10 | 9 | 8 | 9 | 9.1 | S | 🆕 |
| 17 | Đồ thị phụ thuộc mod | 8 | 7 | 6 | 8 | 10 | 7 | 5 | 8 | 7.4 | B | 💡 |
| 18 | Cài mod thiếu bằng một nút | 8 | 9 | 6 | 8 | 9 | 6 | 5 | 9 | 7.5 | A | 💡 |
| 19 | Quét resource pack/shader trùng, sai định dạng | 7 | 7 | 9 | 9 | 10 | 9 | 8 | 7 | 8.3 | A | 💡 |
| 20 | Tự tải Java theo instance | 4 | 9 | 9 | 8 | 10 | 8 | 6 | 8 | 7.8 | A | ✅ |
| 21 | Sao lưu thế giới | 4 | 8 | 10 | 10 | 10 | 9 | 9 | 7 | 8.4 | A | ✅ |
| 22 | Xuất/nhập instance | 4 | 8 | 9 | 10 | 10 | 9 | 8 | 7 | 8.1 | A | ✅ |
| 23 | Xem trước thay đổi khi cập nhật modpack | 7 | 7 | 6 | 8 | 9 | 6 | 5 | 8 | 7.0 | B | 💡 |
| 24 | Ma trận Java/graphics theo instance | 5 | 6 | 6 | 8 | 10 | 6 | 4 | 6 | 6.4 | C | 💡 |

### Tính năng thông minh

| # | Ý tưởng | O | U | F | P | A | R | M | UX | TB | Loại | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 25 | Chẩn đoán crash từ log | 6 | 9 | 10 | 10 | 10 | 9 | 8 | 8 | 8.8 | S | ✅ |
| 26 | Gợi ý bật/tắt mod theo lỗi log | 7 | 8 | 8 | 9 | 10 | 8 | 7 | 8 | 8.1 | A | 💡 |
| 27 | Cơ sở tri thức lỗi ngoại tuyến mở rộng | 6 | 7 | 8 | 10 | 10 | 8 | 6 | 7 | 7.8 | A | 💡 |
| 28 | Tương quan FPS với nhiệt độ/pin | 7 | 6 | 7 | 8 | 9 | 6 | 6 | 6 | 6.9 | B | 💡 |
| 29 | Dự đoán lỗi lần chạy đầu | 6 | 6 | 5 | 8 | 9 | 4 | 4 | 6 | 6.0 | C | 💡 |

### Trong game

| # | Ý tưởng | O | U | F | P | A | R | M | UX | TB | Loại | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 30 | HUD/overlay điều khiển | 8 | 9 | 7 | 7 | 9 | 7 | 6 | 9 | 7.8 | A | ✅ |
| 31 | FPS monitor | 5 | 7 | 8 | 8 | 9 | 8 | 8 | 7 | 7.5 | A | ✅ |
| 32 | Ánh xạ gamepad | 6 | 7 | 8 | 8 | 9 | 8 | 7 | 8 | 7.6 | A | ✅ |
| 33 | Nút nổi thao tác nhanh trong game | 6 | 6 | 7 | 7 | 9 | 6 | 6 | 7 | 6.8 | B | 💡 |
| 34 | Sao lưu thế giới từ overlay | 7 | 7 | 6 | 8 | 9 | 6 | 6 | 7 | 7.0 | B | 💡 |

### Mở rộng và hệ sinh thái

| # | Ý tưởng | O | U | F | P | A | R | M | UX | TB | Loại | Trạng thái |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 35 | Plugin chạy mã tùy ý | 7 | 7 | 4 | 5 | 7 | 3 | 3 | 7 | 5.4 | Reject | — |
| 36 | Định dạng theme pack khai báo | 7 | 6 | 7 | 9 | 10 | 8 | 7 | 7 | 7.6 | A | 💡 |
| 37 | Hàng đợi tải có lịch | 6 | 7 | 7 | 8 | 9 | 7 | 6 | 7 | 7.1 | B | 💡 |
| 38 | Snapshot sao lưu tự động | 5 | 8 | 8 | 8 | 10 | 8 | 7 | 7 | 7.6 | A | 💡 |
| 39 | Chia sẻ crash report | 4 | 7 | 9 | 10 | 10 | 9 | 8 | 7 | 8.0 | A | ✅ |
| 40 | Xuất chẩn đoán không telemetry | 7 | 6 | 9 | 10 | 10 | 9 | 8 | 6 | 8.1 | A | 💡 |
| 41 | CryoMods (chạy mã mở rộng của bên thứ ba) | 8 | 7 | 5 | 6 | 8 | 3 | 3 | 7 | 5.9 | Reject | — |
| 42 | Rust Edition (engine riêng) | 9 | 8 | 6 | 7 | 8 | 7 | 5 | 7 | 7.1 | B | ✅ |
| 43 | Trình phát nhạc trong launcher | 5 | 4 | 8 | 6 | 9 | 7 | 6 | 5 | 6.3 | C | 💡 |
| 44 | Trợ lý AI trực tuyến | 6 | 6 | 5 | 5 | 7 | 4 | 3 | 6 | 5.3 | Reject | — |
| 45 | Quét sức khỏe mod định kỳ ở nền | 5 | 6 | 7 | 9 | 10 | 8 | 7 | 6 | 7.3 | B | 💡 |
| 46 | Điểm sức khỏe instance | 7 | 7 | 8 | 9 | 10 | 8 | 7 | 8 | 8.0 | A | 💡 |

## 3. Vì sao chọn #16 trong đợt này

**Sức khỏe mod** là ý tưởng duy nhất vừa đạt điểm cao nhất (9.1), vừa lấp đúng khoảng trống lớn
nhất của launcher Android: không ai kiểm tra phụ thuộc mod trước khi chạy. Nó:

- chạy hoàn toàn ngoại tuyến, không tốn pin, không gọi mạng;
- chỉ đọc metadata nhỏ trong jar, không giải nén, có giới hạn kích thước;
- nằm trong lớp logic thuần nên test được không cần thiết bị;
- không thêm thư viện: dùng Gson và toml4j đã có trong dự án;
- tận dụng đúng màn hình Mods sẵn có, không tạo màn hình trùng.

Các ý tưởng S còn lại (#3, #15) cần dữ liệu từ #16 hoặc cần đo trên máy thật, nên để đợt sau.

## 4. Đã loại và vì sao

| Ý tưởng | Lý do loại |
|---|---|
| #35 Plugin chạy mã tùy ý | Không thể bảo đảm an toàn trên thiết bị người dùng; XOYO chưa có sandbox và chữ ký plugin. Rủi ro cao hơn giá trị. |
| #41 CryoMods | Cùng lý do #35. Học phần HUD/editor là đủ; không học phần chạy mã. |
| #44 Trợ lý AI trực tuyến | Cần API key, gửi log người dùng ra ngoài, tốn tiền và không hoạt động khi mất mạng. Trái với ưu tiên ngoại tuyến của XOYO. |
| #43 Trình phát nhạc | Không liên quan đến việc chạy Minecraft; làm launcher phình ra. |
| #29 Dự đoán lỗi lần chạy đầu | Độ tin cậy thấp, dễ báo sai, khó kiểm chứng. |
| #24 Ma trận Java/graphics | Lợi ích nhỏ so với chi phí bảo trì; cấu hình theo instance đã đủ. |

## 5. Việc tiếp theo theo thứ tự giá trị

1. #3 Dashboard điểm sức khỏe instance — dùng lại kết quả #16, thêm kiểm tra tài nguyên.
2. #15 Cảnh báo áp lực RAM trước khi chạy — dùng `DeviceStats` sẵn có.
3. #18 Cài mod thiếu bằng một nút — cần API tìm mod của Modrinth/CurseForge đã có.
4. #19 Quét resource pack/shader — cùng khung với #16.
5. #26 Gợi ý bật/tắt mod theo log — nối `LauncherDiagnostics` với danh sách mod.

Mỗi mục khi làm phải có test cho phần logic thuần và build xanh; xem
[IMPLEMENTATION_ROADMAP.md](IMPLEMENTATION_ROADMAP.md).
