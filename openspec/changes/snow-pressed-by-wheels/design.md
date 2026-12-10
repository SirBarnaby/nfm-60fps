# Design

## Libraries looked at

Terrain deformation in racers (Forza Horizon's and SnowRunner's snow, MudRunner's mud) is a height field pressed by the wheels and drawn as a mesh; there is no Java library for it that fits the game's own polygons, so it is written here on the game's `Canvas`, as the bed already is. The software depth test mirrors the card's (`Shaders.DEPTH_FS`, `GpuDisplay.submitScene`) and the draw-order probe's reading of it (`test/order.py`); Java2D has no depth buffer, so the kept scene is filled by a small scanline filler of our own.

## Both renderers draw what is nearest

The card already draws a kept scene in two passes: the nearest depth at every pixel (pushed back by 1% and a unit), then the game's order where nothing nearer hides a polygon; marks, lines and polygons with no depth of their own write none. `SoftDepth` does the same for software: a software race frame is recorded as the card's is (`recordRetained`, once a tick), placed for the frame (`realize`), and filled from the list with each corner's depth (`RetainedScene`), even-odd, at pixel centres: pass one keeps the nearest 1/depth (planes fitted per polygon), pass two draws in order where it passes, see-through polygons blended as software always drew them. `-Dnfm.depthtest=off` turns it off as on the card. The hidden verify runs keep the game's order, so the golden frames are drawn as they were made; autotest pictures use the depth test, as the player's game does.

A check in `ExtrasCheck` draws every extra's queue against a car and the stage with the farther thing queued last, and fails one that shows through what is nearer (`SoftDepthCheck`).

## Pressed snow (system B)

`SnowPress`: tiles 96 units square of 16 x 16 cells, 6 units each, made where a wheel or a body presses (and their neighbours, so a tile's outer edge is always unpressed and meets the bed exactly). Per corner: the top it is pressed down to (above the ground) and when, and the snow heaped on it and when. The top shown is `min(bed, pressed + filled) + heaped`, filled in by the snowfall over `Snow.RUT_FILLS`.

- **Wheels.** Each tick each wheel on the ground presses along its path from where it was to where it will be a tick on (so the rut reaches the wheel in every frame between ticks): a floor a tyre wide at the height the tyre stands plus a soft layer that a heavier load presses out (load from the car's lean in the corner, its pitch under braking and a landing's speed), walls rising smoothly (a smoothstep over half a tyre), and the pressed volume, a share of it, heaped beside the rut as a raised cosine, more to the side the wheel slides to.
- **Body.** Each tick the car's body polygons are sampled (corners, edge middles and middles) in the world, and wherever one lies lower than the snow the snow is pressed to just under it: the floor of a low car scrapes between its ruts, a high car passes over, a car landing flat or lying on its side presses its own shape.
- **Drawing.** Tiles within 1,800 of the eye are cut out of the bed as holes (the bed's crack-free tiling) and drawn as a grid: 6-unit cells within 500, 12 within 1,000, 24 beyond, with a short skirt down each tile edge so a change of detail leaves no crack. Each triangle is lit by its own slope; below the bed's top it goes to the trench blue by depth, a floor pressed to the ground the packed snow's blue-grey; heaped tops whiter.
- **Removed.** The trench ring, body channels and their berms, the pieces drawn among the cars, the imprints and the banks about the wheels: the pressed snow does each.

## Wind waves

`SnowField`'s drifts: crests sharper, the lee steeper (crest at 0.72 of the way), more height between trough and crest, and near the eye a ripple across the wind; band 0's facets narrower across the wind so the waves show.

## Ramps, far land, pieces

`Plane` lays the cover by slope (level to 30 degrees full, none past about 55) instead of only on faces that lie flat. `Medium.newmountains` and the stage pieces' colours take a weather grade from the extras (`FeatureBridge`): snow mixes the hills to a cold white and cools the pieces' sides; rain darkens and greys them.

## 250+ fps, no stutter, the card draws it

The pressed snow replaces the trench's pieces and holes (both were drawn every frame) with tiles near the eye; the cap on tiles drawn and the coarser cells farther out keep it within the bed's old count. The card draws it as it draws the bed (kept scene). Software's depth test costs two fills of the scene; speed is not measured this round (owner 2026-12-04).

## Races stay the original

Looks only: everything reads the race's copy. `verify-races` 20 matched, rollback 50 and the looks run in the cloud and on the PC.
