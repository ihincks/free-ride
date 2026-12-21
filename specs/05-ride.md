# Ride

## Starting and controls

- **RIDE-1** `[impl, unverified]` A ride is started from a program or as a free ride. A program with no segments
  runs as a free ride.
- **RIDE-20** `[impl, unverified]` A ride can also be started from a training plan's scheduled day (PLAN-11).
  It rides the plan's copy of that day's workout and remembers which plan day it belongs to (HIST-1).
  A free ride is called **Just ride** in the UI (it was briefly called "Free ride"), and is saved
  under that name. Rides already saved as "Free ride" keep that name.
- **RIDE-2** `[impl, unverified]` During a ride the rider can pause, resume and stop, with small buttons at the top of
  the ride info. Stopping asks for confirmation, and so does the back button.
- **RIDE-3** `[impl, unverified]` The screen **must** stay on for the whole ride.

## Timing

- **RIDE-4** `[impl, unverified]` Time is measured from the monotonic clock (`elapsedRealtime`), ticking about every
  200 ms. Paused time **must not** count toward elapsed time or the segment countdown.
- **RIDE-5** `[impl, unverified]` When a segment's time is up, the ride moves to the next segment, and any time
  overrun carries into it. After the last segment, the ride finishes.
- ~~**RIDE-6** Skipping moves to the next segment immediately. Only time actually ridden
  counts toward the total. Skipping the last segment finishes the ride.~~
  *Removed (2026-12-19): the rider asked for the Skip button to go, to make room on the ride screen.*

## Display

- **RIDE-7** `[impl, unverified]` The ride info shows the current segment prominently, with as little text as it can:
  - a header with the program name and the time left in the whole ride, in small type, e.g.
    "Tempo Builder · 20:00 left", plus "paused" while paused
  - the segment's name, large. It's left out when it's blank or just repeats the zone's name; a blank name
    with no zone shows "Segment N"
  - a large countdown for the segment, with a thin bar under it that empties as the segment runs, in the
    segment's zone colour (accent with no zone). In the last 3 seconds both turn amber
  - the segment's targets as gauges (RIDE-28)
  - overall progress, as the marker on the terrain chart (RIDE-17)
  - a "Next" panel: a pill in the next segment's zone colour with the zone's name, then one line with its name,
    duration and targets, e.g. "[Hard] Sprint · 4 min · R25 · 85 rpm". The line wraps rather than being cut off.

  A free ride shows a large elapsed-time counter instead of the countdown, and no targets.

  Before 2026-12-20 the header also had "segment N of M", there was a separate "Elapsed · left" line, targets
  were large numbers with ▲/▼/✓ arrows and live values beside them, and the Next panel had two lines of text.
  Changed because the ride info had too much prose: progress is already on the terrain chart, and gauges read
  at a glance.
- **RIDE-8** `[impl, unverified]` There are no metric tiles. On the effort and heart rate charts, each line's latest
  value is written just to the right of the line's head, in the line's color, e.g. "150 W". Labels that
  would overlap are moved apart vertically; the colors tell them apart. The charts keep a margin on the
  right so a label at the end of the axis still fits. A value with no fresh reading shows "--".
  Heart rate is the exception: its live value and source (Sensor or Bike, HR-5) go in the chart's title,
  e.g. "Heart rate (142 bpm · Sensor)", or "Heart rate (-- bpm)" with no fresh reading, and the line has
  no label. A saved ride's chart is titled "Heart rate (bpm)".
- **RIDE-9** `[impl, unverified]` Resistance and cadence gauges (RIDE-28) are colored by how close the live value is to its target:

  | Metric | Green (on target) | Amber (close) | Red (off target) |
  |---|---|---|---|
  | Cadence | within ±5 rpm | within ±10 rpm | further off |
  | Resistance | within ±2 levels | within ±5 levels | further off |

  Power is not compared with its target. (It used to be: green within ±5%, amber within ±10%.
  Removed 2026-12-19, when live values moved onto the charts in their series colors.)
- **RIDE-10** `[impl, unverified]` In segments longer than 5 seconds, a short beep sounds at 3, 2 and 1 seconds remaining.
- **RIDE-11** `[impl, unverified]` A segment change plays a distinct beep and a 300 ms vibration.
  Finishing the ride plays a longer tone.

