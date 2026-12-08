# Bản release ký `2ca6736`, có launcher icon

Commit merge của [PR #161](https://github.com/thuongtin/OpenLearnTube/pull/161): `2ca673668f40a2354c71d6ddfd45bd782e242303`. Ngày 08/12/2026, Mac, JDK 17, Gradle 8.13, AGP 8.13.2, build-tools 36.0.0. Không tạo tag hay GitHub Release, không gửi F-Droid và không đăng APK. Không cài bản nào lên máy thật.

## Phạm vi thay đổi

PR #161 thêm adaptive icon gốc: foreground, background và monochrome đều là vector, có mipmap vector cho API 24-25, kèm `android:icon` và `android:roundIcon` trong manifest. Fastlane có `icon.png` 512x512 vẽ từ cùng thiết kế, không có ảnh chụp màn hình. Từ `1feabfe` và từ `f29df8b` tới `2ca6736`, phần app chỉ đổi 9 tệp manifest và resource icon, không có tệp Kotlin hay Gradle nào. Vì vậy hành vi đã ghi ở [ứng viên `1feabfe`](candidate-1feabfe.md) vẫn áp dụng.

## APK

| Loại | Nguồn | SHA-256 |
|---|---|---|
| Release unsigned | `:app:assembleRelease` từ một clone sạch | `1191706a88db0b685b52da70d99e33b0243b8f12446b482e107c9f3d0fb001c8` |
| Release ký | Ký đúng APK unsigned trên bằng khóa release ổn định, ngoài Gradle | `2d7f4ccae4eb8c79345fa6b7b5937fbee18d4b83cfea6f6b42d6dc784b19fccf` |

Cả hai: package `org.openlearntube.android`, versionCode 1, versionName `0.1.0-alpha`, minSdk 24, targetSdk 35. Bản unsigned chỉ build một lần để tham chiếu; lượt này không chạy fdroidserver.

`apksigner verify --print-certs` trên bản ký: v1 false, v2 true, v3 true, v3.1 false, v4 false. Có một signer `CN=OpenLearnTube Android Release, O=OpenLearnTube`, RSA 4096, chứng thư SHA-256 `e75399391448d7fdf99bd8baccebf27ee41c59cb2d46f309a573bdcc26a075a4`. Đây là cùng chứng thư với bản release `cee4012` và `f29df8b`. Ký bằng helper gốc của chủ sở hữu; khóa và mật khẩu nằm ngoài repo, không bị in hay sao chép.

## Diễn tập nâng cấp trên AVD

AVD API 36 (`google_apis`, arm64) được tạo riêng rồi xóa sau lượt chạy. Chế độ máy bay bật trước khi cài, và mọi lệnh adb chỉ định đúng serial emulator. Fixture khôi phục có SHA-256 `f06a316a19eb8b61dc221f87fbc3b58857d1a8a874a20687b765a794531df62f`.

1. **Từ `cee4012`** (`cdb552be4faf8dc1926a86988adada98fb3dd98a450cfda2203071b05ceb26af`): nhập fixture qua trình chọn tệp Android, biên nhận `[1, 1, 1, 1, 1, 1, 1, 0]`, digest khớp. Sau `adb install -r` bản ký `2d7f4cca…`, appId và `firstInstallTime` giữ nguyên, `lastUpdateTime` đổi, chữ ký không đổi. Khởi động lại app rồi kiểm tra dữ liệu: cùng biên nhận, digest khớp.
2. **Từ `f29df8b`** (`cb616d5ef2f83018ee52122edab57ce490a5d4bbad85fc99c89d421cf5517977`): cài trên app sạch rồi nhập fixture, digest khớp. Nâng cấp lên `2d7f4cca…`: appId, `firstInstallTime` và chữ ký giữ nguyên. Sau khi khởi động lại, kiểm tra dữ liệu vẫn khớp digest.
3. Sau nâng cấp, ngăn kéo ứng dụng hiện icon mới thay cho icon mặc định. Chưa kiểm themed icon trên màn hình chính.

## Quyết định của chủ sở hữu

App chỉ dùng cá nhân nên không gửi F-Droid. Việc ký lại với `--alignment-preserved` cho đường `Binaries:` ([phát hiện ở `f29df8b`](release-f29df8b.md#phát-hiện-chữ-ký-nhà-phát-triển-với-f-droid)) và ảnh chụp fastlane đều đã bỏ. Công thức F-Droid trong `packaging/fdroid/` vẫn ghim `f29df8b` như lượt trước và chỉ giữ làm tham khảo.
