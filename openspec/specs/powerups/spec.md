# Powerups

## Purpose
Powerups on the maps, with their own sounds, and explosions in a stylised look that suits the old game. They change races, so they come after 1.0 (see Release 1.0).

## Requirements

### Requirement: Powerups spawn on the maps, with a pickup sound and a hum
Powerups SHALL spawn on the maps. Picking one up SHALL play a sound effect, and while a car holds one it SHALL make a passive humming sound that depends on the powerup. (Owner, 2026-11-23, extras brief.)

#### Scenario: Check: pickup
- **WHEN** a car drives through a powerup
- **THEN** the pickup sound plays once, and that powerup's own hum plays from the car until the powerup is used

### Requirement: Nitrous
Nitrous SHALL be one of the powerups. (Owner, 2026-11-23, extras brief.)

#### Scenario: Check: nitrous
- **WHEN** a car holding nitrous uses it
- **THEN** the car gets a burst of speed

### Requirement: Dynamite
Dynamite SHALL be one of the powerups: 2 seconds after it is picked up, the car throws one dynamite stick forwards. When the stick blows up, the map SHALL deform a bit. (Owner, 2026-11-23, extras brief.)

#### Scenario: Check: throw timing
- **WHEN** a car picks up dynamite
- **THEN** one stick leaves the car, forwards, 2 seconds later

#### Scenario: Check: the map deforms
- **WHEN** the stick blows up
- **THEN** the ground where it blew up is dented afterwards

### Requirement: Stylised explosions
Explosions SHALL be stylised to suit the game's old look, using dithering. An explosion SHALL spawn a cloud of smoke, which may be physics-based (like CS2's), and the screen SHALL flash bright for 1 to 2 frames. (Owner, 2026-11-23, extras brief.)

#### Scenario: Check: an explosion
- **WHEN** a dynamite stick explodes
- **THEN** 1 or 2 drawn frames are flashed bright, the fireball and smoke are drawn dithered, and a smoke cloud stays for a while

### Requirement: Bomb is the third powerup
The third powerup SHALL be a bomb, instead of the magnet: a standard bomb-looking bomb. Driving onto it makes a bang, does around 30% damage and throws the car around slightly. (Owner, 2026-11-26.)

#### Scenario: Check: driving onto a bomb
- **WHEN** a car drives onto a bomb
- **THEN** there is a bang, the car takes around 30% damage and is thrown around slightly

### Requirement: The bomb is dropped behind the car
The bomb SHALL be picked up like nitro. When the driver presses the powerup key it SHALL land on the road behind the car, and any car that drives onto it SHALL get the bang. (Owner, 2026-11-26: picked "You drop it behind you" of three ways.)

#### Scenario: Check: dropping a bomb
- **WHEN** a car that holds a bomb presses the powerup key
- **THEN** the bomb lies on the road behind that car, and the next car that drives onto it gets the bang

### Requirement: Powerups are rare
Powerups SHALL be about 4 times more rare than in the first build (three boxes at each checkpoint, back after 4 seconds). (Owner, 2026-11-26.)

#### Scenario: Check: a race with powerups
- **WHEN** cars race a stage with powerups on
- **THEN** about a quarter as many powerups are picked up as in the first build on the same stage

### Requirement: Two nitros that overlap burn red
If a car launches a nitro, immediately collects another and launches it while the first still burns, the flame SHALL become red instead of blue, and a bit bigger. (Owner, 2026-11-26.)

#### Scenario: Check: overlapping nitros
- **WHEN** a car uses a nitro while its last one still burns
- **THEN** its flame is red and a bit bigger for as long as the two overlap, and blue again when only one burns

### Requirement: Nitro degrades the handling
While nitro burns, the car's handling SHALL be degraded: it is more slippery. (Owner, 2026-11-26.)

#### Scenario: Check: a corner on nitro
- **WHEN** a car takes the same corner with and without nitro burning
- **THEN** it slides more with the nitro

### Requirement: Nitro sounds different in the air and doubled
A nitro used in mid-air SHALL shift its sound slightly toward an afterburner. With ground or air, single or double, there are four sounds. (Owner, 2026-11-26.)

#### Scenario: Check: the four nitros
- **WHEN** a nitro burns on the ground, in the air, doubled on the ground and doubled in the air
- **THEN** each of the four sounds different, and the two in the air sound more like an afterburner

### Requirement: Dynamite aims slightly at the nearest enemy
Dynamite SHALL still be thrown after 2 seconds, but SHALL slightly auto-aim toward the nearest enemy: a couple of degrees. The player must still use their handling to aim it properly. (Owner, 2026-11-26.)

#### Scenario: Check: an enemy a little to one side
- **WHEN** a car throws dynamite with an enemy a few degrees off its nose
- **THEN** the stick leaves turned toward that enemy by a couple of degrees at most, and with the enemy far to one side it still misses

### Requirement: Every explosion leaves dynamic smoke
Explosions of all sorts SHALL leave smoke clouds, which react to the environment and to the cars that drive through them (dynamic smoke). (Owner, 2026-11-26.)

#### Scenario: Check: driving through the smoke
- **WHEN** a car drives through the cloud an explosion left
- **THEN** the smoke is pushed aside and along by the car, and the cloud drifts and settles with the surroundings

