# Proposal

## Why

The owner, 2026-12-10, after the debris round: "1.) Rain and snow on night and even not night: the game is so barely visible with rain. Its too heavy. same with headlights effect. Looks great, but if it wasnt so heavily distracting from the game. 2.) rain streaks on screen dont look the best. 3.) Is snow really 40cm deep atm? Doesnt seem deep at all. 4.) Snow brings a lot of snow objects, all of which render somewhat bad. In front of other objects, they render. Also, skidmarks from behind car dont appear dynamically, they appear slower than the game. Do a performance run and code quality run also, with sonarqube and simplify." And: "Debris was also stuttery."

No requirement is removed. Earlier requirements asked for heavier weather ("Rain looks good and intensive", "Rain and snow have more oomph", "Rain and snow are seen clearly in the car lights: bright, solid and many"); the owner's new words set how far: light enough to race in. They stay, as the new requirement's limit on them. Measured, the snow was not 40 cm: its top on the whole lay 11 cm up when a race started and 27 cm at its cap (only drift crests reached 40 cm).

## What Changes

- **Lighter rain, snow and lights.** The fall covers less of the picture (a near drop 0.42 of its pixels at most, 0.70 before; a flake 0.62, 0.95 before); the drops lit by the lamps a little over half as solid and half as glowing; the beams' haze and the tail lights' halos about half; the headlights' light on the road a fifth lighter; the fog in plain rain and in snow starts farther out; fewer drops land on the screen.
- **Rain on the screen like water on glass.** A running drop goes in fits (caught, it creeps, then slips on); its streak is a faint wet film, darker than the glass, with beads left along it, not a bright line.
- **Snow deep from the start.** The bed's top on the whole lies about 28 cm up when a race starts and 36 cm at its cap, its crests at 40 cm; the berms beside a channel are a little lower, so the trench reads deep without towering.
- **Trails and skidmarks keep up.** A car's newest piece of channel and each wheel's newest piece of trail move on with the car between ticks, and a sliding wheel's skidmark runs on to its tyre, instead of jumping on once a tick (the race runs 19 ticks a second).
- **Berms a car drives through lie flat.** A car cutting across a channel was drawn with the berm standing through its body; the berms it drives through now lie flat.
- **Debris tumbles smoothly.** A flying piece turned a step a tick; it is now shown turning on between ticks.
- **Performance run and code quality run** (SonarQube and /simplify), as the owner asked this round.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `weather`: ADDED "Rain, snow and the lights stay light enough to race in", "Rain runs off the screen like water on glass", "Snow lies deep from the start", "Trails in the snow keep up with the car, and the berms it drives through lie flat".
- `night`: ADDED "The headlights' light on the road is lighter".
- `effects`: ADDED "A skidmark keeps up with its tyre".
- `powerups`: ADDED "Debris in the air turns smoothly".

Existing specs touched: weather, night, effects, powerups, performance, code-health.

## Impact

`Fall`, `RainLight`, `Air`, `Lens`, `NightLights` (looks), `SnowBed`/`SnowField`/`WeatherFeature` (depth), `Snow` and `Ahead` (heads, flattened berms), `MarkRing`/`SkidmarksFeature`, `Strewn`. Looks only: the recorded races do not change.
