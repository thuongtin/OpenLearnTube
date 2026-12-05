# APK CI đã đối chiếu: main c5ce144

[Tải APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47535691802/artifacts/15938369833). Sau giải nén:

```sh
shasum -a 256 -c SHA256SUMS
```

SHA-256 của `app-debug.apk`: `8414c137959f8fc5157582eb06ddd89ba2424c101a80c01d6c6e8325136bf138`. SHA-256 của ZIP độc lập: `1d65dc6169fb6bbc096ad09249b3134ec48ccf61a8c7d2188471bf026e05d720`. Đúng HEAD `a63568cfd188c16eb2fb6bd7699e289ba8f54c02` của [PR #38](https://github.com/thuongtin/OpenLearnTube/pull/38), cùng Git tree `f0baf487970e4305f09c8091e6e6328c0243426d` với main `c5ce14433a33b3553fabd556e66a05367c880a36`. Trước khi cài trên AVD API 36, đã kiểm checksum của cả APK app/test và chữ ký APK; sau cài hash hai package đều trùng.

**Hành trình trên đúng APK, AVD API 36 ARM64:** 4/4 pha chức năng đạt. Hai gói HTTPS tải từ nút UI; mở lại trong tiến trình mới ở chế độ máy bay và khi mạng bật, cả audio-only lẫn hình+tiếng đều phát, tua, tra và làm quiz mà không đổi lịch. Gói hỏng và xóa gói không làm mất thẻ. Bộ đếm OUTPUT đúng UID cho 316 gói ở đối chứng HTTPS và **0 gói** khi học với gói lúc mạng bật; không thu payload/app khác.

**G2 vẫn mở:** 30 chạm tới nghĩa và callback frame cho p95 **758,7875 ms** ở phép đúng APK CI, vượt 300 ms (15/30 mẫu vượt). Hai cặp đối chứng dùng build debug local, cùng APK instrumentation và đảo thứ tự: main 522,511 / 541,610 ms; PR #38 439,359 / 451,815 ms. PR giảm p95 83,152 và 89,795 ms, nhưng không giảm số mẫu trên 300 ms, và cả bốn lượt vẫn trượt ngưỡng. Số đo AVD không thay p95 UI hoặc biên loa trên Pad. Đây là snapshot debug để thử, không phải phát hành hoặc bản cập nhật được ký cho Pad.
