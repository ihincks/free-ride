# Ride history

## Saving

- **HIST-1** `[impl, unverified]` Every ride is saved automatically when its summary appears (RIDE-12), whether it
  finished or was stopped, as long as at least one second was ridden. A saved ride holds:
  - its start date and time (wall clock)
  - the workout's id and name ("Just ride" for a free ride), and a copy of the workout's segments at
    the time of the ride, so the profile can still be drawn after the workout is edited or deleted
  - the summary values of RIDE-12
  - one sample per ridden second: program position (RIDE-19), power, cadence, resistance and heart rate,
    each of which may be missing
- **HIST-2** `[impl, unverified]` The ride summary has a **Discard** button next to **Log ride**. (Log ride keeps the ride, which
  is already saved, and returns to the home screen.) After confirmation it deletes the ride
  that was just saved and returns to the home screen.

- **HIST-15** `[impl, unverified]` A saved ride also holds, when they apply: the plan id and scheduled day it was started
  from (RIDE-20), and the time in each zone (RIDE-22) with the max heart rate it was worked out from.

## Storage

- **HIST-3** `[impl, unverified]` History is stored on the phone in the app's private storage, in two parts:
  - `history.json`, `{ "version": 1, "rides": [...] }`, with each ride's id, start time,
    workout id and name, and summary. The list screen reads only this file.
  - `rides/<id>.json`, with the ride's segments and per-second samples.

  Unknown fields **must** be ignored when reading. Writes **must** be atomic, as in PROG-4.
- **HIST-4** `[impl, unverified]` If `history.json` can't be read, it **must** be copied to `history.broken.json`,
  and history starts empty. If a ride's sample file is missing or unreadable, the ride's detail screen
  shows its summary without charts.
- **HIST-5** `[impl, unverified]` Deleting a ride removes its entry from `history.json` and deletes its sample file.

## Screens

- ~~**HIST-6** The home screen has a **History** button that opens the history list.~~ Replaced by the tab row (HIST-14).
- ~~**HIST-11** The home screen, the history list, the history calendar (HIST-12) and the Devices
  page (BIKE-14) are four side-by-side pages, in that order from left to right. Swiping left moves one page right, following
  the finger; swiping right moves back.
  On any page but home, the system back gesture returns to home rather
  than leaving the app. Returning from a ride's detail screen (HIST-8) lands on the page it was opened from.~~
  *Replaced by HOME-2 (2026-12-20), when Plans got a tab and Calendar merged into History.*
- ~~**HIST-14** A tab row at the top of the screen, labelled **Programs**, **History**,
  **Calendar** and **Devices**, names the four pages (HIST-11) and replaces their title bars. The current page's tab is
  highlighted. Tapping a tab animates to its page. These pages have no Back button.~~ *Replaced by HOME-2 (2026-12-20).*
- **HIST-16** `[impl, unverified]` The Calendar tab (HOME-2) has a two-way toggle at the top, **List** and **Month**, like the Devices
  toggle (BIKE-14). List is HIST-7's list; Month is the calendar (HIST-12, HIST-13, HIST-17 to HIST-19).
  It opens on Month, and remembers the choice while the app is running.
- **HIST-7** `[impl, unverified]` The history list shows rides newest first. Each row shows the date and start time,
  program name, ridden time, and average power, average heart rate and calories, hiding any that are missing.
  ~~Above the list is a total for the last 7 days: number of rides and ridden time.~~ *Removed 2026-12-20:
  totals moved to the Stats tab (STAT-2).*
  With no rides, it says so.
- **HIST-8** `[impl, unverified]` Tapping a ride opens its detail screen. This shows the date and start time, the
  summary values, and the terrain, effort and heart rate charts (RIDE-17, RIDE-18), drawn from the
  saved samples without a position marker. Instead of live values, each line is labelled with its
  name at its end. The charts open on the whole ride and can be zoomed and panned (RIDE-25), with the
  overview strip (RIDE-27); they don't follow anything (no RIDE-26), so they stay where they're left. Like the ride screen, it fits portrait and
  landscape without scrolling (RIDE-16).
- **HIST-9** `[impl, unverified]` The detail screen can delete the ride, after confirmation, then returns to the list.
- **HIST-12** `[impl, unverified]` The history calendar shows one month at a time as a grid of weeks starting on
  Monday, with a header naming the month and year and buttons to move to the previous and next month.
  It opens on the current month; the next-month button is disabled on the current month.
  A day with at least one ride (by start time, in the phone's time zone) has its number in a filled
  circle. Today is outlined.
- **HIST-17** `[impl, unverified]` The calendar can move into the future: the next-month button is enabled up to the month
  of the last scheduled day of the active plan, or the current month with no active plan. (This changes HIST-12's
  "disabled on the current month".)
- **HIST-18** `[impl, unverified]` Days of the active plan, and the past days of ended and finished plans (PLAN-8, PLAN-9),
  are marked on the calendar by their state (PLAN-5, LOOK-15): upcoming and today's scheduled days have a ring in the
  colour of the workout's hardest zone; missed days a small muted cross under the number. A day with a ride keeps
  its filled circle (HIST-12) whether or not it was scheduled. For Get ready for a date, the date itself has a
  small flag.
- **HIST-19** `[impl, unverified]` Selecting a day with a scheduled workout lists it above that day's rides: its name, length,
  zone bar and state, with the plan's name and week. If it's not done, a **Ride** button starts it (RIDE-20), on any
  day: today, a missed day, or ahead of time in the future. Riding ahead counts for the scheduled day, not the day ridden.
  On today or a future day with a scheduled workout, HIST-13's "no rides" message isn't shown.
- **HIST-13** `[impl, unverified]` Tapping any day selects it and lists that day's rides below the calendar,
  oldest first, as rows like HIST-7. Tapping a row opens the ride's detail screen (HIST-8).
  A selected day with no rides says so. Before a day is selected, the space says to tap a day.

## Limits

- **HIST-10** `[impl, unverified]` A ride in progress is not saved if the app process is killed before it ends.
  Recovering it is in the backlog.
