# Ứng viên cuối `1feabfe`: build sạch, luồng học trên AVD và Field QA

Mã ứng viên `1feabfed74025286fc9ed6bb977b8ecd577f08b1`, tức main sau PR #157. NewPipe Extractor `v0.27.1`. Chưa phát hành: không tag, không GitHub Release, không gửi F-Droid. Toàn bộ phép dưới đây chạy trên Mac và một AVD dùng một lần; không thao tác Pad, Pixel, A32 hay Boox. Không cài, gỡ hay ký lại bản chính trên thiết bị nào ngoài AVD đó.

## PR mở trước khi khóa

[#53](https://github.com/thuongtin/OpenLearnTube/pull/53), [#57](https://github.com/thuongtin/OpenLearnTube/pull/57) và [#61](https://github.com/thuongtin/OpenLearnTube/pull/61) đã đóng, mỗi PR có comment giải thích. #53: test xóa sổ từ qua cửa sổ Android thật đã có bản rộng hơn trên main (`743c3e9`). #57: tài liệu mở lạnh gói offline đã lỗi thời sau bản sửa mất verdict khi hai gói xác minh đồng thời (`6deb2e4`). #61: PR tự ghi chỉ để chẩn đoán, nguyên nhân đã sửa trên main và diff không còn áp sạch. Không merge PR nào.

## Build và test

JDK 17, Gradle 8.13, Android SDK build-tools 36.1.0.

| Phép | Kết quả |
|---|---|
| `./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest` trên worktree sạch | Đạt |
| Clone sạch, `--no-build-cache --no-daemon` cùng ba task trên | Đạt, 76/76 task chạy thật. Unit test: 37 ca, 0 lỗi, 1 bỏ qua (test live tùy chọn) |
| Clone Field QA, `--no-build-cache --no-daemon assembleDebug` | Đạt, 40/40 task chạy thật |
| `tools/device-suite-avd.sh` trên AVD Google APIs ARM64 API 36 | `OK (74 tests)`, 87,8 s |

Instrumentation dùng cặp APK build ở worktree (có cache Gradle). APK debug của worktree và của clone sạch cùng commit chỉ khác `classes3.dex` cùng chữ ký; chưa phân tích nguồn khác biệt này.

| Tệp | SHA-256 |
|---|---|
| APK Field QA, clone sạch | `9f8b099f779bed45ca439518044b99b6c7b5013c3c6b396f627a6d77301ea607` |
| APK debug, clone sạch | `57ffa8dd2dfffa5691093beba0c775c46ee556afe6635b9f24f3962368d59bed` |
| APK debug, worktree đã chạy instrumentation | `221cb154784106c99cdf310a20b81a5a498657831aa8cd0d19459effae115962` |
| APK instrumentation (worktree và clone sạch trùng byte) | `f8d19fbf6ff904f405d75f6d12b73608b34ef72c77cc9b853f15d902c3b6fb83` |

## Biến thể Field QA

Áp lên clone sạch đúng hai thay đổi, trùng blob với overlay của bộ G2 Field QA trước: `applicationIdSuffix = ".fieldqa"` cho bản debug và nhãn `OpenLearnTube Field QA`. Gói `org.openlearntube.android.fieldqa`, versionCode 1. Ký bằng debug keystore của máy build, chứng chỉ SHA-256 `4f20edbe56761fe9c7ae07a6400683ce5e226eae39803272bcb251e856441706`. Đối chiếu tệp APK Field QA G4 đang dùng cho Pad (`be95cf6b...`, đọc tệp trên Mac, không chạm Pad): cùng chứng chỉ, cùng gói, nên cài đè được mà không phải gỡ. Bản ứng viên không còn fixture G2/G4/chẩn đoán và lối vào bài HTTPS cố định của bộ G4.

## Luồng học thường trên AVD

Bài mẫu cục bộ "At the station", APK debug của worktree, đọc Room qua `run-as`.

| Bước | Quan sát | Kết quả |
|---|---|---|
| Chọn câu 0:03 và nghe | PLAYING từ 3.000 ms | Đạt |
| Lặp câu | Mẫu vị trí quay về 3.000 ms sau mỗi lần qua khoảng 5.945 đến 5.964 ms | Đạt |
| Nghe một lần | PAUSED tại 6.038 ms, câu vẫn chọn | Đạt |
| Tra `ticket` và lưu | Nghĩa chọn sẵn "Vé."; thẻ trỏ `sample-local`, cue 3.000 đến 6.000 ms, ký tự 19 đến 25, đến hạn hôm nay. Lưu lần hai không tạo thẻ trùng | Đạt |
| G6: quiz trả lời sai, Nghe mẫu | Nghe đúng câu 3.000 đến 6.036 ms; ReviewState không đổi, 0 ReviewEvent | Đạt |
| Nghe lại đoạn gốc từ thẻ ôn | Mở player tại đầu câu rồi phát liên tục, đúng hành vi đã nghiệm thu | Đạt |
| G3: chấm Nhớ | q=5, hạn +1 ngày, ease 2,5 lên 2,6, streak 1, một ReviewEvent | Đạt |
| Mở lạnh sau force-stop | "0 thẻ đến hạn · 1 lượt ôn", thẻ còn trong Sổ từ; Nghe nguồn vào đúng 3.000 ms | Đạt |
| Tải chỉ âm thanh | App báo đủ thành phần sau khi trên đĩa có `audio` 42.554 byte và `lesson.json` | Đạt |

Không tìm thấy lỗi làm mất thẻ, sai câu nguồn, báo tải sẵn sàng giả hay chặn học, nên ứng viên không có thay đổi mã so với main.

## Diễn tập nâng cấp Field QA trên AVD

Cài tệp G4 `be95cf6b...` trên AVD, tạo thẻ "apple" từ bài mẫu G2 dài 2:10 (cue 10.000 đến 14.000 ms), đánh dấu bài, rồi `adb install -r` bản ứng viên `9f8b099f...`, không gỡ, không xóa dữ liệu. appId và firstInstallTime giữ nguyên; thẻ, bookmark và vị trí bài còn đủ; màn Hôm nay hiện 1 thẻ đến hạn. Bài mẫu nạp lại lời 3 câu của mẫu 9 s thật.

**Lưu ý cho Pad:** fixture G2 dùng chung id `sample-local` với bài mẫu thật. Sau nâng cấp, Nghe nguồn ở thẻ tạo từ fixture tua tới 10.000 ms trên media 9 s, player dừng ở cuối bài (STOPPED 9.018 ms), không crash, không mất thẻ. Đây là hệ quả của fixture cũ, không phải lỗi bản chính; thẻ tạo từ fixture G2/G4 sẽ trỏ ra ngoài bài mẫu mới.

## Bài học công cụ trên AVD

- `uiautomator dump` báo `could not get idle state` khi player đang phát hoặc TextField có con trỏ nhấp nháy. Đây là giới hạn đã biết khi UI không bao giờ idle ([appium#9147](https://github.com/appium/appium/issues/9147)). Khi đó dùng `screencap` và tọa độ, hoặc dump lúc player dừng.
- `adb shell input tap` có khoảng bốn lần chạm vào dòng lời không tua; InputDispatcher có nhận sự kiện, DOWN và UP mang cùng thời điểm. Chuyển sang `input swipe x y x y 80` thì không gặp lại trong phần còn lại của phiên. Chưa tìm thấy nguồn xác nhận nguyên nhân và chưa đủ bằng chứng là lỗi app, nên không sửa mã; nếu tái phát với chạm tay thật mới mở điều tra.
- `dumpsys media_session` cập nhật vị trí theo sự kiện, không phải playhead live; lấy mẫu dày khi cần kiểm biên câu.

## Còn mở

Pad, máy thật, đo loa, G1/G2/G4/G5 trên Pad và nghiên cứu 5 người học không thuộc phép này. Bản ứng viên chưa cài lên Pad.
