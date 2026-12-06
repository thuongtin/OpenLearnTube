# F3: thông tin đi theo nghĩa đã chọn

Từ điển Anh–Việt đóng gói có mục `act` thông thường (có IPA) và mục
`ACT` có nguồn riêng, không có IPA. Trước bản sửa, chọn nghĩa thuộc mục
`ACT` vẫn hiện IPA và nguồn của mục `act` đầu tiên.

Đối chứng trên hai AVD API 36 arm64 riêng ở chế độ máy bay, APK app và APK
test đã đối chiếu SHA sau cài. Bản nền trên `4a00788` thất bại đúng ở
assertion nguồn sau khi chọn nghĩa khác. Bản sửa đạt 4/4 gồm ca UI này, hai
ca quyền sở hữu yêu cầu tra và ca dấu tổ hợp. UI đổi nguồn theo nghĩa,
bỏ IPA khi mục mới không có và hiện lại khi chọn về mục đầu; nhập nghĩa
riêng không còn gắn IPA hay nguồn từ điển. Sau khi chọn lại và lưu, thẻ
đúng nghĩa, từ, câu, nguồn và cue [3000, 6000) ms.

Bản sửa không đổi dữ liệu từ điển, chữ ký, schema hoặc cách chấm SRS.
Biên bản đây là phép offline trên AVD, không thay Playhead/âm thanh thực
tế trên Pad, đo p95 G2 hoặc nghiên cứu người học.
