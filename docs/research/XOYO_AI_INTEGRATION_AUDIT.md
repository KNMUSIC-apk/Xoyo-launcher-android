# XOYO AI — khảo sát tích hợp và thiết kế an toàn

## Trạng thái / giới hạn

Khảo sát tĩnh có chọn lọc tại `8777f9d`, không phải kiểm toán từng dòng hay kiểm thử bảo mật toàn repo. Thiết kế dưới đây là đề xuất; **chưa có kết nối AI, tool registry, approval engine hoặc UI mới**. Một bộ phân loại crash theo quy tắc, độc lập và chỉ nhận chuỗi, đã được thêm tại `crashlogs/diagnostics/CrashEvidenceAnalyzer.kt`; chưa nối vào ứng dụng, chưa phải AI, không thu thập log hoặc chạy khi game crash. Không có số đo thiết bị và không khẳng định API nào đã sẵn sàng an toàn để AI gọi. Báo cáo tổng quan repository: [XOYO_RUST_ARCHITECTURE_AUDIT.md](XOYO_RUST_ARCHITECTURE_AUDIT.md).

Người dùng chọn Gemini qua cloud, API key do người dùng cấu hình. Chưa xác định model cụ thể, cơ chế lưu khóa, xử lý dữ liệu hay chính sách mạng. Không tự gửi log ra bên ngoài, không nhúng API key hay yêu cầu gửi khóa qua hội thoại. Năm unit test của bộ phân loại đã chạy độc lập trên host với JDK 17, Kotlin 2.5 và bộ stub assertion; **không thay thế** Gradle/JUnit đầy đủ, build Android hoặc thử nghiệm thực tế. Trong lượt này chưa chạy Android CI.

Bộ phân loại hiện chỉ nhận diện một số dấu hiệu OutOfMemoryError, UnsupportedClassVersionError, lỗi phân giải mod và GLFW; chỉ là tín hiệu dòng log, không chứng minh nguyên nhân, mod gây lỗi hay tương thích, không có severity/đề xuất sửa. Nó giới hạn lượng văn bản phân tích và bằng chứng trả về; caller tương lai vẫn phải giới hạn đọc file, giữ nguồn/dòng theo phiên và bảo vệ nội dung nhạy cảm. Không bật tự động trước khi có collector, report, lifecycle và kiểm thử.

## Khảo sát mã hiện tại

