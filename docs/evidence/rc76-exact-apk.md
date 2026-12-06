# Ứng viên c6b0576: APK CI, học offline, Android 15 và F-Droid

[PR #76](https://github.com/thuongtin/OpenLearnTube/pull/76) chưa merge. [Android CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47617062047) đạt 13/13 job; Devin ghi bỏ qua review do hết credits. Job build checkout `01568ec4434de411636b38e6342ec6028fc37a1f`, có cây `29b0bd8418f1958caf844fb09c985270f4ece901` trùng HEAD `c6b0576dd5cd1ea783ba6b15bbacbc29e2927b33`. Trên CI x86_64, phép quiz HTTP 410 lấy link mới và dừng tại 6.021 ms với biên câu 6.000 ms.

## Khớp bản đã cài, AOSP API 36 ARM64

[APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47617062047/artifacts/15973644176) có SHA-256 `2fad698c7191084a8079620c01bfc81c39c8b667889339ffd6a0e9e8f86569f4` sau giải nén; [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47617062047/artifacts/15973723673) là `e72b7ee560565858ac652f12ae92ac3a2df7b6ff3f13ae66401271d31b6b8ec8`. So sánh APK trên host, byte kéo lại từ AVD và SHA đọc trong AVD: khớp cả hai. AVD không có GMS, GSF, GSF Login hoặc Play Store.

- **5/5 pha đạt.** Tải gói audio và video có audio bằng nút UI, sau mở lạnh chế độ máy bay cả hai phát từ file, tua, tra, lưu, ôn và quiz; quiz không đổi lịch. File audio bị thiếu chặn đúng nút, xóa gói giữ thẻ.
- Lúc tải HTTPS có 374 packet đi từ UID app; khi bật mạng lại và chỉ học gói cục bộ, **0 packet đi** qua cả IPv4 và IPv6 từ cùng UID. Không thu nội dung gói tin.
- 30 lượt chọn từ trên AVD: p95 chọn tới frame bảng nghĩa **227,624 ms**, không thay đo G2 trên thiết bị tham chiếu. Fixture HTTPS không phải YouTube live, không phải phiên 5 người học. AVD đã dọn.

## Nhánh kiểm bố cục riêng

[API 35 x86_64 của PR #74](https://github.com/thuongtin/OpenLearnTube/actions/runs/47616052654/job/145977082241) từng ghi nút mở rộng cụm mất vùng chạm trong lúc IME đang mở, sau khi một lần đọc thấy kích thước khác 0. APK CI của chính PR #74 qua ca này trên ARM64 API 35 ở 320×640 dp, và qua trên AOSP API 36 ở chữ 100% và 200%. Probe test riêng có chạm để mở bàn phím thật: xác nhận IME hiện, nút bị cắt ở đáy cuộn, sau cuộn có vùng chạm và chọn/lưu cụm thành công. Không tái hiện lần chuyển sau khi đã đo của CI; chưa kết luận lỗi mã app. API 35 của ứng viên PR #76 đạt.

## Công thức F-Droid, cục bộ

Bản sao riêng của công thức ghim `c6b0576`; lint, kiểm format, build và quét APK đạt. APK unsigned SHA-256 `b2466b8f6750bc741a1c9b15124dfafd5d8ddf9b2952b6af3688163c6eef0b0a`; package và minSdk/targetSdk đúng. Mẫu audio/video, TTML EN/VI và dữ liệu từ điển trong APK khớp byte cây nguồn. Không ký, nộp F-Droid hoặc phát hành. Không thay app/dữ liệu trên Pad.
