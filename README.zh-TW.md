# live-updates-compat

[English](README.md) | **繁體中文**

讓一則 Android **即時更新**（Live Updates，Android 16 的 promoted ongoing notification）在各大廠牌的系統上都正確顯示。

> **狀態：初期。** 1.0 之前，次版本號（minor）升級可能會改 API，更新前請先看 [CHANGELOG.md](CHANGELOG.md)。

## 為什麼需要

`NotificationManagerCompat.canPostPromotedNotifications()` 回傳 `true`，不代表狀態列的膠囊或島一定會出現。各家系統畫即時更新的方式都不一樣：

- 有的會讀倒數計時，有的完全不讀。
- 有一家一定要多帶廠商自己的 extra，才會顯示任何東西。
- 有一家的單一 App 開關預設是關的。
- 有的會凍結 App、刪掉或延後它的鬧鐘，倒數結束後還掛在那裡，甚至算成負的。

只發一則標準 AOSP 即時更新的 App，在每支手機上的結果都不同。這個函式庫讓 App 只要描述一次即時更新，每家系統需要的處理交給它。

## 各家系統需要什麼

以下是用 [IslandCheck](https://github.com/tigerduck-app/android-dynamic-island-test) 在實機上量到的結果。細節和證據在 IslandCheck 的 README。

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

## 安裝

從 Maven Central 取得，大部分 Android 專案本來就有設定：

```kotlin
// build.gradle.kts
dependencies {
    implementation("app.tigerduck:live-updates-compat:0.3.0")
}
```

釋出的版本都有簽章。0.2.0 及更早的版本是透過 JitPack 釋出，名稱為 `com.github.tigerduck-app:live-updates-compat:v0.2.0`。

minSdk 23，唯一的依賴是 `androidx.core`。

## 使用方式

```kotlin
val update = LiveUpdate(
    id = 1,
    channelId = "live_updates",          // App 已經建立好的頻道
    title = "Data Structures",
    text = "In class · 09:10–12:10",
    details = listOf("TR-313", "Prof. Chen"),
    countdownTo = classEnd.toEpochMilli(), // 實際時間的毫秒數
    progress = 0.4f,
    tapIntent = openClass,
    icon = LiveUpdateIcon(R.drawable.ic_notification),
    color = brandColor,
)

LiveUpdates.post(context, update)   // 依這支手機選擇發送方式
LiveUpdates.cancel(context, id = 1) // 不管當初用哪種方式發的都會收掉
```

函式庫只負責發出或收掉 **App 要它發的東西**；要顯示什麼、什麼時候顯示，還是由 App 決定：內容變了或進度條該前進時，用同一個 `id` 再發一次。

- **重畫**：島上用文字顯示剩餘分鐘數的系統，每換一分鐘函式庫會自己重發一次。App 的 process 結束後也會繼續，而且不需要任何權限：只有 App 本來就有精確鬧鐘權限時，才會用精確鬧鐘。沒有這個權限的話，Android 可能把每次重畫延後最多約 45 秒（在 HyperOS 和 ColorOS 上看到的），文字就會比實際分鐘數慢這麼多。
- **圖示**：一個向量圖就夠了。遇到會把向量圖畫錯的系統，函式庫會在執行時自己轉出需要的版本。App 也可以自己提供 `white`、`nonVector` 或 `bitmap` 版本，詳見 `LiveUpdateIcon`。
- **聲音**：除非 `alert = true`，否則不會發出聲音；要響的那次會先收掉舊的再發，讓系統再提醒一次。
- **其他設定**（鎖定畫面顯示、按鈕等）：`customize = { builder -> … }` 會在最後執行，拿到的是函式庫建好的 builder。
- 函式庫已經宣告 `POST_PROMOTED_NOTIFICATIONS`，Android 16 要有這個權限才會把通知升格成膠囊。`POST_NOTIFICATIONS` 權限仍然要由 App 自己要。

膠囊會不會出現，以及能修好它的設定頁：

```kotlin
when (LiveUpdates.support(context)) {
    LiveUpdateSupport.SUPPORTED -> Unit
    LiveUpdateSupport.NEEDS_USER_SWITCH ->
        context.startActivity(LiveUpdates.promotionSettingsIntent(context)) // 會標出 ColorOS 的開關
    LiveUpdateSupport.UNSUPPORTED -> Unit // 這支手機沒有膠囊，但通知欄裡仍然看得到
}
```

App 能不能在背景執行，以及通往修正開關的路：

```kotlin
if (LiveUpdates.backgroundSupport(context) == BackgroundSupport.NEEDS_USER_SWITCH) {
    // 接下來要點哪裡，用手機自己的字，例如 [耗電管理, 完全允許背景行為]
    val steps = LiveUpdates.backgroundSettingsSteps(context)
    context.startActivity(LiveUpdates.backgroundSettingsIntent(context)) // 應用程式資訊，電池那一列會閃一下
}
```

- vivo 和 ColorOS（OPPO、OnePlus、realme）的預設電池模式會壓住 App，Android 卻回報一切正常：vivo 在 App 離開前景約十秒後就刪掉它的鬧鐘，ColorOS 則延遲送達。函式庫從電池最佳化白名單讀出使用者的選擇：vivo 的「Allow background power usage」和 ColorOS 的「Allow background activity」都會把 App 加進白名單。只在 Android 16 上實測過；OnePlus、realme 與更舊的 ROM 也當作一樣處理，因為猜錯的代價是要求一個早已打開的開關，而不是藏起一個還關著的開關。
- 白名單只能單向反映那個選擇。App 自己加入白名單（`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`），或使用者從 Android 的電池最佳化清單加入，都會讀成 `ALLOWED`，但廠商的設定仍停在預設。
- 這兩家都不讓其他 App 直接開那個開關，所以這個 intent 開的是應用程式資訊頁，並讓電池那一列閃一下。ColorOS 的開關就在下一頁；vivo 則在下一頁的「Background power control」裡。
- `backgroundSettingsSteps` 回傳從應用程式資訊頁開始要點的項目名稱，直接從手機自己的設定 App 讀出，用的是手機的**系統語言**，因為那些頁面就是用系統語言顯示，不管 App 本身設成什麼語言。只要有一個讀不到就回傳 null。它會載入那些 App 的資源，所以請在主執行緒以外呼叫。函式庫為了讀這些字，宣告了對這些設定 App 的 `<queries>`（`com.android.settings`、`com.iqoo.powersaving`、`com.oplus.battery`）。
- 其他手機用的是 Android 自己的背景限制。

這一切背後的對照表是 `DeviceSkin.current()`，想自己做判斷的 App 可以直接用。

## 版本

版本號遵循 [Semantic Versioning](https://semver.org)；1.0 之前，次版本號更新時 API 可能會改。每個版本改了什麼寫在 [CHANGELOG.md](CHANGELOG.md)，執行時可以用 `LiveUpdates.VERSION` 取得版本號，方便回報問題。

修改都先進 `dev`。`dev` merge 進 `main` 時，就會釋出 `gradle.properties` 裡設定的版本：CI 會先簽章並發布到 Maven Central，再打上 `v` 加版本號的 tag（`v0.3.0`）、發布 GitHub Release。想先試 `dev` 上的版本，可以在 repositories 加上 `maven("https://jitpack.io")`，再依賴 `com.github.tigerduck-app:live-updates-compat:dev-SNAPSHOT`，JitPack 會從這個 branch 建置。

## 參與貢獻

歡迎提供更多手機的測量結果，尤其是表格裡還沒有的系統和版本。在手機上跑 IslandCheck，然後開一個 issue，附上型號、系統版本，以及島或膠囊畫出了什麼。

## 非官方專案

本專案與 Google、Samsung、小米、OPPO、OnePlus、realme、vivo、Honor、Sony、Motorola 都沒有關係。上述行為來自裝置上公開可讀的狀態（`dumpsys`、`getprop`），以及為了互通性，反編譯我們自己裝置上的系統 App 得到的結果。本專案不含任何廠商的程式碼。

## 授權

[Apache License 2.0](LICENSE)