- **RIDE-21** `[impl, unverified]` **Zone targets.** A segment with a zone (PROG-16) shows it as its first, largest gauge
  (RIDE-28), titled with the zone's number and name in the zone's colour (LOOK-14), e.g. "Zone 3 · Steady".
  The band is the zone's bpm range, with its ends written under it, and the needle is live heart rate. It's
  green within the range, amber within 5 bpm of it, and red further off. Zone 5 has no upper limit: anything
  above its lower bound is green.

  Heart rate takes a while to respond to a change in effort, so for the first 45 seconds of a segment whose
  zone differs from the previous segment's, the needle and live value are grey rather than colored by closeness.
  With no max heart rate set (HR-8), the zone shows its title but no gauge. The resistance and cadence targets,
  now hints, are shown below the zone as smaller gauges.

  (Before 2026-12-20, the zone also showed its range as text and how it feels, e.g. "Talk in short sentences",
  with an arrow like RIDE-7's. How each zone feels is still shown in the editor and the zone table, HR-9.)
- **RIDE-28** `[impl, unverified]` **Target gauges.** Each resistance, cadence and zone target is a gauge: a title with the
  target on the left and the live value on the right, over a horizontal track. On the track, the target's green
  range (RIDE-9, RIDE-21) is a solid band, its amber range a fainter margin either side, and the live value a
  needle. The needle and live value are colored green, amber or red (RIDE-9); a live value off the track pins
  the needle to the track's end. With no fresh reading there's no needle and the live value is "--".
  The track spans the amber range plus, either side, the larger of the band's width and three times the amber
  margin, and never goes below 0.

  Resistance and cadence use their chart colors (RIDE-18) for the band; a zone uses its zone colour.
  With a zone, the zone's gauge is largest and the others are thinner hints, labelled e.g. "Cadence 85 rpm".
  A power target is shown as a title only, e.g. "Power 200 W", with no gauge.

## Zone coaching

Heart rate lags effort by 30 to 90 seconds, so a rider turning the knob by hand tends to overshoot a zone
target, then undershoot. Zone coaching looks at where heart rate is heading, not just where it is, and
suggests what to do with the knob. It's the nearest thing to ERG mode the stock C6 allows.

- **RIDE-29** `[impl, unverified]` **When.** Zone coaching runs during a program ride, while it's running (not paused), in a
  segment with a zone (PROG-16), when a max heart rate is set (HR-8). It's always on; there's no setting.
  No new or changed hint appears in the first 10 seconds of a segment, while the rider sets the knob to
  the new targets, or in its last 5 seconds. A segment change or a pause clears the hint.
  The settling grey of RIDE-21 still applies to the gauge; coaching works during settling too, since that's
  when overshoot happens.
- **RIDE-30** `[impl, unverified]` **Trend.** The trend is worked out from the last 20 once-a-second samples (RIDE-12). If fewer
  than 10 of them have heart rate, or the latest has none, there is no hint. Otherwise the slope is the
  least-squares fit of heart rate against time, in bpm per second, and the **projected** heart rate is the
  latest reading plus 30 seconds of that slope.
- **RIDE-31** `[impl, unverified]` **Hints.** With the segment zone's bpm range (HR-9; zone 5 has no top):

  | Projected heart rate | Latest heart rate | Hint |
  |---|---|---|
  | above the range | any | **Ease off** |
  | below the range | any | **Push** |
  | in the range | outside the range | **Hold**: it's on its way, don't change anything |
  | in the range | in the range | none |

  Push and Ease off come with one step, as a rule of thumb (the app doesn't know how resistance maps to
  heart rate):
  - Push: "Push · try +5" (resistance). If cadence is too low it says "Push · pedal faster" instead. Too low
    means more than 5 rpm below the segment's cadence target if it has one, otherwise below 70 rpm.
  - Ease off: "Ease off · try −5". If the live resistance is 5 or less, "Ease off · pedal slower".
  - Hold: "Hold".
  A step is only suggested from fresh readings (BIKE-12); with no fresh resistance or cadence, Push and
  Ease off use the resistance step.
- **RIDE-32** `[impl, unverified]` **Steadiness.** A newly worked-out hint (including none) replaces the one showing only once
  it has been the same for 5 samples in a row. When the rider follows a step (resistance moves 3 or more
  the suggested way, or cadence 5 rpm or more, from when the hint appeared), the hint clears, and the
  same hint (Push or Ease off) isn't shown again for 30 seconds of ridden time, so heart rate has time to
  respond before the rider is told to turn the knob again. Hold can still show in that time.
- **RIDE-33** `[impl, unverified]` **Display and sound.** The hint is one line under the zone gauge (RIDE-21): Push and Ease off
  in amber `#FFC107` (LOOK-4), Hold in Muted text. When a hint appears or changes to a different hint,
  a short two-note chime plays, distinct from the beeps of RIDE-10 and RIDE-11. Clearing is silent.
  Hints are live only: nothing about them is saved or shown in the summary.

## Picture-in-picture

So the rider can watch a video (Netflix, say) full screen while riding, with the ride in a small floating window.

- **RIDE-34** `[impl]` **Entering.** While a ride is running or paused, leaving the app (the home gesture, recents, or
  opening another app) shrinks the ride screen into a picture-in-picture window rather than sending it to the
  background. There's no button for it. With no ride on, or once the ride has finished, leaving the app works as
  before. The window is landscape, 16:9.
- **RIDE-35** `[impl]` **What it shows.** As little as can be read at a glance, with no charts:
  - on the left, the segment countdown, large, with RIDE-7's thin bar under it in the segment's zone colour
    (both amber in the last 3 seconds). A free ride shows elapsed time and no bar.
  - on the right, up to two live values, in this order of priority: with a zone (and a max heart rate set),
    heart rate in bpm labelled with the zone's number ("Z3"), colored by closeness (RIDE-21, grey while
    settling); the cadence target's live rpm; the resistance target's live level. Each is labelled with its
    target (e.g. "85 rpm", "R25") and colored as in RIDE-9. One value goes under its label; two go one above
    the other, each with its label to its left. With no such target, the live heart rate uncolored, under
    "bpm", if there is a reading; else nothing, and the countdown takes the whole window. No fresh reading
    shows "--".
  - one small line along the bottom: on the left, "Paused" while paused, otherwise the coaching hint (RIDE-33),
    otherwise nothing; on the right, the next segment, if any: its zone ("Z4"), or else its resistance target
    ("R40"), and its length, e.g. "Next · Z4 · 3 min", or just "Next · 3 min".

  (Before 2026-12-20, the window showed only one live value and nothing about the next segment. The rider
  found it had room for more.)
