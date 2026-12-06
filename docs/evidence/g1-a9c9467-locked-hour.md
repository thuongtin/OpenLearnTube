# G1: phiên YouTube có khóa trên đúng APK CI a9c9467

**AVD API 36: đạt phép kỹ thuật tối thiểu 60 phút.**

Bài công khai cố định `UuIEbpQms8o`; [APK CI của PR #114](candidate-a9c9467.md) có SHA-256 `1680a031745cd1d431e8cc5773017b37cead566ee834cdbd8c9a438b378da738`. Một lượt Android Share; không dùng GMS. Toàn bộ phiên trên AVD AOSP riêng, không thao tác Pad.

Mã kết quả: `avd_hour_elapsed`. Runner exit 0; bộ kiểm độc lập exit 0. Đã dọn đúng AVD. SHA-256 danh sách đầu vào cục bộ: `0264a63fce9d94ab46b657dbb95bf4e958cc4493999393a054331f606b56228b`.

| Đại lượng | Kết quả |
|---|---:|
| Mẫu | 183 |
| Thời gian quan sát thực | 3.660,242 s |
| Mốc Room tăng | 3.607,194 s |
| Khoảng trống quan sát lớn nhất | 20,195 s |
| Mẫu PLAYING / BUFFERING | 180 / 3 |

Các mẫu định kỳ cùng tiến trình phát, panel OFF và secure keyguard hiện. Tạm dừng rồi phát lại qua hệ thống trước khi tính giờ; đã quan sát lần dừng cuối. Có 5 khoảng không PLAYING hoặc tiến dưới 16 giây, tính cả các mẫu đệm. Các điểm ghi đệm không đồng nghĩa phát liên tục không gián đoạn. Log giữ lại có hai track và không ghi nhận lỗi player hay tiến trình app chết; đây không phải phép đo ANR.

Quan sát phụ, 54 mẫu AudioService/AudioFlinger: 54 có ngữ cảnh khóa và PLAYING gần nhất, 54 xác nhận cả hai nguồn cho cùng một luồng của app, 0 mẫu có hơn một track, 0 mẫu không đọc được.
Chỉ có ý nghĩa ở thời điểm lấy mẫu; AVD không xuất ra loa. Không đo xoay, khôi phục trong lượt này, máy tham chiếu hay người học.
