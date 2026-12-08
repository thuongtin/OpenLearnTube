# Công thức chuẩn bị F-Droid, chưa gửi duyệt

> **Ngày 08/12/2026, chủ sở hữu quyết định không gửi F-Droid** vì app chỉ dùng cá nhân. Công thức và các lượt kiểm dưới đây giữ làm tham khảo, không cập nhật tiếp; bản ký mới nhất ở [biên bản `d00a8cd`](../../docs/evidence/release-d00a8cd.md).

Công thức [metadata](metadata/org.openlearntube.android.yml) trỏ tới mã ứng dụng public tại [commit f29df8b](https://github.com/thuongtin/OpenLearnTube/commit/f29df8b806e1217a500e40a80ec731c2623667fd) trên main, không dùng APK đã ký của dự án, khóa riêng hoặc dịch vụ Google Play. VersionCode 1, 0.1.0-alpha, package org.openlearntube.android. Không lấy versionCode này để tự phát hành bản thay thế. Metadata EN/VI ở fastlane; [giấy phép và dữ liệu](../../docs/ATTRIBUTION.md) tách GPL của mã, CC BY-SA của từ điển, notice Flite/fixture. Nhãn NonFreeNet khai báo phụ thuộc YouTube cho phần mạng.

Đã thử lại 07/12/2026 trên Mac, fdroidserver 2.4.6, Gradle 8.13, JDK 17. Trong thư mục fdroiddata riêng, copy duy nhất tệp YAML vào metadata/. Dùng config danh mục và anti-feature của fdroiddata (lượt kiểm dùng `40eed57bcb910e4835d7cb8192275c91dfe9dc72`), đặt sdk_path và gradle cục bộ; không cần cấu hình phát hành hoặc ký.

```sh
fdroid lint org.openlearntube.android
fdroid rewritemeta -l org.openlearntube.android
fdroid scanner --exit-code org.openlearntube.android:1
fdroid build --test --stop --no-tarball --scan-binary org.openlearntube.android:1
```

### Tái lập APK (reproducible build)

- **Không có dịch vụ Google hay blob lạ trong cây phụ thuộc:** không Play Services, Firebase, quảng cáo hoặc analytics. Thư viện native duy nhất là `libandroidx.graphics.path.so` của AndroidX (Apache-2.0, từ Google Maven); F-Droid đã quét DEX và signing block ở các lượt trên.
- **Hai build sạch cùng commit trùng byte:** ngày 08/12/2026, hai clone mới ở hai đường dẫn khác nhau, `./gradlew --no-daemon --no-build-cache :app:assembleRelease` tại `a7c7734`, cho cùng APK unsigned SHA-256 `410d42a7f36858f26418802850e52c0fe908b8f5efb8744f1bd8346b2d28479a`, kể cả `assets/dexopt/baseline.prof`.
- **VCS info:** AGP 8.13 nhúng `META-INF/version-control-info.textproto` chứa SHA commit. Hai commit chỉ khác docs vẫn cho APK khác byte ở mục này. Theo [hướng dẫn Reproducible Builds của F-Droid](https://f-droid.org/docs/Reproducible_Builds/), giữ `vcsInfo` và luôn build bản ký từ cây sạch tại **đúng commit** ghim trong công thức; không tắt vcsInfo.
- **Dependency metadata:** khóa release được ký ngoài Gradle bằng `apksigner`, nên APK không có khối dependency info mã hóa của AGP. Nếu sau này thêm `signingConfig` vào Gradle, phải đặt `dependenciesInfo { includeInApk = false; includeInBundle = false }` trước.
- **Ký của nhà phát triển:** chưa dùng `Binaries:`/`AllowedAPKSigningKeys`, vì chưa có URL phát hành công khai. Khi có, chứng thư release ổn định của dự án là `e75399391448d7fdf99bd8baccebf27ee41c59cb2d46f309a573bdcc26a075a4`.
- **Ký giữ căn lề:** từ build-tools 35, `apksigner sign` mặc định ghi lại padding căn lề, nên F-Droid không chép được chữ ký sang APK unsigned của mình (apksigcopier báo không verify). Bản ký dành cho `Binaries:` phải dùng `apksigner sign --alignment-preserved`; đã đối chứng bằng khóa thử ở [biên bản `f29df8b`](../../docs/evidence/release-f29df8b.md). Bản ký `cee4012` và `f29df8b` hiện có chưa dùng cờ này. Vì không gửi F-Droid, việc ký lại với cờ này đã bỏ.

**Lượt kiểm từ `f29df8b`.** Bốn lệnh đều thoát 0, gồm quét DEX và signing block. APK unsigned SHA-256 `c09b8402019391bfc2ab7adc65263cbb8db5014b57ff99809ce3a4bb3b2f923c`, **trùng từng byte** với hai build Gradle sạch cùng commit. Bản ký bằng khóa release và diễn tập nâng cấp trên AVD ở [biên bản](../../docs/evidence/release-f29df8b.md). Chưa gửi duyệt.

**Lượt kiểm từ `30fa5ee`.** Lint, định dạng metadata, scanner và build có scan APK unsigned đều đạt; [checksum và đối chiếu asset](../../docs/evidence/handoff-30fa5ee.md).

**Lượt kiểm từ `52c6bdd`.** Cả bốn lệnh đạt trên pin mới; [checksum unsigned và đối chiếu 18 asset](../../docs/evidence/handoff-52c6bdd.md).

**Lượt kiểm từ `ab76cb3`.** Lint, rewritemeta, scanner và build có scan nhị phân đều thoát 0; 18/18 asset khớp cây mã và APK CI, gồm 7 notice phụ thuộc. APK unsigned SHA-256 `43f5ec699bd2c28e19ff0620e86240657c228c420c6cd58a5132fb483127d1f7`, chưa ký, cài hoặc gửi duyệt. [Biên bản](../../docs/evidence/handoff-ab76cb3.md).

**Lượt kiểm từ `a17d381`.** Lint, rewritemeta, scanner và build có scan nhị phân đều thoát 0. 18/18 asset khớp cây mã và APK CI. APK unsigned SHA-256 `0889b3f4ebebd829595462e583fcfa1c2a97189bdc5de302e9abfd675ada3e76`; không ký, cài hoặc gửi duyệt. [Biên bản](../../docs/evidence/handoff-a17d381.md).

**Lượt kiểm từ `60e70f7`.** Bốn lệnh đều thoát 0, gồm quét mã nguồn và APK. 18/18 asset giống cây mã và APK debug CI, gồm 7/7 notice phụ thuộc. Package, versionCode, minSdk/targetSdk giữ nguyên, tắt backup và không xin quyền micro. APK unsigned SHA-256 `ba0e04a261d2aa98d9cc376cf9cd736c68bd82839d57e10d9eeced919f2ceadd`. Không ký, cài hoặc gửi duyệt. [Biên bản](../../docs/evidence/handoff-60e70f7.md).

**Lượt kiểm từ `c9c40ac`.** Cả bốn lệnh đều thoát 0. Tất cả 18 asset nguồn, gồm 7 notice phụ thuộc, khớp byte với APK CI. Package và versionCode giữ nguyên, minSdk 24, targetSdk 35, tắt backup, không có quyền micro. APK unsigned SHA-256 `1d47e6aef9a4dc50a4fa6a0c1fb1f8acb5f122f680ab2c4254d4b2cdd648a1d4`. Không ký, cài hoặc gửi duyệt. [Biên bản](../../docs/evidence/handoff-f701d4e.md).

**Lượt kiểm từ `1c4a8ba`.** Cả bốn lệnh đều thoát 0, gồm quét nguồn và APK. APK unsigned `398a60952e214043e7626e2556cbade52292bfe37b05f96b210ffd69c0d84754`; 18/18 asset nguồn giống bản CI debug, gồm 7/7 notice phụ thuộc. Hai tệp baseline profile được sinh riêng ở bản unsigned. Vẫn versionCode 1; không ký, cài hoặc gửi duyệt. [Biên bản](../../docs/evidence/handoff-1c4a8ba.md).

**Lượt kiểm trước từ `8712fc1`.** Cả bốn lệnh thoát 0 với fdroidserver 2.4.6 và JDK 17. APK cục bộ unsigned: `ccd0dda7064ed84739c0a58a8f5550b8eb43ff1237910b0b0cd8f1b6520e46c5`. Bộ dựng checkout đúng commit và cây mã, giữ bài mẫu audio/video, TTML EN/VI và từ điển ngoại tuyến. Cả 7 văn bản giấy phép/thông báo phụ thuộc mới đều khớp byte với bản đối chiếu ở PR #119. Package và versionCode giữ nguyên, minSdk 24, targetSdk 35, tắt backup, không xin quyền micro. Không gửi duyệt, ký hoặc cài APK này.

**Đối chiếu build sạch cùng commit.** Gradle Home trống, JDK 17 và SDK 36: 137/137 tác vụ, 33 unit test đạt, một ca live opt-in bỏ qua; Android Lint không có lỗi. APK release unsigned từ Gradle và APK unsigned từ F-Droid khớp 18 asset nguồn, DEX và baseline profile sinh tự động. Chỉ nội dung mục `META-INF/version-control-info.textproto` khác trong ZIP; không tuyên bố hai APK giống từng byte.

**Lượt kiểm từ `51cf804`.** Cả bốn lệnh thoát 0, gồm quét nguồn và nhị phân. APK cục bộ unsigned: `29a73ad5f3ffb2caa54cd6b2ff17b398967a494ddd7dd44caee3c6e7b53a771e`. Khớp 5 asset với mã nguồn, minSdk 24, targetSdk 35. [Biên bản snapshot](../../docs/evidence/integrated-main-51cf804.md). Không đổi versionCode, không gửi duyệt hay phát hành.

**Lượt kiểm từ `efdea0e`.** Cả bốn lệnh thoát 0; build và quét nhị phân đạt. APK unsigned ở lượt này: `edcfb10489ab25398f13c4dcb33837ff8a4864157080575dd0360eead1fa64fd`. Cùng mã ứng dụng với snapshot kiểm thử `0e68dcb`; PR #103 chỉ thêm kiểm thử và tài liệu. Đủ năm asset, minSdk 24, targetSdk 35, không xin quyền micro, tắt backup. Chưa gửi duyệt.

**Lượt kiểm cũ từ `8e07c3b`.** Bốn lệnh trên đều thoát 0: lint, kiểm định dạng metadata, quét mã nguồn và build có quét APK. APK unsigned có package `org.openlearntube.android`, versionCode 1, minSdk 24, targetSdk 35. Năm asset bài mẫu/từ điển khớp mã nguồn; manifest không có quyền micro và tắt backup. SHA-256 build cục bộ: `99f28b5f31e46cc5b5e69cf0d0dfeb03017b43ca27c433e39534d4ebca7ff8ae`. Đây không phải bản ký của F-Droid và chưa gửi duyệt.

### Kết quả ở công thức trước

Ở `83be045`, bốn lệnh đạt, APK cục bộ unsigned có SHA-256 `60b52656bb1d19313afc65cc0061dbbe2748b98191937a1457fb291c61363176`.

Ở `08ce233`, cả bốn lệnh đều thoát 0. F-Droid checkout đúng SHA; công thức loại đúng một fixture androidTest trong checkout build riêng, không skip-scan, không scanignore và không xóa khỏi repo hoặc CI. Scanner mã nguồn và scan nhị phân (DEX và signing block) đạt. Kết quả **1 APK unsigned** với package `org.openlearntube.android`, versionCode 1, minSdk 24 và targetSdk 35; `apksigner verify` trả thiếu chữ ký như dự kiến. Đối chiếu byte với cây nguồn: đủ audio, video, TTML EN/VI và từ điển ngoại tuyến; không đóng fixture restore của instrumentation. Không cài bản unsigned để nghiệm thu thiết bị.

SHA-256 của APK unsigned do lượt build này tạo: `c3aab106934ecbb46e201247b1a5df7c41d4bd31b53b606823fe2d376c6b92f9`. Hash ghi nhận một lần build cục bộ, không phải build ký chính thức của F-Droid hoặc cam kết tái lập từng byte. Các mốc cũ: [b9b5b3d](../../docs/evidence/integrated-main-b9b5b3d.md); af5b8ed `f52a614704d2ba6e7cc58fa712ad29d97cabc491ed99c6ad1a255f5551549884`; 756369b `55055eaf7d9d7a272da1017d6ed7a4f1999fb83e9d1042e69b898ae494181022`; d537e58 `f588ab1abd42ed7fba49627af241e45556358b7295abf0672af7b2f9b6e9d9c3`; 06aaf9f `b06646ec43441da759c832b545596e7adf5c2dbc3db83e56fc6cc53726c0c147`.

Không submit, tạo tag, ký hay đăng APK. Theo [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/), lịch sử phát triển công khai thường cần ≥3 tháng trừ ngoại lệ; repo mới, chưa xác nhận ngoại lệ. Việc chấp thuận là quyết định riêng của F-Droid. Xem [build metadata reference](https://f-droid.org/en/docs/Build_Metadata_Reference/) khi đổi commit/toolchain.
