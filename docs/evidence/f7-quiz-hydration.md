# F7: chờ đúng thẻ quiz trước khi kiểm Nghe mẫu

[CI x86_64 trên PR #74](https://github.com/thuongtin/OpenLearnTube/actions/runs/47616052654/job/145976303455) dừng ở lần tìm nút bấm đầu tiên, trước thao tác nghe mẫu và trước HTTP 410. Mã UI khởi tạo danh sách thẻ rỗng và nhận dữ liệu Room bất đồng bộ; log CI không đo lần Room phát dữ liệu, nên chưa xác định thời điểm đó là nguyên nhân duy nhất tại CI.

Đối chứng riêng trên AVD API 36 ARM64 dùng cùng SQLite và Media3, giữ lần phát đầu từ Room trong 4 giây chỉ ở APK lab. Test cũ dừng với cùng lỗi không tìm thấy nút **Nghe mẫu**. Bản sửa chờ một câu khuyết từ đúng với thẻ đã lưu và đúng một nút bật trước khi cuộn, kiểm hiển thị và chạm. Không đợi cố định trong test đẩy lên hoặc nới kiểm tra phát.

Kết quả đối chứng có chờ: khi hủy xác nhận chưa gọi nguồn, khi đồng ý URL cũ nhận đúng một request 410; sau yêu cầu lấy liên kết mới có đúng hai lượt resolve tính tổng, player dừng tại 6.047 ms với biên câu 6.000 ms. Thẻ và lịch ôn không đổi. Đây là phép fixture, không phải YouTube trực tiếp hay nghiệm thu trên Pad. Không có thay đổi trong mã app; điều khiển độ trễ chỉ tồn tại ở bản lab.
