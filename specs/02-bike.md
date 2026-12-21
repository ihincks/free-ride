# Bike connection

The Bowflex C6 is reached over Bluetooth Low Energy. Its exact services haven't been confirmed yet
(see Open questions), so the app supports the standard cycling profiles and shows raw data for diagnosis.

## Discovery

- **BIKE-1** `[impl, unverified]` Scanning **must not** filter by service UUID, because the C6 may not
  advertise its services. A scan runs for at most 20 seconds, and the rider can stop it sooner.
- **BIKE-2** `[impl, unverified]` The device list **must** show devices that have a name or look like a bike.
  Likely bikes are listed first: devices advertising FTMS, CPS or CSC, or with a name matching
  `bowflex|c6|ic bike|ic4|schwinn|nautilus` (case-insensitive). Within each group, stronger signal comes first.
- **BIKE-3** `[impl, unverified]` Tapping a device connects to it and remembers it as *the bike*.

## Connection

- **BIKE-4** `[impl, unverified]` At launch, once Bluetooth permissions are granted, the app **must**
  connect to the remembered bike automatically if one exists and no connection is in progress.
- **BIKE-5** `[impl, unverified]` If the connection drops without the rider asking, the app **must**
  retry every 5 seconds until it reconnects, the rider disconnects, or the app lets the link go in the background (BIKE-16).
- **BIKE-16** `[impl, unverified]` To save battery, the app **must not** hold or retry a Bluetooth link while it's out
  of sight with no ride on. When the app goes to the background (another app or the home screen in front, the app
  closed, or the screen off) and no ride is running or paused, it disconnects the bike and the heart-rate sensor
  and stops retrying. Without this, a phone near a switched-off bike would try to connect all day, and a watch
  sharing heart rate would keep its sensor running. When the app comes back, it reconnects whichever links it let
  go; a link the rider had disconnected stays disconnected. A ride keeps both links while it's running or paused,
  even in the background. If it ends in the background, the links are let go then. Rotating the screen doesn't
  count as going to the background.
- **BIKE-6** `[impl, unverified]` The rider can disconnect, reconnect, or forget the bike.
  Forgetting it clears the remembered device.

## Data sources

- **BIKE-7** `[impl, unverified]` After discovering services, the app subscribes to exactly one
  primary data source, in this order of preference:
  1. FTMS Indoor Bike Data (0x2AD2)
  2. Cycling Power Measurement (0x2A63)
  3. CSC Measurement (0x2A5B)

  It also subscribes to Heart Rate Measurement (0x2A37) if the bike exposes it.
- **BIKE-8** `[impl, unverified]` GATT subscriptions **must** be issued one at a time, each waiting
  for the previous descriptor write to complete. It uses notifications if the characteristic supports
  them, otherwise indications.
- **BIKE-9** `[impl]` FTMS Indoor Bike Data parsing follows the Bluetooth FTMS spec:
  - Flag bit 0 is inverted: speed is present when it is 0.
  - Speed is in 0.01 km/h, cadence in 0.5 rpm, resistance is a signed 16-bit level, and power is signed 16-bit watts.
  - Total energy is in kcal; 0xFFFF means not available.
  - Heart rate is a uint8; 0 means not available.
  - A truncated packet yields the fields parsed before the cut, and **must not** crash.

  Unit-tested in `ParsersTest`.
- **BIKE-10** `[impl, unverified]` Bikes may split fields across several FTMS notifications.
  Each notification updates only the fields it contains; the rest keep their last value.
- **BIKE-11** `[impl]` For CPS and CSC, cadence is computed from cumulative crank revolutions and
  event time (1/1024 s), with 16-bit wraparound handled. Cadence becomes 0 after 3 seconds without
  new crank revolutions. Unit-tested in `ParsersTest`.
- **BIKE-12** `[impl, unverified]` Bike readings older than 5 seconds are stale and **must** be shown as
  "--" rather than as the last value.

## Screens

- **BIKE-14** `[impl, unverified]` The bike and the heart-rate sensor are managed on the **Devices** tab (HOME-2),
  which replaces the separate Bike and Heart rate screens. A Bike / Heart rate toggle at its top picks which
  device's panel is shown: connection state and buttons, diagnostics and scan list. Switching panels, or leaving
  the Devices tab, stops any scan in progress.
- **BIKE-15** `[impl]` The bottom of the Home page (HOME-1) shows a compact status for each device: a bike icon
  and a heart icon, coloured by state, each with a one-word status beside it:
  - green **Connected** when connected (for heart rate: with a fresh reading, shown as the bpm instead, e.g. "72 bpm");
  - amber **Connecting** while connecting, or **Waiting** for heart rate connected with no fresh reading;
  - red **Offline** when a remembered device isn't connected;
  - grey **Setup** when no device has been set up.

  Tapping a status opens the Devices tab on that device's panel. Connection errors are shown on the Devices tab,
  not here. Auto-connect (BIKE-4, HR-2) is unchanged. (Until 2026-12-20 the icons sat at the top with no words.)

## Diagnostics

- **BIKE-13** `[impl, unverified]` The Bike panel (BIKE-14) **must** show the connection state, which data source is in use,
  the services found, the current parsed values, and the last raw packet (hex) for each subscribed characteristic.

## Open questions

- Which services does the C6 actually expose: FTMS, CPS, CSC? Does its FTMS data include the
  resistance level and power? Answer with the Diagnostics card (BIKE-13), then update BIKE-7 and BIKE-10.
- Is the C6's reported power calculated from resistance level and cadence, and is it plausible?
  If not, see the power-model item in [backlog.md](backlog.md).
