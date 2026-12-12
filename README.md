# NETPULSE — Colling Studio

Professional network diagnostics for Android. Kotlin · Jetpack Compose · Material 3 · MVVM · Room · DataStore · OkHttp · Glance.
Package `com.collingstudio.netpulse`, min Android 8.0 (API 26), Polish + English, dark/light/system themes.

## Build the APK

**GitHub Actions (recommended):** push the project to a repo; the workflow in `.github/workflows/build.yml` runs unit tests and builds
`app-debug.apk` (Actions → latest run → Artifacts → `netpulse-debug-apk`).

**Locally:** open the folder in Android Studio (Koala+ / JDK 17) or run `./gradlew :app:assembleDebug`.
APK: `app/build/outputs/apk/debug/app-debug.apk`. Tests: `./gradlew :app:testDebugUnitTest`.

## Features

| Area | What it does |
|---|---|
| Dashboard | Connection status, latest real measurement (or an empty state), big START TEST button |
| Speed test | TCP-handshake ping/jitter/loss, parallel HTTPS download (25 MB per request) and upload (bounded, growing bodies) over a fixed time window, live gauge, server + duration. Only complete tests are saved. |
| Network analyzer | Connection type, local IPs, DNS servers, interface, capabilities; public IP only on button tap |
| DNS diagnostics | Resolve time (first vs cached), error classification, control-domain comparison and a plain-language verdict |
| Traceroute | Hop by hop with configurable max hops/timeout and Stop |
| Wi-Fi analyzer | SSID, BSSID, dBm, frequency, channel, link speed, nearby APs and channel usage |
| Live monitor | Foreground service, loss/restore detection (system callback + TCP probes), stability graph, event log |
| History | Room database, filters, trend graphs, detail view, delete, clear all, CSV export (Storage Access Framework + share sheet) |
| Widgets | Glance: Network Status and Last Speed Test (both with Refresh) |
| Notifications | Lost / restored / monitoring status, fixed IDs so they never pile up |
| Settings | Language, theme, notifications, monitoring, speed-test endpoint & durations, history management, delete all data |

## Architecture

`data/` (Room, DataStore, CSV) · `network/` (engines, monitor, runner) · `service/` · `widget/` · `ui/` (theme, components, screens, ViewModels).
`AppContainer` wires everything manually; ViewModels read repositories/engines and expose `StateFlow`.
Long-running work (speed test, monitor) lives in app-scoped objects so it survives navigation.

## Privacy — when the internet is contacted

No accounts, ads, analytics or cloud backend; `allowBackup=false`; everything is stored locally.
- Speed test: speed server (default `speed.cloudflare.com`, configurable) and ping host (default `1.1.1.1:443`).
- Live monitor: probe host (default `1.1.1.1:443`), only while monitoring is on.
- Public IP: `api.ipify.org`, only when you tap the lookup button.
- DNS diagnostics: the domain you type and `example.com` through the device resolver.
- Ping/Traceroute: the host you type.

Permissions: INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, CHANGE_WIFI_STATE (scan), ACCESS_FINE_LOCATION (requested only in Wi-Fi Analyzer — Android requires it for SSID/BSSID/scans; location is never read or stored), POST_NOTIFICATIONS, FOREGROUND_SERVICE(+SPECIAL_USE).

## Known limitations (Android restrictions, with the chosen alternative)

- **No raw ICMP:** ping = TCP connect time (port 443 by default). Traceroute uses the system `ping -t <ttl>` binary; devices/ROMs without it show an "unsupported" message. Hop times are approximate (process overhead is measured and subtracted); some routers never answer.
- **Wi-Fi scans** are throttled by Android (about 4 per 2 minutes) and need Location services on.
- **Mobile signal/generation** is not shown (would need the phone-state permission).
- **Monitor** is not sticky: if Android kills the process, restart it from the app. Battery-optimization may delay checks on some vendors' ROMs.
- **Speed server** must expose Cloudflare-style `/__down?bytes=N` and `/__up`. If Cloudflare changes or rate-limits, set another compatible server in Settings.
- Upload live gauge counts bytes handed to the socket; the final upload result counts only completed requests.

## Tests

`app/src/test`: CSV escaping/format, ping/jitter/loss math, traceroute output parsing, Wi-Fi channel mapping, host validation.
