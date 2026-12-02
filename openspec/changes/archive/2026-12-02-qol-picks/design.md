## Decisions

- **Nothing here touches the race.** The results read car 0 after each real tick (`GameSparker`, after `FeatureBridge.afterTick`); the camera moves a copy of the race's camera for drawing, and `Medium.focus_point` (race state) is put back after each frame; the pad presses the game's keys. The 20 recorded races and 95 golden frames are unchanged.
- **Results time = replay time.** Both count from the countdown; the race's time is from the first tick the cars drive (`RaceStats.GO`, 39) to the finish tick, so the loading card's best and the results agree.
- **Keeping a race** renames its replay to end `-kept`; tidying keeps it. No second copy, no new folder.
- **Stick pulses per latched tick.** `GameSparker.latchRaceInput` counts ticks; the pad thread decides the next tick's key when the count moves (Bresenham-style carry starting at one half), so 38% of a push holds the key 38% of the ticks, spread evenly.
- **Chase camera from the race's own.** The race's camera is the game's chase (800 behind, 250 up, 10 degrees down); `ChaseCamera.place` scales its offset, raises it, turns it to the eased heading and tilts it so the car stays where the game shows it. Its shake and look-back stay in it. The easing steps once a real tick; frames between ticks are drawn between the two eased poses, as the game's own camera is, including run-ahead's tick.
- **Defaults are the game's own** (Classic steering, 37% dead zone, the chase camera at 100% and no smoothing), and hidden test runs are pinned to them.
