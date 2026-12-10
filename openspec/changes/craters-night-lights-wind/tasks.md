# Tasks

Base 9b4d3d6. One change per commit to `staging`. After each numbered group: `cloud/build.sh`, the group's
`ExtrasCheck`, `cloud/check.sh`, and hidden pictures looked at. Cloud golden frames were made on 9b4d3d6.

## 1. Craters: the shape

- [x] 1.1 `Features.WIDE_CRATERS = 12`, `RaceLog.VERSION = 12`; `Craters` keeps the shape of 9b4d3d6 for formats 10 and 11 and picks the shape when a race is set up; check: `PowerupsCheck` "a recording of format 11 digs the crater it was recorded with" (100 deep at its middle), the old crater checks run under that rule
- [x] 1.2 The new shape as a lattice of triangles (14 corners, stretched, turned, uneven depths, two ledges; sizes 60 / 430 / 516 / 645 / 22), `ground` exact on the triangles; check: `PowerupsCheck` "the bowl and the wheels" (45 to 75 at the middle, level on the mouth 260 to 660 out, every drawn corner and 200 points inside facets on the race's ground within 0.01)
- [x] 1.3 `dig` keeps the whole lip clear of the pieces, `around` passes the crater's own crest and looks 2,000 ahead under the new rule; check: "where a crater is dug" (400 and 150 from a wall, the lip's farthest corner clear of it), "the computer drivers"
- [x] 1.4 `Craters` gives the drawing its lattice for both shapes; what reads `CREST`, `LIP_END`, `MOST_OUT` (snow, clods, splashes) follows the shape in use; check: `ExtrasCheck weather` and `powerups` pass
- [x] 1.5 Check "twenty craters measured" (840 across on average, none over 75 deep, each 1.15 times as long as across, no two alike, none within 10% of a circle) and "chunks" (at most 16 straight edges, neighbouring facets differ in depth)
- [x] 1.6 `cloud/crater-drive.sh` with the new thresholds (slow sinks at least 35 and climbs out, fast at least 20 up); if the fast car is thrown less, keep the requirement and report the number

## 2. Craters: drawn as a hole

