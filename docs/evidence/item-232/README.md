# Item 232: câu đang học lên trước

Cột trái: main `72f97e2`. Cột phải: nhánh bố cục A. Cùng bài mẫu cục bộ “At the station”, tạm dừng ở 4.000 ms, chữ 100%, API 36 ARM64, hai AVD mới ở chế độ máy bay. Ảnh lấy từ cửa sổ Android, không phải mockup. Hàng nút nghe/lặp nay nằm giữa câu song ngữ và các từ để tra. Danh sách lời nối ngay sau công cụ học; đánh dấu và tải ở cuối danh sách. Có thể bấm Ẩn lời để thu gọn danh sách dài mà không tắt Học hay bỏ lặp. Ở chế độ xem thường, so toàn bộ pixel của hai cặp ảnh gốc không thấy điểm khác. Đây là bằng chứng fixture, không đánh giá Pad hoặc G1.

| Bề mặt | Chế độ Học | Xem thường |
|---|---|---|
| Điện thoại Pixel 5, dọc | [So trước/sau](phone-study.png) | [So trước/sau](phone-watch.png) |
| Tablet Pixel Tablet, ngang | [So trước/sau](tablet-study.png) | [So trước/sau](tablet-watch.png) |

`StudyLayoutOrderTest` mở bài, dừng tại 4 giây, kiểm thứ tự hình học câu, nghe, từ và đánh dấu; kiểm ẩn lời nhưng giữ nghe/lặp rồi hiện lại. Trên tablet, 7/7 ca thuộc StudyLayoutOrderTest, LookupDraftUiTest, LookupSenseUiTest, LookupSaveFooterUiTest và LearningUiTest đạt. Các ca hồi quy tiếp theo và kết quả CI được ghi riêng tại PR. Không thay đổi player, dialog, data hay chính sách tải.
