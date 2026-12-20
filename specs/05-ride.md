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

- **RIDE-7** `[impl, unverified]` The ride info shows the current segment prominently:
  - the program name and segment N of M, in small type
  - the segment's name, large
  - a large countdown for the segment
  - the segment's targets (resistance, cadence, power), in large type, each marked with its chart color.
    Next to the resistance and cadence targets, an arrow says which way to go: ▲ if the live value is
    below the target's green zone, ▼ if above, ✓ if within it, and nothing with no fresh reading.
    The live value follows the arrow, e.g. "▲ 82". Both are colored as in RIDE-9.
  - elapsed time and time left
  - overall progress, as the marker on the terrain chart (RIDE-17)
  - a "Next" line with the next segment's name, duration and targets. Since 2026-12-20 its targets go on a second,
    smaller line under the name and duration, and neither line is cut off: a line too long for the screen wraps
    (it was one line ending in "…" before)

  A free ride shows a large elapsed-time counter instead of the countdown, and no targets.
- **RIDE-8** `[impl, unverified]` There are no metric tiles. On the effort and heart rate charts, each line's latest
  value is written just to the right of the line's head, in the line's color, e.g. "150 W". Labels that
  would overlap are moved apart vertically; the colors tell them apart. The charts keep a margin on the
  right so a label at the end of the axis still fits. A value with no fresh reading shows "--".
  Heart rate is the exception: its live value and source (Sensor or Bike, HR-5) go in the chart's title,
  e.g. "Heart rate (142 bpm · Sensor)", or "Heart rate (-- bpm)" with no fresh reading, and the line has
  no label. A saved ride's chart is titled "Heart rate (bpm)".
- **RIDE-9** `[impl, unverified]` The resistance and cadence arrows (RIDE-7) are colored by how close the live value
  is to its target:

  | Metric | Green (on target) | Amber (close) | Red (off target) |
  |---|---|---|---|
  | Cadence | within ±5 rpm | within ±10 rpm | further off |
  | Resistance | within ±2 levels | within ±5 levels | further off |

  Power is not compared with its target. (It used to be: green within ±5%, amber within ±10%.
  Removed 2026-12-19, when live values moved onto the charts in their series colors.)
- **RIDE-10** `[impl, unverified]` In segments longer than 5 seconds, a short beep sounds at 3, 2 and 1 seconds remaining.
- **RIDE-11** `[impl, unverified]` A segment change plays a distinct beep and a 300 ms vibration.
  Finishing the ride plays a longer tone.

- **RIDE-21** `[impl, unverified]` **Zone targets.** A segment with a zone (PROG-16) shows it as its first, largest target,
  in the zone's colour (LOOK-14): its number and name, its bpm range, and how it feels (HR-9), e.g.
  "Zone 3 · Steady", "133–151 bpm", "Talk in short sentences". Next to it, an arrow compares live heart rate
  with the range as for cadence (RIDE-7): ▲ below, ▼ above, ✓ within. It's green within the range, amber
  within 5 bpm of it, and red further off.

  Heart rate takes a while to respond to a change in effort, so no arrow is shown for the first 45 seconds of a
  segment whose zone differs from the previous segment's. With no max heart rate set (HR-8), the zone shows
  its name and how it feels but no bpm range or arrow. The resistance and cadence targets, now hints,
  are shown below the zone as before. The "Next" line names the next segment's zone, e.g. "Next: Hard · 4 min".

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
