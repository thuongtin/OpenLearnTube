# OpenLearnTube

Ứng dụng Android học tiếng Anh theo câu cho người Việt. Không tài khoản, không Play Services. Mở một liên kết YouTube hoặc chọn **Học thử bài mẫu cục bộ**, bật Học, chạm từ, mở rộng thành cụm, chọn nghĩa rồi lưu. Từ Hôm nay, lật và chấm thẻ đến hạn. Thư viện quản lý thẻ, bài tải và lịch sử độc lập.

**Trạng thái:** bản alpha `0.1.0-alpha` (versionCode 1) để kiểm thử, **chưa nghiệm thu MVP và chưa phát hành công khai**: chưa có tag, GitHub Release hay bản trên F-Droid. [PRD 2.0](docs/PRD-OpenLearnTube.md) · [G1-G6](docs/ACCEPTANCE.md) · [Ma trận phát hành](execution-notes.md) · [Kiến trúc](docs/ARCHITECTURE.md) · [Ghi công](docs/ATTRIBUTION.md) · [Công thức F-Droid](packaging/fdroid/README.md).

## Tính năng

- **Xem và tiếp tục:** tìm video, mở liên kết hoặc nhận Android Share; phát nền với điều khiển hệ thống; mở lại đúng vị trí.
- **Học theo câu:** chạm dòng phụ đề để nghe đúng một câu rồi dừng. Bật **Liên tục** để phát tiếp, hoặc chọn **Lặp câu**, đổi tốc độ, ẩn lời để tự nghe; dòng tiếng Việt khi có track phù hợp.
- **Tra và lưu:** từ điển Anh-Việt đóng gói trong APK, tra ngay cả khi không có mạng; lưu từ hoặc cụm cùng câu, nguồn và mốc phát.
- **Sổ từ và ôn:** lịch SM-2 (Quên/Khó/Nhớ), nút **Nghe nguồn** trở về đúng câu gốc; quiz điền từ không làm đổi lịch ôn.
- **Gói bài offline:** tải chỉ âm thanh hoặc video có tiếng kèm lời EN (và VI nếu có), kiểm đủ thành phần trước khi báo sẵn sàng; học được sau khi khởi động lại ở chế độ máy bay.
- **Phụ đề trên máy (tùy chọn):** bật ở trang **Phụ đề trên máy** và tải model Cohere Transcribe 2.0 Nano một lần (505 MB, hoặc 284 MB trên máy ít RAM). Bài không có lời EN được model nghe và viết lời EN, gắn nhãn **tạo trên máy**, chính tả kiểu Mỹ. Bài có lời EN được thêm thời gian từng từ, nên từ đang nói sáng lên trong câu và transcript khi phát. Chạy hoàn toàn trên máy, mỗi lúc một việc, có thông báo tiến độ và nút Hủy.
- **Khôi phục dữ liệu học cục bộ:** nhập bản sao qua trình chọn tệp Android, xem [LOCAL-RESTORE](docs/LOCAL-RESTORE.md).

## Cài đặt

Hiện chưa có kênh phát hành công khai. Ba loại APK có mục đích khác nhau, đừng trộn lẫn:

| Loại | Package | Chữ ký | Dùng cho |
| --- | --- | --- | --- |
| **Debug** (`app-debug.apk`, CI hoặc build cục bộ) | `org.openlearntube.android` | Debug key của máy build hoặc runner CI | Kiểm thử, instrumentation trên AVD hoặc máy thử đã được đồng ý |
| **Release unsigned** (`app-release-unsigned.apk`) | `org.openlearntube.android` | Không ký, Android từ chối cài | Đối chiếu với bản build của F-Droid; F-Droid tự ký bằng khóa của F-Droid |
| **Release ký** | `org.openlearntube.android` | Khóa release ổn định của dự án, giữ riêng | Bản cài thử không debuggable; chỉ phân phối qua kênh được duyệt |

