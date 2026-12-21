# Look

Ride's visual theme: palette, shapes and recurring motifs. The reference is a three-screen mockup (ride screen,
Devices tab, Calendar tab) the rider supplied on 2026-12-20: a dark forest-green theme under a misty mountain
and pine-forest skyline. The app should look fairly close to it, but not pixel for pixel. The mockup's bottom
icon bar and Settings screen are not adopted (see LOOK-9).

## Theme

- **LOOK-1** `[impl, unverified]` The app **must** always use its own dark theme. It **must not** follow the system
  light/dark setting, and **must not** use dynamic (wallpaper-based) colour.
- **LOOK-2** `[impl, unverified]` The status and navigation bars **must** have light icons on a transparent background,
  whatever the system setting.

## Palette

- **LOOK-3** `[impl, unverified]` The palette is a small set of named roles. Screens **should** take colours from these
  roles, through the theme, rather than writing their own:

  | Role | Colour | Used for |
  |---|---|---|
  | Background | `#0B1B18` | Screen background: a deep green-black |
  | Card | `#172722` | Cards, list rows, chart panels |
  | Card edge | `#24352F` | The 1 dp border round cards and chart panels |
  | Raised | `#2A3833` | Things that sit on a card or above the screen: dialogs, the ride's "Next" strip, stat tiles |
  | Line | `#38453D` | Dividers, the line under the tab bar |
  | Outline | `#7F9488` | Borders of outlined buttons and the Devices toggle |
  | Accent | `#679A36` | Filled buttons, text buttons, calendar ride days and today's ring (HIST-12) |
  | Accent bright | `#9DDF4E` | The selected tab's indicator |
  | Tonal | `#41612A` | Tonal buttons ("Pause", "Scan"), the selected half of a toggle, highlighted cards |
  | On accent | `#FFFFFF` | Text and icons on Accent and Tonal |
  | Text | `#F3F5F1` | Titles, headings and body text |
  | Muted text | `#B5C0B8` | Secondary text: subtitles, labels, hints, empty states |
  | Error | `#FF5252` | Error messages |

- **LOOK-4** `[impl, unverified]` Green is the accent colour for interactive elements. State colours stay distinct from it:
  device status (BIKE-15) and how close a live value is to its target (RIDE-9) use bright green `#8AD341`
  for good, amber `#FFC107` for close and red `#FF5252` for off.
- **LOOK-5** `[impl, unverified]` Chart colours, used only in charts and in the readouts that name a series:

  | Series | Colour |
  |---|---|
  | Power | `#FA7A1E` orange |
  | Cadence | `#7CD756` green |
  | Resistance | `#8660CF` purple |
  | Heart rate | `#7CB742` green, as a line over a green area that fades toward the bottom |
  | Terrain ridge | `#86C340` grass green |
  | Terrain ground | `#3A4530` at the ridge to `#1E271C` at the bottom: dark olive |
  | Terrain sky | a faint green wash at the top of the panel |

  Cadence and heart rate are both green; they are on separate charts (RIDE-18). There is no light variant.
- **LOOK-6** `[impl, unverified]` Contrast: Text and Muted text **must** have a contrast ratio of at least 4.5:1 on
  Background, Card and Raised. Accent and every chart series colour **must** have at least 3:1 on Card, and
  On accent at least 3:1 on Accent and Tonal.

- **LOOK-14** `[impl, unverified]` Zone colours, used for zone targets (RIDE-21), the time-in-zone bar (RIDE-22), heart-rate
  chart bands (RIDE-24), zone bars on workout and plan rows (HOME-4, PLAN-12) and calendar rings (HIST-18).
  They run cool to warm with effort:

  | Zone | Colour |
  |---|---|
  | 1 · Very easy | `#8FA9B8` grey-blue |
  | 2 · Easy | `#5FB0A0` teal |
  | 3 · Steady | `#D9C84A` yellow |
  | 4 · Hard | `#F08A3C` orange |
  | 5 · Very hard | `#E8505B` red |

  Each **must** have at least 3:1 contrast on Card (LOOK-6). A **zone bar** is a thin rounded bar, as long as the row
  allows, split into one part per segment, its length proportional to the segment's duration, in the segment's zone
  colour (Line colour for a segment with no zone). Zone colours sit beside the state colours of LOOK-4 but don't
  replace them: an arrow's green/amber/red still says how close the rider is to target.
- **LOOK-15** `[impl, unverified]` Plan day marks (PLAN-11): done is a filled Accent circle with a check; today an Accent
  bright ring; upcoming an Outline ring; missed a Muted text cross; rest a small Line dot.

## Motifs

- **LOOK-7** `[impl, unverified]` Buttons are pill-shaped (fully rounded ends). There are four kinds, in order of emphasis:
  - **primary**: filled Accent with On accent text (e.g. "Ride", "Reconnect", "Make a plan for me")
  - **tonal**: filled Tonal with On accent text, for frequent secondary actions (e.g. "Pause", "Scan")
  - **secondary**: outlined in Outline, with Text-coloured text (e.g. "Start from scratch", "Stop", "New workout format")
  - **tertiary**: Accent text with no fill or border (e.g. "Edit", "Forget bike",
    the calendar's month arrows)

  Dialog buttons stay in Text colour (they sit on Raised, where the semibold weight keeps them readable).
- **LOOK-8** `[impl, unverified]` Cards are filled Card colour with 16 dp rounded corners and a 1 dp Card edge border,
  and no shadow. Chart panels and the ride's "Next" strip are the same, with 12 dp corners.
  Cards sit directly on the background with 12 dp or more between them.
- **LOOK-9** `[impl, unverified]` The tab bar (HOME-2) sits over the forest header (LOOK-11). Tab labels are Text colour;
  the selected tab has an Accent bright underline. A thin Line divider runs under the bar. There is no
  bottom navigation bar and no Settings screen.
- **LOOK-10** `[impl, unverified]` Section headings (e.g. "Saved plans", "Nearby devices") are Text colour in the same title
  type as card titles, directly on the background rather than in a card.
- **LOOK-11** `[impl, unverified]` **Forest header.** The top of each screen, behind the status bar, shows a skyline:
  a dark misty green sky over layered mountain ridges, lighter and hazier with distance, with a pine-tree line
  in front, fading into the background at its bottom edge. It's behind the tab bar on the tab pages, behind
  the top app bar on the editor and ride-detail screens, and behind the top of the ride screen. It's drawn
  in code (no image files) and is the same every time it's drawn.
- **LOOK-12** `[impl, unverified]` The Devices toggle (BIKE-14) shows an icon before each label: a bicycle for Bike and
  an outlined heart for Heart rate. The connection card has a Bluetooth icon beside its status line.
- **LOOK-13** `[impl, unverified]` **Launcher icon.** The app icon is an adaptive icon in the same style: the white
  bicycle riding a grass-green ridge, over a miniature of the forest header (misty green sky, layered ridges,
  pine line, dark ground). The themed (monochrome) icon is the bicycle alone.
