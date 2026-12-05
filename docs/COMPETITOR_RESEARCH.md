# Nghiên cứu launcher đối thủ

- Ngày khảo sát: 2026-12-05
- Phạm vi: 13 dự án theo yêu cầu, cộng thêm ghi chú về renderer và định dạng nội dung.
- Cách làm: đọc README, cấu trúc thư mục, giấy phép và các tài liệu công khai. Không chép mã nguồn.
- Mã nguồn XOYO trong đợt này **không tái sử dụng mã của dự án nào**. Các ý tưởng được viết lại từ
  nguyên lý kỹ thuật; xem [COMPETITOR_INNOVATION.md](COMPETITOR_INNOVATION.md) và
  [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

## 1. Bảng tổng hợp

| # | Dự án | Giấy phép | Nền tảng / công nghệ | Điểm mạnh đáng học | Khoảng trống với XOYO |
|---|---|---|---|---|---|
| 1 | [ZalithLauncher2](https://github.com/ZalithLauncher/ZalithLauncher2) | GPL-3.0 + điều khoản bổ sung | Android, Kotlin, Compose, Material 3, engine Pojav | Kiến trúc module rõ (`LayerController`, `InputMap`, `CardGrid`, `Guide`), renderer dạng registry, điều khiển cảm ứng có editor | Nặng, nhiều màn hình trùng chức năng; chẩn đoán lỗi dựa trên log còn đơn giản |
| 2 | [Amethyst](https://github.com/AngelAuraMC/Amethyst-Android) | MIT (theo GitHub) | Android/iOS, Java + Kotlin, backend Pojav | Hỗ trợ dải phiên bản rất rộng, renderer đa dạng, cập nhật nhanh theo snapshot | UI thiên về "chạy được"; quản lý mod/nội dung mỏng |
| 3 | [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) | LGPL-3.0 | Android/iOS, Java, JNI, LWJGL | Nền tảng JVM/JNI đã được kiểm chứng; nhiều renderer (Holy GL4ES, Zink, VirGL, MobileGlues) | Dự án đã chuyển sang Amethyst; UI cũ, không có quản lý instance hiện đại |
| 4 | [FoldCraftLauncher](https://github.com/FCL-Team/FoldCraftLauncher) | GPL-3.0 | Android, Java/Kotlin, backend Amethyst | Quản lý phiên bản kiểu HMCL, chuyển đổi layout điều khiển giữa các launcher, renderer plugin | Phụ thuộc nhiều module lớn; trải nghiệm cài đặt nặng |
| 5 | [Hyper Launcher v3](https://github.com/ashmeet-op/Hyper_Launcher_v3) | LGPL-3.0 | Android, Java + Kotlin, backend Pojav, Rust Edition | Tách `hyperbackend` (nghiệp vụ) khỏi `hyperlauncher` (UI); có Rust Edition và quản lý instance | Ghi token ra Logcat và lưu token dạng văn bản thuần — **không được lặp lại** |
| 6 | [Cryogenic Launcher](https://github.com/RussoViller/Cryogenic-Launcher) | GPL-3.0 (kèm yêu cầu ghi công trong README) | Android, fork của Zalith 2 | HUD/overlay trong game có editor, CryoMod API, download center, nhiều theme | Tính năng mở rộng chạy mã tùy ý (CryoMod) là bề mặt tấn công lớn; nhiều hiệu ứng nặng |
| 7 | [Prism Launcher](https://github.com/PrismLauncher/PrismLauncher) | GPL-3.0 | Desktop, C++/Qt | Instance tách biệt hoàn toàn, tải Java theo từng instance, xuất instance, kiểm tra mod khi khởi chạy | Không có bản Android; UI desktop |
| 8 | [MultiMC](https://github.com/MultiMC/Launcher) | Apache-2.0 (thương hiệu/tài sản riêng) | Desktop, C++/Qt | Log có thêm ngữ cảnh, thoát game kẹt, cấu hình Java theo instance | Dừng phát triển tính năng mới; không hỗ trợ Android |
| 9 | [Modrinth App](https://github.com/modrinth/code) | GPL-3.0 | Desktop, Tauri (Rust + WebView) | Tích hợp catalog Modrinth, đồng bộ cấu hình, cài kèm Sodium/Iris, khởi động nhanh | Chỉ Modrinth; không có Android |
| 10 | [GDLauncher](https://github.com/gorilla-devs/GDLauncher) | GPL-3.0 | Desktop, Electron + React | UI instance trực quan, quản lý modpack theo instance | Đã lưu trữ; Electron tốn RAM |
| 11 | [ATLauncher](https://github.com/ATLauncher/ATLauncher) | GPL-3.0 | Desktop, Java | Catalog modpack có kiểm duyệt, cài modpack có cấu hình | Không có Android |
| 12 | [HMCL](https://github.com/HMCL-dev/HMCL) | GPL-3.0 + điều khoản bổ sung | Desktop, Java/JavaFX | Tải và quản lý Java, mod loader đa dạng, xuất/nhập modpack, chạy được trên nhiều kiến trúc CPU | JavaFX không phù hợp Android |
| 13 | [XMCL](https://github.com/Voxelum/x-minecraft-launcher) | MIT | Desktop, Electron/TypeScript | Quản lý tài nguyên dùng hard link để tiết kiệm đĩa, tải song song nhiều phần, `@xmcl/semver` cho khoảng phiên bản Fabric | Không có Android; kiến trúc web/Node |

## 2. Nghiên cứu sâu bốn dự án

### 2.1 Hyper Launcher v3 — Rust Edition và tách lõi

- Hai module: `hyperbackend` xử lý đăng nhập, tải, chạy game; `hyperlauncher` chỉ UI. Ranh giới này giúp
  thay UI mà không đụng lõi.
- Rust Edition dùng engine Starling, tách khỏi luồng Java Edition; tài nguyên và âm thanh đi theo engine.
- Bài học áp dụng: XOYO giữ `StarlingEngine` tách khỏi `ZalithLauncher`, và mọi tính năng chẩn đoán
  nằm trong lớp logic thuần, không phụ thuộc Compose.
- Bài học **không** áp dụng: ghi token ra log, lưu token dạng văn bản thuần, dùng client ID cố định
  của dự án khác.

### 2.2 Cryogenic — HUD/overlay và tiện ích trong game

- HUD có nhiều bộ giao diện (Cryogenic, FCL, PojaRush), có editor, chuyển đổi từ layout launcher khác.
- CryoMod là cơ chế mở rộng chạy mã do người thứ ba cung cấp.
- Bài học áp dụng: HUD/overlay phải là lớp phủ riêng, bật/tắt được, không chặn thao tác game.
- Bài học **không** áp dụng: tải và chạy mã mở rộng không kiểm chứng. XOYO ưu tiên plugin khai báo
  dữ liệu (layout, theme) thay vì thực thi mã tùy ý; nếu làm plugin mã sau này phải có chữ ký và
  sandbox.

### 2.3 Zalith 2 — kiến trúc Android

- Compose + Material 3, module hóa theo chức năng; `InputMap` tách ánh xạ phím khỏi UI.
- Renderer là interface có cấu hình; chọn renderer có fallback.
- Điều khiển cảm ứng lưu theo tọa độ tỷ lệ, có editor kéo thả.
- Bài học áp dụng: registry + fallback (đã có trong `RendererRegistry`), layout tỷ lệ, tách logic khỏi UI.
- Rủi ro: 912 file Kotlin trong module chính, nhiều màn hình gần giống nhau. XOYO nên gộp màn hình
  và đặt logic vào package thuần có test.

### 2.4 Prism / Modrinth — quản lý instance và nội dung

- Prism: instance là thư mục riêng, mỗi instance có Java, JVM args, mod riêng; kiểm tra mod lúc khởi chạy.
- Modrinth App: một nguồn nội dung duy nhất, tải kèm mod hiệu năng, đồng bộ cấu hình giữa instance.
- XMCL: dùng hard link để nhiều instance dùng chung một file mod, giảm dung lượng.
- Bài học áp dụng: kiểm tra phụ thuộc **trước khi chạy**, dựa trên metadata của mod, không cần mạng.
  Đây là nền của tính năng Sức khỏe mod trong đợt này.

## 3. Kết luận cắt ngang

1. **Android thiếu kiểm tra phụ thuộc mod.** Prism kiểm tra lúc chạy; launcher Android hiện chỉ báo
   lỗi sau khi game crash. Đây là khoảng trống lớn nhất và phù hợp với XOYO.
2. **HUD/overlay là điểm khác biệt của launcher Android**, nhưng chỉ nên là lớp phủ dữ liệu, không
   chạy mã lạ.
3. **Quản lý Java theo instance** là tính năng bắt buộc của launcher PC; XOYO đã có, cần giữ.
4. **Chẩn đoán dựa trên log** (MultiMC, XOYO hiện tại) chỉ là một nửa bức tranh; cần thêm dữ liệu
   từ metadata mod và tài nguyên.
5. **Hiệu năng đến từ việc không làm gì**: không quét toàn bộ jar khi mở màn hình, không chạy
   animation nặng, không giữ tiến trình nền.
6. **Giấy phép:** phần lớn launcher Android là GPL-3.0; Amethyst là MIT; XMCL là MIT. Chép mã GPL
   vào XOYO là hợp lệ về giấy phép (XOYO cũng GPL-3.0) nhưng vẫn không nên chép vì khác kiến trúc
   và tạo nợ bảo trì. XOYO viết mới.

## 4. Ghi chú bảo mật và giấy phép

- Hyper v3 ghi token Xbox/XSTS/Minecraft ra Logcat và lưu token dạng văn bản thuần.
- Zalith 2 và Hyper v3 commit keystore debug và nhiều file `.so` vào repo. XOYO không dùng lại.
- Renderer của Pojav/Amethyst có giấy phép riêng (Holy GL4ES MIT, MobileGlues LGPL-2.1, Mesa MIT,
  LWJGL BSD-3). Nếu nhúng phải giữ thông báo tương ứng.
- Luật ghi công của Zalith 2 (không dùng tên, hiển thị "Unofficial Modified Version") được giữ trong
  [NOTICE.md](../NOTICE.md).

## 5. Nguồn

- GitHub: ZalithLauncher2, AngelAuraMC/Amethyst-Android, PojavLauncherTeam/PojavLauncher,
  FCL-Team/FoldCraftLauncher, ashmeet-op/Hyper_Launcher_v3, RussoViller/Cryogenic-Launcher,
  PrismLauncher/PrismLauncher, MultiMC/Launcher, modrinth/code, gorilla-devs/GDLauncher,
  ATLauncher/ATLauncher, HMCL-dev/HMCL, Voxelum/x-minecraft-launcher.
- Wiki renderer AngelAuraMC: <https://wiki.angelauramc.dev/wiki/faq/android/RENDERERS.html>
- Trang chủ Prism: <https://prismlauncher.org/> (GPL-3.0, logo CC BY-SA 4.0)
- Trang chủ MultiMC: <https://multimc.org/> (mã nguồn Apache-2.0, thương hiệu riêng)
- Cryogenic Launcher README và LICENSE (GPL-3.0, yêu cầu giữ ghi công tác giả)
- XMCL LICENSE (MIT), HMCL LICENSE (GPL-3.0 kèm điều khoản bổ sung), ATLauncher LICENSE (GPL-3.0)
