# Tasks

## 1. The car select's car at the display's rate

- [x] 1.1 `SelectFrames`: frames between ticks place the car between the pose this tick drew and the next tick's (turned, dropped), the swap and coming-in ticks hold their picture; the car's box in the middle of the picture, grown by its reach where it is drawn and where it goes when it moves (`ContO.reach`, `GameUi.selectCarReach`); the race's `mix` / `mixPeriodic` move it. Check: hidden car select at 120 fps with `-Dnfm.autotest.carswitch=1000`: over 100 frames a second; frames dumped mid-drop show the car whole on its way down
- [x] 1.2 `-Dnfm.autotest.carswitch=<ms>` (next car while the car select is held, picture mid-drop). Check: the hidden run goes on to the race after the switches
- [x] 1.3 The car select's print every drop tick removed. Check: no `flipo` line in the run's output

## 2. The loading screen and faster loading

- [x] 2.1 `GameUi.startLoading / loadingDone`; images and sounds on threads of their own (a failure said in the log); the drawing thread (`runtyp` 176) and `stoploading` gone. Check: hidden run loads to the main menu
- [x] 2.2 `GameSparker.showLoading`: the game thread draws and shows the loading screen up to 120 a second through the presenter, started before loading; `drawLoading` eases the bar by the time gone; the display settings (frame limit, battery cap, vsync, fullscreen resolution, MSAA, supersampling, dynamic resolution, HDR) read before its first frame, which opens the card; no `System.gc()` inside the loaders. Check: frames dumped in the cloud show the bar, 11% then full
- [x] 2.3 Images decoded side by side, derived images after. Check: `Images loaded: 74`, menus' pictures unchanged in the hidden run's screenshots
- [x] 2.4 A log line sums up the loading screen's frames (count, longest gap, time). Check: the line in a hidden run's log (cloud: `Loaded in 261 ms: the loading screen's first frame after 247 ms (drawn in software), then 1 more, the longest gap 14.8 ms`)

## 3. Cleanup and gates

- [x] 3.1 Cleanup: the car select's commented-out gate code and its fields, the never-called web image loader, the commented-out sound loading. Check: build, hidden run
- [x] 3.2 Cloud gates: `cloud/check.sh` (20 matched, golden 95 same, extras 0 failed), `cloud/check.sh races -Dnfm.verify.rollback=50`, `openspec validate --specs --strict`; hidden pictures of the car select and the menus at 1920x1080 and 1720x720; `cloud/check.sh looks`; split screen `-Dnfm.autotest.split=auto,3`
- [x] 3.3 Cleanup pass (/simplify) on the code touched; lesson in `docs\solutions\menu-frames-and-loading.md`
- [ ] 3.4 PC (Remote Control, fresh worktree): `build.ps1`, `test\verify-races.ps1`, `test\spec-check.ps1`; hidden card runs: car select with switches (`-Dnfm.profile=true`, 120 fps), a launch's loading line and splash time against the commit before. `test\live.ps1` and `test\perf.ps1` not run: speed tests paused by the owner (2026-12-04)
- [ ] 3.5 Blind review `test\blind-review.ps1 -Base 1ee8c5e` (or by hand against the specs if Codex is capped)

## Workflow follow-up

- `/openspec-archive-change smooth-menus-and-loading`, then refresh the specs' copy in the project files
