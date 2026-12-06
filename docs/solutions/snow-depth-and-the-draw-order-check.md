# Snow with depth, and what the draw-order check says about it

*5 Dec 2026, from the owner's third ask for snow with depth "like the first picture", and the
first run of the draw-order check (`-Dnfm.motiontest.order`, `test/order.py`) over the recorded
races in snow.*

## What happened

Two builds of deep snow had the bed, the banks and a trench behind every car, and still did
not read as deep beside the picture. The third came closer once these were found, and a pass
on its berms closer still, though it is still not the picture 1:1 (set beside it at its size,
the trench, its continuous berms of chunky white blocks over blue walls and the ruts are there;
the blocks near the camera are smaller than the picture's, the drifts between channels are not
smooth and the sky is the stage's; the owner has not yet looked):

- **A trench per wheel is not a trench.** Ruts the width of a tyre in a 24-unit bed are a few
  blue lines from the chase camera. The picture has one channel as wide as the body, with tall
  walls and chunky berms each side, and the ruts as grooves in its floor. One channel per car
  (and a car running in another's channel instead of cutting its own) gave the walls room to
  be seen.
- **Chunks read by the step below each top.** Up close, the picture's berm is a row of blocks
  each about as long as a car is wide: a white top, and below it a shaded step facing the
  camera. Blocks that met in one smooth line (flat tops, lit steps) read as a long low ridge,
  and short ones as a fringe. Each block highest at its back and falling to its front, its own
  height and length, standing on the floor where the next one does, with its step in the
  trench's blue part-way to white and its top white, reads as the picture's chunks from the
  chase camera. The colour the camera sees includes the falling snow's haze, so the walls are
  set a little deeper than the picture's blue to show as it.
- **A seam where the road's packed snow meets the bed's.** Packing whole facets whose middle
  is on a road left a step at the road's edge. Packing grid corners instead (`SnowField.roads`
  holds corners) lets the facet across the edge slope from the packed snow up to the bed's.
- **The stage's light laid on twice.** `Canvas.fog` snaps colours to the stage's light and
  fogs them; the snow's colours were already the picture's as shown, so they came out grey.
  `Canvas.shown` fogs only.
- **Checks tied to a colour fail on a darker stage.** A check that counted white faces found
  none where the stage's light dims the snow; it now asks the field for its white as shown.
- **The chase camera is not the picture's.** It is higher and farther back, so the game can
  match the picture's forms and colours but not its pixels.
- **The berms beside a car are part of the car.** Drawn as ground, before every object, the
  car covered the berms in front of its wheels. Queued among the car's polygons (`within`),
  the near side's berm goes after them all and the far side's before them, by which side of
  the car's middle line the eye is on.

## What the draw-order check found

The check fills every polygon of a probed scene twice, in the game's order and nearest first,
and lists where the game left a farther polygon on top. In snow, after the fixes below, it
listed 20,090 pairs wholly in front (617,142 half-size pixels) in 80 scenes. How many of them
a player notices was not measured. Run again with the berms in blocks (59e46eb): 20,107 pairs,
596,379 pixels; cuts over the bed's top 70% (the trench 63%, its blocks' wider tops), snow among
itself 13%, snow against the stage and the cars 9%, no snow 9%. And after the fourth review
(48145eb, the blocks meeting on the bed too): 19,573 pairs, 572,899 pixels, in the same shares
(the trench 61%). By kind, as shares of the first run's pixels:

- **Cuts painted over the snow, 61%.** The trench, the bed's imprints, the wheels' marks and
  the car's shadow on the trench floor are drawn over the bed's top, as a painter cuts a hole
  by painting what is in it (the trench alone 53%, the car's shadow 4.4%). The bed's surface
  over the trench is nearer than the trench's floor, so every such pixel counts. Cutting real
  holes in the bed would remove them.
- **Snow among itself, 20%.** Trench walls over trench walls, puffs over puffs, the bed over
  the trench, drifts and banks over each other (none above 2.8%).
- **Snow against the stage and the cars, 11%.** Puffs over the stage's objects (2.4%), the
  stage's objects over the trench (1.8%) and over the bed (1.1%).
- **No snow in them, 8%.** The game's own sorting: it draws its flat road pieces first and
  every object by its middle's distance, so road over road is 6.4%. A long bank or a drift
  queued at one point is sorted the same way, which is part of the two kinds above.

Three are fixed; the rest are left, the report's gap (above all the cuts, which only real holes
in the bed would remove):

