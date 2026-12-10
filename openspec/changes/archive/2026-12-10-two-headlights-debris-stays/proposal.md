# Proposal

## Why

The owner, 2026-12-10, after the night round: "Each car should have 2 headlights, physically, not just 1. Comparing the rain highlights in the tail and front lights, I can see that the amount of raindrops that headlights highlight has lessened. [...] Enhance the craters from explosions. Think out of the box, how to make it more realistic. Terrain type, which it explodes on? I am thinking, physx particles which throw shit everywhere, when something explodes. And the particles stay. I want all particles to stay, everywhere (and we need to keep it optimized, also). Let the other AI also check other features we vibecoded, perhaps it can see some design gaps."

No requirement is modified or removed. Realism's "Debris stays" (up to a cap, the oldest first) still holds: the cap grows.

## What Changes

- **Two headlights.** Each car's night light comes from its two headlamps, each a beam of its own with its own shadows, not one fan from between them.
- **Rain in the lights as full as before.** The drops lit by the player's own lamps are as many as when only the player's car lit the rain (the share every car's light now takes came out of the player's). Each other car has a budget of its own.
- **Debris by terrain, thrown everywhere, staying.** An explosion throws pieces of what it blew up: asphalt chips and slabs on a road, clods and turf on grass, sand and clods on dirt, snow clumps and earth in snow, mud in the rain. They fly far, tumble, land on the ground, in craters and on the stage's pieces, and stay for the rest of the race, as every piece that lands does (crash debris, clods from the wheels, PhysX chunks once at rest). A car driving through pieces kicks them on. All of it is drawn within a budget: one store for the whole race, kept in a grid, only the cells near the eye drawn, the nearest first.
- **Crater by terrain.** A crater on a road shows broken asphalt round its lip and earth in its bowl; on grass, turf torn back; in snow, the snow thrown off and earth beneath; with ejecta rays scorched out across the ground.
- **The other AI's review.** Codex (test\blind-review.ps1 on the PC) reviews the extras made so far against the specs for design gaps; its findings are reported, real bugs fixed.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `night`: ADDED "Each car has two headlights".
- `weather`: ADDED "The rain in the player's lights is as full as when only the player lit it".
- `powerups`: ADDED "Explosions throw debris of the ground they blow up", "Every piece that lands stays, and stays cheap", "A crater shows the ground it was dug in".
- `realism`: MODIFIED "Debris stays": no cap, none is ever taken away (the owner's "I want all particles to stay, everywhere" replaces "up to a cap, with the oldest pieces going first").

Existing specs touched: night, weather, powerups, realism (its debris cap), physx (its chunks stay once at rest), effects.

## Impact

- `features/night/NightLights.java` (fans per lamp), `features/weather/Fall.java` and `RainLight.java` (lit budget per car).
- New `features/Strewn.java` (the race's store of pieces that landed: grid, budgeted drawing, kicks), drawn by the extras' framework (`Features`), fed by `Particles` (kept pieces), `Explosions`, `RealismFeature` (its debris ring goes), `PhysxFeature` (chunks at rest handed over).
- `RaceView`/`FeatureBridge`: each piece's colour and surface, for the terrain under a blast.
- `Explosions` (terrain debris, crater by terrain, rays).
- Libraries looked at: PhysX is already in the game (physx-jni, `PhysWorld`, 160 bodies); it moves the big chunks when its extra is on. Thousands of pieces as PhysX bodies would cost far too much, and PhysX may be missing: the small pieces fly and rest in `Strewn` (its own flight, so a full particle pool never loses one on the way down).