| Lĩnh vực | Bằng chứng trong repo | Khả năng tái sử dụng / khoảng trống |
|---|---|---|
| Kết thúc phiên | `ui/activities/VMActivity.kt`: `onLauncherExit(exitCode, isSignal)` xử lý exit khác 0; activity ở process `:game` trong `AndroidManifest.xml`; `game/launch/Launcher.kt` gọi JVM và nhận exit code. | Điểm quan sát exit có thể dùng cho thông báo, nhưng code khác 0 không xác định nguyên nhân, không bắt được mọi native crash, force stop, OOM kill hay launcher process death. Cần xác minh lifecycle, ghi nhận session bền vững và recovery khi mở lại; tránh đọc log trước flush. |
| Log | `game/launch/LogName.kt`: `latest_game.log`, `latest_jvm.log`; `LogViewScreen.kt`, `LoggerBridge.java`, `LogBox.kt`. | Tên log launcher khác `latest.log` của Minecraft. Tìm theo đúng thư mục phiên/đường dẫn isolation, không lấy file mới nhất toàn máy hoặc nhầm phiên; `crash-reports` được mở từ `VersionOverViewScreen.kt`, chưa chứng minh có collector cho AI. |
| Chia sẻ log | `crashlogs/platform/MCLogsAPI.kt` và `LogsUploadViewModel.kt` gửi log qua `mclo.gs` cho chức năng chia sẻ hiện có. | Đây là dịch vụ upload/chia sẻ, không chứng minh có AI hay chẩn đoán cục bộ; không được tái sử dụng để tự upload. Consent riêng theo từng lần gửi, hiển thị đích và nội dung đã ẩn nhạy cảm. |
| Phiên bản/cấu hình | `game/version/installed/VersionConfig.kt`: runtime Java, renderer, isolation, RAM, đường dẫn, server và các thiết lập; `GameLauncher.kt`/`GameLaunchFlow.kt` điều phối. | Có dữ liệu để tạo context, nhưng snapshot cần chỉ lấy trường cần thiết, tránh account/token/server IP; xác minh trạng thái thực tế và quyền trước khi dùng. Không gọi save hay thay cấu hình từ model. |
| Mod cục bộ | `game/version/mod/AllModReader.kt`, `InstalledMod.kt`, `InstalledModMatcher.kt`, `ModFingerprints.kt`, `reader/`, `meta/`. | Có reader và fingerprint/matching, nhưng cần kiểm tra độ đầy đủ metadata dependencies theo từng loader và trường hợp lỗi; thiếu metadata không đồng nghĩa tương thích. |
| Mod từ xa | `game/download/addon/platform/modrinth/ModrinthSearcher.kt`, `ModrinthAPI.kt`, `platform/curseforge/CurseForgeSearcher.kt`, các model version/file, `game/download/modpack/`. | Có tìm kiếm/lấy dữ liệu; cần audit lệnh cụ thể, filtering phiên bản/loader, nguồn/mirror, hash và dependencies. Không tin URL hay version do mô hình đề xuất. CurseForge có thể cần cấu hình key, không bảo đảm luôn dùng được. |
| Tải và thay file | `game/download/engine/{BatchDownloader,Fetcher,FileSink}.kt`, `game/version/mod/update/ModVersionUpdater.kt`. | Downloader có checksum và retry; updater có thể xóa file cũ. Các API hiện có **không phải** hệ thống transaction/approval cho AI. Không kết nối trực tiếp đến executor trước khi bọc kiểm soát, backup và kiểm thử thực thi. |
| Backup | `game/world/WorldBackup.kt` nén world và file tạm. | Đây là backup world, không phải transaction/rollback config/mod tổng quát; không giả định khôi phục atomic, an toàn hoặc bao phủ mọi thư mục/SAF. |
| UI/task | `ui/screens/main/MainScreen.kt`, `ScreenBackStackViewModel`, `NavDestination`; `TaskSystem` dùng cho task launcher. | Có điểm tích hợp UI responsive và task hiện hữu; không tạo tab chỉ có mock. Xem xét lifecycle/hủy an toàn, trạng thái lỗi và process death trước khi kết nối. |
| Native | `PetLib/rust` cho skin preview; log prototype tại `experiments/log-scanner/` chỉ ASCII. | Chưa có Rust AI/crash analyzer. Kotlin phù hợp phân tích nền ban đầu; chỉ thêm Rust khi có benchmark, kiểm thử Unicode và chi phí JNI được chứng minh. |

## Kiến trúc đề xuất — tách ý định khỏi quyền thực thi

```text
XOYO Command Center (Compose, lifecycle) ── yêu cầu/ngữ cảnh
       │                         └── crash report: bằng chứng + mức tin cậy
       ▼
AI Core / Provider adapter ── output có cấu trúc, KHÔNG cấp quyền file/tool
       │       ▲   log/metadata/mod descriptions là dữ liệu không đáng tin
       ▼       │   cloud chỉ sau consent riêng, lọc dữ liệu, không gửi bí mật
Context Manager + read-only Tool Registry ── adapters tới API launcher đã kiểm tra
       │
       ▼
Typed Plan Builder + Policy Validator (host Kotlin, không tin model)
       │ hiển thị source, đường dẫn, phiên bản, size, hash, diff, rủi ro, dependencies
       ▼
Approval Manager: bản kế hoạch bất biến + hash + session + expiry
       │ người dùng phê duyệt từng kế hoạch, không có implicit approval
       ▼
Action Engine (allowlist capability, revalidate, bounded task/cancellation)
       │          ├── Backup & rollback journal, ghi an toàn, khôi phục có điều kiện
       │          └── Mod/config/game adapters — chỉ từng chức năng đã test
       ▼
Kết quả + audit history + xác minh sau thay đổi
```

### Hợp đồng an toàn bắt buộc [đề xuất]

