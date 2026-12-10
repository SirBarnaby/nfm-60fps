# Design

## Races stay the original's

Everything here but the craters is a look: drawn from the race's copy after real ticks, from its own random streams,
never written back. The craters are part of the race only in races with the powerups' rules of 2026-12-02 and later
(`Features.CRATERS`); the 20 recorded races dig none, so `verify-races` and its golden frames stay the same. The
crater's shape stays one closed formula of the race's own numbers (`StrictMath`, integer hashes, no `Math.sin`), saved
and restored with the race (`Craters.sync`), so run-ahead and rollback keep it.

## The fog bug

`GameUi.weatherPick` returns whether the weather changed; the stage select then goes to `STAGESELECTTRIGGER` (or
`LOADSTAGE` for a custom stage), which reads the stage file again with the new weather. `FeatureBridge.airWeather`
records the weather a stage was read in, and the weather pick test fails when it is not the weather picked.

## Rain in the lights

`RainLight.drawHaze`, one item per car after the car: per lit headlight six sheets along the beam (one level, one turned
to the eye), dithered at 16% of a pixel at the lamp, fading as the beam's light does (`fade`); per lit tail light two
hexagonal halos turned to the eye. `Fall`: a lit streak 1.3 times as wide (was 2), tapering to 0.7 at its tail, and
tinted by a glint of its own (0.45 to 1, from its size).

## Smoke

A field of swirl (curl of three sine potentials, moving with time) and buoyancy drives the smoke puffs of
`Particles` that are marked as swirling; an explosion emits its column over its first seconds from an emitter, not all
at once. Puffs are smaller (radius 18 to 60) and many more (about 2,000 for a stick, pool 4,800). The lasting wall
keeps its place and size by pulling each of its puffs back to its home in the cloud as the swirl stirs it.

## Craters

`Craters.dip(r, s, angle)` scales the radius by a chunky outline (a crater's own 9 to 11 lobes, piecewise linear,
±16%) and terraces its bowl; `ground` sums the bowls of craters that overlap (compounding) up to 1.8 times a stick's
depth. `Explosions.bowl` draws the facets from the same formula, with rubble blocks on the lip; a pool of water (rain)
or a floor of snow (snow) rises in the bowl over the race.

## Speed

Speed tests are held by the owner (2026-12-04: "Dont test speed atm. Just test functionality."). The new polygons
are few against a race's (24 haze sheets a car at night, a few thousand smoke puffs at most), all go through the kept
scene, so the graphics card draws them.
