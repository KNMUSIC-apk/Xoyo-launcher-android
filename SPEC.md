# SPEC.md: hợp đồng phát triển chung cho XOYO Launcher

- Phiên bản: 0.1 (bản nháp, chờ người phụ trách duyệt)
- Ngày: 2026-11-22
- Nhánh tham chiếu: `zalith-base` tại commit `60117b7`
- Quy tắc sửa SPEC: chỉ người phụ trách dự án (con người) được duyệt thay đổi. Hai A.I đề xuất thay đổi qua mục 7.

---

## 0. Trạng thái repo (đã quét)

| Thành phần | Nội dung |
|---|---|
| Ngôn ngữ và UI | Kotlin 2.4.21, Jetpack Compose (BOM 2026.09.00), Material 3, Navigation3 1.2.0. Không dùng XML view. `res/layout/` chỉ có `player_texture_view.xml`. |
| Build | AGP 9.3.0, JDK 17, compileSdk 37 (minor 2), minSdk 26, targetSdk 34, NDK 25.2.9519653, có Rust cho `PetLib`. |
| Module Gradle | `:ZalithLauncher`, `:LWJGL` (gồm `patches`, `lwjgl-3.3.3`, `lwjgl-3.4.1`), `:LayerController`, `:ColorPicker`, `:CardGrid`, `:Terracotta`, `:InputMap`, `:Guide`, `:PetLib`. |
| Namespace (package Kotlin) | `com.movtery.zalithlauncher`. Giữ nguyên. |
| applicationId | `com.xoyo.launcher`. Bản debug có hậu tố `.debug`. |
| Branding | `ZalithLauncher/gradle.properties`: `launcher_name=XoyoLauncher`, `launcher_app_name=XOYO Launcher`, `launcher_short_name=XOYO`, `url_home`, `launcher_version_code=1`, `launcher_version_name=0.1.0`. |
| Quy mô mã | `ZalithLauncher/src/main/java`: 912 file. `ui/screens`: 169 (`content` 102, `main` 35, `game` 19, `splash` 6, gốc 7). `ui/components` 34, `ui/control` 34, `ui/theme` 23, `ui/activities` 6, `ui/base` 5, `ui/guide` 4, `ui/code_editor` 4. Logic: `game/` 351, `setting/` 33, `utils/` 44, `viewmodel/` 18. |
| Test | `ZalithLauncher/src/test/java`: 41 file. `src/test/resources`: 14 file. |
| Chuỗi | `values/strings.xml`: 1780 dòng khóa. `values-vi/strings.xml`: 1780 dòng khóa. Còn thiếu 0 khóa tiếng Việt (cập nhật sau khi gộp `ui/vi-localization`). |
| CI | `.github/workflows/xoyo-ci.yml`. Chạy khi push vào `main` và `zalith-base`, khi có PR, và thủ công với `publish=true`. |

### Điểm lệch cần biết trước khi làm

1. `docs/ARCHITECTURE.md` đã cũ. Nó mô tả các package `auth`, `renderer`, `launch`, `settings`, `touchcontrols` như đã có, nhưng code thật nằm ở `game/account`, `game/renderer`, `game/launch`, `setting`, `ui/control`. Không dùng tài liệu này làm căn cứ kiến trúc, và cần cập nhật. Tài liệu này nằm trên nhánh `main` (bản khung ban đầu), không có trên `zalith-base`.
2. Client ID Microsoft: tài liệu ghi `XOYO_MS_CLIENT_ID`, nhưng Gradle và code đọc `OAUTH_CLIENT_ID` (env, hoặc `.oauth_client_id.txt`, hoặc `oauth_client_id` trong `gradle.properties`). CI ánh xạ secret `XOYO_MS_CLIENT_ID` thành env `OAUTH_CLIENT_ID`. Trong code luôn dùng tên `OAUTH_CLIENT_ID`.
3. `addonPlatformSource` lưu dưới khóa cũ `assetPlatformSource`. Giữ nguyên để tương thích dữ liệu cũ.
4. Kho cài đặt MMKV dùng `BuildKeys.LAUNCHER_IDENTIFIER` làm ID (`setting/_MMKV.kt`), và giá trị này lấy từ `launcher_name`. Đổi `launcher_name` sẽ làm người dùng mất toàn bộ cài đặt đã lưu.
5. Có logic nằm trong file UI: `scanInstalled` (`ui/screens/content/hub/ContentCenterScreen.kt`) và `backupWorld` (`ui/screens/content/hub/WorldManagerScreen.kt`). Xem mục 6.
6. Nhánh `main` (nhánh mặc định trên GitHub) là một khung dự án khác: có module `app/`, package `com.xoyo.launcher`, không chứa code Zalith. Nếu build hoặc chạy từ `main`, bạn đang chạy sai dự án. Hãy dùng `zalith-base` hoặc nhánh tích hợp `integrate/spec-merge`.

---

## 1. Phân vai

| | A.I #1: UI/UX và tài nguyên | A.I #2: logic và lõi |
|---|---|---|
| Việc được giao | Giao diện Compose, theme, màu, icon, branding hiển thị, Việt hóa `strings.xml`. | Logic khởi chạy game, tài khoản, cài đặt, tải về, điều hướng, CI và Gradle khi được duyệt. |
| Phạm vi file | Mục 2.1 | Mục 2.2 |
| Gọi logic | Chỉ qua API đã công bố ở mục 3. | Công bố API ở mục 3 trước khi UI dùng. Không đổi chữ ký đã công bố. |

Nguyên tắc nối UI với logic: A.I #2 viết hàm backend và công bố ở mục 3 trước. A.I #1 chỉ gắn nút vào hàm đã có trong mục 3. Nếu nút cần một hàm chưa có, A.I #1 ghi yêu cầu ở mục 7 và dừng phần đó.

Người duyệt (con người) quyết định khi hai A.I xung đột, và duyệt mọi thay đổi về Gradle, native, `NOTICE.md`, `LICENSE`.

---

## 2. Phạm vi file (chốt cứng)

Quy ước: đường dẫn tính từ gốc repo. `**` nghĩa là toàn bộ thư mục con. File không nằm trong danh sách nào dưới đây là **không được sửa**. File mới phải được thêm vào SPEC trước khi tạo.

### 2.1 A.I #1 được sửa

Tài nguyên:
- `ZalithLauncher/src/main/res/drawable*/**`
- `ZalithLauncher/src/main/res/mipmap-*/**`
- `ZalithLauncher/src/main/res/values*/**` (màu, kiểu, kích thước, chuỗi). Không đổi khóa chuỗi đang được code tham chiếu, xem mục 3.5.
- `ZalithLauncher/src/main/ic_launcher-playstore.png`
- `README.md`, `README_EN_US.md`, `README_ZH_TW.md`
- `ZalithLauncher/gradle.properties`: chỉ đổi giá trị `launcher_app_name` và `launcher_short_name`. Các khóa khác thuộc mục 2.3.

