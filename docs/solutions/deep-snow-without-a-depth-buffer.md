# Deep snow without a depth buffer

*3 Dec 2026, from making the snow deep "like the picture" the owner picked ("make it 1:1 in the game").*

## What happened

The first build of the deep snow had every part in it (a faceted bed 40 cm deep, packed
rutted roads, banks along them, a trench behind every car) and still looked flat next to
the picture: the bed one pale white, the banks soft humps, the trench a few blue lines. Big
ground polygons also left holes at the bottom of the picture when the chase camera came
down near the snow.

## The causes

- **The game leaves out any polygon with a corner at or behind the eye.** A facet 160 units
  across, or a trench piece under the camera, has a corner behind it often, and the whole
  polygon vanished.
- **Relief reads from colour, not size.** The bed's corners differ by at most half its depth
  (12 units) over 160: shaded by its true slope, every facet came out within a tenth of a
  shade of the next. A berm or bank shaded like the bed was the bed's own white. In the
  picture the 3D is carried by bright flat tops, steep faces in a clear blue and dark ruts.
- **Smooth shapes read as soft.** A bank of three cross-sections per 260 units, or a berm
  with one crest per trail piece, is a smooth ridge; the picture's are chunks a tyre wide.
- **Painter's order.** With no depth buffer, a near berm drawn before the far side of its
  trench was painted over by it.

## The fixes

- `Ahead.world` cuts every polygon of the bed, the road's snow, the banks and the trails at
  `Fall.NEAR` along the way the eye looks (Sutherland-Hodgman against one plane) and draws
  the part ahead. Any new big polygon on the ground goes through it.
- The bed's facets are lit as if eight times steeper (`SnowField.SHOWS`); heaped snow's
  faces (banks, berms) are lit by their true slope with tops up to 65% whiter
  (`SnowField.heaped`) and a shaded side bluer than the bed's (`SnowRoads.heapShade`);
  trench walls go deepest blue.
- Near the eye, banks and berms are drawn in chunks about 40 units long, each corner as high
  and as far out as a hash of where it lies says: the same every frame, and a corner two
  pieces share is the same in both, so they join and a change of detail with distance moves
  no joint.
- Order: the bed, then the road's snow, then the trails on the ground layer; trail pieces
  far first, and in a piece the side farther from the eye first; bank pieces queued among
  the cars by their distance, their spans from the far end and their strips from the far
  side.

## How to apply

- Look at it the way the player does, beside the picture: hidden autotest shots
  (`-Dnfm.autotest`, 1920x1080) with `-Dnfm.weather.depth=1` for the deepest bed, and a key
  script that leaves the road (`-Dnfm.autotest.keys=0:U,30:UL,38:U`) for the trench. Crop and
  compare the same part of both pictures.
- Before calling something in a shot a bug, take the same shot on the build before: the tan
  walls in the shots after 13 seconds were the stage's own boundary walls (the throttle-only
  car reaches the edge of stage 1), not the banks.
- A look like the picture needs the picture's contrast first (tops, faces, shadows), detail
  second.
- Measure the tone, not by eye: crop the same part of both pictures and compare the mean
  colour and the brightness at 5%, 50% and 95%. The first deep bed measured a median of
  244 against the picture's 215, and cyan where the picture is periwinkle; level snow 30%
  of the way from a periwinkle shadow (`SnowField.LEVEL`, `SHADOW`, `SHADED`) brought it
  to 205 to 218 with the same spread.

## Then the trench

*Later the same day: with the bed's tone right, the trench behind a car still read as two
light strips with thin blue lines, where the picture has blocky berms with white tops and
blue faces, dark walls and dark ruts.*

- **See what the camera sees before changing a shape.** A shot with each part in its own
  flat colour (floor, ruts, walls, berm tops, berm faces), measured row by row, showed what
  looking at the snow did not: most cars' wheels run at the body's edges, so their ruts lay
  on the channel's walls and the ruts' own berms covered the walls; the chase camera sits
  high (about 225 units up, 9.5° down), so a wall 13 units tall is seen edge-on, two or
  three pixels; and the berms' outer slopes took most of what was left.
- **Turn faces to the eye.** The walls lean out to a lip past the edge (`Snow.LIP_OUT`); the
  ruts are pressed into the floor 70% of the way out from its middle, at least 6 units from
  the wall (`RUT_IN`, `RUT_STRIP`), with no berms of their own; the berm stands in separate
  blocks, each tall at its older end and lower at its newer one (`BLOCK_LEAST`, `SAW`), so
  where one block ends the next stands up in a step that faces back along the trail to the
  camera behind the car; each block lies a little askew, the splits are uneven
  and a crack lies between blocks. All of it comes from a hash of where it lies, so it is
  the same every frame.
- **Draw in layers.** All near floors, then the ruts in them, then the walls and berms, each
  layer far first: a berm drawn before a farther floor was painted over by it.
- **Pick colours before the stage's light.** The stage brightens every colour by its snap
  (stage 1 in snow: +5% red, +8% green, +4% blue), so a blue taken from the picture comes
  out cyan in the game. Divide the picture's colour by the snap and use that
  (`Snow.TRENCH`, 0x829cc6, for the walls).
- **Compare proportions and tones, not sizes.** The picture is drawn from lower and wider
  than the chase camera, so its berms look taller than any the game can show from behind the
  car. Measured the same way, the trench now matches within a few shades: tops 252 against
  247, faces 198 against 195, walls 162 against 163, ruts 177 against 177.
- `WeatherCheck` holds the shape: the ruts lie inside the floor, every rut is drawn before
  the first berm, and the berms have white tops, blue faces and many heights.
