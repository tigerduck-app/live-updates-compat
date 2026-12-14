# live-updates-compat

[English](README.md) | **繁體中文**

讓一則 Android **即時更新**（Live Updates，Android 16 的 promoted ongoing notification）在各大廠牌的系統上都正確顯示。

> **狀態：初期。** 程式碼正從 [TigerDuck](https://github.com/tigerduck-app/tigerduck-app-android) 的 Android App 抽出來，那邊目前已經在使用。下面的 API 是草案，第一個版本釋出前還會改。

## 為什麼需要

`NotificationManagerCompat.canPostPromotedNotifications()` 回傳 `true`，不代表狀態列的膠囊或島一定會出現。各家系統畫即時更新的方式都不一樣：

- 有的會讀倒數計時，有的完全不讀。
- 有一家一定要多帶廠商自己的 extra，才會顯示任何東西。
- 有一家的單一 App 開關預設是關的。
- 有的會凍結 App、刪掉或延後它的鬧鐘，倒數結束後還掛在那裡，甚至算成負的。

只發一則標準 AOSP 即時更新的 App，在每支手機上的結果都不同。這個函式庫讓 App 只要描述一次即時更新，每家系統需要的處理交給它。

## 各家系統需要什麼

以下是用 [IslandCheck](https://github.com/tigerduck-app/android-dynamic-island-test) 和 TigerDuck 在實機上量到的結果。細節和證據在 IslandCheck 的 README。

> [!IMPORTANT]
> **大陸廠牌的手機僅適用於海外版本。** 小米、OPPO、OnePlus、realme、vivo、Honor 的手機，本模組只適用於海外版本（例如台港澳販售的機型）。中國大陸內地版本的這些功能會走另一條審批通道，本模組非常可能不適用，也不在本模組的測試範圍內。

| 系統 | 畫出來的樣子 | 函式庫的做法 |
| --- | --- | --- |
| AOSP／Pixel | 狀態列膠囊，倒數自己會跑 | 發標準的 promoted 通知 |
| Samsung One UI 8.5、9.0 | 一般的 promoted 通知**不會有膠囊**，只有 Now Bar 的流程畫得出來 | 加上放行它的那一個 extra：`android.ongoingActivityNoti.automation` |
| Samsung One UI 8.0 以前 | 不管 App 送什麼都沒有膠囊 | 回報為不支援，App 就不會把使用者帶去一個改了也沒用的設定頁 |
| 小米 HyperOS 3 | 島上顯示 short critical text，**從不讀計時** | 把剩幾分鐘放進 short critical text，每次分鐘數變了就重發 |
| OPPO ColorOS 16（OnePlus、realme 也是） | 跟 HyperOS 一樣；單一 App 的「即時提醒」開關**預設關閉**；即時提醒卡片只讀 sub text 和 `ProgressStyle` | 靜態分鐘數、會反白那個開關的設定頁連結、照卡片排的版面 |
| vivo OriginOS 6 | 島不讀 AOSP 計時，但收到 vivo 的 **SuperX** extra 時會自己跑倒數 | 用 SuperX extra 送倒數、不申請 promotion，每秒都會跳，App 被凍結時也照跑 |
| Honor MagicOS 10 | 膠囊會跑計時；島會把非點陣圖的小圖示變灰 | 提供單色的點陣圖圖示 |

每家系統都會多一道保險：

- **`setTimeoutAfter`，設在倒數結束後 10 秒。** vivo 會刪掉被凍結 App 的鬧鐘，ColorOS 會把精確鬧鐘改成最多 90 秒的時間窗，Honor 也送得晚。沒有逾時的通知會在結束後一直掛著、倒數算成負的；有了它，系統會自己把通知收掉。
- **偵錯時鐘凍結**時不設逾時，被凍住的預覽不會被真實時間收掉。

尚未在這裡測過：有維護者回報 Sony Xperia 和 Motorola 是用原生的 AOSP 膠囊顯示即時更新。

## 做不到的

- **HyperOS 的焦點通知**有會自己跑的計時，但只有系統放行的 App 發的通知才會被標記，第三方 App 發的沒有被標記。
- **ColorOS 時鐘用的膠囊計時**，是透過 OPPO 自家服務送出、由 OPPO 簽章的卡片，其他 App 拿不到。

這兩家目前最好的做法，就是剩幾分鐘的文字、每分鐘重發一次。

## API 草案

```kotlin
val update = LiveUpdate(
    id = 1,
    channelId = "live_updates",
    title = "Data Structures",
    text = "In class · 09:10–12:10",
    countdownTo = classEnd,   // java.time.Instant
    progress = 0.4f,          // 可省略
    tapIntent = openClass,    // PendingIntent
)

LiveUpdates.post(context, update)   // 依這支手機選擇發送方式
LiveUpdates.cancel(context, id = 1) // 不管當初用哪種方式發的都會收掉
LiveUpdates.support(context)        // SUPPORTED、NEEDS_USER_SWITCH 或 UNSUPPORTED
```

函式庫只負責發出或收掉 **App 要它發的東西**；要顯示什麼、什麼時候顯示，還是由 App 決定。

有些系統每分鐘都要重畫一次。在這些系統上，函式庫會告訴 App 下一次什麼時候該重畫，或自己排程，這部分還在設計。

## 規劃

各家系統的即時更新邏輯之後**只放在這裡**。[TigerDuck](https://github.com/tigerduck-app/tigerduck-app-android) 和 [IslandCheck](https://github.com/tigerduck-app/android-dynamic-island-test) 都改成依賴這個函式庫，新手機的發現只要改一次，兩邊都會生效。

1. 從 TigerDuck 抽出程式碼：各家系統的判斷、Samsung 和 vivo 的 extra、靜態倒數、圖示和設定頁連結。
2. 第一個版本透過 JitPack 釋出，之後再上 Maven Central。
3. TigerDuck 改用這個函式庫，並移除自己那份。
4. IslandCheck 也改用：實際的發送方式和廠牌判斷都來自函式庫。它的實驗通道（一般 AOSP 通知、Samsung 的卡片通道、小米的焦點通知等）保留原始內容，因為它們本來就是用來測試函式庫不做的事。

## 參與貢獻

歡迎提供更多手機的測量結果，尤其是表格裡還沒有的系統和版本。在手機上跑 IslandCheck，然後開一個 issue，附上型號、系統版本，以及島或膠囊畫出了什麼。

## 非官方專案

本專案與 Google、Samsung、小米、OPPO、OnePlus、realme、vivo、Honor、Sony、Motorola 都沒有關係。上述行為來自裝置上公開可讀的狀態（`dumpsys`、`getprop`），以及為了互通性，反編譯我們自己裝置上的系統 App 得到的結果。本專案不含任何廠商的程式碼。

## 授權

[Apache License 2.0](LICENSE)
