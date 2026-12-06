# OpenLearnTube #78: giữ dữ liệu khi cập nhật tại chỗ trên AVD

Ngày 06/12/2026 (+07). Bản cũ build sạch từ `main ae6ad0c`; bản mới là payload debug CI của [PR #78 tại fdb568e](https://github.com/thuongtin/OpenLearnTube/pull/78). Hai package đều `org.openlearntube.android`, versionCode 1. Ký lại bằng cùng một khóa dùng một lần chỉ cho phép thử, kiểm **508 mục ZIP không phải chữ ký** của payload CI khớp từng hash. APK sau ký lại không phải binary CI nguyên gốc và không liên quan khóa của Pad.

| Phép | Kết quả |
|---|---|
| Bản cũ | Tải hai gói fixture HTTPS bằng UI, mở lạnh chế độ máy bay, tra/lưu, chấm Nhớ và quiz. Đã có hai gói, một thẻ, một lịch và một sự kiện ôn. |
| Đối chứng khác chữ ký | Cài đè APK CI nguyên gốc thoát 1 với `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Hash APK đang cài và mọi snapshot dữ liệu không đổi. |
| Cập nhật cùng chữ ký | `adb install --no-incremental --user 0 -r` thành công, UID và ngày cài đầu giữ nguyên. Sau cập nhật và sau mở lạnh, checksum nội dung **8 bảng Room** (Bookmark trống), schema, hai manifest và hai tệp media trùng trước cập nhật; integrity và khóa ngoại đạt. |
| Học lại sau cập nhật | Vẫn chế độ máy bay. Mở đủ hai gói cũ, chọn đúng track audio/video, giữ 3 câu EN / 3 câu VI mỗi gói và tra được nghĩa. Quiz sai rồi đúng không đổi thẻ, lịch hoặc sự kiện ôn cũ. |

3/3 pha instrumentation đạt, AVD AOSP API 36 đã dọn. Không gỡ app, clear data, dùng SAF, đổi khóa thật, chạm Pad hay phát hành. Không suy bằng chứng này sang chữ ký khác hoặc dữ liệu cá nhân.
