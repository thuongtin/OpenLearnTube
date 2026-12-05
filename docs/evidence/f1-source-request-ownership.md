# F1: hai yêu cầu nguồn chồng nhau
- Trong AVD API 36 riêng, với chế độ máy bay, test gọi đường tìm kiếm của ViewModel. Provider kiểm thử giữ hai lời gọi riêng bằng tín hiệu đồng bộ, không gửi truy vấn thật, không dùng sleep để định thứ tự.
- Bắt đầu tìm lần hai trước khi lần đầu trả về; chỉ nhả lần đầu. Xác nhận coroutine đã hủy thực sự kết thúc, rồi kiểm vẫn hiện trạng thái chờ lần hai. Hai ca riêng: provider lần đầu trả kết quả và provider lần đầu báo UnknownHost.
- **Trước sửa, 0/2:** cả hai ca để yêu cầu cũ tắt trạng thái chờ của yêu cầu mới. **Sau sửa, 2/2:** trạng thái chờ giữ đến khi yêu cầu mới xong, không hiện lỗi hoặc kết quả cũ và chỉ công bố kết quả mới.
- Đây là lỗi điều phối cục bộ, không thay đổi danh tính, hợp đồng lỗi nguồn hoặc số lần yêu cầu YouTube. Không thay thế nghiệm thu G1 trên Pad.
