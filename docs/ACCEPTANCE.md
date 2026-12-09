# Nghiệm thu OpenLearnTube Android

**Bản release ký `6e104e7`:** [Build, chữ ký, diễn tập nâng cấp và các phiên Pad](evidence/release-6e104e7.md). [Đối chiếu PRD ở `105a355`](evidence/prd-audit-105a355.md) chỉ còn F7 "Chọn nghĩa" ở mức một phần; PR #171 làm đủ. Bốn lỗi tìm ra trên Xiaomi Pad Mini được sửa ở #172, #175, #176, #177, mỗi bản có test hồi quy và đã kiểm lại trên Pad; #178 chặn lỗi mất thông báo "Đã lưu vào sổ từ." bằng hàng đợi. CI trên `main` 15/15, bản ký cùng chứng thư `e7539939…`. Kết luận theo từng gate ở [ma trận nghiệm thu `6e104e7`](#ma-trận-nghiệm-thu-tại-6e104e7).

**Bản release ký `d00a8cd`:** [Build, chữ ký và diễn tập nâng cấp](evidence/release-d00a8cd.md). PR #164 sửa các lỗi TalkBack tìm ra ở [phiên Pad `e2b8f35`](evidence/g5-pad-talkback-e2b8f35.md); 78/78 instrumentation trên AVD API 36 và API 24, bản ký cùng chứng thư `e7539939…`. Kết luận theo từng gate ở [ma trận nghiệm thu `d00a8cd`](#ma-trận-nghiệm-thu-tại-d00a8cd). Bản sửa được kiểm lại trên Pad ở đợt `6e104e7`.

**Ứng viên cuối `1feabfe`:** [Build sạch, Field QA và luồng học trên AVD](evidence/candidate-1feabfe.md). Clone sạch đạt 37 unit test (1 bỏ qua) và 74/74 instrumentation trên AVD API 36. Luồng chọn, lặp, tra, lưu, quiz, ôn và Nghe nguồn đạt trên AVD; không cần sửa mã. APK Field QA cùng chứng chỉ với tệp G4 của Pad nhưng chưa cài lên Pad.

**Ứng viên alpha sau PR #152:** [Nguồn APK, checksum và kết quả F3 tại `30fa5ee`](evidence/handoff-30fa5ee.md). Bản sửa giữ nghĩa đầu trong vùng nhìn trước khi người dùng chọn nhập trên AVD API 24. TalkBack ở cỡ chữ 200% được kiểm riêng trên AVD API 36 bằng APK build từ main. Chưa nghiệm thu G5, Pad hoặc nghiên cứu người học.

**Lịch sử sau PR #149:** [Snapshot và checksum `52c6bdd`](evidence/handoff-52c6bdd.md). Đầu vào build khớp checkout CI, không phải toàn cây Git. Đúng cặp APK CI đạt 7/7 ca giao diện trên AVD ở lượt đã ghi; G1/G2/G4 trên Pad và nghiên cứu 5 người vẫn mở.

## Ma trận nghiệm thu tại `6e104e7`

Chốt ngày 09/12/2026 theo gate ở [FIELD-TEST.md](FIELD-TEST.md). Mỗi dòng có đúng một kết quả: **Đạt**, **Không đạt** hoặc **Chưa đo**. Phép trên AVD không được tính thay phép trên máy thật. Ma trận `d00a8cd` bên dưới nay là lịch sử; khi khác nhau, ma trận này được ưu tiên.

