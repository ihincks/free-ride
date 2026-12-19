# Free Ride

Indoor-cycling app for a Bowflex C6: an Android 13+ phone app, plus an optional Wear OS 4+
watch app for heart rate. Requirements live in [`specs/`](specs/README.md).

- **Phone app** (`app/`): connects to the C6 over Bluetooth (FTMS, falling back to Cycling
  Power or Speed & Cadence), shows power, cadence, resistance and heart rate, and runs
  editable, saved workout programs with countdown beeps.
- **Watch app** (`wear/`): runs a stationary-biking exercise on the watch and streams heart
  rate (and calories) to the phone every few seconds.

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

**Watch (Wi‑Fi):** On the watch, Settings → System → About → Versions → tap *Build number*
7 times. Then Settings → Developer options → turn on *ADB debugging* and *Wireless debugging*.
The watch and Mac must be on the same Wi‑Fi. Tap *Pair new device* and run:

    source ~/.cache/ride-toolchain/env.sh
    adb pair IP:PAIRING_PORT        # enter the code shown on the watch

Then use the IP:PORT shown on the main Wireless debugging screen:

    ./install.sh watch IP:PORT

If more than one device is connected (for example two phones), pick one with
`adb devices` and set `ANDROID_SERIAL=<serial>` before running the script.

## Using it

1. On the watch, open **Free Ride** and tap **Start**.
2. On the phone, open **Free Ride** → **Bike** → **Scan**, pedal the C6 to wake it, and tap it.
   The phone remembers it and reconnects next time.
3. Pick a program and tap **Ride**.

The watch is optional: without it, the phone uses the bike's heart rate (from the C6 armband) if available.

On Samsung phones, if the bike link drops, set Settings → Apps → Ride → Battery to **Unrestricted**.

The **Bike** screen has a diagnostics card with the raw Bluetooth data from the C6, which is
handy if a number looks wrong.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).

The apps depend on third-party libraries under their own licenses: AndroidX, Jetpack Compose,
Kotlin and kotlinx (Apache 2.0); Google Play services Wearable (Android SDK terms, needed for
phone–watch messaging); JUnit 4 (EPL 1.0, tests only). None of their source is included in this repository.
