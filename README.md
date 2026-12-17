# 街犬共管地圖 StreetDog

社區街犬共管 Android App。居民可以認狗、匿名回報，餵養志工可以交接照護知識、請人代班，里辦公處則處理 72 小時未回應的回報並列印紙本對照表。

手機應用程式設計學科競賽 2026 · 第 4 組

## 功能

| 角色 | 功能 |
| --- | --- |
| 居民（免登入） | 示意地圖、QR Code／毛色認狗、犬隻頁、四級匿名回報、用 8 碼代碼查詢回應 |
| 餵養志工 | 示範登入、收件匣一鍵回覆、拍照加點選建檔、語音備忘、照護任務卡、請代班 |
| 里辦公處 | 72 小時逾時清單、A4 紙本對照表列印 |

## 技術

- Kotlin，XML Layout + ViewBinding，Material 3
- SQLite（8 張資料表，見 [docs/database_schema.md](docs/database_schema.md)）
- 系統相機拍照、ZXing QR Code、MediaRecorder 語音、PrintManager 列印
- Android Keystore AES-GCM 加密照顧者姓名與聯絡方式；照片會移除 EXIF
- minSdk 24、targetSdk 35

## 建置

用 Android Studio 開啟本資料夾後按 Run，或執行：

```
gradlew assembleDebug
```

APK 會產生在 `app/build/outputs/apk/debug/app-debug.apk`。第一次啟動時會自動建立示範資料。

## 已知限制

- LINE 登入是示範帳號選擇，還沒串接 LINE Login SDK。
- 資料只存在本機，沒有後端。
- 地圖是示意圖，不是真實地圖。
