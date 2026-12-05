# Design

## Context

See proposal.md for why. The weather is an extra: it reads the race's copy (`RaceView`) once a tick and draws into the kept scene, which the graphics card places for every frame. The game has no depth buffer: it sorts its objects by distance and draws the farthest first, flat road pieces and everything an extra queues with `DrawQueue.ground` first of all; `DrawQueue.at`, `near` and `within` put an extra's polygons among the objects or inside a car's own polygons by distance. The snow (`Snow`, `SnowField`, `SnowRoads`, `SnowBed`) draws its bed, roads and trenches on the ground layer, so a car is always drawn over them. `RainLight` turns each car's lamps into lit regions; `Fall` draws the drops in them, from a denser pattern of its own. The kept scene (`RetainedScene`) knows, for every corner it places, its depth from the camera (`placedZ`); the harness's seam probe already writes the scene lists with every polygon tagged by what drew it (`SceneRecorder.tagging`, `test/seams.py`).

## Goals / Non-Goals

**Goals:**
- The four asks, each with a check that measures it, and pictures of each for the owner.
- The snow as near 1:1 with the first picture as the game's renderer can draw, judged by setting the game's frame beside the picture at the same moment.

**Non-Goals:**
- A depth buffer for the whole game (it would change how every frame of the original is drawn; the order bugs are fixed where they are).
- Snow that changes how the cars drive (the snow stays a look).
- A haze or cone of light in the air at night (not asked for).

## Decisions

- **Faint by day.** By day a braking car's tail lights light at most a quarter as many of the light's own drops as at night (each drop of that pattern has a fixed share; only the lowest quarter are shown by day), each at most 40% as bright, and lit flakes grow less. Alternative: no light at all by day; rejected, the owner asked for fainter, not none.
- **A longer beam that fades.** The beam reaches 2,700 units (1,300 before). Its light is full near the lamps and falls off smoothly towards its end (a smooth step over its last 70%) and its edges (the square of what is left across it). The lit pattern's drops are shown by their own fixed share against the light there, so how many are lit fades with the light, and a lit drop's colour moves towards the lamp's in step with its light, from none (no floor). A beam is looked at as three boxes along its length, as the pattern is narrower than the beam is long; a drop where two boxes meet is shown once. Alternative: a wider pattern; rejected, more drops placed every tick by day and night for the far end of the beam, where few are shown.
- **Drifts, not a mosaic.** The bed's corner heights come from smooth noise stretched along the wind (long drifts), not a random height each; the facets are lit by their slope from one side, in the picture's colours (lit tops near white, level snow pale blue, the far sides of the drifts the picture's blue). Alternative: keep random heights and soften the colours; rejected, it stays a mosaic.
- **Trenches as in the picture.** Each channel piece's berm is a chain of blocks that meet with no gap; a block's inner wall runs in one tall face (split in a few facets) from the trench floor up to its white top, in the picture's blues, its top falls a little outwards, and the steps between blocks face back along the trench. The berms stand higher than before, as tall as the picture shows them against the car. The tyres' ruts are V-shaped grooves in the floor. Alternative: a heightfield carved by the cars; rejected, a field fine enough for steep walls would cost thousands of polygons a frame, and the picture's look is chunky facets.
- **Cars in the snow.** The newest pieces of each car's channel near it are queued with `DrawQueue.near` instead of the ground layer, so the berms beside and behind a car are drawn among its own polygons by distance: over its lower body and wheels where they are nearer, under it where the car is. Farther pieces stay on the ground layer.
- **The draw-order check.** `-Dnfm.motiontest.order=<first>-<last>` writes, after each race tick in the range, the kept scene realized halfway through the tick with every corner's depth (`order-<tick>.bin`). `test/order.py` fills every polygon into a picture (half size) twice: in the game's order, and keeping the nearest at each pixel (depths between corners interpolated as the picture's perspective does, 1/depth across the screen). Where the two differ by more than a small tolerance it records the pair (what was drawn over what, by the polygons' tags) and whether one is wholly in front of the other over the place they share, or they cross; it lists the pairs by pixels and draws them over the frame. Alternative: a frame debugger's depth buffer (RenderDoc); the game hands the card polygons already in order with no depth, so there is none to read.
- **Weather in the stage select.** `GameUi.stageselect` draws a line under the stage's name, "▲ Weather: Snow ▼" in the stage select's own font and colours, and up and down (keys, a pad's d-pad and stick, the arrows clicked) step the Weather setting through Dry, Rain, Rain and fog and Snow, with the menu's tick sound. It is `FeatureSettings` "weather", saved as any setting, so the settings screen shows the same and the race starts in it. The help line names the keys.
- **Speed (250+ fps at 1080p).** Everything new in a race is drawn once a tick into the kept scene and placed by the graphics card for every frame (`ProjectedScene`), so a frame costs no more CPU than before. The snow's polygons stay within the counts of before (the field's facets are as many; berms join instead of gapping). Speed is not measured on the PC this round (the owner, 2026-12-04: "Dont test speed atm. Just test functionality."); it stays owed.
- **Races identical.** The weather and the probe only read the race; the order fixes change only drawing; the stage select changes a look setting. `test/verify-races.ps1` matches the 20 recorded races tick for tick, rollback 50 too.

## Risks / Trade-offs

- [Order fixes change golden frames] → only where the check shows a real wrong order; every changed frame is looked at before the golden frames are redone (invariant 2).
- [Berms queued among a car's polygons can cover a car where its body is nearer] → only the berms beside and behind it are queued that way; the check's "car sits in the snow" scenario and the draw-order check look for it.
- [The picture is a painting and not every part of it can be had with the game's renderer] → the game's frame is set beside the picture and every difference left is listed in the report.
