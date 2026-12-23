# Fingerprint Rust: thử nghiệm đối chiếu

Đây là kernel Rust độc lập, **chưa được đóng gói hoặc gọi trong app**. Nó tính MurmurHash2 theo cùng thuật toán bộ lọc byte của `MurmurHash2Incremental`, sử dụng hai lượt đọc và giữ bộ nhớ cố định. SHA-1, cache, cancellation và đồng bộ file vẫn thuộc launcher; không được thay luồng cài/mod bằng thử nghiệm này.

Chạy `python3 experiments/mod-fingerprint/compare.py` với Python, JDK, Kotlin và Rust: đối chiếu kết quả với mã Kotlin thực tế trên dữ liệu tổng hợp, các seed, byte bỏ qua, kích thước gần biên buffer. Không gửi hoặc dùng mod người dùng. Lỗi số byte lọc thay đổi giữa hai lượt được phát hiện, nhưng chưa phát hiện mọi trường hợp file đổi nội dung mà không đổi độ dài.

Trước khi cân nhắc tích hợp cần: test mutation/race, lỗi I/O, Android/ABI/JNI và cancellation, SHA-1/CurseForge end-to-end, so sánh tốc độ và RAM trên thiết bị, fallback Kotlin; không khẳng định tăng tốc từ thử nghiệm tương đương.
