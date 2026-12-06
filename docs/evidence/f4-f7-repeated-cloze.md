# F4/F7: che từ và cụm lặp lại trong câu

Bản cục bộ `1affa13` che mọi lần xuất hiện giống đáp án theo ranh giới từ, kể cả khác hoa thường, dấu nháy phụ đề và xuống dòng trong cụm. Không che từ dài hơn chỉ chứa chuỗi giống đáp án. Câu gốc, vị trí đã lưu, đáp án và lịch ôn không đổi; vẫn thấy câu gốc khi lật thẻ hoặc hiện đáp án.

- Đối chứng AOSP API 36: cả thẻ Ôn và bài điền từ để lộ một chữ Ticket nếu vị trí lưu là chữ ticket ở cuối câu. Hai regression UI và ba unit test mới đều tái hiện lỗi.
- Bản sửa: hai regression UI đạt, gồm nhập đúng, hiện nguyên câu và kiểm lịch không đổi. Hai ca UI hiện hành về kiểu chữ và tách bài điền từ/chọn nghĩa cũng đạt. Lint đạt; 30 unit test đạt, một live test chủ động bỏ qua.
- Hoàn tác trên bản sao khôi phục ba file byte-for-byte; cả hai lỗi UI và ba lỗi unit xuất hiện trở lại. AVD riêng đã dọn.

Bằng chứng kỹ thuật cục bộ, chưa thay CI, review, Pad hoặc thử với người học.
