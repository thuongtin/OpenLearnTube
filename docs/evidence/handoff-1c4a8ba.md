# Bàn giao alpha OpenLearnTube: 1c4a8ba

[PR #127](https://github.com/thuongtin/OpenLearnTube/pull/127) · [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47728706700) · [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47728706700/artifacts/16020543168) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47728706700/artifacts/16021097019).

Checkout để build: `1c4a8ba68b3582a10e63f9ca4652a0365bc38a7e` trên main. Cây Git `e940736d1ed5a002c286800bf86174af6d21dd84` trùng checkout CI `7bebd71cd4381d294076b5d1dedeaf5085027f47` và HEAD PR `45d468725525838a55683f688ede5b31443ec27f`. CI đạt 14/14 job trong lần chạy đầu; Android 7 AOSP đạt 65 ca, gồm 4 ca manifest. Devin đạt và không còn luồng review mở.

| Tệp | SHA-256 của APK, không phải ZIP |
|---|---|
| `app-debug.apk` | `044431f9bbae41400a3f9b2f77190a45816de61e1f5029f9c998ab20bc074167` |
| `app-debug-androidTest.apk` | `d5dfd3c3a90e2f69141c50798e832f03d4a1d05025de2898699c02333470e262` |
| APK unsigned F-Droid build cục bộ | `398a60952e214043e7626e2556cbade52292bfe37b05f96b210ffd69c0d84754` |

Hai APK CI có cùng chứng chỉ, hash của hai base APK sau cài trên cả hai AVD khớp bảng. Chỉ ghép cặp đúng run; bản unsigned không dùng để cài.

## Build và đóng gói

- Lệnh README hoàn tất từ checkout sạch với HOME và Gradle Home trống, JDK 17, SDK 36: 76/76 task chạy; 33 unit test đạt, một ca YouTube opt-in bỏ qua. Xác nhận lại lệnh trên cùng môi trường đã làm ấm thoát 0. Hai APK build tại chỗ không phải cặp APK CI.
- [Công thức F-Droid](../../packaging/fdroid/README.md) ghim cùng commit. Lint, kiểm định dạng metadata, quét nguồn và build có quét nhị phân đều thoát 0. 18 asset nguồn trùng byte so với APK CI, gồm 7 notice phụ thuộc; bản unsigned có thêm hai tệp baseline profile sinh khi build. Không ký, cài hoặc gửi duyệt.

## Hai lượt trên đúng APK CI

AOSP API 36 arm64, không GMS, mỗi lượt dùng AVD mới. Tải qua nút UI hai gói audio/video từ fixture HTTPS của dự án. Sau force-stop, hai gói đều phát, tua, tra, lưu, ôn và quiz được; thử gói thiếu file và xóa giữ thẻ/lịch. Lượt học từ gói khi bật mạng đếm IPv4+IPv6 theo UID app; lượt tải chứng minh bộ đếm có hoạt động.

| Lượt | Pha đạt | Đối chứng gói tin đi khi tải | Gói tin đi khi học offline có mạng | P95 tra tới callback frame, 30 từ |
|---|---:|---:|---:|---:|
| Có build khác chạy đồng thời trên host | 4/5 | 407 | 0 | 540,186 ms, vượt 300 ms |
| Lượt chẩn đoán sau khi dừng các build | 5/5 | 308 | 0 | 256,808584 ms, dưới 300 ms |

Giữ cả hai kết quả. Hai lượt không xác lập nguyên nhân chênh lệch và không chứng minh p95 trên Pad hoặc độ lệch âm thanh qua loa. Không gọi YouTube live trong hai lượt này. Đã dọn cả hai AVD; không cài/gỡ trên Pad, chưa phát hành và chưa có nhóm 5 người học đồng thuận.
