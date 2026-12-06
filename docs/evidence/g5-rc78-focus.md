# G5: gián đoạn audio focus khi lặp câu trên APK CI ứng viên #78

**Đạt ba ca audio focus và hai lần lặp tiếp theo trên AOSP API 36.** Kiểm đúng
[APK CI PR #78](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/artifacts/15976308481)
ở HEAD `fdb568ec58f2a79a4067d527f9d2e33d467b02c2`. Host và base APK đã cài cùng
SHA-256 `35f98bd7ed11ca0a3f6697d84510c1411e44d9437f85c48cfa28cf944d83da12`.

Mở bài mẫu ngoại tuyến và bấm Lặp câu tại cue [3000, 6000) ms. AVD riêng không
có default network trước hoặc sau phép thử. Một APK trợ kiểm ở UID khác dùng
Android AudioManager thật để xin và trả audio focus. Đọc MediaSession của
OpenLearnTube; dùng vị trí công bố và timestamp của hai lần cập nhật khác nhau
trong cùng cue, không ngoại suy vị trí giữa các callback. Không sửa APK hoặc
giả lập callback trong app.

| Gián đoạn | Kết quả MediaSession |
|---|---|
| Mất focus tạm thời | PAUSED ở 3389 ms rồi tự PLAYING lại ở 3404 ms. Hai lần cập nhật về START [3000, 3000] ms cách nhau 3239 ms. |
| Mất focus không tạm thời | PAUSED ở 5108 ms trong lúc helper giữ focus. Trả focus không tự phát; Play thủ công mới phát tiếp. |
| Pause thủ công khi đang mất focus tạm thời | Vị trí giữ ở 5340 ms khi mất focus. Sau trả focus vẫn PAUSED. Play thủ công phát tiếp; hai lần cập nhật về START [3018, 3000] ms cách nhau 3249 ms. |

Đây là trạng thái và vị trí trình phát, không đo âm ở loa, khóa màn hình, quyền
điều khiển Pad hoặc phản hồi người học. Không thay phép G1/G2 trên thiết bị thật,
không phát hành. AVD và khóa ký dùng một lần cho helper đã dọn.
