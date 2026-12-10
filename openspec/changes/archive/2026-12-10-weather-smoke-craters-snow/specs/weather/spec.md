## MODIFIED Requirements

### Requirement: No puddles
Rain SHALL leave no puddles on the ground. In an explosion's crater the rain SHALL collect. (Owner, 2026-12-01: "NO puddles, remove them"; Owner, 2026-12-10: "Rain should collect + snow" in the explosion holes.)

#### Scenario: Check: a crater in the rain
- **WHEN** it rains on a stage with a crater
- **THEN** no puddle lies on the ground, and water gathers in the crater

## ADDED Requirements

### Requirement: The rain in the lights looks right
The rain in the cars' headlights and tail lights SHALL look better than it did on 2026-12-09, when it felt "a bit weird". (Owner, 2026-12-10: "perhaps make rain look better in the headlights/taillights. Feels a bit weird atm.")

#### Scenario: Check: lights in the rain at night
- **WHEN** cars stand in the rain on a night stage, seen from ahead and from behind
- **THEN** the light shows in the wet air along each beam and round each tail light, the lit streaks are fine lines of uneven brightness, and the owner signs it off

### Requirement: Rain and snow collect in craters
Rain and snow SHALL collect in the explosions' craters. (Owner, 2026-12-10: "Rain should collect + snow.")

#### Scenario: Check: a crater in rain and in snow
- **WHEN** a crater is dug in the rain, and another in the snow, and the race goes on
- **THEN** water gathers in the first and snow in the second, deeper as the race goes, up to a cap

### Requirement: Snow lies in the world, about forty centimetres deep
Snow SHALL be fully dynamic and in the world, with actual depth, not a texture on the ground, aiming for 40 cm. (Owner, 2026-12-10: "snow is supposed to be 100% dynamic and in the world, meaning actual depth in the snow, not just a texture on the ground. Lets aim for 40cm depth.")

#### Scenario: Check: the bed's depth
- **WHEN** snow lies at its cap and a car drives through it
- **THEN** the bed stands about 24 units (40 cm) above the ground across the map, the car cuts a trench into it down to its floor, and the owner signs it off
