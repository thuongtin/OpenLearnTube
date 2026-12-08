# Chuẩn bị phát hành: build sạch `f29df8b`

Commit merge của [PR #159](https://github.com/thuongtin/OpenLearnTube/pull/159): `f29df8b806e1217a500e40a80ec731c2623667fd`. Ngày 08/12/2026, Mac, JDK 17, Gradle 8.13, AGP 8.13.2, build-tools 36.0.0. Không tạo tag, GitHub Release, không gửi F-Droid và không đăng APK. Không cài bản nào lên máy thật.

## Ba loại APK

| Loại | Nguồn | SHA-256 | Chữ ký |
|---|---|---|---|
| Release unsigned (cho F-Droid) | `:app:assembleRelease` từ clone sạch | `c09b8402019391bfc2ab7adc65263cbb8db5014b57ff99809ce3a4bb3b2f923c` | Không ký |
| Release ký | Ký đúng APK unsigned trên bằng khóa release ổn định, ngoài Gradle | `cb616d5ef2f83018ee52122edab57ce490a5d4bbad85fc99c89d421cf5517977` | Chứng thư `e75399391448d7fdf99bd8baccebf27ee41c59cb2d46f309a573bdcc26a075a4` |
| Debug | Không build trong lượt này | | Debug key, không dùng để phát hành |

Cả hai: package `org.openlearntube.android`, versionCode 1, versionName `0.1.0-alpha`, minSdk 24, targetSdk 35.

`apksigner verify --print-certs` trên bản ký: v1 false, v2 true, v3 true, v3.1 false, v4 false; một signer `CN=OpenLearnTube Android Release, O=OpenLearnTube`, RSA 4096, SHA-1 chứng thư `844aa9091fcc61362afdef05832faa3acd65bf1a`. Đây là cùng chứng thư với bản release `cee4012`. Khóa và mật khẩu nằm ngoài repo, không in hay sao chép trong lượt này.

## Build tái lập

Mỗi lượt: clone mới từ GitHub, `git checkout --detach f29df8b…`, rồi:

```sh
./gradlew --no-daemon --no-build-cache --console=plain :app:assembleRelease
shasum -a 256 app/build/outputs/apk/release/app-release-unsigned.apk
```

Hai clone ở hai đường dẫn khác nhau đều chạy 53/53 tác vụ, thoát 0 và cho cùng SHA-256 `c09b8402…`.

fdroidserver 2.4.6 với metadata ghim `f29df8b`: `lint`, `rewritemeta`, `scanner` và `build --test --stop --no-tarball --scan-binary` đều thoát 0. Bước build quét DEX và signing block đạt. APK unsigned do F-Droid build **trùng từng byte** với bản Gradle trên (`c09b8402…`).

## Diễn tập trên AVD dùng một lần

AVD API 36 (`google_apis`, arm64), tạo riêng cho lượt này và đã xóa sau đó; bật chế độ máy bay trước khi cài. Mọi lệnh adb chỉ định đúng serial emulator. Fixture khôi phục SHA-256 `f06a316a19eb8b61dc221f87fbc3b58857d1a8a874a20687b765a794531df62f`.

1. **Nâng cấp giữ dữ liệu:** cài APK release `cee4012` (`cdb552be4faf8dc1926a86988adada98fb3dd98a450cfda2203071b05ceb26af`), nhập fixture qua trình chọn tệp Android: biên nhận `[1, 1, 1, 1, 1, 1, 1, 0]`, digest khớp. `adb install -r` bản ký `cb616d5e…`: cùng appId, `firstInstallTime` giữ nguyên, `lastUpdateTime` đổi, chữ ký không đổi. Sau khi khởi động lại app, kiểm tra dữ liệu cho cùng biên nhận và digest khớp.
2. **Cài mới:** gỡ, cài lại bản ký `cb616d5e…`, versionCode 1, `firstInstallTime` mới.
3. **Khôi phục SAF trên bản cài mới:** nhập fixture được `[1, 1, 1, 1, 1, 1, 1, 0]`, kiểm tra lại khớp digest. Nút **Nghe nguồn** từ thẻ đã khôi phục mở bài mẫu "At the station", BUFFERING tại 3.000 ms rồi PLAYING tại 3.018 ms, trong cue 3.000-6.000 ms.

Khôi phục chỉ nhận thư viện trống. Nếu đã mở bài mẫu trước khi nhập, app từ chối với "Đã từ chối: dữ liệu đích không trống." Đây là đúng thiết kế ([LOCAL-RESTORE](../LOCAL-RESTORE.md)); lượt diễn tập xóa dữ liệu app trên AVD rồi nhập lại.

## Phát hiện: chữ ký nhà phát triển với F-Droid

F-Droid kiểm reproducible build có chữ ký nhà phát triển (`Binaries:` cùng `AllowedAPKSigningKeys`) bằng cách chép chữ ký từ APK của dự án sang APK unsigned F-Droid tự build, rồi verify. Thử bằng `fdroidserver.apksigcopier` với bản ký `cb616d5e…` và bản unsigned trùng byte: APK chép ra **không verify** (lệch digest `CHUNKED_SHA512`, offset ZIP lệch 8 byte).

Nguyên nhân: từ build-tools 35.0.0-rc1, `apksigner sign` mặc định ghi lại padding căn lề của mục ZIP, nên bản ký khác bản unsigned ở phần ngoài khối chữ ký. Xem [README apksigcopier](https://github.com/obfusk/apksigcopier) và [Reproducible Builds của F-Droid](https://f-droid.org/docs/Reproducible_Builds/). Đối chứng bằng một khóa thử dùng một lần (đã xóa): ký mặc định thì bản chép không verify; ký với `--alignment-preserved` thì bản chép trùng từng byte với bản ký và verify đạt.

Bản `cb616d5e…` vẫn hợp lệ để cài và nâng cấp, nhưng **không dùng được** cho đường `Binaries:`. Trước khi bật `Binaries:`, phải ký lại bằng `apksigner sign --alignment-preserved` (hoặc build-tools 34 trở xuống). Bản `cee4012` ký cùng cách nên cũng vậy.

## Còn mở cho F-Droid

- Ký lại với `--alignment-preserved` trước khi bật `Binaries:`/`AllowedAPKSigningKeys`.
- Fastlane chưa có icon và ảnh chụp màn hình. Video bài mẫu là test pattern, không hợp làm ảnh store.
- [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) thường cần lịch sử công khai từ 3 tháng.
- Chưa gửi duyệt; quyết định đưa vào kho là của F-Droid.
