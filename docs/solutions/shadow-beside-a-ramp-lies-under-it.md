# A car's shadow hidden on a ramp is mostly the depth test being right

*12-13 Dec 2026, from the card's depth shots of cbf4a14. In 4 of 60 shots a
car's shadow, skid marks or dust went missing on a ramp or a dirt hill when
the depth test was on. Without the test, the game's drawing order had shown
them.*

`Plane.s` lays each shadow polygon on the last track piece under that
polygon's middle, or on the ground if there is none. When a car climbs a ramp
near its edge, or flies past the ramp's crest, some shadow polygons have
their middle beside the ramp or beyond it. Those are laid at road level,
under the ramp's side or behind its top. From the chase camera the ramp
really stands in front of them, so the depth test hides them. The game drew
them later than the ramp, so they showed over it.

The polygons whose middle is on the ramp are laid on the ramp's track plane.
That plane lies well above the ramp you see, so those polygons float over it
and stay visible.

The autotest on stage 1 was probed at the jump ramp (the cloud's draw-order
probe, `test/order.py`, half-size pixels). As the car climbed, the stage hid
450, 1,220, 1,444 and 1,649 shadow pixels in ticks 206 to 209, between 27 and
291 units behind the ramp's face. Once the car was in the air beyond the crest
(ticks 210 to 212), the whole shadow lay on the road behind the ramp and the
ramp hid it.

The first suspect was frames between ticks. A car's shadow is carried with
the car in every frame but keeps the tick's height, so on a ramp it should
sink as the car climbs. Making each frame lay the shadow on the ramp's slope
changed nothing in the probe: the same pixels were hidden. The seam probe
(`test/seams.py`, ticks 195-215) moved only 2 points: shadow polygons jerky at
ticks went from 62 to 60. So the change was not kept. Its patch would also
change the card's placement shader, and only the PC could prove that.

Before calling a hidden shadow a fault, look at where the game lays it. A
mark laid under a surface is hidden there, and the depth test is right to
hide it. Changing where the game lays a shadow changes the game's own look,
so that is for the owner to decide.
