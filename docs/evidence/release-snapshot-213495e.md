# Snapshot Android 213495e: hai gói offline và đóng gói F-Droid

Ngày 06/12/2026. `main` tại [`213495ec885a203c330ed5cd16de229b548f886f`](https://github.com/thuongtin/OpenLearnTube/commit/213495ec885a203c330ed5cd16de229b548f886f) có Git tree `a8e07a5eca1a92b2f9d9e90dff4dd7162690b123`, khớp [PR #47](https://github.com/thuongtin/OpenLearnTube/pull/47) (HEAD `3f9df6a9aa225aba4cb65e4b5fd554c87af0742b`) và checkout thực tế của CI (`cf0b9d651d68ebcc704a02b037ec519dc1952356`). [Run 47570785378](https://github.com/thuongtin/OpenLearnTube/actions/runs/47570785378) đạt 12/12 job Android ở attempt 2; Devin đạt, không còn luồng mở khi merge. Job voice-lookup hết thời gian chờ ở attempt 1; chỉ chạy lại job này trên cùng checkout, đạt 5/5, có đối chứng TTS cục bộ; chưa xác định nguyên nhân lần đầu.

| Tệp | SHA-256 sau giải nén |
|---|---|
| [app-debug.apk](https://github.com/thuongtin/OpenLearnTube/actions/runs/47570785378/artifacts/15953638627) | `5d332c6ce6f0060340dd14ce972b24bfacbb4bb1c074e6ea1b5505c55921e657` |
| [app-debug-androidTest.apk](https://github.com/thuongtin/OpenLearnTube/actions/runs/47570785378/artifacts/15953903386) | `6331bf9d959b0355043b852133ff532d397d6704d806953b6104dcd91bdffcc2` |

Hai ZIP khớp digest GitHub; APK app khớp `SHA256SUMS` của CI. Cả hai APK đọc lại từ AVD khớp byte đã tải. Đây không phải APK cập nhật tại chỗ cho bản chính trên Pad.

**AVD AOSP API 36 ARM64, không GMS:** 4/4 pha. Tải qua nút UI hai gói từ HTTPS do dự án kiểm soát, một audio-only và một video có tiếng, mỗi gói có 3 cue EN và 3 cue VI. Mở lạnh ở chế độ máy bay rồi thử học offline khi mạng bật: cả hai gói chọn đúng track, tua về cue, tra và ôn; quiz không đổi lịch. Thu theo UID ghi 223 gói đi ở đối chứng tải và 0 ở pha học offline có mạng. Gói thiếu file không hiện sẵn sàng; xóa gói giữ thẻ. [Ca WebM riêng](g4-chunked-webm.md) dùng fixture chunked và không đại diện cho mọi trường hợp WebM bị cắt.

**F-Droid cục bộ:** dùng fdroidserver 2.4.6/JDK 17, metadata ghim HEAD `3f9df6a9aa225aba4cb65e4b5fd554c87af0742b`. Lint, kiểm metadata, quét nguồn, build sạch và quét APK đều thành công. SHA-256 APK unsigned: `ad0fe613aca2b5e4a87bf586a8a9bf93209c02079f214c3b8158072449569542`. APK không có quyền micro hoặc cờ debug; chưa ký hay nộp F-Droid.

**Giới hạn:** không đo tiếng loa, p95 UI trên Pad, tải UI trên Pad hoặc YouTube live trong phiên snapshot này. G1 trên Pad và vòng học trên video YouTube có phụ đề còn mở; G6 qua ngày đã kiểm trên AVD riêng, không thay nghiên cứu hai buổi với 5 người. Không phát hành công khai.
