# G2: thấy nghĩa đầu khi mở bảng tra trên màn hình nhỏ

Bảng tra vẫn bắt đầu bằng từ đang chọn rồi câu nguồn. Nghĩa đầu xuất hiện ngay sau câu nguồn, trước các nút sửa vùng chọn, giọng đọc và thông tin nguồn có thể nhiều dòng. Các nghĩa khác vẫn ở dưới cụm điều khiển; tránh đẩy cụm điều khiển xuống dưới hàng chục nút ở các từ đa nghĩa. Không tự cuộn hoặc cưỡng bức tiêu điểm; nút đóng và cách giữ nháp không đổi.

| Đối chứng trên AOSP API 36 arm64, 320×480 dp | Quan sát |
|---|---|
| APK cũ | Mục nghĩa đã được trả về nhưng ngoài vùng nhìn thấy; ca chờ nghĩa hiện timeout 30.000 ms. Ở phép xét riêng, nút có bounds 0×0 trước cuộn và 288×36 px ngay sau cuộn. |
| Ứng viên, cùng APK instrumentation | Trọn 5 pha đạt: tải hai gói, học sau mở lạnh khi máy bay và cả khi mạng bật, ca gói hỏng/xóa giữ thẻ, rồi 30 nghĩa đầu hiện không cuộn. P95 từ chạm đến callback frame: 242,0805 ms. Đối chứng tải HTTPS 307 gói tin; học offline khi bật mạng 0 gói tin ra từ UID app. |
| Khôi phục source trên bản sao | SHA-256 APK khớp đối chứng cũ; phép visibleDefinitions lại timeout 30.000 ms. |

Không quy kết quả cho lỗi p95 cao ở những lượt AVD khác và không thay phép đo G2 trên máy tham chiếu hoặc biên âm thanh. Không chạm Pad và không thử với người học trong lượt này. Lane CI giọng đọc được bổ sung phép kiểm nghĩa đầu nhìn thấy và đứng trước nút chỉnh vùng chọn.
