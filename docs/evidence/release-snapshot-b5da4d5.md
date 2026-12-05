# Snapshot kỹ thuật Android sau PR #28

**Bản debug để kiểm, chưa phát hành.** Main `b5da4d5c1a8b42a06c24300f6c80ad37371102b6` có cùng tree `7a3e8ad8258e801b6b35b26cb794adfbbedb7d82` với checkout CI `0b45721bde74739b5c36d2662344f849ec344433` của HEAD PR #28 `f7f1e09ea4d222649b527304bd3c9df1e1ee7b8a`. Trước merge, cả 10 job Android (gồm API 24/35/36 và process-loss), Devin Review đều đạt, không còn thread mở. Đọc lại main qua remote sau merge.

- [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47527195480/artifacts/15936060810): SHA-256 sau giải nén `a67144c66b4555d49f3b6d197a740f91de57e8f679112935720a6ca75857f6bb`.
- [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47527195480/artifacts/15936001001): SHA-256 sau giải nén `922f1e8f970feb0a614cac8f5696157d145d160be898e28fe30113139e25e6f3`.

ZIP tải về đều khớp SHA-256 của Actions; APK debug khớp thêm checksum trong ZIP. So toàn bộ 508 mục ZIP giải nén của APK debug với PR #27: không khác mục nào. Hai APK có chữ ký debug CI khác nhau, không dùng để cập nhật đè app hiện tại trên Pad.

[Ca G4 process-loss](g4-process-loss.md) cũng đạt trên x86_64 CI: staging 8.192 byte còn ngay sau khi dừng; mở lạnh tự dọn và giữ nguyên dữ liệu cũ; lần tải lại đủ 42.554 byte và học được trên tiến trình mới không có mạng. [Ca G1 màn hình AVD tắt](g1-screen-off-avd.md) kiểm bằng đúng APK CI của PR #27, không phải APK này hay bản đang cài Pad. Hai phép không thay nghiệm thu trên thiết bị tham chiếu hoặc nghiên cứu người học.
