# G5: Android Lint trở thành một bước bắt lỗi trong luồng build

Android Lint chạy trên bản cục bộ `6a3cdce` báo **16 lỗi** `UnsafeOptInUsageError`: mã đang dùng lớp xử lý lỗi và factory Media3 có annotation `UnstableApi`, nhưng hai chỗ sử dụng chưa opt-in. Đây là lỗi kiểm tra tích hợp, không phải bằng chứng app crash.

Bản sửa cục bộ `e846491` khai báo opt-in đúng ở `SourceLoadPolicy` và `Playback.open`. So sánh `javap -p -c` sau khi chuẩn hóa chỉ số constant pool cho thấy instruction, nhánh, bảng ngoại lệ và đích tham chiếu của 9 lớp không đổi. Luồng build GitHub được chuẩn bị thêm `:app:lintDebug` trước khi sinh checksum/tải APK lên, không tắt quy tắc và không cho qua lỗi.

| Pha cục bộ | Kết quả |
|---|---|
| Baseline `:app:lintDebug` | Exit 1: 16 lỗi, 19 cảnh báo. |
| Bản sửa, cùng lệnh | Exit 0: **0 lỗi**, 19 cảnh báo cũ theo đúng nhóm. Các cảnh báo vẫn hiện, gồm icon ứng dụng, target SDK, phiên bản phụ thuộc và kiểm dung lượng. |
| Build APK và unit | Exit 0, 27 đạt, 1 YouTube live chủ động bỏ qua. APK sinh cục bộ, không cài. |
| Hoàn tác trên bản sao | Hai tệp khớp từng byte; lint trả exit 1 với đúng 16 lỗi và 19 cảnh báo ban đầu. |

Workflow chưa chạy trên GitHub cho bản sửa này. Phép tĩnh không thay thiết bị thật, CI hiện có của PR #78, kiểm YouTube hoặc nghiên cứu 5 người.

SHA-256 biên bản tổng hợp `VERIFICATION.txt`: `3c965c0930128909ed292dbb7cdd0692afd73d0d393d335a23fa693a143a2fd3`.
