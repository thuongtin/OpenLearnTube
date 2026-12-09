# CI API 24: Google Messages chiếm input

**Triệu chứng.** Ở PR #171, job `device (24)` (ảnh Google APIs, reactivecircus/android-emulator-runner) lỗi ba lần liên tiếp trong run 48185810763, trong khi cùng ảnh trên `main` (run 48177589298, 48180918996) và PR #172 đạt trong khoảng 4 phút.

| Lượt | Kết quả | Dấu vết trong `device-suite-evidence/` |
|---|---|---|
| 1 | 7 ca UI lỗi cửa sổ/input | `guest-crash.log`: Google Messages `RejectedExecutionException` khoảng 10 giây sau boot |
| 2 | Treo sau `SessionTest` khoảng 49 phút, phải hủy | Job device không có `timeout-minutes`, mặc định GitHub là 6 giờ |
| 3 | Giống lượt 1 | Messages crash lúc 00:29:18; `guest-system.log`: `Timeout executing service ... StickerSyncService`; `windows=[3/2:com.android.systemui, 3/1:android, active:1:android]` |

**Nguyên nhân.** Hộp thoại crash/ANR của một app hệ thống trong guest giữ focus, nên ca UI của OpenLearnTube không nhận input. App không dùng Messages; lỗi phụ thuộc thời điểm boot, không phụ thuộc mã PR.

**Cách chặn.** `tools/device-suite-avd.sh` (nhánh không phải AOSP) trước khi cài APK:

- `pm disable-user --user 0 com.google.android.apps.messaging` nếu gói có mặt;
- `settings put global hide_error_dialogs 1` (khóa global ẩn của AOSP, không chắc có hiệu lực trên API 24 nên chỉ là lớp phụ);
- broadcast `CLOSE_SYSTEM_DIALOGS`.

Mỗi bước là best effort, lệnh và đầu ra được ghi vào `device-suite-evidence/guest-quiet.txt`; kết quả pass/fail vẫn do suite quyết định. Job `device` có `timeout-minutes: 30` để guest treo thì fail sớm thay vì giữ runner 6 giờ.

**Bài học.** Lỗi CI lặp lại cùng dạng thì đọc artifact `guest-crash.log` và `guest-system.log` trước khi chạy lại; ba lần rerun mù không thêm thông tin.

## API 35: bàn phím hiện muộn khi guest vừa boot

Run 48197822076 (PR #173, lượt 1): `device (35)` lỗi 1/94 ở `AdaptiveFrameUiTest.crossingCompactWidthKeepsThePageState` vì không thấy `navigation-bar` ngay sau khi đổi về 400 dp. Đây là test đầu tiên sau boot, `guest-system.log` có Gboard khởi động và `mem-pressure-event`. Thanh điều hướng cố ý tránh chỗ khi bàn phím mở, nên bàn phím hiện muộn làm assert tức thời thất bại. Lần lỗi trước của `device (35)` (run 48101050901) là test khác. Test nay chờ tối đa 5 giây cho khung đúng sau mỗi lần đổi kích thước; vẫn fail nếu khung không bao giờ xuất hiện.
