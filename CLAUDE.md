# Ride: notes for Claude

Personal indoor-cycling app: an Android phone app plus a Wear OS watch app, for a Bowflex C6.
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
app/   phone app (io.ride.trainer)
  ble/     BLE scan/connect (BikeConnection) and payload parsers (Parsers): BIKE-*
  watch/   receives watch messages (WatchLink): WATCH-7..10
  data/    Program model, JSON repository, starter programs: PROG-*; ride history (RideHistory): HIST-*
  ride/    ride timer, cues, samples and summary (RideSession, RideData): RIDE-*
  ui/      Compose screens: Home, Editor, Ride, Devices (bike), History; charts (Charts.kt)
wear/  watch app (io.ride.trainer.wear namespace, same applicationId): WATCH-1..6
specs/ requirements
```

## Build and test

- Toolchain: JDK 17, Android SDK and Gradle 9.9.4, in `~/.cache/ride-toolchain`. Load it with
  `source ~/.cache/ride-toolchain/env.sh`.
- `./build.sh` runs unit tests and builds both debug APKs. Output goes to `build.log`.
- `./install.sh phone` installs over USB. `./install.sh watch IP:PORT` installs over wireless debugging.
- **Claude's sessions run in a nono sandbox where Gradle cannot run**: it needs a local UDP socket,
  which the sandbox blocks. Don't try to build. Ask the user to run `./build.sh` in their own terminal,
  then read `build.log` to diagnose failures.
- adb can't reach devices from the sandbox either. The user runs the install scripts.

## Versions and gotchas

- AGP 9.5.3 with built-in Kotlin: don't apply `org.jetbrains.kotlin.android`. Kotlin 2.5.0, Compose BOM 2026.12.00.
- `compileSdk` is 37.2 (`release(37) { minorApiLevel = 2 }`), because current Compose libraries require 37.1+.
- minSdk is 33 for both apps (PLAT-1, PLAT-2). The phone's BLE code relies on API 33 signatures
  (`writeDescriptor(desc, value)`, 3-argument `onCharacteristicChanged`); don't lower minSdk below 33.
- Phone and watch **must** keep the same `applicationId` and debug signing key (PLAT-4),
  or Data Layer messages are silently dropped.
- Watch heart-rate permission differs by version: `BODY_SENSORS` up to API 35, `health.READ_HEART_RATE` on API 36+ (PLAT-6).
- The C6's Bluetooth protocol hasn't been confirmed yet (open questions in `specs/02-bike.md`).
  Ask the user for the Bike screen's Diagnostics output rather than assuming.

## License

Apache 2.0 (`LICENSE`). Write code from public specs and API docs. Never copy code from GPL projects,
qdomyos-zwift (QZ) in particular. If code is adapted from a permissively licensed source,
note the source and license in a comment and check it's Apache-compatible. New dependencies must be
Apache-compatible; flag anything else to the user before adding it.

## Devices

These are test devices (PLAT-3), not targets. Code must not special-case a model.
- Google Pixel 8: primary phone, paired with the watch.
- Samsung Galaxy A54: test phone on Android 13+, usually without the watch. Samsung battery optimization applies.
- Google Pixel Watch.
