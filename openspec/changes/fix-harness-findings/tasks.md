## 1. Sound

- [x] 1.1 Snow thump only when a car runs squarely into a drift or a bank faster than 150 a tick, once a second at most per car; WeatherCheck "a drift is heard only when it is hit hard"; owner race 1 in snow: 626 thumps to 106
- [x] 1.2 Rain and snow beds and tyres quieter (rain and roof x0.32, wind x0.5, tyres 0.5 to 0.35); renders of stage 1 and 10 in rain and owner race 1 in snow against the dry: rain +1.6 and +2.3 LU over the dry (was +5.9 and +8.4), snow +0.9 (was +2.2); near full scale 1.9%, 0.1% and 9.4% (was 5.1%, 3.7% and 16.2%; dry 1.1%, 0.1%, 7.3%)
- [x] 1.3 Damage and heat's landing at half (THUD_LEVEL 0.5), and a car landing within 6 ticks of another's thud at half again; owner race 1 dry: landings against the rest p90 6.6 to 0.5 dB, max 8.4 to 3.4; the triple landing at 132.75 s -11.5 to -15.7 dB (the rest -16.7); near full scale 7.3% to 3.2%

## 2. Motion and picture

- [x] 2.1 Wheels: no jump at the end of a tick. The game turns its wheel roll back 45 degrees each time it passes 45; the tyre (an octagon) looks the same but the hub (a hexagon) turned back 15 degrees at the end of the tick. Drawn wheels now roll on between the ticks (GameSparker.prevWheelTurns), whole-tick pictures keep the game's roll. Seam probe, stage 1 ticks 100-160: wheel polygons jerky at the seams 2236 to 504 (the body: 494), speed change p50 0.593 to 0.368 (the body: 0.334), breathing >3% 28 to 0
- [x] 2.2 Car shadows in snow in the snow's colour: a shadow on a road takes the road's weather cover as the road's top does (snow, the wet of rain), then the game's two thirds. Owner race 1 in snow: shadows 9e763d (tan) to 9e9890; before and after picture in the project files (nfm-lit/harness-1204/fixes). No golden frame changes (hidden runs have no weather); in the looks run (snow) only the car shadows changed, 30 of 95 frames
- [x] 2.3 PhysX debris: faces shown by their own sides. The face table had the x and z sides swapped, so four of a piece's six faces were shown or hidden by another face's side: a tumbling piece showed faces turned away, hid faces turned to the eye and flipped as it turned. Fixed, and a face turned to the eye at either end of the tick is drawn, those turned away first, so no face comes or goes at a tick. Measured by painting the seam probe's kept scene against each piece's true outline: stage 1 crash debris (ticks 100-160) drawn wrong 20.3% to 0.04% of the outline (the sides alone: 0.32%), owner race 1 snow lumps (ticks 300-360) 37.8% to 0.36% (the sides alone: 3.6%, 9.3% at a tick's start); pixels changing at a seam (the same moment) mean 19 to 11, p95 129 to 34. New PhysxCheck "a piece shows the faces turned to the eye, and only those" (fails with the old table: 8 faces turned away). Before and after clip in the project files (nfm-lit/harness-1204/fixes). Still open: a tumbling piece's corners move in straight lines through a tick, so its path bends at each tick (owner race 1's snow lumps: turn p95 38 degrees, before and after); smoothing that needs a turning point kind on the card
- [ ] 2.4 Camera: no 9.5 Hz shake when slow, no stop in a turn (drawing only)

## 3. Gates

- [ ] 3.1 Cloud: races, looks against staging, extras, owner race 1, sound renders, rollback 50, spec check
- [ ] 3.2 On the owner's PC: build.ps1 -Quick, verify-races.ps1, perf.ps1, spec-check.ps1, live.ps1 (and -Split)
- [ ] 3.3 Last: test\blind-review.ps1 -Base 19c73ad