Trên Xiaomi Pad Mini chỉ dùng gói Field QA, trên màn hình ảo riêng có focus riêng. Các phiên Field QA `6d8a591`, `773936a`, `573a095` và `6e104e7` đều của đợt này. Các dòng G1, audio focus và riêng tư log vẫn dựa vào phiên Pad `1feabfe` và `e2b8f35`: từ đó tới `6e104e7`, phần phát chỉ đổi nhãn nút theo ngôn ngữ app (#177) và nơi đọc vị trí phát (#174, chỉ trên main looper); không đổi nguồn phát, NewPipeExtractor, Room, SM-2, gói offline hay mạng.

| Gate | Tiêu chí | Kết quả | Bằng chứng |
|---|---|---|---|
| G1 | Phát khi khóa trên 60 phút, pause/play từ điều khiển hệ thống, xoay, mở lại lệch ≤2 giây, không crash | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g1-phát-youtube): 3638,6 giây khi khóa, mở lại lệch +16 ms, 0 FATAL, 0 ANR |
| G1 | Ba ID cố định với NewPipeExtractor v0.27.1 | **Đạt** | [Pad `e2b8f35`](evidence/pad-gates-1feabfe-e2b8f35.md#g1-phát-youtube) |
| G1 | Nút trình phát và thông báo media đọc theo ngôn ngữ app | **Đạt** | [Pad Field QA `573a095`](evidence/release-6e104e7.md#phiên-trên-xiaomi-pad-mini): bảy nút trình phát đọc tiếng Việt, thông báo media đọc "Tua về mục trước", "Phát" khi máy đặt en-US; `PlayerLanguageUiTest` |
| G2 | 20/20 mốc TTML | **Đạt** | Probe parser production trên Pad và unit test |
| G2 | Đúng nghĩa 30/30 từ trên Pad | **Đạt** | [Pad Field QA](evidence/g2-g4-pad-fieldqa.md) |
| G2 | Hết bài vẫn giữ câu cuối trên thẻ học | **Đạt** | [Pad Field QA `573a095`](evidence/release-6e104e7.md#phiên-trên-xiaomi-pad-mini): câu 3/3 và nghĩa còn sau 6 giây; `ShownCueTest`, `CueDisplayUiTest` |
| G2 | p95 tra ≤300 ms trên máy tham chiếu | **Chưa đo** | AVD có lượt đạt và lượt vượt (xem ma trận `d00a8cd`); AVD không phải máy tham chiếu |
| G2 | Sai lệch âm thanh khi tua và lặp ≤250 ms | **Chưa đo** | Chỉ có đồng hồ player và [đầu ra âm thanh số trên AVD](evidence/g2-digital-summary.md) |
| G3 | Lưu từ, cụm, sửa, xóa và ôn SM-2 | **Đạt** | CI; Pad Field QA `6d8a591` (offline: lưu, sửa, xóa, chấm) và `6e104e7` (lưu "time" hiện "Đã lưu vào sổ từ.", Sổ từ và Hôm nay lên 4 thẻ, xóa về 3) |
| G3 | Nâng cấp tại chỗ giữ dữ liệu học | **Đạt** | [AVD, bản ký và Field QA từ `573a095` lên `6e104e7`](evidence/release-6e104e7.md#diễn-tập-nâng-cấp-trên-avd): digest dữ liệu khớp, appId, `firstInstallTime`, chữ ký giữ nguyên; Pad Field QA `6e104e7` nâng cấp giữ 3 thẻ và vị trí 1:29 |
| G4 | Tải hai gói, hủy tải, học offline với 0 byte mạng, xóa gói giữ thẻ | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g4-gói-offline-phiên-a); Pad Field QA `6d8a591` học gói khi chặn mạng riêng UID |
| G4 | Gói hỏng: chặn học và báo trạng thái cho accessibility | **Đạt** | [Pad `e2b8f35`](evidence/pad-gates-1feabfe-e2b8f35.md#g45-gói-hỏng) |
| G4 | "Kiểm tra dữ liệu hiện tại" khi đã có gói | **Đạt** | Pad Field QA `573a095` và `6e104e7`: hiện "Đã kiểm tra", đếm `OfflinePack: 1`; bản `6d8a591` từng báo lỗi, đã sửa ở #172 |
| G4 | Hết dung lượng trên Pad | **Chưa đo** | Có phép riêng [trên filesystem giới hạn](evidence/g4-hard-space.md), không tính thay Pad |
| G5 | CI API 24, 35 và 36 trên `main` | **Đạt** | [CI 48270861598](https://github.com/thuongtin/OpenLearnTube/actions/runs/48270861598) tại `6e104e7`: 15/15 job |
| G5 | Cỡ chữ 200%, chế độ tối và xoay giữ vùng chọn | **Đạt** | Pad Field QA `6d8a591` (200%, tối) và [Pad `e2b8f35`](evidence/pad-gates-1feabfe-e2b8f35.md#g5-chất-lượng-android-và-riêng-tư) (xoay); cài đặt đã hoàn nguyên |
| G5 | Mất audio focus tạm thời và vĩnh viễn | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g5-chất-lượng-android-và-riêng-tư) |
| G5 | Network trace và log riêng tư khi học bằng gói | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g5-chất-lượng-android-và-riêng-tư) |
| G5 | Luồng học bằng TalkBack trên Pad, bản `e2b8f35` | **Không đạt** | [Phiên TalkBack](evidence/g5-pad-talkback-e2b8f35.md); giữ làm lịch sử, đã sửa ở PR #164 |
| G5 | Bản sửa TalkBack PR #164 trên Pad, thao tác bằng hành động trợ năng ngữ nghĩa | **Đạt** | [Pad Field QA `6d8a591`](evidence/release-6e104e7.md#phiên-trên-xiaomi-pad-mini), TalkBack bật thật: 8/8 mục |
| G5 | Thông báo trạng thái không bị mất | **Đạt** | #178: `StatusQueueTest` (property test), `TalkBackFlowUiTest` 20/20 lần local và trong CI, kiểm cả phía app lẫn phía nền tảng |
| G5 | Thao tác cử chỉ TalkBack (vuốt, chạm đúp) trên Pad | **Chưa đo** | Input tiêm vào màn hình ảo không đi qua bộ khám phá bằng chạm |
| G5 | Chủ sở hữu tự kiểm TalkBack khoảng 5 phút trên Pad | **Chưa đo** | |
| G5 | Themed icon | **Chưa đo** | APK có icon monochrome; chưa nhìn trên launcher |
| G6 | Quiz không đổi `dueAt`, tiến độ qua hai ngày thật | **Đạt** | [Hai ngày lịch thật trên AVD](evidence/g6-real-calendar-avd.md), [ma trận quiz](evidence/g6-quiz-matrix.md) |
| G6 | F7 "Chọn nghĩa" từ nghĩa đã lưu, giữ loại bài ở thẻ sau | **Đạt** | Pad Field QA `573a095`: chọn nghĩa đúng ở thẻ "my", thẻ thiếu nhiễu chỉ có Điền từ, quay vòng tự về "Chọn nghĩa"; `QuizChoicesTest`, `chosenMeaningKindCarriesOverToTheNextCard` |
| G6 | Nghiên cứu 5 người, ít nhất 4 người đạt cả hai việc | **Chưa đo** | Có [phiếu và quy trình](FIELD-TEST.md), chưa có người học tham gia |

### Chưa đo

Các mục này không được ghi là đạt và không suy ra từ phép trên AVD:

1. G2 trên máy thật: p95 tra từ lúc nhấc ngón tới frame nghĩa, và sai lệch âm thanh tua/lặp ≤250 ms.
2. G6: nghiên cứu 5 người học.
3. G4: hết dung lượng trên Pad.
4. Nghe bằng tai: phát, tua, lặp, giọng TTS và lời TalkBack chỉ có bằng chứng từ sự kiện trợ năng, hệ thống âm thanh và log.
5. Thao tác cử chỉ TalkBack trên Pad.
6. Chủ sở hữu tự kiểm TalkBack khoảng 5 phút trên màn hình chính của Pad.
7. Themed icon trên màn hình chính.
8. Bản release ký trên máy thật: mới diễn tập nâng cấp trên AVD; trên Pad chỉ dùng Field QA.

### Phát hành

Bản phát hành `6e104e7` dừng ở PR đã merge cộng APK ký cục bộ (SHA-256 ở [biên bản release](evidence/release-6e104e7.md)). Không tạo tag, không tạo GitHub Release, không gửi F-Droid và không đăng APK công khai. Mọi chức năng PRD trong phạm vi dùng cá nhân đã có trong app và không còn dòng **Không đạt** ở bản hiện tại; các mục trên còn **Chưa đo**, nên bản này chưa đủ điều kiện nghiệm thu đầy đủ theo PRD 2.0.

## Ma trận nghiệm thu tại `d00a8cd`

Chốt ngày 08/12/2026 theo gate ở [FIELD-TEST.md](FIELD-TEST.md). Mỗi dòng có đúng một kết quả: **Đạt**, **Không đạt** hoặc **Chưa đo**. Phép trên AVD không được tính thay phép trên máy thật.

Bằng chứng trên Xiaomi Pad Mini lấy từ bản Field QA `1feabfe` và `e2b8f35`, không phải `d00a8cd`. Từ `1feabfe` tới `d00a8cd`, mã app chỉ đổi trợ năng và launcher icon (5 tệp Kotlin, manifest, tài nguyên icon); không đổi nguồn phát, phụ đề, từ điển, Room, SM-2, gói offline hay mạng. Thay đổi hành vi duy nhất: khi bật khám phá bằng chạm, chạm dòng phụ đề phát câu đó một lần rồi dừng.

| Gate | Tiêu chí | Kết quả | Bằng chứng |
|---|---|---|---|
| G1 | Phát khi khóa trên 60 phút, pause/play từ điều khiển hệ thống, xoay, mở lại lệch ≤2 giây, không crash | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g1-phát-youtube): 3638,6 giây khi khóa, mở lại lệch +16 ms, 0 FATAL, 0 ANR |
| G1 | Ba ID cố định với NewPipeExtractor v0.27.1 | **Đạt** | [Pad `e2b8f35`](evidence/pad-gates-1feabfe-e2b8f35.md#g1-phát-youtube): PLAYING sau 3,7 và 3,6 giây; `UF8uR6Z6KLc` đệm 72 giây một lần rồi phát liên tục |
| G2 | 20/20 mốc TTML | **Đạt** | Probe parser production trên Pad và unit test (bảng lịch sử bên dưới) |
| G2 | Đúng nghĩa 30/30 từ trên Pad | **Đạt** | [Pad Field QA](evidence/g2-g4-pad-fieldqa.md): 30/30 nghĩa khớp phiếu qua UI |
| G2 | p95 tra ≤300 ms trên máy tham chiếu | **Chưa đo** | Chưa đo trên Pad. Trên AVD có lượt đạt (184,126; 219,987; 227,189; 252,402; 256,809 ms) và lượt vượt ([357,246 và 365,707 ms](evidence/g2-fieldqa-0cf6156.md); 540,186 ms; [574,857 ms](evidence/release-journey-e83d7ae.md); [632,892 ms](evidence/release-snapshot-dfe1f87.md)). AVD không phải máy tham chiếu |
| G2 | Sai lệch âm thanh khi tua và lặp ≤250 ms | **Chưa đo** | Chỉ có đồng hồ player và [đầu ra âm thanh số trên AVD](evidence/g2-digital-summary.md), không phải phép đo loa |
| G3 | Lưu từ, cụm và ôn SM-2 | **Đạt** | Test Room và UI trong CI; [AVD `1feabfe`](evidence/candidate-1feabfe.md): chấm Nhớ q=5, hạn +1 ngày; [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g4-gói-offline-phiên-a): lưu thẻ và chấm Nhớ khi offline |
| G4 | Tải hai gói, hủy tải, học offline với 0 byte mạng, xóa gói giữ thẻ | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g4-gói-offline-phiên-a): netstats UID đổi 0 byte trong 11 phút 30 giây chặn mạng |
| G4 | Gói hỏng: chặn học và báo trạng thái cho accessibility | **Đạt** | [Pad `e2b8f35`](evidence/pad-gates-1feabfe-e2b8f35.md#g45-gói-hỏng): "Học gói" báo `enabled=false`; TalkBack đọc "disabled". Bản `1feabfe` từng báo `enabled=true`, đã sửa ở PR #163 |
| G4 | Hết dung lượng trên Pad | **Chưa đo** | Pad còn khoảng 148 GB trống. Có phép riêng [trên filesystem giới hạn](evidence/g4-hard-space.md), không tính thay Pad |
| G5 | CI API 24, 35 và 36 | **Đạt** | [CI 48018642477](https://github.com/thuongtin/OpenLearnTube/actions/runs/48018642477) của PR #164: 15/15 job |
| G5 | Cỡ chữ 200% và xoay giữ vùng chọn | **Đạt** | [Pad `e2b8f35`](evidence/pad-gates-1feabfe-e2b8f35.md#g5-chất-lượng-android-và-riêng-tư) |
| G5 | Mất audio focus tạm thời và vĩnh viễn | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g5-chất-lượng-android-và-riêng-tư): pause 1 ms và 5 ms sau khi mất focus, phát lại sau 32 ms khi lấy lại |
| G5 | Network trace và log riêng tư khi học bằng gói | **Đạt** | [Pad `1feabfe`](evidence/pad-gates-1feabfe-e2b8f35.md#g5-chất-lượng-android-và-riêng-tư): 0 byte; log theo UID không chứa câu, từ, nghĩa, URL hay ID video |
| G5 | Luồng học bằng TalkBack trên Pad, bản `e2b8f35` | **Không đạt** | [Phiên TalkBack](evidence/g5-pad-talkback-e2b8f35.md): làm được hết nhưng thiếu thông báo khi mở rộng cụm, lưu và đóng tra; focus rơi ra ngoài; chọn câu phát liên tục |
| G5 | Bản sửa TalkBack `d00a8cd` trên AVD và CI | **Đạt** | [Release `d00a8cd`](evidence/release-d00a8cd.md) và [G5: sửa luồng TalkBack](evidence/g5-talkback-flow-fixes.md): 78/78 trên AVD API 36 và API 24 |
| G5 | Bản sửa TalkBack `d00a8cd` trên Pad | **Chưa đo** | Chưa cài `d00a8cd` lên máy thật nào |
| G5 | Chủ sở hữu tự kiểm TalkBack khoảng 5 phút trên Pad | **Chưa đo** | Phiên Pad dùng hành động trợ năng ngữ nghĩa, không phải vuốt và chạm đúp của người |
| G5 | Themed icon | **Chưa đo** | APK có icon monochrome; chưa nhìn trên launcher, chưa bật giao diện theo chủ đề |
| G6 | Quiz không đổi `dueAt`, tiến độ qua hai ngày thật | **Đạt** | [Hai ngày lịch thật trên AVD](evidence/g6-real-calendar-avd.md), [ma trận quiz](evidence/g6-quiz-matrix.md), [AVD `1feabfe`](evidence/candidate-1feabfe.md): quiz sai không đổi ReviewState |
| G6 | Nghiên cứu 5 người, ít nhất 4 người đạt cả hai việc | **Chưa đo** | Có [phiếu và quy trình](FIELD-TEST.md), chưa có người học tham gia |

### Chưa đo

Các mục này không được ghi là đạt và không suy ra từ phép trên AVD:

1. G2 trên máy thật: p95 tra từ lúc nhấc ngón tới frame nghĩa, và sai lệch âm thanh tua/lặp ≤250 ms.
2. G6: nghiên cứu 5 người học.
3. G4: hết dung lượng trên Pad.
4. Nghe bằng tai: phát, tua, lặp và lời TalkBack chỉ có bằng chứng từ hệ thống âm thanh và log.
5. Themed icon trên màn hình chính.
6. Chủ sở hữu tự kiểm TalkBack khoảng 5 phút trên Pad: vuốt qua dòng "Học gói | Xóa gói" của gói hỏng, focus sau khi mở bài, lưu và đóng tra.
7. Bản sửa TalkBack của PR #164 trên Pad; mới kiểm trên AVD dùng một lần và CI.

### Phát hành

Bản phát hành `d00a8cd` dừng ở PR đã merge cộng APK ký cục bộ (SHA-256 ở [biên bản release](evidence/release-d00a8cd.md)). Không tạo tag, không tạo GitHub Release, không gửi F-Droid và không đăng APK công khai. Vì G5 TalkBack trên Pad còn **Không đạt** ở bản đã đo và các mục trên còn **Chưa đo**, bản này chưa đủ điều kiện nghiệm thu theo PRD 2.0.

## Trạng thái nghiệm thu theo PRD 2.0

Đây là bảng lịch sử trước ma trận `d00a8cd`; khi khác nhau, ma trận `6e104e7` ở trên được ưu tiên. Bảng này tách kết quả kỹ thuật theo môi trường. **Bản alpha chưa đủ bằng chứng phát hành.** Các mục cũ phía dưới là lịch sử từng phép, không phải kết quả đã chạy lại trên cùng bản hoặc cùng thiết bị.

| Mục | Đã có bằng chứng | Phần còn mở |
|---|---|---|
| G1, phát YouTube | [3/3 ID cố định trên QA Pad](evidence/turner-playback.md). [Hai phiên CS50 trên QA cũ](evidence/g1-turner-live-cs50.md): phiên 1 có 60 phút 12,55 giây qua cặp mẫu, khóa tự nhiên, pause/play, xoay màn ảo và mở lại lệch 2 ms so với pause; không xác nhận nghe. Phiên 2 có xác nhận nghe trước tua, sau tua đo được 18 phút 53,66 giây phát nền, không mở lại sau khi dừng. [Phiên AVD có khóa](evidence/g1-locked-youtube-avd.md) là phép riêng. | G1 còn mở: không ghép hai phiên. Chỉ 34 phút 48,73 giây của phiên 1 đo được sau khi đóng màn ảo. Không gán kết quả cho bản chính hoặc ứng viên `ab76cb3`. |
| G2, câu và tra | TTML 20/20 mốc. [Pad Field QA](evidence/g2-g4-pad-fieldqa.md): 30/30 nghĩa khớp phiếu qua UI, chưa đo thời gian tới pixel. [Field QA sau sửa focus](evidence/g2-fieldqa-0cf6156.md): đúng 30/30 nghĩa trên AVD, nhưng p95 tới khi lệnh kiểm thử kết thúc là **357,246 ms** không trace và **365,707 ms** có trace. Chẩn đoán trên APK riêng chưa xác định nguyên nhân. | Trên Pad, đo 30 từ từ lúc nhấc ngón đến frame nghĩa đọc được, p95 ≤300 ms; đo riêng sai số âm thanh tua/lặp thực ≤250 ms. Probe danh sách nghĩa và đồng hồ player không thay hai phép này. |
| G3, sổ từ và SM-2 | Có phép Room và UI QA: lưu từ, cụm, lịch 1 rồi 6 ngày, Quên đặt lại và chặn chấm đôi. | Các phép Room và UI chứng minh những phần khác nhau; không dùng để suy ra hiệu quả học. |
| G4, gói offline | [Pad Field QA](evidence/g2-g4-pad-fieldqa.md): tải hai gói qua UI từ fixture HTTPS, có HTTP 200 và hash khớp, mở lạnh rồi học từ tệp khi Pad vẫn có mạng. Học qua mở lạnh ở chế độ máy bay đã kiểm riêng trên AVD. Có [hồi quy gói tách hình/tiếng trong CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47785155682/job/146513440997), [thiếu chỗ thật trên filesystem giới hạn](evidence/g4-hard-space.md) và [gián đoạn giữa lượt tải](evidence/g4-partial-transfer.md). | [Tắt Wi-Fi riêng trên Pad](evidence/g4-pad-cold-aba.md): cùng PID vẫn tải audio HTTP 200; PID mới học được cả hai gói từ tệp, nhưng bước phụ đề lỗi trước khi có request media. Chưa chứng minh toàn ứng dụng mất mạng. |
| G5, Android và riêng tư | API 24/35 có CI; đã kiểm đường học và xoay vùng chọn trên QA Pad. [TalkBack trên Pad](evidence/g5-pad-talkback-focus.md): một lần vuốt tay trên màn chính chuyển tiêu điểm từ “Hôm nay” sang “Tìm”. Có [TalkBack](evidence/g5-talkback-meaning-order.md) và [đối chứng log release](evidence/g5-fdroid-f3cc8a1-offline-privacy.md) trên AVD. | Chưa đo chọn câu, tra và lưu bằng TalkBack hoặc mất/lấy lại Android audio focus trên Pad. Trace không request của phiên AVD không phải nghiệm thu mạng trên Pad. |
| G6, thời điểm ôn và quiz | [Hai ngày lịch thật trên cùng AVD](evidence/g6-real-calendar-avd.md), giữ nguyên APK và dữ liệu, quiz không đổi lịch; ca đồng nghĩa, cụm và thiếu nghĩa có đối chứng riêng. | Không chạy lại phép hai ngày để thay nghiên cứu. |
| Nghiên cứu học tập | Đã có [phiếu và quy trình đo](FIELD-TEST.md). [Tiền kiểm học liệu trên đúng alpha](evidence/learner-material-ab76cb3.md) loại TED khỏi lựa chọn song ngữ vì một dòng VI lệch nghĩa; Stanford EN-only lưu đúng cụm và mở lạnh về đúng câu trên AVD. Chưa có kết quả người học. | Cùng 5 người đồng thuận; **ít nhất 4 người trong số đó đạt cả hai việc**: tự lưu trong 180 giây và tự tìm lại đúng câu ở buổi sau. Không dùng người mô phỏng hoặc cộng hai nhóm đạt riêng. |

**Bàn giao alpha `ab76cb3`:** [APK CI, build sạch và F-Droid unsigned](evidence/handoff-ab76cb3.md). Đúng cặp APK CI đã tải hai gói mẫu qua HTTPS trên AOSP API 36. Phát, tra, lưu, ôn và quiz qua mở lạnh ở chế độ máy bay; phép học bằng gói cục bộ khi mạng bật có 0 gói tin đi từ UID ứng dụng. P95 tới frame trên AVD là 219,987 ms/30 lượt, không thay phép đo trên Pad. [Phiên TED trên cùng APK](evidence/g1-f2-live-alpha-ab76cb3.md) có EN/VI, nghe một câu, tra/lưu, ôn và về đúng 13.960 ms; đây không phải phép trên Pad hay nghiên cứu.

**Biến thể QA cục bộ `ab76cb3`, AVD API 36:** APK riêng cùng nền mã, không phải APK CI hay bản chính. Sau nâng cấp tại chỗ bằng cùng chữ ký QA lưu trữ, kiểm giữ tám bảng Room, vị trí 9.001 ms và hash hai gói mẫu. Trên một AVD riêng với đúng APK đó, 5/5 pha đạt: tải audio và video có tiếng qua UI từ fixture HTTPS, học và làm quiz sau mở lạnh ở chế độ máy bay, rồi lặp lại khi kết nối mà UID app gửi 0 packet (đối chứng tải: 322), kiểm gói hỏng/xóa và đo p95 tới callback frame 252,402 ms trên 30 lượt. Đây không phải so sánh hiệu năng giữa hai bản, phép đo loa, thao tác Pad hoặc nghiên cứu người học. Riêng [PR #144](https://github.com/thuongtin/OpenLearnTube/pull/144) giữ phép ngắt thật ở 8.192 byte trong fixture CI x86_64; pha mở lạnh, tải lại đúng hash và ba lần mở offline đã đạt.

**Bàn giao alpha `a17d381`:** [APK CI, build sạch và F-Droid unsigned](evidence/handoff-a17d381.md). Cùng cặp APK CI đạt 5/5 ca Android Share trên AVD ngoại tuyến. Một Android Share live có link trong ngoặc vào PLAYING trên AVD không GMS, có timestamp trình chiếu và AudioTrack. Không thay nghiệm thu Pad hay nghiên cứu.

**Bàn giao alpha `60e70f7`:** [APK CI, checksum, build sạch và F-Droid unsigned](evidence/handoff-60e70f7.md). PR #133 đã merge sau CI 14/14 và Devin. Một Android Share kèm URL khác trước link YouTube trên đúng APK CI mở ID cố định, MediaSession tiến tới 88.376 ms, Room tới 91.073 ms và có AudioTrack của app. Probe không xác minh được khung hình; không tính là G1 trên Pad. Các phép học ngoại tuyến, p95 và nghiên cứu tiếp tục tách theo từng bề mặt.

**QA chạy song song với bản chính:** Trên AOSP API 36 ở chế độ máy bay, đã cài APK chính lưu trữ của đợt `560a942` và QA cũ, tạo lịch sử thử bằng UI riêng của từng app, rồi chỉ nâng cấp QA lên biến thể cục bộ `f701d4e`. SHA của APK chính đã cài, UID, thời điểm cài lần đầu và SHA của cả file Room lẫn WAL giữ nguyên. QA vẫn hiện bài trên trang Hôm nay sau mở lạnh và giữ mốc 2.048 ms. Hai UID đều bị từ chối khi đọc Room của app còn lại. Đây là dữ liệu thử trên AVD, không xác nhận trạng thái hiện tại hay thao tác cài đặt trên Xiaomi Pad Mini.

**Bàn giao alpha `f701d4e`:** [APK CI, build sạch và F-Droid unsigned](evidence/handoff-f701d4e.md). Trên APK CI `c9c40ac` đã đối chiếu trùng nội dung ứng dụng với bản ứng viên, hai AVD AOSP API 36 riêng: TED trực tiếp có EN/VI, nghe một câu, tra và lưu, chấm Nhớ rồi trở lại đúng 13.960 ms. Hai gói fixture HTTPS tải qua UI và học được sau mở lạnh không mạng; 0 packet đi từ UID app khi học gói trong phiên bật mạng và p95 tra 227,189 ms/30 lượt. Kết quả trước đó vượt ngưỡng vẫn giữ nguyên. Không thay nghiệm thu Pad hoặc nghiên cứu 5 người.

**G2, đối chiếu scheduler:** Lượt chẩn đoán trên AOSP API 36, app build cục bộ từ cây mã `1c4a8ba`, ghép đủ 30 mẫu với trace không báo mất dữ liệu; p95 tới khi test quan sát được nghĩa là 184,126 ms, p95 tới callback frame bổ sung là 216,438 ms. Lượt trace rộng bị mất sự kiện, không dùng quy nguyên nhân. Chưa tái hiện 540,186 ms trên APK CI cũ; đây không phải phép đo bảng nghĩa/loa Pad.

**Bàn giao alpha `1c4a8ba`:** [APK CI, build sạch và F-Droid unsigned](evidence/handoff-1c4a8ba.md). Hai lượt chức năng trên đúng APK đạt 4/4 pha, 0 packet đi từ UID app khi học gói với mạng bật. P95 tra trên AVD: 540,186 ms và 256,809 ms; giữ cả kết quả vượt và dưới ngưỡng. Không thay nghiệm thu Pad hoặc nghiên cứu 5 người.

**Bàn giao alpha `3eea7c5`:** [Cặp APK CI, build từ checkout sạch và kiểm ngoại tuyến](evidence/handoff-3eea7c5.md). README ghim cùng commit với APK tải về. Hai pha dùng fixture HTTPS và mở lại ở chế độ máy bay đều đạt trên AVD API 36. Không thay các phép Pad hoặc nghiên cứu 5 người.

**Snapshot `a9c9467`:** [APK CI, build sạch, HTTPS và YouTube](evidence/candidate-a9c9467.md). Đúng APK CI trên AOSP API 36 đạt 5/5 pha ngoại tuyến, có đối chứng mạng, 0 packet từ UID app khi học hai gói qua mở lạnh và p95 238,954 ms trên 30 lượt. Tìm và phát TED có track hình/tiếng. Một ca YouTube live qua Android Share đi hết: phụ đề EN/VI, nghe một câu, tra và lưu, chấm SM-2, quay lại đúng câu. Chưa thay máy thật, đo loa hoặc nghiên cứu 5 người.

**G2 khi Room đang ghi:** [Đo đầu ra số trên AVD API 36](evidence/g2-cue-output-room-a9c9467.md) với build cục bộ từ cùng cây mã cho cận 127,75 ms ở 0,75× và 243,75 ms ở 1,25×, đều ≤250 ms trong mẫu. Chưa đo qua loa/tai nghe và chưa thay phép p95 trên máy tham chiếu.

**Snapshot tích hợp `51cf804`:** [APK, checksum, build sạch và gói offline](evidence/integrated-main-51cf804.md). Đúng APK CI đạt 5/5 pha trên AOSP API 36 không GMS, 0 packet đi từ UID app khi học ngoại tuyến dù mạng bật, p95 AVD 221,373 ms qua 30 lượt tra. TalkBack ở chữ 200% chọn được nghĩa thay thế; chưa thay nghiệm thu Pad và nghiên cứu 5 người.

**G4, đầu ra số từ gói tải thật qua fixture HTTPS trên APK `51cf804`:** [Đối chiếu hai gói](evidence/g4-https-digital-51cf804.md) khớp byte nguồn. Gói video có 96 mốc trình chiếu và tín hiệu tiếng đúng mẫu; gói audio có tín hiệu đúng mẫu và không có frame video. Sau mở lạnh ở chế độ máy bay, học được từ cả hai gói, quiz không đổi lịch ôn. Chưa đo loa hoặc Pad.

**F1–F4, Stanford chỉ có lời EN trên đúng APK CI `51cf804`:** [Phép AOSP API 36](evidence/live-stanford-51cf804.md) phát qua Share, nghe lại đúng biên câu, tra nghĩa VI, lưu và chấm Nhớ lên lịch +1 ngày. ADB mất kết nối trước bước mở lại. [Phép độc lập từ thẻ giả lập sau mở lạnh](evidence/stanford-cold-return-51cf804.md) sau đó phát đúng 35.559 ms thay vì mốc lịch sử 72.000 ms. Đây là hai phép riêng, không phải một lượt học xuyên suốt.

**Snapshot tích hợp `0e68dcb`:** [APK, checksum, build sạch và gói offline](evidence/integrated-main-0e68dcb.md). Đúng cặp APK CI đạt 5/5 pha trên AOSP API 36; khi bật mạng nhưng chỉ học offline có 0 packet đi từ UID app. Chưa thay bằng chứng máy thật hoặc nghiên cứu 5 người.

**YouTube live trên đúng APK CI `0e68dcb`:** [Hai lượt TED qua Share](evidence/live-ted-0e68dcb.md) đều phát. Lượt đầu chưa tải được lời EN; lượt độc lập thứ hai nhận EN/VI, nghe một lần, tra, lưu, ôn và trở về đúng 13.960 ms. Không suy thành độ ổn định của nguồn hoặc nghiệm thu máy thật.

**QA cục bộ `0e68dcb`:** [Nâng cấp cùng chữ ký trên AOSP API 36](evidence/qa-upgrade-0e68dcb.md) giữ đủ 8 bảng Room và hai gói; cả hai mở lại và phát khi mất mạng. Không phải APK CI, không cài Pad. Bộ Field QA riêng trên cùng mã xử lý đã tiền kiểm 30/30 nghĩa và thao tác phát câu trên AVD. Chưa đo frame bảng nghĩa hoặc tín hiệu loa trên Pad.

**Android 7 không GMS:** [đối chứng CI API 24](evidence/g5-minimum-api-aosp.md) đạt 57/57 trên cả AOSP mặc định và Google APIs với cùng cặp APK. Không thay nghiệm thu Pad.

**F3/G5, thứ tự nghĩa ở chữ 200%:** [Ca TalkBack vuốt ngang](evidence/g5-talkback-meaning-order.md) chọn được nghĩa thứ hai mà không cuộn hai ngón trên bản sửa cục bộ. Nguồn của nghĩa vẫn hiển thị sau danh sách nghĩa; Back trả tiêu điểm về từ trong câu. Chưa đo trên Pad.

**TalkBack với APK CI `0e68dcb`:** [Chọn nghĩa bằng cử chỉ](evidence/g5-talkback-sense-0e68dcb.md) đạt ở chữ 100% và 200% khi dùng cuộn hai ngón tay, chạm khám phá ở 200%; đường chỉ vuốt ngang vẫn bỏ qua nghĩa thứ hai trong lượt đã kiểm. Chưa đo trên Pad.

**F3/G5, nhận biết nghĩa đang chọn:** [Đối chứng trước/sau](evidence/f3-meaning-selection-a11y.md) cho thấy chỉ nút của nghĩa đang dùng mang trạng thái chọn cho trợ năng; nhập nghĩa riêng bỏ trạng thái này. Trên AVD ngoại tuyến, đã xác nhận ở cả Compose và node accessibility Android; chưa thay phiên TalkBack trên Pad.

**F1–F4, sau sửa metadata F3:** [TED trực tiếp trên đúng APK CI PR #99](evidence/f3sense-exact-live.md) có EN/VI, lưu và ôn đúng một thẻ, trở lại đúng đầu câu 13.960 ms trên AOSP API 36. Không thay nghiệm thu Pad, âm thanh hoặc nghiên cứu người học.

**F3, IPA và nguồn theo nghĩa được chọn:** [Đối chứng trước/sau](evidence/f3-selected-sense-metadata.md) bằng từ điển đóng gói trên AVD API 36 ngoại tuyến: đổi nghĩa đổi metadata, nhập nghĩa riêng không nhận nguồn nhầm, thẻ giữ đúng ngữ cảnh. Không thay phép trên Pad hoặc nghiên cứu.

**F1/F2/F3/F4, đúng APK CI tích hợp:** [Luồng học TED trực tiếp](evidence/f3cc8a1-exact-live-study.md) nhận EN/VI, nghe một lần, tra và lưu một thẻ, chấm Nhớ rồi về đúng mốc 13.960 ms trên AOSP API 36.

**F3, lưu khi bàn phím còn mở:** [Một lần chạm trên đúng APK CI](evidence/f3cc8a1-save-with-ime.md) trên AOSP API 36 ngoại tuyến; sau mở lạnh còn đúng một thẻ cùng nghĩa và câu gốc. Không suy sang thao tác lúc bố cục đang đổi hoặc máy thật.

**G5, log bản F-Droid tích hợp:** [Tra, lưu và ôn ngoại tuyến qua mở lạnh](evidence/g5-fdroid-f3cc8a1-offline-privacy.md): 841 bản ghi đúng UID, đối chứng ở cả hai tiến trình, không khớp 7 dấu hiệu nội dung học. Kết quả chỉ áp dụng cho phiên AOSP API 36 này.

**Bản tích hợp để kiểm thử `f3cc8a1`:** [APK, build sạch, kiểm hai gói ngoại tuyến và các gate còn mở](evidence/integrated-main-f3cc8a1.md). Alpha, chưa phát hành. Bổ sung một lượt tìm và phát YouTube live trên đúng APK của snapshot, cùng ca cập nhật QA tại chỗ với dữ liệu giả; cả hai trên AVD.

**Bản tích hợp để kiểm thử `08ce233`:** [APK, checksum, build sạch và các gate còn mở](evidence/integrated-main-08ce233.md). PR #86 đã merge sau 13/13 job Android và Devin. Bằng chứng live và offline được đối chiếu với APK mới theo nội dung gói; chưa thay các phép Pad hoặc nghiên cứu 5 người.

**Snapshot lịch sử PR #84:** [APK CI, phép 5/5 trên AOSP và F-Droid unsigned](evidence/pr84-integrated-candidate.md). Đo p95 224,642 ms tới callback frame, không thay đo máy thật. CI 13/13 sau lần chạy lại riêng job phụ đề; giữ kết quả fail lần đầu trong biên bản.

**F3, lưu từ trong bảng tra:** Với mục từ nhiều nghĩa, nút **Lưu từ và câu** nằm cạnh **Đóng bảng tra** và không cần cuộn ở chiều cao đủ. Khi bàn phím làm vùng còn lại dưới 160 dp, hai nút vào cuối vùng cuộn để chừa chỗ cho ô nghĩa. Đối chứng offline trên AOSP API 36, không tính thay luồng lưu/ôn/về nguồn YouTube live, máy thật hoặc nghiên cứu người học.

**Vòng học live F1–F4 trên đúng APK CI PR #86:** [YouTube → nghe câu → tra EN→VI → lưu → ôn SM-2 → nghe nguồn](evidence/pr86-live-study.md). TED qua Share mở được, dừng câu sai lệch playhead +21 ms; Room lưu đúng ngữ cảnh, chấm Nhớ lên +1 ngày và trở lại đúng 13.960 ms. Chỉ AVD AOSP API 36, không thay các gate Pad, ngoại tuyến hoặc nghiên cứu.

**F3/F7, dấu kết hợp trong phụ đề:** [Đối chứng UI trên AOSP API 36](evidence/f3-combining-marks.md) xác nhận bản cũ chọn thiếu dấu và trả nhầm mục từ. Bản sửa tra đúng EN→VI, lưu nguyên cue và mốc, che cả hai cách viết tương đương trong quiz và không đổi lịch ôn. Phép này dùng fixture cục bộ, không thay Pad hoặc nghiên cứu người học.

**Snapshot tích hợp trước đó `b9b5b3d`:** [bàn giao, checksum và trạng thái hiện hành](evidence/integrated-main-b9b5b3d.md). [CI 13/13](https://github.com/thuongtin/OpenLearnTube/actions/runs/47636412994), build sạch và F-Droid unsigned đã kiểm. Đúng APK CI đạt 5/5 pha tải và học ngoại tuyến trong phạm vi fixture trên AOSP API 36, 30 lượt tra tới frame p95 286,231 ms. Chưa nghiệm thu máy thật trên bản này hoặc nghiên cứu 5 người. Các mốc phía dưới mô tả từng bản tại thời điểm đo.

**G4, đầu ra số ngoại tuyến:** [Đúng APK CI snapshot b9b5b3d](evidence/g4-integrated-digital-output.md) phát tín hiệu âm thanh khớp file nguồn ở cả gói chỉ âm thanh và gói video. Gói video có 91 mốc trình chiếu mới; gói chỉ âm thanh không có khung hình. Thu riêng UID trên AOSP API 36, không thay đo loa, Pad hoặc phép tải HTTPS đã có.

**Release không debuggable:** [ca nâng cấp và quay lại trên AVD](evidence/integrated-nondebug-upgrade-b9b5b3d.md) với hai APK cùng khóa dùng một lần. Mở lạnh giữ thẻ, lượt ôn, lịch sử và hai gói; cả hai gói phát sau cập nhật. Chưa có APK ký khóa ổn định cho Pad; không phát hành.

**G4/G2 trên bản ghép cục bộ 9545e06:** [Cửa sổ 320×480 dp, đúng APK đã cài](evidence/g4-integrated-compact-9545e06.md). Hai gói tải qua UI và học sau mở lạnh; quiz giữ lịch, lỗi mất file không xóa thẻ, 30 nghĩa đầu hiện không cuộn bảng (p95 211,026 ms). Đây không phải kết quả Pad hoặc CI.

**G5, bước Android Lint:** [Đối chứng lỗi và hoàn tác](evidence/g5-android-lint-gate.md). Bản cục bộ `e846491` giảm 16 lỗi opt-in Media3 xuống 0, giữ nguyên 19 cảnh báo; chuẩn bị bắt buộc chạy lint trước khi xuất APK CI. Chưa chạy workflow này trên GitHub hoặc kiểm máy thật.

**F1/G1, cuộn lời ở cỡ chữ 200%:** [Đối chứng giữ nhãn đệm cạnh trình phát](evidence/g1-buffering-transcript.md). Bản cục bộ `6242fa6` vẫn hiện trạng thái khi câu 50 đang ở vùng nhìn thấy; tiếp tục phát không kéo danh sách về đầu. Bộ `player-errors` đạt 8/8 trên AOSP API 36; không thay CI, Pad hay bài người học.

**Bản ghép cục bộ 17f176a:** [Build sạch và đúng APK đã cài](evidence/local-bundle-17f176a.md). 27 unit test đạt, 1 live test chủ động bỏ qua; suite mặc định trên AOSP API 36 không GMS báo `OK (48 tests)`. Ca TLS lab cần CA riêng không có trong APK chuẩn, nên không tính đạt trên chính APK này. Không thay CI, Pad hoặc nghiệm thu người học.

**F1/G1, phản hồi khi đệm:** [Đối chứng đỏ/xanh và hoàn tác](evidence/g1-buffering-status-rc78.md) cho thấy bản sửa cục bộ `bca4e8e` báo đúng BUFFERING, giữ ưu tiên lỗi HTTP 403 và đạt 7/7 ca `player-errors` trên AOSP API 36. Không đổi thời gian mở video, chưa vào PR #78 hoặc APK CI.

**G1, trace live riêng trên AOSP:** [Stanford một Share](evidence/g1-live-startup-trace-rc78.md) đạt PLAYING sau 6.544 ms; resolve 4.121 ms, hai luồng HTTP 200, từ lần đọc đầu của luồng chậm hơn tới PLAYING 200 ms. Không tái hiện hoặc giải thích được lượt cũ khoảng 78 giây.

**G1, thời gian mở video:** [Đối chứng TLS loopback](evidence/g1-startup-attribution-rc78.md) giữ body hình hoặc tiếng 2.600 ms đều giữ player BUFFERING; ca metadata audio ở cuối cần thêm byte range. Chưa xác định nguyên nhân lượt Stanford khoảng 78 giây.

**Chuẩn bị nghiên cứu:** [Tiền kiểm Stanford](evidence/learner-stanford-preflight-rc78.md) nhận 244 đoạn EN thủ công, nguồn không quảng bá VI trong lượt đo. Chưa chọn bài song ngữ, chưa đo người học. [Tiền kiểm trên đúng APK CI](evidence/learner-stanford-en-only-rc78.md) tra được nghĩa VI, lưu đúng cụm và về đúng 35.559 ms sau mở lạnh với lời chỉ EN. Lượt mở ban đầu chờ nhiều; chưa khóa bài hoặc đo người học.

**Chuẩn bị nghiên cứu, cây mã main 46a77bc:** [Tiền kiểm UI Stanford trên đúng APK CI](evidence/learner-stanford-ui-46a77bc.md): hai lần cuộn tìm cue, nghe một lần, tra EN→VI, lưu cụm và về đúng 35.559 ms từ thẻ Ôn sau mở lạnh. Đây là AVD cùng ngày, không đo 180 giây với người học, không thay Pad hoặc nghiệm thu nghiên cứu.

**G2, phân định phụ đề TED:** [DOM kiểm TTML trước parser](evidence/g2-live-ttml-before-parser.md) khớp 476/476 khoảng với parser. VI ở hai mốc đầu đã sớm 8.496 ms trong đầu vào; không suy offset toàn bài hoặc đóng G2.

[Tiền kiểm cụm cho nghiên cứu](evidence/learner-phrase-preflight-rc78.md) đạt lưu nghĩa riêng và quay từ thẻ Ôn về đúng cue trên AVD. Phụ đề VI ở cue này không cùng nghĩa với EN; chưa chốt bài thử song ngữ, chưa đo người học.

**G5, log release từ payload F-Droid #78:** [Phiên ngoại tuyến qua mở lạnh](evidence/g5-rc78-fdroid-privacy.md) có 673 bản ghi đúng UID, đối chứng ở cả hai tiến trình và 0/7 dấu hiệu nội dung học. Chỉ tính cho AOSP API 36 ngoại tuyến.

**G5, audio focus trên APK CI #78:** [Ba ca mất focus và hai lần tiếp tục lặp](evidence/g5-rc78-focus.md) đạt trên AOSP API 36 ngoại tuyến. Đây là trạng thái MediaSession, không phải phép đo loa hoặc Pad.

**Cập nhật tại chỗ từ main lên #78:** [Đối chứng chữ ký và hai gói đã có](evidence/rc78-same-signer-upgrade.md). AVD API 36 giữ 8 snapshot bảng và hash gói khi cùng chữ ký; APK CI nguyên gốc khác chữ ký bị Android từ chối. Không áp kết quả này cho Pad.

**YouTube live trên đúng APK #78:** [Một lượt TED xuyên suốt](evidence/rc78-exact-live-ted.md): 229 EN / 247 VI, nghe một lần đến 16.047 ms, tra-lưu-ôn và về đúng 13.960 ms trên AOSP. CI 13/13 sau retry riêng voice-lookup. Không đo âm thanh loa hay thao tác Pad.

**Ứng viên PR #78:** [Biên bản APK CI khớp cây mã](evidence/rc78-exact-apk.md): 5/5 pha AOSP, hai gói qua UI, học khi mất mạng và 0 packet khi mạng bật, p95 235,994 ms trong một lượt AVD; F-Droid local đạt. CI lần đầu 12/13 và Devin bỏ qua; chưa nghiệm thu Pad hoặc người học.

**G4, dừng tiến trình trên ứng viên tích hợp:** [Hồi quy patch chẩn đoán có ngữ cảnh](evidence/g4-readiness-context.md). Mốc dừng 8.192 byte; tự dọn khi mở lại, tải đúng hash, ba lần mở lạnh không mạng và dữ liệu học giữ nguyên trên AVD.

**G4, bản ghép cục bộ:** [Cửa sổ thấp 1080 × 830 ở chữ 200% và gói hình/tiếng tách](evidence/g4-integrated-pin-transfer.md). Hủy ở cue 50, tải lại, học ngoại tuyến và từ chối gói mất tệp âm thanh đạt trên AVD. Không phải APK CI của PR #77 hoặc nghiệm thu Pad.

**F5/G4, hủy tải sau khi rời bài:** [Đối chứng và hồi quy trên AOSP API 36](evidence/g4-cancel-across-navigation.md) sửa lỗi nút hủy biến mất ở Thư viện dù đang tải 8 KiB. Bản sửa giữ đúng tên gói ngay cả khi mở bài khác thiếu lời; hủy đóng kết nối, giữ gói/thẻ/lịch cũ, tải lại và học máy bay đạt. Pha hoàn tất không có nút hủy. Chưa thay kiểm Pad hay CI của ứng viên.

**F5/G4, gói video ghép hai stream riêng:** [Ba lượt AOSP API 36](evidence/g4-split-streams-rc76.md) xác minh tải từ UI, mở lạnh hai gói khi mất mạng, ghép hình/tiếng từ hai tệp, tra/lưu/ôn và không báo sẵn sàng khi mất riêng tệp tiếng. APK lab từ mã ứng viên `c6b0576`. [CI x86_64 API 36 của PR #145](https://github.com/thuongtin/OpenLearnTube/actions/runs/47785155682/job/146513440997) kiểm riêng video ghép từ hai tệp: cả hai pha đạt, 1 GET hình và 2 GET tiếng, tệp khớp byte nguồn. Sau đóng/mở ở chế độ máy bay, cả hai gói phát được; xóa tệp tiếng của gói ghép khiến app từ chối riêng gói đó, vẫn giữ gói chỉ âm thanh, thẻ và lịch ôn. Đây là fixture HTTPS của dự án, không phải tải YouTube hay phép trên Pad.

**G5, release c6b0576:** [Phiên log offline trên AOSP](evidence/rc76-release-privacy.md) có 596 bản ghi đúng UID app, 3 đối chứng trình phát và không thấy 7 dấu hiệu nội dung học qua lưu/ôn, quiz và lọc Thư viện. Không tính cho các UID khác, thiết bị thật hay người học.

**YouTube live, đúng APK CI c6b0576:** [Phiên TED trên AOSP API 36](evidence/rc76-exact-live-ted.md) nhận EN/VI, dừng câu +41 ms theo MediaSession, tra/lưu, chấm Nhớ và trở lại đúng 13.960 ms. Không tính nghiệm thu âm thanh trên Pad, YouTube cho ID khác hay với 5 người học.

**Ứng viên PR #76, c6b0576:** [Biên bản APK CI khớp cây và bề mặt kiểm](evidence/rc76-exact-apk.md). CI 13/13; AOSP API 36 đạt 5/5 pha học offline, sau bật mạng vẫn 0 packet từ UID app, p95 AVD 227,624 ms. Build F-Droid unsigned đạt. Devin bỏ qua vì hết credits; chưa merge hoặc thay các gate Pad/người học.

**G4, xác minh song song:** [Hồi quy và đối chứng AVD](evidence/g4-concurrent-pack-verdict.md) xác nhận và sửa lỗi mất kết quả khi hai gói đồng thời hoàn tất; tải gián đoạn, mở lạnh và học lại cả hai gói đạt trong lab ARM64. Không thay kiểm Pad hoặc dùng kết quả ARM64 tính đạt cho CI x86_64.

**Bản ghép cục bộ 367b920:** [Biên bản G4/G5](evidence/rc-stacked-offline-367b920.md): AVD API 36 đạt hai gói học offline qua mở lạnh, quiz không đổi lịch, 0 packet UID app khi học gói dù mạng bật. Đây là APK cục bộ, chưa có CI/review; không thay Pad hoặc 5 người học. [Tìm và học từ YouTube trên cùng APK](evidence/g1-live-search-367b920.md): 20 kết quả, mở đúng ID ở hàng đầu, nghe/tra/lưu/ôn và về đúng 13.960 ms.

**Snapshot 06/12/2026:** [APK CI khớp main af5b8ed](evidence/release-snapshot-af5b8ed.md) đạt 5/5 pha AOSP, gồm tải hai gói fixture qua UI và 30 lượt tra tới frame (p95 230,698 ms). F-Droid build không ký từ đúng main đạt. Không thay nghiệm thu Pad, phụ đề YouTube live hay nghiên cứu 5 người. [Snapshot trước đó: 213495e](evidence/release-snapshot-213495e.md).

**YouTube live, c5ce144:** [Một lượt bật Học trên AVD](evidence/g1-live-captions-c5ce144.md) phát được media qua Share nhưng chưa nhận lời EN do HTTP 429. [Lượt độc lập af5b8ed với eIho2S0ZahI](evidence/g1-live-captions-af5b8ed.md) cũng phát được media, nhưng đúng một request EN trả HTTP 429; không dùng bài mẫu thay kết quả live.

**YouTube live, be28986:** [Lượt TED trên AVD](evidence/g1-live-captions-be28986.md) phát hình/tiếng qua Share, nhận 229 đoạn EN và 247 đoạn VI từ nguồn, không dùng cue lưu sẵn. Probe dừng sau khi chọn hàng lời vì chưa thấy “Nghe một lần”; chưa xác nhận nghe lại câu, tra/lưu, ôn và về đúng đoạn trên YouTube. [Ca xuyên suốt TED trên đúng APK](evidence/g1-live-study-be28986.md): phát một lần và dừng tại 16.070 ms (cue 13.960–16.046 ms), tra EN→VI, lưu đúng ngữ cảnh, chấm Nhớ và mở lại đúng 13.960 ms qua Thư viện. Đạt một ca YouTube live trên AVD, không thay phép khóa/phát dài, đo âm thanh trên Pad hoặc nghiên cứu 5 người.

**F7: nghe mẫu từ quiz.** [AVD kiểm dừng theo câu lưu và giữ câu trả lời khi Back](evidence/f7-quiz-sample-cue.md), kể cả ca URL fixture trả 410 rồi lấy liên kết mới. [Ca đối chứng chờ Room phát thẻ](evidence/f7-quiz-hydration.md) vẫn dừng đúng biên sau khi lấy URL mới. Đây không phải nghe loa trên Pad hay thử với người học.

**F1/F2, đổi URL hết hạn:** [Đối chứng AOSP API 36](evidence/f2-renew-study-cue.md) cho thấy app cũ làm mất biên câu sau HTTP 410. Bản sửa giữ Nghe một lần và Lặp câu, không gọi lại link hết hạn. Phép này dùng fixture và không thay phần kiểm Pad.

**G6: ma trận cùng ngày.** [AVD API 36 trên 756369b](evidence/g6-quiz-matrix.md): hai từ đồng nghĩa, cụm, thẻ thiếu nghĩa, không đủ nhiễu và đủ ba lựa chọn; quiz không đổi lịch ôn hoặc thống kê. [Mở lạnh đúng AVD và APK ngày tiếp theo](evidence/g6-real-calendar-avd.md) cũng đạt: thẻ đến hạn, quiz không đổi lịch, và thẻ ôn mở đúng câu. Chưa thử với người học. Cùng biên bản có kết quả cài mới và mở lạnh APK CI khớp cây mã main 756369b.

**Alpha; chưa nghiệm thu toàn bộ MVP.** Các phép đo trên Pad thật bên dưới bổ sung kết quả AVD/CI, không thay thế các ca chưa thực hiện. Chưa có nhóm 5 người học.

Xem [execution-notes.md](../execution-notes.md) cho trạng thái tổng hợp và [APK CI dfe1f87 sau sửa checkpoint](evidence/release-snapshot-dfe1f87.md). [Phép kiểm trên đúng binary e83d7ae trước sửa](evidence/release-journey-e83d7ae.md). Lần kiểm lịch sử từ main sau PR #2 gồm: tải qua nút UI trên AVD, mở lạnh sau khi ngắt mạng, đếm gói tin theo UID khi mạng bật và 30 lần tra đến frame bảng nghĩa. Các bảng bên dưới giữ kết quả theo thời điểm, không phải trạng thái tổng hợp mới nhất.

**Snapshot APK khớp main c5ce144.** [Bốn pha chức năng offline và đối chứng G2](evidence/release-snapshot-c5ce144.md): 0 gói tin đi từ UID app khi học gói offline với mạng bật; p95 trên đúng APK CI 758,7875 ms. Hai cặp AVD local giảm p95 với PR #38 nhưng vẫn vượt ngưỡng 300 ms. Pad và nghiên cứu người học chưa cập nhật.

**G2 sau PR #23.** [APK CI khớp main 0e08f95](evidence/g2-prewarm-exact-apk.md): đạt bốn pha chức năng ngoại tuyến trên AVD nhưng p95 tra tới callback frame vẫn 508,276 ms. Có đối chiếu riêng 30 chạm bằng ảnh; không thay nghiệm thu thời gian lên bảng nghĩa hoặc đầu ra loa trên Pad.

<a id="avd-b46e8db"></a>

### Snapshot b46e8db: ba phép AVD độc lập

**Nguồn tải:** [artifact OpenLearnTube-debug, run 47498382866](https://github.com/thuongtin/OpenLearnTube/actions/runs/47498382866/artifacts/15923542273). Giải nén rồi chạy `shasum -a 256 -c SHA256SUMS`: **app-debug.apk** có SHA-256 `53533c7c6e06de5f4a6106d5ca5cf68b9a0fd88f6ce49f2419fd4f825c6f3736` (không phải hash ZIP). PR #12 HEAD `bba57824` và main `b46e8db` có cùng Git tree `f42d70b757a034bdf9e8796010a61404a111bc9e`. Chỉ phép Share dưới đây dùng đúng binary CI; hai phép còn lại dùng build riêng từ cùng main. Cả ba đo ngày 05/12/2026 trên AVD API 36; không có bản phát hành mới.

**F1: Share qua mạng.** Trên AVD mới, không tài khoản/proxy, xác minh hash APK đã cài. Với từng ID trong `SourceLiveTest`, gửi đúng một Android `ACTION_SEND text/plain`, chọn OpenLearnTube, để chế độ Học tắt. Không nạp lời, tải gói hay thử lại; dừng toàn phiên nếu gặp từ chối/403/429. Với NewPipeExtractor v0.27.1, cả ba lượt vào player qua UI, chọn cả track hình và tiếng; không có gói offline. Kết quả từng lượt:

| ID theo thứ tự thử | Vị trí app (ms) | Timestamp trình chiếu trên SurfaceView của app |
|---|---:|---|
| `jNQXAC9IVRw` | 1.649 → 16.909 khi phát; kết thúc ở 19.017 | 127 mốc khác nhau trong 8,40 s cuối mẫu |
| `eIho2S0ZahI` | 820 → 2.931, rồi BUFFERING ở 2.931 | 38 mốc mới trong 1,47 s; chỉ xác nhận phát một đoạn |
| `UF8uR6Z6KLc` | 2.261 → 9.109 | 193 mốc mới trong 6,40 s |

Sau ba lượt, chỉ với ID cuối: pause bằng MediaSession ở 21.816 ms; lịch sử lưu 21.822 ms. Dừng tiến trình, mở lạnh và chọn lại hàng lịch sử: mốc khác 0 đầu tiên ở 21.822 ms khi BUFFERING, sau đó PLAYING và có thêm 35 mốc hình. Lệch **0 ms so với lịch sử, +6 ms so với pause**. Khi tái lập, đối chiếu checkpoint của app và timestamp của đúng layer, không ngoại suy playhead. Đây không phải phép đo loa, từng request HTTP, hay 60 phút trên Pad.

**F2: chạy đúng job phụ đề.** [Biên bản ba lớp phụ đề và mở lạnh bookmark](evidence/f2-caption-ci-routing.md): tách job khỏi lỗi media, xác nhận cả ba pha thật sự chạy trên AVD. Không tính các lần CI trước đó chạy nhầm bộ lỗi media là bằng chứng F2.

**F2: trạng thái nút Học trong bài kiểm.** [Đối chứng AVD API 36](evidence/f2-study-toggle-readiness.md): khi giao diện Watch chưa xuất hiện, test cũ bỏ qua thao tác; test mới đợi nút rồi kiểm đủ 6/6 ca, gồm mở lạnh đúng ba bookmark. Không đổi mã app hoặc kết luận nguyên nhân timeout CI cũ.

**F2: điều khiển học trên bài mẫu cục bộ.** Trong AVD riêng, chạm nút tốc độ, chọn cue [3.000, 6.000) ms, ẩn lời rồi chạm Nghe một lần/Lặp câu. Quan sát Media3 và cây Compose, không điều khiển qua API player. Ở 0,75×, playhead tiến 629 ms trong 867 ms thực; one-shot dừng tại 6.008 ms. Ở 1,25×, playhead tiến 1.018 ms trong 861 ms; hai vòng quay từ 6.051 và 6.012 về 3.000 ms. Khi ẩn, không còn câu EN/VI hay token của fixture trong cây; hiện lại đúng cue. Chạm Phát liên tục khi còn ẩn: ra khỏi vòng, đến 6.308 ms, hiện lại đúng câu kế. Probe UI 1/1 đạt. Đây là đồng hồ media, **không phải** sai số nghe tại hai tốc độ; [phép đầu ra số](evidence/g2-digital-summary.md) đo ở 1×. [Phép thu số bổ sung trên main 19f148a](evidence/g2-rate-output.md) đo biên ở cả 0,75× và 1,25× trên AVD; vẫn chưa đo đầu ra loa Pad.

**G5/F5, không có Google Play Services:** [4/4 pha trên AOSP API 36](evidence/g5-aosp-no-gms.md) với đúng APK CI c5ce144, không đăng nhập. Không đo Pad hay loa.

**G5: log của APK release.** Build sạch `:app:assembleRelease`, ký thử một lần chỉ để cài lên AVD; hash APK đã cài `6bc4381fe67d55b201f293f65f06a3ee42132f18cb7a9d6ebbc46e2bc5a6debf`. Manifest và cờ package không có debug; `run-as` bị từ chối. Không có mạng mặc định. Qua UI: tra từ → mở rộng thành cụm → nhập nghĩa fixture → lưu → lật thẻ, đối chiếu cụm/nghĩa/câu → Nhớ. Số đến hạn/lượt ôn/thẻ mới từ 1/0/1 thành 0/1/1. Đọc Logcat lọc `--uid` ngay trên AVD từ trước mở app đến sau khi chấm; kiểm UID/PID và mốc thời gian trong từng bản ghi. Trong 134,171 s có **251 bản ghi** (main/system/events/crash: 231/3/17/0), gồm một đối chứng `OLT-Player` sẵn có. Không khớp dấu hiệu nào trong năm chuỗi: từ, cụm, câu nguồn, nghĩa từ điển và nghĩa tự nhập. Rà riêng mã production: Player ghi mã lỗi/track; Source ghi trạng thái chẩn đoán, không ghi nội dung tra. Không đọc log của TTS/IME/tiến trình khác, không bấm đọc TTS, không suy rộng mọi luồng; đây không phải phép đếm gói tin.

**Truy nguyên:** đã kiểm toàn bộ mục của từng `SHA256SUMS`. Tên biên bản cục bộ và SHA-256 của chính manifest (không đính kèm binary, log hay dữ liệu thô):

| Thư mục biên bản | SHA-256 của SHA256SUMS |
|---|---|
| `pr12-live-share-20261205-153831` | `8244a8188274863904f4a196a6bb2190a3158b393ece0f14181663067729ce5d` |
| `f2-controls-20261205-153437` | `f876c111d53c5de0af0c407b589b29d798112ab847eebde781e425946c1f3576` |
| `g5-release-log-20261205-154720` | `2cc41995a8af6e846bd408da268b7de12d7b1e82fda21fe229b5c4dcee33eb63` |

### G1: phát khi màn hình AVD tắt

[Biên bản trên đúng APK CI](evidence/g1-screen-off-avd.md): 120,160 giây màn hình tắt sau pause/play hệ thống, 12/12 checkpoint tiến, mở lại lịch sử lệch 16 ms. Fixture offline, không đo loa hoặc khóa bảo mật trên Pad.

**G1, nguồn YouTube live trên AVD có khóa:** [biên bản phiên 61 phút, pause/play hệ thống, 183 mẫu](evidence/g1-locked-youtube-avd.md). Không thay nghe thực, khóa trên Pad, xoay hay khôi phục từ lịch sử.

Kiểm lại trên [đúng APK CI a9c9467](evidence/g1-a9c9467-locked-hour.md): 3.660,242 s thực, Room tiến 3.607.194 ms, 183 mẫu khóa. 54/54 mẫu âm thanh có cùng một luồng ở hai nguồn hệ thống; chỉ kết luận tại thời điểm lấy mẫu. Không thay nghiệm thu G1 trên Pad.

### G4: tiến trình dừng giữa lượt tải

[AVD API 36](evidence/g4-process-loss.md): dừng app khi staging thực có 8.192 byte, mở lại tự dọn, dữ liệu học và gói cũ giữ nguyên. Tải lại đúng checksum rồi tra được từ trong gói audio ngoại tuyến. Không thay phép tải UI trên Pad.

**G4, cửa sổ thấp:** [AVD 1080×830, chữ 130%](evidence/g4-short-window.md): hai gói truy cập riêng; gói audio mở lạnh không mạng, phát và tra đúng câu. Không thay phép trên Pad.

### G4: thiếu chỗ có giới hạn cứng

**Đạt hai ca độc lập trên AVD API 36**, từ main sau PR #4. Trên filesystem 4 MiB dành riêng cho gói, UI từ chối ngay khi chỉ còn 524.288 byte. Ở ca khác, sau 8.192 byte tải thành công, syscall ghi file audio staging trả ENOSPC thực. Cả hai lần chỉ gói video cũ hiện sẵn sàng, không còn staging; digest của thẻ, lịch ôn và gói cũ giữ nguyên kể cả sau mở lại. Giải phóng riêng file giữ chỗ rồi bấm tải lại: audio đủ 42.554 byte và đúng SHA-256. [Số đo từng bước và cách tái lập](evidence/g4-hard-space.md). Không phải kết quả trên Pad.

### G5: TalkBack

<a id="g5-talkback"></a>
**Đạt luồng học bằng cử chỉ TalkBack trên AVD**, không chỉ bind dịch vụ. Ở main `747a001`, AVD API 36, TalkBack 16.0.0.738667889, vuốt để chuyển focus, chạm khám phá và chạm đúp ngoài nút để kích hoạt. Observer chỉ đọc của lab đối chiếu 31 mốc accessibility focus hiện hữu. Từ transcript 0:00 sang 0:03 → chọn *ticket* → nghĩa “Vé.” → lưu. Sau mở lạnh thấy 1 thẻ đến hạn. Ở chữ 200%, lật thẻ qua từ, nghĩa, câu và “Nghe lại đoạn gốc”: player chạy ở 3.018 ms, đúng cue 3.000 ms và câu nhận focus. Tạm dừng trên câu, chọn *pick* → “Thêm từ sau” → *pick up*, lưu cụm rồi chấm thẻ *ticket*. Mở lạnh lần hai: còn 1 đến hạn, 1 lượt ôn, 2 thẻ mới; lật được thẻ *pick up* đúng câu.

Có lần chuyển trang đưa focus về “Hôm nay”. Đường kỹ thuật vẫn đi tiếp được, nhưng chưa chứng minh người mới tự tìm bảng nghĩa. Không đo giọng đọc hay trải nghiệm loa; không có người tham gia. Khi có người dùng được duyệt, dùng [phiếu hiện có](FIELD-TEST.md) và quan sát khả năng tự tìm đường mà không chỉ vị trí nút.

### Cập nhật Pad thật, 05/12/2026

| Hạng mục | Đã đo | Còn mở |
|---|---|---|
| G1: nguồn mạng | **3/3 ID cố định** phát qua mạng bằng UI QA; từng ID có playhead tăng, frame trình chiếu và AudioTrack. Hai video dài chỉ kiểm một đoạn; video Stanford từng chờ ≥41,341 s ở vị trí 0 trước khi phát. [Bảng từng ID, cách đo và giới hạn](evidence/turner-playback.md). | Chưa xác nhận nghe bằng tai cho riêng các video YouTube; không gọi lại phụ đề từng bị 429. Đây không phải cập nhật tại chỗ APK CI gốc. |
| G1: nền, xoay, khôi phục | Phiên riêng dùng fixture: 60 phút 09,357 s phát nền thực, đã kiểm pause/play qua session và có xác nhận nghe. File cũ có lỗi PTS AAC, không đạt chẩn đoán chênh hai đồng hồ ±2 s. Với AAC ngắn đúng cadence, sau mở lại tiến trình và chọn hàng lịch sử: Room 3.762 ms, PLAYING đầu 3.802 ms (lệch 40 ms). Xoay riêng display QA khi phát TED: hình tiếp tục trình chiếu và vị trí tăng. | Panel chính ON trong các mẫu; còn khóa/tắt tự nhiên và mở lại vị trí của nguồn mạng. Chưa có ca gộp video mạng dài, nền và khóa trên Pad. |
| G2: câu và tra | Probe thành phần trên Pad dùng parser production: 20/20 mốc TTML. Sau warm-up, 30/30 từ có nghĩa; p95 hai lượt 0,146 và 0,117 ms tới khi trả danh sách. UI QA tra được nghĩa “Vé.” cho **ticket**. | Chưa đo sai lệch âm thanh ≤250 ms; p95 thành phần không bao gồm khởi tạo DB/vẽ UI. |
| G3: lưu và ôn | UI QA lưu **ticket** và **pick up** thiếu nghĩa, lật/chấm hai thẻ thành hai lượt; giữ số thẻ và lịch qua mở lại. Probe Room riêng trên Pad kiểm lưu trùng, hai ngữ cảnh, SM-2 1/6 ngày, Quên và chặn chấm trùng. | Không coi probe trong thư mục tạm là toàn bộ tổ hợp qua UI hoặc bằng chứng học viên ghi nhớ. |
| G4: offline | Probe trên Pad tải fixture HTTPS của dự án: cả gói audio và video có tiếng đều có 3 cue EN và 3 cue VI. Gói dùng để kiểm UI audio ngắn là gói **seed** riêng: [sinh từ PCM](../tools/make-short-fixture.sh), [kiểm cadence](../tools/check-short-cadence.py), 99 s và 0 khoảng PTS thừa. | Phiên 05/12 chỉ có probe và gói seed. [Phiên 08/12 trên Field QA](evidence/g2-g4-pad-fieldqa.md) đã tải hai gói HTTPS qua UI và học từ tệp sau mở lạnh; chưa kiểm khi ứng dụng mất mạng trên Pad. |
| G5: Android và riêng tư | Trên Pad, vùng chọn **pick up** và câu gốc còn nguyên sau xoay dọc/ngang/về dọc trong màn riêng. Luồng học chính đã chạy qua UI. Trên AVD, bài test UI chạy khi TalkBack được bind; mất audio focus tạm thời chuyển PLAYING → PAUSED → PLAYING khi lấy lại focus. | [Cập nhật 08/12](evidence/g5-pad-talkback-focus.md): đã thấy một lần vuốt tay chuyển tiêu điểm trên màn chính. Chưa đo luồng học bằng TalkBack, mất/lấy lại audio focus trên Pad hoặc trace theo UID trong phiên offline khi mạng còn mở. Xoay màn riêng không thay cho kiểm panel khóa. |
| G6: quiz và tiến độ | Quiz cụm trả lời sai rồi đúng, câu tiếp trả lời đúng; due, revision và số sự kiện không đổi do quiz. Mở lại cho thấy 0 đến hạn, 2 lượt ôn và 2 thẻ mới. Probe riêng trên Pad kiểm đồng nghĩa/thiếu nghĩa/đủ nhiễu. | Chưa đo ngày kế tiếp trên Pad hay nghiên cứu 5 người. Phép G6 kỹ thuật qua hai ngày lịch đã đạt riêng trên [AVD được giữ từ ngày 1](evidence/g6-real-calendar-avd.md); không đổi đồng hồ. |

### Baseline lịch sử trước phép thử Pad

Các hàng sau ghi đúng bề mặt AVD/CI **tại thời điểm baseline**. Thiết bị local là AVD arm64 API 36 riêng, không có đầu ra loa thực; CI dùng emulator x86_64 API 24/35.

| Gate / chức năng | Đã đo | Phần chưa nghiệm thu |
|---|---|---|
| G1 / F1 | Search “TED education” JVM trả 20; ba ID cố định lấy được stream/TTML. Trên AVD, search từ app, mở từng ID, ExoPlayer tiến đồng hồ và chọn cả audio lẫn video. Nguồn, nhánh và mốc chi tiết bên dưới. Media3 do service sở hữu, hỗ trợ muxed/split, Share, tìm/link, history, bookmark. | Chưa xác nhận tiếng nghe thực tế, video dài 60 phút, khóa màn hình và pause/play từ hệ thống, sai số khôi phục ≤2s trên máy thật. |
| G2 / F2-F3 | Unit 20/20 mốc, khoảng trống, overlap và ghép VI tối đa. AVD phát/lặp cả cue cuối và giữ câu sau one-shot; Compose tap “pick”, thêm từ thành “pick up”, sửa nghĩa và lưu. 30 mục từ trên dữ liệu thật, p95 7,13 ms trong một lượt AVD đã warm-up. | Không suy kết quả acoustic ≤250 ms hoặc p95 máy thật từ đồng hồ media/AVD. Cần chạy cả bộ mẫu thiếu EN, tự sinh và TalkBack trên máy tham chiếu. |
| G3 / F3-F4 | Room: cùng span cập nhật, khác cue không gộp, cụm trống nghĩa lưu được. Đóng DB rồi mở lại, SM-2 1/6 ngày, Quên reset, bảo vệ revision khỏi chấm đôi; UI lưu/lật/chấm. Có bản sao câu/nguồn/mốc trên thẻ. | Đã kiểm bằng fixture và AVD, không phải nghiên cứu trí nhớ. |
| G4 / F5 | Hai gói HTTPS từ fixture tự tạo của dự án: audio AAC và MP4 hình+tiếng, kèm EN/VI. Sau force-stop và bật airplane mode, tiến trình mới mở từng file, ExoPlayer chọn đúng loại track, tra/lưu, recreate Activity còn selection, ôn được. Kiểm hỏng/thiếu file, thiếu EN, hủy, thiếu chỗ mô phỏng, lỗi IO mô phỏng, xóa gói không xóa thẻ. | Không gọi fixture là tải YouTube thật; không giả lập cạn ổ đĩa cá nhân. Chưa xác nhận tai nghe/loa trên máy thật. |
| G5 / Android và privacy | Android instrumentation và Compose UI (bài mẫu), 200% cỡ chữ trên AVD. Trong pha airplane UID có delta TX=0, RX=0 byte; không phải packet capture lúc mạng mở. Không GMS, backup bị loại, không micro/analytics. CI và APK từng commit tại [PR](https://github.com/thuongtin/OpenLearnTube/pull/1/checks). | Còn TalkBack bằng người dùng, mất audio focus, network trace và phiên học trên máy thật. |
| G6 / F6-F7 | UI quiz điền sai rồi đúng, đối chiếu lịch không đổi; unit từ đồng nghĩa/cụm/thiếu nghĩa và bộ nhiễu được kiểm. Thẻ mới, lịch sử vị trí, lượt ôn theo ngày riêng. Fake ngày trên Room, không đổi giờ máy người học. | Chưa có người quay lại buổi sau. |

## Spike và bằng chứng

Extractor **v0.27.1**. Host JVM và AVD không đăng nhập, cùng ngày 05/12/2026 (UTC+7). Không thay ID sau đo; không lưu link stream hoặc nội dung riêng.

| ID cố định | Cue EN parse được JVM / AVD | AVD: renderer chọn track, đồng hồ tiến | Cue đầu, ms |
|---|---:|---|---|
| jNQXAC9IVRw | 6 / 6 | audio + video | 1200–3360 |
| eIho2S0ZahI | 229 / 229 | audio + video | 13960–16046 |
| UF8uR6Z6KLc | 244 / 244 | audio + video | 7470–10369 |

- [Spike JVM](evidence/spike-youtube-jvm.xml); [kết quả emulator](evidence/android-local.txt). Instrumentation không mặc định gọi YouTube. Pha live opt-in tách khỏi suite offline/CI.
- Hash archive từ điển: f8bd5032be972a9219503f752277f6e72f6d12aececaf44fc1fb32ce1a66f576. DB sau giải nén: 72c1f2a11a9d2ee48e76987476d994764dde4fea4d9b43329dc1dedf1bec1f3f. Archive 6,2 MiB, DB 45,2 MiB. APK/CI có checksum riêng cho đúng bản, không so byte của hai debug key khác nhau.
- Regression spike: AAPT tự giải nén file .gz làm bản đầu thiếu asset đúng tên. Đổi hậu tố archive, giữ nguyên byte, chạy lại instrumentation lookup từ APK đã cài. Không bỏ assertion để pass.
- Quy trình chạy lại và form máy thật/người học: [README](../README.md), [FIELD-TEST](FIELD-TEST.md). Không tự tuyển hoặc gửi dữ liệu.

**Kiểm hệ thống bổ sung trên AVD API 36 (không thay máy thật):** mở bằng ACTION_SEND thật, xoay, đưa app về nền và tắt màn hình emulator. Khi mWakefulness=Asleep, mốc tăng từ 16157 lên 19223 ms; lệnh điều khiển hệ thống pause/play chuyển đúng trạng thái. Sau force-stop và mở lại cùng video, checkpoint 20402 ms và trạng thái PLAYING đầu tiên cũng là 20402 ms. [Biên bản](evidence/emulator-system-controls.txt). Video này không phải phép thử dài 60 phút.
