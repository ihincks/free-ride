# Ride

## Starting and controls

- **RIDE-1** `[impl, unverified]` A ride is started from a program or as a free ride. A program with no segments
  runs as a free ride.
- **RIDE-2** `[impl, unverified]` During a ride the rider can pause, resume and stop. In a program ride
  they can also skip to the next segment. Stopping asks for confirmation, and so does the back button.
- **RIDE-3** `[impl, unverified]` The screen **must** stay on for the whole ride.

## Timing

- **RIDE-4** `[impl, unverified]` Time is measured from the monotonic clock (`elapsedRealtime`), ticking about every
  200 ms. Paused time **must not** count toward elapsed time or the segment countdown.
- **RIDE-5** `[impl, unverified]` When a segment's time is up, the ride moves to the next segment, and any time
  overrun carries into it. After the last segment, the ride finishes.
- **RIDE-6** `[impl, unverified]` Skipping moves to the next segment immediately. Only time actually ridden
  counts toward the total. Skipping the last segment finishes the ride.

## Display

- **RIDE-7** `[impl, unverified]` A program ride shows:
  - the program name and the current segment's name
  - a large countdown for the segment
  - overall progress, elapsed time, time left, and segment N of M
  - a "Next:" line with the next segment's name, duration and targets

  A free ride shows a large elapsed-time counter instead.
- **RIDE-8** `[impl, unverified]` There are metric tiles for cadence, resistance, power and heart rate,
  each showing "--" when there's no fresh reading. Tiles show the current segment's target when there is one.
- **RIDE-9** `[impl, unverified]` Tiles are colored by how close the value is to its target:

  | Metric | Green (on target) | Amber (close) | Red (off target) |
  |---|---|---|---|
  | Cadence | within ±5 rpm | within ±10 rpm | further off |
  | Resistance | within ±2 levels | within ±5 levels | further off |
  | Power | within ±5% | within ±10% | further off |

  Tiles with no target, or no reading, are not colored.

## Cues

- **RIDE-10** `[impl, unverified]` In segments longer than 5 seconds, a short beep sounds at 3, 2 and 1 seconds remaining.
- **RIDE-11** `[impl, unverified]` A segment change plays a distinct beep and a 300 ms vibration.
  Finishing the ride plays a longer tone.

## Summary

- **RIDE-12** `[impl, unverified]` When a ride finishes or is stopped, a summary shows:
  - program name and ridden time
  - average and maximum power
  - average cadence
  - average and maximum heart rate
  - calories

  Lines with no data are hidden. Values are sampled once per ridden second.
  Average cadence leaves out samples where cadence is 0.
- **RIDE-13** `[impl, unverified]` Calories are the change during the ride in the watch's total,
  or the bike's if there's no fresh watch data.
- **RIDE-14** `[impl, unverified]` Closing the summary returns to the home screen. The ride is not saved (see backlog).
