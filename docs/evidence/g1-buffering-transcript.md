# F1: báo đệm ở cạnh trình phát khi đã cuộn lời

**Đã sửa lỗi dòng báo đệm biến mất khỏi vùng nhìn thấy khi người dùng đang đọc lời ở phía dưới.**
Bản cục bộ `6242fa6` giữ dòng rõ ngay dưới trình phát, ngoài danh sách lời. Điều kiện hiển thị, ưu tiên lỗi và trình phát không đổi.

Trên AOSP API 36 riêng, cỡ chữ 200%, dùng MP4 của bài mẫu và 60 cue fixture. Cuộn đến câu 50, tiêu đề đã ra khỏi vùng nhìn thấy; nguồn TLS localhost giữ body sau prefix. Media3 xác nhận BUFFERING và có yêu cầu phát. Baseline không có node trạng thái trong vùng nhìn thấy. Bản sửa hiện đồng thời câu 50 và “Đang đệm video…”, với semantics Polite. Sau khi nhả body, player chọn track tiếng và PLAYING; dòng báo biến mất, câu 50 còn hiển thị, nguồn nhận đúng một GET. Hoàn tác về đúng byte gốc làm lỗi xuất hiện lại.

Đây là bằng chứng UI trên lab APK có TLS riêng, không phải APK CI, đầu ra loa, TalkBack đọc thành tiếng, Pad hoặc nghiên cứu người học. Không suy ra cải thiện thời gian tải YouTube. G1 và G5 thiết bị thật vẫn độc lập.

Bộ `player-errors` sau tích hợp đạt 8/8 ở cỡ chữ mặc định; ca 200% ở trên là lượt riêng. Đã dọn AVD. SHA-256 biên bản tổng hợp `VERIFICATION.txt`: `bdf48347566137bcc8c19043049515a34926315eeac2aca1715250b47c5223cd`.
