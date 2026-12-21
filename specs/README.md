# Specs

The specs in this folder are the source of truth for what Ride does. Code implements specs;
when they disagree, either the code has a bug or the spec needs a deliberate change.

| File | Prefix | Covers |
|---|---|---|
| [00-overview.md](00-overview.md) | — | Purpose, scope, non-goals, glossary |
| [01-platform.md](01-platform.md) | `PLAT` | Supported devices and OS versions, permissions, build |
| [02-bike.md](02-bike.md) | `BIKE` | Finding, connecting to and reading data from the bike |
| [03-heart-rate.md](03-heart-rate.md) | `HR` (`WATCH` removed) | Heart rate from a Bluetooth sensor or watch; effort zones |
| [04-workouts.md](04-workouts.md) | `PROG` | Workouts (formerly programs): model, zones, storage, editing |
| [05-ride.md](05-ride.md) | `RIDE` | Running a ride: timer, targets, cues, summary |
| [06-history.md](06-history.md) | `HIST` | Saved rides: storage, list, detail |
| [07-look.md](07-look.md) | `LOOK` | Theme: palette, shapes and visual motifs |
| [08-plans.md](08-plans.md) | `PLAN` | Training plans: schedule, progress, generator, starters |
| [09-home.md](09-home.md) | `HOME` | Home page and tabs |
| [10-stats.md](10-stats.md) | `STAT` | Stats tab: totals and averages over a span of time |
| [backlog.md](backlog.md) | — | Planned and possible future work |

## Conventions

- **Requirement IDs.** Every requirement has a stable ID such as `BIKE-7`. IDs are never
  reused or renumbered; a removed requirement is struck through and marked *Removed*, with the reason.
- **Keywords.** **must** = required; **should** = expected unless there's a stated reason not to;
  **may** = optional.
- **Status.** Each requirement carries one of:
  - `[impl]`: implemented, and verified on real hardware.
  - `[impl, unverified]`: implemented, but not yet confirmed on real hardware.
  - `[planned]`: agreed, not built yet.
- **Traceability.** Tests name the requirement they check, e.g. `// BIKE-9`. Code comments
  reference an ID where the reason for some behavior lives in the spec.
- **Open questions** are listed at the end of each spec and resolved by editing the spec.

## Changing behavior

1. Edit the spec first: add or change requirements, with status `[planned]`.
2. Implement it, and add or update tests that reference the IDs.
3. Update the status to `[impl, unverified]`, or to `[impl]` once confirmed on a device.
