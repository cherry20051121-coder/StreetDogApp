# 街犬共管地圖：資料庫結構（Database Schema）

- 資料庫：SQLite（Android `SQLiteOpenHelper`），檔名 `streetdog.db`，版本 1
- 共 8 張資料表
- 時間欄位一律存 Unix 毫秒（INTEGER）

## ER 圖

```mermaid
erDiagram
    caretakers ||--o{ feeding_points : "主要照顧"
    caretakers ||--o{ point_backups : "擔任備援"
    feeding_points ||--o{ point_backups : "有備援"
    feeding_points ||--o{ dogs : "所屬"
    dogs ||--o{ dog_photos : "照片"
    dogs ||--o| care_tasks : "照護任務"
    feeding_points ||--o{ reports : "發生地點"
    dogs |o--o{ reports : "被回報"
    feeding_points ||--o{ substitute_requests : "請代班"
    caretakers ||--o{ substitute_requests : "發出／接受"
```

## 資料表說明

### 1. caretakers 照顧者
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| caretaker_id | INTEGER | PK | 照顧者編號 |
| line_user_id | TEXT | UNIQUE, NOT NULL | LINE 帳號識別碼（登入用） |
| display_code | TEXT | NOT NULL | 對外顯示代號，例如 A-01 |
| real_name_encrypted | TEXT | | 真實姓名，以 Android Keystore AES-GCM 加密 |
| contact_encrypted | TEXT | | 聯絡方式，加密儲存 |

### 2. feeding_points 餵食點
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| point_id | INTEGER | PK | 餵食點編號 |
| letter | TEXT | NOT NULL | 區域代號 A／B／C |
| public_name | TEXT | NOT NULL | 對外名稱（模糊） |
| private_name | TEXT | NOT NULL | 實際位置，只給照顧者看 |
| village | TEXT | NOT NULL | 所屬村里 |
| geohash | TEXT | NOT NULL | 6 碼 geohash，只到約 1 公里的精度 |
| map_x, map_y | REAL | NOT NULL | 示意地圖上的座標 |
| primary_caretaker_id | INTEGER | FK → caretakers, NOT NULL | 主要照顧者 |

### 3. point_backups 餵食點備援人
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| point_id | INTEGER | PK（複合）, NOT NULL | 餵食點 |
| caretaker_id | INTEGER | PK（複合）, NOT NULL | 備援照顧者，每點最多 2 位（程式控管） |

### 4. dogs 犬隻檔案
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| dog_id | INTEGER | PK, AUTOINCREMENT | 犬隻編號 |
| code | TEXT | UNIQUE, NOT NULL | 公開編號，例如 CY-A-01 |
| name | TEXT | NOT NULL | 名字 |
| coat | TEXT | NOT NULL | 毛色 |
| neuter_status | INTEGER | NOT NULL | 0 不確定、1 已結紮、2 未結紮 |
| vaccine_date | INTEGER | | 最近一次疫苗日期，空值代表尚未確認 |
| temperament_tags | TEXT | NOT NULL | 個性標籤，以「\|」分隔 |
| feeding_point_id | INTEGER | FK → feeding_points, NOT NULL | 所屬餵食點 |
| status | TEXT | NOT NULL | 狀態，例如「在地照顧中」 |
| updated_at | INTEGER | NOT NULL | 最後更新時間 |

### 5. dog_photos 犬隻照片
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| photo_id | INTEGER | PK, AUTOINCREMENT | 照片編號 |
| dog_id | INTEGER | NOT NULL | 對應犬隻 |
| uri | TEXT | NOT NULL | 照片位置（已去除 EXIF 定位資訊） |
| angle | INTEGER | NOT NULL | 0 正面、1 左側、2 右側 |

### 6. reports 匿名回報
**刻意不設任何回報者欄位**，匿名是從資料結構保證的。

| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| report_id | INTEGER | PK, AUTOINCREMENT | 回報編號 |
| dog_id | INTEGER | | 對應犬隻，不確定是哪隻時可為空 |
| point_id | INTEGER | NOT NULL | 發生區域 |
| level | INTEGER | NOT NULL | 0 詢問、1 觀察、2 追人、3 攻擊 |
| description | TEXT | NOT NULL | 狀況描述 |
| photo | TEXT | | 附加照片 |
| created_at | INTEGER | NOT NULL | 回報時間 |
| response_text | TEXT | | 志工回覆內容 |
| responded_at | INTEGER | | 回覆時間 |
| access_code | TEXT | UNIQUE, NOT NULL | 8 碼查詢代碼，居民用它查回覆 |
| authority_synced | INTEGER | NOT NULL | 是否已同步主管機關，只有 level 3 會是 1 |
| escalated_at | INTEGER | | 超過 72 小時未回應、通知里長的時間 |

### 7. care_tasks 照護任務卡
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| task_id | INTEGER | PK, AUTOINCREMENT | 任務編號 |
| dog_id | INTEGER | UNIQUE, NOT NULL | 對應犬隻，一隻狗一張任務卡 |
| medication | TEXT | NOT NULL | 用藥，例如心絲蟲藥 |
| med_place | TEXT | NOT NULL | 藥品放置位置 |
| feeding_note | TEXT | NOT NULL | 餵食注意事項 |
| taboo_dog_id | INTEGER | | 不能一起餵的狗 |
| taboo_note | TEXT | NOT NULL | 禁忌說明 |
| voice_memo_url | TEXT | | 語音備忘錄檔案 |

### 8. substitute_requests 代班請求
| 欄位 | 型態 | 限制 | 說明 |
|---|---|---|---|
| request_id | INTEGER | PK, AUTOINCREMENT | 請求編號 |
| point_id | INTEGER | NOT NULL | 需要代班的餵食點 |
| from_caretaker_id | INTEGER | NOT NULL | 發出請求的照顧者 |
| status | TEXT | NOT NULL | PENDING 等待中、ACCEPTED 已接受、ENDED 已結束 |
| accepted_by | INTEGER | | 接受代班的照顧者 |
| created_at | INTEGER | NOT NULL | 發出時間 |

## 設計重點

1. **匿名回報**：reports 沒有回報者欄位，居民只靠 `access_code` 查詢回覆。
2. **保護個資**：照顧者姓名與聯絡方式加密儲存，對外只顯示 `display_code`。
3. **保護餵食點**：對外只顯示 `public_name` 與低精度 `geohash`，`private_name` 只給照顧者。
4. **分級處理**：只有 `level = 3`（攻擊）才會設 `authority_synced = 1`。
5. **72 小時升級**：level 大於 0、沒有回覆且超過 72 小時的回報，會寫入 `escalated_at` 並通知里長。
