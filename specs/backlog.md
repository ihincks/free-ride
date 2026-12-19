# Backlog

Ideas that have come up, not yet specified. When one is picked up, its requirements move into
the relevant spec with status `[planned]`.

- **Recover an interrupted ride** (HIST-10): checkpoint samples during the ride, so a ride whose
  process is killed can still be saved.
- **Export.** FIT or TCX files for Strava or Garmin Connect.
- **Start the watch from the phone.** Starting a ride on the phone starts the watch exercise.
  Wear OS limits on starting a foreground service from the background need investigating.
- **Battery-optimization guidance** (PLAT-7).
- **Power model.** If the C6's reported power is missing or implausible, compute power from resistance
  level and cadence using a calibration table.
- **Heart-rate targets** per segment, e.g. a zone or a maximum.
- **ESP32 mod.** A sensor or motor on the C6's resistance mechanism, broadcast as FTMS. This would enable
  ERG mode and programs that set resistance automatically.
- **Import/export programs** as files, possibly `.zwo`.
