# Mở lại nguồn Stanford từ thẻ sau khởi động lạnh

Trên AOSP API 36 không có GMS, dùng đúng [APK CI #16002153174](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891/artifacts/16002153174) của mã ứng dụng main `51cf804b52f20566180443eece8fec849d8ea88e`. SHA-256 của APK và `base.apk` đã cài đều là `647a8b10c084587cfa752fb315ba1228e2add93d946cffc45aa69025f90a3b47`.

- Chuẩn bị Room trên AVD trống khi app đã dừng: một thẻ giả lập đã ôn, mang ID Stanford `UF8uR6Z6KLc` và mốc câu thật [35.559, 41.559) ms, nhưng dùng câu/ghi chú giả lập. Đặt lịch sử cùng ID ở **72.000 ms** để phân biệt hai đường mở. Không có gói tải hoặc hàng phụ đề đã lưu. Không dùng thẻ thật từ lượt trước hay dữ liệu cá nhân.
- Khởi động lại với PID mới. Trong **Thư viện**, chọn **Nghe nguồn** trên thẻ. Trước xác nhận **Mở YouTube**, Room vẫn giữ 72.000 ms và MediaSession chưa báo phát hoặc đệm. Không đo lưu lượng trước xác nhận.
- Sau đúng một lần xác nhận, MediaSession báo **PLAYING tại 35.559 ms**, tiếp tục đến 37.867 ms. Đọc Room độc lập cho thấy checkpoint đổi từ 72.000 sang **35.559 ms**. Hạn ôn, revision và một sự kiện chấm cũ không đổi. Không gửi Android Share, không bật Học, không thử lại.
- Đã dọn AVD riêng. Đây là phép mở nguồn live từ một thẻ giả lập, bổ sung cho [lượt Stanford tra, lưu và chấm qua phụ đề](live-stanford-51cf804.md) bị gián đoạn trước mở lại. Không nối hai biên bản thành một lượt học xuyên suốt. Không đo đầu ra loa, thao tác Pad hay kết quả người học.
