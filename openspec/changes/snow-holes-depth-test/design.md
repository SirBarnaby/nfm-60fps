# Design

## Context

See proposal.md for why. What shapes the approach:

- The game draws in painter's order: whole things (a stage piece, a car, a puff) far to near by one distance each, and each thing's polygons as the game sorts them. The software renderer (Java2D) fills them in that order; the hidden test runs and the golden frames use it.
- The card draws a race from the kept scene (`RetainedScene` → `ProjectedScene`), placing its points per frame in `Shaders.PROJECTED_VS`. Every vertex gets z = 0; the scene target's D24S8 buffer is used only for the stencil that fills polygons crossing themselves (even-odd fans). The transient path (menus, a frame drawn before its scene is built) places corners on the CPU.
- The game's projection is a perspective one, `sx = cx + focus (x - cx) / z`, so `cz / z` changes evenly across the screen over any flat polygon: it can be a depth the card interpolates exactly. Corners nearer than `cz` (50) are placed clamped (`max(z, cz)`), as the game places them.
- The draw-order probe (`test/order.py`) treats a polygon as having depth when every corner names a placed point that is not a sky or ground band's edge (`RetainedScene.writeDepths`), and leaves out polygons reaching nearer than 50. Its tolerance is 1% and a unit.
- The snow's trench pieces (`Snow`) are four-cornered pieces that share their end corners with the next. The floor runs from 2 units in from one edge to 2 in from the other; the berm blocks' inner walls stand 2 in from the edge and lean out, crossing the bed's level 1 to 3 units outside the edge. The bed (`SnowField`) is drawn first, the trench after it, over it.

## Goals / Non-Goals

**Goals:**
- No bed under a trench or a wheel's cut, in both renderers, with no pixel of the stage showing through a seam.
- On the card, in a race, nothing is drawn over a surface nearer than it by more than the probe's tolerance.
- The probe can work out the card's picture, so the Check measures what the player sees.

