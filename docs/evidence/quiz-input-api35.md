# API 35: ô trả lời quiz chưa được tìm thấy

**Hai attempt, cùng commit `741539b`.** [Attempt 1, job 145590712862](https://github.com/thuongtin/OpenLearnTube/actions/runs/47493067535/job/145590712862) thất bại lúc 07:19:58 UTC: `LearningUiTest.kt:41`, `performTextInput` không tìm được node duy nhất mang nhãn “Điền từ hoặc cụm”. Lỗi xảy ra khi tìm node, trước khi gửi đáp án; runner tiếp tục chạy các lớp sau và báo 12 test, 1 lỗi. [Attempt 2, job 145591995635](https://github.com/thuongtin/OpenLearnTube/actions/runs/47493067535/job/145591995635) trên AVD CI mới đạt 12/12. Đây **không phải** [crash SlotWriter khi dispose](quiz-dispose-api35.md). Thông báo GPU xuất hiện cả ở lần đạt.

**Trình tự và điểm chưa biết.** Test dùng bài mẫu, tạm dừng/tua tới cue, chọn cụm, lưu nghĩa rồi đợi DAO trả thẻ. Từ Hôm nay, test lật thẻ, bấm Nhớ, về Hôm nay, chờ nút mở quiz và bấm. Lần chờ này xác nhận **nút trên màn hình đi**, không xác nhận **ô nhập ở màn hình đến**. Lệnh đọc lịch ngay sau đó không đợi giao diện; ngoài ra thao tác chấm chạy qua coroutine và transaction. Trước đây nếu đọc lịch quá sớm, phép so lịch trước/sau quiz còn có thể bao gồm thay đổi do chấm.

Trong app, nút đặt `Desk.page="quiz"`; Compose chọn trang, còn danh sách thẻ là một Flow Room riêng, khởi tạo với danh sách rỗng. Quiz có tiêu đề ở cả hai nhánh. Khi rỗng có lời hướng dẫn và nút tìm video; chỉ khi có thẻ mới có câu khuyết và ô nhập. Với một thẻ đã lưu, thao tác chấm cập nhật lịch/lượt ôn chứ không xóa thẻ. CI dùng AVD mới và đã tìm được thẻ theo DAO trước thao tác chấm; không có chứng cứ dữ liệu sót gây lỗi. Log cũ không chứa route, số thẻ ở frame lỗi hoặc sự kiện giao diện tiếp theo, nên không xác định được nhánh nào đã vẽ ở chính lần đó.

**Thay đổi chỉ ở instrumentation.** Kiểm notebook ban đầu rỗng thay vì âm thầm dùng thẻ có sẵn; chờ đúng thẻ vừa lưu, revision tăng và có một sự kiện chấm. Sau khi bấm quiz phải có tiêu đề quiz, câu khuyết của chính thẻ đó và một trường nhập có hành động sửa, không còn lời nhắc rỗng. Nhập sai rồi đúng, đối chiếu toàn bộ ReviewState và số sự kiện. Không thêm sleep, retry thao tác hay sửa app. Nếu lỗi, assertion kèm bước, thời gian monotonic tương đối, route và các số đếm; không thêm nội dung thẻ, đáp án hoặc cây UI vào chẩn đoán.

**Phép phân biệt trên AVD riêng** (Google APIs API 35 arm64, emulator 37.3.10; CI dùng x86_64):

| Phép kiểm | Điều kiện | Quan sát |
|---|---|---|
| APK và instrumentation gốc từ run 47493067535 | Cài mới, app chưa có dữ liệu, gọi đúng `saveReviewAndQuiz` một lần | Đạt. Không tái hiện tự nhiên trong lượt này. |
| Probe giữ một frame Compose, không sửa app | Room có đúng 1 thẻ, Hôm nay đã hiển thị 1 thẻ; tắt auto-advance trên **clock của test**, bấm nút quiz qua UI | `route=quiz, dbCards=1, inputs=0`; thao tác nhập cũ trả đúng dạng assertion không tìm thấy node. Cho phép frame tiếp theo: `inputs=1`, không sửa DB hoặc bấm lại. Đây là tình huống điều khiển được, **không chứng minh CI đã giữ frame**. |
| Luồng thật trên candidate, tiến trình lạnh | Tạo và chấm thẻ qua UI. Quan sát grade commit, bấm quiz, đợi đúng ô và câu | Nhập sai rồi đúng; cùng ReviewState và vẫn đúng 1 sự kiện ôn. Hai mốc test “đã bấm”/“đã xác nhận ô” là 3923/3995 ms trong lượt đo; hiệu này gồm thời gian quan sát, không phải benchmark. |
| Đối chứng rỗng, tiến trình khác | Mở quiz khi Room rỗng: thấy lời hướng dẫn, không có ô nhập. Thêm đúng 1 hàng fixture qua DAO khi đang ở trang quiz, sau đó xóa riêng hàng đó | Ô cho đúng câu xuất hiện mà không bấm lại; sau xóa trở về nhánh rỗng, nút tìm video mở đúng trang. Đây là kiểm Flow ở biên đổi dữ liệu, không tính là người dùng đã lưu qua UI. |

Kết luận: đã chứng minh test cũ thiếu điều kiện sẵn sàng, chưa có bằng chứng cần sửa app. Không dùng lần chạy lại xanh để xóa kết quả fail ban đầu; không suy đoán lỗi ADB, IME hay mô hình học.
