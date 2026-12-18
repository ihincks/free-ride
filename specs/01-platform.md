# Platform

## Devices

- **PLAT-1** `[impl, unverified]` The phone app **must** run on any Android phone with
  Android 13 (API 33) or later and Bluetooth Low Energy. It **must not** depend on features of
  a particular manufacturer or model.
- **PLAT-2** `[impl, unverified]` The watch app **must** run on Wear OS 4 (API 33) or later,
  on a watch with a heart-rate sensor that supports Health Services exercises.
- **PLAT-3** `[impl, unverified]` Reference test devices. Behavior **should** be checked on each before a
  requirement is marked `[impl]`:

  | Device | Role | Notes |
  |---|---|---|
  | Google Pixel 8 | primary phone | Paired with the watch |
  | Samsung Galaxy A54 | test phone | Shipped with Android 13 (the minimum supported version). Samsung battery optimization applies (PLAT-7). Usually not paired with the watch, which exercises the no-watch path (03-watch.md). |
  | Google Pixel Watch | watch | Paired with the primary phone |

- **PLAT-4** `[impl]` The phone and watch apps **must** share the same `applicationId`
  (`io.ride.trainer`) and signing key, as the Wearable Data Layer requires.

## Permissions

- **PLAT-5** `[impl, unverified]` The phone app requests `BLUETOOTH_SCAN` (declared
  `neverForLocation`) and `BLUETOOTH_CONNECT` at launch. It **must not** require location permission.
  If permissions are denied, the app **must** still open; bike features stay unavailable.
- **PLAT-6** `[impl, unverified]` The watch app requests heart-rate permission when the
  rider taps Start: `BODY_SENSORS` on Wear OS up to API 35, `android.permission.health.READ_HEART_RATE`
  on API 36+. It also requests `ACTIVITY_RECOGNITION` and `POST_NOTIFICATIONS`, but only the heart-rate
  permission is required to start.
- **PLAT-7** `[planned]` On phones that aggressively stop background apps (Samsung in particular), the app
  **should** tell the rider how to exempt Ride from battery optimization if the bike link keeps dropping.

## Build

- **PLAT-8** `[impl]` The project builds from the command line with `./build.sh`, using the toolchain in
  `~/.cache/ride-toolchain`. Android Studio is not required.
- **PLAT-9** `[impl]` Debug builds are what get installed. Release signing is out of scope.

## Open questions

- Is the bike link reliable on the A54 with the screen on during a 60-minute ride?
