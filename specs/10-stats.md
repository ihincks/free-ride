# Stats

A cumulative summary of saved rides (HIST-1) over a span of time. Everything here is worked out from the
ride index (`history.json`, HIST-3) and the plan records (PLAN-5); the per-second sample files aren't read.

## Span

- **STAT-1** `[impl, unverified]` The Stats tab (HOME-2) has a five-way toggle at the top, like the Calendar's (HIST-16):
  **Week**, **Month**, **3 months**, **Year** and **All**. It opens on Month, and remembers the choice while the
  app is running. Under it, except for All, a header names the span, with buttons to move to the previous and
  next span; the next button is disabled on the span containing today. Moving to another span type starts again
  from the span containing today.
  - Week: Monday to Sunday, as the calendar (HIST-12), named like "14–20 Dec 2026".
  - Month: a calendar month, named like "December 2026".
  - 3 months: a calendar month and the two before it, named like "Oct–Dec 2026" or "Nov 2026–Jan 2027". The
    buttons move three months at a time, so the current span ends with this month.
  - Year: a calendar year, named like "2026".
  - All: every saved ride, named "All time".

  A ride belongs to the span containing its start time, in the phone's time zone.

## Values

- **STAT-2** `[impl, unverified]` **Totals**, as stat tiles: number of rides; days ridden (distinct dates with a ride);
  total ridden time; total calories; total work in kJ (each ride's average power × ridden time); and the
  longest ride's ridden time. Totals of time read like "12 h 34 m", or "34 m" under an hour.
- **STAT-3** `[impl, unverified]` **Averages**, as stat tiles: average power, cadence and heart rate, each the rides'
  averages weighted by their ridden time; and the highest max power and highest max heart rate of any ride.
- **STAT-4** `[impl, unverified]` **Time in zones**: the sum of the rides' time in each zone (HIST-15), as a split bar in
  the zone colours (LOOK-14), with each zone's time and share of the total under it.
  Hidden if no ride in the span has zone times.
- **STAT-5** `[impl, unverified]` **Activity chart**: ridden time as bars, one per day for Week and Month, one per week
  (starting Monday) for 3 months and Year, and one per month for All (from the first ride's month to this
  month). Empty buckets are drawn as gaps on the axis, so the chart shows rest as well as riding. The tallest
  bar is labelled with its time, and the first and last buckets' dates are shown under the axis.
- **STAT-6** `[impl, unverified]` **Plan days**: of the scheduled plan days (PLAN-5) dated in the span, from every plan
  started, how many are done, as "7 of 9 plan days done". Only days before today count, plus today's and
  future days that are done (riding ahead, HIST-19). Hidden if there are none.
- **STAT-7** `[impl, unverified]` A span with no rides says so in place of the values, keeping the toggle and header.
  STAT-6 is still shown if it applies.
- **STAT-8** `[impl, unverified]` A total or average uses only the rides that have that value. When some rides in the
  span lack it, its tile says which share it's from, like "from 8 of 10 rides". A value no ride has is
  shown as "–".

## Open questions

None.
