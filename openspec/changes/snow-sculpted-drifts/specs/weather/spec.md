## ADDED Requirements

### Requirement: Snow is sculpted into tall faceted drifts, as in concept B
In snow the bed SHALL look as concept B (`nfm-lit/round-1212/concepts/concept-B.png`) as closely as the game can draw it: chunky, irregular flat-shaded facets, smaller near the eye; wind-cut drifts with a long gentle slope up from the wind, a sharp crest and a steep blue lee, about a metre high, rising and dying along their length, over broad swells. A look only. (Owner, 2026-12-12: "Attempt to mimic this snow in as much similarity as possible.")

#### Scenario: Check: the drifts' shape and height
- **WHEN** the bed's top is sampled every 8 units across the wind and along it, away from roads, at the snow's cap
- **THEN** each drift rises over at least twice the way it falls; its crest stands at most 66 units (1.1 m) above the ground and the tallest crests at least 50 (concept B's run from about 0.45 to 1.1 m), troughs between 8 and 24; along a crest its height changes by at least a third; and the highest point within 2000 units differs from the lowest by at least 40 units

#### Scenario: Check: chunky facets
- **WHEN** the bed is drawn from a race's chase camera at the snow's cap
- **THEN** the facets within 1500 units of the eye are at most 160 units on a side (concept B's lie about 90 apart there), smaller than those far off, and their corners lie off a regular grid

#### Scenario: Check: beside the concept
- **WHEN** a hidden race in snow at its cap is pictured from the chase camera on stage 1, off the road beside it, and set beside concept B
- **THEN** the picture shows the same parts as the concept: drifts with lit slopes and blue lees across the field, the road lower between chunky windrows, a taller drift in the lee of the road, the car in its mould and shards blowing off the crests; and its snow is in the concept's colours: how much bluer than red and how bright its pixels are, at the middle and at the 90th in a hundred, within 8 of the concept's

### Requirement: The road lies lower than the snow, between chunky windrows
In snow the road's packed snow SHALL lie near the ground, lower than the snow beside it, with a chunky ploughed windrow along each edge (a steep face up from the road, a lumpy crest, a slope to the field) and a drift up to about 1.2 m downwind of the road. A car breaks a windrow; the snowfall builds it again. A look only. (Owner, 2026-12-12: "I also like how the road is lower than the rest of the track, and that its somewhat chunky".)

#### Scenario: Check: across a road
- **WHEN** a race starts in snow at its cap and the snow is sampled across a straight road and 600 units out to both sides
- **THEN** the road's snow lies at most 4 units above the ground, each windrow's crest at least 30 units above the road's snow within 150 units of the edge, its height varying by at least a quarter along the road; on the downwind side the snow 100 to 450 units out stands at least 10 units higher than on the upwind side, its highest at most 78 units (1.3 m)

#### Scenario: Check: through a windrow
- **WHEN** a car drives off the road through a windrow
- **THEN** the windrow is broken where it went through, and the snowfall builds it up again

### Requirement: The whole car moulds deep snow
Where the snow stands higher than a car's body, the car SHALL press its own shape into it, as in concept B: a trench as wide as the body with crisp walls, the wheels' ruts in its floor, the pushed-out snow in berms beside it and before its nose. A look only. (Owner, 2026-12-12: "the car as a model would dynamically deform the snow"; picked concept B.)

#### Scenario: Check: a car through a drift
- **WHEN** a car drives straight through a drift taller than its body, then stops
- **THEN** behind it lies a trench at least as wide as its body down to its underside, with the wheels' ruts lower in its floor, walls rising at least 1 unit per unit across, berms above the snow beside it on both sides, and snow heaped before its nose where it stopped; nowhere does the snow stand inside the car

### Requirement: The wind tears shards off the drifts
In snow the wind SHALL tear small triangle shards of snow off the drifts' crests and drive them downwind low over the field, more in a gust and fewer in a lull, as in concept B; the falling flakes are small triangles too. A look only. (Owner, 2026-12-12: "the snow particles perhaps could be enhanced that are occurring due to the wind"; picked concept B: "The wind tears small triangle shards off the crests".)

#### Scenario: Check: shards in a gust and a lull
- **WHEN** a snow race is drawn in the gustiest and the calmest tenth of two minutes
- **THEN** triangle shards are drawn starting at drifts' crests and moving downwind, at least twice as many in the gust as in the lull, each a triangle; and every falling flake is drawn as a triangle

### Requirement: Snow runs as smoothly as rain
A race in snow SHALL run as smoothly as the same race in rain: the snow SHALL NOT make the game stutter. (Owner, 2026-12-12: "toggling on snow was quite stuttery. And if I put on rain, it immediately did not stutter. So snow is very stuttery right now.")

#### Scenario: Check: garbage and pauses in snow and rain
- **WHEN** the same hidden race is run in snow and in rain and the memory the snow's code allocates and the collector's pauses are recorded
- **THEN** the snow's code allocates under 40 MB in the race, and the snow race has at most a fifth more young collections than the rain race

## MODIFIED Requirements

### Requirement: Snow lies about forty centimetres deep at most, and cars plough through it
Snow SHALL be dynamic and 3D, SHALL accumulate during the race, and SHALL be pressed by what touches it as in real life. Its level lies about 40 cm deep; its wind-cut drifts stand about a metre high, up to about 1.2 m in the lee of a road, as in concept B. It is a look only. (Owner, 2026-12-01; 2026-12-03 about 40 cm; 2026-12-12 picked concept B.)

#### Scenario: Check: the bed at its cap
- **WHEN** snow has fallen until the bed stops growing, and a car drives through it
- **THEN** the bed's level is at most 30 units, no snow stands higher than 78 units (1.3 m), each wheel leaves a rut below the bed's top with snow heaped beside it, and nowhere under the car does the snow stand above its underside

### Requirement: Snow lies as a faceted bed the trails are cut into
Off the road the snow SHALL lie as a faceted bed of white and pale-blue facets reaching far out from the eye, each facet catching the light differently, cut by the wind into drifts as in concept B, and the trails SHALL be cut into it: a floor below its top, walls down to the floor, berms of the pushed-aside snow. A look only. (Owner, 2026-12-02; 2026-12-03; 2026-12-12 picked concept B.)

#### Scenario: Check: the faceted bed and its trails
- **WHEN** a car drives through snow at its cap and the eye looks along its trails from above, from under the ground, and beside a road
- **THEN** hundreds of facets in many shades lie between the ground and the drifts' crests, none nearer the eye than the falling snow, none on the road and none from under the ground; and the trails near the eye are drawn with a floor below the bed's top, berms above it, and their faces turned from the eye left out

### Requirement: Snow stands in banks along the roads, and the road is packed and rutted
In snow the roads SHALL have chunky banks of snow along their edges, and the road SHALL be packed snow with ruts running along it, lower than the snow beside it, as in concept B. It is a look only. (Owner, 2026-12-03, picked "Deep like the picture"; 2026-12-12 picked concept B: "I also like how the road is lower than the rest of the track".)

#### Scenario: Check: banks along the road, and the road packed and rutted
- **WHEN** a race starts in snow and the eye looks along a road, and then a car drives off the road through a bank
- **THEN** banks of snow stand along both edges of the road and none on it, the road is packed snow lower than the bed beside it with ruts running along it, and the car breaks the bank where it goes through, the snowfall building it up again

### Requirement: Snow has depth, as in the first picture
Snow SHALL have real depth, like Forza Horizon 3; concept B (`nfm-lit/round-1212/concepts/concept-B.png`), picked by the owner, now sets the bed's look and colours in place of the first picture, and the cars' marks follow how real snow is pressed. A look only. (Owner, 2026-12-05; 2026-12-10; 2026-12-12 picked concept B.)

#### Scenario: Check: the game beside the picture
- **WHEN** a race in snow at its cap is drawn behind the cars on stage 1's first straight and set beside concept B
- **THEN** the bed lies in wind-cut drifts lit from one side, in the concept's colours but for the sky, which is the stage's own ("Snow keeps each stage's own sky"), and the road lies lower than the bed between chunky windrows

#### Scenario: Check: a car sits in the snow
- **WHEN** a car drives through snow at its cap and is drawn from behind and from the side
- **THEN** the snow in front of its wheels and lower body hides them where it is nearer, and no snow is drawn over the car where the car is in front

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in snow
- **THEN** the snow reads as deep, and the owner signs it off

### Requirement: Snow lies in the world, about forty centimetres deep
Snow SHALL be fully dynamic and in the world, with actual depth, not a texture on the ground: its level about 40 cm, its drifts higher, as in concept B. (Owner, 2026-12-10: "Lets aim for 40cm depth."; 2026-12-12 picked concept B.)

#### Scenario: Check: the bed's depth
- **WHEN** snow lies at its cap and a car drives through it
- **THEN** the bed's level stands about 24 units (40 cm) above the ground across the map, its drifts higher, the car's wheels press ruts into it down to where they stand, and the owner signs it off

### Requirement: Snow lies deep from the start
The snow SHALL read as deep from the start of a race, not only at its cap: its top on the whole at least 16 units (about 27 cm) up when a race starts and at least 21 units (35 cm) at its cap, its crests at most 78 units (1.3 m). (Owner, 2026-12-10: "Doesnt seem deep at all."; 2026-12-12 picked concept B, drifts to about 1.2 m.)

#### Scenario: Check: the bed's top at the start and at the cap
- **WHEN** the bed's height is worked out at the start of a race and at its cap
- **THEN** its top on the whole is at least 16 units up at the start and 21 at the cap, and its crests at most 78

### Requirement: The wind shapes the snow in waves across the map
The bed SHALL have a dynamic height across the whole map, shaped by the wind as waves: ridges across the wind with a long gentle side to the wind and a short steep side away from it, rising and dying along their length. A look only. (Owner, 2026-12-10: "it can be a little bit mimicking the waves"; 2026-12-12 picked concept B.)

#### Scenario: Check: waves across the wind
- **WHEN** the bed's top is sampled along the wind and across it on a race in snow
- **THEN** along the wind it rises and falls in waves, each rising over at least twice the way it falls, by at least a quarter of the bed's depth from trough to crest, and across the wind each crest varies in height along its length; its crests stay at most 78 units (1.3 m) up
