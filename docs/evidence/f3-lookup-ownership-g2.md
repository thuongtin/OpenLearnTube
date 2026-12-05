# F3/G2: chủ sở hữu yêu cầu tra và kiểm APK CI

## F3: đổi vùng chọn trong lúc tra bất đồng bộ

Trên AVD ngoại tuyến, chủ động giữ lượt “pick up” chờ IO sau khi lượt “pick” bị hủy quay về Main. Trước sửa, lượt cũ xóa trạng thái đang chờ: 1/2 ca thất bại. Sau sửa, chỉ yêu cầu hiện hành được cập nhật và cả 2/2 ca đạt với cùng APK kiểm thử. Luồng Compose tra, lưu, ôn và quiz riêng đạt 1/1. Không dùng ca này để kết luận độ trễ.

## APK CI đã kiểm, trước chỉnh fixture voice

[APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47524717270/artifacts/15933994310), build attempt 2 của HEAD f3a818ca315804e22ac13fc828864497a1312b0f. CI checkout f183e97046ccf2a20ca466e4422e2bf3add6de3e; tree 3569840fdd04905d76d448527cc4abd965fa769f giống toàn bộ cây mã của HEAD đó.

- SHA-256 APK debug: `8e4939c9efca6f0038352df7dd35010efa838abba5c38861d3c0f3ff5a77a249`.
- SHA-256 APK instrumentation: `8ba1418356a3387523e17b026ad64a6e2d8eaeb1cd0c58594c60633b04a4d3b9`.

Đã đối chiếu hai SHA với các APK đang cài trên AVD API 36 ARM64 2 vCPU. Nút tải HTTPS tạo cả gói audio lẫn video có track tiếng, với ba cue EN và ba cue VI. Hai lần mở lạnh (máy bay và có mạng) đều nghe từ file, tua, tra và làm quiz mà không đổi lịch ôn. Bộ đếm IPv4 + IPv6 của UID app thấy 279 packet ở đối chứng HTTPS và 0 packet khi học offline lúc mạng bật. Gói thiếu file bị vô hiệu; xóa gói đó giữ thẻ và lịch. Bốn ca chức năng đạt; ở ca thứ năm p95 tới callback frame bảng nghĩa là **566,835 ms**, vượt 300 ms. Đây không phải mốc pixel trên Pad và chưa phải một phiên âm thanh thực.

## APK CI sau chỉnh fixture voice

[APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47526479880/artifacts/15934549613) và [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47526479880/artifacts/15935640763) từ build HEAD `202e9f9b99642e7763f75c27f66dbbad2d0782b8`. CI checkout `a7ae27ce5f7e83f8b08b59e8ea4e32dfe0144ebf` với tree `c2a313703d38d04c5656f2a4ada41d0285056c03` giống HEAD. Hai ZIP đều khớp digest của Actions; APK debug khớp cả manifest checksum trong ZIP.

- SHA-256 APK debug: `d735124e07c9d86205997b757a026d81c0cf349fbfb5215c1eb5487ec710d291`.
- SHA-256 APK instrumentation: `432e04e519d88227a9659b1198a39d0aa715009ce40a2bfb06aff5fcc7441605`.

Đợt này chỉ bổ sung xác minh nguồn của APK; phép đo 566,835 ms ở trên thuộc snapshot trước khi chỉnh fixture, không chuyển thành số đo của APK này.

## Đối chứng thử chỉ dựng các nghĩa đang trong vùng xem

Trên cùng HEAD dùng hai bản debug local, chạy 30 chạm trên mỗi AVD API 36 ARM64 2 vCPU theo thứ tự A1, B1, B2, A2. B chỉ thay cách dựng danh sách nghĩa; luồng tra, lưu, ôn và quiz đạt 1/1 cả hai bên. Không có Perfetto đồng thời với ghi màn hình. Các quan sát không khớp ảnh vẫn nằm trong tổng mẫu 30 và không nhận cận trên giả.

| Lượt | Bản | Khoảng p95 | Mẫu có cận |
|---|---|---:|---:|
| A1 | gốc | >461,803 ms | 26/30 |
| B1 | bản thử | (449,453; 639,244] ms | 29/30 |
| B2 | bản thử | >441,241 ms | 26/30 |
| A2 | gốc | (577,964; 629,326] ms | 30/30 |

Một cặp không chứng minh mức cải thiện bảo thủ 50 ms; cặp đảo thiếu cận trên của bản thử. Không chứng minh phiên bản nào nhanh hơn; host load thay đổi. Không tích hợp bản thử và không suy tới G2 trên Pad. Ngưỡng G2, phép âm thanh thực, nghiệm thu Pad, G6 ngày hai và nghiên cứu người học đều giữ nguyên.

## Fixture TTS: quay về đúng vùng điều khiển trước khi tra

Hai lượt CI trên HEAD ban đầu đều có lane voice-lookup báo thiếu nút bấm `ticket` trước khi mở bảng nghĩa. Tái hiện cùng matcher và dòng lỗi trên AVD API 36 ở viewport 1080×1200 (1 ca đầu thất bại); đây là phép gây lại lỗi, không khẳng định CI dùng viewport đó. Test quay danh sách về mục chứa điều khiển bài học và tìm đúng một nút trong danh sách trước khi bấm. Không sửa mã chạy của app hay hạ kiểm tra. Trên hai AVD mới (viewport mặc định và 1080×1200), mỗi lượt đạt 5/5 ca TTS và chạm ngoài bảng tra, có đối chứng tổng hợp giọng local và kiểm giữ mốc phát/ghi thẻ.