- Phân loại read-only, truy cập mạng và thay đổi. Phân tích không đồng nghĩa phê duyệt cài đặt. Đọc thông tin nhạy cảm hoặc gửi lên mạng cần consent riêng minh bạch; tìm kiếm mạng phải được báo nguồn và loại dữ liệu gửi, tuyệt đối không tự upload log. Không gọi dịch vụ của bên thứ ba tự động khi crash.
- Model chỉ trả intent/candidates và lý do; **không** nhận hoặc tạo shell command, class, script, URL tải tùy ý hay đường dẫn tùy ý để executor chạy. Tool registry dùng ID và schema cố định, số bước/dung lượng/thời gian được giới hạn; từ chối capability chưa được hỗ trợ. Log, mod metadata, web content và output model đều là dữ liệu không đáng tin, kể cả các câu yêu cầu bỏ qua xác nhận.
- Plan do host tự phân giải thành đối tượng typed gồm ID phiên và game root được cấp quyền, nguồn/project/version/file ID, loader, dependencies, đường dẫn đích/loại, size/hash nếu có, bản mô tả diff và risk. Không hiển thị thông tin không biết như chắc chắn: `không rõ`/không xác thực; không cho cài nếu policy không đáp ứng. UI phải cho phép xem đầy đủ, sửa bằng cách tạo plan mới, hoặc hủy.
- Approval ràng buộc với digest của biểu diễn canonical plan, phiên bản schema, nguồn, root, dependency closure, hash/size, thay đổi và fingerprint trạng thái file/context. Không cho model, intents bên ngoài hay deep links tự tạo approval. Approval một lần, hết hạn và bị vô hiệu khi plan/context thay đổi, app chết hay khôi phục trạng thái không chứng minh được; revalidate trước khi thực thi và trước bước ghi. Trạng thái chuyển nguyên tử để tránh double-tap/replay; khóa theo mục tiêu kể cả multi-process. Bất kỳ đổi source, file, version, dependency hay diff nào đều cần approval mới.
- Chỉ trong root được launcher/Android cấp và người dùng chọn. Đường dẫn phải được kiểm tra canonical containment, symlink, traversal, URI permission và TOCTOU; API `File` không áp dụng mù quáng cho SAF. Không truy cập arbitrary filesystem hay nâng quyền Android. Không cài/thực thi APK, EXE, script; mod jar chỉ lưu vào đúng thư mục, không chạy qua tool AI.
- Ghi mới vào staging trong cùng volume nếu có thể, kiểm tra nguồn HTTPS được cho phép, final URL/redirect và hash độc lập từ metadata có nguồn; SHA-1 chỉ xác nhận toàn vẹn tương ứng metadata, không chứng minh tác giả hay tính an toàn. Không có hash đáng tin: hiển thị rõ và theo chính sách từ chối cài ở giai đoạn đầu. Không đổi nguồn sau approval.
- Mọi file dự kiến thay phải có backup đã xác minh trước lần ghi; nhật ký ghi durable có trạng thái prepared/applied/rollback. Thất bại/hủy phải được thể hiện là partial khi cần; không hứa atomic với SAF hoặc nhiều file. Rollback kiểm tra version/fingerprint hiện tại, không ghi đè thay đổi mới của người dùng; rollback cũng cần xác nhận riêng. Không tự xóa dữ liệu người dùng; mọi cleanup chỉ xóa file staging do app sở hữu và đã xác định.
- Audit log lưu local các event: plan id/hash, approval/rejection, operation, thời gian, target tương đối, kết quả/partial, backup và rollback; tránh token, tên tài khoản, nội dung log và đường dẫn nhạy cảm không cần thiết. Retention/xóa lịch sử theo lựa chọn; persistence an toàn và tests cho thiếu dung lượng, crash giữa transaction, corruption.
- Không tự khẳng định crash do mod nào chỉ từ tên trong stack; report gồm evidence gắn nguồn/vị trí, giả thuyết, confidence có giải thích, thiếu dữ liệu, severity, bước kiểm tra an toàn. Kết quả lỗi mạng hay metadata thiếu phải được báo rõ, không tự sửa.

## API / adapter cần khảo sát và triển khai

