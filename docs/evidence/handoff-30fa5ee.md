# Bàn giao alpha sau sửa focus bảng tra: 30fa5ee

Ứng viên này thay [snapshot 52c6bdd](handoff-52c6bdd.md) để thử bản sửa F3. Hai APK dưới đây do **cùng một job CI** tạo, không phải APK build trên main hay APK đã dùng trong phiên TalkBack. Chưa phát hành.

## Truy nguyên cặp APK

[PR #152](https://github.com/thuongtin/OpenLearnTube/pull/152) có HEAD `549d11226ca8173a47fb8aa930792d027e04c81d`, tree `c690a2785f2e5f097bd63a4f21f39feb1588b33f`. [Job build](https://github.com/thuongtin/OpenLearnTube/actions/runs/47822195124/job/146639270149) không checkout riêng HEAD này: nó checkout merge thử `76ba8eecd6ef6f3af31d61b4ad85a0540718274b` trên base `e329424`, đã gồm bàn giao #151. Checkout CI và main sau merge `30fa5ee550676db7af2991c758c8ec0cf15e05a3` có **cùng toàn cây Git** `7c1bcaf81320b01651e52e72f6b793780c17b618`. Vì vậy không cần build lại debug để thay cặp CI. [Run 47822195124](https://github.com/thuongtin/OpenLearnTube/actions/runs/47822195124) đạt 15/15 job ngay attempt 1.

| Tệp trong ZIP | SHA-256 sau giải nén | SHA-256 của ZIP tải từ CI |
|---|---|---|
| [app-debug.apk](https://github.com/thuongtin/OpenLearnTube/actions/runs/47822195124/artifacts/16061321278) | `cd219b338e5bbddf6b80bbfed4424c6529df8ce02954885f12a6e4f633cdab7e` | `a7168c52b84b89f8699f415b7aa8ee307cc9dde03269732382e9e81f4d71bb38` |
| [app-debug-androidTest.apk](https://github.com/thuongtin/OpenLearnTube/actions/runs/47822195124/artifacts/16060619052) | `5adeddf747838e7b3c8a89564314897f844217096d202f26267f94f1f0fb120a` | `6104796fa285a9dbab0d05842feda061e709d7523a9bff6412531a999ef608cd` |

Hai ZIP khớp digest GitHub. SHA256SUMS trong ZIP debug chỉ bao gồm app-debug.apk. `apksigner verify --print-certs` xác minh cả hai APK với cùng SHA-256 chứng thư debug `687f5a8a65bcd4f134c30e81882eedc714fc1e18f4f81627fff654bdedf16589`.

## Hồi quy F3: hai phép thử riêng

- **AVD Google APIs API 24 ARM64, 320×640 px, APK ký riêng.** Trước sửa, chạm từ ở màn Học làm editor tự lấy focus, mở IME và che nghĩa đầu dù các nghĩa đã nạp. Cùng cue sau sửa: cả mở lần đầu và mở lại đều thấy đủ 49 px của nghĩa đầu, offset 0, không tự mở IME; Lưu và Đóng vẫn hiện. Chạm editor chủ động vẫn nhập được. Cùng APK instrumentation kiểm trước sửa / ứng viên / cài lại trước sửa: **FAIL / PASS / FAIL**; ba ca nháp và chọn nghĩa riêng đạt. Không suy ra nguyên nhân của mọi timeout API 24.
- **AVD Google APIs API 36 ARM64, TalkBack 16, cỡ chữ 200%, offline.** Sau hai lần setup chưa tới bảng tra, một lượt riêng dùng APK build từ đúng main `30fa5ee`: SHA-256 `b7951b4316e6e7a0db9e5d186bf5867031183e400f46758b706a516bae8601a4` khớp trước và sau thử theo biên bản. Chạm đúp từ đưa tiêu điểm đọc đến heading; hai lần vuốt phải tới câu gốc rồi nghĩa đang chọn. Đóng khi giữ cùng cue trả tiêu điểm về nút từ. Mở lại, chọn editor, nhập qua hệ thống và Lưu ghi đúng một thẻ ở cue 3.000..6.000 ms. Đây là sự kiện accessibility focus, không phải thu âm TTS hay đo độ trễ.

Hai biên bản đã đối chiếu SHA-256 theo manifest bàn giao: API 24 `17c4df77f5e27460b9121a9c5f3daccfa1729dff14b44b566422d27798da9b54`; TalkBack `1c02ae6342a62d19c024d0e34dd38956681c7daa2e47e20d39b8f426e7ca7a20`. Không chạy lại hai phép này, không chuyển số liệu 7/7 của cặp APK #149 sang cặp #152. Chưa có kết luận G5 tổng thể, âm thanh, Pad hoặc người học từ những phép này.

## F-Droid cục bộ

[Công thức](../../packaging/fdroid/README.md) ghim đúng main trên. fdroidserver 2.4.6, Gradle 8.13, JDK 17: lint, rewritemeta, scanner và build --test có scan nhị phân đều thoát 0. APK unsigned có SHA-256 `a4d9a95eceb849b7a3e4576056debaed8d0906c255bb4e1bc7c108dcd5338e7a`; 18/18 asset nguồn khớp byte trong cả APK unsigned và APK debug CI. Chưa ký, cài hoặc gửi F-Droid.
