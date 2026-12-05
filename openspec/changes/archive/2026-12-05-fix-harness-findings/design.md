## Context

Each fault was found by the harness (seam probe, sound render) on recorded races; each fix is proved with the same harness on the same race, then with the gates.

## Decisions

### Snow thump: squarely and hard, once while ploughing on

- "Hit hard" is the speed squarely into the snow: for a bank the speed along its outward normal, for a drift the speed across its length (`SnowBed.into`). A car racing along a bank or along a drift only grazes it. The line is 150 units a tick (about half a fast car's top speed); a fast car at a slant still thumps.
- A car thumps at most once in 19 ticks (a second): one hit is one thump, though it breaks bank piece after piece.
- The thumps keep their gains. In the owner's snow race: 626 thumps to 106; the busiest 10 s from 122 to 16.
- The extras run on real ticks only (`FeatureBridge.afterTick`), so the per-car tick of the last thump is no race state.

### Sound beds and tyres

Measured on stage 1 and stage 10 in rain and the owner's race in snow, with each layer muted in turn (a debug build's mute list). Levels are cut so the weather is heard under the cars, not over them; the result is checked with the same renders (`test\sound.py`: loudness, time near full scale). The squall checks keep their old rises, measured on each bed before its level in the mix, and also check that the squall is heard in the mix.

### Landings

Damage and heat's landing thud plays at half (`THUD_LEVEL` 0.5), and a car's thud within 6 ticks of another car's is halved again: cars landing together are heard as one landing, not as three thuds added up. The scrape keeps its level.

### Wheels: whole turns counted beside the race

The game keeps a wheel's roll within plus or minus 45 degrees, so the drawn blend the short way round ran backwards whenever the roll wrapped, and the hub (a hexagon, the same only every 60 degrees) jumped back 15 degrees. The drawn roll now counts the whole turns of 45 (`GameSparker.prevWheelTurns`), worked out only on real ticks and carried over the run-ahead swap (`renderAheadScene`). Recording and placing use the same roll, so the faces kept for the tick match their placed angles exactly. A picture of a whole tick keeps the game's own roll.

### Lamps in the rain and snow: as the car draws them

The fall is lit only by lamps the car shows lit: a broken headlight or tail light lights nothing (`RealismFeature.lampsWork`), and the tail lights light it red while braking only when the car's brake lamps are drawn lit (`RealismFeature.brakeLampsLit`). By day only Damage and heat draws brake lamps, so with it off a braking car lights no rain red by day; at night the tail lights light it as before.

### Shadows in snow

A car's shadow on a road is the road's colour at two thirds (`Plane.s`). The road's top in snow or rain is drawn under the weather's cover (`FeatureBridge.coverRoads` and its colour), so the shadow now takes the same cover first.

### PhysX debris: each face by its own side

The face table (`FACES`, corners numbered x in bit 2, y in bit 1, z in bit 0) and the table of outward sides (`OUT`) disagreed on x and z, so four of the six faces were culled and lit by another face's side. With the sides put right, the faces are still picked once a tick, so each face turned to the eye at either end of the tick is drawn, those turned away the most first: a face turning away stays until the tick ends, behind the faces turned to the eye. Measured by painting the kept scene in its drawn order against each piece's outline (the hull of its corners), because counting polygons hides a face drawn behind others.

### PhysX debris: turning between the ticks

Between the ticks each corner used to move in a straight line from one tick's pose to the next (`Canvas.moving`), so a tumbling piece shrank halfway through a tick (by 1 - cos of half its turn) and each corner's path bent at every tick by about the piece's turn in a tick. A face is now handed over turning (`Canvas.turning`): its corners after the tick, the piece's middle and how far that moves in a tick, and the turn from the tick before's pose to this one's (the short way round; PhysX turns a piece at most 1.5 radians a tick). The kept scene keeps the middle as a moving point and each corner as a new kind of point, `RetainedScene.TURNING` (kind 9): moved with the middle and turned about it by the frame's share of the turn (Rodrigues' turn, `RetainedScene.turnedBy`). The card's vertex shader places kind 9 with the same arithmetic, reading the middle's point; software draws it through `Precise.featureTurning`. At a whole tick the turn is skipped, so the corner is placed exactly as before and whole-tick pictures do not change. With run-ahead the corners are given at the tick before's pose and turned on towards this one, as the moving points were.

