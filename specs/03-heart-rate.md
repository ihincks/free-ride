# Heart rate

Heart rate comes from any standard Bluetooth LE heart-rate sensor: a chest strap, or a watch
that shares its heart rate as one. The Pixel Watch does this with its "Share heart rate" setting.
Checked 2026-12-19 with nRF Connect on the Galaxy A54 and a Pixel Watch 2: the watch exposes the
Heart Rate service (0x180D) with Heart Rate Measurement (0x2A37, notify), and streams heart rate
from its home screen with no workout running.

## Sensor

- **HR-1** `[impl, unverified]` The Heart rate panel of the Devices tab (BIKE-14) scans for sensors. Like BIKE-1,
  scanning **must not** filter by service UUID, because a watch may not advertise its services. A scan runs
  for at most 20 seconds, and the rider can stop it sooner. Devices with a name, or that advertise the Heart Rate
  service (0x180D), are listed. Those advertising 0x180D come first; within each group, stronger signal comes first.
- **HR-2** `[impl, unverified]` Tapping a device connects to it and remembers it as *the heart-rate sensor*,
  separately from the bike. Connecting, reconnecting and forgetting work as for the bike (BIKE-4, BIKE-5, BIKE-6, BIKE-16):
  auto-connect at launch, retry every 5 seconds after an unrequested drop, and Disconnect, Reconnect and Forget buttons.
  The link is let go in the background with no ride on, and comes back with the app.
- **HR-3** `[impl, unverified]` After discovering services, the app subscribes to Heart Rate Measurement (0x2A37).
  If the device has none, the Heart rate panel says "No heart-rate service found".
  Parsing follows the Bluetooth Heart Rate spec: flag bit 0 selects an 8-bit or 16-bit value; 0 means not available.
- **HR-4** `[impl, unverified]` A sensor reading older than 5 seconds is stale and **must not** be shown.
- **HR-5** `[impl, unverified]` When fresh sensor heart rate is available, it takes priority over the bike's
  heart rate. Otherwise the bike's is used. The ride screen labels the source ("Sensor" or "Bike").
- ~~**HR-6** The home screen has a heart-rate line showing the sensor's state and current bpm.
  With no sensor set up, it tells the rider to turn on Share heart rate on the watch (or wear a strap) and tap
  Heart rate.~~ Replaced by the status icons (BIKE-15); the setup hint is on the Heart rate panel.
  Everything else works normally without a sensor.
- **HR-7** `[impl, unverified]` The Heart rate panel shows the connection state, the services found, the current
  heart rate, and the last raw packet (hex), as BIKE-13 does for the bike.

## Effort zones

Zones make workouts and plans relative to the rider rather than to the bike's knob. They are worked out
from the rider's maximum heart rate, which the rider enters. (A tested threshold heart rate would be more
precise, but needs a hard test ride; it's in the backlog.) The UI uses plain names and how each zone feels,
not training jargon.

- **HR-8** `[impl, unverified]` The Heart rate panel of the Devices tab has a **Your max heart rate** field (100–230 bpm),
  stored with the app's settings. Below it, the zone table (HR-9) shows each zone's bpm range for that maximum.
  With no maximum entered, it says that zones need one, and shows a suggestion if there is one (HR-10).
- **HR-9** `[impl, unverified]` There are five zones, as a percentage of max heart rate. The lower bound of each
  range is included; the top of zone 5 is open:

  | Zone | Name | % of max | How it feels (shown in the app) |
  |---|---|---|---|
  | 1 | Very easy | 50–60 | Barely working |
  | 2 | Easy | 60–70 | Could chat all day |
  | 3 | Steady | 70–80 | Talk in short sentences |
  | 4 | Hard | 80–90 | A few words at a time |
  | 5 | Very hard | 90+ | Can't talk |

  The feel is kept short so it fits on one line beside a bpm range on the ride screen (RIDE-21);
  until 2026-12-20 each had a second clause, such as "Barely working; for warming up and recovering".

  Bpm ranges are rounded to whole bpm. Below 50% is "below zone 1".
- **HR-10** `[impl, unverified]` **Suggested maximum.** If saved rides have heart rate, the app suggests the highest
  heart rate held for 10 seconds in any saved ride, labelled "Highest in your rides: 182 bpm", with a button
  to use it. A suggestion is only a starting point: it's lower than the true maximum unless the rider has
  gone flat out.
- **HR-11** `[impl, unverified]` Changing the maximum changes zone bpm ranges everywhere from then on, including
  workouts and plans already saved, because they store zones, not bpm. Saved rides keep the time-in-zone
  figures (RIDE-22) worked out when they were ridden.

## Removed: Wear OS watch app

Removed 2026-12-19. The custom Wear OS app (`wear/`) was replaced by the watch's built-in heart-rate
sharing (HR-1 to HR-7), which needs no watch app, no matching signing key, and works with any strap.
The watch app is in git history if it's ever needed again. It also sent calories; those now come from the bike only (RIDE-13).

- ~~**WATCH-1**~~ *Removed.* The watch app had one screen with heart rate, a status line and Start/Stop.
- ~~**WATCH-2**~~ *Removed.* Start began a Health Services `BIKING_STATIONARY` exercise recording heart rate and calories.
- ~~**WATCH-3**~~ *Removed.* The exercise ran in a `health` foreground service.
- ~~**WATCH-4**~~ *Removed.* The exercise requested `HEART_RATE_5_SECONDS` batching.
- ~~**WATCH-5**~~ *Removed.* Updates were sent with `MessageClient` on `/ride/telemetry` and `/ride/state`.
- ~~**WATCH-6**~~ *Removed.* The connected-node list was cached for 30 seconds.
- ~~**WATCH-7**~~ *Removed.* Watch data was fresh within 5 seconds while the exercise ran. Replaced by HR-4.
- ~~**WATCH-8**~~ *Removed.* Watch heart rate took priority over the bike's. Replaced by HR-5.
- ~~**WATCH-9**~~ *Removed.* The phone listened for watch messages while running.
- ~~**WATCH-10**~~ *Removed.* The home screen explained how to start the watch. Replaced by HR-6.

## Open questions

- Can the Pixel 8, which is the watch's paired companion phone, connect to its shared heart rate the same way
  the A54 can? Assumed yes; not tested.
- Does the Pixel Watch stop sharing after a while, or when the watch screen turns off?
- How often does the watch send updates, and does it include RR intervals?
