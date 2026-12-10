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
  and falls back, with a fleck to each side, drawn over the car. Cars
  farther than 2,200 units or behind the eye are left out.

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

The game mixes one colour into every upward-facing polygon (`Hooks.cover`,
`Plane.flatTop`: a polygon less than half as high as it is long and wide),
by one share for the stage's pieces and another for the cars; glass and
wheels are left alone.

- **Rain**: a sheen of the sky's colour, a fifth on the roads and an eighth
  on the cars.
- **Snow**: white, on the roads from 79% when a race starts to 92% at the
  cap, on the cars' roofs and bonnets from 33% to 38%. Over the flat ground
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

- **Trails**: a wheel on the flat ground presses a track into the snow: a
  strip of flat pieces as wide as the tyre, the packed snow a little darker
  (42% of a grey-blue over the ground as drawn), drawn with the ground so
  everything stands on them. A player's car leaves all four wheels', a
  computer car its rear wheels' while within 9000 units of a player; none
  from a wheel in the air or on a ramp. A piece is laid every two ticks'
  way (30 to 160 units) and the snowfall fills it in again within a minute.
  The 8192 newest pieces are kept; a wheel's within 4500 units of the eye
  are drawn, a body's channel (below) within 7000.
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
  full after thirty seconds: a white crescent over each wheel on the side
  towards the eye.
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

"Snow is a bed over the whole map" (Owner, 2026-11-27), and since 3 Dec
2026 a deep one, as in the picture the owner asked to have "1:1 in the
game" ("Snow lies about forty centimetres deep at most, and cars plough
through it": the owner picked "Deep like the picture", which lifted the
cap of about 10 cm). The bed is `SnowBed.deep`: 14.2 units deep when a race
starts (10 units and 30% of the 14 more) and 24 (40 cm, at 60 units a
metre) after four minutes. Its top stands between half and all of that,
three quarters on the whole (`SnowField.level`): there the road's snow lies
and the trails are cut from. Nothing of it is part of the race: grip and
the cars' way are as in the dry, and a car's wheels stay on the ground, so
it sits in the snow.

- **The bed in drifts** (`SnowField`, "Snow lies as a faceted bed the trails
  are cut into"; since 5 Dec 2026 "as in the first picture"): out to 3800
  units from the eye the bed's top is a grid of cells 300 units along the
  wind and 110 across it, their corners up to a quarter of a cell off their places, each split
  into two flat-shaded triangles. The corners stand on wind-cut drifts:
  ridges 300 apart across the wind (bending 70 units either way over 2600),
  each rising and dying away along itself over about 1500, from 0.35 of the
  bed's depth in a trough to all of it on a crest, give or take 7% (the
  same every frame and every race; the wind of the race's start sets their
  way). On a road the snow is the bed's own, packed down to 0.3 of that
  relief about the bed's level; a corner of any facet whose middle lies on
  a road is packed, so the road's snow and the bed's meet with no seam.
  Each facet is lit by its slope from one side (the sun from across the
  drifts, on the side their long slopes face), in the picture's colours:
  towards the light near white (`SnowField.WHITE`), away from it the
  picture's blue (`SnowField.SHADOW`), level snow in between; a darker
  stage's light dims every colour of the snow as one, and its fog fades it
  (`Canvas.shown`: the colours are the picture's as shown, so the stage's
  light is not laid on them a second time). None is drawn near a crater or
  from under the ground.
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
  it up again in a minute.
- **Heaped snow's light**: a bank's and a berm's faces are lit by their
  true slope, their tops (tilted less than about 37 degrees) up to 65%
  whiter, as snow thrown up catches the light, and their shaded side bluer
  than the bed's (60% of the way to a deep sky-blue).
