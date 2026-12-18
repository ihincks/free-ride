# Watch heart rate

## Watch app

- **WATCH-1** `[impl, unverified]` The watch app has one screen showing the current heart rate, a status
  line, and a Start/Stop button. The status line shows starting, sending to phone, phone not reachable, or an error.
- **WATCH-2** `[impl, unverified]` Start begins a Health Services exercise of type `BIKING_STATIONARY`.
  It records heart rate, plus total calories if the watch supports them. GPS and auto-pause are off.
  If the watch doesn't support stationary biking, it shows an error and does not start.
- **WATCH-3** `[impl, unverified]` The exercise runs in a foreground service of type `health`, with an
  ongoing notification, so it keeps running with the screen off or the app in the background.
- **WATCH-4** `[impl, unverified]` If the watch supports it, the exercise **must** request the
  `HEART_RATE_5_SECONDS` batching override, so readings arrive at least every 5 seconds with the
  screen off. Otherwise Wear OS may batch them for minutes.
- **WATCH-5** `[impl, unverified]` Each heart-rate or calorie update is sent with `MessageClient` to every
  connected node, on path `/ride/telemetry`. The payload is UTF-8 `"<bpm>,<kcal>"`; either field may be empty,
  and kcal has one decimal place. Exercise start and stop are sent on `/ride/state` as `started` or `stopped`.
- **WATCH-6** `[impl, unverified]` The connected-node list is cached for 30 seconds, and re-queried immediately after a failed send.

## Phone side

- **WATCH-7** `[impl, unverified]` Watch data is fresh if a message arrived within the last 5 seconds and
  the watch reports the exercise as running. Stale watch data **must not** be shown.
- **WATCH-8** `[impl, unverified]` When fresh watch heart rate is available, it takes priority over the bike's
  heart rate. Otherwise the bike's is used. The ride screen labels the source ("Watch" or "Bike").
- **WATCH-9** `[impl, unverified]` The phone listens for watch messages while the app process is running.
  The rider starts the exercise on the watch; the phone does not start it remotely (see backlog).
- **WATCH-10** `[impl, unverified]` With no watch paired or running, the home screen tells the rider how to start one,
  and everything else works normally.

## Open questions

- How much does the 5-second batching delay matter during short intervals in practice?
