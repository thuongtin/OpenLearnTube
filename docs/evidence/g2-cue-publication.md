# G2: chỉ cập nhật UI khi đổi câu phụ đề

**Bỏ được cập nhật thừa của Watch; G2 trên Pad vẫn mở.** Bản gốc phát ra trạng thái vị trí mỗi 100 ms dù câu không đổi. Bản sửa vẫn đọc Media3 mỗi 100 ms khi Học đang bật và có phụ đề, nhưng chỉ thay trạng thái Compose khi câu khác. Nút mở lại nguồn đọc vị trí Media3 ở thời điểm chạm, không dùng snapshot định kỳ. Vùng chọn, Dialog, từ điển và điều khiển tua/lặp không thay đổi.

## A/B trên AVD API 36 ngoại tuyến

Base `28332d4`. Cùng fixture, APK test và bộ đếm SideEffect tạm, hai APK chẩn đoán đã đối chiếu SHA khi cài. Trong đoạn ổn định của câu đầu khi Media3 thực sự phát, baseline hoàn tất 12 lần composition của Watch trong 1.258 ms playhead; bản thử hoàn tất 0 trong 1.260 ms. Cả hai vẫn sang đúng câu EN + VI, tra được từ và tiếp tục phát sau khi đóng bảng. Không suy rộng số đếm sang những frame khác hoặc mức tiêu thụ pin.

| Lượt, theo thứ tự đã chạy | Số từ | p95 tới callback frame, ms | Số mẫu >300 ms |
|---|---:|---:|---:|
| A1 gốc | 30 | 257,281 | 0 |
| B1 thử | 30 | 246,456 | 0 |
| B2 thử | 30 | 226,819 | 1 |
| A2 gốc | 30 | 238,816 | 0 |

Cả hai cặp giảm p95 khoảng 11–12 ms trong phép hẹp này. Trung vị không cùng chiều, một mẫu B2 là 310,847 ms. Mỗi lượt dùng tiến trình mới, từ điển local đã mở, nguồn media fixture đang phát và cùng AVD. Mốc đầu ở lời gọi thao tác Compose, mốc cuối là callback commit sau khi nghĩa đúng xuất hiện trong cây UI; **không phải phép đo pixel/loa trên Pad**. Không dùng kết quả để đóng ngưỡng G2 hay phủ định các phép AVD trước đã vượt ngưỡng.

Lượt chạy thử ban đầu chờ câu EN trước khi tua về đầu và timeout ở B khi cổng sẵn sàng chưa được khóa. Lượt so sánh chuẩn khóa trạng thái bằng cách pause, seek 0, đợi đúng cue qua UI rồi play; chạy lại cả A và B, không chỉ chạy lại nhánh thử. Bộ đếm, APK chẩn đoán và dữ liệu thô giữ trong lab, không nằm trong mã phân phối.

## Kiểm chức năng bản sản phẩm

`CueDisplayUiTest` dùng đúng UI và sample để kiểm cue EN/VI chuyển trong lúc phát, tra một từ và đóng bảng rồi phát tiếp. Không dựa vào bộ đếm của lab. Phân biệt kết quả này với cặp đo callback của APK chẩn đoán.

AVD API 36 ngoại tuyến, APK build không có bộ đếm: `CueDisplayUiTest` đạt 1/1; `LearningUiTest` đạt 2/2 (chọn/lưu cụm và luồng tra–ôn–quiz).
