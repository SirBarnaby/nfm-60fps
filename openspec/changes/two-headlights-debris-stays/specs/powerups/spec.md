## ADDED Requirements

### Requirement: Explosions throw debris of the ground they blow up
An explosion SHALL throw pieces of what it blew up, far and wide, as PhysX-like pieces that fly, tumble and land: asphalt on a road, clods and turf on grass, sand and clods on dirt, snow and earth in snow, mud in the rain. (Owner, 2026-12-10: "Enhance the craters from explosions. Think out of the box, how to make it more realistic. Terrain type, which it explodes on? I am thinking, physx particles which throw shit everywhere, when something explodes.")

#### Scenario: Check: four grounds
- **WHEN** a dynamite stick blows up on a road, on grass, on dirt and in snow
- **THEN** each throws at least 120 pieces in that ground's colours (the road's grey, green with earth, the ground's sand, white with earth), some landing over 1,000 units away and some as slabs or clods bigger than the rest

#### Scenario: Check: the owner looks
- **WHEN** the owner blows up sticks on different grounds
- **THEN** the debris reads as that ground thrown everywhere, and the owner signs it off

### Requirement: Every piece that lands stays, and stays cheap
Every piece thrown that lands SHALL stay where it landed for the rest of the race, everywhere: explosion debris, crash debris, clods and PhysX chunks once at rest; a car driving through pieces kicks them on, and they land again. Drawing them stays cheap however many lie. (Owner, 2026-12-10: "And the particles stay. I want all particles to stay, everywhere (and we need to keep it optimized, also).")

#### Scenario: Check: a race of blasts
- **WHEN** 200 sticks blow up across a stage and cars drive through the debris, and then 100,000 pieces lie across the stage
- **THEN** every piece that landed still lies at the end (none is ever taken away, however many lie), pieces a car drove through moved, and finding and placing the pieces of a frame among 100,000 takes at most 0.6 ms more than among none, with at most 3,000 pieces drawn a frame

#### Scenario: Check: everywhere
- **WHEN** debris lies on the flat ground, in a crater, on a road piece and on a ramp, and is looked at in split screen, by the software renderer and by the card
- **THEN** each piece is drawn on what it lies on, in each pane, and none floats or sinks

### Requirement: A crater shows the ground it was dug in
A crater SHALL show the ground it was dug in: on a road broken asphalt round its lip and earth in its bowl, on grass turf torn back, in snow the snow thrown off with earth beneath, and on every ground scorched rays thrown out from it. (Owner, 2026-12-10: "Enhance the craters from explosions. Think out of the box, how to make it more realistic. Terrain type, which it explodes on?")

#### Scenario: Check: a road and grass
- **WHEN** a stick blows up on a road piece and one on grass
- **THEN** the road's crater has slabs of the road's colour round its lip and an earth-coloured bowl, the grass crater green torn edges and an earth bowl, and both have at least six dark rays reaching past the lip
