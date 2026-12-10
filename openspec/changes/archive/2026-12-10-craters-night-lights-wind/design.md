# Design

## Context

Base: staging 9b4d3d6. The game draws in painter's order. The software renderer (hidden runs, golden frames, the
cloud) draws what it is given, last on top. The card draws the kept scene with a depth test: a polygon is shown where
it is no farther than 1% + 1 behind the nearest polygon that writes depth; sky and ground bands write none, and a
*mark* (`SceneRecorder.mark`, used for the cars' shadows) is tested but writes none. Race code is deterministic
(`StrictMath`, no random); the extras' drawing reads a copy of the race (`RaceView`, `Craters.SEEN`) and never writes it.

What was measured before the work (cloud, software renderer and the draw-order probe `-Dnfm.motiontest.order`,
`test/order.py`, stage 1, `-Dnfm.features=powerups`, keys `0:U,6:,30:C`, seed 7):

- Scenes 196 to 236: the depth test hides 118,111 pixels; "powerups under stage" 10,755 pixels in 5 scenes, 10,438 in
  scene 226: the road polygon hides the whole bowl, so the card shows only the lip, and a car in the crater is cut off
  at the road. The ground's patches (`Medium.groundpolys`) write depth too.
- In software `Explosions.bowl` draws every facet, far first, with no culling and nothing before them: the near wall's
  back and the floor show where the ground in front of the hole should hide them, and the water or snow in the bowl is
  drawn after the near lip it lies behind.
- Wipers: with `realism` in the dry the probe hides 1 pixel of them, so the depth test is not what hides them. They are
  queued only when the windscreen faces the eye, never in snow (`WeatherFeature`: `kind != Weather.SNOW`), and a blade
  is `max(0.35, 0.03 * length)` half-wide: a hair from the chase camera.
- Lights: `RainLight` lights rain and snow by every car's lamps within 2,200 units, the lit-drop budget handed out in
  car order with the player first; in dry weather the weather extra draws nothing, so no car lights anything. No light
  falls on the road, nothing casts a shadow, and only stages 10 and 14 are night.
- Wind: `Gusts` is two slow sines (0.25 on average, a squall every half minute); the snowfall's direction is fixed; the
  wind's loudness is `0.3 + 0.3 speed + 0.4 gust`, so most of what is heard is steady and tells nothing of the gust.

## Goals / Non-Goals

**Goals:** everything in the owner's message, each part finished for every stage (10 and 14 too), split screen, both
renderers, every window shape, hidden runs unchanged; the wheels on exactly the crater that is drawn; old recordings
play as recorded.

**Non-Goals:** no new shader, no stencil or real depth buffer in software, no light on the stage's own polygons other
than the ground and what stands in a beam, no shadows from the moon or the street, no change to how any car drives
outside a crater, no speed test (held by the owner since 2026-12-04).

## Decisions

### 1. A crater is a lattice of flat facets, and the wheels drive on those facets

`Craters` gets a second shape, used by races of recording format 12 on (`Features.WIDE_CRATERS = 12`,
`RaceLog.VERSION = 12`); a recording of format 10 or 11 keeps the shape at 9b4d3d6 (its `dip` and `outline`, moved
aside unchanged), so it plays back as recorded. The shape in use is fixed when the race is set up and copied to
`Craters.SEEN` with the slots; it is not new race state (it follows from the rules and from each crater's place).

Size 1 (a stick): `DEPTH 60`, `MOUTH 430`, `CREST 516` (1.2 mouths), `LIP_END 645` (1.5 mouths), `LIP 22`; bomb
0.5, wreck 0.75, `DEEPEST` 1.8 (108 at most where craters compound), `SMALLEST` 0.35, `CLEAR` 30.

The outline: `SIDES = 14` corners round. Corner `k` lies at angle `(k + 0.5 j) 2π/14 + turn` and at
`MOUTH * size * f` out, with `f = stretch(angle) * (1 + 0.2 lobe)`: `j` and `lobe` in -1..1 hashed from the crater's
place and `k` (as `lobe()` is now), `turn` its own, and `stretch` an ellipse of the same area whose long axis is 1.3
to 1.6 times its short one, turned its own way. Corner directions use `StrictMath.sin/cos`. `MOST_OUT = 1.52`. The
mouth is the straight-edged polygon through the corners: never a circle, each crater its own.

Rings at shares `u` of the mouth: bowl `0, 0.2, 0.4, 0.58, 0.74, 0.88, 1`, lip `1.1, 1.2, 1.34, 1.5`. A node (ring,
corner) has a height: `profile(u) * (1 + 0.25 chunk)` inside the bowl (two ledges, `STEPPED 0.5`, `chunk` hashed per
node, so neighbouring facets differ in depth), 0 on the mouth ring, `-LIP * lip(u) * (1 + 0.4 chunk)` on the lip (an
uneven crest), 0 on the last ring. The ground at a point: find the sector between two corners (cross products), write
the point as `a C_k + b C_k+1` (the two mouth corners as vectors from the middle), `u = a + b` picks the ring cell,
and the height is the plane through the three nodes of the triangle the point is in (each cell split along the
diagonal from node (n, k) to node (n+1, k+1); barycentric in `(a, b)`, which is linear in the point). So the surface
is exactly the triangles drawn. Where bowls overlap their depths add up to `DEEPEST`, else the highest lip, as now.

`dig` keeps a crater's whole lip clear of the pieces: the room found is divided by the crater's own farthest corner
(`LIP_END * max f`), which closes the open gap that the room ignored the ragged lip. `around` (the computer drivers)
passes the crater's own farthest crest and looks 2,000 ahead under the new rule (1,500 under the old). `near`, `at`
and what the snow and the clods read (`CREST`, `LIP_END`, `MOST_OUT`) follow the shape in use.

`Craters` gives the drawing its lattice (`rings()`, `sides()`, `mouthRing()`, `corner(slot, ring, side, out)`), for
both shapes (the old one as the rings and 22 sides it was drawn with), so `Explosions` has one drawing for both.

*Why not keep the closed formula and only change numbers:* drawn corners were on the formula but the facets between
them were not; with facets of uneven depth the difference would be felt. A lattice makes drawn and driven one thing
and gives real chunks. *Why a new format:* invariant 1; the mechanism (`Features.rule`) exists for exactly this.

### 2. A crater is drawn as a hole is seen

In `Explosions.bowl`, for each triangle of the lattice (corners on `Craters.SEEN.ground`):

1. Split it at the ground's height into the part above (lip) and the part below (bowl).
2. A part whose face is turned away from the eye is left out.
3. A part below the ground is seen only through the mouth: its corners are carried along their rays from the eye up to
   the ground's plane (`Q = E + t (P - E)`), the polygon is clipped there against the mouth (the mouth polygon as a fan
   of triangles from its middle: Sutherland-Hodgman against three edges each, boxes rejected first), and each clipped
   corner goes back along its ray onto the triangle's plane. That map between two planes through the eye keeps straight
   lines straight, so the clip is exact. The mouths of craters that overlap this one are openings too. With the eye at
   or below the ground's plane (a camera down in a bowl), or the crater more than 5,000 away, step 3 is skipped.
4. Order: everything far first by its middle's distance along the ground; the water or snow in the bowl (a fan at its
   level, clipped as in 3, the rain's rings only where it shows) after the parts under its level and the far side,
   before the near side's parts above it; rubble blocks in the same order, each after the facet it stands on, a block
   down in the bowl only if its foot is seen through the mouth.
5. The scorch is a ring from the mouth out to 1.08 lip ends along the outline (not a disc floating over the hole), a
   mark. Facets get more contrast (each its own shade, ledge tops lighter), rubble is more and bigger (up to 55 for a
   stick, was 30), some on the ledges.

A blast where no bowl is dug (a raised road, a recording older than craters) draws the scorch and rubble on the
surface only: the painted bowl under the surface goes.

*Alternative left:* Java2D clipping to the mouth's outline is exact in software but the card has no stencil for the
kept scene; one geometric clip serves both renderers and is what the check measures.

### 3. On the card, the flat ground beside a crater hides nothing below it

`Canvas.mark(boolean)` (to `SceneRecorder.mark`) is added: the next polygons lie on what is behind them. Used for the
scorch, the patches of light (decision 8) and the smouldering glow. In the game's own drawing, a flat piece at the
flat ground's height (`ContO.flat()`, `y` at `Medium.ground`) and a ground patch (`Medium.groundpolys`) are recorded
as marks while a crater's reach touches them (`FeatureBridge.craterBy(x, z, r)`, reading `Craters.SEEN`). Flat
polygons at the ground's height can only hide what is below the ground, which is the bowl and what is in it, so
nothing else changes; with no crater near, nothing is recorded differently (the pictures without craters stay as they
are). The software renderer ignores marks. A car's shadow in a bowl is lowered by the bowl's depth under the car
(`FeatureBridge.shadowAbove`). Proven in the cloud by the probe (the bowl's pixels hidden behind the stage under 2%,
it was all of them) and on the PC by depth shots and pictures.

### 4. Rain streaks on the screen

`Lens`: a running drop keeps its last six places and is drawn head first, then a tapering strip back through them
(width from the drop's to 15% of it, coverage 0.5 to 0.1). At rest drops run down by their weight; with speed more of
them run, faster, pushed outwards from the picture's middle; a gust leans them. A wiper's pass removes the drops it
crosses and cuts their trails there. `MAX` 128 to 192, at most 48 runners with trails (288 more polygons at worst).
Per player (`lens[p]`), on the windscreen from the helmet, inside the pane in split screen.

### 5. Wipers seen again

First find out, do not guess: the draw-order probe and pictures of a car from ahead (`-Dnfm.startview=around`) in the
dry with `realism`, in rain and in snow with `weather`, count the wipers' pixels drawn and hidden. Then: a blade is
`max(1.1, 0.06 * length)` half-wide, a dark rubber edge on a lighter arm so it reads on dark glass and on snow; the
weather's wipers run in snow as in rain (every car with a windscreen, slower passes, the helmet's too, clearing the
flakes on the screen through the same `Wiping` pass that clears drops); anything the probe shows hidden is fixed where
it is hidden. Formula 7 stays without (realism, "Every car has wipers").

### 6. One wind, seen and heard

`Gusts` becomes the wind of the race: `strength(tick)` 0 to 1, a sum of three slow sines (periods about 7, 17 and 41
seconds, from the race's seed) pushed through a curve that gives clear lulls (near 0) and gusts (near 1) several
times a minute, and `direction(tick)` veering up to 50 degrees either side of `Wind.of(seed)`. What the wind has
carried by a tick is a running sum of `strength * direction`, kept per tick as it is first asked for (a pure function
of seed and tick, so the same on playback and after a rollback; between ticks it is interpolated). `Fall` moves the
flakes and the drops by that sum instead of a fixed drift times a closed integral: in a gust flakes fly nearly
sideways and swirl more, in a lull they drop; streaks lean with the wind of the moment. `SnowBed.spindrift` and new
streamers off the bed's edges and the banks' crests scale with `strength` and run along `direction`. `WeatherSounds`:
the wind's level is `0.12 + 0.88 strength^0.8` (a little more with speed, at most 0.15), its pitch rises with it; in
rain the wind is heard while `strength` is above 0.3, as now. Sight and sound read the same number at the same tick:
when it is heard, it happens. The checks that pin the fall today (light while driving, short streaks) must still pass.

### 7. Night: one extra, three values

`features/night/NightFeature`, id `night`, switch "Night" (`xtranight`, look only, default Off; values Off, Lights,
Night; left out of the presets as the weather is: it is a choice of the races' sky). After the weather in
`Features.ALL`, so it grades the air the weather already graded and its light lies over the snow.

- **Night** grades a stage that is not night already as the game's own night stages are graded: the stage's light
  (`StageAir.SNAP`) is replaced by a night light modelled on stage 14's `snap(-50,-65,0)` and stage 10's (a share of
  the stage's own tint kept), the sky, fog and clouds darkened to match, and once the file is read `Medium.lightson`
  is set, so the lamp polygons light, the stars are out and `view.lightsOn` is true (the weather's lit rain and snow
  follow by themselves). A stage whose file says `lightson()` is left exactly as it is. The fog's start and density
  the race reads stay the stage's own (`StageAir.FADE`: drawing only).
- **Lights** (and Night) turn on decisions 8 and 9 whenever the lamps are lit.
- Picked: the settings row (from the switch), `-Dnfm.night=off|lights|night`, a `DevTool` command, a README row; and on
  the stage select a third pick under the weather, "Time: Day" or "Time: Night", toggled by the key K (N mutes the sounds), a click on it,
  and a controller button free on that screen. Night sets the switch to Night; Day sets it to Lights (Off stays a
  settings choice). A change reads the stage again, as a weather pick does (883e89d). The weather pick is untouched.
  Hidden runs read no cookie, so they have it off unless `-Dnfm.night` is given; `-Dnfm.autotest.weatherpick=time,clicktime,padtime` presses it (K, a click, the pad's top face button).

### 8. Every racer's lights

The cars' lamps (where each is on the model, which work, which brake) move from `RainLight` into a shared
`features/CarLamps`, read by the weather and by the night extra. With the lamps lit:

- a **patch of light** on the ground ahead of each car with a working headlight: a fan from the lamps, about 17
  degrees to each side, to 1,400 units, in five bands whose coverage falls from 0.42 to 0.09, warm white, in its own
  light (`Canvas.shown`: the night does not darken it); its corners on the ground (`Craters.SEEN.ground`, the snow
  bed's top in snow), a mark, moving with the car between ticks (`Canvas.moving`). One fan per car, from the middle of
  its two headlights (as built: two fans a car doubled the polygons for no difference seen at the game's scale); none
  beyond 6,000 from the eye; only while the car stands on the ground (not on a ramp or a piece, not in the air);
- a **red patch** behind each car with working tail lights, a half disc 125 out, coverage 0.16, 0.34 while it brakes;
- **glare**: a small bright star on each lit headlight turned to the eye and a red glow on each lit tail light
  (`Canvas.glow` for HDR), bigger near;
- **lit rain and snow shared fairly**: each of `RainLight`'s lit regions has an even share of what is left of the
  frame's lit budget (`Fall.lit`), so the first car's beams cannot take it all.

By day (lamps off) nothing of this is drawn; the brake lamps of realism are as they were.

### 9. Shadows in a beam

A 2D visibility sweep on the ground per fan: blockers are the other cars (their boxes from `CarShape`, turned as the
car is) and the stage's standing pieces (`view.piece*` with `pieceXY` or `pieceZY` at 90, and boxes higher than the
lamp). The fan's angles are a regular grid plus each blocker's two silhouette angles, so a shadow's edge is where the
silhouette is, not on a grid line; each sector between two angles is lit out to the nearest blocker on its middle ray
and dark beyond; each side of a sector also ends where its own ray is stopped, so a wall's edge is followed exactly.
A car in a beam has its planes turned to the lamp brightened (`CarLook.color`). (As built: no patch of light is drawn
on a wall's face; the shadow beyond the wall is.) It is worked out once a tick, so it moves with the cars.

### 10. The four further enhancements

1. **Smouldering craters** (`Explosions`): for 22 seconds a fresh bowl has ember flakes on its floor that flicker
   (drawn in their own light, not darkened by the night) and feeds a thin smoke wisp every three ticks into the
   particles; in rain or snow it steams white and is out in 8; under `powerups` (and the wrecks' blasts).
2. **Explosions light the night** (`Explosions` with `view.lightsOn`): for 10 ticks a warm disc in fading bands lies on
   the ground to 1,000 units round the blast (a mark) and the cars inside are brightened on the side turned to it.
3. **Splashing a crater** (`Explosions` with the weather): a wheel below the level of the water or snow gathered in a
   bowl, at speed, throws spray or snow (the weather's splash particles and sound) and lowers the level, which
   gathers again over 20 seconds.
4. **The next checkpoint glows** (`NightFeature`, lamps lit): `FeatureBridge` gives the view the checkpoint gates
   (middle, which way they span, the model's own width and height) and each car's next one, as the game's standings
   find it (`Madness.pcleared`); that gate's posts and the ground across it glow, the others' faintly; each pane shows
   its own player's.

### 11. Speed, the card, the races

- **Races identical:** only `Craters` is race code, and it is reached only when an explosion digs (powerups, wrecks):
  the 20 recorded races have none and must match, with `-Dnfm.verify.rollback=50` and with every look extra on
  (`cloud/check.sh looks`, with a night run added). No new race state. Everything else reads `RaceView`.
  `Medium.lightson` is a drawing flag; the stars draw from the effects' random stream.
- **The card draws all of it:** polygons and marks in the kept scene, placed per frame as everything else; no new
  shader, so no new Direct3D rule to trip on; the PC run is still the only proof.
- **250+ fps:** work is per tick and per pane on the card, never per frame. Clipping only for craters within 5,000 of
  the eye (16 at most, about 300 triangles each, boxes rejected first); patches of light only for cars within 6,000
  and before the eye (at most about 150 polygons a car for the nearest three, 40 for the rest); streak trails at most
  288 polygons; the wind's sum is one addition a tick. `-Dnfm.extras.cost=true` must show the night extra and the
  craters under 0.5 ms a scene in the cloud; speed itself is not tested (owner, 2026-12-04).

## Risks / Trade-offs

- A fast car may no longer be thrown by a shallower bowl → the lip's inner face is kept steep; `cloud/crater-drive.sh`
  measures it; if under 20 the gap is reported with its number, the requirement stays.
- Marks beside craters could let something show that the road hid → flat polygons at the ground's height hide only
  what is below the ground; the probe and the PC depth shots check it; pictures without craters cannot change.
- Dithered light on the card is a fine pattern, not a smooth glow → bands keep the pattern's steps small; the owner
  judges it on the card (sign-off).
- The patch of light is flat: it does not climb ramps or raised roads → it lies on the ground and on ground-level
  road; walls and cars in the beam are lit; said in the report, not called a limit.
- Clipping at the tick's eye while the card places frames between ticks → the edge may be a pixel or two off between
  ticks at 19 ticks a second, as every kept polygon is.
- Recordings of 2 to 10 Dec with craters already play with the chunky shape of 7f61de5 (it kept format 10): they
  cannot be told apart now; from format 12 on the shape follows the format.
- Much of this is look that only the owner can sign off: the report lists each sign-off.

## Migration Plan

`RaceLog.VERSION` 12: older recordings play by their own rules as before. The Night switch is a new cookie
(`xtranight`), off when absent. Nothing to roll back but the commits; each part is its own commit.

## Open Questions

None that wait for the owner: the four further enhancements are for the owner to keep or drop after seeing them.
