# live-updates-compat

**English** | [繁體中文](README.zh-TW.md)

One Android **Live Update** (Android 16 promoted ongoing notification) that shows correctly on every major Android skin.

> **Status: early.** Before 1.0, a minor version may change the API: see [CHANGELOG.md](CHANGELOG.md) before updating.

## Why

`NotificationManagerCompat.canPostPromotedNotifications()` returning `true` does not mean a chip or island appears. Each skin draws Live Updates its own way:

- Some read the countdown timer and some never do.
- One needs a vendor extra before it shows anything.
- One ships the per-app switch off.
- Some freeze the app and delete or delay its alarms, so a countdown can outlive its end and run into negative time.

An app that posts a plain AOSP Live Update gets a different result on each phone. This library lets the app describe the Live Update once, and handles what each skin needs.

## What each skin needs

Measured on real devices with [IslandCheck](https://github.com/tigerduck-app/android-dynamic-island-test). Details and evidence are in IslandCheck's README.

> [!IMPORTANT]
> **Phones from Chinese brands: overseas ROMs only.** For Xiaomi, OPPO, OnePlus, realme, vivo and Honor, this library covers the overseas ROMs, such as those sold in Taiwan, Hong Kong and Macau. Mainland China ROMs go through a separate approval channel for these surfaces. The library very likely does not work on them, and they are outside its testing.

| Skin | What it draws | What the library does |
| --- | --- | --- |
| AOSP / Pixel | Status-bar chip; the countdown ticks by itself | Posts a standard promoted notification |
| Samsung One UI 8.5, 9.0 | A plain promoted post gets **no chip**; only the Now Bar pipeline draws one | Adds the one extra that admits it: `android.ongoingActivityNoti.automation` |
| Samsung One UI 8.0 and earlier | No chip at all, whatever the app sends | Reports it as unsupported, so the app does not send the user to a setting that changes nothing |
| Xiaomi HyperOS 3 | Island shows the short critical text and **never reads the timer** | Puts the minutes left in the short critical text and re-posts it each time the minute changes |
| OPPO ColorOS 16 (also OnePlus, realme) | Same as HyperOS. The per-app "Live Alerts" switch **ships off**. The Live Alerts card reads only sub text and `ProgressStyle` | Static minutes, a settings deep link that highlights the switch, and a card-shaped layout |
| vivo OriginOS 6 | Island ignores the AOSP timer, but runs a countdown itself when handed vivo's **SuperX** extras | Sends the countdown as SuperX extras without promotion, so it ticks every second, even with the app frozen |
| Honor MagicOS 10 | Chip ticks the timer; the island grays any small icon that is not a bitmap | Supplies a one-color bitmap icon |

Every skin also gets a safety net:

- **`setTimeoutAfter`, set to the end of the countdown + 10 s.** vivo deletes a frozen app's alarms, ColorOS rewrites exact alarms into windows of up to 90 s, and Honor delivered late. A post with no timeout would stay up after its end and count into negative time. The system takes this one down by itself.
- A **frozen debug clock** gets no timeout, so a held preview is never dismissed by real time.

Not tested here: a maintainer reports that Sony Xperia and Motorola draw Live Updates with the stock AOSP chip.

## What is not possible

- **HyperOS's focus notification** (焦點通知) has a timer that ticks by itself. The framework, though, only marks posts from apps it lets in, and a third-party app's post was not marked.
- **ColorOS's capsule timer**, as its clock app uses it, is an OPPO-signed card sent through OPPO's own service. No other app can supply one.

On those two skins the minutes-left text, re-posted each minute, is the best available.

## Install

From Maven Central, which most Android projects already have:

```kotlin
// build.gradle.kts
dependencies {
    implementation("app.tigerduck:live-updates-compat:0.3.0")
}
```

Releases are signed. Up to 0.2.0 they came through JitPack as `com.github.tigerduck-app:live-updates-compat:v0.2.0`.

minSdk 23. Its only dependency is `androidx.core`.

## Use

```kotlin
val update = LiveUpdate(
    id = 1,
    channelId = "live_updates",          // a channel the app has created
    title = "Data Structures",
    text = "In class · 09:10–12:10",
    details = listOf("TR-313", "Prof. Chen"),
    countdownTo = classEnd.toEpochMilli(), // wall-clock milliseconds
    progress = 0.4f,
    tapIntent = openClass,
    icon = LiveUpdateIcon(R.drawable.ic_notification),
    color = brandColor,
)

LiveUpdates.post(context, update)   // the path this phone needs
LiveUpdates.cancel(context, id = 1) // whichever path it went up on
```

The library posts or takes down **what the app asks for**. Deciding what to show, and when, stays with the app: post again with the same `id` when the content changes or the bar should move.

- **Redraws.** Where the island shows the minutes left as text, the library posts them again as the minute changes, by itself. It keeps doing so after the app's process has died, and asks for no permission: the alarm is exact only if the app already holds the exact-alarm permission. Without it, Android may deliver each redraw up to about 45 seconds late (seen on HyperOS and ColorOS), so the text can lag the minute by that much.
- **Icons.** One vector is enough. Where a skin draws a vector wrong, the library makes what it needs from it at run time. An app may supply its own `white`, `nonVector` or `bitmap` variant instead; see `LiveUpdateIcon`.
- **Sound.** A post stays silent unless `alert = true`; an alerting post replaces the old one, so the system alerts again.
- **Anything else** (lock screen visibility, actions): `customize = { builder -> … }` runs last, on the builder the library made.
- The library declares `POST_PROMOTED_NOTIFICATIONS`, which Android 16 needs before it promotes anything. The app still asks for `POST_NOTIFICATIONS` itself.

Whether the chip shows, and the settings page that fixes it:

```kotlin
when (LiveUpdates.support(context)) {
    LiveUpdateSupport.SUPPORTED -> Unit
    LiveUpdateSupport.NEEDS_USER_SWITCH ->
        context.startActivity(LiveUpdates.promotionSettingsIntent(context)) // highlights ColorOS's switch
    LiveUpdateSupport.UNSUPPORTED -> Unit // no chip on this phone; still a notification in the shade
}
```

Whether the app may run in the background, and the way to the switch that fixes it:

```kotlin
if (LiveUpdates.backgroundSupport(context) == BackgroundSupport.NEEDS_USER_SWITCH) {
    // Where to tap from there, in the phone's own words, e.g. [Battery usage, Allow background activity]
    val steps = LiveUpdates.backgroundSettingsSteps(context)
    context.startActivity(LiveUpdates.backgroundSettingsIntent(context)) // App info, battery row highlighted
}
```

- On vivo and ColorOS (OPPO, OnePlus, realme), the default battery mode holds the app back while Android reports nothing wrong: vivo deletes the app's alarms about ten seconds after it leaves the foreground, and ColorOS delivers them late. The library reads the user's choice from the battery-optimization whitelist, which vivo's "Allow background power usage" and ColorOS's "Allow background activity" put the app on. Measured on Android 16; OnePlus, realme and older ROMs are assumed to work the same, since a wrong guess there asks for a switch that is already on rather than hiding one that is off.
- The whitelist shows that choice one way only. An app that puts itself on it (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), or a user who does so from Android's battery-optimization list, reads as `ALLOWED` while the vendor setting stays at its default.
- Neither skin lets another app open that switch, so the intent opens App info with its battery row highlighted. On ColorOS the switch is on the next page; on vivo it is under "Background power control" there.
- `backgroundSettingsSteps` gives the labels to tap from App info on, read from the phone's own settings apps in its **system** language, which is what those pages show whatever language the app is in. It is null where a label cannot be read. It loads those apps' resources, so call it off the main thread. The library declares `<queries>` for those apps (`com.android.settings`, `com.iqoo.powersaving`, `com.oplus.battery`) so it can read them.
- Everywhere else the answer is Android's own background restriction.

`DeviceSkin.current()` is the table behind all of this, for an app that wants to make its own decisions.

## Versions

Versions follow [Semantic Versioning](https://semver.org); before 1.0, a minor version may change the API. [CHANGELOG.md](CHANGELOG.md) says what each one changed, and `LiveUpdates.VERSION` gives the version at run time, for a bug report.

Changes land on `dev`. Merging `dev` into `main` releases the version set in `gradle.properties`: CI signs it and publishes it to Maven Central, then tags it `v` and the version (`v0.3.0`) and publishes the GitHub Release. To try what is on `dev` before then, add `maven("https://jitpack.io")` to your repositories and depend on `com.github.tigerduck-app:live-updates-compat:dev-SNAPSHOT`, which JitPack builds from the branch.

## Contributing

Measurements from more phones are welcome, especially skins and versions not in the table. Run IslandCheck on the phone, and open an issue with the model, the skin version and what the island or chip drew.

## Not affiliated

This project is not affiliated with Google, Samsung, Xiaomi, OPPO, OnePlus, realme, vivo, Honor, Sony or Motorola. The behavior above comes from publicly readable device state (`dumpsys`, `getprop`) and from decompiling system apps on our own devices, for interoperability. The repo contains no vendor code.

## License

[Apache License 2.0](LICENSE)
