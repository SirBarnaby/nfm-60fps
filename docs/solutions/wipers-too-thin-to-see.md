# Wipers there but not seen

*10 Dec 2026, "add back windscreen wiper that was visible on car previously".*

The wipers were drawn all along: the check counted their polygons on every
closed car. From the chase camera a blade 2.2% of the glass wide is under a
pixel across, and the software renderer and the card both drop or dither
away a polygon that thin, so the owner saw none. Blades now have a least
width in units (1.1) as well as a share of the glass (6.5%), and the check
asks how many pixels a blade covers in a chase-camera picture, not only
whether it was drawn. A second tone for the blade's edge did not help at
that size and was left out.
