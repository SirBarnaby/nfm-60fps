# The weather

Switch: **Weather** (`weather`, cookie `xtraweather`): Off, Rain, Rain and
fog, or Snow; off by default until 1.0, in the Extras tab's Looks group.
Requirements: `openspec\specs\weather`.

Code: `src\nfm\lit\features\weather\` (`WeatherFeature` the extra, `Air`
what a stage's sky, light, fog and ground become, `Fall` the falling rain
and snow and the rain's splashes, `Lens` the drops on the screen,
`WeatherSounds`, `WeatherCheck`), `features\Weather` (what the weather is,
for the other extras) and `features\StageAir` (the lines of a stage's file
an extra may change). Its hooks in the game: `nfm.lit.FeatureBridge`
(`air`, `cover`, `Hooks.ground`, `Hooks.bed`), the stage loader in
`nfm.lit.GameSparker`, `nfm.lit.Plane` (what lies on upward faces),
`nfm.lit.audio.Sound3D` (looping beds around the listener).

**Only the look and the sound.** The weather reads the race through its
copy (`RaceView`) and never writes it; the road grips in rain and snow as
in the dry. The sky, the fog's distance and the ground's colour are read by
drawing only. The recorded races replayed with the weather on prove it:
`cloud/check.sh looks` plays them in snow, `cloud/check.sh looks
-Dnfm.weather=rain` and `"-Dnfm.weather=rain and fog"` in rain; each must
give 20 matched.

## The stage's air (`Air`)

As a stage's file is read, each line about its air goes through the extras
whose switches are on (`Feature.air`, `StageAir`): `snap` (the light),
`sky`, `fog`, `clouds`, `ground`, `polys` (the ground's patches),
`fadefrom` (where the fog starts) and `density`. The weather changes the
numbers before the game uses them, so everything built from them (the
models' colours, the sky's bands, the clouds, the HUD's tint) is made for
the weather. Every colour is worked out from the stage's own: a night stays
a night, a red evening keeps a little of its red.

| | Rain | Rain and fog | Snow |
| --- | --- | --- | --- |
| Light (`snap`) | 16, 13, 8 percent less red, green, blue | as rain | 3 and 9 percent more green and blue |
| Sky | four fifths of the way to a grey 0.72 times as bright | as rain | four fifths of the way to a pale grey |
| Fog colour | to a grey 0.8 times as bright | to a grey 0.84 times as bright, more of it | as the sky |
| Clouds | dark grey | as rain | pale |
| Ground and patches | a fifth darker | as rain | half hidden by snow at once, more as it deepens |
| Fog from | 0.7 of the stage's distance | a quarter of it, 1200 to 1800 units | 0.6 of it |
| Fog density | one step thicker | the thickest (2) | two steps thicker |

The sky is the stage's, so a switch turned during a race changes it with the
next race; what falls and what is heard follow the switch at once. The air is
graded when the stage is read, and the stage select reads the stage before
the weather is picked there, so each pick on the stage select reads the stage
again (`GameUi.weatherPick` returns whether it changed the weather): before
this, picking Rain and fog after Rain raced with Rain's fog, the next race
with Rain and fog's, which read as fog piling up race after race (the owner,
2026-12-10). The weather-pick autotest fails if the race's air is not the
weather picked (`FeatureBridge.airWeather`).

## What falls (`Fall`)

Every drop and flake has a place in the world: driving, turning and jumping
move you through it. Nothing is kept from tick to tick. The drops are a
pattern that repeats through the world in three layers (out to 350, 950 and
2600 units; 2900, 3600 and 2600 drops in each layer's pattern, about a
tenth of them in the picture at a time), and where each drop is follows
from the tick alone, so a race replayed rains the same.

- **Rain** falls 46 units a tick (each drop a little faster or slower),
  pushed by the race's wind (`Wind`, six times its speed). A drop is a thin
  see-through streak lying back along the way it moves past the camera, so
  at speed the rain slants towards you; its corners are given the drop's own
  move, so it falls smoothly between ticks. Farther drops are drawn wider
  and longer (or they would be less than a pixel), fainter, and sink into
  the fog's colour.
- **Snow** falls 6.5 units a tick, drifts two and a half times the wind and
  sways about its line; a flake is a small white diamond, a few pixels
  across at any distance. It stays a flake at any speed: at most 3.2 units
  long in the nearest layer (what it is seen from a standing car), never
  drawn out into a streak. Driving thins the snowfall only a little, so it
  neither thickens nor disappears: the faster the camera moves the fewer
  flakes are shown, down to 90% of them from 70 units a tick ("Snowfall
  stays light while driving", Owner, 2026-11-27 and 2026-12-01).
- Nothing falls nearer than 40 units ahead of the eye (the game leaves out
  a polygon that reaches the eye), below the flat ground, or outside the
  picture. The drops are queued by distance (one item per value of the
  game's distance measure), so cars, ramps and trees nearer than a drop
  cover it.
- **Splashes**: in rain, sites spread over the flat ground in front of the
  camera each make a small ring that spreads and fades over three ticks,
  with a little crown standing in the first. They are a ground item:
  everything that stands on the ground covers them.

## Rain and snow in the light (`RainLight`, `Fall`)

The owner's pick of 2026-12-02, "Lit rain and splashes": rain shows where
light catches it; and of 2026-12-04: "you can clearly see the streaks of
rain or snow, and only when we have our headlights active. Same for
taillights."

- **The sky behind**: a raindrop whose line from the eye goes on upwards
  has the sky behind it and is drawn at a fifth of its cover (`Fall.SKY_HIDES`
  0.8 hidden), fading in over about three degrees round the horizon; against
  the ground it is drawn as before.
- **Lamps**: each car's four lamps are the middles of its model's left and
  right front-light and rear-light polygons (`CarShape.light`), or where
  they would be on a model without them. They are lit on a night stage, the
  ones whose file turns the cars' lamps on (`Medium.lightson`, carried to
  the extras as `RaceView.lightsOn`); by day only a braking car's tail
  lights are, and faintly (the owner, 2026-12-05: "too pronounced during
  daytime stages. Should be more faint"): a fifth as many of the light's
  drops as at night (`RainLight.DAY_SHARE`), each at 0.4 of a night's
  brightness (`DAY_LEVEL`). Wrecked cars' lamps are dead. Only cars whose
  beams can reach the picture are looked at: within 5,260 units of the eye
  (`SEEN` and `BEAM_LONG`).
- **What the lamps light** (the owner, 2026-12-05: at night "the cone seems
  too small, and too harsh at the ends. It should be more natural. Further
  out, and smoother at the ends"): a headlight's beam is a cone 3,060 units
  long (`BEAM_LONG`; 1,300 before), 14.2 wide to each side and 7.1 up and
  down at the lamp, opening 0.59 of its length to each side and 0.19 up and
  down, its middle falling 0.015 along it. Its light fades smoothly, as
  light does, down to nothing at its end and its edges, with no edge where
  the lit streaks stop: as `exp(-3.22 (u² + r² - u² r²))` (u the share of
  its length, r 0 on its middle and 1 at its edge), so along its middle as
  `exp(-3.22 u²)`, across it at the lamp as `exp(-3.22 r²)`, and evener
  across it the farther out it is, as light spreads in what falls while it
  fades. It reaches `Fall.GLITTERS`, the faintest light a drop still
  glitters in, all round its edge and all over its end (`BEAM_FADES`), so
  the whole cone glitters and nothing past it. Before, the beam stopped at
  2,700 units with a twelfth of its light left there, and at edges a tenth
  lit (the blind review of 2026-12-06 found those edges). The beam is
  looked at in three boxes along it. A tail light lights what is behind the car within
  170 units (260 while the car brakes; coasting it glows at 0.7 of a
  braking one's, `TAIL_LEVEL`). A drop or flake there
  glitters by how near the beam's middle and the lamp it is, by the light
  it catches over the faintest a drop glitters in (`Fall.litLook`: none
  there, so at the beam's end and edges the lit streaks dim to nothing and
  none stop at a line): drawn twice that of the way to the lamp's colour
  (warm white ahead, red behind), so all of it from about half-lit
  (`LIT_TINT`), solid from about a sixth lit (`LIT_COVERS`; the light's own
  drops, not seen in the dark, covering only that), twice as thick at
  most, with a glow; a flake up to 4.2 times as wide (`FLAKE_LIT_WIDER`),
  still as long as it is wide, so it never becomes a streak.
- **Many in the light, few in the dark**: the layers' drops lie 500 to
  1,400 units from the chase camera where the beams are, and there they are
  sparse, so the light has a pattern of its own (`Fall.BEAM_DROPS`, 12,000
  drops over a square 2,600 wide and 300 high, falling and blowing as the
  layers' do, drawn out to 4,000 units from the eye, `LIT_FAR`, so a beam's
  far end is in the picture), looked at round each lit place
  (`RainLight.regions`: three boxes along a car's beams, one round its tail
  lights) and shown only where a lamp lights it, each drop once where two
  lit places overlap. At night the
  rain in the dark is drawn at 35% of its cover in the night sky's colour,
  the snow at 45% in white greyed by it (`NIGHT_DROPS`, `NIGHT_FLAKES`). In
  the checks' scene a car standing at night shows about 140 lit drops a
  frame from ahead and 1,670 from behind, and 1,650 lit flakes, 5 times
  the size of those in the dark; lit drops cover 0.68 of their pixels
  against 0.07 in the dark. Its beams light drops out to 3,060 units,
  about 650 a frame beyond 2,000. Along them, for the room the light's own
  drops have in each eighth of their length (the slices farther out are
  bigger, as the cone widens, so they hold more lit drops in all), 3.1 in
  each 100-unit cube are lit a frame in the first, falling step by step to
  0.57 in the last, their light from 0.51 to 0.055; drawn, those of the
  last cover 2% of what those of the first do; none are lit past the end.
  Across them alike: 5.6 on the middle falling to 0.55 at the edge, their
  light from 0.62 to 0.058, drawn 1.3% at the edge, and none past it. By
  day a braking car lights about a sixth as many as at night, at 0.16
  against 0.40 on average.
- **Haze and halos** (the owner, 2026-12-10: "make rain look better in the
  headlights/taillights"): at night each lit beam of a car within 90 units'
  reach of the eye is a soft haze, 6 parts along 0.75 of its length, each a
  level sheet and one turned to the eye, faint (0.16 of the light) and
  glowing; each lit tail light has a red halo, two hexagon rings turned to
  the eye, 46 across (70 braking); by day only a braking car's halos. The
  lit streaks are thinner (0.3 wider than a dark one, not 1) and each drop
  glints at its own strength (0.45 to 1), so a beam reads as many fine
  sparks rather than a few broad bars; crowns on the cars at night are
  dimmer and smaller.
- **Crowns on the cars**: twenty points on each car's upward faces (its
  roof, bonnet and boot, chosen by area, the same every race) take turns
  every two to five ticks to throw a crown, a spike of water that stands up
  and falls back, with a fleck to each side, drawn on the car's body in
  its own frame (`Canvas.onBody`), so between ticks it goes with the car
  and turns as the car does, and stands in front of or behind the car's
  faces by where it is (the owner, 2026-12-12: raindrops on the car "seem
  to be stuttery, and they have a bad render order"; `WeatherCheck`
  "the rain's crowns stay on the car"). The haze in a beam and the lights' glints on a
  wet road go with the car the same way. Cars farther than 2,200 units or
  behind the eye are left out.

## The wind (`Gusts`)

"Rain and snow have more oomph" (Owner, 2026-11-27); "Wind should carry
snow a bit, it should move snowfall, and wind should be dynamic so if I
hear it then it happens" (Owner, 2026-12-10). One wind blows through a
race, and everything the weather does with wind reads it, so what is heard
is what is seen.

- **How strong** (`Gusts.at`, 0 to 1): three waves from the race's seed,
  of 6 to 8.5, 14 to 20 and 34 to 48 seconds, weighted 1, 0.75 and 0.9,
  summed and passed through a smoothstep curve, so it rises into a gust
  and falls into a lull rather than blinking, with a gust every 20 to 40
  seconds and lulls nearly calm.
- **Which way** (`Gusts.way`): the race's steady wind (`Wind`), turned up
  to 50 degrees either way by two slower waves (20 to 30 and 45 to 70
  seconds), most in a gust.
- **How far it has carried things** (`Gusts.carried`, `Gusts.sum`): the
  running sums of the strength and the way, kept tick by tick (memoised,
  grown as the race goes on), so a flake's place is a formula of the tick:
  a race replayed or rolled back blows the same.
- **What falls**: in the calm 80% of the drops are shown, in a gust all of
  them; snow is carried sideways along the wind, many times further in a
  gust than in a lull, and swirls a little less in a gust (its sway is
  taken over by the wind). Lit flakes are picked wider by their sway and
  kept by where they end up, so a beam's edge stays full.
- **Spindrift and powder** (`SnowBed`, `Snow`): spindrift blows over the
  bed with the wind (12% of it in a lull, all of it in a gust), each
  streamer along the way the wind blew when it rose; the powder a car
  throws is turned by the wind.
- **Sound**: the wind is heard as loud as it blows: `0.12 + 0.88 gust^0.8`
  plus a little more at speed, its pitch rising in a gust; the rain is a
  quarter louder in one.
- **The screen**: the drops running on it lean with the gust.

`WeatherCheck` "gusts and lulls over two minutes" measures it over a
replayed race (gusts and lulls, the snow carried far further sideways in a
gust, the spindrift with it, the wind's loudness following its strength)
and "the same every time" plays it back and rolls it back.

## The thunderstorm (`Storm`)

In rain, lightning strikes 5200 to 13000 units from the player: the first
6 to 22 seconds into the race, then every 13 to 40 seconds (96 strikes at
most), when and where from the race's seed. A bolt is nine joints from the
cloud to the ground, each a step aside of the last, with one branch from a
joint a third of the way down that ends in the air; a pale glow around a
white core, drawn facing the eye and only when it stands ahead of it. It
flickers for five ticks (there, there, gone, back, fading) and the whole
picture pales with it for three of them (34%, 16%, 24%), unless the
**Explosion flash** switch is off. The thunder is a recording
(`sounds\CREDITS.md`), heard through the 3D sound from the way the bolt
struck, a tick later for every 420 units (two thirds of a second at the
nearest, a second and a half at the farthest), quieter the farther off. None in
snow.

## The wet road's shine (`Reflections`)

In rain, a car with two wheels or more on tarmac (not dirt, grass or a
bumpy surface) shows a slight reflection of its lights on the wet road for
an eye within 3400 units: two faint streaks stretched towards the eye, red
from the tail lights (longer and glowing while the car brakes) and pale
from the headlights, brightest by the light and narrowing and fading
towards the eye ("The wet tarmac shows the lights", Owner, 2026-12-01).
No mirror of the body. Drawn with the ground, under the cars.

## On the roads and the cars

The game mixes one colour into every upward-facing polygon (`Hooks.cover`),
by one share for the stage's pieces and another for the cars, as much as the
polygon holds by its slope (`Plane.holds`, since 10 Dec 2026, "Snow lies on
ramps and obstacles": all of it up to 30 degrees, none past 55, either side
up; it used to be only a polygon less than half as high as it is wide, which
left most ramps bare); glass and wheels are left alone (`Plane.weathered`).
In snow the colour is the bed's own level snow (`WeatherFeature.SNOW_COVER_RGB`,
about #e0e8f5), so a ramp's top is the same blue-white as the bed round it (until
11 Dec 2026 it was the ground's neutral white, which left a tan ramp's top a
grey slab). A slope between, too steep to hold it all, takes the side's
frost (below) for the share of its own colour the cover leaves, not of the
whole face, so the stage's own colour shows no more on it than on a side or
a top (until 11 Dec 2026 a ramp's slope at 40 degrees showed nearly a third
of its tan through, a beige-grey slab among the snow).

What the cover does not reach, and the far land, the weather grades too
(`GameHooks.grade`, "The stage's far land and pieces suit the weather", Owner,
2026-12-10: "some maps have a sort of a background and terrain color which
does not coincide well with rain or like snow"):

- **Snow**: a stage piece's sides, walls and steep faces are mixed 80% of the
  way to a cold frost (`WeatherFeature.SNOW_SIDES_RGB`, #c4d2ea, the bed's
  shaded blue lightened) by how little they hold (60% of the way to #d2dbe8
  until 11 Dec 2026, when a tan ramp's steep face still read as sand), and the far hills 90% to a cold white before the haze is laid on
  them (`Medium.drawmountains`); a wheel's dust off a covered road takes the
  road's cover (`ContO.pdust`).
- **Rain**: every face of a stage piece is mixed 30% of the way to the
  sky's grey darkened by 55%, the hills half way to it darkened by 60%, and
  the ground and its patches are wet earth (`Air.wet`: 80% as bright, their
  colour 40% of the way to grey).
- At night the snow's colours are dimmed by the stage's light as the bed's
  are; a car and its lamps keep their own colours.

- **Rain**: a sheen of the sky's colour, a fifth on the roads and an eighth
  on the cars.
- **Snow**: the bed's level blue-white, on the roads and the pieces' tops
  from 82% when a race starts to 95% at the cap (79% to 92% until 11 Dec
  2026, when a tan ramp's top still showed a grey cast), on the cars' roofs
  and bonnets from 33% to 38%. Over the flat ground
  the road's own packed snow lies on top (see **The road** under The snow
  bed).

## Snow gets deeper

The snow's depth runs from 0.3 when a race starts to 1 after four minutes
of race, and stays there (`snowAt`). Once a second the ground's and its
patches' colours are worked out again from the stage file's own
(`Air.groundUnder`: 91% hidden at the start, 98% at the cap, as a quarter
of a metre of snow hides nearly all of it) and handed to the game
(`Hooks.ground`), with the roads' and cars' shares above.
`Weather.snow()` gives the depth to the other extras.

## Drops on the screen (`Lens`)

In rain, drops land on each player's screen: 0.4 a tick standing still, 0.6
more at top speed. A drop grows in, sits for 2 to 5 seconds and dries
away; nearly half of the large ones run, pushed outwards from the middle
by the air at speed and down by their weight, drawn out along their way. A
drop is a few polygons fixed on the picture (`Canvas.screen`): a pale
see-through body, a bright glint at its upper left and a darker rim below.

**Behind another car** (within 1200 units ahead, in a cone that widens with
the distance, the car on the ground and moving) its spray reaches the
screen: up to 2.6 more drops a tick right behind it, most of them fine ones
that dry within a second.

**Streaks** ("enhance rain streaks on the screen", Owner, 2026-12-10): a
drop that runs leaves the wet way it came, a see-through strip tapering
back from the drop through the last seven places it passed (one every three
ticks); more drops run, and faster, at speed, and the wind leans them.

In the chase views the drops lie over the whole picture, under the HUD. In
the helmet cam they are on the windscreen: over the bonnet, under the car's
inside (`DrawQueue.afterFirst`). In snow a few flakes land and melt.

## The wet road (`Wet`)

- **Mist**: a car going faster than 12 units a tick raises pale puffs
  behind its rear wheels, fullest from 60; they spread, drift with the wind
  and thin out within a second.
- **Water off a sliding tyre**: a wheel that slides sideways, spins or is
  locked by more than 2.5 units a tick throws drops outwards from the car
  and up, with a puff of mist, the most at 14.
- **Rooster tails and bow spray**: above a quarter of that mist each rear
  wheel also throws a tail of spray up and back, higher with speed, and
  above a third the front wheels throw spray out to the sides (up to 900
  puffs live at once).
- **Only on the ground**: a wheel throws water only while it touches the
  ground (`RaceView.contact`); a car in the air throws none.
- **Powerslides**: a hard slide throws 2 to 8 drops a wheel a tick, more
  with speed, and one to three puffs of mist, and splashes the player's own
  screen ("Slides and rams throw spray and snow", Owner, 2026-12-01).
- **Rams**: two cars that ram throw a burst of water from between them, a
  splash is heard, and the screens of the players in it are splashed.
- **No puddles** (Owner, 2026-12-01: "NO puddles, remove them"): none lie
  along the track. Rain and snow do gather in a crater (Owner, 2026-12-10:
  "Rain should collect + snow"): see `docs\features\powerups.md`.

The spray's particles are the extras' shared `Particles`, marked as water so
the rain does not beat them down as it does smoke.

## Smoke in the rain

In rain every puff of the extras' particles (smoke, dust, steam; not sparks,
not clods, not the spray) ages 1.4 ticks a tick, keeps a quarter of its lift
and is pushed down 0.16 units a tick more each tick (`Particles.tick`,
`RAIN_AGES`, `RAIN_LIFT`, `RAIN_SINKS`): an explosion's lasting cloud is
thinner late in its life (250 ticks on, about half its puffs left against
all of them in the dry) and hangs lower over the ground.

## The grid's dry spots (`DrySpots`)

A race that starts in rain leaves a spot where each car stood, a little
bigger than the car with a soft rim: the ground's own colour 16% brighter
than the wet road round it ("a slightly brighter patch under each car",
Owner, 2026-12-01). Once its car has driven off a spot is wet again in
twelve seconds. Weather switched on more than two seconds into a race lays
none. In snow there are no spots and a car's stand on the grid presses no
shape into the bed: the grid is as white as the rest (Owner, 2026-12-02,
picked "Remove them").

## Sound (`WeatherSounds`)

Real recordings (`sounds\CREDITS.md`), looping around the listener through
the 3D sound's beds (`Sound3D.bed`: a flat source whose loudness follows
over a third of a second): rain all around, louder at speed; from the
helmet cam of a car with a roof the rain is quieter and its drumming on the
roof is heard; in snow, wind. A splash is heard where a car rams another in
the rain. Classic sound hears none of it.

**The tyres** ("Weather sound: continuous tyre-surface beds", Owner,
2026-12-02, picked "A"): every car's tyres are heard from the car on the
wet road and in the snow, not only the player's, as a stream of its own
(`Sound3D`'s tyre voice). Its recordings are laid grain by grain, 80 ms
grains from random places in them (`EngineGrains.Skid`, as the skids are),
so no loop point and no rhythm is heard: the old snow loop was cut from
footsteps in snow, and its step was heard. How loud follows how the car
rolls (`WeatherFeature.tyreRoll`): its speed over the ground (in full from
150 units a tick) times the share of its wheels on the ground, so a car in
the air is silent. On the wet road a tyre's hiss (`tyrewet`, from a car
passing on a wet road), and from a third of full speed the water it throws
up (`spray`); in snow a tyre pressing through it (`tyresnow`, cars driving
over snow), and from a third of full speed the swish of wet snow
(`tyreslush`, cars on a wet snowy road). Each is bent only a little with
speed: speed shows in the level.

## Wipers (`Wiping`, `features/Wipers`)

In rain (with or without fog) and in snow every car with a windscreen
wipes it ("add back windscreen wiper that was visible on car previously",
Owner, 2026-12-10: the blades are thicker now, at least 1.1 units and 6.5%
of the glass, so they are seen again from the chase camera). `Wipers.build` finds the windscreen on the car's model as the
damage extra does (the glass that faces forward most over the biggest area,
with every pane in its plane), and places two blades on it that wipe the
same way: pivots at 47% and 93% of the way across the foot of the glass,
each blade 42% of the glass's width or 85% of its height at most, shortened
until its end stays on the glass through the whole wipe (a windscreen
narrows towards the roof). A blade and its arm are two flat polygons
standing half a unit off the glass, four polygons a car. A wipe takes 24
ticks there and back, from 4 to 86 degrees up from the foot; each car is 7
ticks behind the one before, so they do not wipe as one. A wasted car's stop
once parked. They are drawn right after their car, for the cars whose
windscreen faces the eye within 4500 units. An open car has none.

From the helmet of a closed car the player's own are drawn as the car's
inside is: on a plane across the car 8 units beyond the dashboard's, their
places slopes from the eyes, under the inside so their pivots hide in the
scuttle. They sweep from 3 to 110 degrees, past upright, so the left blade
clears the middle of the view. The drops on the screen that a blade crosses
are wiped off (`Lens.wipe`), and each wipe is heard quietly from inside: a
recording of a blade over wet glass, through the 3D sound.

## Rain washes the car

Built into the damage extra's dirt (`DamageEffects.dirt`), which reads the
weather through `features/Weather`. In rain the dust on a car washes off,
all of it in about twenty seconds, and wet soft ground does not dust the
car. Instead a wheel sliding, spinning or locked on soft ground in the rain
throws mud: a second stain (`CarState.mud`), the ground's colour 45%
darker, laid in splashes (`RealismFeature.mud`): some polygons thick with
it and their neighbours clean, the low ones first, reaching well above
where dust stops. The rain washes mud off twenty times slower than dust.
With the damage extra off there is no dirt to wash.

## The snow and the cars (`Snow`)

Looks and sound only, from the race's copy; in snow, not in rain.

- **Trails**: the wheels and the bodies press the snow (`SnowPress`, see
  **Pressed snow** below); the snowfall fills a rut in again within a
  minute.
- **Heaps**: low mounds with sides and a top (six sides, a ring and a peak;
  the sides turned to the light paler than the others), up to 62 units wide
  and 24 high, 160 at most. A wheel sliding sideways faster than 4 units a
  tick throws snow to the outside of the slide, where it lands 55 to 80
  units beyond the car's side and piles up (snow that lands within 110
  units of a heap grows it). A wheel through a settled heap flattens it.
- **A car on its side or roof** pushes a growing heap along (drawn moving
  with it) and leaves it where it stops, a full heap after about two
  seconds' slide; the lump is heard (a recording, through the 3D sound).
- **Wheel arches**: snow packs into them while a car drives on the ground,
  full after thirty seconds: a thin crescent hugging the top of each tyre
  on the side towards the eye, a quarter of the tyre's half width out from
  its middle, so the tyre and the body in front of it hide it but where the
  arch is open, 35% of the way to the bed's shaded blue (`Snow.ARCH_IN`,
  `ARCH_SHADE`; until 11 Dec 2026 a white one in the tyre's outer face,
  which the other AI saw as "a sharp white wedge" over the front wheel).
- **Open backs**: DR Monstaa's bed and M A S H E E N's rear deck (found on
  the model: the biggest level panel behind all the glass) are two fifths
  full when a race starts in snow and full after 45 seconds: a mound whose
  foot stands at the top of the bed's walls. A landing after twelve ticks
  or more in the air knocks all of it out: lumps that stay on the ground as
  a heap, puffs of snow, and it is heard. A ram pushing 3 units a tick or
  more shakes snow off both cars, in puffs: three fifths of what is in
  the arches, two fifths of what is in an open back.
- **Landing**: any car landing after a jump throws up puffs of snow.
- **Blasts**: an explosion (`Weather.blast`) throws the snow round it
  outwards: trails, heaps and car shapes within 240 units are gone, nine
  heaps ring it about 300 units out, and puffs fly. The ground under it
  stays white, and nothing melts the snow, not even a burning car: the dark
  patches of bare ground these used to leave are gone (Owner, 2026-12-02,
  picked "Remove them": "remove the slumps").
- **Thumps**: a drift is heard bursting only when a car goes through it at
  more than 45 units a tick, and a heap a car pushes on its roof only once
  it is more than half grown; a hard landing that empties an open back is
  always heard.
- **Sound**: every car's tyres press through the snow, and swish through
  it at speed, as loud as the car rolls on the ground (see **The tyres**
  under Sound).

For a look at them in a screenshot, `-Dnfm.weather.show=true` (with
`-Dnfm.weather=snow`) starts the race with six heaps beside the player's
car and every arch and open back full; with `-Dnfm.weather=rain` lightning
strikes every three seconds ahead of the player's car and stands for two.
`-Dnfm.weather.depth=1` has the snow lie at its cap from the race's start
(0.3 to 1, as `snowAt`), for a look at the deepest bed without four
minutes of race.

## The snow bed (`SnowBed`, `Snow`, `SnowField`, `SnowRoads`)

### Concept B: sculpted faceted drifts (12 Dec 2026)

The owner asked for three example pictures of a better snow and picked B
("Approach B looks great. It is chunky, and it simultaneously solves all
issues I had with the snow."); the pictures are in the project files under
`nfm-lit/round-1212/concepts/`, made in Blender from the game's own car and
colours. What changed from the bed described below:

- **Drifts** (`SnowField.top`): along the wind each drift rises as
  `(t / 0.8)^1.6` over 80% of its 660-unit gap (11 m, as the concept's) and
  falls as `1 - ((t - 0.8) / 0.2)^0.7`, a sharp crest and a steep lee. Its
  top is `deep * (BASE + swell + DRIFT_UP * shape * crest)`: troughs 15 to
  22 units up at the cap, crests up to about 62, each crest rising and dying
  along its ridge (`crest`, 0.2 to 1 of its height over about 1100 units),
  the ridges bent and wiggled so none runs straight. `SnowField.highest`
  (78, 1.3 m) caps all of it.
- **The road lies low** (`SnowField.ROAD_SNOW`, 3 units): its snow packed
  near the ground; `SnowRoads.drawBank` stands a chunky windrow on each edge,
  `BANK_HIGH` 1.8 times the bed's depth over the road's snow, lumpy along
  the road (`BANK_LUMPS` 0.4) and in chunks of 40 units near the eye.
- **The lee of the roads** (`SnowField.lee`): at the start a grid of 40-unit
  cells is marched upwind from each road box; downwind of a road the snow is
  heaped by `hump(d)` (rising from 40 out, highest 200 out, gone at 520),
  lumpy along it, up to 1.2 times the bed's depth more.
- **The whole car moulds the snow** (`SnowPress.plough`): where the body's
  underside is lower than the snow, the body's profile across it is swept
  along its way, a wall from its side up to the snow over `SnowPress.wall`
  (2.5 units up a unit across, at least 2.5 cells, so it runs smooth across
  the cells and never in steps), berms of half what it pressed out past the
  wall, and a bow before the nose. A straight run's wheel heaps hold at most
  `STRAIGHT` (0.6) of what a heap holds, so a slide's hill stands higher.
- **Snow deformation quality** (`snowdeform`, `SnowPress.quality`): Low,
  Medium, High (the default, and hidden runs) and Ultra press in cells of
  12, 9, 6 and 4 units, keep tiles within 900, 1200, 1600 and 2200 units and
  draw far marks within 2500 to 5500; changing it clears what was pressed.
- **Shards** (`SnowBed.spindrift`): each streamer is now a flight of 2 to 7
  small triangles (about 4 units) that leave a crest upwind of it one after
  another, hop over the lee and run low over the field, each placed for the
  next tick so it moves smoothly; many in a gust, hardly any in a lull. The
  falling flakes are triangles too (`Fall.streak`), as much of the view as
  the old four-cornered flake.
- **Breaking a crest** (`SnowBed.through`): a car into a crest higher than
  its floor throws powder and lumps, its trench is cut, and the snowfall
  builds the crest again in 45 seconds; the old separate drift pieces are
  gone (the crests are the bed's own).

- **Trenches cut anywhere** (`SnowField.cut`): the bed under a trench is cut
  out at any distance from the map's middle (areas are measured from a
  polygon's own corner, and repeated corners dropped), and the bed and the
  road's banks are kept as wide as the scene the frames between ticks turn
  into (`SnowField.keptSideways`), at the focus the camera has (a split race
  keeps the stage select's). What a race tick presses reads the drift
  wherever the eye is (`SnowField.settled`). A face turned from the eye is
  left out only when the eye lies more than a tick's move behind it, so the
  frames between ticks find no hole in a trench's walls, and the lid over
  the snow a car presses a tick ahead lies on that snow as it was, only
  where the car changes it (no plate across an older trench).

What is not yet as the concept: near the eye the concept's facets are about
40 units apart, the game's 60 by 90 (smaller ones would take 1.5 to 4 times
the facets each frame).

"Snow is a bed over the whole map" (Owner, 2026-11-27), and since 3 Dec
2026 a deep one, as in the picture the owner asked to have "1:1 in the
game" ("Snow lies about forty centimetres deep at most, and cars plough
through it": the owner picked "Deep like the picture", which lifted the
cap of about 10 cm). The bed is `SnowBed.deep`: 14.2 units deep when a race
starts (10 units and 30% of the 14 more) and 24 (40 cm, at 60 units a
metre) after four minutes. Its top stands between 0.55 and all of that,
three quarters on the whole (`SnowField.level`): there the road's snow lies
and the trails are cut from. Nothing of it is part of the race: grip and
the cars' way are as in the dry, and a car's wheels stay on the ground, so
it sits in the snow.

- **The bed in waves** (`SnowField`, "Snow lies as a faceted bed the trails
  are cut into"; "The wind shapes the snow in waves across the map", Owner,
  2026-12-10: "if wind carries snow, then it can be a little bit mimicking
  the waves"): out to 3800 units from the eye the bed's top is a grid of
  cells 150 units along the ridges and 75 across them (300 along until
  11 Dec 2026, when the ridges still read as long straight stripes), their corners up to
  0.15 of a cell off their places, each split into two flat-shaded
  triangles. The corners stand on the waves the wind has cut: ridges across
  the wind, 450 apart (six cells), bending 150 units either way over 2200
  and wandering 90 more over 520, so no two run side by side for long
  (110 over 2600 and 40 over 650 until 11 Dec 2026, when they still read as
  long regular stripes);
  along the wind each rises over about three quarters of the way to its
  crest (0.74, give or take 0.05) and falls more steeply on its lee, rounded
  over the crest and in the trough (a smoothstep), from 0.55 of
  the bed's depth in a trough to all of it on the crest, the crest rising and
  dying away along the ridge over about 1100 (0.6 to all of its height;
  1500 until 11 Dec 2026),
  give or take 4% at each corner (the same every frame and every race; the
  wind of the race's start sets their way). On a road the snow is the bed's
  own, packed down to 0.3 of that relief about the bed's level; a corner on
  a road, or of any facet whose middle lies on one, is packed, so the
  road's snow and the bed's meet with no seam. Each facet is lit by its
  slope from one side (the sun from across the ridges), in the picture's
  colours: towards the light near white (`SnowField.WHITE`), away from it
  a pale blue (`SnowField.SHADOW`, #aec3e4), level snow in between, so the
  long slopes lie white and the lees blue, the slope shaded as if 3.8 times
  steeper than it is (9 times, a deeper blue and a shard every 300 until
  11 Dec 2026, when the other AI rated the snow "jagged, faceted ice"
  3 of 10; then 4.5, until it saw "long, regular, triangular stripes");
  a darker stage's light dims
  every colour of the snow, 80% as one level and 20% by the light's own
  colour (`SnowField.NIGHT_HUE`: the stage's ground, graded to the snow's
  white, against that white), so under night 10's purple sky the snow is a
  dim violet-blue, not grey (all as one until 11 Dec 2026, when the other
  AI saw "the purple sky and gray snow"; 35% by the light until the same
  day's next look, when it saw a purple "effect"), and its fog fades it
  (`Canvas.shown`).
  None is drawn from under the ground; round a crater near the eye an
  octagon is cut out of it where the crater's lip ends
  (`SnowField.craterHoles`), so the bed lies over the lip's low outer edge
  and nothing of the bowl (whole facets were left out until 11 Dec 2026: a
  flat bare patch up to 300 units long round a crater).
- **Deep across the whole map** (the owner, 6 Dec 2026: "snow must have
  depth across all the map, not just a texture on the ground"): past 3800
  the bed goes on, as deep, as far as the game draws the stage's pieces
  (4.5 times where the stage's fog starts, `SnowField.fogFrom`), in bands
  of bigger facets: each band's facets twice as long and wide as the one
  before, a facet split while its middle is nearer than 3800 times 1.41 a
  band, so far facets look as big on the screen as near ones and the whole
  map costs a few hundred more. Every corner is one of the near grid's, and
  a smaller facet's corner on a bigger one's side is moved onto that side,
  so no pixel between them is left open. Far off the drifts give way to a
  plain whose corners stand at random heights within the bed's depth, as
  the picture's far snow lies in patches, shaded less steep and softer
  with distance.
- **Over the raised road** (the draw-order check of 5 Dec 2026): some of
  the game's flat road pieces stand up from the ground in places (the humps
  beside `sideoff` and `bsideoff`, up to 105 units high, the bumps of
  `bumproad` and `froad`), and the game draws them with the road, before
  everything else; the bed drawn after them hid them where they stood in
  front of it (stages 3, 4, 9 and 16). The stage's loading hands their
  raised polygons to the extras as triangles (`RaceView.bumps`); a corner
  of the bed's grid near one stands half the bed's depth (`OVER_BUMP`) over
  the highest of it within the facets that meet there (looked for at 9 by 9
  places across them and at its own corners), so the snow lies over the
  hump, shaped by it, wherever it is. The ruts, the banks, the drifts and
  the heaps stay off it (they would lie inside that snow).
- **Nothing is left out at the eye** (`Ahead`): the game leaves out a
  polygon with a corner at or behind the eye, so a big facet or a trench
  under the camera would leave a hole at the bottom of the picture; every
  polygon of the bed, the road's snow, the banks and the trails is cut
  where it comes nearer than 40 units along the way the eye looks, and the
  part ahead of that is drawn.
- **The road** (`SnowRoads`, "Snow stands in banks along the roads, and
  the road is packed and rutted", Owner, 2026-12-03): the road's snow is the
  bed's own, packed down (above). Along
  each long piece (at least 1.6 times as long as it is wide) run the ruts
  of the traffic before the race: a car's track, two ruts 24 wide about
  120 apart, every 190 units across give or take a fifth, two places in
  five taken, weaving 12 units to either side over 1800; their places
  across follow from where they lie, so they run on from one piece to the
  next. Within 1800 units a rut is a floor between a lit lip and a shaded
  one, farther a single strip that fades out by 6000.
- **The banks**: along every edge of a level piece that no other piece
  meets (found in 20-unit steps, 30 units out), a bank of snow reaches 230
  units out, its crest 0.9 times the bed's depth and 6 more above the
  bed, give or take nearly a half: a steep face up from the road, a top
  falling a little outwards, a long slope down to the bed. Past an outer
  corner of the road it runs on 140 units, so the two sides' banks meet.
  It is laid in pieces about 260 long, as many as the stage's roads need
  (stages 15 and 16 lay about 4,300), each drawn among the cars by its
  distance (out to 5200 units, the nearest 240 pieces at most): within 1700
  units in chunks about 40 long, each shaped by where it lies, farther in
  two. A car
  on its wheels through a bank breaks that piece in a burst of powder and
  lumps (heard as a thump above 45 units a tick), and the snowfall builds
  it up again in a minute. Every car breaks them, the burst only within
  9000 of a player (`Snow.SEEN_WITHIN`; until 11 Dec 2026 a car farther
  off broke none).
- **Heaped snow's light**: a bank's and a berm's faces are lit by their
  true slope, their tops (tilted less than about 37 degrees) up to 65%
  whiter, as snow thrown up catches the light, and their shaded side bluer
  than the bed's (60% of the way to a deep sky-blue).
- **Pressed snow** (`SnowPress`, since 10 Dec 2026: "The only thing that
  leaves like snow marks might be the wheels [...] Think of a different
  system"; it replaced the body's chunky trench, its berms, the cut trails,
  the car shapes and the mounds at the wheels). The snow the cars touch is
  a height field in tiles 96 units square of 16 by 16 cells, 6 units each,
  made where something presses (4096 tiles at most, about 21 MB, a tile
  freed once the snowfall has filled it in; with no room left the tile
  pressed longest ago that is out of every player's sight, 4500 from their
  car, looked for among the oldest 256, is used again, so the ruts a
  player sees never vanish: 2048 until 11 Dec 2026, when only the cars
  near a player pressed). A wheel makes only the tiles its rut reaches. Each corner keeps the height it was pressed
  down to and when, and the snow heaped on it and when; the top shown is
  the pressed height filling back to the bed over a minute
  (`Snow.RUT_FILLS`), plus the heap settling over the same.
  - **Wheels**: each tick each wheel on the flat ground (not on a ramp, not
    in the air) presses along its path from where it was to where it will
    be a tick on, so its rut reaches it in every frame between ticks: a
    floor a tyre wide (half its half-width flat, walls rising smoothly to
    1.9, over two cells or more, so a rut across the cells shows no teeth)
    down to where the tyre stands plus a soft layer (0.4 of the bed)
    that the load presses out. The load is 0.45 of the car's, more on the
    outside wheels in a corner (0.08 per unit of sideways pull), on the
    front under braking (0.05 per unit), and after a landing (0.04 a tick
    in the air, at most 0.55), so a rut deepens smoothly where the load
    grows. A share (0.5) of what the wheel pushes out is heaped beside the
    rut, a raised cosine from 1.5 to 3.4 half-widths out: a soft lip along
    each edge, the wall running on up into it; a sliding wheel
    heaps up to 2.6 times as much on the side it slides to and 0.3 on the
    other, never more than a third of the bed's depth: the little hill a
    drift leaves. No rut is machined: smooth lumps over the snow
    (`SnowPress.lumps`, value noise on the world's grid) make its width
    wander 22% either way over 42 units, its walls 30% softer or crisper,
    its floor lumpy by 1.5 units low to high over 20 (pressed snow lies
    nearly flat: 2, then 1, on 11 Dec 2026), and its lips heap in clumps from 0.6 to 1.3
    of their height over 28 (0.35 to 1.65 over 15 until 11 Dec 2026, when
    the other AI saw "repeating triangular ridges" like "ice shards"). A wheel sliding more than a quarter of the
    way to fully gathers 0.12 of what it pushes across each tick into one
    hill (`SnowPress.hill`) 2.6 half-widths out on the outside, just ahead
    of where it will be, 2.4 half-widths long along the car and 1.1 wide,
    lumpy too, a third of the bed's depth high at most: it moves out with
    the slide, grows while it lasts and stays where it ends. Every car
    presses with every wheel on the ground, near a player or not, so a
    player coming by later finds its ruts (until 11 Dec 2026 a computer car
    pressed only within 9000 of a player and only with its rear wheels, which
    the blind review found against "each wheel on the ground presses its own
    rut"); only what it throws up (powder, clumps, a plough's lumps) is
    left out away from the players.
  - **Bodies**: an upright car's underside is measured across its body (the
    lowest of it every 3 units across), and each tick that profile is swept
    along its path: where it is lower than the snow, the snow is pressed to
    a unit under it, so a low car's floor scrapes the snow between its ruts
    and a high car passes over. A car on its side or roof presses each of
    its body's polygons into the snow (the level ones filled, the steep ones
    along their edges): it leaves its shape.
  - **Drawing**: each frame the tiles within 1600 units are taken nearest
    first (480 at most; the rest, and those out to 4500, are flat marks over
    the bed in cells of four); each is cut out of the bed as a hole
    (`SnowField.hole`, so no bed lies over a rut) and drawn as a grid in
    cells of 6 units within 450, 12 within 900, 24 beyond (coarser cells
    average the change about them, so a rut narrower than a cell shows
    shallower and wider, never in steps), each cell split along the
    diagonal whose ends stand nearer the same height, with a short skirt
    under its edges (lit as the bed under the tile, so where it shows it
    shows as the bed) so no crack shows between details. Each triangle is
    lit as the bed's facet under it plus what the pressing changed of the
    light at its corners (each corner lit by the slope three cells either
    way about it, 3 times as steep: two cells until 11 Dec 2026, and twice
    for one look that day, when the other AI saw "broad translucent ribbons"
    with no raised edges),
    turned towards the trench's blue the deeper it is pressed (eased in,
    0.35 of it 14 under the bed, so the faces at a rut's edge barely differ
    from the bed) and a quarter whiter where it is heaped (an eighth for
    one look on 11 Dec 2026, which flattened the lips). Where the cell's split runs along a wall (its diagonal's
    ends alike, the other's not) each triangle takes its own three corners,
    a band along the wall; where it does not (a wall along the cells' rows)
    both take the cell's four, by how much the two diagonals differ: until
    11 Dec 2026 each always took its own, and a rut along the rows showed a
    row of light and dark teeth every half cell. Faces turned from the eye
    are left out. Ahead of a
    pressing car a lid of bed-coloured snow runs to where its wheels will
    be, moving with the car, so the rut never shows ahead of it.
- **Shadows on snow**: a car's shadow on level snow (the ground, a level
  piece) is the picture's shaded blue (`SnowField.CAR_SHADOW`, in the
  stage's light), mixed in as much as the snow lies on the roads, not the
  grey of the white made darker (`GameHooks.shadow`, read by `Plane.s` and
  `ContO.lowshadow`); on a slope such as a ramp, where no snow lies, it is
  the game's own. On the flat ground it lies on the snow the car stands
  on, a unit over it (`Snow.shadowAbove`, handed to the car by
  `GameHooks.shadowLift`): on its channel's packed floor while it ploughs,
  else over the highest the bed stands under it, so the snow does not
  cover it. On the graphics card it is a mark: hidden behind what is in
  front of it, it never hides the car (see the README on the card's depth
  test).
- **Drifts**: low dunes lie over the open ground, one in about seven of
  ten cells of 900 units, 240 to 500 long and up to 18 high, lying across
  the wind and standing on the bed's waves under them; none on or beside the stage's pieces. Each face
  is lit as the bed's facets are (`SnowField.facing`, the same shades and steepening), so a drift is a
  swell of the bed and not a white pillow laid on it (until 11 Dec 2026 they were lit by a light of their
  own, paler than the bed). A car through one
  flattens it in a burst of powder and lumps, heard as a soft hit; it has
  drifted up again after 45 seconds. Every car flattens them, the burst
  only near a player (until 11 Dec 2026 a car farther than 9000 from one
  flattened none); the latest 512 flattened are kept (256 until then).
- **What is nearest shows** (Owner, 2026-12-10: "What should render on top
  should be whatever is logical, not by some order"): the snow is drawn in
  the race's kept scene, which both renderers draw with a depth test (the
  card, and software with `SoftDepth`), so the snow in front of a car's
  wheels hides them and no snow is drawn over a car where the car is in
  front. A car's bow wave and the heap a car on its side pushes are still
  queued among its own polygons.
- **Powder**: above 30 units a tick a car trails a plume of powder,
  fullest from 130, thin and low so the chase camera looks through it (it
  began at 14 and stood twice as high and thick until 27 Nov 2026: "wayy
  too strong when driving, even slowly"); it drifts with the gusts. It is
  the snow's white in the snow's own light (`Particles.inLight`), so a
  night stage's violet light does not turn it lavender, and the game's own
  dust in snow takes the snow's colour where it took the sky's
  (`FeatureBridge.dustSky`) and is drawn half see-through, as powder, not
  as a solid white puff (`GameHooks.dust`, `WeatherFeature.SNOW_DUST`).
- **Spindrift**: 150 streamers of snow run low over the ground with the
  wind, more in a gust.

## Checks

`cloud/check.sh extras weather` (`test\extras-check.ps1 weather`): rain,
rain with nearer and thicker fog, snow and nothing in the dry; the sky,
light and ground each weather makes of a blue day, and of a night; the
drops are in the world (seen again from a step aside) and the same in a
race replayed; nothing falls at the eye in 120 frames of a camera looking
and moving every way; splashes on the ground in rain only; drops on the
screen, more behind another car, none beside it or in the dry; the snow's
depth after 0, 2, 4 and 8 minutes; what is heard, and nothing through
Classic sound; the same explosion's smoke in the dry and in the rain; a
slide at speed on the ground (drops and mist), the same slide in the air
(none) and slow rolling (none); no puddle laid and a ram's burst of spray; the grid's spots under the cars, a second after they left and after
the time each weather takes to hide them; the wipers of two closed cars
through a wipe, their ends on the glass, none in snow, in the dry or on a
car without glass; from the helmet, the blades beyond the dashboard and
below the roof's edge, drops wiped off the screen and the wipes heard; in
snow, the trails of thirty ticks' driving, still there after ten seconds
and filled in after a minute, none from a car in the air or in rain; the
heaps of a slide, to the outside of its path and drawn as shapes; a car
sliding on its roof pushing a heap and leaving it, heard; the arches after
35 seconds; DR Monstaa's back filling, a ram and a hard landing emptying
it, and no such back on another model; a blast on a trail throwing
the snow into a ring of heaps with white ground under it, and a burning
car melting nothing.
Of the round of 2026-11-27: the gusts (calm most of the time, a squall
now and then, more falling and farther aslant in one, the same in a race
replayed); a strike (the bolt's pieces ahead of the eye, the picture's wash
and none with the flash off, the thunder later by its distance, none in
snow); the wet road (rooster tails and bow spray at speed, none slow or in
the air; a car's lights on tarmac, the tail lights glowing under braking,
nothing on dirt); of 2026-12-04, the rain and snow in the lights (at night
many drops bright and solid in a standing car's beams and by its tail
lights, several times as plain as those in the dark, the lit flakes bigger;
none lit by a wrecked car's lamps; by day none, unless the car brakes);
the bed anywhere on the map, a car's shape in it after a landing, lying
and standing, the same marks deeper later in the race, drifts flattened
and grown back, and the mounds at the wheels and the nose.
`cloud/check.sh extras realism` has the dust washing off in the rain and
the mud of a slide over wet soft ground. One check waits for the owner:
whether rain and snow now have the oomph asked for.

Seen so far only in the software renderer's hidden screenshots; not yet on
the graphics card, and nobody has driven it.
