# APK CI đã đối chiếu: main 0490e6b

[Tải APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47531518364/artifacts/15938210756). Sau giải nén, `app-debug.apk` có SHA-256:

```text
96fc29fb9214711c828d23c312752f7caba13afd466a423d636c0c90a864c77a
```

Đã đối chiếu SHA-256 của ZIP với API GitHub và checksum bên trong ZIP với APK. Android SDK `apksigner verify --verbose` xác minh chữ ký v2; package `org.openlearntube.android`, version `0.1.0-alpha` (1), min API 24, target 35. Artifact đúng HEAD đã được kiểm `315589957ab1df24231e52fce720a8df82b75ad8`; Git tree `43d131fa4b2cc0e30f7b967d0433e8dd36fecf63` trùng main `0490e6b4805ee15b409c22b5a5f9d00059b4eae1`.

[PR #34](https://github.com/thuongtin/OpenLearnTube/pull/34): 10 job Android đạt, có API 24/35/36; Devin không có finding chặn hoặc thread mở. [Ba ca phụ đề trong CI](f2-caption-ci-routing.md) chạy đúng lớp test. Snapshot này chưa cài trên Pad, không ký bằng khóa phát hành và không phải APK của phép G1 dài trên AVD.
