# G4: chọn đúng gói offline trong cửa sổ hẹp

AOSP arm64 API 36 không GMS, màn hình 320×480 dp, hai gói tải qua UI từ fixture HTTPS của dự án. APK CI của main `985c9b8` tải đủ hai gói, nhưng kiểm thử mở lạnh dừng ở dòng 97: nó đòi hai nút “Học gói” cùng xuất hiện trước khi bấm nút đầu. Bản khôi phục nguyên byte test cũng dừng đúng dòng đó.

Ứng viên chỉ sửa instrumentation: cuộn tới và chạm từng nút theo ID nguồn và loại gói, đợi đúng nút hiển thị và sẵn sàng. Hai gói đều phát từ file, đúng loại track, tua tới câu EN/VI và tra được nghĩa khi máy bay và sau mở lạnh với mạng bật. Khi mạng bật, UID không gửi gói tin trong pha học, sau đối chứng tải HTTPS. Quiz giữ nguyên lịch ôn. Ca mất file xác nhận nút audio bị vô hiệu, video vẫn sẵn sàng, xóa audio vẫn giữ thẻ và lịch ôn. APK ứng dụng debug của ứng viên và đối chứng build cục bộ trùng byte.

G2 tách riêng: pha đo nghĩa trên cửa sổ 320×480 dp vẫn timeout ở bước đợi nghĩa hiện, nên cả hành trình compact chưa xanh. Không quy lỗi compact ở dòng 97 cho timeout dòng 99 đã thấy trên máy ảo mặc định. Phép này không thay nghiệm thu trên Pad.

Trên kích thước mặc định của AVD (1080×2400 px, 420 dpi), cùng cặp APK ứng viên đạt 5/5 pha; lần này p95 của 30 lượt tra là 235.653 ms.

Phép đối chứng chỉ bổ sung log và vẫn giữ trạng thái fail: từ điển đã trả đúng một mục, sheet đang mở, nhưng mục nghĩa nằm ngoài vùng nhìn thấy. Bounds từ 0×0 thành 288×36 px khi cuộn tới mục. Đây là vấn đề khả năng thấy nghĩa ngay trên màn hình nhỏ, không phải số đo độ trễ hay nguyên nhân của lượt 587,860 ms trước đây.
