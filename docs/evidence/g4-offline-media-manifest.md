# G4: kiểm track khi mở lại gói học ngoại tuyến

Gói có SHA-256 đúng chưa chắc có đúng loại track. Trong AVD AOSP API 36
riêng, ở chế độ máy bay, hai phép đối chứng với mã gốc `6600131` cho
thấy kho gói đã chấp nhận:

- Gói chỉ âm thanh có manifest khai thêm tệp video, khiến player có thể
  chọn tệp video thay cho audio.
- Gói video ghi là có tiếng nhưng chỉ chứa track hình, dù SHA-256 khớp tệp.
  Đối chứng thêm tệp AAC tạo cấu hình split hợp lệ; khi cờ split bị mất,
  tệp AAC vẫn tồn tại nhưng không được chỉ định phát ghép.

Bản sửa đối chiếu loại gói với manifest rồi kiểm track thực tế sau khi
kiểm kích thước và hash. Cùng bộ kiểm giữ được ba cấu hình hợp lệ: chỉ
âm thanh, video có tiếng chung tệp và video/âm thanh tách tệp. Việc từ
chối không thay hàng gói trong Room, thẻ ngữ cảnh hoặc lịch ôn. Mã nguồn
test: [PackMediaManifestTest](../../app/src/androidTest/java/org/openlearntube/PackMediaManifestTest.kt).

Đây là phép thử mở gói ở tầng dùng chung của Thư viện và trình phát,
không phải thu âm hoặc đo tải end-to-end trên Pad. Bộ gói dùng bài mẫu
của dự án, không gọi YouTube hay thay dữ liệu máy thật.


## Tệp có thêm track sai vai trò

Trên AVD AOSP API 36 không mạng, main `0a09568` vẫn chốt và mở được
hai gói có manifest đúng hình thức và SHA-256 đúng, nhưng nội dung sai:
gói chỉ âm thanh chứa MP4 có cả hình và tiếng; gói video tách luồng có
thêm tiếng trong tệp dành riêng cho hình. Hai ca này khác với trường hợp
manifest khai thêm tệp hoặc video chung tệp thiếu tiếng ở trên.

Cả lúc tải và lúc mở lại đều đối chiếu vai trò track: audio chỉ có tiếng,
nhánh hình của gói split chỉ có hình, video chung tệp có cả hình và tiếng.
Đối chứng giữ được cả ba cấu hình hợp lệ. Khi tải bản thay thế sai,
gói tốt cũ vẫn có đúng hàng Room và đúng hash tệp; lần mở gói sai không
xóa hàng. Bốn ca kiểm manifest/track và sáu ca lưu trữ đạt trên AVD.
Bài mẫu cục bộ, không thay nghiệm thu tải và phát trên Pad.
