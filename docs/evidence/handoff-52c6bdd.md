# Bàn giao alpha sau thay đổi màn Học: 52c6bdd

[PR #149](https://github.com/thuongtin/OpenLearnTube/pull/149) · [CI, 15/15 job sau retry](https://github.com/thuongtin/OpenLearnTube/actions/runs/47816589277) · [ZIP debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47816589277/artifacts/16058751228) · [ZIP instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47816589277/artifacts/16058876323). Đây là cặp APK debug để thử, không phải bản phát hành.

## Nguồn của hai APK

[Job tạo cả hai ZIP](https://github.com/thuongtin/OpenLearnTube/actions/runs/47816589277/job/146627798579) checkout `ec517b5d8f9fd060a25b03283bbb7b8970745cc1`. Checkout này và HEAD PR `546d949616fb7389ac9a236e828f406796536b00` có cùng cây Git `22a6685fb0a5a7cca6eb24ebae993d53fc9fdfee`. Main tích hợp `52c6bdd242655ef378d0a0e8068b7e9f634c2280` có cây **khác**, `44729cb4bde3baf91432fe6d9d4c8c981fbb8c89`.

`git diff --name-only ec517b5 52c6bdd` chỉ trả về `docs/ACCEPTANCE.md`, `docs/evidence/g1-turner-live-cs50.md` và `execution-notes.md` do [PR #150](https://github.com/thuongtin/OpenLearnTube/pull/150) đã tích hợp trước. Mã app, test, asset, Gradle và workflow không đổi. Không gán hai APK cho một lượt CI trên main.

| Tệp | SHA-256 sau giải nén |
|---|---|
| app-debug.apk | `7fbd3b0da6d7ddd81529db37ea73461bbf8ee557eacf244cfd34cfcd44339cd6` |
| app-debug-androidTest.apk | `ec373150417a05a73f6e7e0010f4352f666cb0d652fb2a789397086d2eec96c0` |

Hai ZIP tải từ run khớp digest GitHub: debug `ae77f891f015aaeaf0826f3706bd34a36d4b2e60e4d75eed269d28ae5376a6f8`, instrumentation `688c33de7965db3b2920aa868a93bf9a54bd769dfb441aca2380a9abb14f68ae`. File SHA256SUMS trong ZIP debug chỉ kiểm APK debug. Cả hai APK qua `apksigner verify --print-certs` với cùng SHA-256 chứng thư công khai `711befae219fea727d922e6fe75b986dc0d4c68c56d1302d86664f15ebc4eb81`.

## Build sạch và phạm vi kiểm thử

Clone sạch tại main đã ghim, JDK 17, SDK 36, wrapper Gradle 8.13, AGP 8.13.2. Chạy `./gradlew --offline --no-build-cache clean assembleDebug assembleDebugAndroidTest testDebugUnitTest` dùng dependency cache có sẵn: 76 tác vụ chạy, 1 up-to-date; 36 unit test đạt, 1 live opt-in bỏ qua. Không coi APK local là APK CI.

Lượt AVD API 36 đã ghi ở PR #149: hash cặp đã cài trùng hai dòng trên, 7/7 ca chọn lọc về thứ tự câu, nháp, tra, lưu, ôn và quiz đạt. [Ảnh và phạm vi các phép bố cục riêng](item-232/README.md). CI Google APIs API 24 có 15/74 lỗi lượt đầu, đạt 74/74 khi chạy lại riêng job trên cùng mã; không suy nguyên nhân chung. Không lặp AVD hoặc YouTube để lập biên bản này.

[Hai phiên CS50 trên Pad](g1-turner-live-cs50.md) thuộc QA cũ, không ghép thời lượng của phiên trước với xác nhận nghe của phiên sau. Không cài snapshot này lên Pad; không có phép nghe mới, đo p95 trên Pad, Field QA hoặc nghiên cứu với người học. [Các gate còn mở](../ACCEPTANCE.md).

**F-Droid cục bộ:** fdroidserver 2.4.6, Gradle 8.13 và JDK 17: lint, rewritemeta, scanner và build --test có scan nhị phân đều thoát 0. APK unsigned SHA-256 `401f14c10b3ac08c7cb96842dc36861cd859905e43e0d1b7566f2ab3115e32ea`. Cả 18 asset nguồn (gồm 7 notice phụ thuộc) khớp byte trong APK unsigned và APK debug CI. Không ký, cài hoặc gửi duyệt.
