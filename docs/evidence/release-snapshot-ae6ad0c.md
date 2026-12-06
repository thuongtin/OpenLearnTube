# Snapshot ae6ad0c: APK CI và luồng học ngoại tuyến

Snapshot kỹ thuật của [PR #60](https://github.com/thuongtin/OpenLearnTube/pull/60), không phải bản phát hành. Main `ae6ad0c56758c11aa8fafe46ff513acba48263a7` và checkout CI `fe5bdb6cca31b59323de5eaaad7b1ac296cb750d` trùng Git tree `304b5d1de8e380919d20c3bf3556bf01fbf31423`. [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47586476014) đạt **13/13 job Android**; Devin đã chạy review trên HEAD của PR #60.

| Artifact CI | SHA-256 của APK sau khi giải nén |
|---|---|
| [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47586476014/artifacts/15960608535) | `43d359d9c33439c6c23e0930889c5e5008a0a8d7fb14dce3e92341221765b9b3` |
| [APK kiểm thử](https://github.com/thuongtin/OpenLearnTube/actions/runs/47586476014/artifacts/15960657726) | `995fc5c006e995b4f093dc20af3e6012392a53944085a36833d608e8d25f78fd` |

Đã đối chiếu digest của hai ZIP với GitHub, và từng APK với file cài trên AVD qua `sha256sum` trong guest và `adb pull`/so byte. APK debug có package `org.openlearntube.android`, versionCode 1, minSdk 24 và targetSdk 35. Đây không phải APK QA trên Pad.

## Chạy trên đúng hai APK trên

AOSP API 36 arm64 không có GMS. [Harness](../../tools/release-journey-avd.sh) đạt **5/5 pha**, exit 0:

1. Từ trạng thái chưa có gói, tải cả gói audio và video có tiếng từ fixture HTTPS qua UI. Gói có 3 cue EN và 3 cue VI. Đối chứng tải ghi 306 gói IPv4 + IPv6 đi từ UID app.
2. Mở lạnh ở chế độ máy bay: mở đúng từng gói, có track tiếng (và track hình đối với gói video), tua đến câu, tra nghĩa và làm quiz không đổi lịch ôn. Bộ đếm mạng của app: Rx = 0, Tx = 0.
3. Mở lạnh lại khi có mạng: vẫn mở hai gói cục bộ, thấy **0 gói tin đi** từ UID app trên cả IPv4 và IPv6.
4. Gói thiếu file bị vô hiệu; gói đối chứng vẫn mở được. Xóa đúng gói, không xóa câu hay thẻ đã lưu.
5. Đo 30 lượt chạm đến frame hiển thị bảng nghĩa: **p95 244,764 ms** trên AVD này. Đã dọn AVD riêng sau khi lấy biên bản.

Một lượt chuẩn bị trước đó dừng trước runtime vì bước kiểm hash APK kiểm thử qua `adb exec-out` không khớp. Không tính là kết quả của app. Lượt được báo ở đây có hash trong guest, byte đọc qua `adb pull` và `adb exec-out` cùng khớp. Các lần timeout mở gói ghi trong [biên bản trước](release-snapshot-e11a34b.md#hồi-quy-sau-snapshot) vẫn chưa có nguyên nhân được xác minh.

Không rebuild F-Droid cho snapshot này: [lần build và scan unsigned gần nhất](release-snapshot-e11a34b.md#build-f-droid-cục-bộ) là e11a34b; diff đến ae6ad0c chỉ đổi test Android. Kết quả không thay phép đo UI/loa trên Pad, tải hai gói từ UI Pad, luồng phụ đề YouTube live hoặc nghiên cứu với 5 người học. [G6 ngày kế tiếp](g6-real-calendar-avd.md) là phép lịch thật riêng trên một APK fixture khác.
