# G2: input tới ảnh bảng nghĩa trên APK CI sau PR #25
**Tách được độ trễ sau dispatch trên AVD; chưa đạt G2.** Không sửa mã app, đụng Pad hay thay đổi ngưỡng. [APK CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47520865608/artifacts/15933430488) từ HEAD dc10913 và cùng Git tree với main f19296a; SHA-256 trích từ bản đã cài ở hai AVD đều là 7d08b2045dd1f595873c8629023fcd4d28f4960075542f827e53c8c8c10476dc.

Hai AVD API 36 arm64 hai vCPU riêng, 30 từ offline mỗi máy. Probe thực hiện chạm theo tọa độ với marker ACTION_UP; ghép đúng event timestamp của luồng chính, sau đó so với vùng nghĩa trong video Android có thời gian elapsed realtime. Đo trạng thái luồng theo [Perfetto](https://perfetto.dev/docs/data-sources/cpu-scheduling). Cận ảnh không phải thời điểm màn hình vật lý.

| Lượt | Input ghép trace | Có cận theo ảnh | Chậm >300 ms / nhanh ≤300 ms / sát ngưỡng / thiếu | Cận p95 thứ hạng 29/30 |
|---|---:|---:|---|---|
| Vòng đệm 96 MiB | 26/30 | 26/30 | 11 / 12 / 3 / 4 | >561,063 ms, không có cận trên |
| Vòng đệm 192 MiB | 30/30 | 29/30 | 8 / 20 / 1 / 1 | (466,093; 748,917] ms |

Lượt đầu có 23.965.696 byte ghi đè bốn marker đầu; lượt hai không ghi đè và không có lỗi/mất trace. Mẫu duy nhất không đủ đối chứng ảnh ở lượt hai được giữ là chưa đo, không thay bằng callback. Xếp mẫu không đo ở hai đầu phân bố để lấy cận p95.

Lượt hai, median từ chạm tới dispatch là **0,519 ms** ở nhóm chậm và **0,385 ms** ở nhóm nhanh. Từ dispatch tới ảnh đúng nghĩa đầu tiên, luồng chính Runnable chưa chạy **209,021 / 98,867 ms**; Running **67,596 / 44,016 ms**. Một số khoảng sleeping chồng traversal/relayout hoặc draw/postAndWait; sự chồng mốc không xác định nguyên nhân. Không dùng số liệu này để quy mọi đuôi chậm cho từ điển, scheduler hoặc để so hai lượt như A/B: thu đồng thời trace và video có thể ảnh hưởng thời gian.

Chưa có p95 30 từ hoặc sai lệch tiếng qua loa của Pad. Không có build sản phẩm mới hay lần cài nào trên Pad. Chỉ lặp đo khi thay đổi cách dựng bảng có đối chứng, giữ tiêu điểm TalkBack và vị trí phát khi đóng.
