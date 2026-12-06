# Stanford trực tiếp trên APK tích hợp 51cf804

Một lượt trên AOSP API 36 không có GMS, GSF hoặc Play Store. APK cài từ [artifact CI #16002153174](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891/artifacts/16002153174), mã ứng dụng main `51cf804b52f20566180443eece8fec849d8ea88e`. SHA-256 của file và `base.apk` đã cài đều là `647a8b10c084587cfa752fb315ba1228e2add93d946cffc45aa69025f90a3b47`. Dữ liệu học và gói offline ban đầu trống. Dùng đúng video cố định `UF8uR6Z6KLc`, một Android Share và một lần bật Học.

| Bước | Kết quả |
| --- | --- |
| Mở video live | MediaSession báo PLAYING tại 2.922 ms rồi 5.918 ms; lịch sử có đúng ID. |
| Nạp lời | 244 cue TTML EN thủ công, không có VI trong lượt đo; câu chọn trước đúng khoảng [35.559, 41.559) ms. |
| Nghe một lần | Playhead dừng tại 41.564 ms, muộn 5 ms so với biên câu. Đây là phép đo vị trí MediaSession, không đo đầu ra loa. |
| Tra và lưu | Bảng tra hiển thị mục từ cùng nghĩa tiếng Việt từ từ điển đóng gói. UI lưu một thẻ; Room khớp video, hai mốc câu, từ được chọn và có nghĩa không rỗng. |
| Ôn SM-2 | Chấm Nhớ qua UI tạo đúng một sự kiện chất lượng 5; trạng thái revision 1, streak 1, khoảng ôn và hạn kế tiếp +1 ngày. |
| Quay lại đoạn nguồn | Chưa xác minh trên APK này. ADB trả lỗi khi chờ hộp xác nhận; chưa xác nhận mở nguồn lần nữa. Không kết luận lỗi app hay lỗi YouTube từ sự cố điều khiển AVD. |

Đã dừng, không lặp Share hoặc bật Học lần nữa, rồi dọn AVD riêng. Bằng chứng quay về đúng câu sau mở lạnh ở [APK cũ](learner-stanford-en-only-rc78.md) là phép riêng và không được chuyển thành kết quả của phiên này. Không kiểm Pad, tín hiệu loa, phụ đề song ngữ hay người học.
