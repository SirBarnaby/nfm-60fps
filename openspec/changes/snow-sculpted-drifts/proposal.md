# Proposal

## Why

MODIFIED by the owner's own pick: seven snow requirements that cap the snow at about 40 cm (24 units), or set the first picture as the bed's look, or put the road at the bed's level, change because the owner picked concept B, whose drifts stand about 1 m and up to 1.2 m in the lee of the road's windrows, with the road lower than the snow. The owner asked for it in this prompt ("Implement it in full"), so it goes ahead with the rest.

The owner, 2026-12-12, after a test run: "toggling on snow was quite stuttery. And if I put on rain, it immediately did not stutter. [...] I am seeing that the edges of the tarmac road, for example, are a lot higher. So they are like valleys, but they look unnatural. [...] right now snow is just 100% flat. [...] only car wheels leave the sort of imprints on the snow [...] perhaps this could be a bit more dynamic, so that the car as a model would dynamically deform the snow. And also we could have a deformation quality option in the settings menu. For the snow [...] like Forza Horizon 3 [...] the snow landscape, it needs to be more wavy. I should be able to to start a match and see that the snow is higher in some places, and perhaps due to the wind also, and the snow particles perhaps could be enhanced that are occurring due to the wind." Three concept pictures were made (`nfm-lit/round-1212/concepts/`). The owner, 14:04Z: "Approach B looks great. It is chunky, and it simulatenously solves all issues I had with the snow. Attempt to mimic this snow in as much similarity as possible. I really like the look. And I mean, I also like how the road is lower than the rest of the track, and that its somewhat chunky and etc. Implement it in full."

What was found about the stutter: the snow looked thousands of grid cells up a frame in `HashMap<Long, ...>`, a boxed `Long` for each lookup (about 225 MB of garbage in an 80 s hidden run, rain none), so the collector paused the game every few seconds. Fixed first, on its own (commit 7d6ccd6, `CellMap`).

## Three concepts, one picked

Mock-ups made in Blender with the game's own car model (2000tornados.rad) and the snow's colours (this environment has no image model):

- **A. Smooth wind dunes**: a fine, smoothly shaded mesh, rounded dunes, rounded windrows.
- **B. Sculpted faceted drifts**: the game's faceted look with far more relief: sharp wind-cut drifts (a long slope up from the wind, a steep lee), drifts up to about 1.2 m in the lee of the road's chunky windrow, the road lower than the snow, the car's body leaving a crisp mould of itself, the wind tearing triangle shards off the crests. **Picked by the owner.**
- **C. Rolling snowfield with wind ripples**: gentle swells, fine ripples, a cut verge with drift tongues.

## What Changes

- **Sculpted drifts.** The bed's facets are smaller near the eye and more irregular, and its drifts are cut by the wind: a long gentle slope up from the wind, a sharp crest and a steep shaded lee, crests about a metre high, rising and dying along their length, over broad swells; lit with the concept's contrast (white windward faces, blue lee faces).
- **The road lower, between chunky windrows.** The road's snow is packed near the ground, lower than the snow beside it; along its edges stand chunky ploughed windrows, a steep face up from the road and a lumpy crest; downwind of a road the snow lies heaped in a drift up to about 1.2 m.
- **The whole car moulds the snow.** Where the snow stands higher than a car's body, the body presses its own shape into it: a trench with crisp walls, the wheels' ruts in its floor, the pushed-out snow heaped in berms beside it and ahead of the nose.
- **Snow deformation quality.** A setting (Low, Medium, High, Ultra; High as now) sets how fine the pressed snow's cells are and how far from the eye they are kept and drawn: a row in the settings, `-Dnfm.snowdeform`, a console command and a README row; hidden runs keep High.
- **Shards in the wind.** The wind tears small triangle shards off the drifts' crests and drives them downwind, more in a gust; the falling flakes are small triangles too.
- **Snow runs as smoothly as rain.** The garbage-free cell lookups (done) and no new per-frame garbage in the new code.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `weather`: ADDED "Snow is sculpted into tall faceted drifts, as in concept B", "The road lies lower than the snow, between chunky windrows", "The whole car moulds deep snow", "The wind tears shards off the drifts", "Snow runs as smoothly as rain"; MODIFIED "Snow lies about forty centimetres deep at most, and cars plough through it", "Snow lies as a faceted bed the trails are cut into", "Snow stands in banks along the roads, and the road is packed and rutted", "Snow has depth, as in the first picture", "Snow lies in the world, about forty centimetres deep", "Snow lies deep from the start", "The wind shapes the snow in waves across the map".
- `settings`: ADDED "Snow deformation quality".

Existing specs touched: weather, settings, performance ("The new features do not make the game stutter", unchanged), picture ("Both renderers draw what is nearest", unchanged: the taller snow is drawn through the kept scene with real depths).

## Impact

- `features/weather/SnowField` (grid, heights, lee drifts, light), `SnowRoads` (road level, windrows), `SnowPress` (body mould, berms, quality), `Snow` (body press, bow), `SnowBed` (shards, old ridge drifts retired), `Fall` (triangle flakes), `WeatherFeature`, `WeatherCheck`.
- `GameSparker` (setting), `SettingsScreen`, `DevTool`, README.
- Libraries and tools looked at: no snow or terrain library fits a per-tick, two-renderer, polygon-list game (the kept scene takes `Canvas` polygons); Blender (apt) made the concept pictures. The existing faceted bed, pressed-snow tiles and banks are reshaped rather than replaced.
