# G1: phân rã thời gian bắt đầu phát trên TLS loopback

Ngày 06/12/2026, build lab từ mã PR #78 `fdb568ec` trên AOSP API 36 arm64, máy bay và không có mạng mặc định. Chỉ test và cấu hình TLS của lab thay đổi, không phải APK CI. Mã service `Playback.open` và Media3 giữ nguyên. Nguồn HTTPS loopback phục vụ media dự án, không gọi YouTube. Các mốc dùng cùng đồng hồ monotonic của AVD, tính từ lúc gọi `Playback.open`; mốc body là lúc server bắt đầu ghi byte, không phải thời điểm client nhận.

| Ca | Byte đầu sau cùng server gửi (ms) | Frame đầu (ms) | PLAYING (ms) |
|---|---:|---:|---:|
| Hình và tiếng cùng file | 59 | 131 | 151 |
| Hình và tiếng tách, đối chứng 1 | 81 | 159 | 173 |
| Tách, giữ body hình 2.600 ms sau header | 2.653 | 2.749 | 2.772 |
| Tách, giữ body tiếng 2.600 ms sau header | 2.663 | 2.736 | 2.758 |
| Tách, đối chứng 2 | 61 | 123 | 131 |
| Tách, audio có `moov` ở cuối | 50 | 144 | 152 |

Mỗi ca giữ body đã gửi header và luồng còn lại xong, nhưng player vẫn BUFFERING. Sau khi server bắt đầu gửi body chậm, PLAYING đến sau 119 ms (giữ hình) hoặc 95 ms (giữ tiếng). Ca `moov` cuối phát đúng sau khi origin trả thêm một byte range offset 44; origin chỉ trả một GET ở lượt đầu không mô phỏng đúng đường đó. JUnit đạt 1/1 với sáu ca, mỗi ca chọn cả track hình và tiếng. AVD đã dọn.

Kết quả phân biệt được chờ body của từng luồng trong phép đối chứng; không quy khoảng 78 giây của [lượt Stanford](learner-stanford-en-only-rc78.md) cho CDN, luồng nào, metadata hay decoder. Nếu thu thêm bằng chứng live, cần tách Resolve → gọi player → header/body của từng luồng → frame/PLAYING trong cùng lượt, chỉ giữ mốc và loại luồng, không lưu URL/media. Không đổi chính sách retry, giao thức, ngưỡng người học hoặc nghiệm thu Pad từ số đối chứng này.
