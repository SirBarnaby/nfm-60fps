## Why

The owner, 4 Dec 2026: "Fix current issues in NFM:LIT", the faults the new harness (the seam probe and the sound render's listener, `docs\solutions\finding-faults-between-ticks.md`) found that day. It adds one requirement the owner decided the same day ("Keep the game's own chase camera", `settings`); otherwise it makes the game meet existing requirements, "Heaps and drifts SHALL make a soft thump only when they are hit hard" and "Rain and snow SHALL change the looks and the sound only" (`weather`), "Big landings SHALL throw sparks ..., with a thud and a scrape" (`realism`), "No stuttering, ever" (`performance`) and "PhysX is only visual" (`physx`). Nothing is MODIFIED or REMOVED, and no feature the owner did not ask for is added. Races do not change (`test\verify-races.ps1`).

What the harness found, measured:

- **The snow thump never stops.** 626 thumps in the owner's 134 s snow race (122 in its busiest 10 s), because any car faster than 45 units a tick counted as hitting a drift or a bank hard, and every bank piece a car broke thumped again.
- **Rain and snow push the mix to the limiter.** The rain bed alone was 2.5 dB (stage 1) to 6 dB (stage 10) louder than all the cars together; rain made a race 6 to 8 LU louder. In snow the wind and the tyres each added about 5 points to the time the mix sits within 3 dB of full scale (7% dry, 16% in snow).
- **Landings are the loudest moment.** Damage and heat's thud and scrape for three cars landing together.
- **Car shadows in snow are tan**: drawn in the colour of the ground under the snow.
- **Wheels jump at the end of a tick.** Between ticks a wheel's roll is blended the short way round in 45 degrees, but the drawn angle at the tick is the game's own, which differs from the blend's end by 45 degrees whenever the roll wraps.
- **PhysX debris swaps faces in one frame and kinks its path at every tick.** Four of each piece's six faces were shown or hidden by another face's side (the x and z sides were swapped in the face table), and the faces were picked once a tick, at its end. Between the ticks each corner went straight from one tick's pose to the next, so a tumbling piece shrank halfway through a tick and its corners' paths bent at every tick.
- **The camera shakes at 9.5 Hz when slow (stage 10) and stops for a tick in a turn (stage 1).**

## What Changes

- A drift or a bank thumps only when a car runs squarely into it faster than 150 units a tick, and a car is heard thumping at most once a second while it ploughs on.
- The weather's sound beds and the tyres in rain and snow are quieter against the cars.
- Damage and heat's landing is quieter, and cars landing together are heard as one landing.
- Wheels roll on between the ticks instead of jumping back.
- A car's shadow on a road in snow or rain lies on what covers the road.
- A PhysX piece shows the faces turned to the eye, each judged by its own side, and no face comes or goes at a tick.
- Between the ticks a PhysX piece moves on and turns on about its middle, so its corners go round instead of straight across from one tick's pose to the next.
- The TV and orbit views turn evenly between the ticks; the chase view keeps the game's own stop after a crash (the owner's choice).

## Capabilities

### New Capabilities

### Modified Capabilities

- `settings`: ADDED "The chase view keeps the game's own stop after a crash" (Owner, 2026-12-04).

## Impact

- `features\weather` (Snow, SnowBed, SnowRoads, WeatherSounds, WeatherCheck), `audio\Sound3D` (tyre level), `features\realism` (landing sounds), the between-tick blending (`GameSparker`, `FramePose`), a new point kind for the kept scene that turns about a moving middle (`RetainedScene`, `Precise`, the card's `Shaders.PROJECTED_VS`, the extras' `Canvas`) and the PhysX debris drawing.
- Drawing and sound only: no race state, no gameplay. Classic sound hears none of it.
