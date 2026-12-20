# Workouts

A **workout** is a timed list of segments that the rider follows by hand. Until 2026-12-20 workouts were
called **programs**; the requirement prefix stays `PROG` because IDs are never renumbered. Multi-week
schedules of workouts are **training plans** (08-plans.md).

- **PROG-15** `[impl, unverified]` The app calls these **workouts** everywhere the rider can see: buttons, titles,
  dialogs, empty states and starter names. The word "program" no longer appears in the UI.

## Model

- **PROG-1** `[impl]` A **workout** has an id, a name, and an ordered list of segments.
  Its total duration is the sum of its segment durations.
- **PROG-2** `[impl]` A **segment** has an id, a name (may be blank), a duration in whole seconds (> 0), and
  optional targets:
  - resistance level, 0–100
  - cadence, in rpm
  - power, in watts

  An absent target means "no target"; the ride screen shows no comparison for it.
- **PROG-16** `[impl, unverified]` A segment also has an optional **effort zone**, 1 to 5 (HR-9). The zone is the
  segment's main target. Resistance and cadence act as hints for how to get there on the bike; a segment
  can have a zone, hints, both or neither.

## Storage

- **PROG-3** `[impl, unverified]` Workouts are stored on the phone as JSON in the app's private storage
  (`programs.json`, `{ "version": 1, "programs": [...] }`). Unknown fields **must** be ignored when reading,
  so older app versions can read newer files.
- **PROG-17** `[impl, unverified]` Workouts move to `workouts.json`, `{ "version": 2, "workouts": [...] }`.
  If `workouts.json` doesn't exist but `programs.json` does, the workouts are read from `programs.json`,
  saved to `workouts.json`, and `programs.json` is left in place as a backup. Workouts with no zones
  keep working exactly as before.
- **PROG-4** `[impl, unverified]` Writes **must** be atomic: write a temp file, then rename it,
  so a crash can't corrupt saved workouts.
- **PROG-5** `[impl, unverified]` If the file can't be read, it **must** be copied to `<name>.broken.json`
  (`programs.broken.json`, or `workouts.broken.json` after PROG-17)
  before falling back to the starter workouts, so the rider's data isn't lost.
- **PROG-6** `[impl, unverified]` On first launch, the starter workouts are saved: Easy Spin 20,
  Intervals 6×1, Climb Pyramid and Tempo 2×10. Their resistance targets are rough guesses for the C6.
  "Restore starter workouts" adds back any starter whose name is missing, without touching other workouts.
- **PROG-18** `[impl, unverified]` Each starter workout's segments get an effort zone as well as their resistance
  and cadence hints: warm-ups and cool-downs zone 1, Easy Spin 20's main part zone 2, Tempo 2×10's blocks zone 3,
  Climb Pyramid's climbs zone 3 rising to 4 at the top, Intervals 6×1's efforts zone 5 with zone 1 recoveries.
  Restoring starters (PROG-6) doesn't change a starter that's already there.

## Managing workouts

- ~~**PROG-7** The home screen lists all programs with name, total duration and segment count.
  Each program can be ridden, edited, duplicated or deleted.~~ *Replaced by PROG-19 (2026-12-20): the home
  screen became three actions (HOME-1), and the list moved to its own screen.*
- ~~**PROG-19** The **Workouts** screen, opened from home (HOME-1), lists all workouts with name,
  total duration and a small bar showing the shape of its zones (LOOK-14). Each workout can be ridden,
  edited, duplicated or deleted, and there's a **New workout** button. It has a Back button to home.~~
  *Replaced by HOME-4 (2026-12-20): the list moved onto Home, and the Workouts screen was removed.*
- **PROG-8** `[impl, unverified]` Deleting a workout asks for confirmation.
- **PROG-9** `[impl, unverified]` Duplicating creates a new workout named "<name> (copy)", with new ids for it and its segments.

## Editor

- **PROG-10** `[impl, unverified]` The editor edits the workout name and its segments. For each segment:
  name, minutes, seconds, and the resistance, rpm and watts targets.
  Segments can be added, deleted, duplicated, and moved up or down.
- **PROG-20** `[impl, unverified]` Each segment in the editor also has an effort picker: none, or zones 1 to 5,
  each shown with its name and colour ("2 · Easy", LOOK-14). Resistance and rpm are labelled as hints.
  A new segment (PROG-11) copies the previous segment's zone too, and a new workout's warm-up (PROG-14)
  is zone 1. Deleting a workout doesn't affect training plans, which hold their own copies (PLAN-2).
- **PROG-11** `[impl, unverified]` A new segment copies the previous segment's duration and targets, with a blank name.
- **PROG-12** `[impl, unverified]` Save is enabled only when the name is not blank, there is at least one segment,
  and every segment's duration is greater than 0. Number fields accept digits only, up to 4 digits.
  Resistance is clamped to 0–100 on save.
- **PROG-13** `[impl, unverified]` Leaving the editor with unsaved changes asks whether to discard them,
  with an option to save if the workout is valid.
- **PROG-14** `[impl, unverified]` A new workout starts with one 5-minute warm-up segment
  (resistance 20, 85 rpm).
