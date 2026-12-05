# G2: phân biệt dựng bảng và tải từ điển lần đầu

**Chẩn đoán trên AVD, chưa phải nghiệm thu.** App là đúng APK CI `dfe1f87`,
đối chiếu SHA-256 sau cài. Probe riêng chạm từ `ticket` trong câu mẫu
đã dừng. AVD API 36 arm64, 2 vCPU, offline. Khung đầu của cửa sổ mới được
lấy từ [gfxinfo framestats](https://developer.android.com/tools/dumpsys#ui),
không được coi là khung đầu hiển thị nghĩa.

| Điều kiện, lượt đầu mỗi AVD | Khung đầu của bảng hoàn tất | Nghĩa xuất hiện trong ảnh quay |
|---|---:|---:|
| Không quay, không Perfetto | 203,280 ms | Không đo pixel |
| Không quay, có Perfetto | 537,862 ms | Không đo pixel |
| Quay, cài sạch | 231,519 ms | (970,295; 1.554,414] ms |
| Quay, DB đúng digest đã được giải nén sẵn | 394,772 ms | (683,200; 783,137] ms |
| Lặp đảo thứ tự, đã chuẩn bị DB | 260,245 ms | (372,949; 392,098] ms |
| Lặp đảo thứ tự, cài sạch | 207,825 ms | (1.065,508; 1.183,940] ms |

Các ca quay đo cùng thao tác trên đúng binary, mỗi ca chạy trên một AVD
mới. Ở ca cài sạch, bảng đã thấy ở khoảng 404 ms và dòng “Đang mở từ
điển…” vẫn có ở mốc 970,295 ms trong khi khung đầu hoàn tất sớm hơn.
Ở ca chuẩn bị DB, chưa có tệp trước khi chép; tệp đã giải nén đối chiếu
chính xác SHA-256 manifest, không đổi app hay tệp media. Các ca này vẫn
chậm hơn 300 ms. Ca lặp dùng thứ tự chuẩn bị DB trước, cài sạch sau;
đối chiếu cả hai DB sau sử dụng. Với ảnh lặp của ca đã chuẩn bị, xem cả
vùng theo chuyển động khi hiện chữ, không chờ tới vị trí cuối (477,100 ms).
Hai cặp tách một phần thời gian sau khi dựng bảng,
nhưng không cô lập chi phí giải nén khỏi hiệu ứng cache, I/O và lập
lịch giữa hai lần boot.

Không suy ra p95 từ một từ lặp lại. Khoảng trống giữa hai frame giáp
chữ của bốn ca từ 19,149 đến 584,119 ms, nên báo theo khoảng
thay vì nội suy. Phương pháp đang đo bản sao stream hình của AVD, không
đo pixel hoặc loa Pad.

Trong hai lượt có trace bao trọn từ nhận UP đến khung đầu của
dialog, main của app ở trạng thái runnable nhưng chưa được chạy
280,910/160,834 ms trên tổng 410,892/232,602 ms. Mốc UP ở lượt đầu còn
bị giãn 123,191 ms trong probe trước khi đưa sự kiện vào hệ thống;
không tính đoạn này vào app. Đối chiếu token của root mới với
[FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline).
Không quy các kết quả này thành lỗi chung của Android, nguyên nhân
duy nhất của đuôi G2, hay kết quả máy tham chiếu.

## Bản sửa thử trên APK local

Chỉ khi bật chế độ Học, khởi động chuẩn bị dictionary trên IO; không
chèn thêm công việc vào luồng UI lúc mở app. Lookup dùng chung cùng
lần mở DB, vẫn xác minh digest và vẫn thử lại nếu chuẩn bị thất bại.
Một lượt cài sạch kiểm qua UI, không chép DB vào bản sửa: khung đầu của
bảng hoàn tất ở 294,698 ms. Frame 377,057 ms chưa có nghĩa; frame
394,630 ms đã thấy “Vé.” trong lúc bảng đang chuyển động. Đây là kết quả
một từ trên AVD có quay, không biến thành p95 hay kết luận đạt G2.

Đối chứng riêng dừng sau khi bật Học, không tra từ trên AVD: APK CI gốc
chưa có DB; APK local đã có DB đúng SHA-256 manifest. Hai máy ảo xuất
phát đều chưa có DB, không dùng dữ liệu người học. Kiểm này chứng minh
bản sửa chuẩn bị trước yêu cầu tra chứ không chỉ hoàn tất tình cờ lúc
người dùng bấm từ. Không thay đổi dấu chặn phát hành vì còn phép Pad.
