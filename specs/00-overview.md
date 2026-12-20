# Overview

## Purpose

Ride is a personal indoor-cycling app for a Bowflex C6 stationary bike. It shows live
cadence, power, resistance and heart rate, and guides the rider through workouts and multi-week
training plans, made by the app or by the rider. It is installed by sideloading and is not published to any app store.

## Components

- **Phone app** (`app/`): connects over Bluetooth Low Energy to the bike and, optionally, to a
  heart-rate sensor. Runs programs and shows the ride.

The heart-rate sensor can be a chest strap or a watch sharing its heart rate, such as a Pixel Watch
with "Share heart rate" turned on. There is no watch app (see 03-heart-rate.md). Without a sensor,
the phone uses heart rate from the bike if the bike provides one (the C6 relays its bundled armband).

## Scope

In scope:
- Live display of cadence, power, resistance level, heart rate and calories.
- Workouts made of timed segments with effort-zone targets and optional resistance and cadence hints,
  which the rider follows by hand.
- Training plans: weeks of scheduled workouts that build up gradually, shown on the calendar.
- Free ride, with no workout.
- End-of-ride summary and charts.
- Ride history: past rides with their stats and charts, on the phone.

## Non-goals (for now)

- Controlling the bike's resistance. The stock C6 has a manual knob and no motor.
- App-store distribution, user accounts, cloud sync.
- Export (Strava, FIT files) or relaying data to other devices. See [backlog.md](backlog.md).

## Glossary

- **FTMS**: Bluetooth Fitness Machine Service (0x1826). Its Indoor Bike Data characteristic
  (0x2AD2) carries speed, cadence, resistance, power and more.
- **CPS / CSC**: Bluetooth Cycling Power (0x1818) and Cycling Speed & Cadence (0x1816) services.
- **Resistance level**: the C6 console's 0–100 knob position.
- **Workout**: a timed list of segments (called a *program* before 2026-12-20).
- **Segment**: one timed block of a workout, with optional targets.
- **Effort zone**: one of five heart-rate ranges, from a percentage of the rider's max heart rate (HR-9).
- **Training plan**: weeks of scheduled workouts (08-plans.md).
- **Free ride**: a ride with no workout.
- **Stale**: a reading too old to show (see BIKE-12 and HR-4).
