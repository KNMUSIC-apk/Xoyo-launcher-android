# AI và thao tác mod: trạng thái triển khai

## Đã làm

`ai/actions/ApprovalGate.kt` là bộ phê duyệt độc lập trong bộ nhớ. Nó băm biểu diễn có độ dài của toàn bộ `ModActionPlan` (kể cả nguồn, tên file, phiên bản, dependencies và rủi ro), chỉ cho consume một lần, hết hạn, từ chối kế hoạch bị thay đổi và hỗ trợ hủy. Các unit test bao gồm thay đổi plan, mutable list, timeout, hủy và tranh chấp nhiều thread. Clock được truyền vào phải là clock đơn điệu (Android `SystemClock.elapsedRealtime`), không dùng thời gian hệ thống có thể bị chỉnh.

**Chưa có đường thực thi cài/gỡ**, chưa gắn gate vào UI/chat hoặc hệ thống file và không đưa cho model quyền gọi `approve`. Đây không phải xác nhận rằng các tác vụ AI đã hoạt động. Gate không kiểm tra quyền Android, quyền người dùng, nội dung plans, đường dẫn, trạng thái game, metadata, download hay race file. Các lớp đó là yêu cầu bắt buộc để sử dụng thực tế.

## Bằng chứng / vấn đề cần giải quyết

- `ModsManagerScreen.kt` dùng `VersionFolders.MOD.getDir(version.getGameDir())`, nên cần lấy game directory theo đúng isolation; không suy diễn từ tên thư mục phiên bản. Các phiên bản có thể dùng chung thư mục mods.
- `ModrinthSearcher` có `getProject`, `getVersions`, `getVersion`; `ModrinthVersion` có loader, game version, dependencies, file/hash/size. Metadata không đảm bảo đầy đủ tính tương thích và các dependency có thể cần xác minh riêng. Không lấy URL/đường dẫn trực tiếp từ model.
- `FileSink.finish` dùng `REPLACE_EXISTING`; `ModVersionUpdater` có nhánh xóa tệp khi 404. Không nối trực tiếp vào executor AI vì không đáp ứng yêu cầu backup, non-destructive và phê duyệt theo plan.
- Trạng thái game nằm ở process `:game`; kiểm tra lifecycle/lock liên tiến trình là điều kiện bắt buộc, không được mặc định game đã dừng chỉ vì màn chat đang mở.

## Cổng trước khi bật cài/gỡ thật

1. Kết nối AI đến tool đề xuất dạng typed; chỉ nhận project ID và yêu cầu, không chấp nhận shell, đường dẫn hoặc URL từ model. Resolve từ Modrinth và danh sách version được chọn trên thiết bị; không tự gửi thông tin người dùng ra mạng ngoài các dữ liệu người dùng đồng ý.
2. Tạo plan với phiên bản/loader, file, nguồn, kích thước, hash đáng tin cậy, dependencies, rủi ro và state trước thực thi; hiển thị đầy đủ. Từ chối nếu thiếu dữ liệu cần thiết; model không được tự xác nhận.
3. Approval từ UI riêng ràng buộc hash, thời gian, session, một lần; revalidate plan/nguồn/target và game dừng trước mỗi thay đổi. Nếu context/dependencies/hash đổi thì yêu cầu duyệt lại. Sử dụng clock đơn điệu.
4. Cài: chỉ tải sau duyệt, giới hạn dung lượng, kiểm tra URL/redirect, checksum và metadata; không overwrite file có sẵn; staging và commit an toàn. Gỡ: backup có kiểm tra trước khi chuyển, không xóa dữ liệu; restore yêu cầu xác nhận mới và không overwrite thay đổi mới.
5. Khóa liên tiến trình, phòng symlink/traversal, crash/power loss/TOCTOU, cancellation, hết dung lượng, tệp thay đổi đồng thời và nhật ký kết quả. Kiểm thử đơn vị/integration với filesystem giả và Android thực tế cho cả từ chối, sửa kế hoạch, replay, restore, shared game directory và game đang chạy.
6. Chỉ tuyên bố hỗ trợ sau khi chạy các bài kiểm thử, thử thiết bị và chứng minh không gây mất dữ liệu. Không hiển thị nút cài/gỡ giả trước khi executor an toàn được kết nối.

## Bước tra cứu Modrinth mở rộng

Đã có phần tra cứu metadata Modrinth, nhưng nút **Tìm mod** trong màn AI đã được bỏ theo yêu cầu; hiện không có lối truy cập tính năng đó từ chat. Tên tìm kiếm được gửi tới API Modrinth chính thức; khi người dùng chọn kết quả, Minecraft và loader được gửi để tra metadata. Kết quả hiển thị project, version, file, kích thước, SHA-512 và các dependency được khai báo. Bộ lọc từ chối ID không hợp lệ, file không an toàn, thiếu hash, file quá lớn, bản không ổn định hoặc không khớp loader/game. Điều này không chứng minh mod tương thích với tập mod đã cài, và metadata không phải bằng chứng file an toàn.

Đây vẫn **chưa phải AI tool hoặc trình cài**. Các phụ thuộc chưa được resolve đệ quy, chưa phát hiện xung đột, chưa tải, chưa ghi file hay kết nối ApprovalGate. Chưa triển khai rollback/audit, khóa phối hợp process game, hoặc xử lý thư mục dùng chung; những yêu cầu ở trên vẫn chặn việc bật cài thật. Không đưa URL hoặc đường dẫn do model cung cấp vào executor.

## Yêu cầu bằng chat (bước chưa có executor)

Chat hiện định tuyến cục bộ một số câu trực tiếp như `cài mod Sodium` sang hộp xác nhận tra cứu; không cần nút tìm mod. Khi người dùng đồng ý, chỉ truy vấn Modrinth chính thức; người dùng chọn một kết quả để xem metadata theo Minecraft/loader của phiên bản đã chụp. Đường dẫn và tài khoản không gửi ra mạng. Nếu phiên bản đích thay đổi, hộp thoại yêu cầu gửi lại. Đây là parser quy tắc giới hạn, không phải tool-calling của model và không hỗ trợ mọi cách diễn đạt.

Không có tải hay cài thật: dependencies chưa được giải, chưa có hợp đồng khóa liên tiến trình với `:game`, chưa có executor staging/checksum/commit/rollback/audit. Chưa nối ApprovalGate. Các nút của luồng này chỉ xác nhận tra cứu và luôn nói rõ chưa cài; không được diễn giải chúng thành đồng ý sửa game. Cần hoàn thiện và kiểm thử các cổng ở trên trước khi bật ghi file.