Measured: in PhysxCheck's thrown piece, a corner's path about the middle bends at a tick by a median of 0 degrees (straight across: 22), and every corner turned back a tick lands within 0.0001 of the piece's pose then. On the seam probe, the stage 1 crash's debris no longer shrinks mid-tick (polygons shrinking more than 3%: 6 to 0, smallest mid-tick size 0.93 to 0.99). The probe's direction change at the seams (turn p95) stays as it was there and in the owner's snow race: it is the camera's own motion, which the ground and the stage's models show just the same (stage 1: 172 and 177 degrees against PhysX's 166).

### Camera: the TV and orbit views

These views turn and tilt in whole degrees, often only every second or third tick. Their frames are drawn halfway between each tick's angles and the tick before's (`GameSparker.prevTilt`, added to the camera's fractions, so the processor and the card place it alike). A step every second tick becomes even; a step every third tick judders less. A frame drawn at the tick itself (one that came late, on the game thread) takes the camera's tilt at the tick, as a kept scene places the tick's end, so the view does not jump there and back. The easing is kept for each player in the race; the split screen has a view and a camera for two players, and a player it has none for is drawn as the game has it, never eased from another player's camera. The chase view is left as the game draws it (its smoothing is the player's setting): the owner chose to keep its stop for a tick after a crash.

### The card: the HUD's size in split screen

The split HUD sets the menus' picture's size (`GameFacts.screenWidth/screenHeight`) to each pane's while it draws that pane's HUD, on the game thread. A frame placed at that moment (the presenter, or a paint from the event thread) read that size and laid the whole HUD into one pane's shape: both HUDs at half height. The window now places the HUD by a size of its own that only fitting the picture sets, under the lock the frames are placed with (`GameSparker.canvasWidthNow/canvasHeightNow`).

### The card: polygons near the camera

The card cuts a kept scene's polygons into triangles once a tick, where their corners are when the scene is recorded, and places those triangles for every frame of the tick (and, until the next scene is ready, for the next tick's first frames). A flat polygon seen from in front stays as cut while it moves, because a perspective keeps straight lines straight. But the game holds a corner nearer than the closest depth it projects at (`cz`, 50) at that depth (`Utility.xs/ys`), which is no perspective: a polygon with such a corner (the ground under the camera, a wall passing it) can fold between the ticks, and its triangles then fill a wedge beside it that the game's even-odd fill leaves out. That is the PC's ground shaded differently near the camera (5 of 495 comparisons, 0.24-1.97%, also without PhysX or snow); a software copy of the card showed the same wedges in split screen (0.25-0.45%).

- The scene's probe now places every point at both ends of the tick's frames in one pass each, as realizing the scene does (about 0.2 ms a pane, on the card's own thread, once a tick), keeping where the scene was cut too. For each point it gives the clearance: how far in front of that depth it stays at the cut, at both ends and a tick past the far end (frames placed for the next tick before its scene is ready).
- A polygon with a corner whose clearance is below 25 is filled with the stencil from its corners in every frame, exact wherever they go (`SceneGeometry.nearCamera`). Checking its cut at both ends is not enough: a corner held at that depth does not go the straight way between them, so a polygon whose cut holds at both ends can fold between them (the blind review of c3b8072; BandCheck near draws a moment between the ends too). Between the probe's moments a corner came up to 4 nearer than at them in the split-screen and one-player autotests, so 25 leaves room to spare; about 6 polygons of 2600-2900 in a scene are near.
- Every other polygon is cut as before, so the draws and the stencil passes are as before away from the camera.

## Speed and drawing

One new kind of point, for PhysX debris only. The thump check is a few multiplies per broken drift or bank piece; the wheels and the camera add a few sums a frame; a PhysX piece draws up to two faces more in a tick in which it turns, and only while it tumbles; each of its faces keeps one point more (its middle), and the card works out a sine and a cosine for each of its corners in a frame. Everything else is placed as before. The card's scene thread places a scene's points twice more a tick (both ends of its frames) to find the polygons near the camera, and each of those (about 6 a scene) costs a stencil pass in every frame. `-Dnfm.projectiontest=40` (one player and split screen) proves the card and the processor still place the scene alike.

## Races stay identical

Nothing here is race state or reads the race's random stream: `test\verify-races.ps1`, rollback 50 and the golden frames show it.
