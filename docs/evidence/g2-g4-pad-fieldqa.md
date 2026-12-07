# G2 và G4 trên Xiaomi Pad Mini: kết quả Field QA ngày 08/12/2026

**Trên Pad API 36, 30/30 từ hiện đúng nghĩa trong giao diện. Hai gói tải bằng nút qua HTTPS mở được từ tệp sau khi dừng và khởi động lại ứng dụng.** Chưa đo thời gian tới pixel, sai số âm thanh ở loa hoặc khả năng học khi Field QA mất mạng trên Pad.

Hai lượt dùng cùng package và chứng thư Field QA nhưng **khác APK**. Bản đầu dùng bài mẫu hiệu chuẩn trên mã nền [0cf6156](https://github.com/thuongtin/OpenLearnTube/commit/0cf6156ab143f7b05bcb66e4f2abdc2bf8208179); bản cập nhật giữ 18 asset và thêm nút mở nguồn HTTPS cố định. Cả hai đều khác [cặp APK alpha](handoff-30fa5ee.md).

| Lượt trên Pad thật, qua màn hình ảo riêng | Đã xác minh | Giới hạn |
|---|---|---|
| **APK đầu: G2 và gói từ asset** | Chạm từng từ trên màn Học, node nghĩa đầu khớp phiếu ở 30/30 cue. Với cue 3.000..6.000 ms, nghe một lần dừng ở playhead 6.003 ms; hai vòng lặp đều về 3.000 ms. Qua hai nút tải, tạo gói âm thanh và video có tiếng từ asset, mỗi gói 33 cue EN + 33 VI. Cả hai mở lạnh từ Thư viện, vị trí phát tăng và tra được nghĩa. | Không seed gói, cũng không tải media qua mạng. Node không cho biết lúc pixel đầu tiên đọc được; đồng hồ player không đo biên âm thanh. |
| **APK cập nhật: G4 qua HTTPS** | Mở bài cố định, nạp lời, bấm hai nút tải. Downloader của Field QA nhận HTTP 200 cho âm thanh (42.554 byte) và video có tiếng (237.943 byte). Tệp của từng gói khớp SHA-256 nguồn [fixture đã ghim](https://github.com/thuongtin/OpenLearnTube/tree/90b14b2d4d58ad7d7b7c7fb4917075afe0062a8f/app/src/main/assets/sample) và manifest; mỗi gói khớp 3 cue EN + 3 VI cả lời lẫn mốc. | Có phản hồi HTTPS cho từng tệp, không suy từ nhãn nút tải. Đây là fixture công khai, không phải tải YouTube. |
| **Cùng APK cập nhật: học lại từ hai tệp** | Đã xác minh tiến trình cũ dừng trước khi mở lại. Cả hai hàng trong Thư viện sẵn sàng; mở từng hàng cho nguồn tệp cục bộ, vị trí phát tăng, tra *ticket* được “Vé.”. Có decoder AAC hoặc AVC tương ứng và AudioTrack hoạt động. | Pad vẫn có mạng mặc định; không có đối chứng cho thấy riêng ứng dụng mất mạng. Decoder và playhead không xác nhận hình trên màn hình vật lý hay tiếng qua loa. |

**Đối chứng AVD riêng:** cùng APK có nút HTTPS, AVD API 36 tải hai gói rồi mở lạnh ở chế độ máy bay. Ứng dụng không có mạng hoạt động trước và sau lúc học, UID nhận/gửi 0/0 byte trong pha đó. Kết quả này không chuyển sang Pad.

**Các phép còn thiếu:** G2 cần đo 30 từ trên Pad từ nhấc ngón đến khung hình đầu đọc được nghĩa (p95 ≤300 ms) và đo âm thanh tua/lặp thực (sai số ≤250 ms). [Hai p95 AVD trước đó](g2-fieldqa-0cf6156.md) vẫn vượt 300 ms. Với G4, phần tải HTTPS và mở lạnh từ tệp trên Pad đã có bằng chứng; [lượt tiếp theo khi tắt Wi-Fi riêng](g4-pad-cold-aba.md) đã kiểm học trong PID mới, nhưng chưa chứng minh cô lập toàn ứng dụng.
