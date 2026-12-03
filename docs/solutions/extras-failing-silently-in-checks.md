# An extra that fails in a race fails the race check

*3 Dec 2026, from the deep snow's banks crashing the weather on stages 15 and 16.*

## What happened

Every gate passed on the first deep snow build: 20 races matched with the look extras
on, 228 extras checks passed. Only one thing looked off: the car select's car, checked
after the races, had snow on its roof that the build before did not have.

## The cause

- The banks were kept in arrays of a fixed 4,096 pieces. Stages 15 and 16 need about
  4,300. Laying stopped at the cap, and the last piece laid still said "the next piece
  joins me", so drawing it read past the end of the arrays.
- `Features` caught the exception, logged "weather failed and is off for this race", and
  turned the weather off for the rest of that race, as it should, so the player only
  loses the weather. A failed extra is not ended (its `raceEnded` is not called), so the
  snow it had laid on the cars stayed on them into the car select. That was the only
  trace in the checks.
- A race check only compares the race tick for tick, and the race does not change when a
  look extra fails, so it still "matched".
- In a race check the look extras draw only for the golden frames (4 or 5 a race), so a
  drawing bug shows only if one of those frames looks at it.

## The fixes

- The bank arrays grow with the stage, and when more pieces are in view than are drawn
  the nearest are drawn (`SnowRoads`); a weather check lays 19,200 pieces round a town of
  1,600 roads and checks it.
- `Features` counts every failure of an extra, and a race check prints an `ERROR` line
  for each race one failed in, naming what threw, and exits with 1
  (`RaceSession.Verifier.extrasFailedIn`). Proven on a build with the old cap: the
  stage 15 race reports the `ArrayIndexOutOfBoundsException`.

## How to apply

- Run the races with the extras on and golden frames (`cloud/check.sh looks
  -Dnfm.verify.golden=<frames>`, or `verify-races.ps1 -Features looks`): an `ERROR` line
  is a bug, whatever the match count says.
- When an unrelated picture changes (here the car select), look for the log's
  `[extras] ... failed` lines first.
- A fixed-size list with a silent cap needs every link to the next entry checked at the
  cap, or no cap.
- Still open: a race check draws the extras only for the golden frames; drawing them
  every tick (or every few) would find drawing bugs anywhere along the race.
