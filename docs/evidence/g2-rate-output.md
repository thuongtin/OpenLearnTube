# G2: biên âm thanh khi nghe lại câu ở 0,75× và 1,25×

Đo ngày 05/12/2026 trên AVD API 36 ARM64 dùng một lần, chế độ máy bay. Build debug cục bộ từ main [19f148a](https://github.com/thuongtin/OpenLearnTube/commit/19f148a42b3892b3f9818a5646270dfb4ba5003b). Không đổi mã app; instrumentation gọi đúng hàm phát một câu/lặp của service và xác nhận Media3 chọn cả hình lẫn tiếng. Đây không phải thao tác chạm nút; [phép UI với hai tốc độ](../ACCEPTANCE.md#avd-b46e8db) là bằng chứng riêng.

Thu hai lượt 50 giây với AudioPlaybackCapture giới hạn theo UID app, chỉ lấy đầu ra số trên AVD. Không bật micro, không chạm Pad. MP4 H.264/AAC có âm mẫu không chứa lời riêng. Mỗi ô 100 ms là một tần số đã biết; mỗi bộ ba liên tiếp là duy nhất trong fixture. Ghép mốc tần số của bản thu với mốc nguồn, dùng các đoạn cắt đối chứng [3000,6000) và [3370,6370) ms qua cùng pipeline. Ước lượng một độ lệch tại tốc độ đã đặt từ trung vị các mốc; sau đó chiếu biên tín hiệu từ cửa sổ năng lượng về thời gian nguồn. Mỗi đoạn có 30–32 mốc ghép. Không dùng playhead để tính biên.

| Tốc độ | Độ dịch đối chứng đầu/cuối, kỳ vọng +370 ms | Biên vào/ra one-shot, ms | Biên vào/ra hai vòng trọn, ms | Cận sai số lớn nhất trong mẫu |
|---|---:|---:|---:|---:|
| 0,75× | +370,00 / +368,50 | 2993,25 / 6027,75 | 2992,25 / 6059,75; 2991,75 / 6060,75 | **125,75 ms** |
| 1,25× | +368,75 / +371,25 | 2991,25 / 6108,75 | 2993,75 / 6138,75; 2993,75 / 6056,25 | **238,75 ms** |

Cận thực nghiệm gồm sai số biên lớn nhất, hai lần độ lệch ghép lớn nhất và 30 ms cho đoạn chuyển, cộng thêm 15 ms khi mốc biên nằm sát rìa cửa sổ. Đây là khoảng bảo thủ của phép đo trên mẫu này, không phải khoảng tin cậy thống kê. Giữ dữ liệu vòng bị cắt do lệnh dừng riêng, không xếp vào hai vòng trọn. Cả hai lượt instrumentation 1/1 và máy ảo đã dọn. Biên cuối của vòng đầu 1,25× sát ngưỡng 250 ms; không kết luận lặp liền mạch hay đạt ở mọi lượt, không thay cho tín hiệu loa/tai nghe trên máy tham chiếu.

Build local và APK CI của PR #16: 507/508 entry ZIP trùng byte, còn classes3.dex có khác biệt byte; disassembly do dexdump xuất giống nhau sau khi bỏ hai dòng đường dẫn. Kết quả là build từ cùng mã đã kiểm, không phải chính APK CI. Biên bản riêng và bản thu giữ cục bộ, thư mục g2-cue-rates-20261205, SHA-256 của SHA256SUMS: 254a2794ca54127ef9af8399d4748134b2a54e63d770e56393b8d7d9eed06a3b.

## Bảng nghĩa: ba lượt thêm trên AVD, không phải máy tham chiếu

Đo 30 từ/lượt trên AVD API 36 ARM64, máy bay, 4 vCPU, bộ APK app/test từ [PR #15](https://github.com/thuongtin/OpenLearnTube/pull/15), nội dung giải nén app/test trùng toàn bộ với [PR #16](https://github.com/thuongtin/OpenLearnTube/pull/16). Phép đo từ thao tác semantic đến đúng nút nghĩa hiển thị và frame commit, không phải frame vật lý. P95 nearest-rank lần lượt 232,373 ms trước tải, 295,637 ms khi ba tiến trình SHA trong máy ảo dùng 95,4% CPU tổng, và 243,427 ms sau tải. Một mẫu của lượt tải là 341,5 ms; hai lượt đối chứng không mẫu nào trên 300 ms. Không bỏ mẫu này, không tái hiện hay giải thích được p95 587,860 ms trong lượt trước. Biên bản và 90 mẫu giữ cục bộ, SHA-256 của SHA256SUMS: 3ba3369ae24f4999a00a4e511c558465cf6eb189698be26ae93a63cd29ce097c.
