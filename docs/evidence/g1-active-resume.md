# F1: mở lại bài đang phát khi chưa có checkpoint

Nếu đang nghe hoặc xem một bài rồi xóa hàng lịch sử, thao tác mở lại qua đánh dấu có thể đưa người học về đầu. Trên mã trước sửa, mở đúng ID đọc mốc Room trước khi lấy mẫu Media3; nếu chưa có hàng lịch sử, lần mở mới dùng 0 ms dù phiên hiện tại đang ở 6.200 ms. Có cùng vấn đề khi mốc đã lưu cũ hơn vị trí hiện tại.

Sửa chỉ ở bước chọn vị trí. Mốc chỉ định như nút nghe lại câu có ưu tiên cao nhất. Mở lại đúng nguồn đang phát hoặc tạm dừng ưu tiên đồng hồ Media3. Nếu trình phát đã kết thúc, không dùng vị trí cuối của phiên làm mốc tiếp tục: ưu tiên lịch sử nếu có, còn thiếu lịch sử thì bắt đầu từ 0 ms. Nguồn khác vẫn dùng mốc lịch sử của chính nguồn mới, sau khi giữ checkpoint cho nguồn đang rời. Luồng chọn gói hay tải lại URL không thay đổi.

Regression ActiveResumeTest trên AVD API 36 ngoại tuyến: tạo điều kiện không có hàng Lesson cho fixture cục bộ nhưng giữ phiên ở 6200 ms. Baseline và rollback ghi 0 ms; bản sửa ghi 6200 ms và player bắt đầu gần mốc đó. Yêu cầu mở rõ tại 3200 ms ghi đúng 3200 ms và đưa player về mốc này. Chạy cùng các test liền kề trong SessionTest; các ca YouTube/gói cần bật riêng vẫn không chạy. Đây là kiểm cùng nguồn với phiên còn sống, không thay cho khôi phục sau khi tiến trình đã dừng, thử loa hoặc phép G1 dài trên Pad.