| API đề xuất | Loại | Giới hạn / điều kiện |
|---|---|---|
| `SessionContext.snapshot(sessionId)` | read-only | Game version, loader, Java, renderer, RAM và mod id/version từ phiên được chọn; trường thiếu nullable; tránh secrets. Session ID thực tế phải được thiết kế, không suy ra bằng file mới nhất. |
| `CrashEvidence.collect(sessionId, limits)` | đọc local | Chỉ path được cấp; giới hạn kích thước/tail, time budget và số file; đánh dấu truncation/encoding/nguồn, provenance; không auto upload. Snapshot phải được chụp sau khi log flush hoặc ghi nhận chưa hoàn chỉnh. |
| `CrashAnalyzer.analyze(evidence, context)` | offline/AI | Đưa report có bằng chứng và độ chắc chắn, tách rule-based xác định được với kết quả mô hình. Model là thành phần tùy chọn, fallback minh bạch, không gọi đó là AI nếu chỉ dùng luật. |
| `Catalog.search(query, version, loader)` và `resolve(id)` | read/network | Adapter Modrinth/CurseForge hiện hữu, input/response giới hạn, cache an toàn; response không tự tạo action. Dependency resolver và nguồn chính thức cần audit riêng. |
| `Plan.preview(intent, snapshot)` | read-only/network | Tạo typed plan và preview, liệt kê thay đổi + thiếu dữ liệu, không tải cài hoặc ghi file người dùng. |
| `Approval.approve(planDigest)` / `cancel` | xác nhận người dùng | Chỉ UI Android đáng tin mới gọi; atomic, một lần, hết hạn và invalidation khi thay đổi. |
| `Action.execute(approvedPlanId)` / `cancel` | ghi sau approval | Revalidate toàn bộ và áp dụng policy, có staged download/backup/journal và idempotency; không nhận lệnh tuỳ ý từ AI. |
| `Backup.previewRestore` / `restore` | ghi sau approval riêng | Chỉ hỗ trợ những tài nguyên đã backup, kiểm tra xung đột và điều kiện rollback. |
| `Audit.list` | đọc local | Không ghi nội dung nhạy cảm; quản lý retention và lịch sử lỗi. |

Chỉ triển khai từng adapter sau khi kiểm tra hành vi và coverage của API gốc. Mod compatibility/dependency closure và file config schema khác nhau theo loader; không coi một parser chung là đầy đủ. Trạng thái không có bằng chứng phải được đưa lên UI.

## Cổng triển khai và xác minh

1. **Audit chi tiết theo task đầu tiên**: xác định source/permission/log path/isolation của một session, exit/signal/process death, vòng đời ghi log. Chuẩn bị fixtures tổng hợp và log crash thật đã được chủ sở hữu đồng ý/loại dữ liệu nhạy cảm; không đưa log thật vào repo.
2. **Crash analyzer local read-only**: parser có giới hạn, provenance và report chưa chắc chắn; fixtures Java/loader/mod/renderer/memory/unknown, Unicode, log bị cắt, trống, giả mạo, nhiều nguyên nhân; test độ chính xác/false-positive. Thông báo crash phải xử lý trường hợp process chết và không lặp lại. Không gọi nó là AI nếu chưa có model thật.
3. **Provider và Command Center**: sau khi chọn offline/cloud, xác định model/backend, chi phí, giấy phép, hỗ trợ thiết bị yếu, mạng và consent; triển khai giao diện XOYO có kết quả thật, loading/error/cancel, lịch sử và redaction. Chưa có provider thì không giả lập hiểu ngôn ngữ tự nhiên.
4. **Approval/transaction trước hành động ghi**: test invariants độc lập, persisted approval state, concurrent requests, replay, sửa plan, process death, path/symlink, hết đĩa, tải bị gián đoạn, lỗi rollback. Test không có bất kỳ ghi file game/network download trước approval; phân biệt metadata query và download.
5. **Một tác vụ thật theo chiều dọc**: tìm mod theo version/loader từ nguồn được chọn → plan → approve → staging/checksum → backup nếu cần → install → verify → report/rollback. Tiếp theo mới mở rộng loại hành động sau khi có test tương đương và thiết bị.
6. **Config/game/Java**: từng schema/capability riêng, preview diff và backup verified, không hỗ trợ thì nói rõ. Không thực hiện thay đổi có khả năng phá phiên game đang chạy. Xác nhận tường minh cho restore.
7. **Android ARM64**: unit, integration với fake network/filesystem và instrumented, device test crash thực tế, từ chối approval, plan đổi, mất kết nối/dung lượng, hủy và khôi phục, game/modloader/renderer compatibility, lifecycle, low RAM/performance, privacy; CI/build mỗi giai đoạn. Không tuyên bố hoàn tất trước kết quả và tài liệu rủi ro.

## Quyết định còn mở

- AI chạy trên thiết bị hay cloud, provider/model, key/billing do ai quản lý và consent/retention. Một thiết bị yếu có thể không đủ RAM cho model local; cloud có rủi ro dữ liệu/chi phí. Thiết kế phải phù hợp lựa chọn này.
- Mốc MVP cụ thể (crash read-only trước hay tìm mod read-only) và thiết bị/phiên bản Android để test. Tự động phân tích offline không đồng nghĩa tự động gửi log.
- Danh sách domain nguồn tin cậy và policy khi metadata thiếu hash; yêu cầu về backup/cấp quyền/retention. Chưa coi các nguồn có sẵn hoặc mirror là đã được audit an toàn.
