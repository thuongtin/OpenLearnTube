# G6: lựa chọn câu hỏi và độc lập với lịch ôn

**Đạt trên AVD trong cùng ngày.** Ngày 05/12/2026, dùng APK debug build từ checkout sạch `756369b` trên AVD riêng Android 16/API 36, airplane mode. Probe instrumentation thêm riêng, không đổi mã sản phẩm. Dữ liệu Room giả được gieo bằng DAO để cố định chính xác từ, nghĩa, trạng thái đến hạn; mở quiz, đổi câu và chấm đều đi qua UI thật. Thiết bị và người thật không tham gia.

| Đầu vào | Quan sát qua UI |
|---|---|
| 7 thẻ gồm hai từ đồng nghĩa `car` / `automobile` cùng nghĩa, hai thẻ `train` khác câu với hai cách ghi nghĩa, `pick up`, một thẻ chưa có nghĩa và `ticket` | 7/7 chỉ có điền từ khi không đủ nhiễu hợp lệ. `train` bị từ chối thay cho `ticket`, từ đúng được chấp nhận. `pick` bị từ chối, cả cụm `pick up` được chấp nhận. |
| Thêm `apple` đã có nghĩa | 4 thẻ đủ điều kiện đều hiện 3 lựa chọn, chấm đúng cả 4 lượt sai và 4 lượt đúng. Hai thẻ `train` không lấy cách ghi nghĩa của nhau làm nhiễu. 4 thẻ còn lại vẫn chỉ có điền từ. |
| Lịch Room và Hôm nay | Trước: 6 đến hạn, 1 lượt ôn, 7 mới. Thêm thẻ: 7/1/8. Sau quiz và mở lại Hôm nay: vẫn 7/1/8. Tất cả lịch và toàn bộ cột của sự kiện ôn khớp trước/sau mỗi pha quiz; thẻ đã ôn vẫn hẹn ngày tiếp theo. |

Lượt đầu của probe chờ thẻ mới đứng đầu khi vào lại Quiz và hết hạn: màn Quiz vẫn giữ chỉ số câu. Sửa **probe** để duyệt nút “Câu tiếp” (tối đa một vòng), tìm thấy thẻ mới sau hai lần bấm. Lượt sau JUnit **1/1**, 5,334 giây. Không sửa hoặc đánh giá lại hành vi giữ màn; kết quả không thay G6 qua ngày và không thay nghiên cứu người học.

## APK CI khớp cây mã của main 756369b

- [PR #14](https://github.com/thuongtin/OpenLearnTube/pull/14) HEAD `3a07d71b0df776c4079f0901c662705d01a315c6` và merge commit `756369b54aab69ae3d1e637b24446a53afc1ee0b` có cùng Git tree `f239ffbffbeac593cc2e690617b84b95a61e10ea` theo GitHub.
- [Run Android 47503317833](https://github.com/thuongtin/OpenLearnTube/actions/runs/47503317833) thành công. [Artifact OpenLearnTube-debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47503317833/artifacts/15925981637) có SHA-256 zip `7ca38e55ffbd71961b7ff2e3d1d2a5b5c067ee7b664bf17f4c65ef1e79b26df5`; tệp `app-debug.apk` giải nén và **base APK sau cài** cùng SHA-256 `5972a9ddb779f52add9e530dea95d054d3c2339a7d6dc73b6a639d7dec37c942`.
- Cài mới đúng APK CI trên AVD thử riêng sau khi kết thúc phép quiz. Android báo `Success`, `am start -W` báo `Status: ok`; cây UI của đúng package có “Hôm nay” và “Học thử bài mẫu cục bộ”. Dọn AVD thử. Đây là phép mở lạnh, không phải chạy lại quiz trên APK CI, cài Pad hoặc phát hành.
