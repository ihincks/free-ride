# Training plans

A **training plan** is a schedule of workouts over several weeks. It builds the rider up gradually, with
easier weeks for recovery, rather than repeating the same workouts. Plans can be made for the rider from a
few questions (the generator), started from a starter plan, or built by hand.

Words in the app stay plain (HR-9): "easier week", "ease off before the day", not "deload" or "taper".
The training ideas behind the generator are noted in *Background* at the end, for the spec only.

## Model

- **PLAN-1** `[impl, unverified]` A plan has an id, a name, an optional description, and an ordered list of **weeks**.
  Each week has an optional label (e.g. "Building", "Easier week") and, for each weekday Monday to Sunday,
  either a workout or nothing (a rest day). A plan has at least one week.
- **PLAN-2** `[impl, unverified]` A plan holds its own copies of its workouts (PROG-1), with their own ids. Editing or
  deleting a workout from Home's workouts (HOME-4) doesn't change any plan, and editing a plan's workout doesn't
  change the workouts on Home.
- **PLAN-3** `[impl, unverified]` A plan made by the generator also keeps the answers it was made from (PLAN-14),
  so its detail screen can show them and it can be made again with changes.

## Active plan

- **PLAN-4** `[impl, unverified]` At most one plan is **active**. Starting a plan asks for a start date (default today).
  Week 1 is the calendar week (Monday to Sunday) containing the start date; days in week 1 before the start
  date are skipped, not missed. Starting a plan while another is active ("Start this plan", or "Save and start"
  for a generated plan) first asks for confirmation in its own dialog, before the start date: "End <other
  plan>?", saying only one plan can be active and that the other plan's upcoming workouts come off the calendar
  while past days stay. **End it and continue** goes on to the start date, and starting then ends the other plan
  (PLAN-8); **Cancel** changes nothing.
- **PLAN-5** `[impl, unverified]` Each scheduled day of the active plan is in one of these states:
  - **done**: a ride started from that day (RIDE-20) was saved, with at least half the workout's duration ridden
  - **today**: it's today and not done
  - **upcoming**: in the future and not done
  - **missed**: in the past and not done

  A ride started from a scheduled day that's shorter than half the workout leaves the day as it was;
  the ride is still saved to history. Deleting a ride from history (HIST-9) undoes the day's done state if
  it was the only ride counting for it. Free rides and rides from Home's workouts (HOME-4) never count toward a plan.
- **PLAN-6** `[impl, unverified]` Missed days stay missed. The plan doesn't move later. A missed day can still be ridden
  from the calendar (HIST-19) or the plan screen, and becomes done.
  The rider can move a missed day to later in its week (PLAN-24); the rest of the plan still doesn't move.
- **PLAN-7** `[impl, unverified]` An active plan can be edited (PLAN-12). Changes apply to every day not yet done;
  done days keep their link to their ride.
- **PLAN-8** `[impl, unverified]` **End plan**, after confirmation, makes the plan inactive. Its upcoming days disappear
  from the calendar. Its past days, done or missed, stay on the calendar as a record.
- **PLAN-9** `[impl, unverified]` After the last day of its last week, a plan is **finished**. The Plan tab says so,
  with how many of its workouts were done, and offers to choose or make the next plan. A finished plan's days
  stay on the calendar like an ended plan's.

## Storage

