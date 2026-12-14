# live-updates-compat

**English** | [繁體中文](README.zh-TW.md)

One Android **Live Update** (Android 16 promoted ongoing notification) that shows correctly on every major Android skin.

> **Status: early.** The code is being extracted from [TigerDuck](https://github.com/tigerduck-app/tigerduck-app-android)'s Android app, where it runs today. The API below is a draft and will change before the first release.

## Why

`NotificationManagerCompat.canPostPromotedNotifications()` returning `true` does not mean a chip or island appears. Each skin draws Live Updates its own way:

- Some read the countdown timer and some never do.
- One needs a vendor extra before it shows anything.
- One ships the per-app switch off.
- Some freeze the app and delete or delay its alarms, so a countdown can outlive its end and run into negative time.

An app that posts a plain AOSP Live Update gets a different result on each phone. This library lets the app describe the Live Update once, and handles what each skin needs.

## What each skin needs

Measured on real devices with [IslandCheck](https://github.com/tigerduck-app/android-dynamic-island-test) and in TigerDuck. Details and evidence are in IslandCheck's README.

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
| Honor MagicOS 10 | Chip ticks the timer; the island greys any small icon that is not a bitmap | Supplies a one-colour bitmap icon |

Every skin also gets a safety net:

- **`setTimeoutAfter`, set to the end of the countdown + 10 s.** vivo deletes a frozen app's alarms, ColorOS rewrites exact alarms into windows of up to 90 s, and Honor delivered late. A post with no timeout would stay up after its end and count into negative time. The system takes this one down by itself.
- A **frozen debug clock** gets no timeout, so a held preview is never dismissed by real time.

Not tested here: a maintainer reports that Sony Xperia and Motorola draw Live Updates with the stock AOSP chip.

## What is not possible

- **HyperOS's focus notification** (焦點通知) has a timer that ticks by itself. The framework, though, only marks posts from apps it lets in, and a third-party app's post was not marked.
- **ColorOS's capsule timer**, as its clock app uses it, is an OPPO-signed card sent through OPPO's own service. No other app can supply one.

On those two skins the minutes-left text, re-posted each minute, is the best available.

## Draft API

```kotlin
val update = LiveUpdate(
    id = 1,
    channelId = "live_updates",
    title = "Data Structures",
    text = "In class · 09:10–12:10",
    countdownTo = classEnd,   // java.time.Instant
    progress = 0.4f,          // optional
    tapIntent = openClass,    // PendingIntent
)

LiveUpdates.post(context, update)   // picks the path for this phone
LiveUpdates.cancel(context, id = 1) // whichever path it went up on
LiveUpdates.support(context)        // SUPPORTED, NEEDS_USER_SWITCH or UNSUPPORTED
```

The library posts or takes down **what the app asks for**. Deciding what to show, and when, stays with the app.

Some skins need the post redrawn each minute. For those, the library will tell the app when the next redraw is due, or schedule it itself. That is still being designed.

## Roadmap

The per-skin Live Update logic will live **only here**. [TigerDuck](https://github.com/tigerduck-app/tigerduck-app-android) and [IslandCheck](https://github.com/tigerduck-app/android-dynamic-island-test) both depend on this library, so a finding from a new phone is fixed once, for both.

1. Extract the code from TigerDuck: the per-skin decisions, the Samsung and vivo extras, the static countdown, the icons and the settings deep links.
2. First release through JitPack. Maven Central later.
3. Switch TigerDuck over to the library, and remove its own copy.
4. Switch IslandCheck over too. Its real posting path and vendor detection come from the library. Its experiment lanes (a plain AOSP post, Samsung's card lane, Xiaomi's focus notification and the like) keep their raw payloads, because they exist to test what the library does not do.

## Contributing

Measurements from more phones are welcome, especially skins and versions not in the table. Run IslandCheck on the phone, and open an issue with the model, the skin version and what the island or chip drew.

## Not affiliated

This project is not affiliated with Google, Samsung, Xiaomi, OPPO, OnePlus, realme, vivo, Honor, Sony or Motorola. The behaviour above comes from publicly readable device state (`dumpsys`, `getprop`) and from decompiling system apps on our own devices, for interoperability. The repo contains no vendor code.

## License

[Apache License 2.0](LICENSE)
