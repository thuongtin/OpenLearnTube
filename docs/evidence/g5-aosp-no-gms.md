# G5/F5: luồng học trên AOSP không có Google Play Services

**Đạt 4/4 pha trên APK CI nguyên bản, không đăng nhập và không có GMS.** Android 16/API 36 ARM64, ảnh hệ thống mặc định AOSP revision 2 (không phải ảnh Google APIs). PackageManager user 0 với tùy chọn gồm cả gói đã gỡ không có GMS, GSF, GSF Login hoặc Play Store cả trước lẫn sau. Sau setup, toàn bộ lần chạy thành công dùng ADB shell UID 2000, không root.

Nguồn: [APK CI PR #38](https://github.com/thuongtin/OpenLearnTube/actions/runs/47535691802/artifacts/15938369833), chung Git tree `f0baf487970e4305f09c8091e6e6328c0243426d` với main `c5ce144`. SHA-256 của app sau cài là `8414c137959f8fc5157582eb06ddd89ba2424c101a80c01d6c6e8325136bf138`; APK test sau cài khớp checksum riêng.

| Pha | Kết quả |
| --- | --- |
| HTTPS fixture dự án | Từ 0 lên 2 gói qua UI, mỗi gói EN/VI 3/3 cue. Đối chứng TrafficStats theo UID app: Rx 555.462, Tx 12.036 byte. |
| Sau mở lạnh, chế độ máy bay | Hai gói đều phát theo đúng loại track, tua/tra/lưu và quiz. Lịch ôn không đổi do quiz; Rx/Tx delta đều 0. |
| Sau mở lạnh, mạng bật | Hai gói vẫn học được; lịch ôn không đổi do quiz; Rx/Tx delta đều 0. |
| Gói hỏng, sau đó xóa gói | Không báo sẵn sàng; dữ liệu thẻ còn. |

Lệnh `./RUN_AOSP.sh 5696`: bốn instrumentation case báo `OK (1 test)`, wrapper exit 0. Đã tắt AVD riêng và xác nhận cấu hình máy bay trở về 0 trước khi dọn. Lượt setup gọi ADB root trước đó đứt kết nối trước khi cài APK; đã dọn riêng rồi chạy lại không root. Hai lượt không gộp. TrafficStats là delta byte trong cửa sổ đo, không phải packet capture. Phép này không thay thử YouTube/phụ đề live, đầu ra loa, Pad thật hoặc nghiên cứu người học.

Dấu vết biên bản cục bộ: SHA-256 của manifest `5709c3770de036993d529af7692aebcea34034254e50ede9ef0aea40cbdfa478`. Không đính kèm binary hay log thô.
