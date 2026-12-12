# night Specification

## Purpose

Racing at night: a night mode that turns any stage to night, and the cars' lights at night, every racer's working and casting shadows in their beams. It changes the look, never how the cars drive.

## Requirements

### Requirement: Night mode
The game SHALL have a night mode: with it on, a stage is raced at night, dark as the game's own night stages are, with the cars' lamps lit. It is picked inside the game and is off until picked. (Owner, 2026-12-10: "work a bit for a night mode".)

#### Scenario: Check: a day stage at night
- **WHEN** stage 1 is loaded by day and then with night mode on
- **THEN** at night its sky, ground and fog are at most a third as bright, the cars' lamps are lit and the stars are out; stages 10 and 14, night already, look the same with it on or off; and the 20 recorded races match tick for tick with it on

#### Scenario: Check: picking it
- **WHEN** the player turns it on in the settings, with `-Dnfm.night`, in the developer console, and on the stage select (the key K, a click, a controller's top face button)
- **THEN** the stage select shows the stage at night and says so, the race is run at night, the choice is kept for the next start, the weather pick's up and down do what they did, and a hidden test run has it off unless asked

#### Scenario: Check: everywhere
- **WHEN** every stage is loaded at night, in split screen, by the software renderer and the card, in windows of 1720x720 and 2560x1080, and a race is quit and day picked again
- **THEN** each loads and is drawn at night with nothing missing, and the day is back when day is picked

#### Scenario: Check: the owner looks
- **WHEN** the owner races a day stage at night, dry, in the rain and in the snow
- **THEN** it reads as night, and the owner signs it off

### Requirement: Every racer's lights work
All racers SHALL have functional lights, not just the player: when the lamps are lit, each car's headlights light the road ahead of it and its tail lights glow behind it, and the rain and snow in the lights are shown for the other racers as for the player. (Owner, 2026-12-10: "all racers should get functional lights. Not just me.")

#### Scenario: Check: seven cars at night in the dry
- **WHEN** the seven cars stand on a night stage in dry weather
- **THEN** a patch of light lies on the ground ahead of each, brightest near the car and faded out by 1,400 units, and a red one behind each, brighter while it brakes; a car whose lamps are broken, or that is wasted, lights nothing; and by day none is lit

#### Scenario: Check: no car is favoured
- **WHEN** it rains at night and five cars stand within 2,000 units of the eye
- **THEN** every car's beams light the rain, the least lit of them with no less than half as many lit drops as the player's

#### Scenario: Check: everywhere
- **WHEN** the lights are looked at on the night stages 10 and 14 and in night mode, in split screen, by the software renderer and by the card
- **THEN** every car's lights are drawn in each, each pane from its own eye

#### Scenario: Check: the owner looks
- **WHEN** the owner races at night among the other cars
- **THEN** every racer's lights are seen working, and the owner signs it off

### Requirement: Headlights cast dynamic shadows
Headlights SHALL cast dynamic shadows: what stands in a headlight's beam casts a shadow in its light that moves as the cars move. (Owner, 2026-12-10: "dynamic shadows from headlights".)

#### Scenario: Check: a car in a beam
- **WHEN** a car stands 400 units ahead of another's lit headlights at night, and then moves aside
- **THEN** the light on the ground stops at the car in the directions it blocks and carries on beside it, the car's side turned to the lamps is brighter than its far side, and the shadow has moved with the car by the next tick

#### Scenario: Check: a wall in a beam
- **WHEN** a wall of the stage stands across a beam
- **THEN** no light lies on the ground beyond the wall

#### Scenario: Check: the owner looks
- **WHEN** the owner follows and is followed by other cars at night
- **THEN** the shadows in the beams move with the cars, and the owner signs it off

### Requirement: Each car has two headlights
Each car SHALL light the road from its two headlamps, physically two lights, each with its own beam and the shadows in it, not one light from between them. (Owner, 2026-12-10: "Each car should have 2 headlights, physically, not just 1.")

#### Scenario: Check: two beams
- **WHEN** a car stands with its lamps lit at night on the flat ground
- **THEN** two patches of light start at its two headlamps, one from each, overlapping ahead; and a pole standing in front of one lamp leaves a shadow in that lamp's light while the other lamp's light still lies beside it

#### Scenario: Check: the owner looks
- **WHEN** the owner races at night
- **THEN** every car is seen with two headlights, and the owner signs it off

### Requirement: The headlights' light on the road is lighter
The light the headlights lay on the road at night SHALL be lighter than on 2026-12-10, so it does not pull the eye from the race, still fading out band by band. (Owner, 2026-12-10: the headlights effect "Looks great, but if it wasnt so heavily distracting from the game.")

#### Scenario: Check: the bands of light
- **WHEN** a headlight's bands of light on the road are measured
- **THEN** the nearest covers at most 0.35 of its pixels (0.42 before) and each farther one less than the one before

### Requirement: Car lights move with their car in every frame
A car's headlights and tail lights, and the light they make, SHALL stay on the car in every frame between the race's ticks, turning with it, never lagging behind it or catching up once a tick. (Owner, 2026-12-12: "car headlights and taillights also seem to like lag behind, like the viewport, like they are stuttery a little bit. So we are still having temporal issues.")

#### Scenario: Check: no seam at a tick
- **WHEN** a night race in the rain is probed at 8 moments through each of 40 ticks (`-Dnfm.motiontest.seams`), without run-ahead and with it
- **THEN** no light's polygon whose shape the tick leaves as it was jumps more than 2 pixels from where the last tick left it while the car under it does not jump, and with run-ahead none jumps more than the car itself does where run-ahead's guess missed

#### Scenario: Check: the lights turn with the car
- **WHEN** a car turns between two ticks with its lamps lit
- **THEN** its patches of light, glow, glare and beams are drawn in the car's own frame, so at every moment between the ticks they lie where the car's lamps point
