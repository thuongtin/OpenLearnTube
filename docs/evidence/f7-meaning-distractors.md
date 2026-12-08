# F7: Chọn nghĩa dùng nghĩa người học đã lưu

**Vấn đề (một phần so với PRD).** Ở `105a355`, bài **Chọn nghĩa** chỉ xuất hiện khi cả đáp án và hai nghĩa nhiễu nằm trong danh mục viết tay gồm 5 từ (`train`, `apple`, `ticket`, `water`, `cat`). Với sổ từ thật, gần như mọi thẻ chỉ có **Điền từ**, nên dạng bài thứ hai của F7 hầu như không dùng được. Bài mẫu chỉ có hai nghĩa thuộc danh mục, nên đợt thiết kế trước không chụp được màn này.

**Thay đổi.** `QuizChoices` (tệp riêng, không thêm vào `Library.kt`) lấy nhiễu từ chính các nghĩa người học đã lưu và chỉ dùng từ điển EN-VI đóng gói để **loại** nhiễu đáng ngờ. Không sinh nghĩa, không gọi AI hay mạng, không đổi lịch SM-2, Room hoặc dữ liệu đã lưu. Nhãn hiện đúng nguyên văn nghĩa đã lưu.

Mỗi nghĩa được tách thành các ý ngắn (theo dấu phẩy, chấm phẩy, gạch chéo, ngoặc, "hoặc", "hay"), đã chuẩn hóa chữ thường, NFC và khoảng trắng; phần ghi chú trong `[...]` bị bỏ. Hai ý "trùng" khi một ý lặp lại trọn vẹn từng từ của ý kia (ví dụ `xe` nằm trong `xe lửa`, nhưng `to` không nằm trong `toa tàu`). Một thẻ khác chỉ được làm nhiễu khi:

- khác từ của đáp án (bỏ qua hoa thường, khoảng trắng); hai thẻ cùng từ chỉ lấy thẻ cũ nhất;
- nghĩa đã lưu không trống và không trùng ý nào của đáp án, gồm nghĩa đã lưu và mọi nghĩa trong từ điển của từ đích;
- nghĩa đã lưu của đáp án không trùng ý nào trong nghĩa đã lưu hoặc nghĩa từ điển của từ nhiễu (bắt cặp đồng nghĩa như `big`/`large`, `car`/`automobile`);
- không trùng ý với nhiễu đã chọn trước đó;
- tra từ điển thành công. Lỗi đọc từ điển của đích hoặc nhiễu đều quay về Điền từ.

Cần đủ hai nhiễu, nếu không chỉ có Điền từ. Thứ tự ổn định theo mã thẻ, không phụ thuộc thứ tự danh sách. Mỗi câu chỉ tra tối đa 40 ứng viên. Trong lúc từ điển kiểm (nền IO), tab chưa hiện; trang Chọn nghĩa được khôi phục sẽ chờ kết quả thay vì nháy sang Điền từ.

**Kiểm thử.**

- `QuizChoicesTest` (JVM, 8 ca): câu theo thiết kế `pick up` / `đón (ai đó)` với `vé`, `tàu hỏa`, `quả táo`; đồng nghĩa `car`/`automobile`, `big`/`large`; cùng từ khác cách viết; nghĩa trống, chỉ có ghi chú, nghĩa ghép chứa nhiễu; từ điển lỗi; nhãn giữ nguyên văn và chữ tổ hợp NFD; trần 40 ứng viên. Hai property test bằng `kotest-property` (seed cố định): 400 sổ từ ngẫu nhiên, mỗi câu được tạo luôn có đúng 3 lựa chọn, đáp án xuất hiện đúng một lần, không nhiễu nào trùng ý với đáp án theo cả hai chiều, hai nhiễu không trùng nhau, kết quả không đổi khi đảo thứ tự danh sách; cả hai nhánh đều xảy ra (193 có trắc nghiệm, 207 chỉ điền từ). Property thứ hai kiểm tách ý đã chuẩn hóa và quan hệ trùng đối xứng.
- `QuizExerciseUiTest` (AVD riêng API 36 `OLT_Quiz_20261209`, 4/4 đạt): thêm ca nghĩa người học tự lưu ngoài danh mục cũ, chọn sai rồi đúng, lịch và số sự kiện ôn của cả 4 thẻ không đổi; thêm ca đồng nghĩa `car`/`automobile` chỉ còn Điền từ. Cùng APK test chạy với app build từ `origin/main` `105a355`: ca mới **FAIL** (chờ 15 giây không có tab Chọn nghĩa); với app của nhánh: **PASS**.
- Lint, 51 unit test, `assembleDebug`, `assembleDebugAndroidTest` đạt; `tools/g4-readiness-probe/trace.patch` vẫn áp được.

**Giới hạn.** Từ điển chỉ giúp loại, không chứng minh hai nghĩa khác hẳn nhau: một cặp đồng nghĩa mà từ điển không ghi nhận vẫn có thể lọt. Quy tắc nghiêng về an toàn nên đôi khi bỏ qua nhiễu hợp lệ (ví dụ mọi nghĩa chứa một từ đơn như `xe`). Chưa thử với người học.
