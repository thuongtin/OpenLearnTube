# F3/F7: kiểu chữ trong phụ đề và đáp án điền từ

Từ điển vẫn ưu tiên trùng mục từ chính xác. Nếu không có, app gộp khoảng trắng trước, rồi thử dấu nháy thẳng hoặc cong đều nhau khi cách viết hiện tại không có mục từ. Quiz điền từ dùng cùng phép so sánh, giữ nguyên dấu có nghĩa và không chấp nhận sai từ. Câu hiển thị, dữ liệu sổ từ và lịch SM-2 không bị chuẩn hóa lại.

- AVD API 36 ARM64, ngoại tuyến: bản gốc trả rỗng cho ba trường hợp dấu nháy cong, ngắt dòng, NBSP và báo sai khi nhập đáp án bằng dấu nháy thẳng + dấu cách.
- Bản sửa: tra đúng cả ba; thao tác nhập thật qua Android accessibility chấp nhận đúng từ, vẫn từ chối bỏ dấu nháy hoặc đổi từ. Câu gốc giữ nguyên; quiz không ghi lượt ôn hay thay lịch. Hai test Android và hai test JVM đạt.
- Hoàn nguyên ba file sản phẩm trên bản sao, giữ nguyên test Android dùng cho bản sửa: cả hai test lại thất bại. Không kiểm trên Xiaomi Pad Mini và không thay phép đo G2 hoặc gate nghiên cứu người học.

Đối chứng theo review: từ điển đóng gói chỉ có **dog’s dinner** (nghĩa “Rối như tơ vò.”). Trước chỉnh fallback, cả xuống dòng, dấu nháy thẳng và dấu nháy thẳng kèm NBSP đều trả rỗng. Sau chỉnh, cả ba trả đúng mục từ, quiz vẫn đạt. Hoàn nguyên riêng hai file sản phẩm rồi chạy cùng test tái hiện ba lần tra rỗng.
