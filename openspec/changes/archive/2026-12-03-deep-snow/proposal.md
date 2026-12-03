## Why

This modifies two requirements of `weather` and adds one, on the owner's decision of 3 Dec 2026 (15:59 UTC, "Deep like the picture" on "Make the snow knee-deep like the picture, or keep the 10 cm cap?"), so nothing of it waits.

The owner, 3 Dec 2026 14:55 UTC: "The "images" that you generated, and that you took as inspiration when you implemented by them: they are not similar at all. The 3d snow is not happening still. Please take as inspiration the image that you generated, and make it 1:1 in the game." The picture is snow A of 2 Dec (`nfm-lit/weather-1202/variants/snow-A-deep-bed.png` in the project files): a deep bed of large white and pale-blue facets out to the horizon, chunky banks along the road, the road packed and full of ruts, and behind the car a trench as wide as it with blocky berms. The game had a 10 cm bed whose facets barely showed, no banks, a plain road, and only tyre tracks.

## What Changes

- **The bed** (`SnowBed`, `SnowField`): 14.2 units deep at a race's start to 24 (40 cm) at the cap; a grid of 160-unit facets out to 3800 units, lit as if eight times steeper, so it shows large white and pale-blue facets. The ground under it is hidden 91% to 98%.
- **The roads** (`SnowRoads`, new): packed snow at the bed's level over every level piece on the flat ground, with the ruts of the traffic before the race along each long piece, and banks of snow along every edge no other piece meets, chunky near the eye; a car breaks a bank, and the snowfall builds it up again in a minute.
- **The trench** (`Snow`): every car on its wheels on the flat ground ploughs a channel as wide as its body to a packed floor, its tyres' ruts in the floor, with berms 1.6 times as high as the channel is deep beside it, in blocks near the eye; heaped snow's tops are whiter and its shaded side bluer.
- **Nothing left out at the eye** (`Ahead`, new): every polygon of the snow on the ground is cut 40 units ahead of the eye, as the game leaves out a polygon with a corner behind it.
- Heaps, drifts, spindrift and car shapes sit on the bed's top; `-Dnfm.weather.depth` shows the deepest bed from a race's start, for screenshots.

Looked at first (rule: search before building): no Need for Madness mod has snow. Deformable snow in other games (Forza Horizon's, SnowRunner's, the "deformable snow" shader tutorials) is a height map pushed up on the graphics card and stamped by the wheels, which needs a depth buffer; NFM:LIT draws with the painter's algorithm and none, so it is built on the game's own snow code (`Snow`, `SnowBed`, `SnowField`) instead.

## Capabilities

### Modified Capabilities
- `weather`: "Snow lies about forty centimetres deep at most, and cars plough through it" (was "...about ten centimetres... cars press tracks in it"), "Snow lies as a faceted bed the trails are cut into" (40 cm, large facets far out), and "Snow stands in banks along the roads, and the road is packed and rutted" (added), all from the owner's decision of 2026-12-03.
