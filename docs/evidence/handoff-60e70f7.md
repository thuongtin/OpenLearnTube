# Bàn giao alpha OpenLearnTube: 60e70f7

[PR #133](https://github.com/thuongtin/OpenLearnTube/pull/133) · [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47746623010) · [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47746623010/artifacts/16028875574) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47746623010/artifacts/16028865620).

Checkout để build: `60e70f7d6d5144ab71fe3a3d247add21e74ebbac`. Cây Git `2861886816c89a3bc8d10ddc64a0c0477b4eac06` giống HEAD PR `76a111c465f4645a5ee9eccb497d7982a47b5eb6` và checkout CI `7e585b0044bcf41acaf53bc449b8beb88c5c3ed1`. Android CI đạt 14/14 ngay lượt đầu, Devin không có finding và không còn thread mở.

| Tệp | SHA-256 của APK sau giải nén, không phải hash ZIP |
|---|---|
| Debug CI | `d4cedf1a01eefe180aaf31080c021743df8dda0d214b1a228be991cfccfc1f81` |
| AndroidTest CI | `76a6db77e6554e6918ed988245676e2d86fb8a5029533e5394d8f5e9a1218d71` |
| F-Droid unsigned cục bộ | `ba0e04a261d2aa98d9cc376cf9cd736c68bd82839d57e10d9eeced919f2ceadd` |

Hai APK CI cùng một run, cùng chứng chỉ debug. Không trộn APK instrumentation khác chữ ký. Dùng emulator riêng hoặc thiết bị thử đã được đồng ý; bản debug không dùng cập nhật bản chính trên Pad.

## Kiểm thử trên bản này

- Checkout sạch đúng HEAD, JDK 17 và SDK 36: build offline với cache dependency sẵn có, tắt Gradle build cache, **76/76 tác vụ**, 34 unit test đạt và một ca live opt-in bỏ qua. Hai lần build cục bộ có hash khác; không tuyên bố build tái lập byte.
- Ca F1 mới: bản gốc trả null khi URL bài viết đứng trước link video. Bản sửa chọn video YouTube hợp lệ đầu tiên. **3/3** ca Android Share trên AVD API 36 không mạng đạt, gồm mở và phát gói audio fixture từ intent nhiều URL.
- Trên **đúng APK CI**, kiểm một Android Share tới ứng dụng với URL khác trước video cố định `UF8uR6Z6KLc`. Base APK cài trên AOSP API 36 khớp SHA-256, không GMS, không có gói offline. MediaSession PLAYING tiến từ 0 đến 88.376 ms; Room ghi đúng ID và tiến từ 174 đến 91.073 ms; có AudioTrack đang chạy của đúng UID/PID. Không bật phụ đề. Probe không chuẩn hóa tên SurfaceFlinger layer nên không đếm được khung hình, không coi số 0 là video không có hình. Không đo tiếng ở loa; không phát lại chỉ để lấp thiếu số đo. Lượt tiền kiểm trước đó chưa có route mạng mặc định và chưa gửi Share; lượt đo chờ route, không đổi cấu hình mạng. Cả hai AVD đã dọn.

## F-Droid

Metadata pin chính xác `60e70f7`. fdroidserver 2.4.6: lint, rewritemeta, scanner và build với scan nhị phân đều thoát 0. APK cục bộ chưa ký; package/versionCode là `org.openlearntube.android`/1, minSdk 24, targetSdk 35. Tắt backup, không xin micro. 18/18 asset, gồm 7 notice phụ thuộc, khớp nguồn và APK CI. Không cài, ký, gửi duyệt hoặc phát hành bản này.

## Giới hạn nghiệm thu

[Bản trước `f701d4e`](handoff-f701d4e.md) lưu bằng chứng riêng về luồng học YouTube có phụ đề, tra/lưu/ôn/về câu và tải hai gói qua UI để học sau mở lạnh mất mạng. Không gán lại các phép đo đó làm lượt chạy trên `60e70f7`. Xem [ma trận](../ACCEPTANCE.md) cho các phép Pad G1/G2/G4/G5 còn mở, [G6 hai ngày kỹ thuật trên AVD](g6-real-calendar-avd.md), và [phiếu nghiên cứu](../FIELD-TEST.md) cho 5 người học đồng thuận chưa thực hiện. Một phép Android Share trên AVD không thay phiên Pad hay nghiên cứu.
