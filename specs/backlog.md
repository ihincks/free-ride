# Backlog

Ideas that have come up, not yet specified. When one is picked up, its requirements move into
the relevant spec with status `[planned]`.

- **Relay to tablet.** The phone re-broadcasts heart rate (and possibly bike data) as a standard
  BLE Heart Rate / FTMS peripheral, so a tablet such as the Galaxy Tab S7 FE can show it. The user has deferred this.
- **Ride history.** Save each ride's summary, plus per-second samples, on the phone. Show a list and charts.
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
