# Keeping up between ticks

*10 Dec 2026, from the owner's "skidmarks from behind car dont appear dynamically, they appear
slower than the game" and "Debris was also stuttery".*

## What happened

The race runs 19 ticks a second and the picture far faster; the card places every frame between
two ticks, the cars moved on by their speed. Anything an extra worked out once a tick and drew
fixed in the world fell behind them:

- **A skidmark** grew a piece a tick, ending under the wheel as it was at the tick. Between
  ticks the car drove on and the mark caught up in jumps.
- **The snow's newest channel** ran to the car's nose as it was at the tick, so the car drove
  out of its own trench and the trench jumped after it; a wheel's trail laid a piece every two
  ticks and had no newest piece at all.
- **A flying piece of debris** moved smoothly (drawn `moving` with its speed) but turned 23
  degrees a tick in one step: at 19 steps a second the tumble flickers.

## The fixes

- **Stretch the newest piece.** Its start lies on the last piece laid; its end is the car or
  wheel. Draw it with `Canvas.moving` per corner: each corner moves by the car's move a tick
  times how far along the piece it lies (0 at the start, 1 at the end). The kept scene places
  it with the car in every frame; at the next tick the piece laid ends where the stretched end
  had got to. `Ahead.stretch` does it for every polygon of a snow piece (floor, walls, berm
  blocks, end faces, the hole's backing); `MarkRing.drawLive` draws a skidmark's.
- **Turn, don't step.** `Canvas.turning` takes the turn a tick about an axis: a piece spinning
  in the plane facing the eye turns about `across x down` by its spin.

## How to apply

- Anything an extra lays down once a tick that reaches up to a moving car needs a live end that
  moves with the car, or it lags by up to a tick.
- Anything that changes shape or angle a tick (spin, growth) shows the step unless it is drawn
  with `turning` or per-corner moves; `moving` alone only carries the position.
- A check can prove it with `CheckCanvas.keptMoving` / the `turning` count: a still polygon
  where a moving one is wanted is the bug.

## Also learned this round

- The snow "40 cm" was the crests: the bed's top on the whole is `SnowField.LEVEL_UP` of its
  depth, and the depth started at `SNOW_START` of its cap; at the start of a race the top lay
  11 cm up. Measure what is seen (the level), not the cap.
- A berm is drawn as part of the channel, not of the car that crosses it: a car cutting across
  another channel was drawn with the berm through its body. Flatten what a car drives through
  (`Snow.throughBerms`) rather than trying to sort it.
- Two random draws from one stream change everything after them: a check that compares a run
  with and without wipers drifted once the lens drew more numbers. Give a new random choice its
  own stream (`Lens.catches`).
