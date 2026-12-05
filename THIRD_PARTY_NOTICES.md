# Third-party notices

Tài liệu này ghi nguồn tham khảo và giấy phép của mã, thư viện và dự án được dùng hoặc học hỏi
trong XOYO Launcher. Giấy phép của chính XOYO và nguồn gốc từ ZalithLauncher2 nằm ở
[NOTICE.md](NOTICE.md) và [LICENSE](LICENSE).

## 1. Mã nguồn tái sử dụng trong đợt 2026-12

**Không có.** Tính năng Sức khỏe mod (`game/modhealth/`) được viết mới cho XOYO. Không có file,
hàm hay đoạn mã nào được sao chép từ 13 dự án đã khảo sát. Các dự án chỉ được đọc để hiểu cách
giải quyết vấn đề; phần triển khai dựa trên đặc tả công khai:

- `fabric.mod.json`: <https://wiki.fabricmc.net/documentation:fabric_mod_json_spec>
- `quilt.mod.json`: <https://wiki.quiltmc.org/en/user/qmj>
- `mods.toml` / `neoforge.mods.toml`: tài liệu Forge và NeoForge về khai báo phụ thuộc
- Khoảng phiên bản Maven: đặc tả Maven "Version Order Specification"
- Khoảng phiên bản Fabric/Quilt: quy ước semver của Fabric (`@xmcl/semver` là một tham chiếu độc lập)

## 2. Thư viện dùng bởi tính năng mới

Không thêm dependency mới. Hai thư viện dưới đây đã có trong dự án trước đợt này.

| Thư viện | Phiên bản | Giấy phép | Dùng cho |
|---|---|---|---|
| [Gson](https://github.com/google/gson) | 2.15.0 | Apache-2.0 | Đọc `fabric.mod.json`, `quilt.mod.json`, `mcmod.info` |
| [toml4j](https://github.com/mwanji/toml4j) | 0.7.2 | MIT | Đọc `META-INF/mods.toml`, `META-INF/neoforge.mods.toml` |
| [JUnit 4](https://junit.org/junit4/) | 4.13.2 | EPL-1.0 | Test đơn vị cho module mới |

Giấy phép đầy đủ của các thư viện khác trong dự án nằm trong tài liệu của từng thư viện và trong
danh sách dependency tại `gradle/libs.versions.toml` và `ZalithLauncher/build.gradle.kts`.

## 3. Dự án đã nghiên cứu

Các dự án dưới đây được đọc mã nguồn/tài liệu để rút ra bài học thiết kế. Không có mã nào được
đưa vào XOYO. Tên và nhãn hiệu thuộc về tác giả tương ứng; XOYO không dùng logo hay tên của họ.

| Dự án | Giấy phép | Điều đã học | Điều không dùng |
|---|---|---|---|
| ZalithLauncher2 | GPL-3.0 + điều khoản bổ sung | Kiến trúc module, renderer registry, layout điều khiển theo tỷ lệ | Không chép mã; XOYO là bản chỉnh sửa hợp lệ theo NOTICE.md |
| Amethyst | MIT | Dải phiên bản rộng, kiểm tra renderer theo thiết bị | Không chép mã |
| PojavLauncher | LGPL-3.0 | Vai trò của JNI/LWJGL và các renderer | Không nhúng thư viện native |
| FoldCraftLauncher | GPL-3.0 | Chuyển đổi layout điều khiển, quản lý phiên bản | Không chép mã |
| Hyper Launcher v3 | LGPL-3.0 | Tách lõi/UI, Rust Edition | Không chép mã; không lặp lại việc ghi log token |
| Cryogenic Launcher | GPL-3.0 (kèm yêu cầu ghi công) | HUD/overlay có editor | Không chép mã; không làm CryoMod chạy mã tùy ý |
| Prism Launcher | GPL-3.0 | Instance tách biệt, kiểm tra mod trước khi chạy | Không chép mã (C++/Qt) |
| MultiMC | Apache-2.0 | Log có ngữ cảnh, cấu hình Java theo instance | Không dùng thương hiệu/tài sản |
| Modrinth App (`modrinth/code`) | GPL-3.0 | Catalog nội dung, cài kèm mod hiệu năng | Không chép mã (Rust/Tauri) |
| GDLauncher | GPL-3.0 | Quản lý modpack theo instance | Không chép mã (Electron) |
| ATLauncher | GPL-3.0 | Catalog modpack có kiểm duyệt | Không chép mã |
| HMCL | GPL-3.0 + điều khoản bổ sung | Tải/quản lý Java, xuất nhập modpack | Không chép mã |
| XMCL (`x-minecraft-launcher`) | MIT | Hard link tiết kiệm đĩa, tải song song, khoảng phiên bản Fabric | Không chép mã (TypeScript/Electron) |

## 4. Tài sản và thương hiệu

- Không dùng logo, icon hay tên sản phẩm của dự án khác.
- Icon XOYO là tài sản riêng của dự án.
- Nhãn "Unofficial Modified Version" theo yêu cầu của upstream ZalithLauncher2.

## 5. Ghi chú bảo mật

- Không có API key, token hay mật khẩu trong mã nguồn hoặc tài liệu này.
- Tính năng Sức khỏe mod chỉ đọc file cục bộ, không gửi dữ liệu ra ngoài.
- Giới hạn kích thước metadata đọc từ jar để tránh file zip được chế gây tốn bộ nhớ.
