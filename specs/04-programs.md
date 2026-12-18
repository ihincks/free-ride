# Programs

## Model

- **PROG-1** `[impl]` A **program** has an id, a name, and an ordered list of segments.
  Its total duration is the sum of its segment durations.
- **PROG-2** `[impl]` A **segment** has an id, a name (may be blank), a duration in whole seconds (> 0), and
  optional targets:
  - resistance level, 0–100
  - cadence, in rpm
  - power, in watts

  An absent target means "no target"; the ride screen shows no comparison for it.

## Storage

- **PROG-3** `[impl, unverified]` Programs are stored on the phone as JSON in the app's private storage
  (`programs.json`, `{ "version": 1, "programs": [...] }`). Unknown fields **must** be ignored when reading,
  so older app versions can read newer files.
- **PROG-4** `[impl, unverified]` Writes **must** be atomic: write a temp file, then rename it,
  so a crash can't corrupt saved programs.
- **PROG-5** `[impl, unverified]` If the file can't be read, it **must** be copied to `programs.broken.json`
  before falling back to the starter programs, so the rider's data isn't lost.
- **PROG-6** `[impl, unverified]` On first launch, the starter programs are saved: Easy Spin 20,
  Intervals 6×1, Climb Pyramid and Tempo 2×10. Their resistance targets are rough guesses for the C6.
  "Restore starter programs" adds back any starter whose name is missing, without touching other programs.

## Managing programs

- **PROG-7** `[impl, unverified]` The home screen lists all programs with name, total duration and segment count.
  Each program can be ridden, edited, duplicated or deleted.
- **PROG-8** `[impl, unverified]` Deleting a program asks for confirmation.
- **PROG-9** `[impl, unverified]` Duplicating creates a new program named "<name> (copy)", with new ids for it and its segments.

## Editor

- **PROG-10** `[impl, unverified]` The editor edits the program name and its segments. For each segment:
  name, minutes, seconds, and the resistance, rpm and watts targets.
  Segments can be added, deleted, duplicated, and moved up or down.
- **PROG-11** `[impl, unverified]` A new segment copies the previous segment's duration and targets, with a blank name.
- **PROG-12** `[impl, unverified]` Save is enabled only when the name is not blank, there is at least one segment,
  and every segment's duration is greater than 0. Number fields accept digits only, up to 4 digits.
  Resistance is clamped to 0–100 on save.
- **PROG-13** `[impl, unverified]` Leaving the editor with unsaved changes asks whether to discard them,
  with an option to save if the program is valid.
- **PROG-14** `[impl, unverified]` A new program starts with one 5-minute warm-up segment
  (resistance 20, 85 rpm).
