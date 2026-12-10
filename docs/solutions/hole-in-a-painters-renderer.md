# Drawing a hole in a painter's renderer

*10 Dec 2026, in `HoleClip` and `Explosions`.*

The game draws in painter's order, far to near, with no depth test in the
software renderer and the ground's flat pieces drawn first. A crater's bowl
lies below the ground, so drawn as plain polygons its inside showed through
the road in front of it from a low eye (the owner: "you can see inside of
crater rendering"). Sorting alone cannot fix it: the ground in front is
already drawn when the bowl is.

What works: split every crater polygon at the ground's height; draw the part
above as it is; carry the corners of the part below along their rays from
the eye up to the ground's plane, clip there to the mouth's outline (a fan of
triangles from its middle, Sutherland-Hodgman), and carry the clipped corners
back onto the polygon's own plane. A map between two planes through the eye
keeps lines straight, so the cut is exact. Draw in layers: below the ground,
then what lies in the hole (water, snow), then the lip and what stands on it,
so the near lip always covers the inside behind it. Leave out faces turned
away from the eye.

On the card the ground near a crater must not hide the cut bowl either: those
ground pieces are recorded as marks (`Canvas.mark`), which draw without
writing depth. `PowerupsCheck` "from low and from high" checks eight
directions at three heights (every drawn corner below the ground inside the
mouth as seen, within 2 units); the draw-order probe checks the card's
depth test hides under 2% of the bowl.
