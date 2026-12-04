## Context

Each fault was found by the harness (seam probe, sound render) on recorded races; each fix is proved with the same harness on the same race, then with the gates.

## Decisions

### Snow thump: squarely and hard, once while ploughing on

- "Hit hard" is the speed squarely into the snow: for a bank the speed along its outward normal, for a drift the speed across its length (`SnowBed.into`). A car racing along a bank or along a drift only grazes it. The line is 150 units a tick (about half a fast car's top speed); a fast car at a slant still thumps.
- A car thumps at most once in 19 ticks (a second): one hit is one thump, though it breaks bank piece after piece.
- The thumps keep their gains. In the owner's snow race: 626 thumps to 106; the busiest 10 s from 122 to 16.
- The extras run on real ticks only (`FeatureBridge.afterTick`), so the per-car tick of the last thump is no race state.

### Sound beds and tyres

Measured on stage 1 and stage 10 in rain and the owner's race in snow, with each layer muted in turn (a debug build's mute list). Levels are cut so the weather is heard under the cars, not over them; the result is checked with the same renders (`test\sound.py`: loudness, time near full scale).

## Speed and drawing

No new drawing. The thump check is a few multiplies per broken drift or bank piece.

## Races stay identical

Nothing here is race state or reads the race's random stream: `test\verify-races.ps1`, rollback 50 and the golden frames show it.
