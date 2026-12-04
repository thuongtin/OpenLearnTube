# Nghiệm thu OpenLearnTube Android, 05/12/2026

**Alpha có APK cài được; chưa nghiệm thu MVP.** Không có phép đo trên điện thoại cá nhân hoặc người học. Thông số mục tiêu của PRD không phải kết quả đo. Thiết bị local là AVD arm64 API 36 dành riêng, headless không có đầu ra loa thực; CI dùng emulator x86_64 API 24 và target API 35.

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
