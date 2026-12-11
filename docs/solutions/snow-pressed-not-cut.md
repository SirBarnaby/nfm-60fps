# Snow pressed by what touches it, not cut as a trench

*10-11 Dec 2026, from the owner's ask to rebuild the snow ("they are very choppy [...] Think of a
different system"; "the trenches of snow [...] rendering above the cars. It should never do that").*

## What happened

Five rounds had built the snow's marks out of pieces: a trench as wide as the body with berms of
chunky blocks, wheel trails cut into it, imprints of a car's outline, mounds at the wheels, each a
separate kind of polygon with its own drawing order among the car's polygons. Each piece looked
right alone; together they were choppy (blocks, steps between pieces laid once a tick, berms
standing through a car that crossed them) and the order they were drawn in decided what showed in
front, so the trench showed over the cars.

## What worked

- **One height field, pressed.** `SnowPress` keeps the snow the cars touch as heights on a fine
  grid (tiles of 16 by 16 cells, 6 units each). Wheels press a capsule along their path to where
  they will be a tick on, the floor by their load; the body presses its underside's profile where
  it is lower than the snow; a slide heaps snow on one side. Everything is the same surface, so
  ruts, walls and heaps are smooth by construction and there is nothing to order.
- **Draw a pressed tile as a hole in the bed plus a grid.** The bed's crack-free hole cutting
  (`SnowField.hole`) already existed for the trench; each tile cuts one rectangle and draws its
  cells. The bed's hole budget (1024) ran out with eight cars' tracks: holes cut in hash order
  left near tiles without one and the bed showed through as light patches. Cut the nearest first
  and cap the tiles drawn whole (480); the rest are flat marks.
- **Light a cell from its four corners.** Lighting each triangle by its own slope, or by the mean
  of its three corners, shades the two triangles of a cell differently where a rut's wall crosses
  the cells at an angle: teeth along every wall. The cell's four-corner mean gives both the same
  value and the wall shades smoothly.
- **Coarse cells average, never pick.** A 12- or 24-unit cell taking the lowest or highest corner
  under it made a sawtooth; a tent average of the change about it shows a narrow rut shallower
  and wider, with no steps.
- **Depth, not order, in software too.** `SoftDepth` fills the kept scene with each corner's depth
  as the card does, so the software picture shows what the card shows. Hidden verify runs keep
  the game's order, so the golden frames are unchanged. AGENTS.md invariant 11 makes it the rule
  for every addition.

## Also found

- **Waves the facets cannot draw are noise.** The bed's drifts were 300 apart on facets 110
  wide: under three corners per wave, so they read as random shards. Four facets per wave (75)
  showed the long slope and the steep lee, but still as hard blue and white stripes; six per wave
  (450 apart), rounded over the crest, wandering ridges and a shading half as steep (4.5) read as
  soft snow. Real wind waves lie across the wind; the old ridges ran along it. Facets 300 long
  along the ridges still read as long straight stripes from a car's height; at 150 the ridge
  line itself wanders between its corners and the bed reads as rippled snow.
- **Ask the other AI with the card's pictures, and believe it.** All the checks passed at cf621db
  and the other AI still rated the snow 3 of 10 ("jagged, faceted ice", "regular stripes",
  "serrated rut edges", "a loose chunk", "lavender puffs"). Each complaint had one cause: shading
  9 times steeper than the slope, rut walls narrower than a cell (teeth along a rut across the
  grid), one colour per cell instead of per triangle, a lip too low to read (0.22 of what was
  pressed out), and snow powder lit by the night stage's violet light instead of the snow's.
- **Flat colour on a grid steps along a diagonal.** With no colour per corner, a rut across the
  grid shows teeth a cell wide however it is lit; make the wall span two cells or more and give
  each triangle the light of its own three corners, so the steps are half a cell and faint.
- **A thing set at one height floats over waves.** The drifts were laid at the bed's level and
  floated over the troughs once the waves were deeper; each point now stands on the bed under it.
- **"Lies flat" was too strict.** Cover only on faces no higher than half their narrower side left
  most ramps bare; a slope from the face's normal (Newell's sums, either winding) covers them.
- **A grade must darken, not just mix.** Mixing a dark warm hill toward a grey sky in rain made it
  brighter; the target must be darker than what it grades.
- **Light from a wider slope, not a finer grid.** At 229b81a the other AI still saw "evenly
  machined troughs" with rows of teeth along the lips: each corner was lit by the slope one cell
  either way, so along a lip that crosses the cells' diagonals the two faces of a cell still
  differed. Lighting each corner by the slope two cells either way, easing the trench's blue in at
  the rut's edge, and letting the rut's width, walls, floor and lips wander with smooth world-space
  lumps (`SnowPress.lumps`) took the teeth and the machined look away for no more faces.
- **A slide hill must be ahead of the tyre, not beside it.** Heaps laid beside a sliding wheel's
  path were pressed flat by the next tick's path, which moves sideways into them: a slide left a
  pressed patch and no hill. Gathering what the tyre pushes across and dropping it as one hill just
  ahead of it on the outside (`SnowPress.hill`) lets the hill move out with the slide and stay where
  it ends.
- **Every polygon has a place in depth.** The blind review found polygons with no corner depth (sky
  bands, the game's dust and wreck shapes) drawn in order with no test. Sky and ground bands are
  farthest (hidden by anything with a depth, hiding nothing); a shape the game works out on screen
  takes its anchor's depth, as near as its object reaches (`RetainedScene.reach`), so a wreck's
  shapes are hidden only by what is in front of all of it; only what lies on the lens (drops,
  wipers, a flash) is drawn where its extra queues it, at the eye.
