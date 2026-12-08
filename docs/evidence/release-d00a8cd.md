# Bản release ký `d00a8cd`, sửa luồng TalkBack theo phiên Pad

Commit merge của [PR #164](https://github.com/thuongtin/OpenLearnTube/pull/164): `d00a8cd518f5767e2ca5c83082a967db4b5ac5d7`. Ngày 08/12/2026, Mac, JDK 17, Gradle 8.13, AGP 8.13.2, build-tools 36.1.0. Không tạo tag hay GitHub Release, không gửi F-Droid và không đăng APK. Không cài bản nào lên máy thật.

## Phạm vi thay đổi

Hai PR app sau [`2ca6736`](release-2ca6736.md), cả hai chỉ sửa trợ năng:

- [PR #163](https://github.com/thuongtin/OpenLearnTube/pull/163) (`e2b8f35`): chữ trong nút bị tắt cũng báo `disabled` cho accessibility, nút "Học gói" của gói hỏng có `stateDescription` là dòng trạng thái. Lỗi tìm ra ở [phiên Pad `1feabfe`](pad-gates-1feabfe-e2b8f35.md#g45-gói-hỏng).
- [PR #164](https://github.com/thuongtin/OpenLearnTube/pull/164) (`d00a8cd`): sửa các lỗi tìm ra ở [phiên TalkBack trên Pad `e2b8f35`](g5-pad-talkback-e2b8f35.md). Chi tiết từng lỗi, cách sửa và test hồi quy ở [G5: sửa luồng TalkBack](g5-talkback-flow-fixes.md). Từ `e2b8f35` tới `d00a8cd`: 14 tệp, +626/-85 dòng (5 tệp mã app, 6 tệp androidTest, 1 unit test, 2 tài liệu).

Không đổi dữ liệu học, SM-2 hay lịch ôn. Thay đổi hành vi duy nhất ngoài semantics: khi bật khám phá bằng chạm, chạm dòng phụ đề phát câu đó một lần rồi dừng; không có trình đọc màn hình thì vẫn phát liên tục như cũ.

PR #164 merge sau CI [48018642477](https://github.com/thuongtin/OpenLearnTube/actions/runs/48018642477) đạt 15/15 job trên head `5ce3dc4`, Devin Review không còn finding và 0 thread mở. Một finding Devin "Lookup returns focus to the wrong word" đã sửa ở `f262b97` kèm test hồi quy.

## Kiểm thử trước khi build

| Phép | Kết quả |
|---|---|
| `assembleDebug assembleDebugAndroidTest testDebugUnitTest` trên head `5ce3dc4` | Đạt; unit 39 ca, 0 fail |
| Instrumentation đầy đủ, AVD API 36 `google_apis` arm64 dùng một lần, sau `pm clear` | `OK (78 tests)` |
| `tools/device-suite-avd.sh`, AVD API 24 `google_apis` arm64 dùng một lần | `OK (78 tests)` |

## APK

| Loại | Nguồn | SHA-256 | Byte |
|---|---|---|---|
| Release unsigned | `:app:assembleRelease` từ clone sạch, 53/53 tác vụ | `c80d8a5d86531893a84ed7f5e89eb8dc890a13be12f9e31ab5cb43538cb2e9ec` | 17831057 |
| Release ký | Ký đúng APK unsigned trên bằng khóa release ổn định, ngoài Gradle | `2edbf8a06eaf0ad3cf9351f93d637b234aff204fd3784413ba592d700bc38e31` | 17883616 |
| Field QA | Clone sạch khác + overlay Field QA cũ (trùng từng byte), `:app:assembleDebug`, 40/40 tác vụ | `fd96391cc05129ddf6e522ce7277685bd6d9b006e7db0fbff9be4381cd7cc146` | 21935334 |

Release: package `org.openlearntube.android`, versionCode 1, versionName `0.1.0-alpha`, minSdk 24, targetSdk 35. Field QA: package `org.openlearntube.android.fieldqa`, nhãn `OpenLearnTube Field QA`, debuggable. Hai APK release có kích thước trùng bản `e2b8f35` do padding căn lề của zip; nội dung khác ở `classes5.dex` (mã app, 5866416 so với 5844488 byte).

`apksigner verify --print-certs` trên bản ký: v1 false, v2 true, v3 true, v3.1 false, v4 false. Có một signer `CN=OpenLearnTube Android Release, O=OpenLearnTube`, RSA 4096, chứng thư SHA-256 `e75399391448d7fdf99bd8baccebf27ee41c59cb2d46f309a573bdcc26a075a4`, cùng chứng thư với `cee4012`, `f29df8b`, `2ca6736` và `e2b8f35`. Ký bằng helper gốc của chủ sở hữu; khóa và mật khẩu nằm ngoài repo, không bị in hay sao chép. Field QA ký debug, chứng thư `4f20edbe56761fe9c7ae07a6400683ce5e226eae39803272bcb251e856441706`, trùng Field QA `1feabfe` và `e2b8f35`.

## Diễn tập nâng cấp trên AVD

AVD API 36 (`google_apis`, arm64) được tạo riêng rồi xóa sau lượt chạy. Chế độ máy bay bật trước khi cài, mọi lệnh adb chỉ định đúng serial emulator và kiểm tên AVD. Fixture khôi phục có SHA-256 `f06a316a19eb8b61dc221f87fbc3b58857d1a8a874a20687b765a794531df62f`.

1. **Release từ `e2b8f35`** (`56c9511e…`): nhập fixture qua trình chọn tệp Android, biên nhận `[1, 1, 1, 1, 1, 1, 1, 0]`, digest khớp. Sau `adb install -r` bản ký `2edbf8a0…`, base.apk đúng hash, appId và `firstInstallTime` giữ nguyên, `lastUpdateTime` đổi, chữ ký không đổi. Khởi động lại app rồi kiểm tra dữ liệu: cùng biên nhận, digest khớp.
2. Trên bản ký mới, tab "Thư viện" đang mở báo `selected=true` qua accessibility, "Hôm nay" và "Tìm" báo `selected=false`.
3. **Field QA từ `e2b8f35`** (`81f3a14b…`): nhập fixture, digest khớp. Nâng cấp lên `fd96391c…`: appId, `firstInstallTime` và chữ ký giữ nguyên, vẫn debuggable. Sau khi khởi động lại, kiểm tra dữ liệu vẫn khớp digest.

## Chưa đo

- Bản sửa của PR #164 chưa được kiểm lại trên Pad với TalkBack thật; kết quả ở trên là trên AVD dùng một lần và CI.
- Chưa nghe bằng tai nội dung TalkBack đọc; test chỉ bắt sự kiện `TYPE_ANNOUNCEMENT` và kiểm cây trợ năng.
- Chủ sở hữu chưa tự kiểm TalkBack khoảng 5 phút trên Pad.
- Themed icon trên màn hình chính.
- Chưa cài bản `d00a8cd` nào lên máy thật.
