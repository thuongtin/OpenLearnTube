# G4: giữ kết quả của nhiều gói khi xác minh đồng thời

## Tái hiện và phạm vi

- [CI trước sửa](https://github.com/thuongtin/OpenLearnTube/actions/runs/47615121236/job/145973384139): test process-loss trên emulator x86_64 chờ 15 giây, nút của gói audio còn Checking trong khi kiểm tra độc lập kết luận gói hợp lệ trên đĩa. Log cũ không có các mốc nội bộ nên chưa khẳng định đây là nguyên nhân duy nhất của lần CI đó.
- Trên AVD ARM64, trace lab của cùng một owner ghi hoàn tất xác minh audio và video trên hai thread riêng. Mã trước sửa cập nhật StateFlow bằng đọc rồi ghi map mới, không bảo vệ cùng lúc phép thay map và kiểm quyền ghi của visit. Kiểm thử dùng 16 kết quả nhả cùng barrier đã tái hiện mất kết quả: vòng 0 chỉ còn 1/16 giá trị. Hồi quy dùng cùng bài kiểm khi sửa, xác minh đủ 16 giá trị trong từng vòng của 12 vòng.

## Bản sửa và kiểm

- Một lock bảo vệ visit, cache xác minh và cập nhật verdict; đọc stamp, đọc digest và đợi kết quả không giữ lock. Đi qua rìa viewport và mở gói giữ nguyên quy tắc kiểm thực tế; không bật nút chỉ vì gói có mặt trên đĩa. Hai đối chứng có digest cũ hoàn tất muộn xác minh việc vô hiệu hóa và đóng màn hình không ghi lại giá trị cũ.
- `6deb2e4`: tám unit test của owner đạt, gồm ba test đồng thời mới. AVD API 36 ARM64 với HTTPS cục bộ: dừng khi staging còn 8.192 byte, kiểm khôi phục rồi mở lạnh thêm đúng ba tiến trình. Cả hai nút Học gói đều hiển thị và bật, cả hai gói học được khi mạng tắt trong mỗi phiên. Không nới timeout hoặc thử lại để bỏ qua lỗi. Trace chỉ nằm trong APK lab có áp patch; không có trong APK debug sản phẩm.
- Đây là bằng chứng fixture trên AVD, không thay kết quả theo HEAD của CI x86_64, không phải tải từ nút UI trên Xiaomi Pad Mini và không liên quan đến nghiên cứu người học.