- **RIDE-36** `[impl]` **Controls.** The window's system controls include Pause or Resume. There's no Stop,
  as stopping needs confirmation (RIDE-2). Tapping the window and choosing to expand it, or reopening the app,
  returns to the full ride screen.
- **RIDE-37** `[impl]` **Closing the window.** Closing the window doesn't end the ride: it carries on in the
  background, keeping its Bluetooth links (BIKE-16), with its cues still sounding (RIDE-10, RIDE-11, RIDE-33).
  This also holds if Android closes the app's screen as it removes the window. Reopening Ride while a ride is
  running, paused, or showing its summary goes straight to the ride screen. The ride service (RIDE-39) keeps
  Android from stopping it meanwhile.
- **RIDE-38** `[impl]` **Finishing in the window.** If the ride finishes in the window, the finish tone plays
  (RIDE-11), the ride is saved (HIST-1), and the window shows "Done" over the ridden time. Expanding it shows the
  summary (RIDE-12). The window then closes normally when the rider leaves.

## In the background

So a ride carries on, with its cues on time, when nothing of Ride is on screen and the screen is off.

- **RIDE-39** `[impl, unverified]` **Ride service.** While a ride is running or paused, the app runs a foreground service
  (type `connectedDevice`: it holds the links to the bike and heart-rate sensor) with an ongoing notification.
  It stops when the ride finishes or is stopped. With it on, Android keeps the app, its Bluetooth links (BIKE-16)
  and the cues (RIDE-10, RIDE-11, RIDE-33) going with nothing on screen. If Android won't start it (Android 14+
  needs Bluetooth permission for this type, PLAT-5), the ride runs without it.
