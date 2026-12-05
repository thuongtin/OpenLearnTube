# Crash lúc đóng Activity sau quiz: xác nhận sự kiện, chưa xác định nguyên nhân

[API 35, CI lần đầu](https://github.com/thuongtin/OpenLearnTube/actions/runs/47469553521/job/145515628648) ở HEAD `44dc6418ab888c33f909d6bd3ddf76b86af64a00` báo **Process crashed while executing saveReviewAndQuiz**. Stack: `ArrayIndexOutOfBoundsException: length=5120; index=-786`, qua `SlotWriter.removeSlots`, `CompositionImpl.dispose`, `onActivityPreDestroyed`. Đây là crash của tiến trình được instrument, không phải kết luận mất ADB. [Chạy lại API 35 trên cùng HEAD](https://github.com/thuongtin/OpenLearnTube/actions/runs/47469553521/job/145516371697) đạt; lần đạt không xóa lần lỗi.

**Kiểm chéo mã:** LearningUiTest tạo MainActivity bằng Compose rule; chọn/lưu/chấm và kiểm quiz qua UI, nhưng tự pause/seek để chuẩn bị cue. Sau assertion cuối, khối finally trực tiếp xóa thẻ test qua Room; Quiz đang quan sát Flow thẻ, rồi rule đóng Activity. Khoảng giữa invalidation/recomposition và dispose đáng kiểm tra. Stack không có điểm ném trong mã của app hoặc test, không có trace thứ tự của những thao tác đó ở lần lỗi. Đây là giả thuyết, không phải bằng chứng rằng lỗi chỉ xảy ra trong test, rằng thao tác xóa gây lỗi, hoặc việc thêm một khoảng chờ sẽ sửa được. Mã app và LearningUiTest không thay so với main sau PR #2.

**Tái hiện có kiểm soát:** AVD riêng Google APIs API 35 trên Mac arm64, emulator 36.6.11, không snapshot, animation scale 0; CI dùng Ubuntu/x86_64, emulator 37.3.10. Dùng đúng hai file **CI** đã tải lại và kiểm hash: app `3bfd2122f1efa0155447e54407a4b03150b713ea62b13310c678f237e7b73ada`; instrumentation `1b1db550b87888db7449eb3154038978ac533e35aa47c2a5ddfb2e7279431bf4`. Trước mỗi lần chỉ xóa dữ liệu app trên AVD thử riêng, khởi động tiến trình mới, gọi nguyên phương thức không sửa. Đối chiếu kết luận của runner, không dùng mỗi exit code của adb:

```sh
adb -s "$SERIAL_AVD" shell am instrument -w \
  -e class 'org.openlearntube.LearningUiTest#saveReviewAndQuiz' \
  org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
```

**15/15 lượt báo OK (1 test)**; [CSV đủ từng lượt và thời gian](quiz-dispose-api35.csv). Không tái hiện cùng stack trên AVD arm64 này. Không tính “0 crash” cho toàn bộ CI hoặc cho người dùng; không đổi assertion, chèn sleep, bỏ test hay đổi version Compose để lấy màu xanh. Nếu tái diễn trên x86_64, thu các mốc không chứa dữ liệu học: cuối assertion, invalidation Room, idle/đóng Activity; so sánh cùng APK và thứ tự suite. Không cần dùng Pad để chẩn đoán này.

Sau 15 lượt, chạy riêng toàn bộ suite mặc định với app data trống trên cùng AVD: runner báo **OK (12 tests)**, 8,324 s. Các pha live/opt-in không bật. Đây là một lần kiểm thứ tự suite ở arm64, không mô phỏng chính xác thời điểm dispose ở job CI lỗi.
