## 1. Race rules by format

- [x] 1.1 `Features.playByRules`, `rule`, `EVERY_RULE`, `NITROUS_RULES`, `NITROUS_AIR_RULE`, `CRATERS`; `RaceLog.version`; `setUpRace(..., rules)` (414cd8a)

## 2. The way a car goes

- [x] 2.1 `Madness.travelHeading`, the original's line moved out unchanged
- [x] 2.2 `HeadingCheck`: fails on the line as it was (2043 of 4800 speeds the opposite way)
- [x] 2.3 `Features.raceTravelCos`, `FeatureBridge.raceTravelCos`, `HEADING = 11`, `RaceLog.VERSION = 11`; the check passes (none)
- [x] 2.4 The owner's race 1 under the rule: first differs at tick 722, only `car1.physics.mxz` and `race.omxz[1]` (0 to 180)

## 3. Gates

- [x] 3.1 Races 20 matched, golden frames 95 same; rollback 50; looks; extras; the owner's race 1 matches as recorded; sound renders bit for bit; spec check
- [ ] 3.2 On the PC: perf, live test, blind review
