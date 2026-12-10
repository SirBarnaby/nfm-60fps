# Design

## Lighter weather

Named constants in one place each: `Fall.DROP_COVER`/`FLAKE_COVER` (the fall's cover), `Fall.LIT_*`
(lit drops), `RainLight.HAZE`/`HALO_COVER`, `NightLights.COVER`, `Air.RAIN_FADE`/`SNOW_FADE`,
`Lens.RAIN_*` rates. Nothing new is drawn: the same polygons cover less, so the frame costs the same
or less. The checks measure each against the values of 2026-12-10.

## Screen streaks

`Lens`: a running drop catches on the glass (its own random stream, so where drops land is unchanged)
and creeps at 0.3 of its pace for 2 to 7 ticks; the streak is drawn as a film in the drop's colour
mixed to the rim's at 0.16 cover, and a bead at every other place. At most 7 + 1 places: 16 corners,
the canvas's most.

## Deeper snow

`SnowBed.THIN` 14, `DEEPENS` 10, `WeatherFeature.SNOW_START` 0.5, `SnowField.LEVEL_UP` 0.9, `LOWEST`
0.6: the top on the whole 17 units at the start, 21.6 at the cap, crests 24. Berms `BERM_HIGH` 1.6,
`BERM_MOST` 22 so the trench does not tower.

## Keeping up between ticks

See `docs\solutions\keeping-up-between-ticks.md`. Wheel heads: `Snow.HEADS` = 16 bodies + 64 wheels.
`Ahead.stretch`/`still` wrap every draw of a piece; heads draw through `Canvas.moving` per corner, which
the card already places (trails use it). `MarkRing.drawLive`. `Strewn` flying pieces through
`Canvas.turning`.

## Berms crossed

`Snow.throughBerms` per car on the ground, per tick: the ring's wide pieces near the car (a distance
reject first), the car's middle beside the piece and off its middle by more than half its half-width,
its body over the berm's reach: that side's bit in `rutFlat`; `channel` leaves that side's blocks out.
8,192 pieces × cars, the same loop as `inChannel`.

## Races stay the original

All of it is in the looks: `verify-races` 20 matched, rollback 50 and looks runs matched in the cloud.
Speed: nothing new is drawn but the heads (80 small pieces) and a live skidmark piece per sliding wheel;
the PC performance run (the owner asked for one this round) measures it.
