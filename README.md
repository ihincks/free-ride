# Free Ride

Indoor-cycling app for a Bowflex C6: an Android 13+ phone app, with heart rate from a Bluetooth
sensor or a watch that shares its heart rate. Requirements live in [`specs/`](specs/README.md).

- **Phone app** (`app/`): connects to the C6 over Bluetooth (FTMS, falling back to Cycling
  Power or Speed & Cadence), shows power, cadence, resistance and heart rate, and runs
  editable, saved workout programs with countdown beeps. Heart rate comes from any standard
  Bluetooth heart-rate sensor, such as a chest strap or a Pixel Watch with *Share heart rate* on.

Programs are stored on the phone in the app's private `programs.json`.

## Build

The toolchain (JDK 17, Android SDK, Gradle) is installed in `~/.cache/ride-toolchain`.
From a normal terminal:

    ./build.sh

## Install

**Phone (USB):** Turn on developer mode by tapping *Build number* 7 times:
- Pixel: Settings → About phone → Build number
- Samsung: Settings → About phone → Software information → Build number

Then turn on *USB debugging* in Developer options (Pixel: Settings → System → Developer options;
Samsung: at the bottom of Settings). Plug into the Mac, accept the prompt, then:

    ./install.sh phone

If more than one phone is connected, pick one with
`adb devices` and set `ANDROID_SERIAL=<serial>` before running the script.

## Using it

1. On the phone, open **Free Ride** → **Bike** → **Scan**, pedal the C6 to wake it, and tap it.
   The phone remembers it and reconnects next time.
2. For heart rate from a Pixel Watch, turn on *Share heart rate* in the watch's settings. Then on the
   phone, tap **Heart rate** → **Scan** and tap the watch. It's remembered too. A chest strap works the same way.
3. Pick a program and tap **Ride**.

Heart rate is optional: without a sensor, the phone uses the bike's heart rate (from the C6 armband) if available.

On Samsung phones, if the bike link drops, set Settings → Apps → Ride → Battery to **Unrestricted**.

The **Bike** and **Heart rate** screens have a diagnostics card with the raw Bluetooth data,
which is handy if a number looks wrong.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).

The app depends on third-party libraries under their own licenses: AndroidX, Jetpack Compose,
Kotlin and kotlinx (Apache 2.0); JUnit 4 (EPL 1.0, tests only). None of their source is included in this repository.
