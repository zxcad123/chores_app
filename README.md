# HouseholdManager

簡單的 Android 家務管理練習專案，使用 Kotlin + SQLite。

目前已完成：

- `Users` 與 `Chores` SQLite 資料表
- 預設家庭成員：`小明`、`小華`、`媽媽`、`爸爸`
- 新增家務並指定成員，日期自動帶入今天
- 家務完成按鈕，更新 `isDone = 1`
- 扣分功能，會更新 `score -= 扣分數`
- 排行榜依 `score DESC` 排序

## 專案說明

- 套件名稱：`com.example.householdmanager`
- 初始分數：每位成員 `100` 分
- UI 先做成單頁版本，方便你後續再拆成多頁

## 如何開啟

1. 用 Android Studio 開啟 `D:\\chores`
2. 讓 Gradle Sync 完成
3. 執行 `app`

## 下一步可以加

- 新增家務日期選擇器
- 完成家務自動加分
- 編輯 / 刪除家務
- 改成 Room
- 升級 Firebase 做多人同步