Android chỉ cho cập nhật tại chỗ khi APK mới **cùng chữ ký** với bản đã cài. Bản debug, bản ký khóa dự án và bản F-Droid đều khác chữ ký nhau. Nếu `adb install -r` báo `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, hãy dừng: **đừng gỡ bản cũ** để cài bản khác chữ ký, vì gỡ sẽ xóa thẻ, lịch ôn và gói bài. Muốn đổi kênh, sao lưu dữ liệu trước và diễn tập khôi phục trên máy thử.

Với APK nhận được ngoài cửa hàng, kiểm SHA-256 và chữ ký trước khi cài:

```sh
shasum -a 256 OpenLearnTube.apk
"$ANDROID_HOME"/build-tools/35.0.0/apksigner verify --print-certs OpenLearnTube.apk
adb devices -l
adb -s SERIAL install -r OpenLearnTube.apk
```

Yêu cầu Android 7.0 (API 24) trở lên, không cần Google Play Services.

## Build từ checkout sạch

Cần JDK 17, Android SDK platform 36, build-tools 35.0.0 và platform-tools. Đặt `ANDROID_HOME` và `JAVA_HOME`. Wrapper Gradle 8.13, AGP 8.13.2, Kotlin 2.1.0; minSdk 24, targetSdk 35. Lần đầu cần mạng tải plugin/dependency từ Google, Maven Central, JitPack. Từ điển nằm trong Git, không cần Git LFS hay tải thêm lúc cài.

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 17)   # macOS; on Linux point to a JDK 17
export ANDROID_HOME=$HOME/Library/Android/sdk       # or your SDK path
git clone https://github.com/thuongtin/OpenLearnTube.git && cd OpenLearnTube
git switch --detach COMMIT_SHA                      # pin the exact commit you verify
./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest
shasum -a 256 app/build/outputs/apk/debug/app-debug.apk
```

### Release unsigned và tự ký

```sh
./gradlew --no-build-cache :app:assembleRelease
shasum -a 256 app/build/outputs/apk/release/app-release-unsigned.apk
```

Gradle không chứa cấu hình ký release, không có khóa hay mật khẩu trong repo. Để có bản cài được, ký APK unsigned bằng keystore **của bạn** (APK từ AGP đã zipalign; `--alignment-preserved` giữ nguyên căn lề để chữ ký chép được sang bản build lại của F-Droid; không ký v4):

```sh
apksigner sign --ks /path/to/your.keystore --ks-key-alias YOUR_ALIAS \
  --alignment-preserved --v4-signing-enabled false --out OpenLearnTube-signed.apk \
  app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --print-certs OpenLearnTube-signed.apk
```

Bản tự ký này khác chữ ký với mọi bản khác, nên không cập nhật đè lên chúng được (xem mục Cài đặt). Không commit keystore, mật khẩu hoặc tệp `keystore.properties`.

### Instrumentation trên AVD

Dùng emulator riêng hoặc thiết bị thử đã được đồng ý, luôn kiểm model và serial trước khi cài. Những lệnh sau dành cho **hai APK build cùng một lượt trên máy này**, trong AVD dùng một lần:

```sh
adb devices -l
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s SERIAL shell am instrument -w org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
```

Instrumentation tạo dữ liệu kiểm thử; không chạy trên sổ từ đang sử dụng. Không trộn APK CI với APK instrumentation cục bộ; nếu Android từ chối vì khác chữ ký thì dừng, không gỡ hoặc xóa dữ liệu để cài đè. CI kiểm API 24, 35 và 36.

#### Khi test thiết bị chập chờn