**Non-Goals:**
- A depth test in the software renderer (Java2D has none; a per-pixel buffer in Java would cost the hidden runs and the golden frames would change). It keeps the game's own order.
- A depth test on the transient path (menus, the car select's car, a fallback frame).
- Changing how anything is placed or coloured: the card's picture differs from the software picture only where the test hides a farther pixel.

## Decisions

1. **Holes cut per frame from the bed's triangles, crack-free.** Each channel piece drawn as a cut (within `RELIEF`) and each wheel's cut into the bed (within `WHEEL_RELIEF`, not pressed into a channel floor) cuts its outline out of the bed's facets, widened 4 units to each side under the walls, so the walls stand clear of the bed from the floor up. The prototype's tiling is kept: the part of a triangle under the hole by clipping, each crossing worked out from the edge's lesser corner so the triangle across the edge gets it to the bit, and the rest tiled from corners alone (no T-junction, so no 1-px crack in the software picture). *Alternative:* the bed's own grid with holes as missing cells (rejected: cells are 100+ units, trenches 40). *Alternative:* a stencil mask on the card (rejected: the software picture keeps the cuts painted over the bed).
2. **The trench made seamless by a floor under its walls and a backing.** The floor reaches the edge lines (under the walls' feet), so wall and floor overlap instead of meeting at a line. A backing quad per holed piece at the grooves' bottom (half a unit over the ground), a unit wider than the hole, in the floor's colour, is drawn just before the bed's facets: any pixel left between the trench's parts shows floor, not the stage. *Alternative:* sharing every vertex between the floor, the grooves and the blocks of neighbouring pieces (rejected: the grooves' shares and the blocks' joints differ per piece by design; the backing covers every case).
3. **Open ends closed by a face.** Where a run of holed pieces starts or stops (a trail's start, where a car stopped ploughing, the head piece's front at the car's nose, the last piece before the flat marks farther out), a face of snow across the trench from the floor up to the bed's top, in the trench's blue, turned to the eye or left out. Ends are found by matching edge keys (the corners' float bits) between pieces, as the prototype did.
4. **The trench reaches the car's nose.** The head piece runs from the trail's last piece to the car's front (`CarShape.maxZ` along its heading), so the body stands in the hole and the face at the nose is the snow it pushes.
5. **Depth on the card by a pre-pass with the probe's tolerance.** `PROJECTED_VS` gives each corner `SV_Position.z = cz / max(z, cz)` (reversed: 1 nearest, 0 farthest; exact across a flat polygon). Per scene, the draws are submitted twice: first a depth-only pass (`DEPTH_FS`: no colour, test GREATER, writes `SV_DepthLessEqual = cz z' / (1.01 cz + z')` with `z' = SV_Position.z`, the nearest surface pushed back by 1% and a unit), then the game's order with test GEQUAL and no depth write. A pixel is drawn exactly when `z ≤ 1.01 z_nearest + 1`, the probe's rule. The conservative depth output keeps early depth rejection. The depth is cleared to 0 with the stencil.
   - Polygons with no depth (a corner the game worked out on screen, a sky or ground band's edge: the probe's NaN corners; the fixed quads) are flagged per polygon in `SceneGeometry` (role + 100). The pre-pass drops them; the colour pass draws them at depth 1 (always passes), as before.
   - A triangle with a corner nearer than `cz` writes no depth (an interpolated flag, discarded in `DEPTH_FS`): its corners are placed clamped, so its depth is not the surface's. It is still tested.
   - Lines write no depth and are tested. See-through (dithered) polygons write depth only at the pixels they draw (the same Bayer discard).
   - Even-odd fans: in the pre-pass a stencil flip, then a depth write where odd that clears the stencil whether the depth test passes or not; in the colour pass the same with `FAIL_Z_ZERO`, so the stencil is empty after each fan.
   - *Alternative:* a depth offset per flat mark ("decal"), the usual fix (rejected: every flat mark the game and the extras draw would need finding and tagging). *Alternative:* a plain depth test with no tolerance (rejected: coplanar things the game draws in order, a road's lines on the road, would flicker).
6. **One property, `-Dnfm.depthtest`** (default on; hidden runs pinned to on, as the software renderer ignores it), off for the projection test (which compares the card's placement with the software picture) and for the before/after pictures. Not a player setting: it is a fix, not a look to choose. No cookie.
7. **Marks laid on a surface lifted onto it.** Anything the game draws on a surface but below it by more than the tolerance would vanish under the test: the far trail marks (drawn at the bed's level, under its higher facets) are drawn over the bed's highest point; the car's shadow in snow is laid on the trench floor or the bed (its corners raised by the snow's top under the car, a look-only change in the shadow's placement); others are found by the probe's card mode (below), which lists what the test hides by group.
8. **The probe works out the card's picture** (`order.py`, the default): the nearest of the polygons with depth (not reaching the eye), then the game's order keeping a polygon where it is within the tolerance of the nearest or has no depth. It lists the pairs left (the Check) and, per group, the pixels the test hides (what changed, to find marks that vanish). `--software` keeps the game's order, as the software renderer draws.

**Speed (250+ fps at 1080p, no stutter):** the card draws the new pass; the CPU does no more per frame than cutting the holes (tens of trench pieces near the eye, each against the few bed triangles under it). The pre-pass is a depth-only pass over the scene's triangles with a two-line pixel shader; the colour pass now rejects hidden pixels early. The vertex shader works out one more value per corner.

**Races identical (test\verify-races.ps1):** nothing here is read by a race tick: the holes, faces and lifts are drawing, the shadow's raise is applied where it is drawn, and the depth test is on the card. The recorded races must stay 20 matched, and the golden frames, drawn in software without weather, stay the same.

## Risks / Trade-offs

- [A flat mark below a surface vanishes on the card] → the probe's card mode lists what the test hides by group; each mark that should show is lifted; the before/after pictures show the rest.
- [The software renderer keeps the old order] → stated in the README and the report with its probe numbers; the card is the default renderer.
- [The probe's emulation differs from the card] → the same rules on both (tolerance, no-depth polygons, near triangles); differences left: half-size pixels, a polygon reaching the eye (the probe leaves out the polygon, the card the triangle), dither holes. The before/after pictures from the card are the proof.
- [Shaders cannot be compiled in the cloud] → built and run on the PC through Remote Control: the projection test with the test off, split screen on the card, the before/after pictures.
- [Holes in many facets cost time on the game thread] → only facets under a hole's box are cut; at most 1024 holes a frame (past that, the trench is drawn over the bed as before).
