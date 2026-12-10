# Proposal

## Why

The owner's message of 10 Dec 2026 changes two requirements and adds ten, all in the owner's own words or at the owner's own asking, so nothing of it waits:
`powerups` "Craters are real bowls the cars drive in" and "Explosions leave big craters" are MODIFIED (the owner: craters "should be wider and bigger, but not as deep"), and ADDED are
`powerups` "Craters are wide, shallow and irregular" and "Nothing of a crater shows through the ground",
`weather` "Rain runs down the screen in streaks", "Wipers are seen working on the cars, in snow as in rain" and "The wind carries the snow, and is heard when it does",
the new `night` "Night mode", "Every racer's lights work" and "Headlights cast dynamic shadows", and
`effects` "Four further enhancements of 10 December 2026": the owner asked for four more ("Think of 4 more enhancements, overall"); which four is the builder's pick, so each is behind a switch that is off by default and the owner keeps or drops each.

The owner wrote: "If you look closely, you can see inside of crater rendering from user perspective. So, rendering is not
ideal. Explosion craters should be wider and bigger, but not as deep, and a bit chunkier like Red Faction. A bit
randomized in shape, if you will. Not circles. Also enhance rain streaks on the screen (viewport). Also, all racers
should get functional lights. Not just me. Also, work a bit for a night mode + dynamic shadows from headlights. + add
back windscreen wiper that was visible on car previously. Also enhance snow some more. Wind should carry snow a bit, it
should move snowfall, and wind should be dynamic so if I hear it then it happens. Think of 4 more enhancements,
overall."

Specs touched: powerups, weather, effects, and the new night. Read and left as they are: realism ("Every car has
wipers", "Lights work and break"), weather ("Lights that are off light no rain or snow", "The weather is picked in the
stage select"), picture, split-screen, done-and-testing.

## What Changes

- **Craters seen right.** Measured before the work (draw-order probe, stage 1, a stick on the road): the card's depth
  test hid 10,438 pixels of the bowl behind the road in one frame, so on the card only the lip showed and a car in the
  crater lost its wheels in the road; in software the whole inside was drawn with nothing in front of it, so the near
  wall and the floor showed through the ground before them. Now only what the eye can see through the crater's mouth
  is drawn: faces turned away are left out, the rest is cut to the mouth as the eye sees it, the near lip is drawn
  over the inside, and on the card the flat road and ground patches beside a crater no longer hide what lies below
  them. A blast on a raised road, where no bowl is dug, leaves a scorched mark with rubble on the surface, not a
  painted bowl under it.
- **Craters wide, shallow and irregular.** A stick's crater is about 60 deep (it was 100) and about 860 across its
  mouth (it was 560), each crater stretched its own way and turned its own way, its outline in fewer, bigger
  straight-edged chunks, its bowl in facets of uneven depth with bigger rubble: never a circle. The wheels drive on
  exactly the facets drawn. Recordings made before this change keep the craters they were recorded with (recording
  format 12 brings the new shape).
- **Rain streaks on the screen.** The drops on the screen run: each running drop leaves a tapering see-through trail,
  faster and more of them with speed, leaning with the gusts; the wipers clear them.
- **Wipers back.** The cars' wipers are thicker and darker so they read from the game's own cameras, they wipe in
  snow as they do in rain (on every car and from the helmet, clearing the flakes off the screen), and the reason they
  went unseen is looked for with the draw-order probe in rain and fixed.
- **Night mode and working lights (new extra, "Night").** Off, Lights or Night. Lights: on the stages that are night
  already (10 and 14) every racer's headlights light the road ahead of it and its tail lights glow red behind it, in
  any weather, with a glare on the lamps seen from ahead or behind; what stands in a beam (another car, a wall) casts
  a shadow in it that moves with the cars, and is lit on the side turned to the lamp. Night: every stage is raced at
  night, graded as the game's own night stages are, with those lights. Picked in the settings and on the stage select
  (key K, a controller's top face button or a click; N already mutes the sounds; the weather pick stays as it is). Hidden runs keep it off.
- **Dynamic wind in snow.** The wind rises and falls in clear lulls and gusts and veers; the snowfall is carried by it
  (flakes fly nearly sideways in a gust and swirl), snow blows off the bed and the banks in streamers, and the wind's
  sound follows the same gust, so when it is heard the snow is carried. Rain's squalls use the same wind.
- **Four further enhancements** (the builder's picks, each for the owner to keep or drop):
  1. fresh craters smoulder: embers glow in the bowl and thin smoke rises for some twenty seconds, steam and out sooner in rain;
  2. explosions light the night: for half a second a blast lights the ground and the cars round it;
  3. a car driving through the water or snow gathered in a crater splashes it out, and it gathers again;
  4. at night the next checkpoint glows, so the way is found on a stage raced in the dark.

Looked at first (search before building): Red Faction's geo-mod holes (angular, faceted, never round); polygon
clipping (Sutherland-Hodgman, 1974: no library is needed for clipping triangles against a mouth's fan, and
`java.awt.geom.Area` would only serve the software renderer and allocates each frame); 2D visibility by an angular
sweep (as in Red Blob Games' "2D Visibility") for the shadows in a beam; the game's own night stages (a `snap` of the
light and `lightson()`) as the model for night mode; `docs\solutions\deep-snow-without-a-depth-buffer.md` and the
depth-test design of `snow-holes-depth-test` for what the card hides. Nothing here needs a new library or shader.

## Capabilities

### New Capabilities

- `night`: night mode for every stage, every racer's working lights, and the shadows in their beams.

### Modified Capabilities

- `powerups`: the crater's size (two requirements modified), its shape and how it is drawn (two added).
- `weather`: streaks on the screen, wipers in snow, the dynamic wind (three added).
- `effects`: the four further enhancements (one added).

## Impact

- Race code: `features/Craters.java` (the shape; a race rule of recording format 12, `RaceLog.VERSION` 12), nothing
  else. The 20 recorded races have no powerups and must match as before, with rollback 50 and with every look extra on.
- Look and sound only: `features/Explosions.java`, `features/weather/*` (Lens, Wiping, Gusts, Fall, SnowBed,
  WeatherSounds, RainLight), `features/Wipers.java`, new `features/night/*`, `features/Canvas.java` (a mark),
  `FeatureBridge`, `FeatureCanvas`, `ContO.d` and `Medium.groundpolys` (marks beside craters), `GameUi` (the stage
  select's night pick), `FeatureSettings`, `DevTool`, README, `docs/features`.
- Checks: `PowerupsCheck`, `WeatherCheck`, a new `NightCheck`, `cloud/crater-drive.sh`, `cloud/check.sh looks` (a night run).
- The card: no new shader; marks and polygons as the kept scene already holds them. Proven only by the PC run.
