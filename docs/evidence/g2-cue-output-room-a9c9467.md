# G2: đầu ra số khi Room bận trên cây mã a9c9467

**Điều kiện đo trên AVD: đạt.** Đây là tín hiệu số của UID OpenLearnTube, không phải âm thanh tại loa/tai nghe. Không thao tác Pad.

Build debug cục bộ từ cây mã merge `240b6a84bde0c6a3335b5f06e0377a20f61b78ec` (trùng tree `a9c9467`). Chỉ thêm probe instrumentation và fixture vào checkout riêng. APK không trùng byte với CI; 13 lớp playback đã chọn có cấu trúc/lệnh dexdump giống nhau sau khi bỏ vị trí tệp tuyệt đối, còn riêng vùng Compose ngoài các lớp đó khác. Emulator API 36 arm64, máy bay, không Wi-Fi/data, ghi qua AudioPlaybackCapture đúng UID, không dùng micro.

| Tốc độ | Biên nguồn vào/ra one-shot (ms) | Biên ra các vòng đủ (ms) | Cận lớn nhất của câu/vòng |
|---|---:|---:|---:|
| 0.75× | 2992.25 / 6026.75 | 6060.75, 6077.25 | 127.75 ms |
| 1.25× | 2991.25 / 6108.75 | 6113.75, 6081.25 | 243.75 ms |

Mục tiêu ≤250 ms, cửa sổ câu [3000,6000) ms. So với tín hiệu độc lập từ hai clip đối chứng lệch +370 ms. Cận gồm hai lần sai dư ghép marker, 30 ms biên chuyển và thêm 15 ms nếu marker sát mép; vòng cắt bởi lệnh Stop không được tính là vòng đủ. Room giữ một write transaction bắt đầu trước one-shot cho đến khi kết thúc các vòng; probe xác minh writer chưa xong sau one-shot và khi hết thời gian lặp. Vị trí Media3 chỉ làm đối chứng, không đưa vào điểm biên âm thanh. Hai ca JUnit đạt và AVD riêng đã dọn.

Không dùng ca này để chấm số đo acoustic, p95 tra trên máy tham chiếu hoặc đóng toàn bộ G2. Không đưa bản thu, ảnh màn hình, APK hoặc log riêng lên Git.
