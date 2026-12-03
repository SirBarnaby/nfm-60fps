## 1. The bed

- [x] 1.1 `SnowBed.THIN` 10 and `DEEPENS` 14: 14.2 units at a race's start, 24 (40 cm) at the cap; `Air` hides 91% to 98% of the ground
- [x] 1.2 `SnowField`: 160-unit jittered grid out to 3800, fading over 1500, lit as if eight times steeper; `level`, `lit`, `shade`, `heaped`
- [x] 1.3 `Ahead`: every polygon of the snow on the ground cut 40 units ahead of the eye

## 2. The roads

- [x] 2.1 `SnowRoads`: packed snow at the bed's level over level pieces on the flat ground, in tiles; ruts of the traffic before the race
- [x] 2.2 Banks along every edge no other piece meets, chunky near the eye, queued among the cars by distance; broken by a car, built up again in a minute
- [x] 2.3 Roads covered in packed snow's colour from 79% at the start
- [x] 2.4 As many bank pieces as a stage's roads need (stages 15 and 16 lay about 4,300; a cap of 4,096 crashed the weather there), the nearest 240 in view drawn

## 3. The trench

- [x] 3.1 Every car on its wheels on the flat ground ploughs a channel as wide as its body to a floor packed 5 units up, its tyres' ruts in it
- [x] 3.2 Berms 1.6 times as high as the channel is deep, in blocks near the eye, bright tops and steep shaded faces; the far side drawn first
- [x] 3.3 Heaps, drifts, spindrift and car shapes on the bed's top
- [x] 3.4 `-Dnfm.weather.depth` for screenshots; hidden shots compared with snow A side by side

## 4. Checks and docs

- [x] 4.1 `WeatherCheck`: the bed at 40 cm, the body's channel everywhere, the faceted bed and its trails, a car's shape with its walls turned from the eye; new "banks of snow stand along the roads, and the road is packed and rutted" and "a stage with many roads lays every bank piece and draws the nearest"
- [x] 4.2 `docs/features/weather.md`, `docs/features/README.md`, `docs/solutions/deep-snow-without-a-depth-buffer.md`

## 5. Gates

- [x] 5.1 Races 20 matched, golden frames same; rollback 50; looks; extras; the owner's race 1; sound; spec check
- [ ] 5.2 On the PC: perf, live test (and `-Split`), blind review
