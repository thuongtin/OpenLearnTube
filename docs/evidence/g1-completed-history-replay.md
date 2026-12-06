# F1: mở lại bài đã phát hết từ lịch sử

Trong bài mẫu 9.000 ms, Media3 có thể đi qua mốc cuối trong chốc lát. Room giữ mốc 9.016 ms sau khi phát hết. Trên mã gốc, dùng **Tiếp tục** sau khi buộc dừng app mở lại ở 9.008 ms thay vì phát từ đầu. Khi khôi phục bản gốc trên một AVD khác, lỗi lặp lại gần mốc cuối.

Bản sửa mang theo nguồn gốc của mốc đến trình phát. Khi không còn phiên phát, chỉ khi mốc **đọc từ lịch sử** nằm tại hoặc sau độ dài thực của timeline hữu hạn, tua được và không phải live, trình phát mới về đầu một lần. Giữ vị trí đang chơi, mốc trung gian và mốc chỉ định khi về câu. Không đổi schema Room, không gửi thêm lượt lấy metadata, không phát lại tự động chỉ vì bài vừa kết thúc.

| Ca trên AOSP API 36 ngoại tuyến | Kết quả |
|---|---|
| Bài đã hết, cùng tiến trình | Mốc lưu 9.016 ms, nút Tiếp tục mở lại ở 0 ms và đang phát. |
| Bài đã hết, mở lạnh sau khi PID cũ đã thoát | Mốc lưu 9.017 ms, mở lại ở 0 ms và đang phát; checkpoint Room sau đó về gần đầu. |
| Bài chưa hết, mở lạnh sau khi PID cũ đã thoát | Mốc lưu 3.200 ms, vị trí phát quan sát 3.204 ms. |
| Mốc cuối được chỉ định rõ | Vẫn kết thúc ở 9.018–9.019 ms, không tự chuyển về đầu. |
| Ba ca liền kề trong ActiveResumeTest | Đạt: lấy mốc sống 6.200 ms, ưu tiên cue 3.200 ms, không có checkpoint cũ ghi đè; thiếu lịch sử sau khi hết bài vẫn mở ở đầu. |

**Hồi quy trước checkpoint kế tiếp:** phép thử giữ checkpoint Room ở 8.500 ms bằng lock vốn có, cho Media3 tự kết thúc bài 9.000 ms, rồi bấm **Tiếp tục** qua UI. Trước sửa và sau đảo patch, Media3 mở ở 8.500 ms. Sau sửa, cùng bài hữu hạn có thể tua và đã xác nhận kết thúc mở ở 0 ms, dù Room chưa kịp cập nhật. Mốc được chỉ định không dùng nhánh này. Ba đối chứng vị trí hiện tại, mở đúng cue và chống checkpoint cũ ghi đè đạt trên AVD riêng. Đây là phép thử cửa sổ race có kiểm soát, không phải tần suất lỗi ngoài thực tế.

Phép đo dùng APK debug và bài mẫu cục bộ trên AVD riêng. Không kiểm video YouTube trực tiếp, thời lượng 60 phút, khóa hay đầu ra loa trên Pad; các mục đó vẫn mở.
