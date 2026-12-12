# Concept B in the game: calibrate checks on the concept's own numbers, and give a mould's walls a width

*12 Dec 2026, from building the snow the owner picked from three Blender concepts ("Approach B looks great. It is chunky ... Implement it in full.").*

## The lessons

- **Take a picked concept's numbers from the script that made it, not from memory.** The first draft of the checks asked every drift's crest to stand 40 to 66 units up. Concept B's own generator (`h = 0.36 + 0.75 * prof * clip(crest, 0.1, 1.2) + 0.12 * fbm`, in metres) has crests from about 0.45 m where a ridge dies away to 1.1 m at its tallest, so its crests run from about 26 to 67 units. The check now asks what the concept does: the tallest at least 50, none over 66, each changing by a third along its ridge. Its colours, measured the same way (how much bluer than red, how bright: 23 and 228 at the middle, 46 and 248 at the 90th and 99th in a hundred), match the game's hidden pictures of stage 1 within a few points; a check canvas's own stage is greyer, so colours are compared on pictures, not on the canvas.
- **A press that is all or nothing per cell leaves steps.** The car's body pressed every corner inside its profile down to its underside and left the next corner at the bed: a 40-unit wall across one 6-unit cell, so a trench running across the cells' diagonal showed as a staircase of 6-unit teeth. Giving the wall a width (`SnowPress.wall`: 2.5 units up a unit across, at least 2.5 cells) lets each row of corners take a height between floor and top, and the drawn triangles then run smooth whatever way the car goes. Berms start past the wall, not at a fixed number of cells.
- **A cap shared by two values loses their order.** In the deep bed every wheel heap reached the cap, so the heap outside a slide and the one inside stood equal (7.9 and 6.3 after the cap clipped both). A straight run's heap now holds at most 0.6 of the cap, and only a slide's outside reaches the whole of it.
- **A check that sets the eye far from the car sees the car's own spray behind the eye.** "Nothing falls at the eye" counted the powder the car's wheels threw in the deeper snow, 6600 units behind an eye the check put far off. What falls and what a car throws are checked apart: the check clears the car's puffs each tick.
- **A drift check car with no body cuts nothing at its middle.** Measure a cut where the wheels went (the deepest cut across the car's way), or give the check car a body.

## Where it lives

`SnowField` (drifts, lee of the roads, `highest`), `SnowRoads.drawBank` (windrows), `SnowPress.plough` and `wall` (the mould), `SnowPress.quality` (the deformation quality setting `snowdeform`), `SnowBed.spindrift` (shards), `Fall.streak` (triangle flakes). The checks are in `WeatherCheck`: `sculptedDrifts`, `acrossARoad`, `carMould`, `deformQualities` and the shard check in `windCarriesTheSnow`.

## Still open

Near the eye concept B's facets are about 40 units apart and the game's 60 by 90; smaller ones would take 1.5 to 4 times the facets a frame, so they wait for the owner's word on speed.