Ghi nhận từ đợt sửa giao diện tháng 12/2026 (PR #185 đến #194). Trước khi chạy lại một job đỏ, đọc log để phân biệt hai loại:

- **Hạ tầng**: `DeadSystemException` hoặc `INSTRUMENTATION_ABORTED: System has crashed`, `Error reading Zip content` khi tải SDK, `adb` từ chối kết nối. Không liên quan mã, chạy lại job.
- **Test đọc dữ liệu quá sớm**: trang Kênh, Từ vựng và Ôn tập đọc Room ngoài khung hình của test. Dùng `waitUntil` cho tới khi nút cần bấm hiện ra và bật được (ví dụ nút `Làm mới` chỉ bật khi danh sách đã nạp xong), thay vì assert ngay lần compose đầu. Trong `LazyColumn`, mục dưới màn hình chưa được compose: cuộn bằng `performScrollToNode` bên trong `waitUntil`.
- **Bàn phím che nút**: emulator CI cỡ 320x640 dp; sau khi gõ chữ, bàn phím có thể che `Kiểm tra` và cú chạm giả lập rơi vào bàn phím. Kích hoạt bằng `performSemanticsAction(SemanticsActions.OnClick)` như dịch vụ trợ năng, không dùng `performClick`.
- Tái hiện cửa sổ nhỏ trên AVD cục bộ bằng `adb -s SERIAL shell wm size 900x1800`, chạy xong thì `wm size reset`.

Một lỗi chỉ đỏ một lần và pass khi chạy lại hai lần liên tiếp trên AVD cục bộ thì ghi vào biên bản PR kèm tên test, API và commit. Lỗi lặp lại lần thứ hai thì sửa test theo các mục trên, không tăng timeout cho qua.

### Kiểm APK tải từ CI

Chọn ZIP debug và ZIP instrumentation **cùng một CI run**, rồi giải nén vào chung một thư mục mới. Snapshot alpha đã ghi biên bản: [APK debug CI cho `30fa5ee`](https://github.com/thuongtin/OpenLearnTube/actions/runs/47822195124/artifacts/16061321278) ([checksum và biên bản](docs/evidence/handoff-30fa5ee.md); có thể cần đăng nhập GitHub). Tính SHA-256 của hai APK đã giải nén:

```sh
shasum -a 256 app-debug.apk app-debug-androidTest.apk
```

Chỉ cài khi cả hai hash khớp từng dòng tương ứng trong bảng **SHA-256 sau giải nén** của biên bản. Nếu chỉ cần APK debug, chạy `shasum -a 256 -c SHA256SUMS` trong thư mục giải nén ZIP debug. File này không bao gồm APK instrumentation. Nếu artifact hết hạn, build lại từ commit trong biên bản; APK local có thể có checksum và chữ ký khác.

## F-Droid

[Công thức F-Droid](packaging/fdroid/README.md) build từ mã nguồn, không dùng APK hay khóa của dự án; mô tả EN/VI và changelog ở [`fastlane/metadata/android`](fastlane/metadata/android). Anti-feature **NonFreeNet**: tìm kiếm và phát trực tuyến dựa vào YouTube; bài mẫu, gói đã tải, tra từ và ôn chạy được khi không có mạng. Không có thư viện Google Play Services, Firebase, quảng cáo hay analytics. Chưa gửi duyệt; quyết định đưa vào kho là của F-Droid.

## Giới hạn đã biết

- **Nguồn YouTube không ổn định theo thời gian:** NewPipeExtractor ghim `v0.27.1`. YouTube có thể đổi cách trả dữ liệu; khi đó tìm kiếm, phát hoặc lấy phụ đề có thể lỗi đến khi nâng Extractor. App báo lỗi nguồn và cho thử lại, không tự đổi danh tính.
- **Phụ đề phụ thuộc video:** không phải video nào cũng có lời EN; thiếu EN thì vẫn xem được nhưng không học theo câu, trừ khi bạn bật và tự bấm tạo phụ đề trên máy. App không tự dịch và không tự chạy nhận dạng giọng nói. Lời do model viết có thể sai; tốc độ phụ thuộc CPU, và job tạm nghỉ khi máy nóng.
- **Chưa nghiệm thu trọn PRD:** các gate G1, G2, G4, G5 còn phép đo trên máy thật và G6 còn nghiên cứu người học; xem [ma trận nghiệm thu](docs/ACCEPTANCE.md). Độ trễ tra từ và biên âm thanh chưa được đo trên thiết bị tham chiếu.
- **Ghi chú và thẻ:** chạm từ, chọn Gợi ý thẻ ngoại tuyến hoặc mở Trợ giảng AI để xin gợi ý. Duyệt bản nháp, áp dụng, chỉnh nghĩa và ghi chú rồi chọn Lưu từ và câu. Tìm lại ghi chú ở sổ từ hoặc lật thẻ khi ôn.
- **So giọng:** mở bài đã tải, chạm từ, chọn So giọng theo câu để xem biên độ và cao độ. Ghi tối đa 20 giây trong RAM. Bật lưu trong bảng so giọng để nghe lại theo câu, xóa từng bản hoặc mọi bài. Đóng bảng sẽ tắt lưu. Bản ghi chỉ được gửi đi khi bạn chọn nhận xét bằng Gemini bên dưới. Đây không phải điểm phát âm. Tùy chọn dùng khóa Gemini của bạn: đọc câu mẫu bằng gemini-3.8-flash-lite-tts (audio lưu trong cache, nghe lại không tốn phí) và nhận xét bản ghi bằng gemini-3.5-flash-lite, chỉ để tham khảo, có đồng ý riêng trước khi gửi giọng. Luyện nói trực tiếp bằng gemini-live-1: hội thoại về câu đang học, cần đồng ý riêng mỗi lần mở, tự kết thúc sau 5 phút, dừng khi rời màn hình. Không đồng bộ đám mây, không thông báo nhắc ôn. Dữ liệu chỉ nằm trên máy; khôi phục cục bộ không bao gồm gói media hay cài đặt.
- **Chỉ từ điển Anh-Việt**, chạy hoàn toàn trong máy; không có VI→EN.

## Quyền riêng tư

- Không tài khoản, không telemetry, không quảng cáo do app chèn, không Google Play Services hay YouTube Official API.
- Quyền Android: `INTERNET`, `ACCESS_NETWORK_STATE`, dịch vụ nền phát media và xử lý phụ đề, `WAKE_LOCK`, và `POST_NOTIFICATIONS` (Android 13 trở lên, chỉ hỏi khi bạn bắt đầu tạo phụ đề trên máy hoặc bằng Gemini, để hiện tiến độ; từ chối thì job vẫn chạy). Chỉ xin RECORD_AUDIO khi bạn bấm ghi. Không xin vị trí, danh bạ hay quyền đọc toàn bộ bộ nhớ.
- Tìm, phát và tải bài trực tuyến kết nối YouTube qua HTTPS; không cho phép cleartext. Tra từ cục bộ, lưu, ôn và quiz không gửi từ, câu hay âm thanh lên mạng. Trợ giảng AI tắt mặc định: chạm từ, mở Trợ giảng AI, chọn Gemini, OpenAI hoặc Anthropic, nhập model ID (Gemini được điền sẵn) và lưu khóa riêng mã hóa bằng Android Keystore. Mỗi lần xác nhận hội thoại, app gửi từ/cụm, câu, câu hỏi và tối đa 5 lượt đang hiển thị tới generativelanguage.googleapis.com, api.openai.com hoặc api.anthropic.com. Với khóa Gemini miễn phí, Google dùng dữ liệu gửi đi để cải thiện sản phẩm; với khóa trả phí thì không. Khóa Gemini dùng chung cho gia sư và phụ đề Gemini. Có thể nhập, thay hoặc xóa khóa Gemini trong Cài đặt, nhóm Phụ đề và AI; app chỉ cho biết đã có khóa hay chưa, không hiện nội dung khóa. Lịch sử lưu trên máy theo từ, câu và nhà cung cấp; chọn Xóa hội thoại để xóa. Gợi ý thẻ bằng AI có xác nhận riêng, chỉ gửi từ/cụm và câu cùng yêu cầu gợi ý, không gửi ghi chú riêng hay hội thoại. Câu hỏi luyện tập bằng AI cũng cần xác nhận, gửi cùng dữ liệu đó; kết quả chỉ để luyện, không ghi vào sổ từ hay lịch ôn. Dịch vụ có thể tính phí và lưu yêu cầu theo chính sách riêng. Xóa khóa tại cùng bảng. Phụ đề trên máy chỉ dùng mạng để tải model (mặc định chỉ qua mạng không tính phí) và lấy âm thanh của video như khi phát; nhận dạng chạy offline, âm thanh không rời khỏi máy và file tạm bị xóa sau mỗi job.
- Thẻ, lịch ôn và lịch sử lưu trong bộ nhớ riêng của app. Android Auto Backup bị tắt. Gỡ app sẽ xóa toàn bộ dữ liệu này.
- Màn **Quyền riêng tư và giấy phép** trong app đọc giấy phép từ APK, không cần mạng.

## Giấy phép

Mã ứng dụng phát hành theo **GNU GPL-3.0** (xem [LICENSE](LICENSE)). Từ điển Anh-Việt theo CC BY-SA 4.0 (Wiktionary tiếng Việt qua Enjoy); NewPipeExtractor GPL-3.0-or-later; các thư viện khác và bài mẫu Flite xem [ATTRIBUTION](docs/ATTRIBUTION.md). Chỉ tải nội dung bạn có quyền lưu.

## Spike online có chủ đích

```sh
OLT_LIVE=1 ./gradlew testDebugUnitTest --tests '*SourceLiveTest' --rerun-tasks
```

Đo kết quả search và khả năng lấy metadata/stream/TTML của 3 ID cố định, không thay được kiểm phát trên thiết bị. Khi nguồn lỗi, chọn thủ công thử lại, hoặc mở gói đã tải; app không tự chuyển danh tính.

## Test ngoại tuyến qua ranh giới tiến trình

Trên AVD dành riêng, sau khi cài cả hai APK: đặt OLT_DISPOSABLE_AVD bằng đúng tên AVD và chạy tools/offline-emulator.sh emulator-PORT. Script tải HTTPS hai gói fixture do dự án sở hữu, bật máy bay, force-stop app rồi chạy kiểm phát/tra/lưu/ôn trong tiến trình mới. Script trả lại chế độ mạng ban đầu. Không chạy trên điện thoại thật.

### Phụ đề Gemini tùy chọn

Với bài tối đa 60 phút thiếu lời EN, chọn Thử phụ đề Gemini và nhập khóa Google riêng, không cần tải model trên máy. Chỉ khi xác nhận, âm thanh bài được gửi theo đoạn WAV tối đa 30 giây tới generativelanguage.googleapis.com; không gửi mic. Model `gemini-transcribe-1` trả lời và mốc từng từ, có thể sai. Ước tính với khóa trả phí khoảng 0,0032 USD mỗi phút âm thanh; với khóa miễn phí, Google dùng dữ liệu để cải thiện sản phẩm. Xóa khóa trong Cài đặt.

Với bài có lời EN mà nguồn không có lời VI, chọn Dịch phụ đề sang tiếng Việt: sau khi xác nhận, các câu EN được gửi theo lô 40 câu tới Gemini (`gemini-3.5-flash-lite`), không gửi âm thanh. Bản dịch lưu trên máy gắn với đúng bộ câu EN đó; hủy hoặc lỗi giữa chừng thì không lưu gì.
