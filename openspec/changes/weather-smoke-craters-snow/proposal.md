# Proposal

## Why

The owner's message of 10 Dec 2026 changes one requirement and adds five, all in the owner's own words, so nothing of it waits:
`weather` "No puddles" is MODIFIED (the owner: "Rain should collect + snow" in the explosion holes), and ADDED are
`weather` "The rain in the lights looks right", "Rain and snow collect in craters" and "Snow lies in the world, about forty centimetres deep", and
`powerups` "Explosion smoke is many small, swirling puffs" and "Craters are chunky and compound".

The owner wrote: "Check for general bugs with newer versions of our game. For instance, rain+fog seems to multiply fog
each consecutive game. Also, perhaps make rain look better in the headlights/taillights. Feels a bit weird atm. Also,
enhance smoke particles on explosion. Should be a lot more dynamic. Right now its just wide particles. Should behave a
bit more like usual nvidia phsyx smoke demos. A lot more smoke would be nice, also. Perhaps a lot more+a lot smaller
particles, then. Also, explosion holes are bad. Take as inspiratoin the chunky Red Faction 1 explosion holes. They
should also compound. Rain should collect + snow. Complete work started in the other thread (but do it on this thread),
where snow is supposed to be 100% dynamic and in the world, meaning actual depth in the snow, not just a texture on the
ground. Lets aim for 40cm depth."

Specs touched: weather, powerups.

## What Changes

- **The fog bug.** The stage is loaded on the stage select before the weather is picked there, and the race does not
  load it again, so a race started after picking "Rain and fog" had plain rain's fog, and the other way round: the fog
  changed from one race to the next. Each weather pick now loads the stage again (a fix: "The weather is picked in the
  stage select" already asks for the race to run in the weather shown).
- **Rain in the lights.** A faint warm haze along each lit headlight's beam and a soft red halo at each lit tail light,
  in rain and snow; the lit streaks finer lines that glint unevenly, not an even field of cream spikes; the splash
  crowns on the cars a faint glint at night, not white spikes.
- **Explosion smoke.** Many more, much smaller puffs (thousands for a dynamite stick) moved by a swirling, rising flow:
  a hot column that climbs and rolls over into a mushroom, eddies that curl the cloud, a ring rolling out along the
  ground; the lasting wall of smoke still stands about 800 units across for most of twenty seconds, and cars still
  shove a tunnel through it. Looked at first: GPU smoke demos (NVIDIA Flow, PhysX particles, "curl noise" by Bridson
  et al. 2007) move particles with a divergence-free swirl plus buoyancy; that is done here on the CPU with a cheap
  analytic curl field, as the game's particles are drawn by its own renderer (no fluid library fits it).
- **Chunky craters.** A crater's outline and its bowl are broken into big angular chunks, Red Faction style: a ragged
  rim of thrown-up blocks, terraced faceted walls, chunks of rubble lying on the lip. A blast in or beside a crater
  digs it deeper and wider (they compound), up to a cap. The wheels drive on exactly what is drawn.
- **Rain and snow collect in craters.** In rain, water gathers in a crater's bowl over the race, a dark rippling pool
  that rises to a cap; in snow, snow settles in it as a white floor that rises with the snowfall.
- **Deep snow, finished.** The open tasks of `snow-holes-depth-test` are done here (docs, the gates, its pictures,
  archive), and the snow is checked to lie as a bed in the world at its cap of about 40 cm.
