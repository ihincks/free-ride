# Platform

## Devices

- **PLAT-1** `[impl, unverified]` The phone app **must** run on any Android phone with
  Android 13 (API 33) or later and Bluetooth Low Energy. It **must not** depend on features of
  a particular manufacturer or model.
- ~~**PLAT-2**~~ *Removed 2026-12-19, with the watch app (see 03-heart-rate.md).* The watch app ran on
  Wear OS 4 (API 33) or later.
- **PLAT-3** `[impl, unverified]` Reference test devices. Behavior **should** be checked on each before a
  requirement is marked `[impl]`:

  | Device | Role | Notes |
  |---|---|---|
  | Google Pixel 8 | primary phone | Paired with the watch as its companion phone |
  | Samsung Galaxy A54 | test phone | Shipped with Android 13 (the minimum supported version). Samsung battery optimization applies (PLAT-7). Not the watch's companion phone, but can still read its shared heart rate (03-heart-rate.md). |
  | Google Pixel Watch 2 | heart-rate sensor | Share heart rate turned on |

- ~~**PLAT-4**~~ *Removed 2026-12-19, with the watch app.* The phone and watch apps had to share the
  same `applicationId` and signing key for the Wearable Data Layer.

## Permissions

- **PLAT-5** `[impl, unverified]` The phone app requests `BLUETOOTH_SCAN` (declared
  `neverForLocation`) and `BLUETOOTH_CONNECT` at launch. It **must not** require location permission.
  If permissions are denied, the app **must** still open; Bluetooth features (bike and heart-rate sensor) stay unavailable.
- ~~**PLAT-6**~~ *Removed 2026-12-19, with the watch app.* The watch app requested heart-rate permission
  (`BODY_SENSORS` up to API 35, `health.READ_HEART_RATE` on API 36+) when the rider tapped Start.
- **PLAT-7** `[planned]` On phones that aggressively stop background apps (Samsung in particular), the app
  **should** tell the rider how to exempt Ride from battery optimization if the bike link keeps dropping.
- **PLAT-10** `[impl, unverified]` For the morning reminder (PLAN-30 to PLAN-33), the phone app declares `POST_NOTIFICATIONS`,
  asked for when the rider turns the reminder on (never at launch; it's also asked for when a ride starts, PLAT-11); `USE_EXACT_ALARM`, granted at install,
  so the reminder comes on time when the phone is idle (Play's policy limits that permission to alarm and calendar
  apps, but it doesn't apply to a sideloaded app, PLAT-9); and `RECEIVE_BOOT_COMPLETED`, to set the reminder again
  after a restart. If exact alarms aren't allowed anyway, the reminder still comes, possibly some minutes late.
- **PLAT-11** `[impl, unverified]` For the ride service (RIDE-39 to RIDE-41), the phone app declares `FOREGROUND_SERVICE`,
  `FOREGROUND_SERVICE_CONNECTED_DEVICE` and `WAKE_LOCK`, all granted at install. When a ride starts and
  notifications aren't allowed, it asks for `POST_NOTIFICATIONS` (PLAT-10), so the ride's notification can show.
  Android stops showing that request after the rider declines it twice.

## Build

- **PLAT-8** `[impl]` The project builds from the command line with `./build.sh`, using the toolchain in
  `~/.cache/ride-toolchain`. Android Studio is not required.
- **PLAT-9** `[impl]` Debug builds are what get installed. Release signing is out of scope.

## Open questions

- Is the bike link reliable on the A54 with the screen on during a 60-minute ride?
