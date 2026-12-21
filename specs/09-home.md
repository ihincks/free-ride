# Home and navigation

## Tabs

- **HOME-2** `[impl, unverified]` The app has five tab pages, left to right: **Home**, **Plan** (PLAN-11), **Calendar**
  (HIST-16), **Stats** (STAT-1) and **Devices** (BIKE-14). (Stats was added 2026-12-20; there were four tabs before.) (Until 2026-12-20, the Plan tab was called
  Plans and the Calendar tab History.) This replaces HIST-11 and HIST-14's layout; the separate Calendar
  tab is merged into History. The tab row, swiping, highlighting and back behaviour are otherwise as HIST-11 and
  HIST-14 described: swiping moves one page, following the finger; tapping a tab animates to it; the system back
  gesture on any page but Home returns to Home; returning from a ride's detail screen lands on the page it was
  opened from.

## Home

- **HOME-1** `[impl, unverified]` The Home page scrolls, and has, top to bottom:
  - the training plan section (HOME-3)
  - the workouts section (HOME-4)

  The device statuses (BIKE-15) stay pinned to the bottom of the page, below the scrolling part.

  *Earlier on 2026-12-20, Just ride (HOME-4) was a primary button at the top of Home. Before that, Home had three
  large actions: Free ride, a Workouts card that opened a separate Workouts screen (PROG-19), and a training plan
  card showing only today's or the next workout.*
- **HOME-3** `[impl, unverified]` The **training plan section** is a card (LOOK-8):
  - with an active plan (PLAN-4): the plan's name in Accent bright as the card's title, with "Week 3 of 8" and the
    week's label under it. Tapping the title opens the Plan tab. Then the plan's next three workouts not done,
    from today on, skipping rest days and missed days (fewer if the plan has fewer left), each as a plan day row
    (PLAN-12): "Today" or the date, length, workout name and zone bar. Tapping a row opens its workout preview
    (PLAN-23); a row for today also has a **Ride** button that starts it (RIDE-20). If today had workouts and all
    are done, "Done for today" comes first. If no workouts are left, "No workouts left in this plan".
  - a finished plan (PLAN-9), or no active plan: the title "Start a new training plan", a one-sentence explanation
    of what a plan is, and buttons **Make a plan for me** (the generator, PLAN-14) and **Start from scratch** (the
    plan editor with one empty week, as PLAN-11's New plan format). If there are saved plans, a tertiary
    **Choose a saved plan** button opens the Plan tab.
- **HOME-4** `[impl, unverified]` The **workouts section** has the heading "Start a one-off workout" (LOOK-10). First comes **Just ride**, which starts a free
  ride (RIDE-1; called "Free ride" until 2026-12-20). It looks like the workout rows, with "No set workout · ride as
  long as you like" under its name, no zone bar, and only a **Ride** button; tapping it anywhere also starts the
  ride. Then every workout with name, total duration and segment count, and a zone bar (LOOK-14). Each workout can be ridden (its **Ride** button; until 2026-12-20 tapping the row did this too, now HOME-5),
  edited (**Edit**), duplicated or deleted (from its ⋮ menu; PROG-8, PROG-9). Under the list are two secondary buttons (LOOK-7; tertiary until 2026-12-20),
  one above the other: **New workout format**, which opens the editor on a new workout (PROG-14), and
  **Restore starter workouts** (PROG-6). (New workout was a secondary button beside the heading until 2026-12-20;
  it's named "workout format" so it doesn't read as starting a ride.) This replaces the separate Workouts screen (PROG-19).
- **HOME-5** `[impl, unverified]` Tapping a workout row anywhere other than its buttons opens its **workout preview**
  (PLAN-23), so it can be looked at without starting a ride. The preview has a **Ride** button that starts the
  workout as its row's Ride button does (RIDE-1). Only the Ride buttons start a ride. Just ride isn't affected:
  it has no workout to preview, so tapping it anywhere still starts a free ride.
