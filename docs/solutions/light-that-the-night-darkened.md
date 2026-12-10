# Headlights drawn dark at night

*10 Dec 2026, while giving every racer working lights.*

The first headlight fans were drawn in `Canvas.fog(HEAD_RGB, ...)`, the
colour "as the stage shows it". That puts the stage's light on the colour,
and at night that light is `snap(-60,-66,-24)`: warm white came out a dim
blue that could hardly be told from the road. Light that something gives
off (a beam on the ground, embers, a blast's flash, a glowing checkpoint)
is not lit by the stage: draw it in `Canvas.shown`, which only fades it
into the fog with the distance. The red tail-light glow was seen only
because red survives the night's light better, which hid the cause.

A second trap in the same work: during the start countdown `RaceView.contact`
is false for every wheel, so "the car stands on the ground" judged from the
touching wheels said no for the first seven seconds and nothing was lit on
the grid. With no wheel touching, judge from all four wheels' heights.
