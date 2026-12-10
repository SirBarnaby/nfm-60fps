## ADDED Requirements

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
