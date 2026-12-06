# G4: kết quả xác minh gói thuộc Thư viện

Trên bản cũ tích hợp 7059a68 có trace cục bộ, 6 lần mở lạnh có mạng đầu đạt. Lần 7, gói audio đã xác minh hợp lệ và ghi kết quả ở 152 ms; hàng audio vẫn chỉ có lần vẽ chờ ở 77 ms và nút Học gói không bật sau 30 giây. Hàng video đã cập nhật. Một bản cũ không gắn trace cũng từng cho cùng triệu chứng nhưng có lượt khác đạt. Tách lỗi hiển thị này khỏi việc đọc tệp, tải gói hay dữ liệu Room.

Bản sửa dùng một snapshot trạng thái do Thư viện sở hữu và quan sát trước khi tạo các hàng. Chỉ xét các gói trong viewport; rời viewport xóa trạng thái hiển thị nhưng giữ công việc xác minh theo stamp. Khi trở lại, kiểm stamp trước khi tái sử dụng. Sau một lượt mở bị từ chối, xóa kết quả cũ và kiểm lại; Thư viện đóng thì hủy công việc đang chờ. Nhấn Học gói vẫn kiểm nội dung tệp và digest đến cùng. Không nới timeout, không coi gói hỏng là hợp lệ.

| Phép kiểm | Kết quả |
|---|---|
| Snapshot và vòng đời owner, trên JVM | 5/5, gồm hai gói cập nhật, giữ kết quả khi viewport đổi, loại kết quả cũ khi từ chối, hủy trước stamp và đóng owner. |
| APK ghép cục bộ a415bff, khớp SHA-256 sau cài vào AOSP API 36 | 12/12 lần mở lạnh khi mạng đã được xác nhận, học audio và video qua UI; 0 packet outbound của app trong từng lần học offline có mạng. Đã qua đối chứng tải HTTPS và học sau mở lại ở chế độ máy bay. |
| Cuộn và tệp hỏng trên cùng APK | Qua gói chưa đổi bằng một lần đọc manifest và một lần đọc media; từ chối mở gói hỏng làm vô hiệu nút ngay khi đang thấy; khôi phục tệp cho phép phát audio cục bộ. |
| Điều phối digest, APK riêng chỉ dùng trong lab | Giữ digest trước I/O, cuộn ra và về gói khi vẫn đang kiểm; nhả digest làm nút bật mà không phải cuộn lại, chỉ một lần kiểm. |
| Rollback trên checkout khác | Cây gốc và hai file khớp hash; 2/2 test owner cũ đạt. |

Journey rộng có 4 pha chức năng G4 đạt, nhưng pha G2 đo p95 322,417 ms cho 30 lượt bảng nghĩa trên một phiên AVD, vượt ngưỡng 300 ms. Không dùng kết quả G4 thay G2 và không hạ ngưỡng. Chưa có bằng chứng trên Xiaomi Pad Mini hoặc với người học; đây không phải bản phát hành.
