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
