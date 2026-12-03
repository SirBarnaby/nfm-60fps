# Race state left over from the race before

*3 Dec 2026, from replaying the owner's four races of that afternoon to find the reversing bug.*

## What happened

The owner's races 2, 3 and 4 failed to replay on their own: each differed from its
recording at tick 0, in the race extras' values (`extras[638..]`). Replayed one after
another in the order they were driven, in one run, all four matched.

## The cause

`Craters.clear()`, called when a race starts, set the crater count to 0 but left the
slots (`x`, `z`, `size`) as the last race left them. The slots are part of the race's
state (`Craters.sync`, through `Features.syncRace`), so they went into every tick's
fingerprint. Nothing on the track changed (no crater past the count is read), but a
race's fingerprint depended on whether a race with craters came before it in the same
run of the game. A recording made after such a race can only be checked after it.

## The fix

`clear()` empties the slots as well as the count. `PowerupsCheck` digs a crater, clears,
and checks that every crater value in the race's state is 0 again ("a race starts with
nothing of the last race's craters in its state"); it failed with 4 values left before
the fix.

Recordings made before the fix, after a race that dug craters, carry the old values in
their fingerprints, so the verifier no longer passes them at all: alone they differ at
tick 0 as before, and after the race they followed the fixed game has emptied the slots
the fingerprint still has. They play back in the game as they were driven (playback
replays the inputs; only the verifier compares fingerprints). New recordings replay alone.

A check for every race extra came after it: `RaceStartCheck` (`test\extras-check.ps1
race`) writes something into every value of each race extra's state, sets the race up,
does the same with nothing written, and fails for any value the two set-ups leave
different. With either old fix taken out it fails: 48 values kept with the crater slots
left full, 236 with the powerups' empty slots of 27 Nov left full. It takes every race
extra from `Features`, so one added later is checked too.

## How to apply

- Whatever a race extra keeps in the race's state (`sync(RaceInts)`) must be reset whole
  at the race start, arrays included, not only the counter that says how much is used.
  `test\extras-check.ps1 race` says which extra keeps values, and how many.
- A recording that fails at tick 0 alone but matches after another race points at state
  carried over between races. Replay the races in the order they were driven
  (`-Dnfm.verify=<folder>` plays a folder in name order, in one run) to confirm.
- `-Dnfm.verify.trace=<tick>` writes every named value after that tick, for every race in
  the run; diff two ticks' files to see what a tick changed. Its tick counts from the
  start of the recording, so it runs ahead of the test telemetry's tick (38 ticks in the
  owner's races).
