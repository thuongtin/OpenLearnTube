# G4 trên Pad: mở lạnh từ hai gói khi tắt Wi-Fi riêng cho Field QA

**Cả hai gói đã mở được từ tệp, phát tiến và tra được nghĩa trong tiến trình mới. Chưa chứng minh toàn ứng dụng mất mạng.** Hai lượt trên Xiaomi Pad Mini API 36 dùng cùng bản Field QA chẩn đoán và cùng [fixture HTTPS của dự án](g2-g4-pad-fieldqa.md). A là lúc bật Wi-Fi riêng cho Field QA, B là lúc tắt, A′ là sau khi bật lại. Mạng mặc định của Pad vẫn là Wi-Fi; không dùng kết quả AVD để chấm cho Pad.

Trong pha A của mỗi lượt, downloader nhận HTTP 200 cho gói âm thanh (42.554 byte) và gói video có tiếng (237.943 byte). Tệp khớp hash của nguồn và manifest; mỗi gói có 3 câu EN và 3 câu VI khớp lời và mốc.

| Pha và ranh giới tiến trình | Điều quan sát được |
|---|---|
| **B, lượt giữ nguyên PID** | Công tắc Wi-Fi riêng báo tắt, dữ liệu nền vẫn bật. Bấm tải audio từ màn nguồn tạo một request media mới; downloader vẫn nhận HTTP 200 và đủ 42.554 byte. Đây không phải thao tác mở tệp từ Thư viện. |
| **B, lượt mở lạnh trong PID mới** | Đã xác minh tiến trình cũ biến mất và không còn tiến trình nào của UID trước khi mở lại. Công tắc vẫn tắt. Từ Thư viện, từng gói mở đúng nguồn tệp: playhead audio tăng từ 619 đến 1.803 ms, video từ 4.348 đến 5.534 ms. Ở mỗi gói, chạm *ticket* tại cue 3.500 ms cho nghĩa *Vé.*. Đây là bằng chứng học từ tệp, không phải đo tiếng loa hay khung hình vật lý. |
| **B, thử HTTPS trong PID mới** | Bấm nạp lời một lần: cả phụ đề EN và VI báo `ConnectException`. Trong khoảng 8 giây quan sát, nút tải audio không xuất hiện. Không bấm tải và downloader ghi nhận **0 request media**. Do đó không có phản hồi HTTP hay lỗi từ chối của downloader để so với lượt giữ nguyên PID. |
| **A′, sau hoàn nguyên** | Ở cả hai lượt, đã đọc lại công tắc Wi-Fi riêng ở trạng thái bật và tải lại audio. Đặc biệt trong lượt mở lạnh, chính PID mới nhận HTTP 200 và đủ 42.554 byte từ cùng nguồn. |

**G4 trên Pad vẫn mở:** thao tác từ tệp đã đạt; lỗi kết nối ở bước phụ đề chỉ xác nhận kết quả của hai yêu cầu đó. Không quy HTTP 200 ở lượt trước cho việc tái sử dụng kết nối, cũng không suy toàn UID bị cô lập từ việc không phát sinh request media ở lượt sau. Phần còn thiếu là đối chứng chứng minh Field QA thực sự mất mạng trong cửa sổ học từ tệp.
