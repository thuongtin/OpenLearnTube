# Ứng viên tích hợp #78: xác minh đúng binary trên AOSP

06/12/2026 (+07). [PR #78](https://github.com/thuongtin/OpenLearnTube/pull/78) ở `fdb568ec58f2a79a4067d527f9d2e33d467b02c2`. Job build [47624059381](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381) checkout `588a1b5ebff2ed04e7563b41cb8afaabbc0c8976`; cây Git `dad819f7e4696478aaf73eed65e8ed433fff9eb2` trùng toàn bộ với HEAD ứng viên. SHA-256 dưới đây tính trên APK sau giải nén, không phải gói ZIP. Sau cài, cả hai byte stream và hash trong guest trùng file host.

| APK | SHA-256 |
|---|---|
| [App debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/artifacts/15976308481) | `35f98bd7ed11ca0a3f6697d84510c1411e44d9437f85c48cfa28cf944d83da12` |
| [Instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/artifacts/15976542695) | `903cb887416e2d04d147f5e627b9758be0915970d04b76bab20f646fec2ac2ad` |

**AOSP API 36 arm64, không GMS:** 5/5 pha đạt qua `tools/release-journey-avd.sh`. Hai gói fixture HTTPS tải bằng nút UI. Sau mở lạnh trong chế độ máy bay, cả hai phát tiếng, gói video có hình, tra và quiz giữ lịch. Bật lại mạng rồi mở lạnh: **0 packet IPv4/IPv6 đi từ UID app** khi học gói, so với **298** ở đối chứng tải HTTPS. Bỏ tệp của gói audio làm nút gói ấy mất khả dụng, gói video và thẻ được giữ. Một lượt 30 tra tới frame: p95 **235,994 ms**, không dùng thay p95 trên Pad. Đã dọn AVD riêng.

**F-Droid cục bộ:** lint, rewritemeta và build kèm scan nguồn/nhị phân đạt từ đúng SHA bằng bản sao công thức ghim ứng viên. APK unsigned có SHA-256 `a1b6887588b8d81e98d93df28bf99d5bfa139ea5d01d7af7dd7ce5aa6318d631`; đúng package, minSdk 24, targetSdk 35, media và từ điển khớp cây nguồn. Không ký, cài APK này hoặc gửi F-Droid.

**CI và review:** attempt 1 đạt 12/13: API 24/35/36 và process-loss đạt; chỉ job [voice-lookup](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/job/146001402915) fail trước nhãn TTS, ở thao tác chọn từ/chờ nghĩa, chưa đủ bằng chứng phân nguyên nhân. Đã xếp một lượt chạy lại riêng job này, không xóa kết quả lần đầu. Review source độc lập không thấy finding mới trong ghép gói, hủy, checkpoint và quiz. Devin bỏ qua review vì hết credits, chưa tính là đạt.

Tách riêng kết quả YouTube live cũ, máy Pad, phép nghe và nghiên cứu 5 người. Chưa phát hành.

[CI attempt 2](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/attempts/2) xác minh **13/13** trên cùng SHA: chỉ job voice-lookup được yêu cầu chạy lại, 5/5 pha fixture của job đó đạt. Không xóa kết quả lần đầu hoặc kết luận nguyên nhân timeout. Bản test chẩn đoán cục bộ 5/5 ca ARM64 và một đối chứng lỗi có receipt. Xem [học từ YouTube trên đúng APK](rc78-exact-live-ted.md).
