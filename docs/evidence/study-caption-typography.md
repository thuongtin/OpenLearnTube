# F3/F7: kiểu chữ trong phụ đề và đáp án điền từ

Từ điển vẫn ưu tiên trùng mục từ chính xác. Nếu không có, app chuẩn hóa dấu nháy cong và khoảng trắng để tìm từ hoặc cụm bị ngắt dòng. Quiz điền từ dùng cùng phép so sánh, giữ nguyên dấu có nghĩa và không chấp nhận sai từ. Câu hiển thị, dữ liệu sổ từ và lịch SM-2 không bị chuẩn hóa lại.

- AVD API 36 ARM64, ngoại tuyến: bản gốc trả rỗng cho ba trường hợp dấu nháy cong, ngắt dòng, NBSP và báo sai khi nhập đáp án bằng dấu nháy thẳng + dấu cách.
- Bản sửa: tra đúng cả ba; thao tác nhập thật qua Android accessibility chấp nhận đúng từ, vẫn từ chối bỏ dấu nháy hoặc đổi từ. Câu gốc giữ nguyên; quiz không ghi lượt ôn hay thay lịch. Hai test Android và hai test JVM đạt.
- Hoàn nguyên ba file sản phẩm trên bản sao, giữ nguyên test Android dùng cho bản sửa: cả hai test lại thất bại. Không kiểm trên Xiaomi Pad Mini và không thay phép đo G2 hoặc gate nghiên cứu người học.
