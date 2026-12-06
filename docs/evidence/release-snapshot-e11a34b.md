# Snapshot e11a34b: hai gói học trên AVD màn hình nhỏ

- [PR #58](https://github.com/thuongtin/OpenLearnTube/pull/58) merge tại `e11a34bf72f0b68918c7574ce39b099f2852a5f7`. Cây mã `c96229cf24a7ab695fa3a2affd8eb658b8e085f0` trùng checkout kiểm tra của CI. Đúng HEAD: 13/13 job Android đạt, Devin không finding, không còn thread mở.
- [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47584626121/artifacts/15959623996): SHA-256 `f5e3868847d55a5d66b7e5b9c28a7bd2f833807974548db2a9007b355efadcea`. [APK kiểm thử CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47584626121/artifacts/15960250409): SHA-256 `3d05d3d464be738b3bbea0a74772aa796ec2eb1e302124ad2724a09837f14dbd`. Cả hai hash khớp sau khi cài trên AVD.
- AOSP API 36 arm64, không GMS, viewport 320 × 480 dp. [Harness](../../tools/release-journey-avd.sh) chạy đủ **5/5 pha**, exit 0. Tải qua UI cả gói audio và video có tiếng từ fixture HTTPS; mở lạnh trong chế độ máy bay, tìm câu, tra/lưu, ôn và quiz. Kết quả tiếp theo: học gói cục bộ khi mạng bật; kiểm gói hỏng hoặc đã xóa mà không mất thẻ; đo 30 lượt tra tới frame bảng nghĩa trong viewport với **p95 194,859 ms**.
- Đối chứng HTTPS ghi 223 gói IPv4 + IPv6 đi từ UID app. Pha học gói cục bộ khi mạng bật ghi **0 gói đi** từ cùng UID. Đã xóa AVD riêng.
- Hai ca intermittent trước đây có gói hợp lệ nhưng nút chưa bật; chưa có nguyên nhân đã xác minh. Hai job x86_64 mới ở đúng HEAD và lượt AVD màn hình nhỏ đều đạt với test nguyên gốc. Bộ đếm I/O thử nghiệm chỉ có ở đối chứng cục bộ, không có trong PR này và chưa quan sát được timeout.
- Đây là kết quả fixture trên AVD; không thay cho luồng phụ đề YouTube live, nghiệm thu Pad hoặc thử người học. Không có phát hành mới.

## Build F-Droid cục bộ

Thử đúng commit `e11a34bf72f0b68918c7574ce39b099f2852a5f7` bằng pin trên bản sao. F-Droid lint, kiểm định dạng metadata, scanner nguồn, build và scan APK đều đạt. Một APK unsigned, package `org.openlearntube.android`, versionCode 1, minSdk 24, targetSdk 35; SHA-256 `ff2563997dec14c3ac7a7360eaab98527b597b793e3c281e8e12f5e52feefe3b`. Audio, video, TTML EN/VI và từ điển khớp byte cây nguồn. Pin trong repo giữ nguyên. Không cài, ký hoặc gửi duyệt bản này.

## Hồi quy sau snapshot

- [PR #60](https://github.com/thuongtin/OpenLearnTube/pull/60) chỉ đổi test tra cụm. Trên API 35, phép đối chứng tạo vùng chạm rỗng, cuộn thật rồi chạm và xác nhận lưu đúng cụm. CI API 24 đạt 37 bài gồm ca tra cụm, cả 13 job Android đạt. Mã APK ứng dụng không đổi khi merge `ae6ad0c`; chưa khẳng định vì sao lượt API 24 cũ bị lỗi.
- [Draft #61](https://github.com/thuongtin/OpenLearnTube/pull/61) bắt lại lỗi process-loss trên CI x86_64. Nút gói video hiện rõ (cao 36 px) nhưng vẫn báo đang kiểm tra; trước khi test đọc đối chứng, manifest mở/đóng 1/1, media 2/2. Đọc đối chứng trả dữ liệu hợp lệ. Như vậy lỗi không chỉ do nút khuất hoặc chưa đọc file; chưa chứng minh verdict đã được trả và hiển thị bởi đúng hàng. Phép này để chẩn đoán, không phải bản sửa G4.
