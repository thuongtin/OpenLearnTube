# Bàn giao alpha OpenLearnTube: 3eea7c5

[PR #122](https://github.com/thuongtin/OpenLearnTube/pull/122) · [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47719429361) · [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47719429361/artifacts/16017475503) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47719429361/artifacts/16016768312).

Checkout để build: `3eea7c5eb8b0535380606b676303fd53468b9cdc` (merge trên main). Cây Git `2ceaf689b7b3ee1e597d6d0cced1f48fcb6080e4` giống HEAD CI `4b8e68d9aa6ba02d46c774b2df04db7c3e4afffe`. Hash dưới đây tính trên APK sau giải nén, không phải ZIP:

| Tệp | SHA-256 |
|---|---|
| `app-debug.apk` | `02269eb835bdade58c74e451442a37afb440ef4c23a77fb86c57b0a5cdb27f03` |
| `app-debug-androidTest.apk` | `f5f983c095b24c5cd192a4b91b7c42151b64603d52b76c4f433739744b5d4769` |

Chạy `shasum -a 256 -c SHA256SUMS` trong thư mục giải nén APK debug. APK test không có manifest hash riêng trong ZIP; đối chiếu với bảng và chỉ ghép cùng run. Kiểm chữ ký cả hai bằng `apksigner verify --print-certs` thấy cùng chứng chỉ CI. Hai file base APK lấy từ AVD khớp checksum từng file.

## Kiểm trên đúng bản

- Lệnh README `./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest` hoàn tất từ checkout sạch với JDK 17, có dùng Gradle cache. 76 tác vụ, 33 unit test đạt, một test YouTube live opt-in bỏ qua. Không suy cùng chữ ký hoặc cùng byte với bản CI.
- Trên AVD API 36 arm64 (Google APIs) riêng: `tools/offline-emulator.sh emulator-5590` đạt 2/2 pha bằng đúng cặp APK CI. Pha 1 tải hai gói qua HTTPS bằng đường tải production với fixture của dự án; pha 2 bật chế độ máy bay, dừng tiến trình và mở lại, xác minh hai loại track, file cục bộ, tra, giữ vùng chọn qua recreate, lưu và lịch ôn. Bộ đếm UID của pha máy bay ghi TX=0, RX=0 byte. Đây là instrumentation gọi thao tác qua ViewModel, không phải bằng chứng tải bằng nút UI hay đo mạng lúc bật. Các phép đầu ra số và tải qua UI giữ ở [ma trận nghiệm thu](../ACCEPTANCE.md).
- CI đạt 14/14 job Android ở lượt cuối, Devin thành công trên đúng HEAD, không còn thread mở. Ca thiếu dung lượng đạt ngay trên HEAD cuối. API 24, minimum AOSP và API 36 chỉ đạt sau lượt chạy lại cùng SHA. Trên AVD arm64 API 36 riêng, bộ tra gồm nghĩa chính và hai nút dưới cùng đạt 3/3 khi chạy riêng, không tái hiện hai lỗi timeout API 24. Không suy ra nguyên nhân timeout hoặc coi lượt này là hồi quy API 24.
- [Tiền kiểm Stanford](learner-stanford-ui-46a77bc.md) dùng APK CI khác nhưng cùng cây mã ứng dụng chính (`app/src/main`). Chỉ kết luận cho phiên AVD đó, không tính số người thử hoặc ngưỡng 180 giây.

Đã dọn AVD riêng. Chưa đo các mục máy thật còn mở và chưa thử với 5 người học đồng thuận. Không cài hoặc gỡ trên Pad, không phát hành.
