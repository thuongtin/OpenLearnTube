# G2: đầu ra số trên AVD và thời gian tới bảng nghĩa

Trên AVD arm64/API 36, Media3 của OpenLearnTube phát marker không lặp, tua tới cue [3000,6000) ms, nghe một lần và lặp ở 1×. Chỉ thu đầu ra số của UID app bằng AudioPlaybackCapture trên AVD dùng một lần; không thu micro hoặc âm thanh máy Mac. Với MP4, player còn chọn cả track H.264 và AAC. Đối chứng cùng pipeline phát các đoạn cắt ở 3000 và 3370 ms, sai số ước lượng tinh tối đa 11 ms ở biên. Không sử dụng playhead để suy ra biên âm thanh.

| Nguồn | Sai số biên ra one-shot (ước lượng tinh) | Sai số biên ra 3 vòng | Cận tuyệt đối lớn nhất tính cả bất định |
|---|---:|---:|---:|
| PCM | +79,6 ms | +79,3 / +37,3 / +101,9 ms | **210 ms** |
| MP4 H.264/AAC | +26,3 ms | +102,3 / +68,3 / +60,0 ms | **199 ms** |

Cận thực nghiệm bao cả kết quả tương quan thô và tinh, rồi mở thêm 60 ms mỗi phía (cửa sổ thô cộng một bước). Cả hai nguồn đạt phép so sánh ≤250 ms ở các mẫu này; khoảng giữa hai đoạn còn nhận diện được khi lặp AAC dài 96/152/117 ms. Không kết luận lặp liền mạch, không thay phép đo loa Pad.

Với bảng nghĩa, ba lượt trace độc lập gồm 30 từ/lượt cho p95 tới frame fence **164,621 / 254,528 / 188,526 ms**. Ở mẫu 254,528 ms, truy vấn từ điển hết 2,005 ms, từ khi IO xong tới lúc về main 79,091 ms, từ đó tới lần vẽ đầu của nghĩa 128,063 ms. Các khoảng gồm thời gian chờ; callback TTS có thể chồng với vẽ. Không tái hiện hoặc quy được nguyên nhân của **587,860 ms** trong lượt cũ. Không bỏ lượt cũ, không suy con số AVD thành p95 trên Pad và không đóng toàn bộ G2. Bản thu và trace riêng không nằm trong repo.
