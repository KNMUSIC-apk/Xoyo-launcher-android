# Nghiên cứu launcher tham chiếu

Ngày khảo sát: 2026-12-05. Phạm vi: README, cấu trúc thư mục công khai, giấy phép và mô tả tính năng trên GitHub.
Tài liệu này **không** tuyên bố đã đọc toàn bộ mã nguồn của từng dự án. Mọi ý tưởng tái sử dụng trong XOYO đều được viết lại
theo nguyên lý kỹ thuật; không sao chép mã, logo hay tài sản thương hiệu.

## 1. Bảng tổng hợp

| # | Launcher | Nền tảng | Giấy phép | Điểm đáng học | Không nên bắt chước |
|---|---|---|---|---|---|
| 1 | [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2) | Android | GPL-3.0 + điều khoản bổ sung | Kiến trúc module rõ (`CardGrid`, `LayerController`, `Guide`, `Terracotta`), hệ thống điều khiển cảm ứng phân lớp, guide trong app | UI dày đặc, nhiều màn hình chồng chéo; thời gian khởi động bị ảnh hưởng bởi quét plugin trên luồng chính |
| 2 | [Amethyst](https://github.com/AngelAuraMC/Amethyst-Android) | Android | LGPL-3.0 | Kế thừa Pojav nhưng tối ưu input native, zoom vùng game, hỗ trợ đa phiên bản Java | Phụ thuộc nặng vào fork native; nâng cấp Java/LWJGL thủ công |
| 3 | [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) | Android/iOS | LGPL-3.0 | Chuỗi khởi chạy JVM trên Android hoàn chỉnh, xử lý GL4ES/VirGL, quản lý runtime Java | Cấu hình phân tán, UI cũ, khó mở rộng |
| 4 | [FoldCraft (FCL)](https://github.com/FCL-Team/FoldCraftLauncher) | Android | GPL-3.0 | Chuyển đổi layout điều khiển FCL ↔ ZL2, renderer plugin, nhiều runtime Java đóng gói | Kích thước APK lớn do đóng gói nhiều runtime |
| 5 | [Hyper Launcher v3](https://github.com/ashmeet-op/Hyper_Launcher_v3) | Android | LGPL-3.0 | Hướng "Rust edition"/renderer thay thế, quản lý instance gọn, kế thừa MJLauncher | Dự án non trẻ (7 commit khi khảo sát), tài liệu kiến trúc còn mỏng |
| 6 | [Cryogenic Launcher](https://github.com/RussoViller/Cryogenic-Launcher) | Android | GPL-3.0 (kế thừa ZL2) | HUD/overlay trong game, CryoMods như hệ tiện ích mở rộng, download center tập trung | Dự án mới (77 commit), API nội bộ chưa ổn định |
| 7 | [Prism Launcher](https://github.com/PrismLauncher/PrismLauncher) | Desktop | GPL-3.0-only | Mô hình instance tách biệt tuyệt đối, quản lý nhiều tài khoản, kiểm tra Java theo phiên bản, xuất instance | Kiến trúc C++/Qt khó chuyển sang Android |
| 8 | [MultiMC](https://github.com/MultiMC/Launcher) | Desktop | Apache-2.0 (thương hiệu không được tái sử dụng) | Khái niệm instance gốc, đóng gói component, sao lưu/khôi phục | Đã ngừng phát triển tính năng mới |
| 9 | [Modrinth App](https://github.com/modrinth/code) | Desktop | GPL-3.0 (app), thương hiệu độc quyền | Đồng bộ instance với tài khoản, import từ launcher khác, quản lý nội dung theo project/version | Phụ thuộc dịch vụ Modrinth; thương hiệu không được dùng lại |
| 10 | [GDLauncher](https://github.com/gorilla-devs/GDLauncher) | Desktop | BSL 1.1 (Carbon; "source available") | Trải nghiệm tải modpack một chạm, UI danh sách trực quan | Giấy phép không phải open source tiêu chuẩn, không thể tái sử dụng mã |
| 11 | [ATLauncher](https://github.com/ATLauncher/ATLauncher) | Desktop | GPL-3.0 | Cài modpack có kiểm tra, cấu hình Java theo instance, import/export | UI desktop, không tối ưu cảm ứng |
| 12 | [HMCL](https://github.com/HMCL-dev/HMCL) | Desktop | GPL-3.0 + điều khoản bổ sung | Kho Java tự động, tải game đa nguồn, sửa lỗi tải về, quản lý tài khoản đa dạng | Không có bản Android chính thức; UI desktop |
| 13 | [XMCL](https://github.com/voxelum/x-minecraft-launcher) | Desktop | MIT | Quản lý mod tiết kiệm dung lượng (hard link/cache), kiến trúc runtime tách UI | Electron, không phù hợp trực tiếp với Android |

Nguồn giấy phép: trang GitHub của từng dự án và tệp LICENSE tương ứng (truy cập 2026-12-05).

## 2. Bài học theo nhóm

### 2.1 Quản lý instance và nội dung (Prism, MultiMC, Modrinth, XMCL)

- Instance là đơn vị độc lập: thư mục game, mods, config, Java, tham số JVM, ảnh nền riêng.
- Kiểm tra tính toàn vẹn của tệp trước khi chạy; tải lại phần hỏng thay vì tải lại tất cả.
- XMCL cho thấy giá trị của cache nội dung dùng chung giữa các instance (tiết kiệm dung lượng).
- Modrinth cho thấy giá trị của việc import instance từ launcher khác và đồng bộ danh sách nội dung.

**Áp dụng cho XOYO:** giữ mô hình instance hiện có; bổ sung kiểm tra tĩnh metadata mod và chẩn đoán trước khi chạy,
không thay đổi định dạng thư mục.

### 2.2 Khởi chạy JVM và renderer (Pojav, Amethyst, FCL, Hyper)

- Pojav/Amethyst chứng minh chuỗi JVM → LWJGL → GL4ES/VirGL chạy được trên Android.
- FCL đóng gói nhiều runtime Java; đổi lại APK rất lớn.
- Hyper thử hướng renderer/Rust; tiềm năng nhưng chưa đủ chín để XOYO phụ thuộc.
- Bài học chung: **không thêm renderer native khi chưa kiểm tra ABI, checksum, nguồn** (đúng chính sách XOYO hiện có).

### 2.3 Điều khiển cảm ứng và overlay (Zalith, Cryogenic, FCL)

- Zalith tách layout điều khiển thành module riêng, toạ độ theo tỷ lệ, có editor.
- Cryogenic đưa HUD/overlay vào game; giá trị cao nhưng chi phí hiệu năng và độ phức tạp lớn.
- FCL hỗ trợ chuyển đổi layout giữa các launcher — giảm ma sát khi người dùng chuyển nhà.

**Áp dụng cho XOYO:** chỉ mở rộng trên nền `LayerController`/`InputMap` sẵn có; không viết lại hệ điều khiển.

### 2.4 Tải về và độ tin cậy (HMCL, ATLauncher, Modrinth)

- HMCL có nhiều nguồn tải và cơ chế sửa lỗi tải; ATLauncher kiểm tra modpack trước khi cài.
- Điểm chung: hiển thị tiến trình theo từng tệp, phát hiện tệp hỏng, cho phép thử lại.

### 2.5 Hệ tiện ích mở rộng (Cryogenic, Zalith Guide)

- Plugin/tiện ích phải có hợp đồng ổn định và cách ly lỗi; nếu không sẽ kéo sập launcher.
- XOYO ưu tiên tiện ích **tĩnh, không nạp mã lạ** trước (ví dụ bộ phân tích metadata), sau đó mới xét plugin.

## 3. Khoảng trống XOYO có thể lấp

1. **Chẩn đoán trước khi chạy**: hầu hết launcher chỉ báo lỗi sau khi game crash. XOYO có thể đọc metadata mod và
   cảnh báo trùng id, thiếu phụ thuộc, sai loader *trước* khi người dùng bấm Play.
2. **Giải thích lỗi bằng ngôn ngữ người dùng**: log Minecraft vốn khó đọc; ánh xạ sang hành động cụ thể còn hiếm.
3. **Đo hiệu năng launcher (không chỉ game)**: thời gian khởi động, RAM nền, tác vụ nền.
4. **Offline-first**: quản lý mod/instance không phụ thuộc mạng; chỉ tải khi người dùng yêu cầu.
5. **Nhất quán Việt hoá**: chuỗi mới phải có bản tiếng Việt ngay từ đầu.

## 4. Giới hạn của khảo sát

- Chưa chạy thử từng launcher trên thiết bị; đánh giá dựa trên tài liệu và cấu trúc công khai.
- Chưa đo hiệu năng của các launcher khác; mọi so sánh hiệu năng trong tài liệu này chỉ mang tính định tính.
- Giấy phép có thể thay đổi; kiểm tra lại tệp LICENSE trước khi tái sử dụng bất kỳ mã nào.