- [x] 2.1 `Explosions.bowl`: triangles split at the ground, faces turned away left out, the part below the ground clipped to the mouths as the eye sees them, far first, the fill between the far and the near side, rubble in order; check: `PowerupsCheck` "from low and from high" (eight directions, three heights: every drawn corner below the ground inside the mouth's outline as seen within 2 units, no face turned away, the near lip after the inside)
- [x] 2.2 The scorch as a ring along the outline, more contrast between facets, more and bigger rubble (some on the ledges); a blast with no bowl dug draws on the surface only; check: "a blast where no bowl is dug", "chunks" (rubble), the fill checks of the weather still pass
- [x] 2.3 `Canvas.mark`; flat pieces at the ground's height and ground patches beside a crater recorded as marks (`ContO.d`, `Medium.groundpolys`, `FeatureBridge.craterBy`); a car's shadow lowered into the bowl; check: the draw-order probe on stage 1 (keys `0:U,6:,30:C`, seed 7, scenes 196 to 236): "powerups under stage" under 2% of the bowl's pixels (was 10,438 in scene 226) and the car's wheels not hidden; a run without craters records no mark more than before
- [ ] 2.4 Pictures looked at: a crater on the road and on open ground from the chase camera and the helmet, dry, rain (water in it), snow; stage 10 at night; 1920x1080, 1720x720, 2560x1080; split `-Dnfm.autotest.split=auto,3`

## 3. Rain streaks on the screen

- [x] 3.1 `Lens`: running drops keep a trail and are drawn as tapering strips; more and faster runners with speed, leaning with the gust; the wipers cut the trails they cross; check: `WeatherCheck` "at rest and at speed" (trails at least four drop widths long, down at rest, more, faster and outwards at speed, cleared by a wiper's pass)
- [x] 3.2 Pictures looked at: chase view and helmet, split screen, 1720x720 and 2560x1080

## 4. Wipers seen again

- [x] 4.1 Find why they went unseen: probe and pictures of a car from ahead in the dry (`realism`), rain and snow (`weather`), wiper pixels drawn and hidden counted; write the finding into the commit and `docs/solutions`
- [x] 4.2 Blades thicker (one dark tone reads well on the glass, so no second tone); the weather's wipers run in snow on every car and from the helmet, clearing the flakes on the screen; check: `WeatherCheck` "seen in every weather" (twice as thick, wiping in rain and snow, the probe hides none), "from the helmet in snow"; the realism wiper checks still pass
- [x] 4.3 Pictures looked at: the player's car and another from ahead and from the helmet, in rain and in snow

## 5. One wind, seen and heard

- [x] 5.1 `Gusts`: strength in lulls and gusts, a veering direction, the carried sum kept per tick; the same on playback and after a rollback; check: `WeatherCheck` "the same every time", at least six rises and falls in two minutes, a veer of 30 degrees or more
- [x] 5.2 `Fall` carries flakes and drops by the wind's sum; flakes nearly sideways and swirling in a gust; the checks "Snowfall stays light while driving" and "Rain streaks stay short while driving" still pass
- [x] 5.3 Spindrift and streamers off the bed follow the wind's strength and direction
- [x] 5.4 `WeatherSounds`: the wind's level and pitch follow the same strength; check: "gusts and lulls over two minutes" (calmest tenth at most a third as loud as the gustiest, sideways speed three times, correlation 0.9 or more, more snow off the bed)
- [x] 5.5 Pictures looked at: a snow race in a calmer and a gustier moment (two places of one race), rain in a squall; `cloud/check.sh looks` in snow and rain: 20 matched

## 6. Night mode

- [x] 6.1 `NightFeature` (id `night`, switch Off / Lights / Night, cookie `xtranight`, out of the presets), after the weather in `Features.ALL`; `-Dnfm.night`, the settings row, a `DevTool` command with its description, a README row, `docs/features/night.md`; hidden runs off
- [x] 6.2 Night grades a day stage as the game's night stages are (the light, sky, fog, clouds), sets `Medium.lightson` once the file is read, leaves stages with `lightson()` alone; check: `NightCheck` "a day stage at night" (sky, ground and fog at most a third as bright, lamps lit, stars out; stages 10 and 14 the same on or off)
- [x] 6.3 The stage select's "Time: Day / Night" pick (key K, a click, a controller's top face button: N already mutes), the stage read again on a change, the hint line; `-Dnfm.autotest.weatherpick=time,clicktime,padtime`; check: "picking it" in a hidden run (the stage select's picture says night, the race runs at night, the weather pick's up and down unchanged)
- [x] 6.4 `cloud/check.sh looks` gets a night run (`-Dnfm.night=night`, dry, rain and snow): 20 matched; every stage loads at night (a hidden run through the stages), split screen, both window shapes; pictures looked at

## 7. Every racer's lights and their shadows

- [x] 7.1 `features/CarLamps` shared by `RainLight` and the night extra (the lamps' places, which work, which brake); the weather's light checks still pass
- [x] 7.2 Patches of light ahead of every car with working headlights, red ones behind, glare on lit lamps; on the ground (craters, the snow bed's top), as marks, moving with the cars; check: `NightCheck` "seven cars at night in the dry" (a patch ahead of each fading out by 1,400, a red one behind, brighter braking; broken lamps and wrecks light nothing; none by day)
- [x] 7.3 Lit rain and snow shared fairly; check: `WeatherCheck` "no car is favoured" (five cars within 2,000: the least lit no less than half the player's; each lit region an even share of the frame's lit drops)
- [x] 7.4 Shadows: the sweep over cars and standing pieces, silhouette angles, cars and walls in a beam lit; check: `NightCheck` "a car in a beam" (dark behind it, lit beside it, its near side brighter, the shadow moved by the next tick), "a wall in a beam"
- [x] 7.5 Pictures looked at: stages 10 and 14 and stage 1 at night, dry, rain and snow, behind another car and with one behind; split screen; `-Dnfm.extras.cost=true`: night and craters under 0.5 ms a scene

## 8. The four further enhancements

- [x] 8.1 Smouldering craters; check: `PowerupsCheck` "craters smoulder" (embers and wisps for 15 to 30 seconds in the dry, steam and out within 10 in rain)
- [x] 8.2 Explosions light the night; check: "explosions light the night" (ground within 1,000 and the car's near side brighter for about half a second at night, nothing by day)
- [x] 8.3 Splashing a crater; check: "splashing a crater" (spray or snow at the wheels, the level drops, back within 20 seconds)
- [x] 8.4 The next checkpoint glows; check: `NightCheck` "the next checkpoint glows" (more than the others, moves on when passed, none by day)
- [ ] 8.5 Pictures of each looked at

## 9. Docs

- [x] 9.1 README (the extras' list, the options table: `-Dnfm.night`; the night pick is pressed with `-Dnfm.autotest.weatherpick=time`), `docs/features/powerups.md`, `weather.md`, `night.md`; the settings row's help
- [x] 9.2 Lessons in `docs/solutions`: drawing a hole in a painter's renderer (clip to the mouth through the eye; marks for the ground on the card), one wind for sight and sound, light and shadow as polygons

## 10. Gates

- [x] 10.1 Cloud: `cloud/build.sh`; `cloud/check.sh` (20 matched, 0 differed; golden frames same; extras 0 failed); `cloud/check.sh races -Dnfm.verify.rollback=50`; `cloud/check.sh looks` (snow, rain, rain and fog, powerups, night); `openspec validate --specs --strict`; `cloud/crater-drive.sh`
- [x] 10.2 Cleanup pass (/simplify) on the code this change touched; the gates of 10.1 again
- [x] 10.3 PC, through Remote Control in a fresh worktree `nfm-lit-master\out\turn-<date><letter>`, the laptop on the charger with the display awake (this also settles the charger run owed from a31296e): `build.ps1` (the shaders bake), `test\verify-races.ps1`, `-Rollback 50`, `test\spec-check.ps1`, hidden autotest on the card (`-Dnfm.renderer=gpu`): a crater on the road with a car in it (depth shots), night with lights and a car in a beam, rain streaks, wipers, snow in a gust, split `auto,3`, `-Dnfm.projectiontest=40`; the logs committed as `*.log` under this change's `evidence\<commit>\`
- [ ] 10.4 `test\live.ps1` and `-Split`, `test\perf.ps1`: held by the owner's rule of 2026-12-04 ("Dont test speed atm"); not run
- [ ] 10.5 The play copy `Desktop\nfm-lit-latest` moved to the checked commit if the game is not running from it (full `build.ps1`, the AOT check; cookies, cache and replays kept)
- [x] 10.6 `test\blind-review.ps1 -Base 9b4d3d6` last (by hand against the specs into `docs\reviews\` if Codex cannot run); real findings fixed, one more review
- [ ] 10.7 Archive (`/openspec-archive-change`): the new `night` spec gets its Purpose, `openspec validate --specs --strict`, the copy of the specs in the project files refreshed, the round's memory note written
