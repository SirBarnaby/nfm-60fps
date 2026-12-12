# Proposal

## Why

The owner, 2026-12-12, after a test run: "we're running into temporal issues. For example, NVIDIA physics particles are stuttery across different frames, and raindrops on the car seem to be stuttery, and they have a bad render order. And car headlights and taillights also seem to like lag behind, like the viewport, like they are stuttery a little bit. So we are still having temporal issues. I'm thinking that all physics particles right now seem to be squares, which is maybe not ideal, because I think triangles are a bit quicker to render. And perhaps we should even use a bit different shapes. And maybe rubble from the car's tires could be implemented also as a particle. I'm thinking that the headlights and taillights of a car should brake a little bit harder. Right now they brake quite easily."

No requirement is modified or removed. Realism's "Lights work and break" still holds: the lights still break after hits, it only takes more.

**Measured before the change** (the seam probe, `-Dnfm.motiontest.seams`, kept scene as the card places it, base 1ee8c5e): on night stage 10 in the rain the tail lights' glow jumped up to 4.3 px at every tick, the lamps' glare 3.7 px and the headlights' haze in the rain 20.7 px, while the car under them moved without a seam (0.0 px). Smoke, dust and clods jumped up to 9.7 px, flying debris 2.7 px. The rain crowns on the cars, the glow and the beams were drawn where the car was after the last tick and slid on by its speed: they neither turned with the car nor followed it exactly, and a crown sank into the roof within a tick and popped back. A particle was drawn from where it was a tick ago by its new speed, so it jumped by the change of its speed (gravity, drag) at every tick when run-ahead is off.

## What Changes

- **Lights in the car's own frame.** Each car's patches of light on the road, its red glow, its lamps' glare, the haze of its beams in rain and snow, the halos of its tail lights and their reflections on the wet road are drawn in the car's own frame, so every frame shows them exactly on the car, turning with it, in run-ahead and without, on the card and in software.
- **Raindrops on the cars.** The crowns of rain splashing on a car are drawn in the car's frame on the face they splash on, among the car's own polygons right after that face, so the car's nearer parts hide them.
- **Particles and flying debris without seams.** A particle (smoke, dust, spray, clods, sparks) and a flying piece of debris is drawn from where it was a tick ago to where it is (no run-ahead), or from where it is to where it goes next (run-ahead, smoke from where it was), so nothing jumps at a tick; a clod turns as it moves (no shrinking mid-tick).
- **Shapes.** Clods, chips and grit are irregular triangles most of the time, sometimes four- or five-sided shards, each its own shape; PhysX's pieces are wedges, shards and plates (PhysX convex shapes, so they lie as they look), not boxes.
- **Tyre grit.** A wheel spinning or sliding on loose ground throws grit and small stones back from its tyre in an arc; on tarmac a sliding tyre flings crumbs of rubber. They fly, bounce once and stay where they land (as all pieces do).
- **Tougher lamps.** A lamp end breaks after two hard hits there, or one heavy hit, not after any hard hit.
- **Proof.** The seam probe runs with run-ahead too (`-Dnfm.motiontest.seams.ahead=true`); it measures the lights, the crowns and the particles against the car under them.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `night`: ADDED "Car lights move with their car in every frame".
- `weather`: ADDED "Raindrops on a car stay on it and behind its nearer parts".
- `physx`: ADDED "Pieces move smoothly in every frame", "Pieces and particles come in different shapes".
- `effects`: ADDED "Tyres throw grit".
- `realism`: ADDED "Lights take more to break".

Existing specs touched: night, weather, physx, effects, realism (lights), picture (draw order of the crowns).

## Impact

- `features/RaceView` (a car's frame back from the world), `features/CheckCanvas` (polygons on a car in the world, for checks).
- `features/night/NightLights`, `features/weather/RainLight`, `Reflections`, `WeatherFeature` (crown items).
- `features/Particles`, `features/Strewn` (seamless moves, shapes), `features/physx/PhysWorld` and `PhysxFeature` (convex pieces).
- `features/skidmarks/SkidmarksFeature` (grit), `features/realism/DamageEffects` and `CarState` (lamp hits).
- `GameSparker` seam probe with run-ahead; `test/seams.py` reads the scene's MARK command.
- Libraries looked at: PhysX (already in the game through physx-jni 2.9) cooks convex shapes (`PxTopLevelFunctions.CreateConvexMesh`), so the pieces collide as they are drawn; no other library is needed. The card's kept scene already places polygons on a car (`RetainedScene.CAR`), so nothing new is placed on the card: no shader changes.
