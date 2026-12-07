# G1 trên Xiaomi Pad Mini: phiên CS50 ngày 07/12/2026

**Đạt phần kỹ thuật trên QA cũ:** cùng một phiên YouTube có 60 phút 12,55 giây phát theo cặp mẫu hợp lệ. Mở lại từ Thư viện lệch 2 ms so với lúc tạm dừng (ngưỡng ≤2.000 ms). **Nghe thực tế chưa xác nhận:** người có mặt không để ý tiếng từ loa hoặc tai nghe. AudioTrack hoạt động không chứng minh người nghe thấy tiếng, cũng không có nghĩa là mất tiếng.

**Bản và nguồn:** Xiaomi Pad Mini (Android 16/API 36), `org.openlearntube.android.qa` 0.1.0-alpha (1), mã `d8f1c77`, NewPipeExtractor v0.27.1, SHA-256 APK `d1c7640b7be9bfdcbff5ebdc662074a3fbb93f4c5e1bdf50896142c9d8da7656`. Bài *CS50x - Lecture 0 - Scratch* (`UuIEbpQms8o`) được mở từ ô tìm/mở trong app; không có gói offline cho ID này. Đây là bài riêng cho phép phát dài, không thay [ba ID cố định đã phát trên cùng bản QA](turner-playback.md).

| Phép đo | Kết quả |
|---|---|
| Thời lượng | 16:59:53 đến 18:05:02 (UTC+7), cách nhau 3.908,99 s theo đồng hồ đơn điệu của Pad. Có 396 mẫu PLAYING với AudioTrack QA. Chỉ cộng khoảng giữa hai mẫu liên tiếp cùng bài, cả hai đang phát và có đúng một AudioTrack QA, cách nhau ≤19 s: tổng **3.612,55 s**; cặp dài nhất được tính là 11,11 s. Không phải ghi âm hay quan sát liên tục từng giây. |
| Mất quan sát | Từ 17:27:09 đến 17:30:42, mất kênh đo **212,74 s**, đã loại toàn bộ khoảng đó. Sau khi nhận dạng lại Pad, quan sát tiếp đúng phiên, không bấm phát lại. |
| Hình, xoay, nền | 87 mốc trình chiếu khác nhau trên SurfaceView của QA. Xoay riêng màn hình ảo dọc → ngang → dọc giữ cùng task và một MediaSession PLAYING cả ba lần. Sau khi đóng màn hình ảo, các cặp mẫu phát khi không còn cửa sổ QA phủ **34 phút 48,73 giây** trong tổng trên, không phải 60 phút nền thuần. |
| Khóa và điều khiển | 51 lần quan sát panel vật lý OFF với khóa bảo mật đang hiện. Pause/play qua MediaSession hệ thống hoạt động cả khi thức và sau khi Pad tự khóa. Trong lần sau, vị trí tạm dừng/phát tiếp là 1.427.624/1.427.628 ms; panel vẫn OFF và khóa bảo mật trước/sau thao tác. |
| Mở lại | Cuối phiên: pause ở 3.921.582 ms, Room lưu 3.921.584 ms. Sau khi dừng player, mở cửa sổ QA mới và chọn đúng hàng Thư viện: bỏ trạng thái NONE còn giữ mốc cũ; mốc BUFFERING đầu tiên khi nạp lại là **3.921.584 ms**, sau đó PLAYING ở 3.921.594 ms và tiếp tục tiến. Lệch **2 ms so với pause, 0 ms so với Room**. Không kill tiến trình; đây không phải phép khởi động nguội. |

Kết quả chỉ thuộc bản QA nêu trên, không phải APK chính hay ứng viên `ab76cb3`. Không lấy xác nhận nghe của phiên fixture offline hoặc số đo AVD để đóng G1. Các phép còn thiếu trên Pad của G2/G4/G5 và nghiên cứu 5 người giữ nguyên trạng thái trong [ma trận nghiệm thu](../ACCEPTANCE.md).

Đối chiếu nguồn cục bộ trước khi trích: SHA-256 của `RESULT.md` là `ea56c42cf1cbaf94f71b49b761464941f58c1985eefeed50ffd759a9f78b1983`; của `aggregate.json` là `42cc70f216c3960c550940e2227be6d72c6ce7d5ce75dbff199b535c045712fe`.
