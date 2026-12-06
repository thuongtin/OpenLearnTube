# TalkBack: chọn nghĩa trên đúng APK CI 0e68dcb

Trên AVD API 36 ở chế độ máy bay, dùng [APK CI đã kiểm SHA-256](integrated-main-0e68dcb.md) và TalkBack 16.0.0.738667889. Observer chỉ đọc node Android của đúng ứng dụng, không thực hiện hành động. Thao tác dùng cử chỉ khám phá, vuốt chuyển focus và chạm đúp để chọn, không gọi callback Compose.

- **Chữ 100%:** từ câu mẫu 0:03, chạm *ticket*. Sau đầu mục và câu nguồn, TalkBack tới nghĩa đầu “Vé.”; node báo được chọn. Vuốt tới nghĩa thứ hai rồi chạm đúp: node mới chuyển chưa chọn → đã chọn, nghĩa đầu bỏ chọn. Back trả tiêu điểm về từ *ticket*; đồng hồ MediaSession tiếp tục từ mốc đã tạm dừng 4.083 ms.
- **Chữ 200%, vuốt ngang:** tới được từ, câu và nghĩa đầu, nhưng chuỗi vuốt đã thử bỏ qua nghĩa thứ hai và đi tiếp tới các mục phía sau.
- **Chữ 200%, cuộn hai ngón tay rồi chạm khám phá:** lần kiểm riêng trên cùng APK và TalkBack đưa hàng nghĩa thứ hai vào giữa vùng nhìn thấy. Chạm đúp chuyển nghĩa đó sang đã chọn; cuộn lên kiểm nghĩa đầu đã bỏ chọn. Back trả focus về *ticket*; MediaSession tiếp tục từ đúng mốc tạm dừng 3.953 ms. Đây là đường thao tác khác đã đạt; không nói đường chỉ vuốt ngang đã được sửa.

**Đối chứng trước thay đổi ngữ nghĩa:** [APK CI cũ của PR #99](https://github.com/thuongtin/OpenLearnTube/actions/runs/47671116567/artifacts/15996727182) cũng tới và kích hoạt nghĩa thứ hai ở chữ 100%, nhưng cả hai nghĩa không có thuộc tính đã chọn ở node Android. Ở chữ 200%, cùng đường vuốt cũng bỏ qua nghĩa thứ hai. Do đó hiện tượng này có cả trước lẫn sau thay đổi, không phải bằng chứng hồi quy do cách báo nghĩa đã chọn.

Đây là kiểm bằng sự kiện và node TalkBack, không ghi hay xác nhận lời TalkBack đọc thành tiếng. Không dùng Pad, không có người tham gia và không thay nhận định G5 trên máy thật.
