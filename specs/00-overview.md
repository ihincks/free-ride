# Overview

## Purpose

Ride is a personal indoor-cycling app for a Bowflex C6 stationary bike. It shows live
cadence, power, resistance and heart rate, and guides the rider through workout programs that
the rider can create, edit and save. It is installed by sideloading and is not published to any app store.

## Components

- **Phone app** (`app/`): connects over Bluetooth Low Energy to the bike and, optionally, to a
  heart-rate sensor. Runs programs and shows the ride.

The heart-rate sensor can be a chest strap or a watch sharing its heart rate, such as a Pixel Watch
with "Share heart rate" turned on. There is no watch app (see 03-heart-rate.md). Without a sensor,
the phone uses heart rate from the bike if the bike provides one (the C6 relays its bundled armband).

## Scope

In scope:
- Live display of cadence, power, resistance level, heart rate and calories.
- Programs made of timed segments with optional targets, which the rider follows by hand.
- Free ride, with no program.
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
- **Segment**: one timed block of a program, with optional targets.
- **Stale**: a reading too old to show (see BIKE-12 and HR-4).