- **The body's channel** (since 5 Dec 2026 as in the first picture: "give
  the snow actual depth"): every car with two wheels or more on the flat
  ground, off the ramps, ploughs a channel as wide as its body (94%)
  through the bed and the road's snow down to its packed floor (a
  computer car's within 9000 units of a player). A car whose
  middle comes within half a channel's half-width of the middle of one cut
  before (another car's, or its own going back) runs on in it instead of
  cutting another, so a pack leaves one trench where it ran in line; and a
  piece from the channel's last one to where the car is now runs it right
  up to the car. Its floor, pressed down to 8.5 units over the ground,
  carries the rear tyres' ruts as V-shaped grooves, each face lit by its
  slope: 45% of the way out from its middle to where the wheels run, each
  11% of the channel wide to either side and down to half a unit over the
  ground (8.3 deep at the cap). Each side stands a berm of the pushed-aside
  snow, up to 2.2 times as high over the bed as the channel is cut into it
  (26 at most: 24 at the cap) and reaching out 3.6 times as far (18 to
  44), in chunky blocks as in the picture: within 1300 units of the eye
  each 0.6 to 1.4 times 64 long (about as long as a car is wide), farther
  one a piece; each its own height at its back (the end the trail came
  from), 0.55 to 1 of the berm's, its top falling to 45% of that at its
  front, so that below each white top a step faces back along the trench
  to the chase camera, as in the picture; its inner face up from the floor
  leaning out 0.42 of its height, give or take 30%, and rounded off into
  its top by a bevel from 80% of its height; a top 0.7 to 1 of the reach
  wide, falling a little outwards; a steep side down to the bed. How far
  out each corner lies is worked out at each end of a block for the berm's
  full height, the lean changing smoothly along the berm and the top's
  reach each joint's own, so where one block ends the next starts at the
  same places across, on the floor and on the bed outside, and only their
  heights differ: they meet with no gap, and the berm's outline stays
  uneven, as the picture's. The channel's colours are the picture's: its walls the
  trench's deep blue (`Snow.TRENCH`, a little deeper than the picture's,
  which the falling snow's haze brings back to it), the steps half-way
  from that to white, the tops white, its floor 36% of the way to the
  bed's shadow and its grooves' shaded faces `Snow.GROOVE`. Within 2600 units the channel is
  a real hole in the bed (since 6 Dec 2026, the owner's pick "Snow holes,
  then a depth test"): each piece is cut out of the bed's facets
  (`SnowField.hole`, widened 4 units under the walls' feet, the rest of a
  facet tiled from its corners alone, so no crack shows), over a backing in
  the floor's colour, and its floor reaches out under the walls' feet. A
  face of snow closes each open end of a run of cut pieces (a trail's
  start, where a car stopped cutting, the front of the piece the car is
  in), from the floor up to the bed's top, and that last piece runs to the
  car's nose (its tail when it backs up). The channel is drawn as a cut,
  the farthest first: all the near channels' floors, then
  the ruts in them, then their berms (whose blocks' inner faces are the
  walls), the side farther from the eye first and in it the farther
  blocks first, so a berm covers the ruts behind it; faces turned from the
  eye are left out. A piece with a corner within 450 units of a
  car near the eye has its walls and berms drawn among that car's polygons
  (`DrawQueue.within`): a side seen across the trench (the eye past its
  other edge) before them all, as the car in the trench is in front of it;
  any other after them all, so the berms beside and behind the car cover
  its lower body and wheels and it sits down in the snow. Farther off a
  channel is a flat strip, out to 7000. The body breaks lumps out of the
  bed at its nose (`Weather.lump`; with PhysX on they tumble as blocks).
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
- **Trails are cut into the bed**: within 1300 units of the eye a wheel's
  trail is drawn as a cut into the bed's top (or into its channel's floor):
  a floor (darker, the ground showing through where the snow is thin) as
  deep as the wheel pressed, a sloping wall down to it inside each edge,
  and outside each edge a berm up to 2.5 high (none in a channel's packed
  floor, where its walls are in the trench's shade), each face lit by its
  slope and left out when it is turned from the eye; farther off, out to
  4500, a flat strip lying over the bed's highest point there, so the
  bed's bumps do not cover it. Near the eye each cut is a hole in the bed,
  as the channel is, and the road's ruts are left out over the holes. A
  trail off the flat ground (on a piece above it, in a crater) is cut into
  snow no deeper than 3 units.
- **The car's shape**: a car leaves its outline (the hull of its body's
  corners, at most twelve) pressed into the bed where it lands after eight
  ticks or more in the air (deeper the longer it flew), where it comes to
  rest on its side or roof, where it is wasted, and where it stood for
  three seconds or more. The 192 newest stay; the snowfall fills one in
  within a minute and a half. Within 2600 units of the eye a shape pressed
  into the flat ground's bed is a hole in it (`SnowBed.holes`: its outline
  cut out in fours, over a backing in the bed's white), its walls' tops at
  the bed's top; farther off it is a mark over the bed. A shape pressed
  within 4 units of the ground lies in the bed.
- **Drifts**: low dunes lie over the open ground, one in about seven of
  ten cells of 900 units, 240 to 500 long and up to 18 high, lying across
  the wind; none on or beside the stage's pieces. A car through one
  flattens it in a burst of powder and lumps, heard as a soft hit; it has
  drifted up again after 45 seconds.
- **Snow about the car**: within 3000 units of the eye a car standing in
  the bed has a low mound of the channel floor's packed snow round the foot
  of each wheel on the ground (up to half the bed's depth or 0.45 of the
  wheel's radius high), and while it ploughs, a bow ridge pushed along at
  its nose.
- **Snow never shows through a car** ("Snow does not show through
  things", Owner, 2026-11-27): what lies on or against a car (the mound in
  an open back, the heap a car on its side pushes, the mound at a wheel,
  the bow ridge) is queued with `DrawQueue.within`, so the game draws it
  among that car's own polygons by how far it is from the eye and the car
  covers it as it covers its own parts. A heap on the ground and a PhysX
  block are queued with `DrawQueue.near`: beside or under a car they are
  drawn the same way, as a part of that car, elsewhere by their distance
  as before.
- **Powder**: above 30 units a tick a car trails a plume of powder,
  fullest from 130, thin and low so the chase camera looks through it (it
  began at 14 and stood twice as high and thick until 27 Nov 2026: "wayy
  too strong when driving, even slowly"); it drifts with the gusts.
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