- **The snow hid the stage's raised road.** Some flat road pieces stand up in places (the
  humps of `sideoff` and `bsideoff`, up to 105 units; the bumps of `bumproad` and `froad`).
  The game draws them with the road, first, so the bed drawn after covered them where they
  were in front of it. The stage's loading now hands their raised polygons to the extras
  (`RaceView.bumps`) and the bed lies over them; the ruts, banks, drifts and heaps keep off.
  The lesson: anything drawn in the ground layer must lie on top of everything the game draws
  in its own flat pass, or be cut from it.
- **Snow puffs and rain spray showed through the cars.** Queued at a point among the objects,
  a puff beside a car went before or after the whole car. `Particles.nearCars` queues it with
  `near`, among the car's own polygons when it is beside one.
- **The trench over the raised road** went with the first.

## The beam and the blocks, after the fourth review

- **Counting per slice of a widening cone counts its size.** The lit drops in each eighth of
  the beam rose for half its length, as the slices farther out are bigger. For the room the
  light's own drops have in each slice (they lie evenly through it, `Fall.inLitRoom`), how many
  are lit falls step by step from the lamp to the end, as the light does.
- **A step at the threshold is an edge.** A lit drop's extra cover started at the threshold at
  about a fifth of its pixels, so the streaks stopped at a line the counts could not see. From
  none there (`Fall.litLook`), and measured as drawn (how much of their pixels the lit drops of
  each slice cover), the last slice holds 2% of the first's; the look before held 6 to 8%.
