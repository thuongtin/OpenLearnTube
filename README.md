# OpenLearnTube

Ứng dụng Android học tiếng Anh theo câu cho người Việt. Không tài khoản, không Play Services. Mở một liên kết YouTube hoặc chọn **Học thử bài mẫu cục bộ**, bật Học, chạm từ, mở rộng thành cụm, chọn nghĩa rồi lưu. Từ Hôm nay, lật và chấm thẻ đến hạn. Thư viện quản lý thẻ, bài tải và lịch sử độc lập.

**Trạng thái:** bản alpha để kiểm thử, chưa nghiệm thu MVP. [PRD 2.0](docs/PRD-OpenLearnTube.md) · [G1-G6](docs/ACCEPTANCE.md) · [Ma trận phát hành](execution-notes.md) · [Kiến trúc](docs/ARCHITECTURE.md) · [Ghi công](docs/ATTRIBUTION.md).

**Tải để thử:** [APK debug khớp main af5b8ed](https://github.com/thuongtin/OpenLearnTube/actions/runs/47573441662/artifacts/15955197735) · [checksum và biên bản](docs/evidence/release-snapshot-af5b8ed.md). Có thể cần đăng nhập GitHub để tải artifact. Nếu artifact hết hạn, build lại từ commit cố định bên dưới; APK local có thể có checksum và chữ ký khác. Chỉ cài trên thiết bị thử được chọn; đây không phải bản cập nhật đã ký cho Pad. [Phép kiểm bảng tra](docs/evidence/g5-lookup-focus.md) · [snapshot lịch sử trước sửa d537e58](docs/evidence/build-snapshot-d537e58.md).

## Build và cài từ checkout sạch

Cần JDK 17, Android SDK platform 36, build-tools 35.0.0 và platform-tools. Đặt ANDROID_HOME và JAVA_HOME. Wrapper Gradle 8.13, AGP 8.13.2, Kotlin 2.1.0; minSdk 24, targetSdk 35. Lần đầu cần mạng tải plugin/dependency từ Google, Maven Central, JitPack. Từ điển nằm trong Git, không cần Git LFS hay tải thêm lúc cài.

```sh
# In a clean clone, select the source of this snapshot:
git fetch origin main
git switch --detach af5b8edadb70cb0737e4fe579cc8541d4e454eb5
./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest
shasum -a 256 app/build/outputs/apk/debug/app-debug.apk
adb devices -l
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s SERIAL shell am instrument -w org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
```

Chọn SERIAL của emulator riêng hoặc thiết bị đã đồng ý. Instrumentation tạo dữ liệu kiểm thử; không chạy trên sổ từ đang sử dụng. CI có lane thiết bị API 24, 35 và 36 và xuất APK + SHA256SUMS. Bản CI và local dùng debug key khác nhau; không mặc định cài đè hoặc xóa dữ liệu để đổi chữ ký.

## Spike online có chủ đích

```sh
OLT_LIVE=1 ./gradlew testDebugUnitTest --tests '*SourceLiveTest' --rerun-tasks
```

Đo kết quả search và khả năng lấy metadata/stream/TTML của 3 ID cố định, không thay được kiểm phát trên thiết bị. Khi nguồn lỗi, chọn thủ công thử lại, hoặc mở gói đã tải; app không tự chuyển danh tính. Chỉ tải nội dung bạn có quyền lưu. Xem ATTRIBUTION cho nguồn từ điển; tra cứu, ôn và quiz không gửi câu/từ lên mạng.

## Test ngoại tuyến qua ranh giới tiến trình

Trên AVD dành riêng, sau khi cài cả hai APK: đặt OLT_DISPOSABLE_AVD bằng đúng tên AVD và chạy tools/offline-emulator.sh emulator-PORT. Script tải HTTPS hai gói fixture do dự án sở hữu, bật máy bay, force-stop app rồi chạy kiểm phát/tra/lưu/ôn trong tiến trình mới. Script trả lại chế độ mạng ban đầu. Không chạy trên điện thoại thật.
