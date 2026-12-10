# Proposal

## Why

This adds three requirements, each in the owner's own words of 6 Dec 2026, so nothing of it waits: `picture` "Snow holes, then a depth test", and `weather` "Snow keeps each stage's own sky" and "Snow is deep across the whole map".

On 6 Dec 2026 the owner answered two questions. Asked "Fix the rest of the draw order, and how far?", the owner picked "Snow holes, then a depth test": the trenches become real holes in the snow, then the graphics card tests depth so that far things never cover near ones, with before/after pictures first. Asked "Should snow races take the first picture's sunset sky?", the owner picked "Keep each stage's own sky".

Then the owner wrote: "No more questions. 100% solo hands off. Do it all, and snow must have depth. As in the original screenshot, snow must have depth across all the map, not just a texture on the ground (which means original depth = 0 depth). All map must hav edepth, like forza horizon 3." The snow's bed of facets ended 3800 units from the eye, fading over its last 1500 into the flat ground, and past it the snow was the flat ground's colour: no depth.

In the game now, the draw-order check still lists 19,573 places over the 80 probed scenes where something is drawn over a thing in front of it (572,899 half-size pixels). About 61% of those pixels are the snow's trenches. Each trench is painted over the snow's surface, which is still drawn under it. The rest come from the game drawing each whole thing (a stage piece, a car, a puff of snow) from far to near by one distance each: a car behind a raised road is drawn over it, a far hill over a nearer one, and a puff through a road. The graphics card draws the scene flat in that order. It has a depth buffer, but uses it only for its stencil.

## What Changes

- **Real holes in the snow**: the snow's surface is cut away under every trench and wheel rut near the camera, so no snow lies under a trench drawn over it.
  - The trench is made seamless first. Its floor reaches under its walls, and a low backing under the floor fills any pixel gap.
  - An open end gets a wall of snow up to the surface: where a trench starts, stops, or turns into a flat trail farther out.
  - The trench reaches the car's nose, so a car never stands in uncut snow.
- **A depth test on the graphics card**: for every frame of a race, the card first works out the nearest surface at every pixel. It then draws everything in the game's order, but only where a thing is not behind that surface, by more than the draw-order check allows (1% and a unit).
  - Flat pictures with no depth (the sky, the ground's fill, the lens drops) are drawn as before.
  - Things the game lays on a surface (a car's shadow on the snow, a far trail, the road's ruts) are lifted onto it, so the test does not hide them.
- **Before/after first**: the same race moments are drawn by the card with and without the depth test, and shown to the owner side by side.
- **The draw-order check measures the card's picture**: what the player sees. It works out the card's depth test from each probed scene.
- **The sky**: snow races keep each stage's own sky. Only the snow is matched to the first picture.
- **Snow deep across the whole map**: the bed of facets reaches as far as the stage is drawn (4.5 times where its fog starts, as the game draws the stage's pieces), not 3800 units.
  - Past 3800 units its facets grow, twice as long and wide each time the distance grows by 1.41, as the picture's far facets are bigger. The whole map takes a few hundred facets more.
  - Where bigger facets meet smaller ones, the smaller ones' corners are moved onto the bigger ones' sides, so no pixel between them is left open.
  - Far off, the drifts give way to a plain of big facets in patches of white and blue, as in the picture, softer with distance.
  - Looked at first: this is the usual way terrain is drawn far (a quadtree of tiles whose size grows with distance, with the cracks at a change of size closed by moving the finer edge's points onto the coarser edge: "Chunked LOD", "geomipmapping"). No code of those fits the game's polygon renderer, so it is written for the snow's own grid.
- Looked at first (rule: search before building): a depth buffer is how every 3D game since the 1990s keeps far things behind near ones, and the card already has one. The usual trouble when an old back-to-front renderer gets one is flat marks lying on a surface (decals): they flicker or vanish. The common fixes are a depth offset per decal, or drawing decals in a pass of their own. Both need every flat mark in the game listed by hand. Instead, a depth pre-pass with a tolerance keeps the game's own order wherever things lie within the tolerance of the nearest surface. Then nothing needs to be listed (the same idea as "depth peeling" and the "pre-pass then equal test" of forward renderers). There is no mod or library for Need for Madness's renderer.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `picture`: adds "Snow holes, then a depth test" (Owner, 2026-12-06), with Checks for the holes and the before/after pictures.
- `weather`: adds "Snow keeps each stage's own sky" and "Snow is deep across the whole map" (Owner, 2026-12-06); "Snow has depth, as in the first picture" says in its Check that the sky is the stage's own.

## Impact

- Code:
  - The snow: `Snow`, `SnowField` (holes, the far bands), `SnowRoads`, `SnowBed`, `WeatherFeature` (where the stage's fog starts).
  - The card: `gpu/Shaders` (the projected vertex shader gives each corner's depth; a pre-pass shader), `gpu/SceneGeometry` (which polygons have depth), `gpu/GpuDisplay` (the two passes, the depth clear).
  - A property to switch the test off for the projection test and the before/after pictures.
  - `test/order.py` (the card's depth test worked out), `WeatherCheck`.
- Races: none. Drawing only reads the race.
- Pictures:
  - The card's picture changes wherever the game drew a far thing over a near one.
  - The software renderer, which hidden test runs use, keeps the game's own order, so the golden frames do not change.
  - The trench ends get their walls in both renderers.
  - The snow's bed reaches the horizon in both renderers.
- Docs: `docs/features/weather.md`, the README (the renderer), `docs/solutions/snow-depth-and-the-draw-order-check.md`.
