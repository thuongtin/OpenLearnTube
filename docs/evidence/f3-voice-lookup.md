# F3: tra từ khi thiếu giọng EN cục bộ

**Đạt trên AVD API 36, offline.** Trên baseline `977e189`, khi động cơ còn khởi tạo, nút bị khóa nhưng báo “Thiếu giọng EN cục bộ” dù ngay sau đó tìm thấy và dùng được giọng EN local. Bản sửa phân biệt đang kiểm, thiếu và sẵn sàng; đọc danh sách giọng ngoài UI thread. Không thay đổi cách chọn nghĩa, lưu thẻ hoặc phát media.

| Danh mục do Android trả về | Nút và yêu cầu tổng hợp cho từ mẫu | Trước tra → đóng bảng | Chọn/lưu |
|---|---|---|---|
| FR local, không có EN | Thiếu giọng, bị khóa; chạm nút: 0 yêu cầu | Paused 3047 → 3047 ms, vẫn paused | Chọn nghĩa khác mặc định; UI báo đã lưu, đúng nghĩa, nguồn và mốc trong Room |
| FR local, EN mạng và EN đánh dấu chưa cài | Thiếu giọng, bị khóa; chạm nút: 0 yêu cầu | Playing 3109 → 3109 ms tại callback phát lại | Chọn nghĩa khác lượt trước; UI và Room xác nhận lưu |
| Như trên + EN local đã cài | Đang kiểm: bị khóa, không báo thiếu. Khi sẵn sàng: bấm được, 1 yêu cầu đúng từ tới EN local | Paused 3055 → 3055 ms, vẫn paused | Chọn nghĩa trong bảng |

Mỗi lượt mở qua UI bài mẫu tích hợp, tra từ ở câu 2; player tạm dừng trong bảng tra. Chính Android bind dịch vụ fixture test-only, không có quyền Internet, và app không có active network. Bộ đếm tại đầu vào synthesis phân biệt không gửi từ tới engine với gửi bị lỗi vì offline. Đối chứng local trả về PCM im lặng; sự kiện engine **không chứng minh đã nghe phát âm**.

**Đầu ra của câu mẫu:** trong lượt riêng chỉ có EN mạng/chưa cài, nút “Nghe một lần” chạy qua Media3. AudioPlaybackCapture trên AVD chỉ nhận UID app. So ba đoạn nguồn 3 s, mono 16 kHz, với cùng cửa sổ dịch từ −100 đến +800 ms quanh sự kiện bắt đầu thao tác: tương quan chuẩn hóa cực đại lần lượt **0,102 / 0,996 / 0,108**. Câu 2 khớp tại 4,848 s của bản thu, nằm trong lượt bấm-phát-dừng 4,491 đến 7,915 s; controller kết thúc ở mốc cuối câu 6000 ms (dung sai test −100/+300 ms). Đây là âm thanh số của **media gốc**, không phải TTS, loa Pad, microphone hay phép đo độ trễ G2.

Tái kiểm UI/engine: trên AVD API 36 mới dành riêng, còn mạng lúc build, chạy `OLT_DISPOSABLE_AVD=<avd-name> tools/voice-lookup-avd.sh emulator-<port>`. Script chọn engine và ngắt mạng riêng của AVD, sau đó trả cài đặt cũ. Module engine chỉ lắp vào bản sao checkout khi thử. Không đóng gate phần cứng, nghiên cứu người học hoặc G6 từ kết quả này.

**Đóng bảng khi engine còn bận:** review phát hiện thao tác hủy engine trên UI thread có thể chờ cùng khóa với lệnh lấy danh sách giọng. Kiểm trên AVD riêng: với candidate đầu, điều khiển “Ẩn lời” chỉ phản hồi sau khi engine hết chờ (regression thất bại). Sau khi xếp dọn engine trên cùng hàng đợi nền với lệnh đọc, đóng bảng rồi bật “Ẩn lời” thành công **trước khi** mở chốt cho engine trả kết quả. Ca này kiểm UI vẫn dùng được, không suy từ thời gian chạy của test.

**Cách đọc mốc khôi phục:** CI đầu từng đọc 3318 ms từ callback “đang phát” so với mốc lưu 3159 ms. Callback đọc đồng hồ đã chạy, không đủ để kết luận tọa độ tua sai. Regression cuối kiểm đúng bằng nhau tại vị trí giữ khi không tua, hoặc đích của sự kiện discontinuity nếu có tua; kiểm việc thực sự phát lại riêng. Trên AVD: mốc lưu/khôi phục 3058/3058 ms, đồng hồ ở callback 3065 ms. Cũng ở CI đầu, suite API 35 không tìm thấy nút quiz sau chuyển màn hình; test nay đợi đúng nút xuất hiện trước khi bấm, không bỏ qua assertion.