- **RIDE-40** `[impl, unverified]` **Notification.** Silent, in its own "Ride in progress" channel, separate from plan reminders
  (PLAN-31). It shows:
  - title: the workout name, or "Just ride" (RIDE-20)
  - text: the current segment's zone and targets, e.g. "Z3 · R30 · 85 rpm", or nothing for a free ride or a
    segment with no targets; "Paused" while paused
  - while running, a live countdown to the segment's end, or the elapsed time in a free ride. Android draws it
    as a chronometer, so the notification is only updated when the segment or the paused state changes.
  - a Pause or Resume button, as in RIDE-36, and no Stop

  Tapping it opens the ride screen (RIDE-37). If notifications aren't allowed when a ride starts, Ride asks for
  them (PLAT-11); declined, the service still runs, with its notification hidden.
- **RIDE-41** `[impl, unverified]` **Awake while riding.** While a ride is running, the app holds a partial wake lock, so the
  CPU stays awake and cues sound on time with the screen off. The screen itself may still turn off when nothing
  of Ride is showing. The lock is let go while paused and when the ride ends.

## Summary

- **RIDE-12** `[impl, unverified]` When a ride finishes or is stopped, a summary replaces the live numbers on the
  ride screen, with the charts still showing. It shows:
  - program name and ridden time
  - average and maximum power
  - average cadence
  - average and maximum heart rate
  - calories

  Lines with no data are hidden. Values are sampled once per ridden second.
  Average cadence leaves out samples where cadence is 0.
- **RIDE-22** `[impl, unverified]` If there was heart rate and a max heart rate is set, the summary also shows the time
  spent in each zone, as a bar split by zone colour with minutes under each part. In a workout with zone targets
  it also shows how much of the zone-targeted time was spent in the target zone, e.g. "In target zone: 34 of 40 min".
  Seconds with no heart rate count as neither.