### Requirement: Wasted cars can explode
A new setting SHALL make a wasted car, instead of only being on fire, light on fire and then explode a couple of seconds later. This explosion SHALL deform the map as well. (Owner, 2026-11-26.)

#### Scenario: Check: a car is wasted with the setting on
- **WHEN** a car is wasted
- **THEN** it burns for a couple of seconds, then explodes, and the ground where it blew up is dented afterwards

#### Scenario: Check: the setting off
- **WHEN** a car is wasted with the setting off
- **THEN** it burns as it always did and does not explode

### Requirement: No new sound effects for wrecking cars
Wrecking a car SHALL NOT have new sound effects. (Owner, 2026-11-27: "there are new soundeffects now? For wrecking people? We dont need that.")

#### Scenario: Check: a wreck explodes
- **WHEN** a car is wasted with exploding wrecks on, and explodes
- **THEN** no sound effect is played for it beyond what a wasted car always sounded like

### Requirement: An exploding wreck hurts like a small dynamite
The explosion of a wasted car SHALL push the cars close to the wreck and do some damage to them, like a small dynamite, besides denting the ground. (Owner, 2026-11-26: picked "Yes, like a small dynamite".)

#### Scenario: Check: a car next to an exploding wreck
- **WHEN** a wreck explodes with another car close to it
- **THEN** that car is pushed away and takes some damage, less than from a dynamite stick, and a car far from the wreck is untouched

### Requirement: Explosions leave big craters
Explosions SHALL deform the ground, leaving craters about four times larger than before. (Owner, 2026-12-01.)

#### Scenario: Check: a dynamite stick and a bomb
- **WHEN** a dynamite stick explodes on the ground, and a bomb bangs under a car
- **THEN** each leaves a crater, the stick's scorch reaching 400 units out (it was 200)

### Requirement: Craters are real bowls the cars drive in
A crater SHALL be a real bowl the cars drive in: dynamite on flat ground digs one about 100 deep and 600 across in a lip about 25 high (a bomb's half that, a wreck's three quarters). A slow car dips in and climbs out; a fast one is thrown up as off a ramp. It is drawn where the wheels find it, is part of the race, and the computer drivers steer round it. None on raised roads, ramps or roofs; smaller beside a wall. (Owner, 2026-12-02, picked "A: a real bowl the car drops into".)

#### Scenario: Check: the bowl and the wheels
- **WHEN** a dynamite stick blows up on the flat ground
- **THEN** the ground the wheels find is 100 lower at the crater's middle, level at its mouth 280 out, 25 higher on its crest 350 out and level again past 440, and every corner drawn of the bowl and the lip lies on that ground

#### Scenario: Check: where a crater is dug
- **WHEN** an explosion goes off on a raised road, in a race recorded before 2026-12-02, 200 from a wall and 100 from one
- **THEN** no crater on the raised road or in the old race, a smaller one 200 from the wall and none 100 from it

#### Scenario: Check: part of the race
- **WHEN** the race is saved, a crater dug and the race restored
- **THEN** the crater is gone again, and the recorded races without powerups play exactly as before

#### Scenario: Check: the computer drivers
- **WHEN** a crater lies in a computer driver's way, beside it or behind it
- **THEN** it steers to pass wide of the crater's lip ahead, and holds its way for one beside or behind it

#### Scenario: Check: driving in (hidden runs, `cloud/crater-drive.sh`)
- **WHEN** a car coasts slowly into a crater, and another drives into one flat out
- **THEN** the slow car sinks at least 60 into the bowl and climbs out, and the fast one is thrown at least 60 up off the far wall

### Requirement: Explosion smoke stands like a wall
Explosion smoke SHALL be much stronger and wider, physically present like smoke in CS:GO, and moved by driving through it. (Owner, 2026-12-01.)

#### Scenario: Check: the cloud
- **WHEN** a dynamite stick explodes and a car drives through the cloud seconds later
- **THEN** a thick cloud about 800 units across stands for most of twenty seconds, and the car shoves a tunnel through it

### Requirement: Explosion smoke is many small, swirling puffs
An explosion's smoke SHALL be a lot more dynamic, behaving more like the usual NVIDIA PhysX smoke demos: a lot more smoke, made of a lot more and a lot smaller particles, not a few wide ones. (Owner, 2026-12-10: "enhance smoke particles on explosion. Should be a lot more dynamic. Right now its just wide particles. Should behave a bit more like usual nvidia phsyx smoke demos. A lot more smoke would be nice, also. Perhaps a lot more+a lot smaller particles, then.")

#### Scenario: Check: the smoke of a dynamite stick
- **WHEN** a dynamite stick explodes and its smoke is followed for twenty seconds
- **THEN** it is made of several times as many puffs as before, each much smaller, which rise, curl and roll rather than drift as one, and the owner signs it off

### Requirement: Craters are chunky and compound
The explosions' holes SHALL be chunky, taking as inspiration the chunky explosion holes of Red Faction 1, and SHALL compound: a blast where there is a hole already makes it bigger. (Owner, 2026-12-10: "explosion holes are bad. Take as inspiratoin the chunky Red Faction 1 explosion holes. They should also compound.")

#### Scenario: Check: one blast and then another
- **WHEN** a dynamite stick digs a crater, and a second one blows up in it
- **THEN** the crater is drawn in big angular chunks with rubble on its rim, the wheels find the ground where it is drawn, the second blast leaves it deeper and wider than one, and the owner signs it off
