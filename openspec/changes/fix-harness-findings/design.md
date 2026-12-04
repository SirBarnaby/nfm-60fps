## Context

Each fault was found by the harness (seam probe, sound render) on recorded races; each fix is proved with the same harness on the same race, then with the gates.

## Decisions

### Snow thump: squarely and hard, once while ploughing on

- "Hit hard" is the speed squarely into the snow: for a bank the speed along its outward normal, for a drift the speed across its length (`SnowBed.into`). A car racing along a bank or along a drift only grazes it. The line is 150 units a tick (about half a fast car's top speed); a fast car at a slant still thumps.
- A car thumps at most once in 19 ticks (a second): one hit is one thump, though it breaks bank piece after piece.
- The thumps keep their gains. In the owner's snow race: 626 thumps to 106; the busiest 10 s from 122 to 16.
- The extras run on real ticks only (`FeatureBridge.afterTick`), so the per-car tick of the last thump is no race state.

### Sound beds and tyres

Measured on stage 1 and stage 10 in rain and the owner's race in snow, with each layer muted in turn (a debug build's mute list). Levels are cut so the weather is heard under the cars, not over them; the result is checked with the same renders (`test\sound.py`: loudness, time near full scale).

### Landings

Damage and heat's landing thud plays at half (`THUD_LEVEL` 0.5), and a car's thud within 6 ticks of another car's is halved again: cars landing together are heard as one landing, not as three thuds added up. The scrape keeps its level.

### Wheels: whole turns counted beside the race

The game keeps a wheel's roll within plus or minus 45 degrees, so the drawn blend the short way round ran backwards whenever the roll wrapped, and the hub (a hexagon, the same only every 60 degrees) jumped back 15 degrees. The drawn roll now counts the whole turns of 45 (`GameSparker.prevWheelTurns`), worked out only on real ticks and carried over the run-ahead swap (`renderAheadScene`). Recording and placing use the same roll, so the faces kept for the tick match their placed angles exactly. A picture of a whole tick keeps the game's own roll.

### Shadows in snow

A car's shadow on a road is the road's colour at two thirds (`Plane.s`). The road's top in snow or rain is drawn under the weather's cover (`FeatureBridge.coverRoads` and its colour), so the shadow now takes the same cover first.

### PhysX debris: each face by its own side

The face table (`FACES`, corners numbered x in bit 2, y in bit 1, z in bit 0) and the table of outward sides (`OUT`) disagreed on x and z, so four of the six faces were culled and lit by another face's side. With the sides put right, the faces are still picked once a tick, so each face turned to the eye at either end of the tick is drawn, those turned away the most first: a face turning away stays until the tick ends, behind the faces turned to the eye. Measured by painting the kept scene in its drawn order against each piece's outline (the hull of its corners), because counting polygons hides a face drawn behind others.

Left as it is: a piece's corners still move in straight lines through a tick, so a tumbling piece's path bends at each tick. Turning it smoothly between the ticks needs a point kind that turns about the piece's middle, placed both by `RetainedScene` and by the card's vertex shader (`ProjectedScene`), proved with `-Dnfm.projectiontest`.

### Camera: the TV and orbit views

These views turn and tilt in whole degrees, often only every second or third tick. Their frames are drawn halfway between each tick's angles and the tick before's (`GameSparker.prevTilt`, added to the camera's fractions, so the processor and the card place it alike). A step every second tick becomes even; a step every third tick judders less. The chase view is left as the game draws it (its smoothing is the player's setting): the owner chose to keep its stop for a tick after a crash.

## Speed and drawing

No new kind of drawing. The thump check is a few multiplies per broken drift or bank piece; the wheels and the camera add a few sums a frame; a PhysX piece draws up to two faces more in a tick in which it turns, and only while it tumbles. The card draws everything as before (no new shader work).

## Races stay identical

Nothing here is race state or reads the race's random stream: `test\verify-races.ps1`, rollback 50 and the golden frames show it.
