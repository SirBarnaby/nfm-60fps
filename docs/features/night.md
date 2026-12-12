# Night mode and every racer's lights

Switch: **Night** (`night`, cookie `xtranight`): Off, Lights or Night; off by
default until 1.0, in the Extras tab's Looks group, left out of the presets
as the weather is (it is a choice of the races' sky). The stage select's
**Time** picks it too. Requirements: `openspec\specs\night`.

Code: `src\nfm\lit\features\night\` (`NightFeature` the extra, `NightCheck`
its checks). Its hooks in the game: `nfm.lit.FeatureBridge` (`airBegin`
tells the extras whether the stage's file says `lightson`; `airEnd` lights
the lamps of a stage made night), the stage loader in `nfm.lit.GameSparker`,
the stage select in `nfm.lit.GameUi` (`timePick`).

**Only the look.** Nothing in a race reads the lamps or the stage's light;
the fog's start and density the race keeps stay the stage's own. The
recorded races replayed at night prove it: `cloud/check.sh looks
-Dnfm.night=night` must give 20 matched.

## Night

As a day stage's file is read, its light (`snap`) becomes a night light
modelled on stage 14's `snap(-50,-65,0)`, darker and bluer
(`NIGHT_SNAP`, keeping a fifth of the stage's own), and its sky, fog and
clouds (`SKY_DIM`) and ground and patches (`GROUND_DIM`) are dimmed before
it. Once the file is read the game sets `Medium.lightson`, as a night
stage's `lightson` line does: the lamps light, the stars come out, the
weather's rain and snow show in the cars' lights. A stage whose file says
`lightson` (stages 10 and 14, multiplayer stage 4) is left exactly as it is.
Every day stage at night is as dark as stage 14 or darker in sky, ground and
fog (`NightCheck`).

## Every racer's lights (`NightLights`)

"All racers should get functional lights. Not just me" and "dynamic
shadows from headlights" (Owner, 2026-12-10). While the lamps are lit (a
night stage, or night mode; the switch at Lights or Night), every car's
lamps work, worked out once a tick from where each car's model puts them
(`CarLamps`, shared with the weather's lit rain):

- **Headlights**: two fans of light on the ground ahead of each car with
  working headlights, one cast from each headlamp (the owner, 2026-12-10:
  "Each car should have 2 headlights, physically, not just 1"), each with
  a brighter core 5 degrees either way of its middle, 17 degrees either way, out to 1,400 units in five
  bands that fade (0.42 of each pixel near, 0.09 at the end, fainter at its
  edges), warm white in its own light (`Canvas.shown`: the night does not
  darken it), lying on the ground, in craters and on the snow bed's top, a
  mark moving with the car between ticks. Only while the car stands on the
  ground (not on a ramp or a piece, not in the air).
- **Shadows**: each fan's angles (from its own lamp: a post before one
  lamp shadows only that lamp's light) are an even grid plus the silhouette of
  each other car and each wall of the stage taller than the lamps in it,
  so each sector between two angles is lit out to the nearest blocker on
  its middle ray, each side of it to the blocker on that side's ray: a car
  in a beam leaves a shadow that moves with it, and no light lies beyond a
  wall. A car standing in another's beam has the faces turned to the lamps
  brightened towards their warm white (`FaceLight`, by how squarely each
  face is turned), more near the lamps.
- **Tail lights**: a red glow on the ground round the tail lights of each
  car with working tail lights, an egg 125 out behind, 40 forward under the
  car and 40 beside the lamps, so it never shows a straight edge or a gap to
  its car (the card's pictures, 2026-12-12: the red patch looked detached);
  0.16 of each pixel (0.34 while it brakes) out to 0.55 of the way, then a
  ring at 0.45 of that.
- **Glare**: a small bright star on each lit lamp turned to the eye, white
  at the front, red behind (brighter braking), glowing on an HDR display.
- **With the car between ticks**: the car's lights "seem to like lag
  behind ... the viewport" (Owner, 2026-12-12). The fans, the tail lights'
  discs and the glare are worked out once a tick in the world, then turned
  into the car's own frame (`CarFrame`) and drawn on it: the glare on the
  body (`Canvas.onBody`, placed as the car's own corners are), the light on
  the ground going with the car and lying at the ground's height
  (`Canvas.onGround`). Every frame between the ticks shows them where the
  car is drawn then, turned as it is, rather than where it was at the last
  tick (`NightCheck` "a car's lights go with it").
- Broken lamps (Damage and heat) and a wasted car light nothing; by day
  nothing of this is drawn.
- **The rain and snow in the lights**: the car nearest the eye (the
  player's) lights as many drops as when it lit the rain alone (2,400 a
  frame at most); every other car with lit regions an even share of 4,800,
  at most 2,400 each, so none is starved (`WeatherCheck` "no car is
  favoured", "as full as alone"; the checks count a drop two cars' beams
  hold for both).

## The next checkpoint glows (`GateGlow`)

One of the four further enhancements (Owner, 2026-12-10: "Think of 4 more
enhancements"; each for the owner to keep or drop). While the lamps are
lit, the checkpoint gate each player is to pass next (as the game's
standings find it) glows: its two posts, as tall as the gate's model, in a
soft halo round a bright core, and the ground across it; the other gates
only faintly. Each pane of split screen shows its own player's.

## Picking it

- The settings' Extras tab: the **Night** row (Off, Lights, Night).
- `-Dnfm.night=off|lights|night` for one run; hidden test runs have it off
  unless asked (`-Dnfm.features=looks` gives Night).
- The developer console: `extras night <off|lights|night>`.
- The stage select: under the weather, **Time: Day** or **Time: Night**; K
  (a game controller's top face button) or a click on it turns it. Night
  sets the switch to Night, Day back to Lights. The stage is read again, as
  a weather pick does, and the choice is saved as the settings are.
- A test run presses it with `-Dnfm.autotest.weatherpick=time,clicktime,padtime`
  (K, a click on the box, the test pad's top button), checked after each
  press with the weather and stage, and the log's line `the race: stage N,
  lamps lit, 40 stars, made night by night mode` says what the race got.
