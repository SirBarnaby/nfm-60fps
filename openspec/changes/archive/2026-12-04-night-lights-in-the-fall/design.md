## Context

See proposal.md for why. The weather is an extra: it reads the race's copy (`RaceView`) once a tick and draws into the kept scene, which the graphics card places for every frame. Rain and snow fall in three world-anchored layers of drops (`Fall`), a pattern that follows from the tick alone. `RainLight` knows each car's four lamps (from its model's light polygons) and lit the drops in their light, day or night, for rain only. Whether the cars' lamps are on comes from the stage's file (`lightson`), read by `GameSparker.loadstage` into `Medium.lightson` before the extras hear that the stage loaded.

## Goals / Non-Goals

**Goals:**
- At night the beams and the tail lights' glow are full of bright, solid streaks or flakes; the dark is faint.
- Lights that are off light nothing.
- No cost by day, a small one at night.

**Non-Goals:**
- A beam's haze or cone of light in the air (not asked for).
- The wet road's reflections of the lamps (their own requirement, unchanged).
- Any change to the amount of rain or snow, or to how the snowfall looks while driving.

## Decisions

- **Lit means on.** `RaceView.lightsOn` carries `Medium.lightson` to the extras at `stageLoaded`. With it off, `RainLight` lights nothing but a braking car's tail lights (brake lights, which the realism extra already lights). Snow gets the same lights as rain. Alternative: keep lighting by day and only brighten at night; rejected, the owner said "only when we have our headlights active".
- **A pattern of its own in the light.** The layers' drops are sparse 500 to 1,400 units from the chase camera, where the beams are; showing only those lit gave about ten drops a beam. So the light has its own world-anchored pattern (`BEAM_DROPS`, 5,200 drops over 1,700 × 1,700 × 300 units, falling and blowing as the layers' do), looked at round each lit place and shown only where a lamp reaches. Alternative: make the layers denser everywhere; rejected, it would make the whole fall heavier (the owner: "the amount of rain is right as it is") and cost more where nothing is lit.
- **Plain in the light, faint in the dark.** Lit drops are drawn in the lamp's colour (at least 35% of the way, all of it from half-lit), solid from a third lit, up to twice as thick, with a glow; lit flakes at least 70% of the way and up to 4.2 times as wide but still as long as wide, so the snowfall gains no streaks. At night the rain in the dark is drawn at 35% of its cover and the snow at 45%. Alternatives: dithering lit drops by their light (broke streaks into dots, measured 0.5 of their pixels covered); a glow alone (shows only with HDR on).
- **Cheap at night, free by day.** By day with no braking car there are no lit places and no lit pattern is looked at, so it costs nothing (measured 0.5 ms a tick against 0.7 before). At night: the pattern is placed once a tick and sorted into 16 × 16 cells; each lit place is a box round its beams or its tail lights' glow, skipped when out of view, and looks only at the cells its box covers; a drop is tested against that place's own two lamps before the full brightness of all of them (`RainLight.reaches`, then `glitter`), and where two lit places overlap a drop is shown once. Measured in the cloud with 8 cars bunched in view at night: the weather's work 1.5 ms a tick against 0.5 by day and 0.7 before (rain), 1.5 to 1.7 against 0.6 (snow).
- **Speed (250+ fps at 1080p).** All of it is drawn once a tick (19 a second) into the kept scene, as moving polygons the graphics card places for every frame (`ProjectedScene`), so a frame costs no more CPU than before; a night frame has up to about 1,000 more small polygons (the lit drops), which the card draws. Measured on the owner's PC with `test\perf.ps1` and `test\live.ps1` before it counts as done.
- **Races identical.** The weather only reads the race; nothing here draws from the race's random stream (the pattern comes from the weather's own `Dice`). `test\verify-races.ps1` matches the 20 recorded races tick for tick with the golden frames (no weather in them), rollback 50 too, and the owner's race 1 still matches.

## Risks / Trade-offs

- [A night race on a slow PC with all cars bunched costs about 1 ms more a tick] → cells, boxes and out-of-view places keep it to the lit places in the picture; the live test on the owner's PC measures it.
- [Lit flakes up to 4.2 times as wide could read as a heavier snowfall at night] → they stay flakes (as long as wide), thin with speed as the rest do, and only inside the beams; the owner looks.
- [Before 1.0 the game must look like the original] → this is the weather extra the owner asked for; with the weather off (the default and every golden frame) nothing changes.
