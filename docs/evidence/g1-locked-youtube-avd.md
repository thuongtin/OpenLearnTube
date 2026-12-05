# G1: YouTube phát hơn một giờ trên AVD có khóa bảo mật

**Đạt phép phát live trên AVD riêng**, với đúng [APK CI của PR #28](https://github.com/thuongtin/OpenLearnTube/actions/runs/47527195480/artifacts/15936060810), Android API 36 ARM64, SHA-256 `a67144c66b4555d49f3b6d197a740f91de57e8f679112935720a6ca75857f6bb`. APK được đối chiếu cả trước và sau cài. Một Android Share mở video YouTube `UuIEbpQms8o`; player báo chọn cả hình và tiếng. Không thử ID khác, tải gói hay gọi lại phụ đề.

- Quan sát panel OFF, hệ thống Asleep, keyguard secure và showing. Pause/play bằng lệnh media hệ thống chuyển đúng một MediaSession; Room giữ 16.464 ms tại hai mẫu cách nhau 5,290 s khi pause.
- Từ khi phát lại: **3.660,247 giây thực**, vị trí Room tăng **3.608.386 ms**, không lùi trong 183 mẫu. Cùng PID và phiên active; 181 mẫu PLAYING, 2 BUFFERING, 6 khoảng không PLAYING hoặc tiến dưới 16 s. Khoảng giữa hai quan sát lớn nhất **20,289 s**; khóa chỉ được xác nhận tại các mốc.
- Runner trả 0, đã gửi pause cuối và xóa AVD riêng. Bộ kiểm độc lập đối chiếu file chốt với dòng mẫu, trạng thái khóa, mốc Room, checksum APK, lệnh media và cleanup. Log giữ lại có cả hai track, không thấy lỗi player hoặc crash app; không dùng log lọc này để kết luận không có ANR.

**Còn mở trên Pad:** phiên nguồn mạng dài và nghe loa/tai nghe thật; thử xoay và mở lại từ lịch sử trong cùng ca. AVD tắt đầu ra âm thanh, không đổi app, dữ liệu hay cài đặt Pad. Không thay phép đo acoustic G2 hoặc nghiên cứu người học.
