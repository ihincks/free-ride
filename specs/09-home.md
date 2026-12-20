# Home and navigation

## Tabs

- **HOME-2** `[impl, unverified]` The app has four tab pages, left to right: **Home**, **Plans** (PLAN-11), **Calendar**
  (HIST-16) and **Devices** (BIKE-14). (The Calendar tab was called History until 2026-12-20.) This replaces HIST-11 and HIST-14's layout; the separate Calendar
  tab is merged into History. The tab row, swiping, highlighting and back behaviour are otherwise as HIST-11 and
  HIST-14 described: swiping moves one page, following the finger; tapping a tab animates to it; the system back
  gesture on any page but Home returns to Home; returning from a ride's detail screen lands on the page it was
  opened from.

## Home

- **HOME-1** `[impl, unverified]` The Home page has three large actions, one above the other, and nothing else besides the
  device statuses at the bottom of the page (BIKE-15):
  - **Free ride**: starts a free ride (RIDE-1) straight away.
  - **Workouts**: opens the Workouts screen (PROG-19), to choose one to ride or to manage them.
  - **Training plan**, whose text follows the active plan (PLAN-4):
    - a workout scheduled today and not done: "Today: Hard blocks 3×10 · 50 min", with "Week 3 of 8" under it.
      Tapping it starts that workout (RIDE-20).
    - today's workout done, or a rest day: "Done for today" or "Rest day", with the next workout and its day,
      e.g. "Next: Thu · Easy ride · 45 min". Tapping it opens the Plans tab.
    - a finished plan (PLAN-9), or no active plan: "Choose a training plan". Tapping it opens the Plans tab.

  Free ride is the primary button (LOOK-7); the other two are cards (LOOK-8), so the plan card has room for its two lines.
