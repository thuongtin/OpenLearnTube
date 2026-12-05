# Nghiệm thu OpenLearnTube Android, 05/12/2026

**Alpha; chưa nghiệm thu toàn bộ MVP.** Các phép đo trên Pad thật bên dưới bổ sung kết quả AVD/CI, không thay thế các ca chưa thực hiện. Chưa có nhóm 5 người học.

Xem [execution-notes.md](../execution-notes.md) cho trạng thái tổng hợp và [snapshot APK hiện tại](evidence/build-snapshot-d537e58.md). Lần kiểm lịch sử từ main sau PR #2 gồm: tải qua nút UI trên AVD, mở lạnh sau khi ngắt mạng, đếm gói tin theo UID khi mạng bật và 30 lần tra đến frame bảng nghĩa. Các bảng bên dưới giữ kết quả theo thời điểm, không phải trạng thái tổng hợp mới nhất.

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
| G4: offline | Probe trên Pad tải fixture HTTPS của dự án: cả gói audio và video có tiếng đều có 3 cue EN và 3 cue VI. Gói dùng để kiểm UI audio ngắn là gói **seed** riêng: [sinh từ PCM](../tools/make-short-fixture.sh), [kiểm cadence](../tools/check-short-cadence.py), 99 s và 0 khoảng PTS thừa. | Chưa nghiệm thu từ UI tải đủ hai gói qua mạng rồi học sau khi mở lại trong chế độ máy bay trên Pad. Không đánh đồng seed và tải thực. |
| G5: Android và riêng tư | Trên Pad, vùng chọn **pick up** và câu gốc còn nguyên sau xoay dọc/ngang/về dọc trong màn riêng. Luồng học chính đã chạy qua UI. Trên AVD, bài test UI chạy khi TalkBack được bind; mất audio focus tạm thời chuyển PLAYING → PAUSED → PLAYING khi lấy lại focus. | Chưa có phiên TalkBack do người dùng điều hướng, phép đo mất focus trên Pad hoặc trace theo UID trong phiên offline khi mạng còn mở. Xoay màn riêng không thay cho kiểm panel khóa. |
| G6: quiz và tiến độ | Quiz cụm trả lời sai rồi đúng, câu tiếp trả lời đúng; due, revision và số sự kiện không đổi do quiz. Mở lại cho thấy 0 đến hạn, 2 lượt ôn và 2 thẻ mới. Probe riêng trên Pad kiểm đồng nghĩa/thiếu nghĩa/đủ nhiễu. | Còn buổi hôm sau thực và nghiên cứu với 5 người học; không đổi ngày máy để tính đạt. |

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
