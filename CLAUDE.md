# Ride: notes for Claude

Personal indoor-cycling app: an Android phone app for a Bowflex C6, with heart rate from a Bluetooth
sensor (e.g. a Pixel Watch with "Share heart rate" on). There is no watch app any more.
Sideloaded only. Start with `specs/README.md`.

## Spec-driven development

`specs/` is the source of truth. For any change in behavior:

1. **Spec first.** Add or edit requirements in the relevant `specs/*.md`, with status `[planned]`.
   Ask the user about anything the spec leaves ambiguous; don't guess and encode the guess in code.
2. **Implement** it, and add tests that name the requirement (`@Test // BIKE-9`).
3. **Update status** to `[impl, unverified]`. Only the user can confirm behavior on real hardware;
   change a status to `[impl]` only when they report it works on a device.

Rules:
- Never renumber or reuse requirement IDs. Strike through removed ones and say why.
- If code and spec disagree, flag it to the user rather than silently "fixing" either one.
- Pure refactors with no behavior change don't need spec edits.
- Ideas that aren't agreed yet go in `specs/backlog.md`, not into requirements.

## Layout

```
app/   phone app (io.ride.trainer); Reminders.kt: the morning plan reminder's alarm and notification (PLAN-30..33)
       ActiveRide.kt: the ride session and live readings, held by the app so a ride outlives the activity (RIDE-37)
       RideService.kt: the ride's foreground service, notification and Pause/Resume receiver (RIDE-39..41)
  ble/     BLE scan/connect (BleLink base; BikeConnection, HeartRateSensor) and payload parsers (Parsers): BIKE-*, HR-*
  data/    Workout model (formerly "program"), JSON repository, starter workouts: PROG-*; effort zones (Zones)
           and settings (max heart rate): HR-8..11; ride history (RideHistory): HIST-*
           training plans: model, repository, generator (Plan*, PlanGenerator), reminder text and timing (Reminder): PLAN-*
           stats over a span of time (Stats): STAT-*
  ride/    ride timer, cues, samples and summary (RideSession, RideData), live merge (LiveMerge), chart zoom window (ChartWindow), when to hold the Bluetooth links (LinkHold), picture-in-picture content (Pip): RIDE-34..38, ride notification text (RideNotice): RIDE-39..41, zone coaching (ZoneCoach): RIDE-*, HR-5, BIKE-16
  ui/      Compose screens: Home, with the plan and workouts sections (HOME-*), Editor, Ride, Plans, plan editor and generator, Devices (bike and
           heart rate), History (list and month), Stats; charts (Charts.kt); theme and palette (Theme.kt): LOOK-*
specs/ requirements
```

## Build and test

- Toolchain: JDK 17, Android SDK and Gradle 9.9.4, in `~/.cache/ride-toolchain`. Load it with
  `source ~/.cache/ride-toolchain/env.sh`.
- `./build.sh` runs unit tests and builds the debug APK. Output goes to `build.log`.
- `./install.sh phone` installs over USB.
- **Claude's sessions run in a nono sandbox where Gradle cannot run**: it needs a local UDP socket,
  which the sandbox blocks. Don't try to build. Ask the user to run `./build.sh` in their own terminal,
  then read `build.log` to diagnose failures.
- adb can't reach devices from the sandbox either. The user runs the install scripts.

## Versions and gotchas

- AGP 9.5.3 with built-in Kotlin: don't apply `org.jetbrains.kotlin.android`. Kotlin 2.5.0, Compose BOM 2026.12.00.
- `compileSdk` is 37.2 (`release(37) { minorApiLevel = 2 }`), because current Compose libraries require 37.1+.
- minSdk is 33 (PLAT-1). The phone's BLE code relies on API 33 signatures
  (`writeDescriptor(desc, value)`, 3-argument `onCharacteristicChanged`); don't lower minSdk below 33.
- The C6's Bluetooth protocol hasn't been confirmed yet (open questions in `specs/02-bike.md`).
  Ask the user for the Bike screen's Diagnostics output rather than assuming.

## License

Apache 2.0 (`LICENSE`). Write code from public specs and API docs. Never copy code from GPL projects,
qdomyos-zwift (QZ) in particular. If code is adapted from a permissively licensed source,
note the source and license in a comment and check it's Apache-compatible. New dependencies must be
Apache-compatible; flag anything else to the user before adding it.

## Devices

These are test devices (PLAT-3), not targets. Code must not special-case a model.
- Google Pixel 8: primary phone, the watch's companion phone.
- Samsung Galaxy A54: test phone on Android 13+. Samsung battery optimization applies.
- Google Pixel Watch 2: heart-rate sensor via Share heart rate.
