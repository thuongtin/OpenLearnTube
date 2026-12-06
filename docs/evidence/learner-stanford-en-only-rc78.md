# Tiền kiểm cấu hình chỉ phụ đề EN trên APK CI PR #78

Ngày 06/12/2026, cài đúng APK CI `fdb568ec`, SHA-256 `35f98bd7ed11ca0a3f6697d84510c1411e44d9437f85c48cfa28cf944d83da12` và đối chiếu hash APK đã cài. AOSP API 36 arm64 riêng, không GMS, DB trống, mạng mặc định; không chạm Pad hoặc dùng gói offline. Một lượt Android Share ID Stanford `UF8uR6Z6KLc` và một lần bật Học, không đổi video.

| Bước | Quan sát |
|---|---|
| Mở video và bật Học | Có hình và playhead đi từ 0 đến 2.928 ms. Từ receipt Share đến receipt thấy playhead tiến khoảng 78 giây, gồm độ trễ quan sát; không coi là benchmark hoặc thời gian người học. UI có nhãn EN thủ công; Room có 244 cue EN, không có VI. Kết quả nhất quán với [tiền kiểm nguồn](learner-stanford-preflight-rc78.md). |
| Học câu 35.559–41.559 ms | Chọn câu bằng transcript. Nút Nghe một lần phát từ 35.559 và dừng tại 41.589 ms (+30 ms theo MediaSession). Không đo tiếng loa hoặc sai lệch acoustic. |
| Tra và lưu | Chọn `college`, thấy nghĩa tiếng Việt từ từ điển. Mở rộng về trước hai từ thành `graduated from college`. Khi cụm không có mục từ, nhập nghĩa riêng bằng bàn phím thử; Room lưu đúng vùng cụm, nguồn, hai mốc và nghĩa, không có sự kiện ôn hoặc gói offline mới. |
| Khôi phục qua thẻ ôn | Force-stop đúng app trong AVD, PID mới vẫn có thẻ; Hôm nay hiện 1 đến hạn, 0 lượt ôn, 1 thẻ mới. Lật thẻ, chọn Nghe lại đoạn gốc, xác nhận mở mạng một lần; MediaSession PLAYING tại 35.559 ms cùng ID. Không chấm lại, không đổi đồng hồ. |

Đã dọn AVD. Đây là tiền kiểm ứng viên chỉ có phụ đề EN nhưng vẫn tra/lưu **nghĩa VI**: không thay kết quả song ngữ, phép đo Pad hay hai buổi với 5 người. Độ trễ mở nguồn có thể chiếm đáng kể ngưỡng 180 giây; phiên người học phải tính thời gian đó, không mở sẵn video để né ngưỡng. Chưa có người tham gia và chưa khóa cấu hình nghiên cứu chính thức.
