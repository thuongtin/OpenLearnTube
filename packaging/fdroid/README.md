# Công thức chuẩn bị F-Droid, chưa gửi duyệt

Công thức [metadata](metadata/org.openlearntube.android.yml) trỏ tới mã ứng dụng public tại [main d537e58](https://github.com/thuongtin/OpenLearnTube/commit/d537e58a7002a5ebc34db471eead18db25abc463), không dùng APK đã ký của dự án, khóa riêng hoặc dịch vụ Google Play. VersionCode 1, 0.1.0-alpha, package org.openlearntube.android. Không lấy versionCode này để tự phát hành bản thay thế. Metadata EN/VI ở fastlane; [giấy phép và dữ liệu](../../docs/ATTRIBUTION.md) tách GPL của mã, CC BY-SA của từ điển, notice Flite/fixture. Nhãn NonFreeNet khai báo phụ thuộc YouTube cho phần mạng.

Đã thử 05/12/2026 trên Mac, fdroidserver 2.4.6, Gradle 8.13, JDK 17. Trong thư mục fdroiddata riêng, copy duy nhất tệp YAML vào metadata/. Dùng config danh mục và anti-feature của fdroiddata (lượt kiểm dùng `40eed57bcb910e4835d7cb8192275c91dfe9dc72`), đặt sdk_path và gradle cục bộ; không cần cấu hình phát hành hoặc ký.

```sh
fdroid lint org.openlearntube.android
fdroid rewritemeta -l org.openlearntube.android
fdroid scanner --exit-code org.openlearntube.android:1
fdroid build --test --stop --no-tarball --scan-binary org.openlearntube.android:1
```

Lint và scanner mã nguồn đạt. Lần quét đầu báo đúng test-only restore-golden.bin. Công thức loại đúng một fixture androidTest trong checkout build riêng; không skip-scan, không scanignore và không xóa khỏi repo/test CI. Lệnh build F-Droid cục bộ checkout lại đúng SHA, chạy scan và tạo 1 APK unsigned; scan bytecode và signing block không phát hiện lỗi. SHA-256 APK unsigned từ d537e58: `f588ab1abd42ed7fba49627af241e45556358b7295abf0672af7b2f9b6e9d9c3`. AAPT xác nhận package/version; apksigner báo thiếu chữ ký như dự kiến. Hash dưới đây chỉ dành cho **baseline lịch sử 06aaf9f**: `b06646ec43441da759c832b545596e7adf5c2dbc3db83e56fc6cc53726c0c147`. Không coi đây là build của hạ tầng F-Droid hoặc bằng chứng build tái lập từng byte.

Không submit, tạo tag, ký hay đăng APK. Theo [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/), lịch sử phát triển công khai thường cần ≥3 tháng trừ ngoại lệ; repo mới, chưa xác nhận ngoại lệ. Việc chấp thuận là quyết định riêng của F-Droid. Xem [build metadata reference](https://f-droid.org/en/docs/Build_Metadata_Reference/) khi đổi commit/toolchain.