- **PLAN-10** `[impl, unverified]` Plans are stored in `plans.json` (`{ "version": 1, "plans": [...] }`), and the active
  plan and the record of past plans (which plan, start date, end date, each day's state and ride ids) in
  `plan-progress.json`. Both follow PROG-3, PROG-4 and PROG-5: unknown fields ignored, atomic writes, and a
  `.broken.json` copy if unreadable. Ended and finished plans' records keep a copy of the days they scheduled,
  so the calendar can still show them after the plan is edited or deleted.
  Each day's record keeps the date it was planned for as well as its current date (PLAN-28).

## Screens

- **PLAN-11** `[impl, unverified]` The **Plan** tab (HOME-2; called Plans until 2026-12-20) shows:
  - with an active plan, a card at the top: the plan's name, "Week 3 of 8" and the week's label, the week's
    days as a row of seven marks (done, missed, today, upcoming, rest: LOOK-15), and the next workout not done
    with its day, length and zone bar, and a **Start** button. Below it, **View plan** and **End plan**.
  - a **Saved plans** list (called Your plans until 2026-12-20): each plan's name, number of weeks, workouts per
    week, and hours per week (the average over its weeks). Tapping one opens its detail screen.
  - under the list, two secondary buttons (LOOK-7), one above the other: **New plan format**, which offers
    **Make a plan for me** (the generator, PLAN-14) or **Start from scratch** (the editor with one empty week),
    and **Restore starter plans** (PLAN-22). (Until 2026-12-20 New plan was a secondary button beside the
    Saved plans heading and Restore starter plans a tertiary button.)
  With no plans at all, it explains what a plan is in one sentence under the Saved plans heading.
- **PLAN-12** `[impl, unverified]` A plan's **detail screen** lists its weeks, each with its label, and under it each
  scheduled day: weekday, workout name, length and zone bar. Each week shows its total riding time.
  For the active plan, each day also shows its date and state (PLAN-5), and a day not yet done can be ridden
  from here. Actions: **Start this plan** (or "Active" if it is), **Edit**, **Duplicate**, **Delete**
  (with confirmation; deleting the active plan ends it first), and for generated plans **Make again**, which
  opens the generator with its answers filled in.
- **PLAN-13** `[impl, unverified]` The **plan editor** edits the name, description and weeks. Weeks can be added (as a copy
  of the last week), duplicated, deleted, moved and relabelled. Tapping a weekday sets it to:
  a copy of one of the saved workouts (HOME-4), a new workout (in the workout editor), or a rest day.
  Tapping a day with a workout can also edit that copy in the workout editor. Save needs a non-blank name and
  at least one workout. Leaving with unsaved changes asks, as PROG-13.

- **PLAN-23** `[impl, unverified]` Tapping a scheduled day's workout opens a **workout preview**, so it can be seen in advance.
  This works from a plan's detail screen (PLAN-12, including a generated plan not yet saved), the active plan card
  (PLAN-11), Home's plan section (HOME-3) and a calendar day (HIST-19). The preview shows:
  - the workout's name, length, and when it's scheduled ("Thu 7 Jan · Week 3 of 8 · Building") if it's a day of
    the active plan
  - its terrain (RIDE-17, RIDE-23), drawn as before a ride, with no position marker
  - its segments in order: name, length, zone with its name and bpm range (HR-9; no range without a max heart rate),
    and any resistance, cadence and power hints
  - a **Ride** button for a day of the active plan that isn't done (RIDE-20)
  - a **Ride** button for a one-off workout opened from Home (HOME-5), which starts it as a one-off ride (RIDE-1)

  It has a Back button to where it was opened from.

## Moving a day

- **PLAN-24** `[impl]` A day of the active plan that isn't done can be **moved** to another day of the same week
  (Monday to Sunday), today or later. This includes a missed day while its week isn't over; once moved, it's no
  longer missed. Only its date changes: its workout, week and plan stay the same. Moving it back to the day it was
  planned on is allowed. The workout preview (PLAN-23) has a **Move** button for such a day. It lists the week's
  days from today on, other than the day's current one, each with what's on it ("Rest", or the names of its
  workouts). Choosing one moves the day there.
- **PLAN-25** `[impl]` A date can hold more than one workout when a day is moved onto a date that already has one.
  Each stays its own plan day, with its own state (PLAN-5), Ride button and preview, and its own rides. Where a
  date's workouts are shown together:
  - the plan detail screen (PLAN-12) and a selected calendar day (HIST-19) list each, in the order they were planned
  - the active plan card's week marks (PLAN-11) and the calendar marks (HIST-18) show the date's state as its first
    workout not done, or done if all are done. The calendar ring is the hardest zone among the workouts not done.
  - Home (HOME-3) lists each of today's workouts not done as its own "Today" row, and "Done for today" once all are done.
- **PLAN-26** `[impl]` A moved day says where it came from, e.g. "Moved from Thu", on the plan detail screen,
  a selected calendar day and the workout preview. On the plan detail screen it's listed in its week at its new date.
- **PLAN-27** `[impl]` Editing the active plan (PLAN-7) puts moved days that aren't done back on the days the edited
  plan schedules. When the active plan has such days, the plan editor says so above the name:
  "Saving puts moved days back on their planned days." Done days stay on the date they were moved to.
- **PLAN-28** `[impl]` A ride started from a plan day (RIDE-20) remembers the day by the date it was planned on, so it
  counts for the right day even after the day is moved. Rides saved before PLAN-24 still count for their days.

## Morning reminder

- **PLAN-30** `[impl, unverified]` The Plan tab (PLAN-11) has a **Morning reminder** row, below the active plan card (or the
  finished card) and above Saved plans, shown whether or not a plan is active. It has a switch, off at first, and the
  reminder time, 7:00 at first, in the phone's 12- or 24-hour format. Tapping the time opens a time picker. Turning
  the switch on asks for notification permission (PLAT-10) if Ride doesn't have it. If notifications are blocked,
  the switch stays as it is and the row says "Notifications are off for Ride in Android settings."
- **PLAN-31** `[impl, unverified]` Each day at the reminder time, if the reminder is on and the active plan has workouts on
  today's date that aren't done (PLAN-5, PLAN-25), Ride posts one notification:
  - one workout: title "Today: <workout name>", text "<length> · Week 3 of 8 · Building" (PLAN-11's week text)
  - several: title "Today: <n> workouts", text each one's name and length, e.g. "Tempo 45 min, Easy ride 30 min"

  There is no notification on a rest day, with no active plan, or once today's workouts are all done. Missed days
  never get one. The notification goes away once today's workouts are all done (by a ride counting for them, PLAN-5).
- **PLAN-32** `[impl, unverified]` Tapping the notification opens Ride and removes the notification. With one workout, it
  opens that day's workout preview (PLAN-23), with its Ride button. With several, it opens Home (HOME-3), which lists
  each. If by then the day is done, has moved off today (PLAN-24), or the plan has ended, it opens Home.
  During a ride, it just brings Ride to the front, leaving the ride as it is.
- **PLAN-33** `[impl, unverified]` Whether to remind, and what to say, is worked out when the reminder time comes, from the
  plan as it is then. Starting, editing or ending a plan and moving days need no other step. The reminder keeps
  working after the phone restarts, the app is updated, or the time or time zone changes, and comes at the set
  time to within about a minute, also when the phone is idle. If the phone is off at the reminder time, no late
  reminder comes that day.

## Generator

- **PLAN-14** `[impl, unverified]` **Make a plan for me** asks, on one screen:
  - **Goal**, one of:
    - **Build endurance**: ride longer comfortably
    - **Get fitter**: get stronger and faster
    - **Ease back in**: return after a break, or keep fitness up when busy
    - **Get ready for a date**: build towards an event or trip
  - **Start date** (default: next Monday, or today if today is Monday)
  - **Length**: 4–16 weeks (default 8). For Get ready for a date it asks for **the date** instead, which must
    be 4–20 weeks after the start date; the plan's last week is the week before the date's week, and if the date
    isn't a Monday, the days of its own week before it are added as a final short week.
  - **Riding days**: 2–6 weekdays (default Tue, Thu, Sat)
  - **Hours per week**: 1–12 in half-hour steps (default 3), the most the plan will ask for in a week
  - with no max heart rate set (HR-8), the max heart rate field, with HR-10's suggestion. It can be left
    blank; the plan's zones still work by feel.

  **Make plan** shows the plan's detail screen (PLAN-12) before it's saved, with **Save and start**,
  **Save** and **Change answers**. Its default name is the goal and length, e.g. "Get fitter · 8 weeks".
- **PLAN-15** `[impl, unverified]` **Weekly time.** Weeks come in blocks of four: three building weeks, then an easier week.
  - Building weeks rise evenly from a starting share of the rider's hours to 100% at the last building week of the
    plan: from 70% for Build endurance and Get fitter, and from 50% for Ease back in (whose top is 90% instead of 100%).
  - An easier week is 60% of the week before it, labelled "Easier week". A plan's final week is never an easier week
    unless it's also the fourth of its block.
  - Get ready for a date ends by easing off: the final week (or two, for plans of 10 weeks or more) is 60%, then 40%,
    of the peak, labelled "Ease off before the day". The weeks before follow Build endurance for the first 40%
    of them, rounded down, then Get fitter.
- **PLAN-16** `[impl, unverified]` **Days in a week.** The week's time is split across its riding days. With three or more
  riding days, the last riding day of the week is the **long ride**, with 35% of the time; the rest is shared
  evenly. Each workout's length is rounded to the nearest 5 minutes, and is at least 20 minutes and at most 4 hours.
  The plan's weekly total may differ from the target by this rounding.
  (Changed 2026-12-20: the minimum was 30 minutes, which made every ride the same length in small weeks.)
  The long ride **must** be at least 15 minutes longer than every other ride that week. If it isn't, it takes 5 minutes
  at a time from the longest Easy ride, down to that ride's minimum, until it is. Hard days (PLAN-18) keep their time.
  If it still can't be, there's no long ride that week: the day is an Easy ride, and the week keeps its original split.
- **PLAN-17** `[impl, unverified]` **Kinds of workout.** Every generated workout starts with a 10-minute warm-up (5 min
  zone 1, then 5 min zone 2) and ends with a 5-minute cool-down in zone 1. In between:
  - **Easy ride**: zone 2 throughout.
  - **Long ride**: zone 2 throughout.
  - **Steady blocks**: zone 3 blocks with 5 minutes of zone 1 between them, the rest zone 2.
  - **Hard blocks**: zone 4 blocks, with zone 1 between them for half the block's length (at least 3 min).
  - **Short hard efforts**: zone 5 efforts with equal zone-1 recovery, the rest zone 2.

  Each gets a plain name, e.g. "Easy ride · 45 min", "Hard blocks 3×10", "Short hard efforts 6×2".
  Segments are named "Warm up", "Easy", "Steady", "Hard", "Very hard", "Recover" and "Cool down", and have
  zones only, no resistance or cadence hints.
- **PLAN-18** `[impl, unverified]` **Which workouts, by goal.** Hard days (anything but Easy ride and Long ride) are never the long
  ride, and never on consecutive days if the riding days allow it.
  - **Build endurance**: Easy rides and a long ride. From week 3, one riding day of each building week is Steady blocks.
  - **Get fitter**: one hard day a week with 2–3 riding days, two with 4 or more. Hard days alternate between Hard
    blocks and Short hard efforts, starting with Hard blocks. The rest are Easy rides and a long ride.
  - **Ease back in**: Easy rides only in weeks 1 and 2. From week 3, one riding day of each building week is
    Steady blocks, except that from week 5 odd-numbered weeks (5, 7, …) have Hard blocks instead.
  - Easier weeks keep at most one hard day, as Steady blocks at the first step of its progression.
  - Weeks easing off before a date keep one hard day, as Short hard efforts at the first step (4×2), so the
    legs stay sharp without adding load.
- **PLAN-19** `[impl, unverified]` **Progression.** Each kind of block steps up each time it appears in a building week,
  and stays at its last step after that:

  | Kind | Steps (number × minutes) |
  |---|---|
  | Steady blocks | 2×10, 2×15, 3×12, 3×15, 2×20, 3×20 |
  | Hard blocks | 3×6, 3×8, 3×10, 4×10, 3×12, 2×20 |
  | Short hard efforts | 4×2, 5×2, 6×2, 5×3, 6×3, 5×4 |

  If a step's blocks and recoveries don't fit in the day's workout length after the warm-up and cool-down, blocks are
  removed one at a time until they do, down to one. If even one doesn't fit, the day becomes an Easy ride.
- **PLAN-20** `[impl, unverified]` **Mostly easy.** In every generated week, at least 75% of the riding time **must** be in
  zones 1 and 2. If a week's hard days would break this, their blocks are reduced as in PLAN-19 until it holds.
- **PLAN-21** `[impl, unverified]` The generator is deterministic: the same answers always make the same plan.

## Starter plans

- **PLAN-22** `[impl, unverified]` On first launch, three starter plans are saved, made by the generator:
  - "Build endurance · 8 weeks": Tue, Thu, Sat, 3 hours
  - "Get fitter · 8 weeks": Tue, Thu, Sat, Sun, 4 hours
  - "Ease back in · 4 weeks": Tue, Thu, Sat, 2 hours

  "Restore starter plans" on the Plan tab adds back any starter whose name is missing, as PROG-6.
- **PLAN-29** `[impl, unverified]` "Restore starter plans" (PLAN-22) asks first, as PROG-22: "Restore starter plans?",
  saying it adds back any starter plan that's missing and doesn't change the rider's other plans or the active plan,
  with **Restore** and **Cancel**.

## Background (not shown in the app)

The generator follows widely published endurance-training principles, written here in our own words:
most riding is easy (a "polarized" or roughly 80/20 split), load rises gradually over three weeks then drops for
a recovery week, hard sessions are spaced out, interval work progresses by adding time at intensity, and volume
is reduced before an event while keeping some intensity. Zones by percentage of max heart rate are a common,
simple five-zone scheme. No other app's plans or workouts are copied.

## Open questions

- ~~Should the rider be able to move a single scheduled day without editing the plan?~~ Yes, within its week
  (PLAN-24 to PLAN-28, 2026-12-20).
