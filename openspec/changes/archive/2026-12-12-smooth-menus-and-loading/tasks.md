# Tasks

## 1. The car select's car at the display's rate

- [x] 1.1 `SelectFrames`: frames between ticks place the car between the pose this tick drew and the next tick's (turned, dropped), the swap and coming-in ticks hold their picture; the car's box in the middle of the picture, grown by its reach where it is drawn and where it goes when it moves (`ContO.reach`, `GameUi.selectCarReach`); the race's `mix` / `mixPeriodic` move it. Check: hidden car select at 120 fps with `-Dnfm.autotest.carswitch=1000`: over 100 frames a second; frames dumped mid-drop show the car whole on its way down
- [x] 1.2 `-Dnfm.autotest.carswitch=<ms>` (next car while the car select is held, picture mid-drop). Check: the hidden run goes on to the race after the switches
- [x] 1.3 The car select's print every drop tick removed. Check: no `flipo` line in the run's output

- [x] 1.4 The car select's tick does its layer work only where something was drawn (bands of rows of the layer over the car; rows of the car's box compared many pixels at a time). Check: cloud tick 5.7-6.6 → 4.1-4.8 ms at 1920x1080, picture the same
- [x] 1.5 Frames between car select ticks send the card only the box they changed (`SelectFrames.region`, `GpuDisplay.present(..., changed)`); a card screenshot of such a frame reads back the partly sent picture. Check: PC card run, card read-back against the software picture, and the car select's rate

## 2. The loading screen and faster loading

- [x] 2.1 `GameUi.startLoading / loadingDone`; images and sounds on threads of their own (a failure said in the log); the drawing thread (`runtyp` 176) and `stoploading` gone. Check: hidden run loads to the main menu
- [x] 2.2 `GameSparker.showLoading`: the game thread draws and shows the loading screen up to 120 a second through the presenter, started before loading; `drawLoading` eases the bar by the time gone; the display settings (frame limit, battery cap, vsync, fullscreen resolution, MSAA, supersampling, dynamic resolution, HDR) read before its first frame, which opens the card; no `System.gc()` inside the loaders. Check: frames dumped in the cloud show the bar, 11% then full
- [x] 2.3 Images decoded side by side, derived images after. Check: `Images loaded: 74`, menus' pictures unchanged in the hidden run's screenshots
- [x] 2.4 A log line sums up the loading screen's frames (count, longest gap, time). Check: the line in a hidden run's log (cloud: `Loaded in 261 ms: the loading screen's first frame after 247 ms (drawn in software), then 1 more, the longest gap 14.8 ms`)

## 3. Cleanup and gates

- [x] 3.1 Cleanup: the car select's commented-out gate code and its fields, the never-called web image loader, the commented-out sound loading. Check: build, hidden run
- [x] 3.2 Cloud gates: `cloud/check.sh` (20 matched, golden 95 same, extras 0 failed), `cloud/check.sh races -Dnfm.verify.rollback=50`, `openspec validate --specs --strict`; hidden pictures of the car select and the menus at 1920x1080 and 1720x720; `cloud/check.sh looks`; split screen `-Dnfm.autotest.split=auto,3`
- [x] 3.3 Cleanup pass (/simplify) on the code touched; lesson in `docs\solutions\menu-frames-and-loading.md`
- [x] 3.4a PC found the Windows hang at the loading screen (presenter quit while `exwist` still meant "not running yet"); fixed in e58125b (`loopBegun`), proven on the PC (evidence `pc-bafdb10`, `pc-5408fe3`): gates pass, start 4.07 → 3.23 s (mean of 3), loading longest gap 25 ms; car select 27 fps under load (gap, see 1.4/1.5)
- [x] 3.4 PC (Remote Control, fresh worktree): `build.ps1`, `test\verify-races.ps1`, `test\spec-check.ps1`; hidden card runs: car select with switches (`-Dnfm.profile=true`, 120 fps), a launch's loading line and splash time against the commit before. `test\live.ps1` and `test\perf.ps1` not run: speed tests paused by the owner (2026-12-04). Done at d9f6b37 (evidence `pc-d9f6b37`): build Done, AOT 0 errors, 20 matched, golden 95 same, 22 areas 231 requirements checked; car select on the card 72 and 70 a second (27 before 1.4/1.5; the requirement asks for over 100: gap, with the processor at 90-100% from other programs); card read-backs 0.0000% from the software pictures in 20 pairs; loading longest gap 19.8 ms in one start, 152.3 ms in a start under that load (requirement 50 ms: gap)
- [x] 3.5 Blind review `test\blind-review.ps1 -Base 1ee8c5e` (or by hand against the specs if Codex is capped). Done on 000931d (this round's code commits alone on 1ee8c5e): needs-attention, one finding, that the snapshot held no test output for these tasks (`docs/reviews/2026-12-12-2054-000931d.md`); answered with the logs in `evidence/pc-d9f6b37` and `evidence/cloud-2f643db` (cloud gates, rollback, spec validation, car select runs before and after 1.4, loading lines)

## Workflow follow-up

- `/openspec-archive-change smooth-menus-and-loading`, then refresh the specs' copy in the project files