- **A joint is shared only if both sides work it out from the same place.** Blocks whose lean
  and reach came from where each starts met on the floor (its corners are the edge's) but not
  on the bed outside: seen from beside the berm, 42 of their corners there were no other
  block's. Working out every corner's reach from the berm at each end, for its full height,
  puts both blocks' corners at the same places, and only their heights differ (4 lone: the
  berms' ends).

## The pairs with no snow, after the fifth review

Looked at as crops of each group's worst pairs beside the game's frame (the run on 48145eb):

- **Ground over ground** (1,456 pairs, 39,435 px, in 79 of the 80 scenes): the stage's far
  hills, fogged to nearly one colour, a farther hill's face over a nearer one's. Hard to see.
- **A car over the stage** (83 pairs, 6 scenes): the game draws its flat road pieces first,
  the raised ones too, so a car behind a raised road is drawn over it (stage 7, tick 323: a
  car at the road's corner shows on the road, which lies in front of it). **The stage over a
  car** (27 pairs, 1 scene) is the other way round: a car about 1,800 away under a farther
  piece.
- **A car's own parts** (its body over its own wheels 45, over its own body 111, over its
  shadow 22) and **skidmarks over a car** (46): the pixels lie under the car, dark on dark; in
  the crops the wheels and the body look right.
- **Snow puffs over the stage** (164, the weather's own): faint puffs show through a nearer
  road or wall.

Every one comes from drawing whole things (a stage piece, a car, a puff) from far to near by
one distance each, as the game always has. A depth test where the card draws would end
nearly all of them (the snow's trenches would need real holes in the bed first, or the test
would hide them under its top); but the software picture, which the golden frames and the
projection test compare the card's against, would then differ from it wherever the test does
its work, and the game's own look changes in every race. That is the owner's to decide.

## What the card's depth test would hide (6 Dec, after the holes)

The probe now works out the card's picture by default: the nearest polygon with depth at each
pixel, pushed back by the tolerance, then the game's order among those kept and those with
no depth (`--software` gives the old reading). Over the 80 scenes of the run on 10694fb it
finds no pair left and 547,382 px that the game's order showed and the test would hide.
Most are things behind other things, the test doing its work: far hills behind nearer ones
(47,608), the bed's bumps behind nearer bumps (42,224), the stage under the bed (27,311),
puffs and falling snow behind walls, skidmarks, debris and wheels sunk in the bed. Broken
down by depth, the trench's own hidden pixels lie mostly 300 to 1,000 away (13,300 of
22,436 in 13 snow scenes): a berm's foot under a higher facet, one trench's wall in front of
another's floor.

Four marks meant to show would vanish, because each lies under the surface it is drawn on:

- **The car's shadow in snow**: drawn at the stage's ground, under the bed (25,796 px under
  the field, 3,928 under the trench, 1,756 under the bed, about 1,100 under the road's ruts).
- **The far trail marks**: the flat strip a trench becomes past `RELIEF`, drawn at the
  trench's floor with no hole under it (about 1,500 px).
- **The lens's drops**: drawn on the screen with a depth (599 px behind the car and the bed).
- **The road's ruts over a trench**: the ruts lie at the bed's level across a trench's hole,
  over its floor (7,627 px of trench under the road).

## What the holes, the lifts, the marks and the test did (6 Dec)

Each of the four marks above was moved onto the surface it is drawn on rather than tested
less, and the card then got the test (commits e7ca7ca and 532f34f, the probe over the same 80
scenes, card mode, before and after):

- **The car's shadow** lies a unit over the snow the car stands on (the channel's floor while
  it ploughs, else the bed's highest point under it): under the field 25,796 px to 6,195,
  under the trench 3,928 to 70, under the bed 1,756 to 702. What is left is the shadow
  behind a nearer ridge of the field, the test doing its work.
- **The far trail strips** lie over the bed's highest point where they are, and **the road's
  ruts** are left out over the holes: trench under road 7,627 px to 946.
- **The lens's drops** have no depth (worked out on the screen): 599 px to 0.
- **The shadow hid the car's lower body** once lifted (3,178 px): a shadow is now a mark
  (`SceneList.MARK`), tested against what is in front of it but writing no depth, so it never
  hides what stands on it: 10 px left in 4 scenes, where something else in front hides the body.
- **A burning wreck's body hid behind the stage** (2,608 px): its corners are worked out on
  the screen, all at its middle's depth, so they keep the game's order (`ScenePoints.hasDepth`
  is false for screen points, read by both the probe and the card): 580 px left in 5 scenes,
  cars behind a stage piece (stage 13, tick 1500: a car 1,880 away behind a piece at 1,650).

Over the 80 scenes the probe finds no pair drawn over what lies wholly in front of it, none
crossing, and every one of the card's 526,236 polygons flagged as its corners' depths say. The
test hides 501,270 px that the game's order showed (547,382 before), nearly all of it things
behind other things: the snow's own ridges and trenches behind nearer ones, far hills behind
nearer hills, falling snow behind walls.

What is still open: an imprint under an airborne car, which the field covers where the car
lies over a bump (bed under field, 14,618 px in 43 scenes, most in stage 14 at tick 1500);
a crater's imprint, which lies at the crater's floor under the field; and the software
picture, which keeps the game's order alone.

## On the PC: Direct3D 11 and the depth pass (6 Dec)

The shaders are compiled only on Windows, when the game is built, so the cloud could check
the depth pass's HLSL for syntax (glslangValidator) but not for Direct3D's own rules. The
first PC build (5c0780a) could not bake it: Direct3D 11 refuses a pixel shader that writes a
depth no farther than its polygon's (`SV_DepthLessEqual`, which keeps the card's early depth
test) while it reads its position at the pixel's centre, "Interpolation mode for PS input
position must be linear_noperspective_centroid or linear_noperspective_sample" (X8000),
unless the shader runs once a sample. The game did what it should with a shader that will
not compile: it said so in its log ("The graphics card's depth test is off: its shader did
not compile") and drew in the game's order alone. Declaring the position `noperspective
centroid` (372ccee) is all it takes: the depth written is still the polygon's own there,
and at a pixel on its edge it is read in the middle of the part the polygon covers instead of
at the pixel's centre, so it never comes from beyond the polygon.

On the PC at a684404 the test then ran in every hidden run: frames drawn with and without it
at the same moment (`-Dnfm.depthshots`) differ by 0.15% to 9.3% of their pixels on stage 14
at night, 0.24% to 2.8% on stage 16 and 0.16% to 1.6% in split screen. The projection test,
which draws the card's picture without the depth test, stayed under 0.022%.

## How to use the check

Run the probe with a fresh golden folder each time (it saves frames), then
`python3 test/order.py <folder> --top 40 --json out.json`; `--pictures <dir> --only "<group>"
--scenes <name>` draws a scene with the pairs of one group marked (magenta: wholly in front,
yellow: crossing). A pair's `covered_index` is the polygon's place in the scene; fitting
`y = y0 + k / depth` through its corners tells a level polygon (the same `y0` as the ground's)
from a tilted one, which is how the raised road was found.
