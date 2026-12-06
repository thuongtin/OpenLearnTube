# Snapshot 985c9b8: tải đủ, treo ca mở gói sau mở lạnh

Dùng đúng [APK CI PR #54](https://github.com/thuongtin/OpenLearnTube/actions/runs/47579273519/artifacts/15957935537), đọc lại hash sau cài: `def7aa710e217b615ef3e3ea8f82ffeee70dc0fbd76a6effc21d90b91ae0c41e`. APK test `1613421475cd14cf9671c96e025f89cc511567d00101ca351ff6fdfc069ec189`. Cây mã `f903c1e40f313d84dc5a3a1958f74d59fd89c276` khớp checkout thực tế của CI và main sau merge.

AOSP API 36 arm64 không GMS. Pha tải qua UI thực từ fixture HTTPS đạt, có cả gói audio và video có tiếng, mỗi gói 3 cue EN + 3 VI. Đối chứng UID: 308 packet đi. Sau bật máy bay và force-stop, pha học mở lạnh nhìn thấy hai action “Học gói” trong cây semantics nhưng action được chọn không bật trong 30 giây. `ReleaseJourneyTest.studyAfterRestart:99`, exit 1. Những pha sau chưa chạy, không lấy kết quả p95 hay absence-of-network từ snapshot trước coi là kết quả của lượt này.

Lệnh `./RUN_EXACT_APK.sh 5626`; AVD riêng đã dọn. Ca gói cache/hỏng/khôi phục ở viewport và sáu ca Thư viện đạt trong chạy riêng trên cùng APK, không thay cho ca lỗi mở lạnh. Chưa xác định lỗi ứng dụng hay điều kiện thao tác test; fixture hợp lệ trong pha tải không chứng minh thao tác mở lạnh đã thành công. Không chạm Pad, không phát hành.

**Đối chứng có chẩn đoán:** build debug cục bộ từ cùng mã app, chỉ đổi APK instrumentation để quan sát điều kiện trước nút. Lượt này đạt 5/5 pha; ở cả airplane và connected, trước lần mở đầu đã có hai nút bật với vùng chạm dương. Học gói cục bộ khi có mạng: 0 packet đi theo UID. Không tái hiện ca lỗi từ chính binary CI, chưa xác định nguyên nhân và không hủy kết quả fail trước đó.

**Một lần lặp đúng cặp APK CI:** AVD mới, hash cả hai APK trên thiết bị khớp lượt fail, không đổi mã hoặc test. Đạt 5/5 pha, học ngoại tuyến mở lạnh được cả hai gói; 0 packet đi khi học offline có mạng và p95 bảng tra 248,731 ms (30 lượt). Vậy đã có **một fail và một pass với cùng binary**, riêng bản có thêm chẩn đoán cũng pass. Giữ hiện tượng mở lạnh ở trạng thái cần điều tra, không nới timeout, không coi kết quả AVD là nghiệm thu Pad.
