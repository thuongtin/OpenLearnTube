# OpenLearnTube PR #78: học từ YouTube trên đúng APK CI

06/12/2026 (+07), AOSP API 36 arm64 riêng, kiểm hash APK khi cài khớp artifact CI. Một Share cho ID TED `eIho2S0ZahI`; không đổi ID hoặc thử lại Share. Tiến trình sạch, không có pack, caption hay thẻ học trước khi bắt đầu. Không có phép thu loa.

| Bước | Kết quả quan sát |
|---|---|
| Phát online | Hai track được chọn; MediaSession tiến từ 24.659 tới 27.662 ms. |
| Bật Học một lần | 229 câu EN, 247 câu VI từ nguồn, cue đã chọn 13.960–16.046 ms. |
| Nghe một lần | Dừng tại 16.047 ms theo MediaSession, +1 ms theo đồng hồ media. |
| Tra và lưu | Bảng hiện nghĩa VI; Room xác nhận 1 thẻ `voice`, nghĩa không rỗng, khớp câu, cue và video. |
| Chấm Nhớ | Đúng 1 sự kiện quality 5; interval 1 ngày, streak 1, revision 1. |
| Về câu từ Thư viện | Sau đúng một xác nhận mở nguồn online, MediaSession PLAYING đầu tiên tại 13.960 ms của cùng video. Không có pack fallback. |

Trên API 36, MediaSession dùng `PLAYING(3)`; parser cũ bỏ qua. Bản harness đã sửa đọc được cả dạng chữ và số, ràng buộc đúng package. Dù vậy uiautomator không trả node trong phiên, nên các bước UI tiếp theo thực hiện bằng ảnh mới trên cùng AVD và input native. Giữ nguyên Share ban đầu, không có lần bật Học trước đó. Bản app không đổi. Đã dọn AVD. Đây không phải phép âm thanh loa, tắt/khóa Pad hay nghiên cứu người học.

[CI attempt 2](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/attempts/2) đạt 13/13 đúng HEAD `fdb568e`. Lượt đầu giữ nguyên thất bại voice-lookup; riêng lượt chạy lại đạt 5/5 pha fixture. Chưa xác định nguyên nhân lúc đầu. Devin bỏ qua vì hết credits; PR vẫn draft.
