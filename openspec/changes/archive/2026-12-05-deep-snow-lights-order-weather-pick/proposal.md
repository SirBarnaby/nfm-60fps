# Proposal

## Why

This modifies the `weather` requirement "Lights that are off light no rain or snow" and adds four requirements (three to `weather`, one to `picture`), all on the owner's own words of 5 Dec 2026, so nothing of it waits.

The owner, 5 Dec 2026 19:48 UTC: "The snow/rain highlights with the car lights: its too pronounced during daytime stages. Should be more faint. for nighttime though, the cone seems too small, and too harsh at the ends. It should be more natural. Further out, and smoother at the ends. The snow STILL has no depth. It is not like the first preview image. fix that, give the snow actual depth. See the first image you made. Try to make it 1:1, still. You know what I mean when I say that the snow has to have depth, like forza horizon 3. 3rd iteration, and its still not there. Some items still render before others. Use the new testing harness to find these wrong-render-order bugs. Also, weather selection should be there during the stage selection. Left-right selects track, up-down should select weather then. Oneshot this." And the same evening: "Dont do live tests. Just do headless."

In the game now: by day a braking car's tail lights light the rain and snow behind it as brightly and as densely as the lamps at night, so every braking computer car trails a red cloud. At night a headlight beam reaches 1,300 units and its streaks end at once where it ends: each lit drop is drawn at least a third of the way to the lamp's colour, and the lamp's own denser pattern of drops stops at the beam's edge. The snow is drawn as flat pieces on the ground layer: the bed's facets each take a random height, so their shading is a mosaic, not drifts; a car's berms stand in separate blocks with gaps, as flat white tiles; and the cars are always drawn over the snow, so none of them sits in it. The first picture the owner was shown (`nfm-lit/weather-1202/variants/snow-A-deep-bed.png` in the project files) has long wind-cut drifts, and each car in a trench between continuous chunky berms, white on top over tall blue walls, with deep ruts in its floor.

## What Changes

- **Car lights**: by day the tail lights of a braking car light only a few faint flakes and drops near the lamps; at night a headlight beam reaches about twice as far, and its light fades out smoothly towards its end and its edges: fewer lit drops and fainter ones, with no edge where the lit streaks stop.
- **Snow with depth, as in the first picture**: the bed is wind-cut drifts lit from one side (long facets, white towards the light, blue away from it); every car's trench has continuous berms of chunky white blocks over tall blue inner walls down to a packed floor with deep tyre ruts; the berms beside and behind a car are drawn over its lower body and wheels, so it sits in the snow; the road's snow and the bed meet without a seam. Pictures of the game at the picture's moment are set beside it.
- **Draw order found by the harness and fixed**: the test harness gets a draw-order check: it places every polygon of a recorded race's frames with its depth, works out which one is nearest at every pixel and lists the places where the game drew something over a thing in front of it, by what drew them; the order bugs it finds are fixed and the check runs over the recorded races.
- **Weather picked in the stage select**: on the stage select, up and down pick the weather (Dry, Rain, Rain and fog, Snow), shown under the stage's name with arrows the mouse can click; left and right still pick the stage. The pick is the Weather setting, kept for the next time.
- Looked at first (rule: search before building): this changes the game's own drawing and its own stage select; there is no mod, plugin or library for Need for Madness's renderer or screens. Forza Horizon 3's deep snow is a deformed snow surface drawn with the graphics card's depth buffer; NFM:LIT has none (it sorts and draws back to front), so the trenches are polygons placed in that order. For the draw-order check, frame debuggers (RenderDoc, PIX) show a depth buffer for games that have one; NFM:LIT's draw order is decided before the card sees it, so the check is built on the harness's own scene probe.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `weather`: "Lights that are off light no rain or snow" now faint by day; added "A headlight's beam reaches far and fades out smoothly", "Snow has depth, as in the first picture" and "The weather is picked in the stage select" (Owner, 2026-12-05).
- `picture`: added "Nothing is drawn over what is in front of it", found with the harness (Owner, 2026-12-05).

## Impact

- Code: `RainLight`, `Fall` (lights); `SnowField`, `Snow`, `SnowRoads`, `SnowBed` (snow); `RetainedScene`, `GameSparker` (the order probe), `test/order.py`, and the fixes it leads to; `GameUi.stageselect` and `ctachm` (weather pick); `WeatherCheck`, `ExtrasCheck`.
- Races: none; the weather and the probe only read the race, and the stage select changes a look setting.
- Pictures: rain, snow and night frames; golden frames only where an order fix changes them, looked at before they are redone.
- Docs: `docs/features/weather.md`, README (the stage select keys), `docs/solutions/`.
