## ADDED Requirements

### Requirement: Rain runs down the screen in streaks
In rain the streaks on the screen SHALL be enhanced: the drops on the screen run and leave streaks behind them. (Owner, 2026-12-10: "enhance rain streaks on the screen (viewport)".)

#### Scenario: Check: at rest and at speed
- **WHEN** the player's car stands in the rain for ten seconds, then drives flat out for ten
- **THEN** running drops leave tapering see-through trails at least four times as long as the drop is wide; at rest they run down; at speed more of them run, faster, and outwards from the middle; and a wiper's pass clears the trails it crosses

#### Scenario: Check: every view
- **WHEN** it rains in the chase view, from the helmet, in split screen, and in windows of 1720x720 and 2560x1080
- **THEN** the streaks are drawn in each, inside their own picture or pane

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in the rain
- **THEN** the streaks on the screen read as rain running off glass, and the owner signs it off

### Requirement: The wipers on the cars are seen again
The windscreen wiper that was visible on the car SHALL be added back. (Owner, 2026-12-10: "add back windscreen wiper that was visible on car previously".)

#### Scenario: Check: seen in every weather
- **WHEN** a car with a windscreen is looked at from ahead of it in the dry (with Damage and heat on), in the rain and in the snow
- **THEN** its wipers are drawn in each, at least twice as thick as before, wiping in the rain and in the snow, and the card's depth test hides none of them (the draw-order probe)

#### Scenario: Check: from the helmet in snow
- **WHEN** the player drives a closed car in the snow, seen from the helmet
- **THEN** the wipers pass over the windscreen and clear the flakes that settled on the screen

#### Scenario: Check: the owner looks
- **WHEN** the owner looks at their car and the others in the rain and in the snow
- **THEN** the wipers are seen as before, and the owner signs it off

### Requirement: The wind carries the snow, and is heard when it does
Snow SHALL be enhanced further: the wind carries the snow and moves the snowfall, and the wind is dynamic, so that when it is heard it happens. (Owner, 2026-12-10: "enhance snow some more. Wind should carry snow a bit, it should move snowfall, and wind should be dynamic so if I hear it then it happens.")

#### Scenario: Check: gusts and lulls over two minutes
- **WHEN** a snow race runs two minutes and the wind's loudness, the flakes' sideways speed and the snow blown off the bed are sampled every tick
- **THEN** the wind rises and falls at least six times; in the calmest tenth of the time it is at most a third as loud as in the gustiest tenth; the flakes move sideways at least three times as fast in the gustiest tenth as in the calmest, and more snow blows off the bed; loudness and sideways speed rise and fall together (correlation 0.9 or more); and the wind's direction veers by 30 degrees or more

#### Scenario: Check: the same every time
- **WHEN** the race is played back, and when rollback takes it back 50 ticks
- **THEN** the wind and what it carries are the same at the same tick, and the 20 recorded races match with the weather on

#### Scenario: Check: the owner looks and listens
- **WHEN** the owner drives a race in the snow with the 3D sound
- **THEN** each time the wind is heard the snow is seen carried by it, and the owner signs it off
