# Fixing faults between ticks: keep the game's ticks, fix what lies between

*4 Dec 2026, from fixing what the seam probe and the sound render found that day ("Fix current issues in NFM:LIT", the owner). How the faults were found is in `finding-faults-between-ticks.md`.*

## The lesson

A picture of a whole tick is the game's own and must stay so; a fault between ticks is fixed in drawing-only state that lives beside the race, rolls on with the real ticks, and is put back when a tick is drawn ahead. And before trusting a fix, measure what the player sees, not what was drawn.

## Measure what is seen

- **Counting polygons can miss the fault.** The PhysX debris "flipped" at every tick. The seam probe's pops and turns hardly moved when the faces were picked at both ends of the tick, because a face hidden behind others still counts as a pop. What showed the real fault was painting the kept scene in its drawn order and comparing each piece with its true outline (the hull of its corners): pixels where a face turned away lies on top, and pixels of the outline nothing covers. 20 to 38% of every piece's outline was wrong, at the end of the tick as much as at its start.
- **So the cause was not between the ticks at all.** The box's table of faces and its table of outward sides were written separately, and the x and z sides were swapped: four of the six faces were shown or hidden by another face's side. Three faces a piece is the right count either way, so the existing check passed. `PhysxCheck` now looks at a piece from pairs of opposite eyes along ways in the piece's own frame and checks each drawn face's winding against its eye.
- **Then the remaining seam.** Faces are picked once a tick; drawing every face turned to the eye at either end, those turned away first, took the owner's snow lumps from 3.6% wrong (9.3% at a tick's start) to 0.36%.
- **Turning things turn between the ticks too.** A corner moved straight from one tick's pose to the next cuts across its arc: the piece shrinks halfway through the tick and the corner's path bends at every tick by the piece's turn. The kept scene now has a point that turns about a moving middle (`RetainedScene.TURNING`, the card's kind 9); at a whole tick the turn is skipped, so whole-tick pictures stay bit for bit the same.
- **Take the camera out before judging a seam.** The probe measures motion on screen, so a camera that stops or swings at a tick bends every path there. Compare a group with the ground and the stage's models in the same ticks (stage 1: PhysX 166, ground 172, models 177 degrees p95): the same number means the camera. Then measure the thing's own motion where it lives: PhysxCheck measures the corners' paths about the piece's middle, 22 degrees at a tick straight across, 0 going round.

## Drawing-only state that rolls on

- **Wheels.** The game keeps a wheel's roll within 45 degrees, so a blend the short way round runs backwards whenever the roll wraps, and the hub (a hexagon, the same only every 60 degrees) jumps back 15 degrees at each wrap. The drawn roll counts whole turns of 45 (`GameSparker.prevWheelTurns`), updated only on real ticks; a picture of a whole tick keeps the game's roll.
- **Recording and placing must agree exactly.** Faces and colours are kept once a tick and placed for every frame. A wheel recorded at one angle and placed 45 degrees on looks the same as a tyre but not as a hub: only the whole model's symmetry (here 180 degrees) counts.
- **Run-ahead swaps the poses.** `renderAheadScene` draws the tick ahead with the poses swapped, so any per-pose drawing state (the wheel turns, the camera tilt) is worked out for the swap and put back in `finally`.
- **Cameras that turn in whole degrees.** The TV and orbit views step their angles by a whole degree every second or third tick, which between the ticks shows as a judder at half or a third of the tick rate. Drawn halfway between each tick's angle and the one before, a step every other tick becomes even and a step every third tick judders 60% less. The chase view stays the game's own: its stop for a tick after a crash is the owner's choice (2026-12-04).

## Derived colours follow their surface

A car's shadow on a road is the road's colour at two thirds. In snow the road's top is drawn under the snow's cover, so the shadow must take the same cover, or it shows the tan road under the snow.

## Sound under the cars

- **Find the loud layer by muting one at a time.** A debug build's mute list and the same render each time named the rain bed (2.5 to 6 dB over all the cars together) and, in snow, the wind and the tyres.
- **Cars landing together are one landing.** Three thuds at full level summed to the race's loudest moment; a thud within 6 ticks of another's is now at half again.

## Checks under load

Two hidden looks runs at once on the 4-core cloud machine can mismatch one race on `race.hud.aflk` at tick 0 and change a few frames of three night and weather races, with the jar that made the frames. Run the looks gate alone before reading a mismatch as a fault.
