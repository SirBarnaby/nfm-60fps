# One wind for what is seen and what is heard

*10 Dec 2026, in `Gusts`, `Fall`, `WeatherSounds` and `Lens`.*

The owner asked that "if I hear it then it happens": a gust heard must be a
gust seen. Two separate noise sources for the sound and the flakes drift
apart within seconds, however alike their settings. Keep one wind object
(`Gusts`) seeded from the race, a pure function of the tick, and have every
reader ask it: the flakes' sideways push (`carried`, `way`), how far they
have fallen (`sum`), the snow blown off the bed, the lens drops' lean, and the
wind's loudness all take `at(tick)`. Being a function of the tick, it is the
same on playback and after rollback without being race state, and drawing
never writes it.

Sum it per tick (a memo, see `memo-that-grows.md`) rather than integrating
per frame, so the flakes' positions do not depend on the frame rate.
`WeatherCheck` samples two minutes and requires loudness and sideways speed
to correlate at 0.9 or more.

A signed quantity read from it must stay signed: the lens first took
`at(tick)` (0..1) as its lean, so drops only ever leaned one way; the lean
is the wind's way dotted with the car's right, times the strength.
