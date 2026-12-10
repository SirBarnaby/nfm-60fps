# Powerups

Switch: **Powerups** (`powerups`, cookie `xtraboxes`), off by default until
1.0, in the Extras tab's Races group; under it **Explosion flash** (`flash`,
cookie `xtraflash`, on by default). Requirements: `openspec\specs\powerups`
(spawning with a pickup sound and a hum, nitrous, dynamite with the map
deforming, the bomb dropped behind, rare boxes, two nitrous burning red,
nitrous's slippery handling, dynamite's slight aim, stylised explosions with
the flash, dynamic smoke) and `openspec\specs\realism` (the exhaust flame
while nitrous burns).

Code: `src\nfm\lit\features\powerups\` (`PowerupRace` the race half,
`PowerupsFeature` the look, sound and messages, `PowerupDrawing` the shapes,
`PowerupSounds` the sounds, `PowerupsCheck` the checks); shared with the
other extras that explode, `features\BlastPush` (what an explosion does to
the cars, in the race), `features\Explosions` (its look, sound and smoke)
and `features\Wind` (the race's wind); the framework's race-extra hooks in
`Features`, `RaceTick`, `RaceInts` and `GameHooks`, and the game's side in
`nfm.lit.FeatureBridge` (`RaceAccess`, `Hooks`).

## Playing

- **Boxes**: a row of three, 170 units apart across the road, 70 over it, at
  one checkpoint in four of the first build's (which had a row at each
  checkpoint, every second one on a stage with more than 16), the rows
  spread evenly round the lap, one at least. That makes powerups about four
  times rarer: the check counts 0.26 of the first build's pickups over laps
  of 4 to 33 checkpoints. A car whose middle comes within 60 units plus 0.4
  of its radius across, and 160 up or down, takes one if it holds nothing
  and is not wasted. The box comes back 4 seconds later.
- **What a box gives**, by the car's place (a choice of the build's, not a
  requirement): in a hundred, nitrous 40, dynamite 35, bomb 25; the leader,
  with the field behind it, nitrous 45, dynamite 15, bomb 40; the last car,
  with the field ahead, nitrous 45, dynamite 45, bomb 10.
- **The key**: Use powerup, Ctrl by default (Keys tab); in split screen R for
  Player 1, L or number pad 2 for Player 2; on a controller the right stick's
  button. A press is used on the tick it starts. The key is latched only
  while a race extra plays, so a race without powerups records the same keys.
- **Nitrous**: 2 seconds of 60 more boost (the stunt power's scale, which
  the game turns into pull in every gear and top speed), then fading to none
  over 1 second. As the game's boost, it pulls only on the ground with the
  throttle held. While it burns the car is slippery: the grip the game works
  out for the tick is multiplied by 0.55, back to all of it as the nitrous
  fades (`Madness.drive`: `grip = FeatureBridge.raceGrip(im, grip)`, the
  grip untouched without a race extra), so the tyres let go sooner and a
  slide lasts longer.
- **Two nitrous at once**: a nitrous fired while the last still burns (fire
  one just before a row of boxes, take another, fire it) overlaps it for as
  long as the first had left. While they overlap the flame is red and 1.35
  times the size; when one is left it is blue again. The boost is one
  nitrous's: two do not add up.
- **Dynamite**: 2 seconds after the pickup the stick leaves the car's nose at
  its speed plus 60 units a tick forwards and 16 up, falling 1.4 a tick per
  tick. The way it leaves is turned toward the nearest car still racing
  ahead of the nose (within 6000 units) by 2.5 degrees at most, so the
  driver still has to point the car. It blows up on the ground, on a car
  (within 90 units; the thrower's own only after 12 ticks) or after 45
  ticks. Every car within 520 units is hit by `s = 1 - d/520`: each wheel
  pushed away by 55·s and up by 30·s to 45·s (the nearer wheels more, so the
  car tips), damaged by a quarter of its maximum times s, its driver's
  screen shaken. A blast within 150 units of the ground digs a crater
  (below).
- **Bomb**: picked up like nitrous. A press of the key puts it on the road
  the car is on, its radius and 60 units behind the car's middle (dropped in
  the air it falls to the flat ground under it). It lies there until a car
  that is not wasted drives onto it: within 35 units plus 0.4 of the car's
  radius of the way the car went this tick (so a fast car cannot pass over
  it between two ticks), and within 150 up or down. The car that dropped it
  sets it off only after a second. The bang: that car takes 30% of its
  maximum damage and is thrown slightly (each wheel 20 away and 22 to 34
  up); cars within 300 units get their share by how near they are. It
  digs a crater half a stick's. Twelve can lie at once; a thirteenth takes the place of
  the one out the longest.
- **Computer cars**: nitrous on the ground with the throttle held, going
  straight above 60% of top speed, 12% a tick. A bomb with a car 150 to 1400
  units behind in line with the tail, 30% a tick; or anyway, 5% a tick,
  after carrying it 15 seconds. Dynamite throws itself.

## In the race state

Powerups change races, so everything `PowerupRace` changes is race state:

- `PowerupRace.sync(RaceInts)` saves, restores and visits it in one order
  (`x = s.value(x)`), so saving and restoring cannot drift apart.
- `RaceSnapshot` saves it after the race's own values and puts it back on
  restore (run-ahead, rollback); `differences()` reports `race extras`.
- `RaceState` walks it as a group of its own, `extras`, after `random`, only
  while a race extra plays (with each player's key first): a race without
  one hashes and dumps exactly what it did. `Control.power` is left out of the
  reflected driver for the same reason.
- Its dice are a SplitMix64 seeded from `RaceRandom.derive(seed, 7)`; the
  race's own stream is never drawn from. Trigonometry is `StrictMath`.
- `RaceLog` format 7 writes the extras that played (ids), after the
  `custom` field (a custom game's choices, format 6), and the input byte's
  bit 64 is the key (masked out of the canonical state). The verifier plays a
  recording with the extras it names, whatever the switches.
- `RaceLog` format 9 (2026-12-02) marks the nitrous rule of that day
  (`Features.NITROUS_AIR_RULE`): while nitrous burns, and in the air for the
  rest of a flight it burned in, a turn that would take the nose more than
  50 degrees past the car's path is taken back (`PowerupRace.heldTurn`,
  through `FeatureBridge.raceHeldTurn` at the game's two turns in
  `Madness.drive`: the steering on the ground, the carried-over spin in the
  air). On the ground the suspension handling holds the nose itself, so the
  powerups do it there only with the game's own handling. The owner,
  2026-12-02: on nitrous the camera still started to turn round as if the car
  reversed; a long nitrous jump spun the car round so it landed backwards.
- `RaceLog` format 8 (2026-12-01) marks the nitrous rules of that day:
  nitrous no longer adds to reversing (`backBoost` in `Madness.drive`), and
  the suspension handling keeps the nose within 50 degrees of the car's path
  while nitrous burns (`Features.NITROUS_RULES`). An older recording plays
  by the rules of its format (`Features.playByRules`, `Features.rule`), so it
  plays by the rules it was made with.
- The boost is one line in `Madness.drive` after the game's own:
  `boost += FeatureBridge.raceBoost(im)`, 0 without a race extra; the grip
  one more, `grip = FeatureBridge.raceGrip(im, grip)`, which hands the grip
  back untouched without one.

## The look and the sound

`PowerupsFeature` reads `PowerupRace` after real ticks only and copies what
it draws, so a run-ahead tick is never seen or heard. What happened in a
tick comes from a ring of 32 events (pickup, nitrous fired, throw, blast,
bomb dropped, bang).

- Boxes: amber cubes spinning and bobbing, a darker diamond on each side,
  their faces turned away left out, each corner given its move to the next
  tick. The held powerup floats over the roof: a two-tone diamond (blue
  nitrous, red dynamite), or the bomb itself. The stick tumbles end over
  end, sparking.
- The bomb: a black ball of twenty flat faces, lit from dark to a dull
  shine, a short fuse out of its top and a spark at the fuse's end that
  flickers every tick; 24 units in radius on the road, 15 over a roof.
- Nitrous: a flame from the tail, blue for one, red and bigger for two at
  once; or Damage and heat's exhaust flame when that is on, which follows
  the same colours and size.
- An explosion (`Explosions`, by size: 1 a dynamite stick, 0.5 the bomb's
  bang): glowing puffs (0.6 s), pieces of the ground and sparks, all
  dithered (the pieces: below); the game's
  own white start flash (one drawn frame) when it goes off near a player's
  car (6000 units for a stick, 4500 for a bang) and Explosion flash is on;
  the controller's rumble by how near.
- The smoke is dynamic, many small swirling puffs (the owner, 2026-12-10:
  "a lot more+a lot smaller particles", like a PhysX smoke demo): a stick
  makes a wall of 1,500 puffs 72 across out to 390, a column fed for 30
  ticks from up to 8 feeds at once, and a low ring of 260. Each puff moves
  in a curl-noise flow (`Particles.eddy`, the curl of sine potentials, so
  it stirs without gathering or emptying), rises by its own heat, which
  cools 2.5% a tick, and turns in the plume's vortex ring (up the middle,
  out at the top, down the outside). Held puffs wander about their place
  and come back to it. From then on it lives with what is around it: it
  drifts with the race's wind (`Wind`: one direction and a speed of 0.6 to
  1.5 units a tick for each race, from its seed), it stays on top of the
  ground it was made over, every car within its radius and 80 units
  shoves it aside and drags it along (a little of it follows in the car's
  wake out to twice that), and a later explosion blows the smoke still
  within 900 units outwards. It is a look only: the race does not feel the
  smoke or the wind.
- Craters (`Craters`, shared with the exploding wrecks; the owner,
  2026-12-02: "a real bowl the car drops into"): race state, dug by the
  stick, the bomb's bang and a wreck where they go off on the flat ground
  or in a crater (none on a raised road, a ramp or a roof), sizes 1, 0.5
  and 0.75. The shape is one formula, `Craters.dip`: a bowl 100 deep at
  its middle, its wall in 3 ledges (45% of the depth stepped, the rest
  `100·(1 - (r/280)²)`), running on into a lip that rises 25 by 350 out
  and falls back to the flat ground by 440. Chunky, as Red Faction's
  holes (the owner, 2026-12-10): every radius is scaled by the crater's
  ragged outline (`Craters.outline`), 11 straight-edged lobes from 0.84
  to 1.16, its own from where it was dug. Beside a
  stage's piece (a wall, a ramp, a raised road) a crater is as big as
  fits 30 units clear of it, none under 35% of its size. Craters
  compound: where bowls overlap their depths add up, to at most 1.8
  sticks' (180), else the highest lip wins, so a second blast in a crater
  leaves it deeper and wider. 16 lie at once; the oldest is
  filled in. The wheels: `Madness` meets the flat ground at
  `FeatureBridge.raceFloor` (250 with no crater, so a race without one
  is exactly as before), and where the ground came up under a wheel
  since the last tick (its slope times how far it went) the wheel gets at
  least that much upward speed, as a ramp gives it: a slow car rolls down
  and out, a fast one is thrown off the far wall and the lip. The sticks
  and bombs land on it too (`RaceTick.ground`). The computer drivers
  (`Control`, through `raceAim`) look 1500 ahead and aim past the nearest
  crater in their way, 110 wide of its crest. Saved and restored with the
  race extras (`Features.syncRace`); a race recorded before format 10
  digs none (`Features.CRATERS`). Drawn (`Explosions.bowl`) as the
  scorched patch, then 11 rings of 22 facets (two to each lobe) on the
  race's own ground (`Craters.ground`, so overlapping craters are drawn as
  the wheels find them), the farthest first, the bowl burnt and the lip
  earth, each lit by its slope and a clear shade apart, with 16 blocks of
  rubble on the lip. In rain water rises in the bowl to 40% of its depth
  over 20 s, dark with some of the sky in it and dimpled by drops, and the
  earth darkens wet; in snow snow rises the same and settles white over
  the bowl, the lip and the scorch. A crater not dug (in the air near a
  road) is
  drawn as before, a scorched shallow dent.
- Wide craters (the owner, 2026-12-10: "wider and bigger, but not as deep,
  and a bit chunkier like Red Faction. A bit randomized in shape ... Not
  circles"; recording format 12, `Features.WIDE_CRATERS`; races recorded
  before keep the shape above): a stick's crater is 60 deep, its mouth a
  14-cornered polygon about 880 across (440 out, `Craters.MOUTH`), its
  crest 528 out and its lip back on the flat ground by 660; each crater is
  stretched 1.3 to 1.6 times and turned its own way, and each ring of
  corners is a little deeper or shallower than the next, so no two are
  alike. The ground is the flat triangles between the corners
  (`Craters.ground`), so the wheels drive on exactly what is drawn.
- How a crater is seen ("you can see inside of crater rendering from user
  perspective"): every triangle is split where it meets the flat ground,
  faces turned away from the eye are left out, and the part below the
  ground is cut to the mouths as the eye sees them (`HoleClip`: carried
  along the eye's rays to the ground plane, clipped to each mouth's fan,
  carried back), then drawn in layers: the inside the far first, the water
  or snow in it, the lip and the rubble. On the card the flat road and
  ground patches beside a crater are marks, so they never hide the bowl.
- Craters smoulder (one of the four further enhancements of 2026-12-10,
  each for the owner to keep or drop): for 22 seconds a fresh crater has
  nine ember flakes flickering on its floor (on its scorch where no bowl
  was dug), in their own light so they glow at night, dimmer as it dies
  down, and a thin wisp of smoke rises from it every three ticks; in rain
  or snow it steams white instead and is out in 8 seconds.
- Explosions light the night (another of the four): with the lamps lit, a
  blast lays four rings of warm light on the ground (in craters, on the
  snow) out to 1,000 units for a stick, fading outwards and over 10 ticks
  (about half a second), and the side of each car within that turned to
  the blast is brightened (`Explosions.shade`, through the powerups' and
  the wrecks' `CarLook`; `FaceLight`). Nothing by day.
- Splashing a crater (another of the four): in rain or snow, a wheel of a
  car moving 4 units a tick or more through the water or snow gathered in
  a crater throws it up at the wheel (drops or lumps, the weather's splash
  sound) and lowers the level by 2.5% a tick, at most to 15% of it; the
  crater gathers it again within 20 seconds. Clods and sparks land on it,
  the rain splashes in it, snow drifts are not drawn over it and a
  blast's snow is thrown onto its crest (`Craters.SEEN`, the race's
  craters after the last real tick).
- Sounds: every one is a recording (`sounds\README.md`, credits in
  `sounds\CREDITS.md`): the pickup a service bell, the nitrous held a gas
  bottle's thin hiss, the dynamite held a fuse burning, the bomb held a
  clock ticking, the throw a whip through the air, the bomb's drop a knock,
  the explosions blasts. `PowerupSounds` keeps a few lines of synthesis for
  each only as what plays if a recording's file is missing; the checks fail
  when one is. With the 3D sound each plays at its car
  (`Sound3D.carSound`), an explosion held at its place
  (`Sound3D.pointSound`), and each car's hum from a looping source of its
  own that follows it (`Sound3D.Car.hum`). With Classic sound a player
  hears their own pickup, uses and hum, and explosions near them; these
  clips play on their own, outside the game's list of sounds, so the game's
  own sound commands (and the recorded races' sound check) stay as they
  were.
- Nitrous burning has four sounds, heard as long as it burns: on the ground
  the gas rushing out (a recorded gas hiss); in the air an afterburner (a
  recorded jet afterburner over a quieter hiss); two at once on the ground
  the hiss louder and a third lower; two at once in the air that with the
  afterburner at full. The 3D sound mixes them as it plays from two looping
  sources on the car (`Sound3D.NitroVoice`, the gains and pitches in
  `Sound3D.NITRO_MIX`, which sound from `Sound3D.Car.nitro`), so a jump or
  a second nitrous crosses over in about a tenth of a second with no break.
  "In the air" is the game's own rule, the one its engine sound uses
  (`Madness.mtouch`). Classic sound plays the same four as loops mixed
  once (`PowerupSounds.nitroLoop`), for a player's own car.
- Messages, in the game's message line: "Nitrous! Ctrl to use", "Dynamite!
  Thrown in 2 seconds", "Bomb! Ctrl to drop it behind you", with the
  player's own key.

## Debris of the ground, and every piece that lands stays

The owner, 2026-12-10: "Terrain type, which it explodes on? I am thinking,
physx particles which throw shit everywhere, when something explodes. And
the particles stay. I want all particles to stay, everywhere (and we need to
keep it optimized, also)."

- **What the ground is** (`Ground`, built from the stage's pieces when a
  race starts, with each piece's colour and surface in `RaceView`): road
  (a level piece or ramp of surface 0), grass (green ground), dirt (any
  other), snow (while it snows); and the floor a falling piece lands on: a
  level piece's top, a ramp's slope, else the flat ground with its craters
  under the snow's bed.
- **The throw**: a stick throws 140 pieces of that ground (the bomb's bang
  70, a wreck's blast about 100): 14 slabs or clods 30 to 58 across and a
  third as tall, thrown near; the rest chips 8 to 20 across, most landing
  near and some past 1,000 (the speed out grows with the square of a fair
  draw). Asphalt chips and slabs (darker than the worn top) and earth on a
  road; turf and earth on grass; the ground's own on dirt; snow clumps and
  earth in snow; all darker in the rain (mud). With PhysX on, its chunks take
  the ground's colour too.
- **Every piece stays** (`Strewn`): explosion debris, glass, clods, a
  personality's chunks and PhysX's chunks at rest. Nothing is ever taken
  away: the store starts at 32,768 pieces and doubles when full (about 50
  bytes a piece). Thrown pieces fly in the store itself, so a full particle
  pool never loses one. A car faster than 6 a tick kicks the pieces it drives
  through; they fly and land again.
- **Drawn cheaply**: the pieces lie in a hash grid of 640-unit cells; a
  frame takes the cells within 6,000 of the eye that are in the picture,
  nearest first, and picks at most 3,000 pieces (the ones in the air
  included), leaving out any smaller than 1.2 pixels and passing over a far
  cell whose biggest piece is too small to see. The budget is spent when the
  frame is queued, nearest first, so the far cells (drawn first) never take it
  from the near ones. A slab or clod nearer than 1,500 shows the sides turned
  to the eye as well as its top. Each piece's turn is kept as its cosine and
  sine, and corners come from a table, so no trigonometry is done per corner.
  The check times finding and placing a frame's pieces among 100,000 against
  among none (the drawing itself is not timed: the owner paused speed tests
  on 2026-12-04); its limit is 0.6 ms more. The first build took 0.37 ms more
  in the cloud and 0.746 ms more on the PC (over the limit:
  `openspec/changes/archive/2026-12-10-two-headlights-debris-stays/evidence/pc-d6fbeef/extras-check.log`);
  with the picking and the tables, 0.07 to 0.19 ms more in the cloud and
  0.21 to 0.32 ms more on the PC
  (`openspec/changes/archive/2026-12-10-two-headlights-debris-stays/evidence/pc-7205b88/`).
  At most 24,000 pieces are looked at a frame, drawn or too small, so a heap
  of small pieces in one cell cannot make finding a frame's pieces dearer:
  100,000 two-unit chips in one cell cost 0.15 ms more in the cloud.
- **The crater**: its lip is of the ground it was dug in (slabs of the road,
  flatter and wider, on a road; torn turf on grass; thrown snow in snow), the
  bowl earth, and eight to ten soot rays run out from the lip to about 1.3
  to 1.75 times its reach.

## Checking

`test\extras-check.ps1 powerups` (`cloud/check.sh extras powerups`) plays
the race half on a made-up straight and draws the look half into a canvas
that counts: the boxes' rows and how rare pickups are beside the first
build, a pickup, nitrous's three seconds, two nitrous at once (red and
bigger for exactly the overlap, then blue), nitrous's four sounds (which
plays on the ground, in the air and with two at once, that the four mixes
differ and that the two in the air are more like the afterburner's
recording), that no powerup sound's recording is missing, the grip nitrous
leaves and a
corner taken by the game's grip rule with and without it, dynamite thrown at
two seconds, its aim (1 degree to an enemy 1 degree off, 2.5 to one 6 off,
one 40 off still missed) and its blast throwing a car and denting the
ground, the bomb dropped behind and set off by a car passing at 200 units a
tick, its owner's second of safety, a computer car dropping one, every
place given every powerup, an explosion's flash, fireball and lasting smoke,
the smoke drifting downwind, staying on the ground and moved by a car and by
a second blast, and the state saved, played on and restored playing on the
same.

The corner in the grip check is a model of the game's rule, not a race: the
real thing is `Madness.drive` with the hook above. Races with powerups on
can be recorded and played back in the cloud (`-Dnfm.record=<folder>
-Dnfm.autopilot=3 -Dnfm.features=powerups`, then `cloud/check.sh` style
`-Dnfm.verify=<folder> -Dnfm.verify.rollback=50`): three such races matched
tick for tick with rollback on 26 Nov 2026. Recorded races with powerups in
the repository (`test\races-extras`) wait for the testing harness the owner
will specify.
