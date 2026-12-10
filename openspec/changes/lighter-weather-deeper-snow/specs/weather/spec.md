## ADDED Requirements

### Requirement: Rain, snow and the lights stay light enough to race in
Rain and snow, by day and at night, and the cars' lamps lighting them SHALL be light enough that the race reads clearly through them, lighter than on 2026-12-10 and still reading as rain and snow. (Owner, 2026-12-10: "the game is so barely visible with rain. Its too heavy. same with headlights effect. Looks great, but if it wasnt so heavily distracting from the game.")

#### Scenario: Check: lighter than before
- **WHEN** the weather's looks are measured against those of 2026-12-10
- **THEN** a near drop covers at most 0.45 of its pixels (0.70 before) and a near flake at most 0.65 (0.95), the lit drops at most 3 more for their light (7) and glow at most 0.4 (0.8), the beams' haze covers at most 0.08 (0.16) and the tail halos 0.25 (0.42), the fog starts at least 0.85 of the stage's own distance in rain and 0.8 in snow (0.7 and 0.6), and at most 0.75 drops land on the screen a tick at full speed (1.0)

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in the rain by day and at night, and one in the snow
- **THEN** the race reads clearly through the weather and the lights, and the owner signs it off

### Requirement: Rain runs off the screen like water on glass
The drops running on the screen SHALL look like water on glass: a running drop goes in fits, catching and creeping then slipping on, and its streak is a faint wet film with beads left along it, never a bright line. (Owner, 2026-12-10: "rain streaks on screen dont look the best.")

#### Scenario: Check: in fits, a faint film
- **WHEN** rain runs on the screen for ten seconds
- **THEN** some running drops are caught creeping while more slide, the streak's film covers at most 0.2 of its pixels and its beads at most 0.35

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in the rain
- **THEN** the streaks on the screen read as water running off glass, and the owner signs it off

### Requirement: Snow lies deep from the start
The snow SHALL read as about forty centimetres deep from the start of a race, not only at its cap: its top on the whole at least 16 units (about 27 cm) up when a race starts and at least 21 units (35 cm) at its cap, its crests at most 24 units (40 cm). (Owner, 2026-12-10: "Is snow really 40cm deep atm? Doesnt seem deep at all.")

#### Scenario: Check: the bed's top at the start and at the cap
- **WHEN** the bed's height is worked out at the start of a race and at its cap
- **THEN** its top on the whole is at least 16 units up at the start and 21 at the cap, and its crests at most 24

### Requirement: Trails in the snow keep up with the car, and the berms it drives through lie flat
The trench and the wheels' trails a car cuts SHALL reach the car in every frame, not catch up once a tick, and a berm a car drives through SHALL lie flat, never standing through the car. (Owner, 2026-12-10: "skidmarks from behind car dont appear dynamically, they appear slower than the game"; "Snow brings a lot of snow objects, all of which render somewhat bad. In front of other objects, they render.")

#### Scenario: Check: the newest trail moves, a berm crossed lies flat
- **WHEN** a car ploughs a channel, runs on in it, then cuts across its berm
- **THEN** its newest piece of channel is drawn moving with the car between ticks, no berm is flattened while it runs in its channel, and the berms it is over once across are flattened
