# Backlog

Ideas that have come up, not yet specified. When one is picked up, its requirements move into
the relevant spec with status `[planned]`.

- **Recover an interrupted ride** (HIST-10): checkpoint samples during the ride, so a ride whose
  process is killed can still be saved.
- **Export.** FIT or TCX files for Strava or Garmin Connect.
- **Battery-optimization guidance** (PLAT-7).
- **Power model.** If the C6's reported power is missing or implausible, compute power from resistance
  level and cadence using a calibration table.
- **Threshold test.** A test ride (e.g. 30 minutes hard) to find threshold heart rate, for more precise zones
  than max heart rate (HR-8), with plans that retest every few weeks.
- **Adapt the plan** to what actually happened: shift after missed days, or ease off when rides keep missing
  their zone.
- **ESP32 mod.** A sensor or motor on the C6's resistance mechanism, broadcast as FTMS. This would enable
  ERG mode and programs that set resistance automatically.
- **Import/export workouts** as files, possibly `.zwo`.
- **Foreground service for rides.** A `connectedDevice` foreground service with a notification while a ride is
  running or paused, so Android doesn't stop a ride left in the background (RIDE-37), Samsung especially.