- **RIDE-13** `[impl, unverified]` Calories are the change during the ride in the bike's total.
  (They used to come from the watch's total when available. Changed 2026-12-19, when the watch app was removed.)
- **RIDE-14** `[impl, unverified]` Closing the summary returns to the home screen. The ride is saved to history
  (HIST-1) unless the rider discards it (HIST-2).

## Screen and layout

- **RIDE-15** `[impl, unverified]` The ride screen is full screen in landscape: the status and navigation bars are
  hidden, including during the summary. A swipe from the edge shows them briefly. In portrait the bars
  are shown. Rotating switches between the two. The bars come back when the ride screen closes.
  Other screens keep the bars.
- **RIDE-16** `[impl, unverified]` The ride screen **must** fit in both portrait and landscape without scrolling.
  Text such as the countdown and targets shrinks to fit the space it has. In landscape, the ride info
  (RIDE-7) sits on the left and the charts on the right.
  Rotating the phone **must not** interrupt the ride.

## Charts

- **RIDE-17** `[impl, unverified]` A **terrain chart** draws the ride as climbs, flats and descents.
  Resistance sets the slope:
  - Resistance 27–33 (30 ± 3) is flat. Above that climbs, below descends, and the slope grows with
    distance from the flat band: slope = resistance − 33 above it, resistance − 27 below it.
    No resistance (no target, or no reading) is flat.
  - The terrain's height at any time is the running total of slope × seconds. It has no units.
    The vertical scale fits the lowest and highest points, and is at least 5 × the axis length in
    seconds tall, so a gentle ride doesn't look mountainous. There's room below the lowest point for labels.

  It's styled as a landscape cross-section: dark olive ground under a grass-green ridge line, against
  a faint green sky (colours in LOOK-5). Corners between segments are rounded into hills.

  In a program ride, the terrain comes from each segment's target resistance, across the program's
  duration. Each segment is a slab of ground, labelled with its target resistance ("R45") and length
  ("3 min"), or just its length, or nothing, depending on how much room it has. The part already ridden
  is drawn in full color, the part to come muted, and a small bicycle on the ridge, tilted to match the
  slope as drawn, shows the current position. Its wheels both touch the ridge, however steep it is.
  A finish flag stands on the ridge at the end of the program, and the ground carries on flat past it
  across the right-hand margin that the other charts keep for labels (RIDE-8).
  In a free ride, the terrain comes from the resistance actually ridden, drawn as the ride goes, with the
  marker at the latest sample and no segment labels.
- **RIDE-23** `[impl, unverified]` **Terrain from zones.** A segment with no resistance target but with a zone takes its
  slope from the zone: zone 1 −4, zone 2 0 (flat), zone 3 +5, zone 4 +10, zone 5 +16. Its slab is labelled with
  the zone ("Z3") instead of a resistance. A segment with a resistance target uses the resistance, as in RIDE-17.
- **RIDE-24** `[impl, unverified]` On the heart-rate chart, each zone-targeted segment's bpm range is drawn as a faint band
  in its zone colour behind the line, so the rider can see where the line should be. With no max heart rate set,
  there are no bands.
- **RIDE-18** `[impl, unverified]` Below the terrain are two charts:
  - **Effort**: power, cadence and resistance, one line each in its own color. Each line has its own
    vertical scale, so the chart has no vertical axis numbers. Each scale runs from 0 up to the largest of:
    10% above the highest reading so far, 10% above the program's highest target for that metric, and a
    minimum (power 200 W, cadence 120 rpm, resistance none). The lines are named by their labels (RIDE-8),
    not a legend.
  - **Heart rate**: one line over a filled area that fades toward the bottom, with its vertical range labelled.

  Missing readings are drawn as a dashed line along the bottom of the chart, joined to the readings on
  either side by dashes, so the line stays continuous. A line with no readings at all is dashed along the
  bottom for the whole ride. A "--" label (RIDE-8) sits at the end of the dashes.
- **RIDE-19** `[impl, unverified]` All the charts share one time axis, so they line up with the profile:
  - In a program ride, the axis is program time, from 0 to the program's total duration.
    A sample's position is where the ride was in the program when it was taken.
  - In a free ride, the axis is ridden time, from 0 to 10 minutes or the elapsed time, whichever is
    longer, so it grows as the ride goes on.
  The charts show a **window** onto this axis (RIDE-25 to RIDE-27), which is the whole axis unless it's
  zoomed or following the ride.
- **RIDE-25** `[impl, unverified]` **Zoom and pan.** Pinching the charts zooms the window in or out horizontally, around the point
  between the fingers. Dragging pans it. Both move all three charts together. There are no scroll bars. The window
  shows between 1 minute and the whole axis, and never goes past either end. Double-tapping the charts returns them
  to the default view (RIDE-26 during a ride, the whole axis otherwise). The vertical scales stay those of the whole
  ride, so they don't change while zooming or panning. Slab labels (RIDE-17) are fitted to the zoomed slabs, so
  zooming in shows the labels of short segments.
- **RIDE-26** `[impl, unverified]` **Following the ride.** During a ride the window is, by default, 10 minutes wide with the
  current position (RIDE-17) three quarters of the way across: about 7½ minutes ridden and 2½ minutes of terrain
  to come. It rolls along as the ride goes, and stops at the axis's ends, so near the start more is to come and
  near the finish the finish flag stays in view. A ride whose axis is 10 minutes or shorter shows the whole axis.
  In a free ride there's nothing to come, so the latest sample sits at the right edge once the ride passes
  10 minutes. After a pinch or drag, the window stays where the rider left it, then goes back to following
  10 seconds after the last touch, or at once on a double-tap (RIDE-25). When the ride finishes, the
  charts show the whole axis, as for a saved ride.
- **RIDE-27** `[impl, unverified]` **Overview strip.** Under the charts, in place of the old "0:00 … end" axis labels, a thin
  strip shows the whole axis: the terrain's outline, small, with the window shown as a highlighted box and the
  current position as a tick. To its left and right are the times at the window's start and end, lined up with
  the plots' edges. Tapping or dragging on the strip moves the window there, centred on the touch, as a pan does
  (RIDE-26: following resumes 10 seconds later).
