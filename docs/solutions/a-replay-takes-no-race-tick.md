# A replay takes no race tick: what the extras move between ticks shimmers

*13 Dec 2026, from the review of 69b83db, which kept the extras on through the
highlight the game plays as a race ends.*

The extras move on in `afterTick`, which runs on real race ticks only. The
instant replay and the highlight play the recorded cars without a race tick,
so every extra stays at the race's last tick. That is fine for what lies
still (the snow bed, the ruts, the marks). It is not for what is drawn with
motion (`Canvas.moving`, `Canvas.turning`, `Ahead.stretch`): each frame moves
it by the frame's share of a tick, and the share runs 0 to 1 on every replay
tick. So a falling flake dropped a tick's way and jumped back, 19 times a
second, for the whole replay.

What works:

- `Feature.replayTick` is called once a replay tick (`FeatureBridge.replayTick`
  in the INSTANTREPLAY and GAMEHIGHLIGHT branches). An extra whose look is a
  clock's (the weather's fall and splashes are a pattern worked out from the
  tick) moves its clock on there, and says so in `Feature.movesInReplays` for
  those items.
- Everything else is drawn standing still (`FeatureCanvas.still`, velocities
  and turns 0) from a replay tick until the race's next real tick. A piece in
  the air when the race ended hangs there; it no longer shimmers.
- Whatever an extra tells the sound or the files at the race's end must not
  wait for the extras to end: they end at POSTGAMEFADEOUT, after the
  highlight. `Feature.raceFinished` runs as the game catches the highlight
  (the skid zones save their grid there), and `replayTick` silences what a
  replay cannot know (the tyres on the ground).

How to see it: the seam probe (`-Dnfm.motiontest.seams`) only records race
ticks. A debug build that calls the same recording at the end of the
GAMEHIGHLIGHT branch (after the replay camera is placed, or the whole stage
jumps) gives `test/seams.py --kept-only` numbers for the highlight: the
weather's jumps at a seam went from 1,386 to 15.