Mã Compose:
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/components/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/theme/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/guide/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/code_editor/scheme/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/**`, **trừ** các file liệt kê ở mục 2.2.
- Module: `Guide/**`, `ColorPicker/**`, `CardGrid/**`
- Test: `ZalithLauncher/src/test/java/com/movtery/zalithlauncher/ui/theme/**`

Ghi chú về `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/main/AppNavigation.kt`: file này dùng chung. A.I #1 sở hữu phần giao diện (sidebar, thanh dưới, sheet "Thêm", các composable của nhóm). Ba hàm `navDestinationOf`, `navigateToDestination`, `downloadDestination`, cùng `NavDestination` và `NavGroup`, có đích là NavKey. Đổi đích điều hướng là đổi logic, nên chỉ làm khi A.I #2 đồng ý và mục 3.4 không đổi. Trong một thời điểm chỉ một A.I sửa file này, và PR ghi rõ điều đó.

Quyết định khi gộp (`integrate/spec-merge`): mục Mod trên sidebar vẫn mở danh sách mod đã cài (`ContentKind.MODS`), không chuyển thẳng sang trang tải như nhánh `fix/ui-scroll-skin-mod`. Lý do: nếu chuyển thẳng, danh sách mod đã cài không còn lối vào nào. Đường tải mod là mục "Tải mod" trong nhóm Tải về. Muốn đổi thì sửa đúng một dòng trong `navigateToDestination`, nhưng cần người duyệt ghi lại trong mục 7.

### 2.2 A.I #2 được sửa

Logic, tức toàn bộ `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/` **trừ** các đường dẫn đã giao cho A.I #1 ở mục 2.1. Ví dụ: `game/**`, `viewmodel/**`, `setting/**`, `utils/**`, `notification/**`, `keepalive/**`, `database/**`, `coroutine/**`, `bridge/**`, `contract/**`, `context/**`, `crashlogs/**`, `filemanager/**`, `legal/**`, `library/**`, `path/**`, `provider/**`, `sponsor/**`, `terracotta/**`, `components/**`.

Các file UI mà A.I #2 sở hữu, dù nằm trong thư mục giao cho A.I #1:
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/activities/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/base/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/control/**`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/code_editor/*.kt` (không gồm `scheme/`)
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/_Navigation.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/NavStateHost.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/BackStackNavKey.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/NestedNavKey.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/NormalNavKey.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/TitledNavKey.kt`
- `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/content/DownloadScreen.kt` (chứa `navigateToDownload`)

Khác:
- `ZalithLauncher/src/main/AndroidManifest.xml`
- `ZalithLauncher/src/main/res/xml/**`, `ZalithLauncher/src/main/res/layout/**` (có code tham chiếu)
- `ZalithLauncher/src/test/**`, trừ các test thuộc mục 2.1
- `.github/workflows/**`
- `docs/**`
- `NOTICE.md`: chỉ thêm mục mới, không sửa hay xóa mục cũ. Người duyệt phải xác nhận.

### 2.3 Không ai được sửa nếu chưa có phê duyệt của con người

- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/**`, `gradlew`, `gradlew.bat`
- `ZalithLauncher/build.gradle.kts`, `ZalithLauncher/proguard-rules.pro`, `ZalithLauncher/.gitignore`
- `LICENSE`, `.gitignore`, `.zcodeignore`
- `LWJGL/**`, `LayerController/**`, `Terracotta/**`, `InputMap/**`, `PetLib/**` (chưa giao, xem mục 7)
- `ZalithLauncher/src/main/jni/**`, `ZalithLauncher/src/main/jniLibs/**`, `ZalithLauncher/libs/**`

### 2.4 Quy tắc cấm

- Không sửa file ngoài phạm vi. Nếu cần, ghi vào mục 7 và dừng.
- Không đổi namespace `com.movtery.zalithlauncher` hay applicationId `com.xoyo.launcher`.
- Không đổi `launcher_name`. MMKV và tên file APK đều phụ thuộc vào nó.
- Không đổi cấu trúc `build.gradle.kts`. Không thêm, bớt hay đổi phiên bản dependency, plugin, `minSdk`, `targetSdk`, `compileSdk`, `ndkVersion`, `signingConfig` nếu chưa được duyệt.
- Không xóa tính năng người dùng đã yêu cầu. Chỉ bỏ những gì người dùng nêu tên rõ. Danh sách giữ lại ở mục 5.
- Không đổi tên, kiểu, giá trị mặc định của khóa cài đặt, lớp NavKey, tên sự kiện trong mục 3. Đổi tên làm mất back stack đã lưu và cài đặt cũ của người dùng.
- Không ghi token (Microsoft, Xbox, Minecraft), mật khẩu hay nội dung phản hồi mạng vào log. Không dùng `android.util.Log` trong module auth.
- Không yêu cầu hay lưu mật khẩu người dùng. Chỉ dùng OAuth chính thức.
- Chỉ dùng HTTPS. Không tắt xác thực chứng chỉ.
- Native library (`.so`, `.aar`, `.jar`): chỉ thêm sau khi kiểm tra ABI, checksum và nguồn gốc, và có người duyệt.
- Không commit file bí mật: `.oauth_client_id.txt`, `.store_password.txt`, `.key_password.txt`, `.curseforge_api.txt`, `xoyo_release.jks`.
- Không push trực tiếp lên `main` hoặc `zalith-base`. Mọi thay đổi đi qua nhánh và PR (mục 8).

---

### 2.5 Starling (Rust Edition): đã gỡ bỏ ngày 2026-12-04

Mục này không còn phạm vi sửa. Theo yêu cầu người dùng ngày 2026-12-04, đã xóa Starling và Rust Edition: `StarlingEngine/`, nhóm Java `io/github/juanluci/starling/`, `rust/`, `rust-res/`, `.github/scripts/make_starling_assets.py`, các job CI `starling-native` và `starling-kit`, và các chuỗi `rust_*`. PetLib (module Rust) được giữ, xem mục 7.
---

## 3. Hợp đồng UI ↔ Logic

Dự án dùng Compose nên không có `id` view. Hợp đồng gồm bốn phần: API ViewModel, sự kiện `EventViewModel`, khóa cài đặt, và lớp NavKey. Mọi tên dưới đây là **bắt buộc giữ**. Chữ ký chi tiết của những hàm không ghi đủ tham số: xem file đã nêu.

### 3.1 Sự kiện: `EventViewModel` (`viewmodel/EventViewModel.kt`)

- Gửi sự kiện: `EventViewModel.sendEvent(event: Event)`. Có thêm các extension `sendKeepScreen`, `sendToast`, `sendDLPlugin` trong cùng file.
- Người xử lý sự kiện: A.I #2 (ViewModel hoặc Activity). A.I #1 chỉ gửi.

| Nhóm | Sự kiện và tham số |
|---|---|
| Key | `Key.StartKeyCapture`, `Key.StopKeyCapture`, `Key.OnKeyDown(key: KeyEvent)` |
| Game | `Game.KeyHandle(handle: Boolean)`, `Game.SwitchIme(mode: TextInputMode?)`, `Game.RefreshSize`, `Game.OnBack`, `Game.OnResume`, `Game.ToggleScreenRecording` |
| Terracotta | `Terracotta.RequestVPN`, `Terracotta.VPNUpdateState(stringRes: Int)`, `Terracotta.StopVPN` |
| Launch | `Launch.Game(version: Version?)`, `Launch.PlayServer(version: Version, address: String)`, `Launch.PlaySave(version: Version, saveName: String)` |
| Chung | `CheckUpdate`, `ShowSponsors`, `OpenLink(url: String)`, `KeepScreen(on: Boolean)`, `ImportControls(uris: List<Uri>)` |
| Plugin | `DownloadPlugins(link: Links)`, trong đó `Links(github: String, cloudDrives: List<CloudDrive>)` và `CloudDrive(language: String, link: String)` |
| Log | `LogShare.ShareGameLog(logFile: File)` |
| Vulkan | `VulkanCheck(version: Version)` |
| Thông báo | `ShowToast(text: AndroidStringText, duration: Int)`, `OpenFileManager(rootPath: String, currentPath: String?)` |
| Hướng dẫn | `Guide.StartGuide(group: GuideKeys.Keys)`, `Guide.StartGuideOnce(group: GuideKeys.Keys)` |

Thêm hoặc bớt sự kiện: sửa mục này trước, rồi mới sửa code.

### 3.2 API ViewModel và object (UI được gọi)

- **`LaunchGameViewModel`** (`viewmodel/LaunchGameViewModel.kt`)
  - `start(activity: Activity, version: Version, exitActivity: () -> Unit, submitError: (ErrorViewModel.ThrowableMessage) -> Unit, quickPlay: QuickPlay?, skipAccountRefresh: Boolean, ensureVulkanSupported: suspend (Version) -> Boolean = { true })`
  - `tryLaunch(version: Version? = null)`
  - `quickPlaySave(version: Version, saveName: String)`
  - `tryPlayServer(address: String)`, `quickPlayServer(version: Version, address: String)`
  - `cancel()`, `confirmUnsupportedRenderer()`, `dismissUnsupportedRenderer()`
  - Flow chỉ đọc: `launchFlow`, `launchGameOperation`

- **`AccountsManager`** (object, `game/account/AccountsManager.kt`)
  - Flow chỉ đọc: `accountsFlow`, `currentAccountFlow`, `authServersFlow`, `refreshWardrobe`
  - `initialize(context: Context)`, `reloadAccounts()`, `reloadAuthServers()`, `refreshWardrobe()`
  - `performLogin(context: Context, account: Account, onSuccess, onFailed)`
  - `refreshAccount(context: Context, account: Account, onFailed: (Throwable) -> Unit = {})`
  - `setCurrentAccount(account: Account)`, `saveAccount(account: Account)`, `deleteAccount(account: Account)`, `deleteAuthServer(server: AuthServer)`
  - `loadFromProfileID(profileId: String, accountType: String? = null): Account?`
  - `isAccountExists(uniqueUUID: String): Boolean`, `isAuthServerExists(baseUrl: String): Boolean`

- **`AccountManageViewModel`** (`viewmodel/AccountManageViewModel.kt`)
  - `onIntent(intent: AccountManageIntent)`. Intent đã có gồm `ApplyLocalCapeFile(account, uri)` và `ApplyLocalCape(account, file)`.
  - Flow chỉ đọc: `loginUiState`, `profileUiState`, `operationUiState`, `effect`.
  - Factory: `create(eventViewModel: EventViewModel)`.

- **`ScreenBackStackViewModel`** (`viewmodel/ScreenBackStackViewModel.kt`)
  - Thuộc tính điều hướng: `mainScreen`, `settingsScreen`, `downloadScreen`, `downloadGameScreen`, `downloadModPackScreen`, `downloadModScreen`, `downloadResourcePackScreen`, `downloadSavesScreen`, `downloadShadersScreen`, `downloadFavoritesScreen`, `clearBeforeNavKeys`.
  - Extension `ScreenBackStackViewModel.navigateToDownload(targetScreen: TitledNavKey? = null)` trong `ui/screens/content/DownloadScreen.kt`. Thuộc A.I #2.
  - `onBack(currentBackStack: NavBackStack<E>)` trong `ui/screens/_Navigation.kt`. Thuộc A.I #2. Đây là logic dùng chung cho nút Back hệ thống và nút quay lại trên thanh trên.

- **Preset hiệu năng** (`game/performance/PerformancePresets.kt`)
  - `enum PerformancePreset { LOW, BALANCED, HIGH, EXTREME }`
  - `recommendedRamMb(preset: PerformancePreset, deviceTotalMb: Long): Int`
  - `suggestPreset(deviceTotalMb: Long): PerformancePreset`
  - `data class CustomPreset(name: String, ramMb: Int, jvmArgs: String)`
  - `parseCustomPresets(json: String): List<CustomPreset>`, `encodeCustomPresets(presets: List<CustomPreset>): String`

- **Đăng nhập skin và cape từ web** (`game/account/wardrobe/`, thuộc A.I #2):
  - `findPlayerTextures(name: String): WebPlayerTextures` (suspend). Ném `PlayerNotFoundException(name)` khi không tìm thấy.
  - `downloadWebPng(url: String, target: File): WebImageKind` (suspend, chạy IO). Link `http://` được nâng lên `https://` trước khi tải. Link khác `http`/`https` ném `IllegalArgumentException`.
  - `enum class WebImageKind { SKIN, CAPE, INVALID }`
  - Hàm mở rộng trên `File` trong `WebSkinImages.kt`: `isPngFile()`, `isCapeImage()`, `classifyPngImage(): WebImageKind`.
  - `isValidMinecraftName(name: String): Boolean`. Ngoại lệ `WebImageInvalidException`.
  - UI gọi các hàm này trong `ui/screens/content/elements/WebSkinDialog.kt`.
- **Ghi hình, sao lưu**: UI chỉ gửi `Event.Game.ToggleScreenRecording`. `ScreenRecordService` chạy ở tiến trình `:game` và không được gọi trực tiếp từ UI. `WorldBackup` (`game/world/WorldBackup.kt`, hàm `backupWorldToZip`) là logic của A.I #2.

### 3.3 Khóa cài đặt (`setting/LauncherSettings.kt`)

Lưu bằng MMKV. UI đọc bằng `LauncherSettings.<thuộc tính>.state` và ghi bằng `.save(giá trị)`. Cột "khóa lưu" là chuỗi thật ghi trong kho dữ liệu. Không đổi.

| Thuộc tính | Khóa lưu | Kiểu | Mặc định |
|---|---|---|---|
| `launcherColorTheme` | `launcherColorTheme` | enum `ColorThemeType` | `XOYO` |
| `launcherCustomColor` | `launcherCustomColor` | Int | `Color.Blue.toArgb()` |
| `launcherCustomPaletteStyle` | `launcherCustomPaletteStyle` | enum `PaletteStyle` | `TonalSpot` |
| `launcherDarkMode` | `launcherDarkMode` | enum `DarkMode` | `FollowSystem` |
| `launcherLanguage` | `launcherLanguage` | enum `AppLanguage` | `FOLLOW_SYSTEM` |
| `launcherFullScreen` | `launcherFullScreen` | Boolean | `true` |
| `launcherFestivalEffects` | `launcherFestivalEffects` | Boolean | `true` |
| `launcherSwapAnimEnabled` | `launcherSwapAnimEnabled` | Boolean | `true` |
| `launcherAnimateSpeedLevel` | `launcherAnimateSpeedLevel` | Int, 1..30 | `10` |
| `launcherActionMenuSide` | `launcherActionMenuSide` | enum `ActionMenuSide` | `END` |
| `launcherTaskMenuExpanded` | `launcherTaskMenuExpanded` | Boolean | `true` |
| `launcherSidebarExpanded` | `launcherSidebarExpanded` | Boolean | `true` |
| `launcherReducedMotion` | `launcherReducedMotion` | Boolean | `false` |
| `launcherAnimationQuality` | `launcherAnimationQuality` | enum `AnimationQuality`: `AUTO`, `HIGH`, `BALANCED`, `PERFORMANCE`. Hệ số 1.0, 0.7, 0.4; AUTO chọn BALANCED khi máy RAM thấp | `AUTO` |
| `launcherQuickActions` | `launcherQuickActions` | String, danh sách CSV | `CREATE_PROFILE,MANAGE_VERSIONS,INSTALL_MODS,INSTALL_SHADERS,INSTALL_RESOURCE_PACKS,MANAGE_WORLDS,PERFORMANCE,OPEN_GAME_FOLDER` |
| `performanceCustomPresets` | `performanceCustomPresets` | String, JSON | `[]` |
| `launcherBackgroundOpacity` | `launcherBackgroundOpacity` | Int, 20..100 | `80` |
| `launcherTextOpacity` | `launcherTextOpacity` | Int, 20..100 (từ 45 trở lên chữ rõ tối đa; dưới 45 chữ mờ dần) | `45` |
| `launcherLiquidGlass` | `launcherLiquidGlass` | Boolean | `false` |
| `launcherCustomFontPath` | `launcherCustomFontPath` | String, đường dẫn file font trong `filesDir/fonts/` (rỗng = font mặc định) | `""` |
| `launcherHomeOverviewHidden` | `launcherHomeOverviewHidden` | Boolean | `false` |
| `videoBackgroundVolume` | `videoBackgroundVolume` | Int, 0..100 | `0` |
| `backgroundBlur` | `backgroundBlur` | Int, 0..40 | `0` |
| `backgroundBlurType` | `backgroundBlurType` | enum `BackgroundBlur` | `Background` |
| `launcherLogRetentionDays` | `launcherLogRetentionDays` | Int, 1..14 | `7` |
| `gameDownloadSource` | `gameDownloadSource` | enum `MirrorSourceType` (đọc tên cũ qua `LEGACY_NAMES`) | `AUTO` |
| `addonPlatformSource` | **`assetPlatformSource`** (khóa cũ) | enum `MirrorSourceType` (đọc tên cũ qua `LEGACY_NAMES`) | `AUTO` |

Thêm khóa mới: thêm vào bảng này trước, dùng giá trị mặc định an toàn. Không tái sử dụng khóa đã từng có.

### 3.4 Điều hướng: lớp NavKey (`ui/screens/`)

Các lớp này được `@Serializable`. Tên và tham số của chúng được lưu vào back stack. Đổi hoặc xóa sẽ làm mất back stack đã lưu.

- `NestedNavKey`: `Splash`, `Main`, `Settings`, `VersionSettings(version)`, `VersionExport(version)`, `Download`, `DownloadGame`, `DownloadModPack`, `DownloadMod`, `DownloadResourcePack`, `DownloadSaves`, `DownloadShaders`, `DownloadFavorites`, và lớp có tham số `platform`, `projectId`, `classes`.
- `NormalNavKey` (sealed interface): `LauncherMain`, `GameLibrary`, `VersionsManager`, `ContentCenter(kind: ContentKind)`, `WorldManager`, `ServerHub`, `AccountManager`, `PerformanceCenter`, `SearchId`, `Favorites`, `SearchMod`, `SearchModPack`, `SearchResourcePack`, `SearchSaves`, `SearchShaders`, `Settings.Renderer`, `Versions.OverView`, `VersionExports.SelectType`, `DownloadGame.SelectGameVersion`.

Thêm lớp mới được phép. Đổi hoặc xóa lớp đã có phải sửa mục này trước.

### 3.5 Khóa chuỗi (`res/values*/strings.xml`)

- Code không được hard-code chuỗi hiển thị. Dùng `R.string.<khóa>`.
- Trước khi xóa hoặc đổi tên một khóa, A.I #1 phải `grep` toàn bộ `R.string.<khóa>` trong `java/` và `ui/` để xác nhận không còn tham chiếu.
- Mục tiêu: mọi khóa trong `values/` đều có trong `values-vi/`.

---

## 4. Native, build, CI

- Native library: mục 2.4.
- CI, `.github/workflows/xoyo-ci.yml`:
  - Job build chạy `./gradlew testDebugUnitTest assembleDebug -Darch=arm64 --stacktrace`.
  - Secret `XOYO_MS_CLIENT_ID` được truyền thành env `OAUTH_CLIENT_ID`.
  - Job build có bước kiểm tra APK: không có entry trùng tên, `apksigner verify`, `aapt2 dump badging`.
  - Chạy `gh workflow run xoyo-ci.yml --ref <nhánh> -f publish=true` để đăng pre-release. Tag có dạng `debug-<run>-<sha7>`.
- Mọi PR phải xanh CI trước khi merge.
- Cấu hình ký: `xoyo_release.jks` đặt cạnh `ZalithLauncher/build.gradle.kts`, không commit. Nếu không có file này, bản release không được ký.

---

## 5. Tính năng hiện có phải giữ

Đối chiếu với code tại commit `60117b7`, ngày 2026-11-22.

- Đăng nhập Microsoft và các loại tài khoản khác (`game/account/`).
- Menu tài khoản: chọn cape từ file (chỉ tài khoản offline), chọn skin hoặc cape từ web (`ApplyLocalCapeFile`, `ApplyLocalCape`).
- Ghi hình màn hình trong game (`Game.ToggleScreenRecording`, `ScreenRecordService`).
- Phát hiện giật hình và gợi ý preset (`StutterDetector`).
- Preset hiệu năng có sẵn và preset tùy chỉnh (`PerformancePresets`, `performanceCustomPresets`).
- Sao lưu thế giới thành zip (`WorldBackup`, `WorldManagerScreen`).
- Sidebar:
  - Chính: Trang chủ, Thư viện, Phiên bản.
  - Nội dung: Trò chơi, Mod, Modpack, Gói tài nguyên, Shader, Thế giới, Tìm kiếm theo ID, Yêu thích.
  - Tải về: Tải mod, Tải modpack, Tải gói tài nguyên, Tải shader, Tải thế giới.
  - Kết nối: Máy chủ, Tài khoản, Chơi LAN.
  - Hệ thống: Hiệu năng, Cài đặt.
  - Nút 3 gạch (ẩn/mở sidebar) nằm ở đầu sidebar. Trên thanh trên, bên phải, có thêm nút Tệp (mở trình quản lý tệp) và nút Cài đặt.
  - Các nhóm Nội dung, Tải về thu gọn thành một nút. Kết nối và Hệ thống mở sẵn. Cùng cách này áp dụng cho sheet "Thêm" trên màn hình hẹp.
  - Trong Cài đặt: sidebar ẩn để phần chỉnh sửa full màn hình, danh mục Cài đặt nằm thành hàng ngang. Thoát Cài đặt thì sidebar hiện lại.
- Nút quay lại trên thanh trên dùng `onBack`, không thoát launcher.
- Thao tác nhanh trên trang chủ (`launcherQuickActions`).
- Cài đặt ngôn ngữ, chủ đề, hiệu ứng lễ hội, giảm chuyển động (`launcherReducedMotion`).
- Import điều khiển cảm ứng (`ImportControls`).
- Thanh cuộn cho sidebar khi danh sách dài (`verticalScrollWithBar`).
- Ảnh nền theo thế hệ phiên bản trong danh sách phiên bản (`drawable-nodpi/img_ver_*.jpg`), và xem trước skin nằm bên phải hộp thoại.
- Tìm skin theo tên: link `http` từ Mojang được nâng lên `https`.
- Danh sách mod đã cài, truy cập từ mục Mod.

Đã bỏ có chủ ý, theo yêu cầu người dùng:
- Nút "Tìm và tải về" trong Trung tâm nội dung và "Tải thế giới về" trong Quản lý thế giới (commit `60117b7`).
- Nút Tải xuống trên thanh trên và thanh danh mục bên trái (từ vòng trước).

---

## 6. Nợ kỹ thuật đã biết

Không phải lỗi phải sửa ngay. Ghi để hai A.I không làm trùng hoặc làm hỏng.

- Đã xong: `values-vi` đủ khóa so với `values` (merge `ui/vi-localization`, commit `3dc88eb`).
- Đã xong: `content_install` và `world_download_action` đã xóa, sau khi `grep` xác nhận không còn tham chiếu.
- `docs/ARCHITECTURE.md` mô tả cấu trúc chưa tồn tại. Cập nhật theo code thật, và sửa tên biến client ID thành `OAUTH_CLIENT_ID` (A.I #2, người duyệt).
- Logic còn nằm trong file UI: `scanInstalled` và `backupWorld`. Chuyển sang `game/` là việc của A.I #2, và phải công bố qua mục 3. Cho đến khi chuyển, A.I #1 không đổi logic bên trong hai hàm này.
- Khóa `content_modpack_note` đã đổi nội dung để trỏ đến mục "Tải modpack" trên sidebar.

---

## 7. Yêu cầu chuyển giao và câu hỏi mở

Ghi theo mẫu: `[ngày] [A.I #n] cần: ... lý do: ...`. Người duyệt trả lời ngay dưới mục.

Câu hỏi mở cho người duyệt:
1. Menu tài khoản: người dùng nói "3 tính năng" nhưng mới nêu 2. Tính năng thứ ba là gì?
2. `PetLib` (module Rust): mục đích là gì và giao cho A.I nào? Hiện để ở mục 2.3.
3. Có chấp nhận quy trình nhánh và PR ở mục 8 không?
4. Nhánh tích hợp `integrate/spec-merge` (đã xanh CI, gồm `ui/vi-localization`, `fix/ui-scroll-skin-mod`, `feat/version-banners-skin-preview`) có nên thành `zalith-base` không?
5. Mục Mod: giữ danh sách mod đã cài (đang chọn), hay chuyển thẳng sang trang tải như nhánh `fix/ui-scroll-skin-mod`?
6. Có nên đổi nhánh mặc định `main` (khung dự án khác) để trỏ về nhánh có code Zalith không?

Yêu cầu mới, ngày 2026-11-26 (chưa có người duyệt trả lời):
- [2026-11-26] [A.I #1] cần [A.I #2]: vào launcher nhanh hơn. (a) `PluginLoader.loadAllPlugins` đang chạy trên main thread trong `MainActivity.kt` (khoảng dòng 201), quét mọi app cài trên máy. Cần chuyển sang IO, hoặc hoãn sau khi màn hình chính hiện. (b) `SplashActivity.kt` `checkState()` chạy tuần tự từng mục; cần chạy song song được thì làm. (c) `BaseScreen.kt` (dòng 140-143) chờ `awaitEnterStart` khoảng 140 ms khi chuyển từ Welcome hoặc Unpacking sang Loading; cần bỏ chờ ở màn splash. lý do: người dùng thấy loading xuất hiện chậm. Phần UI đã làm (commit 8443811): icon splash trong suốt, bỏ hiệu ứng trượt của màn loading.
- [2026-11-26] [A.I #1] cần [A.I #2]: nền riêng cho từng phiên bản. Mỗi phiên bản có một ảnh nền lưu trong thư mục phiên bản, và khi chọn phiên bản thì nền và logo trên trang chủ đổi theo. Hiện `BackgroundViewModel` và `PathManager.FILE_LAUNCHER_BACKGROUND` chỉ có một ảnh nền chung. lý do: người dùng muốn thẻ phiên bản giống ảnh tham chiếu (nền và logo theo phiên bản). Phần UI thẻ phiên bản đã làm (commit f5cd6bd) và dùng ảnh nền theo thế hệ làm mặc định.
- [2026-11-26] [Người duyệt] câu hỏi: nút icon trong `ui.components.IconButton` nay không còn vùng chạm tối thiểu 48dp (`LocalMinimumInteractiveComponentSize = 0`), nên nút 34dp và 36dp đúng kích thước đặt. Có chấp nhận không? lý do: để các nút cạnh nhau không chồng lên nhau, theo yêu cầu người dùng.
- [2026-11-26] [Người duyệt] câu hỏi: danh sách phiên bản đã cài nay dùng nút Chọn / Đã chọn thay cho RadioButton (commit f5cd6bd). Có giữ không?
- [2026-11-26] [A.I #1] cần [A.I #2]: trang tải tài nguyên theo kiểu Amber. Rail trái gồm Modpack, Mod, Shader, Resource Pack, Datapack; thanh trên có nút quay lại, loại trang, nguồn Modrinth/CurseForge và ô tìm kiếm. Phần UI chưa làm. Cần một callback chuyển loại tải (gọi `navigateToDownload` tới `downloadModScreen`, `downloadModPackScreen`, `downloadResourcePackScreen`, `downloadShadersScreen`, `downloadSavesScreen`) để rail dùng được trong `SearchAddonScreen`. lý do: rail trái phải chuyển giữa các trang tải, mà `DownloadScreen.kt` thuộc A.I #2.
- [2026-11-26] [A.I #1] cần [A.I #2]: chuyển trang bằng lò xo. `rememberTransitionSpec` trong `ui/screens/_Navigation.kt` (mục 2.2) đang dùng tween. Khi A.I #2 duyệt file này, đổi sang `XoyoMotion.soft()` trong `ui/theme/Motion.kt`. lý do: yêu cầu animation spring toàn ứng dụng.
- [2026-11-26] [Người duyệt] câu hỏi: sidebar nay vuốt ngang để mở hoặc thu gọn (ngưỡng 48dp, `AppSidebar` trong `AppNavigation.kt`). Có giữ không? lý do: thêm cử chỉ, người dùng chưa nêu cụ thể.
- [2026-11-26] [A.I #2] đã làm thay bởi Claude theo yêu cầu người dùng (A.I #2 hết token): nạp plugin song song trong splash (`SplashActivity`); kiểm tra tài nguyên song song; nền riêng theo phiên bản (`Version.getBackgroundFile`, `BackgroundViewModel`, mục menu trên thẻ phiên bản); rail loại tải nối vào `navigateToDownload` (`DownloadScreen.kt`, `DownloadTypeRail.kt`). Chưa làm: chuyển trang bằng lò xo (`SwapClock` dùng độ trễ snap để tránh chồng lớp, cần thiết kế lại có kiểm chứng trên máy); bỏ `awaitEnterStart` ở `BaseScreen` (giờ chỉ Welcome và Unpacking còn dùng, giữ để không lệch timeline chuyển trang).

- [2026-11-28] [Người duyệt] quyết định: (1) gỡ Liquid Island (trình phát nhạc, có ở PR #2) và giữ nguyên Liquid Glass; phần giao diện Liquid Island làm ảnh hưởng được khôi phục về trạng thái trước đó (commit `00089c3`, CI xanh). (2) duyệt đổi build và native để tích hợp Starling thật làm Rust Edition, phạm vi mục 2.5. lý do: yêu cầu của người dùng ngày 2026-11-28.
- [2026-11-29] [A.I #2] cần [Người duyệt] xác nhận đổi build cho Rust Edition: (a) job `build` giờ chờ `starling-native` và nhúng `libhorizon_android.so` vào APK, nên APK có engine nhưng CI chậm hơn theo thời gian build Starling; (b) lối vào cài Rust Edition là mục "Cài Rust Edition" trong menu phiên bản của thẻ, chỉ hiện khi chưa cài, vì thẻ phải giữ nguyên khi chưa cài. Người chưa có phiên bản Java nào sẽ chưa thấy mục này, vì thẻ mở màn quản lý phiên bản; cần chọn lối khác nếu muốn; (c) lần mở đầu tiên do Starling tự làm (đăng nhập Microsoft, tải từ Mojang, chuẩn bị). Engine Starling không công bố API cài đặt cho Java, nên không có thanh tiến trình kiểu Hyper. lý do: yêu cầu của người dùng ngày 2026-11-29.
- [2026-11-29] [A.I #2] đã làm: không sao chép `libhorizon_android.so` của Hyper Launcher 3 (blob 60 MB, nguồn không kiểm chứng được, mã Hyper là LGPL-3.0). Engine được build từ `StarlingEngine/` trong CI. Hàm cài của Hyper (`HorizonInstaller`) không có trong mã Starling, nên không dùng.
- [2026-11-29] [A.I #2] cần [Người duyệt] chọn màu thật cho Rust Edition: mã Starling dùng `R.color.starling_*` nhưng bộ res của Starling không có các màu đó. XOYO tự định nghĩa bảng màu tối trung tính trong `rust-res/values/starling_colors.xml`. lý do: để build qua và trang Rust Edition đọc được.
- [2026-11-29] [A.I #2] cần [Người duyệt] xác nhận: chuyển động đi qua `motionTween()` (`ui/theme/MotionQuality.kt`) thay cho `tween()` ở 19 file, trong đó có hai file thuộc A.I #2 là `ui/screens/_Navigation.kt` (`rememberTransitionSpec`) và `ui/screens/main/AppNavigation.kt` (sidebar). Chỉ đổi lời gọi, không đổi logic điều hướng. Các chuyển động lặp vô hạn (Shimmer, HotspotEditor, SplashLoadingScreen) giữ `tween()` gốc. Chưa làm: chuyển trang bằng lò xo (`XoyoMotion.soft()`), vì chưa kiểm chứng trên máy. lý do: Task 3 yêu cầu chất lượng chuyển động High/Balanced/Performance và giảm chuyển động.

- [2026-11-29] [A.I #2] cần [Người duyệt]: bộ chuẩn bị `prepare-kit.zip` và hai Java launcher native (`libstarling_java.so`, `libstarling_javac.so`) chưa có trong APK. Vì vậy nút Cài Rust Edition sẽ dừng ở bước giải nén bộ chuẩn bị trên máy (`preparer.rs` đọc `prepare-kit.zip` qua `platform::asset`). Đề xuất: CI build kit và launcher bằng JDK 25 và NDK 28.2 theo packaging/android của Starling, tải jar Minecraft 26.3 từ Mojang lúc build (như Starling làm), không commit file nhị phân. Cần duyệt: CI tải file từ Mojang lúc build. lý do: Rust Edition phải cài được trên máy.
- [2026-11-29] [A.I #2] ghi chú về thanh tiến trình kiểu Hyper: để cài trong XOYO với tiến trình, phải chạy việc chuẩn bị mà không có NativeActivity (`with_activity` và `platform` đang phụ thuộc Activity). Đây là refactor lớn của engine, không phải một hàm JNI. Hiện Cài Rust Edition dùng màn hình cài của Starling, có sẵn tiến trình tải, Java và chuẩn bị. lý do: đã duyệt sửa engine, nhưng phạm vi lớn hơn dự kiến.
- [2026-11-29] [A.I #2] việc 3 (animation): đã có AnimationQuality AUTO/HIGH/BALANCED/PERFORMANCE, motionTween và giảm chuyển động. Còn lại: chuyển trang bằng lò xo (SwapClock dùng snap có độ trễ, cần thử trên máy trước khi đổi), và đo hiệu năng trên máy thật. Bốn tween còn lại là animation lặp vô hạn, giữ có chủ đích. lý do: người dùng yêu cầu làm việc 3 trong cùng đợt.
- [2026-11-29] [A.I #2] kết quả, thay cho các dòng "chưa có prepare-kit" và "không có thanh tiến trình kiểu Hyper" ở trên: job `starling-kit` build `prepare-kit.zip`, `lowbudget.zip`, `libstarling_java.so`, `libstarling_javac.so` trong CI, APK được kiểm tra có đủ (run `46249766035`: engine, kit, build và kiểm thử đều xanh). Cài trong app có tiến trình kiểu Hyper: `RustInstaller.kt` và `RustInstallDialog.kt` gọi `xoyo_install` trong `android_lib.rs`, không cần NativeActivity. Chưa kiểm chứng trên máy thật (CI chỉ xác nhận biên dịch và nội dung APK).
- [2026-11-29] [A.I #2] cần [Người duyệt] xác nhận khi chạy trên máy: (a) bước tải file game trong app không đăng nhập Microsoft (Starling vẫn đăng nhập khi chơi); (b) `libc++_shared.so` lấy từ CMake của app, không copy từ kit; (c) tiến trình chạy trong app, nên app phải mở đến khi cài xong (dialog không đóng được); (d) đường dẫn tài nguyên `.local/horizon-client/26.3` giả định game chạy trong thư mục riêng của app, không phải thư mục chia sẻ.
- [2026-11-29] [A.I #2] đã làm: chế độ PERFORMANCE và giảm chuyển động không lặp shimmer (`MotionSpec.loops`, có test). Chưa làm: chuyển trang bằng lò xo (`XoyoMotion.soft()`) và đo hiệu năng, cả hai cần máy thật để kiểm chứng.
- [2026-11-29] [A.I #2] lệch commit: NOTICE ghi `0e5bb58`, nhưng các file vendor thêm (`mods/horizon/src/test/java`, `tools/build_android_exporters.py`, `packaging/android/native/java_launcher.c`, `packaging/lowbudget/pack`) lấy từ `97dd365`, đã kiểm tra khớp với bản vendor. Cần xác nhận commit nào là đúng.
- [2026-11-29] [Người duyệt] yêu cầu: chỉ lấy phiên bản Minecraft Rust, giao diện và launcher vẫn là XOYO, không ghép thêm launcher của Starling. Lối cài Rust chuyển từ menu thẻ phiên bản trên trang chủ sang đầu trang tải phiên bản game (`SelectGameVersionScreen`, luồng Tải về), thành `RustEditionDownloadCard`. Mục menu cũ bị gỡ. Thẻ chỉ hiện ở luồng tải, không hiện ở luồng chỉnh sửa phiên bản. Chip Rust trên thẻ trang chủ vẫn hoạt động như cũ. lý do: người dùng muốn chỗ tải Rust nằm cùng các phiên bản khác.
- [2026-11-29] [A.I #2] ghi chú: `LauncherActivity` của Starling không export, không có intent LAUNCHER, không icon riêng. Nó chỉ là màn trong suốt để khởi động lại tiến trình game (`StarlingActivity.restart`). Không có màn chọn game nào của Starling lộ ra cho người dùng.
- [2026-11-29] [A.I #2] nguyên nhân "Preparing the game" khi bấm chơi: Starling đọc tài nguyên ở thư mục game (bộ nhớ chung nếu app được cấp quyền, không thì filesDir), còn bản cài trong app ghi vào filesDir. Thiếu tài nguyên ở thư mục game, Starling tự chuẩn bị lại. Đã sửa: cài và kiểm tra cùng thư mục game (`RustEdition.gameFolder`, cùng quy tắc với `game_folder` của engine), và `RustEdition.launch` ghi yêu cầu chơi (`launcher-play`) để vào game thẳng, không qua màn launcher. Chưa kiểm chứng trên máy thật.
- [2026-11-29] [A.I #2] chưa làm, yêu cầu của người duyệt: (1) Rust Edition có điều khiển và nút cài đặt hiện FPS như Java Edition; (2) nút Launcher trong game về launcher XOYO, không về Starling. Cần thiết kế riêng: overlay XOYO trên cửa sổ Starling kèm cầu nối input qua engine, hoặc host game mới của XOYO. Phải chạy thử trên máy thật.
- [2026-11-29] [A.I #3] đã làm theo "Hãy làm": bỏ nút Launcher (hub, menu tạm dừng, màn chính), bỏ rung khi phá block, giữ rung khi tách stack. Chưa kiểm chứng trên máy thật.
- [2026-11-29] [A.I #3] vẫn chưa làm: điều khiển XOYO và nút cài đặt hiện FPS trong Rust Edition. Engine chưa có kênh nhập riêng cho app (kênh điều khiển hiện chỉ dành cho agent, bị ràng buộc bởi "No AI"), và lớp phủ XOYO (LayerController) là Compose, chưa có cách gắn vào NativeActivity. Cần làm từng bước và thử trên máy thật.
- [2026-11-29] [A.I #3] đã làm, người duyệt đồng ý "làm cả bước 1 + 2": lớp phủ điều khiển XOYO cho Rust Edition. Kotlin: `RustInput.kt` (bảng đổi tên GLFW của bố cục sang token Minecraft của engine, gửi qua JNI), `RustControlOverlay.kt` (một cửa sổ `WindowManager` `TYPE_APPLICATION_PANEL` chứa `ControlBoxLayout` với `EventHandler`, cộng nút "XOYO" ở góc là cửa sổ thứ hai luôn chạm được để tắt/mở lớp phủ; kéo ở chỗ trống gửi `look`), `StarlingActivity.onResume` gọi `install`. Engine: `xoyo_input.rs` (hàng đợi sự kiện và cờ), các hàm JNI `RustInput_*` trong `android_lib.rs`, `Game::xoyo_input` trong `mobile_controls/mod.rs` gọi `android_custom_token_edge` (phím và chuột đi đúng đường của nút cảm ứng sẵn có), `turn_player` cho camera, `Overlay::Fps` cho FPS; `mobile_controls_enabled` và `mobile_draw` tắt khi lớp phủ bật. FPS: chip "FPS" trong lớp phủ, không thêm khóa cài đặt nào.
- [2026-11-29] [A.I #3] chưa kiểm chứng và còn thiếu: (a) CI (run `46318912525`) đỏ ở `compileDebugKotlin` vì `ControlSettings.controlLayout.state` là getter `@Composable`; đã đổi sang `getValue()`, xem dòng kết quả CI bên dưới; (b) chưa thử trên máy thật: độ nhạy xoay camera dùng hệ số cố định theo pixel 1080p (ghi `shortcut` trong `xoyo_input`), lớp phủ có ăn chạm của cửa sổ NativeActivity hay không, và cửa sổ panel có hiện trên mặt game không, chỉ biết khi chạy; (c) `launcher_event` của bố cục (mở menu, đổi bàn phím, cuộn) chưa nối; menu của engine mở bằng phím ESC trong bố cục, và muốn dùng menu engine thì tắt lớp phủ bằng nút "XOYO"; (d) trạng thái FPS không lưu qua lần chạy (lớp phủ đặt lại về tắt mỗi lần bật); (e) đổi nhãn "FPS"/"XOYO" sang `res/values` là việc của A.I #1.
- [2026-11-29] [A.I #3] kết quả CI cho lớp phủ điều khiển XOYO (run `46318912525`, commit `e460c1a`): job `starling-kit` và `starling-native` (`libhorizon_android.so`) xanh; job `build` đỏ ở `compileDebugKotlin` với đúng hai lỗi, cả hai ở `RustControlOverlay.kt` (`ControlSettings.controlLayout.state` là getter `@Composable`, không dùng được ngoài Compose). Đã đổi sang `ControlSettings.controlLayout.getValue()` như `ControlManager`. Run `46321084588`: `compileDebugKotlin` qua (chỉ còn cảnh báo), nhưng `compileDebugJavaWithJavac` đỏ ở `StarlingActivity.java` (`RustControlOverlay` là Kotlin `object`, Java phải gọi qua `.INSTANCE`). Đã sửa. Run `46323385308` (commit `1b4beda`): `starling-native`, `starling-kit`, `build` và kiểm thử đều xanh, APK được kiểm tra hợp lệ để cài (job "Đăng APK lên GitHub Release" bị bỏ qua vì `publish=false`). Chưa có kết quả chạy trên máy thật.
- [2026-11-29] [A.I #3] đề nghị [Người duyệt] duyệt phần thêm của mục 2.5 (điều khiển XOYO trong Rust Edition): lớp phủ Compose dùng lại `LayerController.ControlBoxLayout`, chỉ thay `EventHandler`; đặt trong một cửa sổ `WindowManager` riêng trên cửa sổ NativeActivity, không dùng `addContentView`, để cửa sổ game vẫn nhận chạm của engine khi lớp phủ tắt. Nhập điệu đi qua hàng đợi mới `xoyo_input` rồi bơm vào `handle_window_event_inner`, không đi qua kênh agent. FPS: nút cài đặt trong lớp phủ đổi `Overlay::Fps` có sẵn. Ngược lại, engine phải tắt điều khiển cảm ứng của Starling khi lớp phủ XOYO bật. lý do: đây là đường còn lại để có cùng layout như Java Edition mà không viết lại bộ điều khiển trong engine. Rủi ro: chưa kiểm chứng trên máy thật, và phiên này không có `cargo`/JDK/`gh`, nên CI là chỗ kiểm duy nhất; độ trễ input và việc lớp phủ có ăn chạm của cửa sổ game hay không chỉ biết được khi chạy thật.
- [2026-11-30] [A.I #3] đã sửa lỗi "Cài đặt lỗi: Cannot activate resources: Cross-device link (os error 18); previous resources preserved" khi cài Rust Edition. Nguyên nhân: `preparer_install.rs::activate` gọi `fs::rename` để đưa thư mục tài nguyên đã chuẩn bị (trong `filesDir`, bộ nhớ riêng của app) sang thư mục game của Starling; khi app có quyền MANAGE_EXTERNAL_STORAGE, thư mục game là `/storage/emulated/0/Starling` (mount FUSE khác thiết bị), nên rename bị EXDEV. Sửa: thêm `move_dir` — rename như cũ, riêng EXDEV (os error 18) thì chép cây thư mục rồi xoá bản nguồn (có test chạy thật đường chép qua `/dev/shm` trên Linux). Đánh đổi: lần cài đầu trên bộ nhớ chia sẻ cần đủ chỗ cho hai bản tài nguyên cùng lúc (bản đang chép và bản nguồn), và tốn thêm thời gian chép. Chưa thử trên máy thật.
- [2026-11-30] [A.I #3] tối ưu hiệu năng Java Edition, hai chỗ, cả hai **chưa đo FPS trên máy thật**: (a) `game/performance/PerformancePresets.kt`: bỏ ba tham số kiểu "Aikar" của máy chủ (`InitiatingHeapOccupancyPercent=15`, `MaxTenuringThreshold=1`, vùng trẻ ép 30–40%), vì trên điện thoại chúng làm G1 đánh dấu đồng thời liên tục, đẩy vật thể lên vùng già sớm và kéo dài mỗi lần thu gom vùng trẻ — đúng là những cú khựng; thay bằng vùng trẻ 20–40% co giãn theo `MaxGCPauseMillis`, ngưỡng IHOP mặc định, `G1ReservePercent=15`, `G1MixedGCCountTarget=8`, thêm `PerfDisableSharedMem`; (b) `game/launch/GameLauncher.kt`: bật `mesa_glthread=true` cho renderer Mesa (Kopper Zink, VirGL, Panfrost, Freedreno, renderer plugin), để Mesa ghi và gửi lệnh GL ở luồng riêng — Mesa đã bật mặc định cho launcher Minecraft chính thức và báo khoảng 30% trên Linux, còn trên điện thoại phần dịch GL sang Vulkan/GLES mới là chỗ tốn CPU. Nếu máy nào bị lỗi hình thì bỏ đúng dòng đó. lý do: người dùng báo Java Edition còn lag và drop.
- [2026-11-30] [A.I #3] kết quả CI cho hai thay đổi trên (run `46534520815`, commit `c555b4d`): `starling-native` (`libhorizon_android.so`), `starling-kit`, job `build` và kiểm thử đều xanh; job đăng Release bỏ qua vì `publish=false`. CI chỉ xác nhận biên dịch và unit test: chưa có bản chạy trên máy thật để thử cài Rust Edition trong thư mục chia sẻ hay đo FPS của Java Edition.
- [2026-12-01] [A.I #3] đã làm theo yêu cầu người dùng "Khi ấn khởi chạy vô thẳng game không cần vô giao diện starling; bố cục nút ảo còn hơi lệch". (a) Vào thẳng game: `StarlingActivity.EXTRA_XOYO_DIRECT` (do `RustEdition.launch` gửi) — `onCreate` ghi `launcher-play` và xoá `launcher-open` trước khi game thread khởi động, vì yêu cầu chơi của XOYO phải thắng yêu cầu mở launcher còn sót của chính Starling; `onNewIntent` xử lý trường hợp thứ hai: tiến trình đang chạy màn launcher của Starling (`launchMode=singleTask` giữ activity cũ), engine không thể khởi động game sau launcher trong cùng một tiến trình, nên `restart()` cho tiến trình mới vào thẳng game như nút Play của engine. (b) Lớp phủ điều khiển chỉ bật khi engine báo đã vào game: `android_lib.rs::start` gọi `StarlingActivity.xoyoGameStarted()` — hàm `start` đó chỉ chạy ở đường vào game, màn launcher kết thúc tiến trình trước khi tới đó — nên lớp phủ không còn nằm trên màn launcher (đó là lý do ảnh chụp thấy hai bộ điều khiển chồng nhau: điều khiển của launcher Starling và bố cục XOYO). (c) Lệch bố cục: bỏ `FLAG_LAYOUT_IN_SCREEN` khỏi cửa sổ panel của lớp phủ, để cửa sổ nằm trong khung cửa sổ game (khung đã trừ vùng camera cutout và phần viền khi game đặt tỉ lệ khung hình) thay vì phủ cả màn hình. Sửa engine trong `android_lib.rs` (file đã duyệt ở mục 2.5) là phần gọi `xoyoGameStarted`, **chờ người duyệt**. Chưa kiểm chứng trên máy thật: chưa biết `onNewIntent` có được gọi khi màn launcher đang mở, lớp phủ có hiện đúng ngay khi vào game, và độ lệch còn lại sau khi bỏ cờ là bao nhiêu. Nếu lớp phủ không hiện, kiểm tra `xoyoGameStarted` trong logcat; nếu lệch vẫn còn thì bỏ cờ là thay đổi một dòng trong `RustControlOverlay.baseFlags`.
- [2026-12-01] [A.I #3] kết quả CI cho thay đổi trên (run `46626017301`, commit `02e5697`): `starling-native` (`libhorizon_android.so`, tức là `xoyo_game_started` trong `android_lib.rs` biên dịch được), `starling-kit` và job `build` (biên dịch Kotlin/Java + `assembleDebug` + APK hợp lệ) đều xanh; job đăng Release bỏ qua vì `publish=false`. Lần chạy đầu đỏ ở unit test có sẵn `BatchDownloaderE2ETest > aborts batch early on consecutive systemic failures` (`assertTrue(batch.lastRunFailures.isNotEmpty())`, 0,015 giây) — test của bộ tải xuống, không liên quan thay đổi này và không sửa gì; chạy lại job lỗi (attempt 2) thì xanh. CI chỉ xác nhận biên dịch: chưa có máy thật để thử xem bấm Chơi có vào thẳng game không, `onNewIntent` có được gọi khi màn launcher đang mở không, và lớp phủ còn lệch hay không.
- [2026-12-01] [A.I #3] đã làm theo yêu cầu người dùng "không ấn được nút, không mở được chuột ảo, thay chữ Starling thành XOYO trên màn khởi động, nút bên trái bị lệch". (a) Nút không ấn được: `RustControlOverlay.onLayoutEvent` chỉ nhận `ClickEvent.Type.Key` có trong bảng GLFW, nên mọi nút của bố cục là `LauncherEvent` (đánh/đặt, chuột trái/phải/giữa, cuộn) và mọi token engine ghi thẳng ("mouse.virtual.toggle") đều bị bỏ — bấm không có gì xảy ra. Đã thêm `RustInput.tokenFor` để đổi cả hai kiểu sự kiện sang token engine (nút chuột qua bảng GLFW, cuộn qua token `mouse.scroll.up/down`, token engine đi thẳng). (b) Chuột ảo không mở được: hai lý do — token "mouse.virtual.toggle" bị bỏ như trên, và cài đặt `virtual_mouse_enabled` của engine mặc định tắt nên nút đó thoát ngay. Đã sửa trong `mobile_controls/mod.rs`: nút bật thì cài đặt bật theo (hiện trong options của engine như mọi công tắc khác), và khi con trỏ ảo đang bật thì kéo trên bố cục di chuyển con trỏ (`xoyo_pointer`, GUI pixel của engine) thay vì xoay camera. (c) Chữ trên màn khởi động: `android_control_theme.rs` đổi "Starling" thành "XOYO" (file engine mới, **chờ người duyệt**). (d) Lệch nút bên trái: cửa sổ lớp phủ là cửa sổ game, mà engine đặt lại kích thước cửa sổ game theo tỉ lệ khung hình và vùng camera cutout, nên bố cục (thiết kế trên cả màn hình trong trình soạn) bị co và dời vào trong. Lớp phủ giờ vẽ bố cục theo toạ độ cả màn hình rồi dời vào cửa sổ (`getRealSize` + `getLocationOnScreen`), nên nút ở mép đứng đúng chỗ đã đặt. Chưa kiểm chứng trên máy thật: chưa biết bố cục của người dùng có nút nào là `LauncherEvent`, chuột ảo có hiện và di chuyển đúng không, và mép có còn lệch không. Nếu chuột ảo hiện mà không di chuyển, xem `xoyo_pointer`; nếu mép vẫn lệch, kiểm tra `getLocationOnScreen` của decor trong logcat.

- [2026-12-04] [A.I] làm theo yêu cầu người dùng "REMOVE RUST / STARLING": xóa Starling và Rust Edition như mục 2.5, gỡ khóa `launcherHomeEdition` (mục 3.3), khôi phục trang chủ và trang chọn phiên bản về trạng thái trước Rust Edition, bỏ hai job CI Starling và các bước APK kiểm tra Starling, bỏ mục Starling trong NOTICE.md. Giữ PetLib: đây là module Rust cho animation model skin ở sảnh, tính năng người dùng yêu cầu ở vòng trước. Chưa được kiểm chứng: build CI, cài APK trên máy, và toàn bộ số đo hiệu năng (xem `docs/PERFORMANCE.md`).
- [2026-12-04] [A.I] kết quả CI cho `bce0efb` (run `47213440160`, chạy lại job một lần vì lỗi mạng tải plugin Gradle): xanh. APK debug arm64: 267M (baseline `46658840338`) → 212M. Các số thời gian, RAM, CPU, frame và rò rỉ vẫn NOT TESTED vì chưa có máy thật. Chi tiết trong `docs/PERFORMANCE.md`.
- [2026-12-04] [A.I] làm 4 việc người dùng yêu cầu: (1) lớp phủ hiệu năng trong game: thêm công tắc CPU và GPU, công tắc xếp dọc, thanh chỉnh kích thước, dòng ghi chú "Một số chỉ số... sẽ tự ẩn"; số liệu lấy từ `DeviceStats` có sẵn, mục nào máy không đo được sẽ ẩn (CPU %: /proc/stat; CPU/GPU °C: thermal zone theo loại `cpu`/`gpu`; GPU %: kgsl `gpubusy`, máy khác thường bị SELinux chặn nên mục này ẩn). Thời gian khung hình là 1000/FPS, không đo trực tiếp. (2) chọn nhiều mod/tài nguyên trong trang tải (checkbox trên thẻ, thanh nổi "Tải N mục đã chọn", tải tuần tự) và thu gọn thẻ để xem nhiều hơn; chưa rõ chính xác màn nào "chỉ thấy 3", cần người dùng chỉ rõ. (3) khung Phiên bản Minecraft ở Tổng quan dùng ảnh nền riêng của phiên bản (đặt trong menu 3 chấm); chỉ hiện ảnh, chưa hỗ trợ video. (4) icon thanh bên trở lại dấu 3 gạch; icon sét giữ cho nút trong game (`ic_menu_zap`). Chưa được kiểm chứng: build CI, chạy trên máy, FPS drop, và các số hiệu năng. Chưa push.
- [2026-12-12] [SPEC] người dùng yêu cầu sảnh mới: khung skin, tài khoản và phiên bản đặt giữa màn hình (theo ảnh 3 và ảnh 1), nền sau skin là ảnh 2 (`img_skin_background.jpg`, đổi bằng nút bút góc phải). Người dùng đã chọn: nền riêng cho khung skin, danh sách phiên bản cuộn bên trong khung. Quyết định mặc định đã làm (có thể đổi): (a) bỏ tính năng kéo thẻ sang trái/phải vì khung đã đặt giữa; (b) khối Tổng quan bên trái thu theo phần còn lại, không đè lên khung giữa. Không thêm khóa cài đặt mới: nền skin lưu thành file `skin_background.file` (`PathManager.FILE_SKIN_BACKGROUND`, `BackgroundViewModel.importSkinBackground`/`clearSkinBackground`), nên mục 3.3 không đổi. Chưa kiểm chứng trên máy: bố cục ở màn hình hẹp, chồng lớp với khối Tổng quan, và độ đọc của tên trên ảnh nền.
- [2026-12-12] [A.I #1] đã làm theo yêu cầu người dùng: bỏ hẳn khung "Phiên bản Minecraft" cũ (chip Java Edition và nút Khởi chạy) ở góc dưới bên trái sảnh; banner skin, dòng tài khoản và danh sách phiên bản giờ chiếm toàn bộ phần nội dung. Giữ nguyên sidebar, thanh trên, bốn `GuideKeys.Main.Step.*`, mọi hành động (chọn tài khoản, chọn phiên bản, Chơi, cài đặt, nút bút đặt/bỏ nền skin), khóa cài đặt và NavKey. Nhãn "bản không chính thức" chuyển xuống dưới nút "Cài game mới" để không đè lên danh sách. Ảnh mẫu là cửa sổ máy tính, nên tỉ lệ được thu theo chiều rộng điện thoại: banner 42% chiều cao, danh sách 58%, dòng tài khoản rộng 45% (200–320dp) và chỉ đè 8dp lên mép banner. Không thêm chuỗi mới. Chưa kiểm chứng trên máy: bố cục màn hình hẹp, chồng lớp của pill tài khoản với banner, thanh cuộn, và độ đọc của nhãn trên nền sáng hoặc tối.
- [2026-12-12] [A.I #1] người dùng báo tỉ lệ sảnh bị lệch. Nguyên nhân: banner lấy 42% chiều cao, nên trên cửa sổ rộng và thấp banner dẹt còn khoảng 6:1 và model skin bị cắt. Đã đổi: chiều cao banner tính theo chiều rộng (chia 3, tức khoảng 3:1), chỉ chặn ở 55% chiều cao khi màn hình quá thấp, sàn 140dp; danh sách phiên bản lấy phần còn lại (`weight(1f)`) và vẫn cuộn. Pill tài khoản giữ nguyên 45% (200–320dp), đè 8dp. Không đổi hành động, khóa cài đặt, NavKey hay chuỗi. Chưa kiểm chứng trên máy: cần xem lại trên máy thật, nhất là màn hình dọc hẹp và lúc danh sách có nhiều dòng.
- [2026-12-12] [A.I #1] người dùng gửi lại ảnh: tỉ lệ vẫn sai. Đo trên ảnh (cửa sổ 1634x766, mật độ khoảng 2): banner cao 182dp vì bị chặn ở 55% chiều cao, còn model Steve bị phóng to quá cỡ và cắt ngang thân. Nguyên nhân chính: `PetLib` phóng model theo chiều rộng khung (`render.rs`: `let scale = width / 44.`), mà khung model lại rộng bằng cả banner. Đã sửa: khung model giờ rộng 1.35 lần chiều cao của nó (thấy toàn thân), và banner nới mức chặn từ 55% lên 58% chiều cao. Không đổi hành động, khóa cài đặt, NavKey hay chuỗi. Chưa kiểm chứng trên máy: chưa build và chưa xem lại ảnh chụp sau khi sửa.
- [2026-12-12] [A.I #1] người dùng báo pill tài khoản vẫn che gần hết chân model skin. Nguyên nhân: pill đặt `Alignment.BottomCenter` rồi `offset(y = 8.dp)`, nên phần lớn pill nằm bên trong banner và đè lên thân model. Đã sửa: đặt pill `Alignment.TopCenter` với `offset(y = bannerHeight - 8.dp)`, nên chỉ 8dp pill đè vào mép dưới banner và phần còn lại treo xuống dưới; tăng khoảng cách sau banner từ 16dp lên 32dp để pill không đè lên đường ngăn cách. Không đổi hành động, khóa cài đặt, NavKey hay chuỗi. Chưa kiểm chứng trên máy: chưa xem ảnh chụp sau khi sửa.
- [2026-12-12] [A.I #1] người dùng yêu cầu thêm animate cho từng tính năng và cải thiện animate launcher. Làm một đợt nhỏ trong phạm vi UI sảnh và helper dùng chung, không đổi logic: (a) `ui/components/MotionEffects.kt` (file mới trong `ui/components/**`): `Modifier.staggeredEntrance(index)` hiện dần và trượt 12dp, mỗi mục trễ 40ms, dùng `motionTween`. Nhấn co dùng `Modifier.pressScale(source, enabled)` có sẵn trong `ui/theme/Motion.kt`, không tạo bản mới. (b) Sảnh: nền skin chuyển mờ dần bằng `Crossfade` 420ms khi đổi ảnh hoặc khi ảnh tải xong; dòng phiên bản đổi màu viền và nền 220ms, nhấn co 0.985, nút Chơi co 0.97, danh sách phiên bản hiện lần lượt; mũi tên ▾ tài khoản xoay 180° khi mở menu. Mọi chuyển động đi qua `motionTween` và `MotionPrefs` nên tôn trọng mức chất lượng và công tắc giảm chuyển động. Không đổi `_Navigation.kt` (thuộc A.I #2, còn snap và SwapClock), không đổi `MotionQuality.kt`, không thêm khóa cài đặt. Chưa làm: chuyển trang trong `_Navigation.kt` sang spring, animate sidebar và các màn hình khác; cần người duyệt nếu muốn đụng `_Navigation.kt`. Chưa kiểm chứng: chưa build trên CI và chưa xem trên máy.
---

## 8. Quy trình làm việc

1. Đọc SPEC trước khi sửa code. Nếu việc cần đổi mục 2 hoặc mục 3, đề xuất đổi SPEC trước bằng một PR riêng với tiền tố commit `[SPEC]`. Người duyệt merge, rồi mới làm code.
2. Đặt tên nhánh: A.I #1 dùng `ui/<mô-tả>`, A.I #2 dùng `logic/<mô-tả>`. Merge vào `zalith-base` qua PR.
3. Tiền tố commit bắt buộc: `[UI]`, `[LOGIC]`, `[SPEC]`.
4. Trước khi mở PR: `./gradlew testDebugUnitTest assembleDebug -Darch=arm64` phải xanh. Mô tả PR liệt kê file đã sửa và xác nhận không chạm ngoài mục 2.
5. Khi cả hai A.I cần cùng một file ở mục 2.1 (`AppNavigation.kt`): báo nhau qua mục 7 trước khi sửa. Chỉ một người sửa tại một thời điểm.
6. Khi không chắc: dừng, ghi mục 7, không đoán.

---

## 9. Phân công và cách tạo một kết quả chung

Lý do: trước đây mỗi A.I đẩy công việc lên một nhánh riêng, nên APK của từng nhánh chỉ có phần việc của một bên. Từ nay chỉ có một nhánh chính và một kết quả cho mỗi lần phát hành.

### 9.1 Quy tắc

1. Nhánh chính duy nhất là `zalith-base`. APK phát hành chỉ được tạo từ nhánh này.
2. Mỗi A.I làm việc đã được giao ở mục 9.2, trên nhánh tạm ngắn (`ui/<việc>` hoặc `logic/<việc>`), bắt đầu từ `zalith-base` mới nhất.
3. Trước khi mở PR, nhánh tạm phải được đồng bộ với `zalith-base` (merge `zalith-base` vào nhánh tạm), và CI của nhánh tạm phải xanh.
4. PR chỉ được merge vào `zalith-base` khi CI xanh và không chạm file ngoài phạm vi mục 2 của A.I đó.
5. Không giữ kết quả trên nhánh riêng. Việc đã merge thì xóa nhánh tạm.
6. Sau mỗi lần merge, tạo lại APK từ `zalith-base` bằng `gh workflow run xoyo-ci.yml --ref zalith-base -f publish=true`.

### 9.2 Phân công

| Việc | Người làm | Trạng thái | Nhánh gốc đã merge | Phạm vi file |
|---|---|---|---|---|
| Việt hóa 318 khóa; xóa `content_install`, `world_download_action` | A.I bên kia (UI) | Đã merge | `ui/vi-localization` | mục 2.1 |
| Ảnh nền theo thế hệ phiên bản; xem trước skin bên phải | A.I bên kia (UI) | Đã merge | `feat/version-banners-skin-preview` | mục 2.1 |
| Thanh cuộn sidebar | A.I bên kia (UI) | Đã merge | `fix/ui-scroll-skin-mod` | mục 2.1 |
| Tìm skin theo tên: nâng `http` lên `https`; ảnh skin và cape | A.I bên kia (logic) | Đã merge | `fix/ui-scroll-skin-mod`, `feat/version-banners-skin-preview` | mục 2.2, `game/account/wardrobe/` |
| Ghi hình, giật hình, sao lưu thế giới, nút quay lại, nhóm Tải về | Claude | Đã có trên `zalith-base` | `zalith-base` | mục 2.1, 2.2 |
| Tích hợp, kiểm tra hợp đồng, SPEC, tạo APK | Claude | Đã làm | `integrate/spec-merge` đưa lên `zalith-base` | mục 3, 9 |

Việc tiếp theo: người duyệt ghi vào bảng này trước khi giao. Một việc chỉ được bắt đầu khi đã có dòng trong bảng.

### 9.3 Kết quả chung

- Nhánh: `zalith-base`, đưa lên từ `integrate/spec-merge` bằng fast-forward (không ghi đè lịch sử).
- APK: xem mục Releases trên GitHub, tag có dạng `debug-<run>-<sha7>`. Mỗi APK là kết quả của mọi việc đã merge tại thời điểm đó.

---

## Phụ lục A: cấu trúc đã quét (commit `60117b7`)

```
/
├── ZalithLauncher/          app chính (Compose, Kotlin, JNI)
│   ├── src/main/java/com/movtery/zalithlauncher/
│   │   ├── game/            351 file: account, launch, download, version, renderer, record, performance, world, ...
│   │   ├── ui/              screens 169, components 34, control 34, theme 23, activities 6, base 5, guide 4, code_editor 4
│   │   ├── setting/         33 file (LauncherSettings, MMKV)
│   │   ├── viewmodel/       18 file
│   │   └── utils/           44 file
│   ├── src/main/res/        drawable*, mipmap-*, values* (vi, en, ar, es, ja, ko, ru, zh, ...), layout (1 file), xml
│   ├── src/main/jni/        80 file (C, H, mk, cpp; ndk-build)
│   ├── src/main/jniLibs/    43 file
│   ├── src/test/            41 file test, 14 file resource
│   └── libs/                .aar và .jar (lwjgl, mobileglues, sdl, openal, opennbt, ...)
├── LWJGL/                   94 file (patches, 3.3.3, 3.4.1)
├── LayerController/         58 file
├── PetLib/                  30 file (có Rust)
├── Guide/                   26 file
├── CardGrid/, ColorPicker/, InputMap/, Terracotta/
├── docs/                    ARCHITECTURE.md (cũ, xem mục 0), research/
├── .github/workflows/       xoyo-ci.yml
└── settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradle.properties
```
