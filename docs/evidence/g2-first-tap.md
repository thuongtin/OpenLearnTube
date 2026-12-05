# G2: độ trễ lần đầu mở bảng tra trên AVD

**Chẩn đoán, chưa nghiệm thu.** [Chạy đúng APK CI dfe1f87](release-snapshot-dfe1f87.md) vẫn có p95 632,892 ms, không đạt 300 ms. Biên bản này dùng các bản build chẩn đoán từ main `8e4dbef58e8b5154925b9c38426daebf52e942c4`, không dùng APK phát hành hoặc sửa dữ liệu trên Pad.

## Tách lần mở đầu và lần mở tiếp theo
AVD API 36 arm64, 2 vCPU, chạy offline với media và câu mẫu đứng yên. Lấy cùng một từ cho hai lần mở trong mỗi tiến trình; chọn từ khác ở mỗi cặp. 12 cặp có 12 PID riêng, 24/24 nghĩa hiển thị. Đo từ ACTION_UP đến callback frame đã gửi của cửa sổ bảng tra. Tra mục tiêu accessibility nằm ngoài đoạn đo; không dùng Compose test clock. Callback xác nhận frame đã được gửi, không xác nhận pixel vật lý. [Android ViewTreeObserver](https://developer.android.com/reference/android/view/ViewTreeObserver#registerFrameCommitCallback(java.lang.Runnable)).

| Mốc | Lần đầu (12) | Lần hai (12) |
|---|---:|---:|
| Median từ chạm tới gửi frame | 159,279 ms | 111,524 ms |
| Lớn nhất | 719,288 ms | 233,718 ms |
| Số mẫu vượt 300 ms | 2 | 0 |
| Median sau khi trở lại Main đến lúc vẽ | 119,033 ms | 80,506 ms |

Lần đầu chậm hơn ở 11/12 cặp, median chênh trong từng cặp 48,117 ms. Hai mẫu vượt ngưỡng là hai PID đầu sau khi AVD khởi động; các PID sau vẫn dùng chung AVD và cache hệ điều hành. Không bỏ các mẫu đầu và không suy ra hiệu năng chung từ việc khởi động tiến trình độc lập. Trong mẫu 719,288 ms, tra từ mất 1,884 ms, đợi trở lại Main 225,591 ms, từ Main tới vẽ 369,623 ms và từ vẽ tới gửi frame 115,775 ms. Từ điển không phải phần chiếm thời gian lớn trong mẫu này; chưa định vị được nguyên nhân duy nhất của khoảng đợi và vẽ.

## Thử lùi khởi tạo TTS
Đối chứng bằng một binary chẩn đoán: mỗi cặp cùng từ, một PID mới cho mỗi biến thể, luân phiên thứ tự original/deferred giữa 8 cặp. Mỗi PID mở nghĩa hai lần. Cả 32 lần hiện đúng nghĩa; log xác nhận ở cả 16 lượt gốc TTS bắt đầu trước commit, còn 16 lượt thử bắt đầu sau commit.

| Thời điểm | Median gốc | Median lùi TTS | Median cải thiện trong từng cặp | Số cặp nhanh hơn |
|---|---:|---:|---:|---:|
| Lần đầu | 173,998 ms | 147,916 ms | 15,374 ms | 6/8 |
| Lần hai | 110,173 ms | 101,108 ms | 0,059 ms | 4/8 |

Lần đầu của cặp đầu tiên vẫn lên 681,163 ms ở biến thể lùi TTS, so với 389,654 ms ở bản gốc; lùi TTS không loại được đuôi. Median chênh theo cặp không đạt ngưỡng sàng lọc kỹ thuật 25 ms, kể cả khi tính độ nhạy không gồm cặp đầu (18,589 ms). Không đưa biến thể vào sản phẩm. Nên đối chiếu khởi tạo cửa sổ và đường từ Main tới frame trên luồng học thực tế. Vẫn giữ phép G2 30 từ tới frame và biên âm thanh trên Pad; không dùng kết quả trên thay thế.

## Đối chiếu pixel quay trên đúng APK CI

Cài cùng [APK CI dfe1f87](release-snapshot-dfe1f87.md) vào hai AVD API 36 arm64 mới, 2 vCPU, offline. Đối chiếu SHA-256 sau mỗi lần cài. APK không đổi; một probe riêng chạm bằng native ACTION_DOWN/UP lên từ `ticket` ở cùng câu đã dừng. Mỗi AVD có tám lượt. Mốc bắt đầu ngay trước thao tác UP; mốc ảnh lấy từ [timestamp ghi trong MP4 của Android](https://android.googlesource.com/platform/frameworks/av/+/master/cmds/screenrecord/screenrecord.cpp). Sai số căn timeline MP4 tối đa 0,126 ms, không bao gồm khoảng giữa hai frame hoặc chi phí quay.

| Lượt đầu | Frame còn chưa hiện “Vé.” | Frame tiếp theo đã hiện “Vé.” |
|---|---:|---:|
| AVD 1 | 951,078 ms | 1.267,924 ms |
| AVD 2 | 1.581,429 ms | 1.631,332 ms |

Đã xem cả vùng chữ theo chuyển động mở bảng ở cặp frame giáp thời điểm xuất hiện. Khoảng giữa hai frame là 316,846 và 49,903 ms, vì vậy chỉ báo theo khoảng, không chọn một thời điểm chính xác bên trong khoảng. Bảy lần sau mỗi AVD đạt lần khớp ảnh mẫu tại vị trí cố định từ 215,331 đến 387,719 ms; đó là cận trên cho lúc chữ đã hiện, không phải mốc chữ vừa xuất hiện.

Lần đầu hiện muộn ở cả hai phiên quay trên APK không gắn mã dò. Việc quay có thể tác động kết quả; phép này chưa phân biệt chi phí mở cửa sổ, dựng UI và bộ lập lịch hệ thống. Một từ lặp lại không thay thế p95 30 từ; khung hình quay trên AVD không thay thế màn hình hay loa Pad. Giữ nguyên G2 và dữ liệu thiết bị tham chiếu.
