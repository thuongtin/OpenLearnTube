# F2: kiểm trạng thái nút Học trước khi thao tác

[CI PR #88 lần đầu](https://github.com/thuongtin/OpenLearnTube/actions/runs/47652472240/job/146091403569): ca `CaptionUiTest.bookmark` hết 16.000 ms ở bước đợi “Tắt chế độ Học”, trước bước đánh dấu. [Chạy lại chỉ job đó trên cùng SHA](https://github.com/thuongtin/OpenLearnTube/actions/runs/47652472240/job/146093622882) đạt 6/6. Log lần đầu không có trạng thái nút ở thời điểm test quyết định bấm, nên chưa chứng minh nguyên nhân cụ thể trên runner.

## Sửa bài kiểm, không đổi app

Bài kiểm cũ nhìn “Bật chế độ Học” một lần. Nếu nút chưa xuất hiện thì bài kiểm bỏ qua thao tác, chỉ đợi nhãn “Tắt chế độ Học”. Bài kiểm mới đợi đúng một nút có hành động và đang bật tương tác; phân biệt trạng thái chưa bật với trạng thái đang bật. Chỉ bấm nếu đang tắt, kiểm nút hiện sau khi cuộn, rồi đợi xác nhận chế độ Học bật. Vẫn giữ các kiểm tra nội dung phụ đề, track hình/tiếng, lưu bookmark và vị trí, mở lạnh qua bookmark. Không nới timeout hay sửa mã chạy của ứng dụng. Nếu lỗi, hai giai đoạn có chẩn đoán riêng và chỉ ghi trạng thái fixture.

## Đối chứng cục bộ

AVD AOSP API 36 arm64, bộ `caption-states` offline. Lab chỉ dùng media mẫu và mô phỏng nguồn; không yêu cầu YouTube. Trong bản kiểm riêng, bài đầu của ca bookmark đã mở nguồn thì tạm ẩn Watch 2,5 giây, rồi trả lại cùng video và chế độ Học vẫn tắt. Can thiệp không nằm trong PR.

- Mã cũ đã đọc lúc cả hai nhãn vắng. Khi Watch quay lại, “Bật chế độ Học” hiện nhưng không được bấm, và test hết 16.000 ms. Log xác nhận `legacyTimeoutOff=true on=false`.
- Bản sửa với cùng can thiệp: 6/6 đạt; nội dung EN tự sinh, chỉ VI và không có phụ đề đúng dự kiến; cả ba bài đánh dấu và mở lại đúng sau khi dừng tiến trình. Bản sửa không can thiệp cũng đạt 6/6.
- Hoàn tác trên bản sao: hash mã gốc khớp và timeout trước bookmark trở lại với cùng trạng thái nút. Bốn AVD riêng đã dọn.

Đối chứng chứng minh vì sao đọc nút quá sớm có thể làm ca này timeout. Không kết luận đó là nguyên nhân lần đầu trên CI; không thay kiểm YouTube live, Pad hay nghiên cứu người học.
