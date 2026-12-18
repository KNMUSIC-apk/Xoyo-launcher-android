# Đánh giá đường cảm ứng

## Phạm vi và quan sát

`LayerController/Layout.kt` lấy sự kiện ở pass Initial, xử lý lần lượt từng pointer, thu thập các nút nhìn thấy và đưa vào `TouchProcessor`. Bộ lọc cũ tạo danh sách cho các bước filter, đảo thứ tự mỗi layer, flatMap và filter. Đây là đường có thể được gọi nhiều lần trong lúc chạm; chưa có số đo Android xác nhận đây là điểm nghẽn.

Một nút có thể đổi `layer.hide` qua `EventHandler` trong lúc xử lý pointer; vì vậy không tái sử dụng danh sách giữa các pointer hoặc qua nhiều sự kiện. Thứ tự layer đầu vào và thứ tự ngược trong từng layer ảnh hưởng hit-test, xuyên thấu, vuốt và nút chồng nhau. Logic `TouchProcessor`, xử lý nhả, consume, swipe chain, joystick và các hành vi nhập liệu không thay đổi.

## Thay đổi và kiểm thử

Thay chuỗi tạo danh sách trung gian bằng một lần duyệt và danh sách kết quả, vẫn tính lại cho từng pointer. Unit test so sánh với bộ lọc trước đó trên 250 bộ dữ liệu có nhiều tổ hợp chế độ chuột/gamepad, ẩn/hiện, game/menu, thứ tự và đổi layer giữa các lần gọi. Đây là kiểm thử bộ lọc, **không phải** kiểm thử đa chạm end-to-end hay bằng chứng tăng FPS.

Trước khi khẳng định hiệu năng hoặc mở rộng tối ưu: benchmark trên thiết bị với cùng thế giới, bản game, loader, renderer, nhiệt độ và thời gian chạy; đo phân phối thời gian xử lý touch và cấp phát, frame time/1% low, CPU và độ trễ; kiểm tra nhấn/nhả, nhiều ngón, nút chồng, xuyên thấu, joystick, vuốt và chuyển layer/visibility cả khi đang giữ nút. Không giả định hiệu quả đo host sẽ bằng Android.
