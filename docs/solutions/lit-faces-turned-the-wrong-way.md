# Crater faces drawn in shadow

*10 Dec 2026, while making craters chunky.*

`Rgb.light(nx, ny, nz)` takes the normal turned *into* the face (the light's
own way round: `-(n · L)` with `L` pointing up, y down the screen), so a
face lit from above is `(0, 1, 0)`. The crater's facets, its pool of water
and its rubble passed the outward normal `(0, -1, 0)`, so everything that
faces the sky was drawn at the darkest shade: water and fresh snow in a
crater came out near black and could not be seen. The powerup drawings,
written against the same function, were right.

Check a new lit face with a one-line probe (`Rgb.lit(0xEEF1F6, 0, 1, 0)`
should be bright), and look at the picture, not only the polygon counts:
the crater checks passed with the faces black.
