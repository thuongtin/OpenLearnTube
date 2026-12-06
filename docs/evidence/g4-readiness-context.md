# G4: kiểm gián đoạn tiến trình trên ứng viên tích hợp

Trên ứng viên cục bộ `023318e`, patch chẩn đoán chỉ có số dòng vẫn áp
được sau khi test cuộn lời dài được thêm, nhưng chèn log sai hàm. Build
instrumentation của lane process-loss dừng với `Unresolved reference 'open'`.
Bản sửa dùng ngữ cảnh Kotlin trong patch và kiểm bằng `git apply --check`
trước khi áp lên bản sao phòng lab. Không đổi mã hoặc gói debug chính.
Thêm 56 dòng ngoài điểm neo vẫn cho đúng nội dung; thay điểm neo khiến
patch bị từ chối trước khi ghi.

Trên AVD AOSP API 36 arm64, host xác nhận tiến trình thực và file staging
8.192 byte rồi dừng app. File dở vẫn còn khi app vừa dừng; mở lại dọn
sạch, tải đủ 42.554 byte đúng SHA, giữ gói và lịch ôn cũ. Cả ba lần mở
lạnh ở chế độ máy bay đều thấy hai gói sẵn sàng, phát từ file, có EN/VI,
tra được nghĩa và giữ nguyên đối chiếu dữ liệu. JUnit đạt 4/4 pha sau
khi dừng; log quan sát hiện đúng hàng audio và video ở mỗi lần mở.
Hoàn tác trên bản sao khôi phục hash gốc và tái hiện lỗi biên dịch.

Không đo đầu ra loa, Pad hay người học. [PR #77](https://github.com/thuongtin/OpenLearnTube/pull/77)
là bản kiểm độc lập trên main: Android CI 13/13 ở `3e56909`, không thay
CI hoặc review của cây tích hợp này.
