# APK debug bàn giao ngày 05/12/2026

**Bản để cài thử:** [tải OpenLearnTube-debug từ GitHub Actions](https://github.com/thuongtin/OpenLearnTube/actions/runs/47494667338/artifacts/15922370738). Giải nén rồi kiểm **app-debug.apk**, không dùng checksum ZIP cho APK. Gói `org.openlearntube.android`, bản `0.1.0-alpha` (1), minSdk 24, targetSdk 35. Đây là snapshot kỹ thuật, không phải release hay bản nâng cấp giữ dữ liệu trên Pad.

### Lấy và kiểm đúng file

GitHub yêu cầu đăng nhập để tải artifact. Run [47494667338](https://github.com/thuongtin/OpenLearnTube/actions/runs/47494667338) báo artifact hết hạn lúc **07:33:42 UTC ngày 05/03/2027**. Dùng một thư mục mới:

```sh
gh run download 47494667338 -R thuongtin/OpenLearnTube -n OpenLearnTube-debug -D ./olt-d537e58
cd ./olt-d537e58
printf '%s  app-debug.apk\n' 58e4a62f86fbcedc43c2d718e1c81af90d945c67a30b73626a865a6ee27150fa | shasum -a 256 -c -
shasum -a 256 -c SHA256SUMS
```

Cả hai phép kiểm phải báo `app-debug.apk: OK`. SHA-256 của **ZIP** đã tải riêng là `039c3a93bba47bcb91df6f11359a8d011299e227efb50b45f362da4c4740b66c`, khớp digest của Actions. Khi artifact hết hạn, có thể build lại từ commit bên dưới; đừng dùng hash APK CI để xác nhận file build mới.

### Tại sao dùng artifact của PR #10 cho snapshot main?

| Nguồn | Git commit |
|---|---|
| [Main đã merge](https://github.com/thuongtin/OpenLearnTube/commit/d537e58a7002a5ebc34db471eead18db25abc463) | `d537e58a7002a5ebc34db471eead18db25abc463` |
| HEAD của [PR #10](https://github.com/thuongtin/OpenLearnTube/pull/10) | `7b23f76b1562836e3b6968c170fb11636f876e41` |
| Checkout thực tại bước actions/checkout của [job build](https://github.com/thuongtin/OpenLearnTube/actions/runs/47494667338/job/145594957889) | `c05c170eb08a585f786fca3779117cb59ceaccda` (merge thử của CI) |

Cả ba commit trỏ tới **cùng toàn bộ Git tree** `165f39cfca4c4f451d14375ed0d86af70d233916`: đối chiếu `git rev-parse 'COMMIT^{tree}'` hoặc trường `tree.sha` của GitHub Git commits API. Run là sự kiện pull_request, không phải push trên main. Cả 9 job đạt. Mốc đóng gói là main trong bảng; commit gần nhất sửa mã trong `app/src/main` hoặc `app/build.gradle.kts` là `d27b699`. Thay đổi tài liệu hoặc pin metadata sau mốc này không tạo ra APK mới.

### Kiểm độc lập

| Phép kiểm | Kết quả |
|---|---|
| Clone riêng, detached HEAD tại main trong bảng; Git sạch trước/sau | JDK 17, Gradle 8.13: `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest` đạt với cache dependency có sẵn. 11 unit test đạt, 1 live opt-in bỏ qua. SHA-256 debug **local**: `449866bc1f84a00df7edcd1461a069788c0d4adf1a1429a5075343caf90d9b35`. |
| Manifest và chữ ký APK | AAPT xác nhận cùng package/version/SDK, launcher `org.openlearntube.MainActivity`. Cả hai APK qua apksigner verify; SHA-256 cert debug CI `0cf30692fd3f65955a652841fc3189a7751600e7753456c44e07e680f5de341f` khác cert local `4f20edbe56761fe9c7ae07a6400683ce5e226eae39803272bcb251e856441706`. Không suy ra build giống từng byte hoặc nâng cấp tại chỗ được. |
| Cài mới chính APK **CI** | AVD riêng API 36 arm64, user 0 chưa có package. Install Success; SHA-256 của base.apk đã cài khớp hash APK CI ở trên. Mở launcher: Status ok, COLD, 1.083 ms; UI có “Hôm nay”, “Học thử bài mẫu cục bộ”, “Quiz từ câu đã lưu”, 0 thẻ đến hạn. Đã dọn AVD này. |
| [Công thức F-Droid](../../packaging/fdroid/README.md) pin cùng main | fdroidserver build và scan thực trên Mac. APK **unsigned**, không phải APK để cài bên trên. |

Không chạy lại các ca người học hoặc thiết bị thật cho lần đóng gói này. Các gate và phần còn thiếu nằm trong [ma trận](../../execution-notes.md).
