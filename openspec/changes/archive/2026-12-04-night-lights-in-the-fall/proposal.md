## Why

This modifies the `weather` requirement "Rain shows where light catches it" (Owner, 2026-12-02) and adds one, on the owner's own words of 4 Dec 2026, so nothing of it waits.

The owner, 4 Dec 2026 11:47 UTC: "the headlights effect should be more visible, when rain or snow is in the mix. Because this is what makes it look good, that only in the rain or snow, you can clearly see the streaks of rain or snow, and only when we have our headlights active. Same for taillights. Right now, it is a bit too subtle." In the game, rain glittered a little where a car's headlights or tail lights caught it, day and night alike: the beams lie 500 to 1400 units ahead of the chase camera, where the rain is sparse, so about ten drops a beam showed, drawn as brightly as the rain in the dark; snow ignored the lights altogether.

The lights are "active" on a night stage, the ones whose file turns the cars' lamps on (`lightson`); by day only a braking car's brake lights are lit.

## What Changes

- **At night the lights fill with rain and snow**: on a night stage the streaks of rain and the snowflakes in each car's headlight beams and by its tail lights are drawn bright, solid and in the lamp's colour (warm white ahead, red behind), many more of them than before, and the flakes bigger than those in the dark; what falls in the dark is drawn faintly.
- **Lights that are off light nothing**: by day the headlights light no rain or snow, and the tail lights only while the car brakes; a wrecked car's dead lamps light nothing, as before.
- Rain against the sky, the crowns on the cars, the wet road's reflections, the amount of rain and snow, and how the snowfall looks while driving (no streaks, no more of it) stay as they are.

Looked at first (rule: search before building): this is a change to the game's own weather drawing, not a new subsystem. Racing games that light rain in the headlights (Driveclub, the owner's model for the rain; Forza Horizon) draw drops or flakes only inside each lamp's cone and light them by it, which needs no depth buffer; NFM:LIT does the same in its own `RainLight` and `Fall`, as there is no mod or library for Need for Madness's renderer.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `weather`: "Rain shows where light catches it" now glitters only in lit lamps, and the new "Rain and snow are seen clearly in the car lights" says how plainly, at night and by day (Owner, 2026-12-04).

## Impact

- Code: `RaceView.lightsOn` (from the stage, `Medium.lightson`), `FeatureBridge.stageLoaded`, `RainLight` (lamps lit only at night, beam shape, tail glow, lit regions), `Fall` (drops seen only in the light, night colours and coverage, bigger lit flakes), `WeatherFeature` (the lights for snow too), `CheckCanvas` (coverage and moving kept per polygon), `WeatherCheck` (the lights at night and by day).
- Races: none; the weather only reads the race, and the recorded races run with the weather off.
- Pictures: rain and snow frames only; the golden frames have no weather.
- Docs: `docs/features/weather.md`, a lesson in `docs/solutions/`.
