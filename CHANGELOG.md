# Changelog

Every version of live-updates-compat, newest first. Versions follow [Semantic Versioning](https://semver.org): before 1.0, a minor version may change the API.

The release workflow publishes the section whose heading matches `VERSION_NAME` in `gradle.properties` as the GitHub Release notes.

## [0.3.0]

- Published to Maven Central as `app.tigerduck:live-updates-compat`, signed. The `app.tigerduck` namespace is verified there, so no one else can publish under it. JitPack's `com.github.tigerduck-app:live-updates-compat` stops at `v0.2.0`, and builds only `dev-SNAPSHOT` from here.
- Nothing changes in the library's code or behavior.

## [0.2.0]

- Releases are tagged `v` and the version, so on JitPack this one is `com.github.tigerduck-app:live-updates-compat:v0.2.0`. 0.1.0 is renamed `v0.1.0` to match. `LiveUpdates.VERSION` stays `0.2.0`.
- The build has no warnings, and uses no Gradle API set to go in Gradle 10. Nothing changes in the library's behavior.

## [0.1.0]

The first release.

- `LiveUpdates.post` and `cancel`: one `LiveUpdate`, sent the way each skin needs it. A promoted post with a running chronometer on stock Android, Samsung's Now Bar extra on One UI 8.5 and later, the minutes as text on HyperOS, ColorOS and OriginOS, ColorOS's Live Alerts card layout, and vivo's SuperX countdown on overseas vivo ROMs.
- The minutes, where a skin shows them as text, are posted again as each minute changes, by the library itself, also after the app's process has died.
- A timeout past the end of the countdown, so a post never counts into negative time on a skin that freezes the app.
- Small icons made from one vector for each skin that draws a vector wrong, with the app's own variants used in their place when it has them.
- `LiveUpdates.support`, `promotionSettingsIntent` and `notificationSettingsIntent`: whether the chip shows, and the page that fixes it.
- `LiveUpdates.backgroundSupport` and `backgroundSettingsIntent`: whether the app may run in the background, read on vivo and ColorOS from the battery-optimization whitelist their own battery managers put the app on, App info with its battery row highlighted, and `backgroundSettingsSteps`: where to tap from there, in the phone's own words and system language.
- The library declares `<queries>` for the vivo and ColorOS settings apps it reads those words from.
- `DeviceSkin`: the skin table behind all of it.
- `LiveUpdates.VERSION`.
- The library declares `POST_PROMOTED_NOTIFICATIONS`.
