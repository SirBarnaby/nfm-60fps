## ADDED Requirements

### Requirement: Wheels press the snow, the body only where it is lower
The snow SHALL be marked by what touches it: each wheel on the ground presses its own rut, deeper and wider the more weight is on it, none while in the air; the body only where its underside is lower than the snow, down to its own height; a drifting car pushes a small, realistic hill to the outside of its slide. A look only. (Owner, 2026-12-10: "The only thing that leaves like snow marks might be the wheels [...] If you drift in snow, then it can leave like a little hill".)

#### Scenario: Check: a rut per wheel, by its load
- **WHEN** a car drives straight through snow at its cap, then corners hard, then jumps and lands
- **THEN** each wheel leaves its own rut, one rut a tyre wide per wheel and no channel as wide as the body; the ruts of the outside wheels in the corner and of the landing are deeper or wider than those of a straight run; no rut lies where the wheels were in the air

#### Scenario: Check: the body only where it is lower
- **WHEN** a car with a low underside and one with a high underside stand in snow at its cap
- **THEN** under each the snow's top lies at or below its underside everywhere, the low car's floor scrapes the snow between its ruts to its own height and the high car's leaves it as it was

#### Scenario: Check: a little hill outside a drift
- **WHEN** a car slides sideways through snow
- **THEN** a hill of snow at most a third of the bed's depth high builds up on the outside of the slide, higher than beside a straight run

### Requirement: Ruts and heaps in the snow are smooth
The ruts, heaps and hills the cars leave SHALL look like snow, smooth and rounded, never choppy: no blocks, no steps along a rut, and no pieces that jump on once a tick. (Owner, 2026-12-10: "snow trenches left by the car driving, they are very choppy. It's as if they don't look like snow [...] So it needs to become 100% more dynamic. Think of a different system".)

#### Scenario: Check: no steps along a rut
- **WHEN** a car drives a curve through snow and its rut is sampled along its middle every 6 units
- **THEN** the rut's floor changes by at most 2 units from one sample to the next and its walls rise smoothly from the floor to the bed, with no step of more than a third of the bed's depth between neighbouring points of the surface

#### Scenario: Check: the other AI looks
- **WHEN** pictures of cars driving, cornering, drifting and landing in snow are shown to the other AI with the question whether the snow looks realistic
- **THEN** its answer is given in the report, and anything it finds unrealistic is fixed or reported

### Requirement: The wind shapes the snow in waves across the map
The bed SHALL have a dynamic height across the whole map, shaped by the wind as waves, as wind-blown snow lies on the ground: ridges across the wind with a long gentle side to the wind and a short steep side away from it, rising and dying along their length. It is a look only. (Owner, 2026-12-10: "What I want also is a bit of a dynamic height on snow across the map. So if wind carries snow, then it can be a little bit mimicking the waves, the pattern that is on the ground.")

#### Scenario: Check: waves across the wind
- **WHEN** the bed's top is sampled along the wind and across it on a race in snow
- **THEN** along the wind it rises and falls in waves, each rising over at least twice the way it falls, by at least a quarter of the bed's depth from trough to crest, and across the wind each crest varies in height along its length; its crests stay at most 24 units (40 cm) up

### Requirement: Snow lies on ramps and obstacles
In snow, snow SHALL lie on every upward-facing face of the stage, ramps and the tops of obstacles included, as much as on level ground where it is nearly level and less the steeper it is. (Owner, 2026-12-10: "Some obstacles don't have like a good snow cover on them, for example, some ramps".)

#### Scenario: Check: a ramp in the snow
- **WHEN** a stage with ramps is drawn in snow
- **THEN** a ramp's upper face sloped up to 30 degrees is covered as fully as a level road, a steeper face less, and a wall's side not at all

