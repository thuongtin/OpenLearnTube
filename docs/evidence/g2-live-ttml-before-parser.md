# G2: lệch phụ đề đã có trong TTML trước khi OpenLearnTube phân tích

Đo một lượt nguồn thật cho TED `eIho2S0ZahI` trong checkout chẩn đoán của
`fdb568e`, giữ NewPipeExtractor v0.27.1 và luồng lấy lời hiện tại. Thêm một
điểm quan sát TTML **trước** `Transcript.parse`: chỉ ghi nhãn và mốc tổng hợp,
không lưu văn bản lời, response hay URL ký. Đây là phép JVM, không phải APK
CI đã cài, Pad, phép đo âm thanh hay nghiên cứu người học.

| Đối chiếu độc lập DOM với parser của app | EN | VI |
|---|---:|---:|
| Khoảng thời gian khớp | 229/229 | 247/247 |
| Cue có ancestor đặt begin/end/dur hoặc timeContainer seq | 0 | 0 |
| Bắt đầu mốc “voice” | 13.960 ms | 5.464 ms |
| Bắt đầu mốc “instrument” | 16.070 ms | 7.574 ms |

Ở cả hai mốc đầu đã nhận diện, VI bắt đầu sớm **8.496 ms**. Theo thời gian
nhận sẵn, quy tắc chồng khoảng chọn VI [13.620, 15.444) cho EN
[13.960, 16.046); ngữ nghĩa không cùng câu. Như vậy chênh lệch đã có ở đầu
vào TTML, không do phép đổi mốc của parser trong lượt này. Chưa tách được lỗi
do phiên bản phụ đề phía nguồn hay lựa chọn track thượng nguồn; hai mốc không
chứng minh offset đúng cho cả video. Không dịch toàn track hoặc cài ngoại lệ ID.

Regression `StudyTest` 6/6, đối chứng DOM synthetic 1/1, phép raw live 1/1;
bản rollback độc lập giữ 6/6 offline. Nghiên cứu vẫn chưa đo; không dùng bài
song ngữ này trước khi có lời đã đối chiếu. Nghiệm thu G2 trên Pad vẫn mở.
