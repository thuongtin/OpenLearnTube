# Android 7: đối chứng AOSP không GMS trên CI

[PR #97](https://github.com/thuongtin/OpenLearnTube/pull/97) thêm lane Android 7/API 24 bằng ảnh AOSP mặc định để kiểm phiên bản Android tối thiểu mà không dựa vào Play Services. Đây là kiểm trên CI, không phải thử nghiệm điện thoại Android 7, TalkBack hay Xiaomi Pad Mini.

[Run 47680657399](https://github.com/thuongtin/OpenLearnTube/actions/runs/47680657399) ở HEAD `680c36bb1ae2bef241d688db6b26f682b4177825`: lane [AOSP API 24](https://github.com/thuongtin/OpenLearnTube/actions/runs/47680657399/job/146181916064) và lane [Google APIs API 24](https://github.com/thuongtin/OpenLearnTube/actions/runs/47680657399/job/146181916107) đều có kết quả JUnit **57/57**, dùng cùng app APK và APK instrumentation từ job build. Guest AOSP có fingerprint Android 7.0; kiểm riêng không có package Google Play Services, Play Store hay Google Messages. Package Manager, cài app, cài test và instrumentation đều thoát 0.

Lượt trước timeout khi chờ kết quả xác minh gói ở bước Thư viện mở lạnh. Test mới cuộn tới đúng nút của gói đã lưu trước khi đợi. Trên AVD ARM64 trước/sau đều 14/14 với cùng SHA ứng dụng; chưa tái hiện timeout x86_64 cũ tại chỗ. [Job API 36 chính thức](https://github.com/thuongtin/OpenLearnTube/actions/runs/47680657399/job/146181916138) ở commit mới ghi nhận nút đã hiển thị, gói đã sẵn sàng, một mục lịch sử và hai file gói được giữ; thẻ và lịch ôn đã xóa không xuất hiện lại.

14/14 job Android và Devin Review đạt ở đúng HEAD; không có thread mở. Merge tại [main `121d72f`](https://github.com/thuongtin/OpenLearnTube/commit/121d72fa250f5b036be2fdfb02b1bf1b6956aee5), CI tree và merge tree khớp `8ef193675f48e19e2745c2f84d7a54ded85d4415`. Không đổi mã sản phẩm, không tác động Pad.
