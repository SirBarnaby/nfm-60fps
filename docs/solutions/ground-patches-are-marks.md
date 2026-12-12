# The ground covered the road at the bottom of the picture

*12 Dec 2026, found on the card's depth shots of 5ffe319: in 6 of 120 shots
the sand (stage 1) or the purple ground (stage 10) covered the road at the
bottom of the picture with a straight edge, worst 3.2% of it.*

The game paints its ground with flat tinted patches (`Medium.groundpolys`)
right after the sky, under everything else. Where a road piece reaches past
the camera, its corners behind the eye are placed clamped (`Utility.xs/ys`
take a corner nearer than `Medium.cz` as if it were there), so the depth
read across it is wrong and it writes none; the patch under it, all in
front, wrote its depth, and the road was tested against the patch and lost.

A patch lies flat on the ground under everything, so it can only hide what
is below the ground: it is now always a mark (`recorder.mark`), as it already
was beside a crater, on the card and in software alike. The draw-order probe
over 300 ticks of a hidden stage 1 race found the road hidden under the
ground on 58,564 half-size pixels before (7,660 in the worst scene) and on
none after, and patches hidden under patches on 212,843 before and none after.

What can only lie under everything should never hide anything: make it a mark.
