# Rain and snow in the headlights

*4 Dec 2026, from the owner's "the headlights effect should be more visible, when rain or
snow is in the mix ... only when we have our headlights active. Same for taillights."*

## What happened

Rain glittered where a car's lamps caught it, day and night alike, and in a night race it
still looked like plain rain: a few warm specks in a beam, red ones by the tail lights. Snow
ignored the lamps altogether.

## The causes

- **Too few drops where the light is.** The fall's layers are dense near the eye and sparse
  500 to 1,400 units out, which is where the chase camera sees the beams: about ten drops a
  beam caught the light. Lighting them more brightly could not make a beam read.
- **Brightness drawn as cover.** A lit drop's light went into how much of each pixel it
  covered; a streak drawn at half cover is a row of dots, and the lit drops covered 0.5 of
  their pixels on average.
- **No contrast at night.** The rain in the dark was drawn as plainly as the lit rain, so
  the beams did not stand out of it.
- **A flake has no streak.** A lit flake of a flake's size is a pixel or two; nothing about
  it carries the light.

## The fixes

- The light has its own world-anchored pattern of drops (`Fall.BEAM_DROPS`), falling as the
  layers' do, looked at round each lit place (`RainLight.regions`) and shown only where a
  lamp reaches: about 110 lit drops a frame from ahead and 270 from behind a standing car.
- Light goes into colour first (at least 35% of the way to the lamp's, all of it from
  half-lit) and cover second (solid from a third lit), so a lit streak is whole.
- At night the fall in the dark is drawn at 35% (rain) and 45% (snow) of its cover.
- Lit flakes are whiter and up to 4.2 times as wide, still as long as wide: bigger, never a
  streak (the owner's rule for snow at speed).
- Lamps are lit only when the stage turns them on (`RaceView.lightsOn`); by day only a
  braking car's tail lights light anything.

## Making it cheap

The first version cost 2.2 ms a tick with eight cars bunched at night, against 0.7 before.
What brought it to 1.5:

- **Profile with the real lines.** Java Flight Recorder blamed `litBefore` for most of the
  time until it ran with `-XX:+UnlockDiagnosticVMOptions -XX:+DebugNonSafepoints`; then the
  loop over the pattern itself (the wrap and the box tests) showed up as the cost. Without
  that flag, inlined code is charged to the wrong method.
- **Place the pattern once a tick, not once a lit place,** and sort it into 16 × 16 cells,
  so a lit place looks only at the cells its box covers.
- **Tight boxes.** A ball round a beam holds sixteen times the beam's volume; a box from
  the lamps to the beam's far end holds about half as much. Skip a box out of view.
- **Cheap test first.** Test a drop against the lit place's own two lamps (`reaches`, no
  square root, no power) before the brightness of every lamp (`glitter`).
- **Show a drop once.** Where two lit places overlap (a car's beams and the tail lights of
  the car ahead) the same drop was shown twice; it is now shown by the first.

## How to apply

- When something must read in a part of the picture, count what is drawn there first: a
  check that counts the lit drops in a frame found ten where a beam needs hundreds.
- Measure what the eye sees, not the setting: the lit drops' cover against the dark ones'
  (0.72 against 0.07) and the lit flakes' size against the dark ones' at the same distance
  (3.7 times). Compare middle values, not means: the spindrift's streamers are also
  four-cornered moving polygons and pulled the mean the wrong way.
- Time a feature at its worst on purpose (all cars bunched in view, at night) and against
  the build before; by day this change costs less than before (0.5 ms against 0.7), because
  nothing is lit.
