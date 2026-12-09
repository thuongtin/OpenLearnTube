# Bản release ký `6e104e7`: hoàn thiện PRD dùng cá nhân và sửa lỗi Pad

Commit merge của [PR #178](https://github.com/thuongtin/OpenLearnTube/pull/178): `6e104e72b5a0cc14617fb81d0e39fa37ae285bb1`. Ngày 09/12/2026, Mac, JDK 17, Gradle 8.13, AGP 8.13.2, build-tools 36.1.0. Không tạo tag hay GitHub Release, không gửi F-Droid và không đăng APK. Không cài bản chính lên máy thật; trên Xiaomi Pad Mini chỉ dùng gói Field QA.

## Phạm vi thay đổi

Đợt này đối chiếu PRD 2.0 với app ở `105a355` ([bảng đối chiếu](prd-audit-105a355.md)). Trong phạm vi dùng cá nhân chỉ còn một mục **Một phần**: F7 "Chọn nghĩa" chỉ chạy với 5 từ viết tay. Các mục "Sau MVP" và việc phát hành công khai (F-Droid, store, tag, Release) nằm ngoài phạm vi. Tám PR merge squash, mỗi PR sau CI xanh, Devin Review 0 finding và 0 thread mở:

| PR | Commit | Nội dung | Test hồi quy |
|---|---|---|---|
| [#171](https://github.com/thuongtin/OpenLearnTube/pull/171) | `773936a` | F7: "Chọn nghĩa" lấy nhiễu từ nghĩa người học đã lưu; từ điển đóng gói loại nhiễu nhập nhằng theo hai chiều; thiếu nhiễu thì chỉ có Điền từ | `QuizChoicesTest` (có property test), UI quiz |
| [#172](https://github.com/thuongtin/OpenLearnTube/pull/172) | `8d0e4ed` | "Kiểm tra dữ liệu hiện tại" lỗi khi đã có gói offline (lỗi Pad) | `inspectWithDownloadedPacksKeepsTheDocumentDigest` |
| [#173](https://github.com/thuongtin/OpenLearnTube/pull/173) | `fc8a63a` | CI: Google Messages trên guest API 24 không còn giành input | job device (24) |
| [#174](https://github.com/thuongtin/OpenLearnTube/pull/174) | `59fffdf` | Đọc vị trí phát cho lời theo thời gian chỉ trên main looper | job partial-transfer (process-loss) |
| [#175](https://github.com/thuongtin/OpenLearnTube/pull/175) | `82d40e7` | Quiz giữ loại bài đã chọn ở thẻ kế tiếp (lỗi Pad) | `chosenMeaningKindCarriesOverToTheNextCard` |
| [#176](https://github.com/thuongtin/OpenLearnTube/pull/176) | `917208e` | Hết bài, thẻ học vẫn giữ câu cuối; "Liên tục" chỉ dừng ở câu còn phía trước (lỗi Pad) | `ShownCueTest`, `CueDisplayUiTest` |
| [#177](https://github.com/thuongtin/OpenLearnTube/pull/177) | `573a095` | Nút trình phát và thông báo media đọc theo ngôn ngữ app (lỗi Pad, TalkBack) | `PlayerLanguageUiTest` |
| [#178](https://github.com/thuongtin/OpenLearnTube/pull/178) | `6e104e7` | Mọi thông báo trạng thái đi qua hàng đợi, không so serial trong composition | `StatusQueueTest` (property test), `TalkBackFlowUiTest` kiểm phía app và phía nền tảng |

Không đổi dữ liệu học, Room schema (`StudyDb` vẫn version 2), SM-2, lịch ôn hay chính sách riêng tư. Từ `573a095` tới `6e104e7` chỉ đổi 3 tệp mã app (`A11y.kt`, `Desk.kt`, `MainActivity.kt`), 2 tệp androidTest và 1 unit test.

**Vì sao có #178:** `TalkBackFlowUiTest` mất câu "Đã lưu vào sổ từ." ba lần: CI PR #171 run 48236568261, CI PR #177 run 48258519914 và một lần local trên API 36 sau khi cài mới. Sink chỉ dùng trong test (`AnnouncementLog`) cho thấy lần local là lỗi phía app: thẻ đã lưu nhưng app không gửi câu cho nền tảng. Cách cũ so `messageSerial` trong composition, nên hai trạng thái đặt trước khung hình kế tiếp có thể gộp làm một. Không tái hiện được trong 18 lần chạy có log, nên chưa chứng minh được bước gộp cụ thể; lỗi được chặn theo thiết kế (hàng đợi) và theo test (kiểm chặt hai phía).

## Kiểm thử trước khi build

| Phép | Kết quả |
|---|---|
| `testDebugUnitTest` trên head của #178 | 66/66 |
| `lintDebug` | 26 cảnh báo, đều có từ trước, không có cảnh báo mới ở vùng sửa |
| Instrumentation đầy đủ, AVD API 36 arm64 dùng một lần | 101/101 |
| `TalkBackFlowUiTest` lặp lại sau sửa | 20/20 |
| CI PR #178, run [48268692628](https://github.com/thuongtin/OpenLearnTube/actions/runs/48268692628) | 15/15 job |
| CI trên chính `main` tại `6e104e7`, run [48270861598](https://github.com/thuongtin/OpenLearnTube/actions/runs/48270861598) (`workflow_dispatch`) | 15/15 job: build, 10 partial-transfer, device 24/35/36, minimum-api-aosp |

## APK

| Loại | Nguồn | SHA-256 | Byte |
|---|---|---|---|
| Release unsigned | `:app:assembleRelease` từ clone sạch, 53/53 tác vụ | `3d75655f100b2e508f83356edb5bbc7bf3e2c37c753f29fa97537c6c7e3cd5e1` | 19937286 |
| Release ký | Ký đúng APK unsigned trên bằng khóa release ổn định, ngoài Gradle | `c1b510bf4d85acb94f65060a53ef3af76e25e7134be8c49d5c4b7c7550c665a8` | 19993785 |
| Field QA | Clone sạch khác + overlay Field QA cũ (trùng từng byte), `:app:assembleDebug`, 40/40 tác vụ | `fd0d759a171f1c72fcf3f0b27f359a2e3d9a6de3515752d741dc5762406bf067` | 24599273 |

Release: package `org.openlearntube.android`, versionCode 1, versionName `0.1.0-alpha`, minSdk 24, targetSdk 35. Field QA: package `org.openlearntube.android.fieldqa`, nhãn `OpenLearnTube Field QA`, debuggable. Kích thước ba APK trùng bản `573a095`, nội dung khác (hash khác); không dùng kích thước làm bằng chứng nội dung.

`apksigner verify --print-certs --verbose` trên bản ký: Verifies; v1 false, v2 true, v3 true. Một signer `CN=OpenLearnTube Android Release, O=OpenLearnTube`, RSA 4096, chứng thư SHA-256 `e75399391448d7fdf99bd8baccebf27ee41c59cb2d46f309a573bdcc26a075a4`, cùng chứng thư với các bản release trước. Ký bằng helper gốc của chủ sở hữu; khóa và mật khẩu nằm ngoài repo, không bị in hay sao chép. Field QA ký debug, chứng thư `4f20edbe56761fe9c7ae07a6400683ce5e226eae39803272bcb251e856441706`. Bản unsigned báo DOES NOT VERIFY như mong đợi.

## Diễn tập nâng cấp trên AVD

AVD API 36 (`google_apis`, arm64) tạo riêng cho đợt này, chế độ máy bay bật trước khi cài, mọi lệnh adb chỉ định đúng serial và kiểm tên AVD. Đã gỡ bản debug và app test trước khi diễn tập. Fixture khôi phục có SHA-256 `f06a316a19eb8b61dc221f87fbc3b58857d1a8a874a20687b765a794531df62f`.

1. **Release từ `573a095`** (`05222373…`): nhập fixture qua trình chọn tệp Android, biên nhận `[1, 1, 1, 1, 1, 1, 1, 0]` (Bookmark, Lesson, CaptionTrack, Cue, Card, ReviewState, ReviewEvent, OfflinePack), digest khớp. Sau `install -r` bản ký `c1b510bf…`, base.apk đúng hash, appId và `firstInstallTime` giữ nguyên, `lastUpdateTime` đổi, chữ ký không đổi. Dừng hẳn rồi mở lại: Hôm nay "1 thẻ đến hạn", bài "Fixture sample" dừng ở 0:03; kiểm tra dữ liệu cho cùng biên nhận, SHA-256 `96aa61bf…` khớp.
2. Trên bản ký mới, tab "Thư viện" đang mở báo `selected=true`; "Hôm nay", "Tìm", "Sổ từ" báo `selected=false`.
3. **Field QA từ `573a095`** (`f62089c5…`): nhập fixture, digest khớp. Nâng cấp lên `fd0d759a…`: appId, `firstInstallTime` và chữ ký giữ nguyên, vẫn debuggable. Sau khởi động lại, kiểm tra dữ liệu vẫn khớp digest.
4. Bộ đệm crash của AVD không có dòng nào của OpenLearnTube, 0 ANR.

## Phiên trên Xiaomi Pad Mini

Xiaomi Pad Mini `25079RPDCG` / `turner`, Android 17. Chỉ dùng gói Field QA, cài đè bằng `install -r` (không gỡ, không xóa dữ liệu); bản chính không bị chạm. App chạy trên màn hình ảo riêng có focus riêng (Mika ở phiên đầu, scrcpy 5.0.1 `--new-display` ở các phiên sau); không dùng `adb shell input` lên màn hình chính, không đánh thức hay giành màn hình chính, không nhập PIN, không reboot, không đổi mạng. Mọi cài đặt bật tạm được ghi giá trị cũ trước và đọc lại sau; sau mỗi phiên khớp baseline.

| Field QA | Nội dung | Kết quả |
|---|---|---|
| `6d8a591` | Offline (chặn mạng riêng UID Field QA): mở lạnh, học gói, tra từ; Sổ từ sửa/xóa; Ôn chấm; chế độ tối và cỡ chữ 200%; kiểm lại bản sửa TalkBack PR #164 | Đạt, trừ hai lỗi: quiz quay về Điền từ sau "Câu tiếp" (sửa ở #175) và "Kiểm tra dữ liệu hiện tại" lỗi khi có gói (sửa ở #172). TalkBack bật thật, thao tác bằng hành động trợ năng ngữ nghĩa: 8/8 mục đạt (thông báo khi mở rộng cụm, lưu, đóng tra; focus trả về từ; dòng phụ đề là Button có trạng thái; tab báo `selected`) |
| `773936a` | Chế độ Học tới hết bài; TalkBack đọc nút trình phát | Hai lỗi: hết bài thẻ học mất câu cuối (sửa ở #176); nút trình phát và thông báo media đọc tiếng Anh (sửa ở #177) |
| `573a095` | Kiểm lại cả bốn lỗi Pad, quiz Chọn nghĩa, smoke các tab, tải gói rồi kiểm dữ liệu | 10/10 đạt, 0 FATAL, 0 ANR |
| `6e104e7` | Smoke sau #178: dữ liệu còn sau nâng cấp, bài mẫu, lưu từ hiện banner "Đã lưu vào sổ từ.", Sổ từ và Hôm nay cập nhật, xóa thẻ thử, kiểm dữ liệu khi có gói | 7/7 đạt, 0 FATAL, 0 ANR; focus màn hình chính và cài đặt không đổi |

Tải gói âm thanh trên Pad (phiên `6d8a591`) một lần dừng ở 5,0/5,4 MiB sau khoảng 160 giây với thông báo đúng "Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói.", tệp `.part` được dọn và không ghi OfflinePack; thử lại thì tải xong. Tốc độ đo được 30-38 KB/s, giới hạn đã biết của YouTube cho một request toàn tệp. App cố ý tải một GET mỗi tệp, không Range, không tự thử lại; ghi nhận là giới hạn đã biết.

## Chưa đo

- G2 trên máy thật: p95 tra tới frame nghĩa và sai lệch âm thanh tua/lặp ≤250 ms.
- G6: nghiên cứu 5 người học.
- G4: hết dung lượng thật trên Pad.
- Nghe bằng tai: âm thanh, giọng TTS và lời TalkBack chỉ có bằng chứng từ sự kiện trợ năng, hệ thống âm thanh và log.
- Thao tác cử chỉ TalkBack (vuốt, chạm đúp) trên Pad: input tiêm vào màn hình ảo không đi qua bộ khám phá bằng chạm của TalkBack, nên chỉ đo được bằng hành động trợ năng ngữ nghĩa.
- Chủ sở hữu tự kiểm TalkBack khoảng 5 phút trên màn hình chính của Pad.
- Themed icon trên màn hình chính.
- Bản release ký chưa cài lên máy thật nào; chỉ diễn tập trên AVD.
