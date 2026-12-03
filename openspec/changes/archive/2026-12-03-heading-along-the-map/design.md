## Decisions

- **Only out-of-range cosines change.** `Math.max(-1, Math.min(1, cos))` changes nothing in -1 to 1 and keeps NaN (a car standing still, 0/0) as the original has it, so the fix only turns a 0 that should be 180 into 180.
- **Only races with a race extra, recorded in format 11 or later.** `Features.raceTravelCos` asks `raceAny` (a race extra plays) and `rule(HEADING)` (the race goes by format 11's rules). Classic races, the 20 recorded races (format 4) and the owner's races of 3 Dec (format 10) play exactly as recorded.
- **One mechanism for race rules.** Before this, each rule had a flag of its own in `Features`, `RaceLog` and `setUpRace`; now a race plays by a recording format's rules (`Features.playByRules`, `rule`), so this rule is one constant (`HEADING = 11`).
- **Speed.** One clamp per car per tick in the race tick; nothing drawn changes, and the graphics card draws as before.
- **Proof in a real race.** The owner's race 1 of 3 Dec replayed under the new rule first differs at tick 722: a computer car backing slowly along -z has `mxz` 180 instead of 0 (and `CheckPoints.omxz`, which the other drivers aim by); nothing else differs, and by the next state dump (tick 760) the two runs are the same again.
