# F3: giữ nghĩa tự nhập trong lúc tra

**Đạt trên AVD API 36 ngoại tuyến.** Khi người học nhập nghĩa lúc từ điển còn tải, nghĩa đã nhập được giữ lại; vẫn có thể chủ động bấm chọn mục từ trả về. Nhập rồi xóa trắng cũng là thao tác có chủ ý.

- Baseline `b5da4d5`: trên bài mẫu qua UI, trì hoãn kết quả của tra `ticket` bằng điểm chờ của test. Nhập `vé của mình` và thả kết quả `Vé.`. Ô nhập bị đổi thành `Vé.`, 1/1 test thất bại.
- Bản sửa: mỗi lần đổi vùng chọn vẫn tra riêng. Kết quả mới điền mặc định khi chưa sửa nghĩa; sau khi sửa chỉ cập nhật danh sách nghĩa. Nút chọn nghĩa và ô nhập cùng đánh dấu thao tác chủ động.
- Cùng test đạt 1/1: giữ bản nhập sau kết quả, mở rộng sang `my ticket`, nhập rồi xóa, giữ ô trống, bấm đúng nghĩa rồi lưu. Đọc Room thấy đúng cụm, nghĩa đã chọn và mốc 3.000 ms. Hai test ownership hiện có đạt 2/2.
- Chỉ kiểm hành vi UI, không đo p95, biên âm thanh hoặc thiết bị thật.

Tái lập trên emulator riêng API 36 đã cài APK app và instrumentation:

```sh
adb -s "$SERIAL" shell am instrument -w -e class org.openlearntube.LookupDraftUiTest org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
adb -s "$SERIAL" shell am instrument -w -e class org.openlearntube.LookupRequestOwnershipTest org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
```
