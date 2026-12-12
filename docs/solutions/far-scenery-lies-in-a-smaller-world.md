# Far mountains hid what stood in front of them

*12 Dec 2026, found on the card's depth shots: a car in the air, the lower
half of a repair hoop and a checkpoint gate gone in front of the mountains.*

The game places its mountains in a world 30 times smaller than the stage's
(`Medium.drawmountains` takes the camera's place over 30), and its clouds in
one 20 times smaller, so they creep past as if very far off. Their corners
are kept as `CAMERA` points with that divisor, and the depth test took their
placed depth as it was: a mountain 10,000 to 20,000 units off in its small
world, though the real one is 30 times that. Anything on the stage farther
than that (a hoop across the field, a car flying off a ramp ahead, a far
gate) was behind the mountain by the test and hidden.

Now `ScenePoints.depthPoint`, the one rule the card and software read a
corner's depth by, counts a `CAMERA` point whose divisor is not 1 as
`FARTHEST`, as a sky band's: behind everything, writing no depth, and among
themselves the mountains and clouds keep the game's order as before.
`ExtrasCheck depth` ("far scenery lies behind everything") fails on the old
rule and passes on the new, and a second check records a mountain as
`Medium.drawmountains` does and builds it as the card gets it: it goes to the
card with the role of a sky band (behind everything), the stage with its
depth. The shader keys on that role, so it needed no change.

A point that moves with the camera divided lives in another world: never
compare its depth with the stage's.
