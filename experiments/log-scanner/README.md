# Thử nghiệm quét mức log: Kotlin và Rust

Đây là **microbenchmark độc lập**, chưa tích hợp hoặc thay đổi chức năng launcher. Nó chỉ so sánh bước nhận diện tám từ `INFO`, `Info`, `ERROR`, `Error`, `DEBUG`, `Debug`, `WARN`, `Warn` trong chuỗi ASCII. Bản Kotlin gọi trực tiếp `LogParseCore.isLogLevel` và `matchLogLevel` của launcher; các danh sách từ khóa được lấy từ `LogLevelRule.kt`. Bản Rust là thử nghiệm tương ứng.

Bộ tô màu thực tế còn xử lý thời gian, liên kết, chuỗi, stack trace và quy tắc ưu tiên. Vì vậy kết quả khớp ở đây **không chứng minh** thay được toàn bộ `LogHighlighter`. Thử nghiệm chủ động từ chối Unicode; một bản tích hợp thật phải hỗ trợ chỉ số UTF-16, Unicode, thứ tự ưu tiên và có Kotlin fallback. Không dùng thử nghiệm này với log thật: dữ liệu kiểm thử được tạo tự động và không chứa dữ liệu người dùng.

## Chạy

Cần `rustc`, `kotlinc`, Java 17+ và Python 3 trên PATH:

```sh
python3 experiments/log-scanner/run.py
```

Script biên dịch vào thư mục tạm, chạy unit test Rust, kiểm tra từng vị trí và từ khóa Rust/Kotlin khớp nhau trên dữ liệu ASCII, thử từ chối Unicode, rồi đo 5 lượt với 10 lần làm nóng và 25 lần quét mỗi lượt. Kết quả là trung vị thời gian mỗi lần quét. Không có thời gian đọc tệp, khởi động tiến trình, JNI, phân bổ/hiển thị `AnnotatedString`, hoặc Android. Trình JIT, CPU, tải máy, kích thước dữ liệu và các đường xử lý khác đều ảnh hưởng kết quả.

Không dùng tỷ số trong benchmark máy chủ để khẳng định cải thiện thực tế. Bước tiếp theo trước khi tích hợp là benchmark đầu-cuối trên Android thật với JNI theo lô, kiểm tra tương đương toàn bộ định dạng và đo cả tác động RAM, thời lượng và độ mượt.
