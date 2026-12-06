# Vòng học trên YouTube live với APK CI của PR #86

**Đạt một vòng học kỹ thuật đầy đủ trên AOSP API 36 arm64 ở video TED cố định `eIho2S0ZahI`.** AVD mới, không Google Play Services, không tài khoản, không gói offline và Room ban đầu rỗng. Mỗi thao tác mạng có chủ đích chỉ thực hiện một lần: Android Share, bật Học và xác nhận về nguồn.

| Bước qua UI | Bằng chứng |
|---|---|
| Mở bằng Chia sẻ Android | Playhead 2.951 → 6.059 ms, pause tại 6.185 ms; lịch sử đúng ID. |
| Bật Học và nghe một lần | 229 cue EN, 247 cue VI. Chọn câu 13.960–16.046 ms, MediaSession dừng 16.067 ms, lệch +21 ms so với cuối cue. Đây là đồng hồ player, không phải phép thu đầu ra âm thanh. |
| Tra và lưu | Bảng tra hiện từ và ô nghĩa; thấy **Lưu từ và câu** trước khi cuộn. Chạm Lưu, Room có đúng một thẻ với ID nguồn, mốc đầu/cuối, vùng chọn khớp câu và nghĩa không rỗng. |
| Ôn | Từ Hôm nay vào ôn, lật thẻ và chấm **Nhớ**. Room có một sự kiện quality 5, lần sau +1 ngày, streak 1 và revision 1. |
| Về đoạn gốc | Từ thẻ vừa ôn trong Thư viện chạm **Nghe nguồn**, xác nhận **Mở YouTube** một lần; MediaSession **PLAYING tại 13.960 ms**, đúng đầu cue, lịch sử vẫn đúng video. |

[APK CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47647521507/artifacts/15986971498) có SHA-256 `182bbcb24bd0efbe623e9a9e5f7c6d3a555180bca711cc7fa13c51eab1869caf`; APK kiểm trong ZIP và file đang cài đều khớp. Checkout CI `5c4a3056c435ee1f270c2d308baae76bdf0b273b` giữ đúng tree `d8bb7696a93369270b71cc0f32ad2a29bcbd81ed` của HEAD PR #86 `aed93d8abbe41d11a70a293d326b0b3236a331ba`. AVD đã dọn sau khi ghi kết quả. Không đính kèm ảnh, nội dung lời hoặc DB.

**Đóng gói độc lập:** cùng tree đã qua lint, đối chiếu metadata, scanner và build F-Droid kèm scan binary. APK unsigned SHA-256 `1705787503b302b3a0d4af7929ac490f0cb5c2043cd6481419ec985691376dbb`; đúng package và mức SDK, năm asset mẫu/từ điển khớp nguồn. Chưa ký hoặc nộp F-Droid.

**G4/G5 ngoại tuyến, phép độc lập trên đúng APK:** một AOSP API 36 khác cài đúng APK trên và APK instrumentation đã đối byte. Đạt 5/5 pha gồm tải hai gói audio và video có tiếng từ fixture HTTPS qua UI, mở lạnh trong chế độ máy bay, mở khi có mạng, tra/quiz không đổi lịch và từ chối gói hỏng. Khi dùng gói cục bộ có mạng, UID app phát 0 packet; đối chứng HTTPS có 309. Tra 30 từ tới callback frame p95 231,634 ms. Đây không phải tải YouTube offline hoặc số máy thật.

**Không thay các phép khác:** không đo audio ở loa, không nghiệm thu trên Pad hoặc khi khóa màn hình, không thay phép tải hai loại gói trên thiết bị thật, không phải nghiên cứu 5 người. Trong [lượt CI 47647521507 của bản đã đo](https://github.com/thuongtin/OpenLearnTube/actions/runs/47647521507), cả lần đầu và lần chạy lại job phụ đề đều dừng ở bước đợi tiêu đề Watch: lần đầu ở fixture chỉ VI, lần sau ở fixture EN tự sinh. Cùng cây mã chạy cục bộ trên AOSP arm64 đạt 6/6. Bổ sung số đo cửa sổ, IME và bounds của cây giao diện tại điểm timeout, không đổi assertion hoặc điều kiện đợi. Chưa xác định nguyên nhân của hai lượt CI này.
