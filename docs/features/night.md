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
