# Snapshot Android b6a4192: Android Share và mốc xem

Nguồn `main b6a4192bd64deaf2d379560b3140b42757c581b6`, Git tree `25cd8ea1087eb9c7c0b2df10cded0bb7273ad402`, bằng toàn bộ cây tại HEAD `6345f4d8cdfbd21d8603aadc101103db96260100` của [PR #41](https://github.com/thuongtin/OpenLearnTube/pull/41). [Run 47540939204](https://github.com/thuongtin/OpenLearnTube/actions/runs/47540939204) có 11/11 job đạt và Devin không còn luồng review mở đúng HEAD trước merge.

- [APK debug, artifact 15941850957](https://github.com/thuongtin/OpenLearnTube/actions/runs/47540939204/artifacts/15941850957): SHA-256 của `app-debug.apk` sau giải nén là `28ecb14e6d422f70e409f0b1f483cf27258c1c836578cfb479c38a7e3744328b`.
- [Instrumentation, artifact 15942055006](https://github.com/thuongtin/OpenLearnTube/actions/runs/47540939204/artifacts/15942055006): SHA-256 `69b2e7ff2c0698d0c9d955a543ded40c3022e1dbbcc4d24dd24987fee0c322ab` của `app-debug-androidTest.apk`.

Đối chiếu hash cả hai APK đã cài trên AVD AOSP API 36 ARM64, không có GMS, GSF hay Play Store. Sau khi bật máy bay, chạy **6/6 ca**: hai ca Share UI, ba ca quyền sở hữu request và ca hủy mở bài trước bước chấp nhận. Thử mở từ cue 3.000 ms khi lịch sử đang ở 6.700 ms; link không hợp lệ đến khi ghi phụ đề. Bản cũ ghi thành 3.000 ms dù không đổi video. Bản sửa giữ 6.700 ms, player cũ và thông báo của link mới. Xem [biên bản hồi quy](f1-android-share-routing.md).

Đây là APK debug thử nghiệm, không phải cập nhật bản chính trên Pad. Không thay bằng chứng live, âm thanh vật lý, G6 ngày thứ hai hay thử với người học.
