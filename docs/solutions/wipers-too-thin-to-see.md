# Wipers there but not seen

*10 Dec 2026, "add back windscreen wiper that was visible on car previously".*

The wipers were drawn all along: the check counted their polygons on every
closed car, in rain. They were not drawn in snow at all, and in rain a
blade was 0.7 units wide at the least (twice `max(0.35, 3%` of its
length`)`), which from the chase camera is well under a pixel; the software
renderer and the card drop or dither away a polygon that thin, so the owner
saw none. Blades now are twice `max(1.1, 6.5%` of the length`)` wide and
wipe in snow too, and the check measures how wide a blade is drawn (the
narrower side of each blade polygon, at least twice what it was), not only
whether it was drawn. A second tone for the blade's edge did not help at
that size and was left out.

A count of polygons drawn says nothing about whether a person can see
them: measure the size on screen.