### Requirement: The stage's far land and pieces suit the weather
In snow and in rain the stage's background (its far hills), its ground and the colours of its pieces SHALL suit the weather, so no stage keeps a colour that looks out of place with it: in snow cold and snowy, in rain darker and greyer. (Owner, 2026-12-10: "some maps have a sort of a background and terrain color which does not coincide well with rain or like snow, makes it look weird. So fix that also.")

#### Scenario: Check: the far hills and the pieces in the weather
- **WHEN** a stage with warm-coloured hills, ground and pieces is loaded in snow and in rain
- **THEN** in snow its far hills are pale and cold, nearer white than their own colour, and its pieces' sides are cooler than their own colour; in rain the hills, the ground and the pieces are darker and greyer than their own colour; dry weather leaves them as they were
## MODIFIED Requirements

### Requirement: Snow lies about forty centimetres deep at most, and cars plough through it
Snow SHALL be dynamic and 3D, SHALL accumulate during the race up to about 40 cm visually, and SHALL be pressed by what touches it as in real life: a rut per wheel, and the body only where its underside is lower than the snow (see "Wheels press the snow, the body only where it is lower"). It is a look only: the cars drive as on dry ground. (Owner, 2026-12-01; 2026-12-03 lifted the cap to about 40 cm; 2026-12-10: "The only thing that leaves like snow marks might be the wheels".)

#### Scenario: Check: the bed at its cap
- **WHEN** snow has fallen until the bed stops growing, and a car drives through it
- **THEN** the bed is at most 24 units deep (40 cm at 60 units a metre), each wheel leaves a rut below the bed's top with soft heaps beside it, and nowhere under the car does the snow stand above its underside

### Requirement: Snow has depth, as in the first picture
Snow SHALL have real depth, like Forza Horizon 3; the first picture the owner was shown (`nfm-lit/weather-1202/variants/snow-A-deep-bed.png`) sets the bed's look and colours, and the cars' marks follow how real snow is pressed, not its chunky trench. It is a look only. (Owner, 2026-12-05: "Try to make it 1:1"; 2026-12-10: "they are very choppy [...] Think of a different system".)

#### Scenario: Check: the game beside the picture
- **WHEN** a race in snow at its cap is drawn behind the cars on stage 1's first straight, at the picture's size, and set beside the picture
- **THEN** the bed lies in wind-cut drifts lit from one side, in the picture's colours but for the sky, which is the stage's own ("Snow keeps each stage's own sky"), and the road's snow meets the bed with no seam

#### Scenario: Check: a car sits in the snow
- **WHEN** a car drives through snow at its cap and is drawn from behind and from the side
- **THEN** the snow in front of its wheels and lower body hides them where it is nearer, and no snow is drawn over the car where the car is in front

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in snow
- **THEN** the snow reads as deep, and the owner signs it off

### Requirement: Snow lies in the world, about forty centimetres deep
Snow SHALL be fully dynamic and in the world, with actual depth, not a texture on the ground, aiming for 40 cm. (Owner, 2026-12-10: "snow is supposed to be 100% dynamic and in the world, meaning actual depth in the snow, not just a texture on the ground. Lets aim for 40cm depth.")

#### Scenario: Check: the bed's depth
- **WHEN** snow lies at its cap and a car drives through it
- **THEN** the bed stands about 24 units (40 cm) above the ground across the map, the car's wheels press ruts into it down to where they stand, and the owner signs it off

### Requirement: Trails in the snow keep up with the car, and the berms it drives through lie flat
The ruts a car presses SHALL reach the car in every frame, not catch up once a tick, and snow a car drives over SHALL never stand through it. (Owner, 2026-12-10: "skidmarks from behind car dont appear dynamically, they appear slower than the game"; "Snow brings a lot of snow objects, all of which render somewhat bad. In front of other objects, they render.")

#### Scenario: Check: the newest trail moves, a berm crossed lies flat
- **WHEN** a car drives through snow at speed, then across another car's ruts and heaps
- **THEN** in every frame the snow is pressed under each wheel and under any part of the body lower than the snow, and no heap stands through the car
