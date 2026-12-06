# F3/F7: giữ dấu tách rời trong từ phụ đề

**AOSP API 36 arm64, AVD cục bộ, mạng máy bay.** Bài mẫu dùng media cục bộ; bài kiểm thử cho màn hình Học nhận cue 3.000–6.000 ms có một `cafe\u0301` (chữ e và dấu riêng) và một `café` (ký tự ghép sẵn). Các bước chọn từ, lưu thẻ và trả lời quiz đi qua UI. Room chỉ được đọc để đối chiếu; không sửa dữ liệu học của người dùng.

| Ca | Kết quả |
| --- | --- |
| Trước sửa, mã `e41cb0a` | Nút chọn chỉ còn `cafe`, bảng nghĩa hiện “Xem café” thay vì “Tiệm cà phê.”; 1/1 test UI thất bại ở đúng câu khẳng định nghĩa. |
| Sau sửa | Chọn nguyên từ có dấu, hiện “Tiệm cà phê.” từ từ điển EN→VI đóng gói. Thẻ giữ nguyên chữ, câu, bài nguồn và mốc 3.000–6.000 ms. Quiz che cả hai dạng của cùng từ và nhận đáp án ghép sẵn; lịch ôn không đổi. 1/1 test UI đạt. |
| Đối chứng unit | Hai ca kiểm dấu trong từ, dấu đứng riêng, cụm có nháy/gạch nối, và offset UTF-16 sau emoji. Cả hai đều fail trên baseline, đạt sau sửa và fail lại khi hoàn tác nguồn trên bản sao. |

Bảng tra và bài điền từ dùng chung quy tắc tách từ nhận dấu kết hợp; không chuẩn hóa câu trước khi tính offset. Không đổi schema hoặc tự sửa thẻ cũ. Hai AVD đã dọn. Không thay phép YouTube live, máy thật, ngày lịch G6 hay nghiên cứu 5 người.
