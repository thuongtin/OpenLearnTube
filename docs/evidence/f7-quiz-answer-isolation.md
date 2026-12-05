# F7: tách bài điền từ khỏi bài chọn nghĩa

**Đã tái hiện và sửa.** Ở bản cũ `b5da4d5`, khi thẻ đủ hai nghĩa nhiễu, cùng màn hình hiện câu có chỗ trống, ô nhập đáp án và tiêu đề **Chọn nghĩa của ticket**. Tiêu đề tự lộ từ cần điền trước khi bấm **Hiện đáp án**.

- Mặc định là **Điền từ**. Nếu thẻ có đủ nghĩa nhiễu đã xác minh, người học có thể chuyển sang **Chọn nghĩa**. Hai chế độ không hiện chung đề bài, đáp án hoặc phản hồi của chế độ kia. Không đủ nhiễu thì chỉ hiện điền từ.
- Ca Compose cùng đầu vào gồm ba thẻ có nghĩa phân biệt và một lượt ôn có sẵn. Trước sửa có 1 node tiêu đề lộ đáp án thay vì 0. Sau sửa, cả hai dạng trả lời sai rồi đúng; hiện đáp án theo yêu cầu; trở lại điền từ không còn lộ câu hoặc tiêu đề chọn nghĩa. Lịch SM-2 của thẻ và một sự kiện ôn giữ nguyên.
- AVD API 36 ARM64: ca mới 1/1 và hai ca có sẵn của LearningUiTest 2/2. Đây là hồi quy offline với thẻ fixture. Không thay kết quả của phép G6 qua ngày hoặc nghiên cứu người học.
