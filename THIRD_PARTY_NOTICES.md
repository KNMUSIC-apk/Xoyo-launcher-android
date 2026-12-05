# Third-party notices

XOYO Launcher là bản chỉnh sửa không chính thức của Zalith Launcher 2. Tệp này ghi nguồn gốc, giấy phép và các dự án
được tham khảo trong quá trình phát triển.

## 1. Dự án nền

### Zalith Launcher 2

- Nguồn: https://github.com/ZalithLauncher/ZalithLauncher2
- Giấy phép: GNU General Public License v3.0, kèm các điều khoản bổ sung theo Điều 7 GPLv3.
- Các điều khoản bổ sung (tóm tắt theo README của dự án gốc):
  1. Bản chỉnh sửa phải đổi tên hoặc số phiên bản để phân biệt với bản gốc; tên bản chỉnh sửa không được chứa
     "ZalithLauncher" hoặc "ZL", không được dùng tên gây nhầm lẫn; bản chỉnh sửa phải ghi rõ là bản không chính thức
     ở màn hình khởi động hoặc giao diện chính.
  2. Không được xoá thông báo bản quyền hiển thị trong chương trình.
  3. Thoả thuận người dùng và chính sách riêng tư của dự án gốc là tài liệu riêng, không thuộc phạm vi GPL-3.0 và không
     được đóng gói lại trong bản chỉnh sửa.
- XOYO giữ nguyên thông báo bản quyền trong các tệp nguồn kế thừa và dùng tên riêng "XOYO Launcher". Bản phát hành phải
  ghi rõ "Unofficial Modified Version" (hiện có trong phần mô tả release của CI).

## 2. Thư viện đang dùng (khai báo trong `gradle/libs.versions.toml`)

Các thư viện dưới đây được dùng theo giấy phép gốc của chúng; xem tệp LICENSE tương ứng trong từng gói.

| Thư viện | Giấy phép |
|---|---|
| Kotlin / kotlinx.coroutines | Apache-2.0 |
| AndroidX (Compose, Lifecycle, Navigation3, Media3, Room, WorkManager…) | Apache-2.0 |
| Material Components / Material 3 | Apache-2.0 |
| Gson | Apache-2.0 |
| toml4j | MIT |
| OkHttp / Okio | Apache-2.0 |
| Ktor | Apache-2.0 |
| Coil | Apache-2.0 |
| Apache Commons IO / Codec / Compress | Apache-2.0 |
| zip4j | Apache-2.0 |
| XZ for Java | Public domain / 0BSD (tuỳ phiên bản) |
| MMKV | BSD-3-Clause |
| sqlcipher | BSD-style (Zetetic) |
| LWJGL | BSD-3-Clause |
| JUnit 4 | EPL-1.0 |

Danh sách đầy đủ nằm trong báo cáo dependency của Gradle. Khi thêm thư viện mới, cập nhật bảng này.

## 3. Dự án tham khảo (không tái sử dụng mã)

Các dự án sau được đọc để học ý tưởng và so sánh kiến trúc. **Không có mã nguồn, logo hay tài sản nào được sao chép
vào XOYO.** Tính năng Mod Health được viết mới hoàn toàn từ định dạng metadata công khai của Fabric, Quilt, Forge và
NeoForge.

| Dự án | Giấy phép | Đã tham khảo |
|---|---|---|
| PojavLauncher | LGPL-3.0 | Chuỗi khởi chạy JVM, renderer trên Android |
| Amethyst | LGPL-3.0 | Tối ưu input, quản lý runtime Java |
| FoldCraft Launcher | GPL-3.0 | Chuyển đổi layout điều khiển, renderer plugin |
| Hyper Launcher v3 | LGPL-3.0 | Hướng renderer thay thế, quản lý instance |
| Cryogenic Launcher | GPL-3.0 (kế thừa ZL2) | HUD/overlay, download center, hệ tiện ích |
| Prism Launcher | GPL-3.0-only | Mô hình instance, kiểm tra Java, xuất instance |
| MultiMC | Apache-2.0 (thương hiệu riêng) | Khái niệm instance, sao lưu |
| Modrinth App | GPL-3.0 (thương hiệu riêng) | Import instance, quản lý nội dung theo project |
| GDLauncher | BSL 1.1 (source available) | Luồng tải modpack (chỉ tham khảo hành vi) |
| ATLauncher | GPL-3.0 | Kiểm tra modpack, cấu hình Java |
| HMCL | GPL-3.0 + điều khoản bổ sung | Kho Java, sửa lỗi tải về |
| XMCL | MIT | Cache nội dung dùng chung, kiến trúc runtime |

Nguồn giấy phép: tệp LICENSE và trang GitHub của từng dự án, truy cập ngày 2026-12-05.

## 4. Định dạng dữ liệu được đọc

- `fabric.mod.json` — Fabric Loader (Apache-2.0).
- `quilt.mod.json` — Quilt Loader (LGPL-3.0).
- `META-INF/mods.toml`, `META-INF/neoforge.mods.toml`, `mcmod.info` — Forge/NeoForge.
- `litemod.json` — LiteLoader.

Việc đọc các tệp này chỉ sử dụng đặc tả công khai; không có mã của các loader được nhúng vào XOYO.

## 5. Tài sản thương hiệu

Tên, logo và tài sản thương hiệu của các dự án trên thuộc về chủ sở hữu tương ứng và **không** được dùng trong XOYO.
Biểu tượng ứng dụng của XOYO là tài sản riêng của dự án.
