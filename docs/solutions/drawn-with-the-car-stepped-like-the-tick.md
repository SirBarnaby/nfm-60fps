# Drawn with the car, stepped like the tick

*12 Dec 2026, from the owner's report after a test run: physics particles "stuttery across different frames", raindrops on the car "stuttery" with "a bad render order", and the headlights and tail lights "lag behind, like the viewport". Found with the seam probe (`finding-faults-between-ticks.md`) and `SmoothCheck`.*

## The lesson

Between two ticks a thing must be placed the way whatever it belongs to is placed. A light worked out in the world at the tick's pose and moved in a straight line drifts off a car whose body is placed by its turning pose; a particle drawn ahead from its speed drifts off where the next tick will really put it. Both meet the right place only at the tick, so they jump there: a stutter at the tick rate however fast the frames come.

## Lights and rain on a car: draw them in the car's frame

- The fans, tail light discs, glare, beam haze, wet-road glints and the rain's crowns were worked out once a tick in the world and kept as moving points. The car body between ticks is placed from its pose (place and three angles), so at a corner or over a bump the two parted by up to 30 pixels and snapped back at each tick (stage 1 at night in rain, ticks 200 to 240: glare 29.5 px, tail glow 29.2, haze 30.0).
- `CarFrame` turns the tick's world points into the car's own frame once; `Canvas.onBody` places them as the car's own corners are placed, `Canvas.onGround` does the same across and along but keeps them at the ground's height. The same numbers fell to 0.3, 1.3 and 1.0 px. A crown queued among the car's polygons (`DrawQueue.within`) is sorted with them, which fixed the render order too.
- With run-ahead the frames are drawn from a predicted tick; where the car's own body jumps because the prediction missed, what rides on it jumps with it (glare 6.1 px, haze p99 7.9). That is the car's run-ahead miss, not the light's.

## Particles: ask the tick's own step where it will be

- A particle drawn ahead was moved by its speed. The tick then also drifts it to its wander, drags it, adds wind, lands and bounces it: the frame before the tick and the frame after disagreed by up to 6.8 px.
- `Particles.step` works out the next tick's place, speed and drift without writing them; the tick writes them, a frame ahead reads them. Without run-ahead the frames go from where the last tick left the particle (`last*`) to where it is. Both now meet at every seam (realism particles 4.8 to 0.0 px, spray p99 3.6 to 0.0).
- **A shape that depends on a speed or on the eye changes at the seam.** A spark's streak follows its velocity, which changes at every tick: give each corner its own move, from the streak at this end of the tick to the streak at the other (6.59 px to 0). A shape facing the eye needs the eye at each end; the first frame of a check has no earlier eye, so the check queues one at the tick's start first.
- **A chip turned to face the eye flips when the eye passes it.** Flung chips now turn about their own level axis, across the throw, whatever the eye does (0.779 to 0).

## Shapes in PhysX

- PhysX cooks a convex mesh once (`PxConvexMeshDesc` with `eCOMPUTE_CONVEX`, then `CreateConvexMesh`) and scales it per piece with `PxMeshScale`: one wedge, one shard and one plate serve every piece.
- A wedge can come to rest balanced on an edge: PhysX's default sleep threshold put it to sleep while it still tipped. `setSleepThreshold(0.005)` lets it fall onto a face.
- Which faces face the eye: the face's normal must be normalised before its signed distance to the eye is compared, or a big face wins over a near one.
- Pieces thrown together land on each other: a piece at rest has its lowest corner on the ground or no higher than the thickest piece above it (lying on another), not every piece flat on the ground.

## Tyre grit

- A grain's life must outlast its flight: life = 2 x up / gravity + 4 to 10 ticks, or grains vanish in the air.
- Crumbs of rubber must stay dark: scale the rubber's colour by 0.8 to 1.5 of the dark tread, not of the ground.

## What is still there, and is not this change's

- "weather fall": drops that wrap round the eye's box jump 28 px at a tick, as on the base commit.
- 18 px "untagged" jumps: the game's own dust (8 corners, light cyan), left as the original look.
