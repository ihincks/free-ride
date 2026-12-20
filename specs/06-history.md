# Ride history

## Saving

- **HIST-1** `[impl, unverified]` Every ride is saved automatically when its summary appears (RIDE-12), whether it
  finished or was stopped, as long as at least one second was ridden. A saved ride holds:
  - its start date and time (wall clock)
  - the program's id and name ("Just ride" for a free ride), and a copy of the program's segments at
    the time of the ride, so the profile can still be drawn after the program is edited or deleted
  - the summary values of RIDE-12
  - one sample per ridden second: program position (RIDE-19), power, cadence, resistance and heart rate,
    each of which may be missing
- **HIST-2** `[impl, unverified]` The ride summary has a **Discard** button next to **Log ride**. (Log ride keeps the ride, which
  is already saved, and returns to the home screen.) After confirmation it deletes the ride
  that was just saved and returns to the home screen.

## Storage

- **HIST-3** `[impl, unverified]` History is stored on the phone in the app's private storage, in two parts:
  - `history.json`, `{ "version": 1, "rides": [...] }`, with each ride's id, start time,
    program id and name, and summary. The list screen reads only this file.
  - `rides/<id>.json`, with the ride's segments and per-second samples.

  Unknown fields **must** be ignored when reading. Writes **must** be atomic, as in PROG-4.
- **HIST-4** `[impl, unverified]` If `history.json` can't be read, it **must** be copied to `history.broken.json`,
  and history starts empty. If a ride's sample file is missing or unreadable, the ride's detail screen
  shows its summary without charts.
- **HIST-5** `[impl, unverified]` Deleting a ride removes its entry from `history.json` and deletes its sample file.

## Screens

- ~~**HIST-6** The home screen has a **History** button that opens the history list.~~ Replaced by the tab row (HIST-14).
- **HIST-11** `[impl, unverified]` The home screen, the history list, the history calendar (HIST-12) and the Devices
  page (BIKE-14) are four side-by-side pages, in that order from left to right. Swiping left moves one page right, following
  the finger; swiping right moves back.
  On any page but home, the system back gesture returns to home rather
  than leaving the app. Returning from a ride's detail screen (HIST-8) lands on the page it was opened from.
- **HIST-14** `[impl, unverified]` A tab row at the top of the screen, labelled **Programs**, **History**,
  **Calendar** and **Devices**, names the four pages (HIST-11) and replaces their title bars. The current page's tab is
  highlighted. Tapping a tab animates to its page. These pages have no Back button.
- **HIST-7** `[impl, unverified]` The history list shows rides newest first. Each row shows the date and start time,
  program name, ridden time, and average power, average heart rate and calories, hiding any that are missing.
  Above the list is a total for the last 7 days: number of rides and ridden time.
  With no rides, it says so.
- **HIST-8** `[impl, unverified]` Tapping a ride opens its detail screen. This shows the date and start time, the
  summary values, and the terrain, effort and heart rate charts (RIDE-17, RIDE-18), drawn from the
  saved samples without a position marker. Instead of live values, each line is labelled with its
  name at its end. Like the ride screen, it fits portrait and
  landscape without scrolling (RIDE-16).
- **HIST-9** `[impl, unverified]` The detail screen can delete the ride, after confirmation, then returns to the list.
- **HIST-12** `[impl, unverified]` The history calendar shows one month at a time as a grid of weeks starting on
  Monday, with a header naming the month and year and buttons to move to the previous and next month.
  It opens on the current month; the next-month button is disabled on the current month.
  A day with at least one ride (by start time, in the phone's time zone) has its number in a filled
  circle. Today is outlined.
- **HIST-13** `[impl, unverified]` Tapping any day selects it and lists that day's rides below the calendar,
  oldest first, as rows like HIST-7. Tapping a row opens the ride's detail screen (HIST-8).
  A selected day with no rides says so. Before a day is selected, the space says to tap a day.

## Limits

- **HIST-10** `[impl, unverified]` A ride in progress is not saved if the app process is killed before it ends.
  Recovering it is in the backlog.
