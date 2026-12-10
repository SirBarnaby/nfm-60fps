# Fog that piled up race after race

*10 Dec 2026, from the owner's "rain+fog seems to multiply fog each consecuent game".*

## What happened

In Rain and fog the fog looked thicker every race. Two hidden races in a row
(`nfm.verify`, `nfm.autotest`) kept the same fog values, so nothing was
multiplied.

## The cause

The stage select reads the stage (and so grades its air, `Air.grade`, at
load) before the weather is picked on it, and the race does not read it
again. Picking a weather on the stage select raced with the weather picked
the time before; the next race, with the stage read again, got the right
one. Coming from Rain into Rain and fog the fog jumped from Rain's (from
5,600 units) to Rain and fog's (from 1,800) one race late, which looks like
fog building up.

## The fix

`GameUi.weatherPick` returns whether the weather changed, and the stage
select then reads the stage again (`Phase.LOADSTAGE`). The weather-pick
autotest (`-Dnfm.autotest.weatherpick=down -Dnfm.weather=rain`) now fails
when the race's air is not the weather picked (`FeatureBridge.airWeather`):
before the fix "the stage's air is Rain's, not Rain and fog's", after it ok.

## Lesson

A look that depends on a setting picked in a menu must be checked through
the menu, not with the setting given on the command line: the hidden runs
set the weather before the stage loads and could not see this.
