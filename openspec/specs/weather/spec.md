# Weather

## Purpose
Weather for the races: rain, with atmospheric fog, and snow. Until now there was only the time of day. The inspiration for the look of the rain is Driveclub. It changes the look and the sound, never how the cars drive.

## Requirements

### Requirement: Rain and snow
The game SHALL have weather: rain and snow. With rain can come atmospheric fog. (Owner, 2026-11-26.)

#### Scenario: Check: a race in each weather
- **WHEN** a race is started in rain, and another in snow
- **THEN** rain falls in the first, with fog when it is set, and snow in the second

### Requirement: Weather never changes how the cars drive
Rain and snow SHALL change the looks and the sound only. They SHALL NOT change how the cars drive: the road is no more slippery in rain or snow than in the dry. (Owner, 2026-11-26: picked "Looks and sound only".)

#### Scenario: Check: the same race in every weather
- **WHEN** a recorded race is replayed in the dry, in rain and in snow
- **THEN** every car ends where it ended in the recording, in all three

### Requirement: Rain looks good and intensive
Rain SHALL look good and intensive, and SHALL react with the environment as much as possible. The inspiration for its look is Driveclub. (Owner, 2026-11-26.)

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in heavy rain
- **THEN** the rain reads as heavy rain that touches the world (the road, the cars, the screen), and the owner signs it off

### Requirement: Rain changes fire and smoke
In rain, particles like fire and smoke SHALL change: smoke fades a bit quicker and sinks to the ground faster. (Owner, 2026-11-26.)

#### Scenario: Check: smoke in rain
- **WHEN** the same explosion happens in dry weather and in rain
- **THEN** its smoke is gone sooner and hangs lower in the rain

### Requirement: Rain shows where light catches it
Rain SHALL be almost invisible against the bright sky and show against the ground and darker things; it SHALL glitter where a car's lit headlights and tail lights catch it, as "Rain and snow are seen clearly in the car lights" says, and tiny splash crowns SHALL bounce off the cars' roofs and bonnets as well as the road. (Owner, 2026-12-02: picked "Lit rain and splashes" from three pictures; on 2026-12-04 the owner had it glitter only in lights that are on, and plainly.)

#### Scenario: Check: lights and sky in the rain
- **WHEN** a car stands in the rain at night, seen from ahead and from behind, and the camera looks up at the sky and down at the ground
- **THEN** the drops in its headlight beams and by its tail lights are bright in their colour, the drops against the sky are fainter than against the ground, crowns bounce off its roof, and a wrecked car's dead lamps light nothing

### Requirement: Wet roads spray
In rain, drifting SHALL throw up water particles as well. The rear tyres SHALL NOT throw water while the car is airborne. (Owner, 2026-11-26.)

#### Scenario: Check: a drift and a jump
- **WHEN** a car drifts in the rain, then jumps
- **THEN** water sprays from its sliding tyres on the road and none while it is in the air

### Requirement: No puddles
Rain SHALL leave no puddles on the ground. In an explosion's crater the rain SHALL collect. (Owner, 2026-12-01: "NO puddles, remove them"; Owner, 2026-12-10: "Rain should collect + snow" in the explosion holes.)

#### Scenario: Check: a crater in the rain
- **WHEN** it rains on a stage with a crater
- **THEN** no puddle lies on the ground, and water gathers in the crater

### Requirement: Wipers and droplets in the rain
In rain the windscreen wipers SHALL be on by default, and the screen SHALL have droplets on it. When tailing another car the droplets are intensified. (Owner, 2026-11-26.)

#### Scenario: Check: behind another car
- **WHEN** the player follows closely behind another car in the rain
- **THEN** the wipers work, droplets sit on the screen, and there are more of them than in clear air

### Requirement: Rain washes the car
If rain happens during a race, it SHALL wash the car's dirt off. Sliding in wet dirt SHALL give a different type of stain on the car. (Owner, 2026-11-26.)

#### Scenario: Check: a dirty car in the rain
- **WHEN** a dirty car drives on in the rain, then slides through wet dirt
- **THEN** the dry dirt washes off, and the wet dirt leaves a different, wet stain

### Requirement: Snow is 3D and collects
Snow SHALL be actually 3D. It can collect on the sides of the track, for example where cars drift. A car that is rammed onto its side or roof drags some snow with it, leaving a heap of it on the track. (Owner, 2026-11-26; on 2026-12-02 the owner had the dark patches removed, so what it leaves is a heap, not a patch.)

#### Scenario: Check: a drift in the snow
- **WHEN** cars drift through a snowy corner
- **THEN** snow piles up at the side of their path

#### Scenario: Check: sliding on the roof
- **WHEN** a car slides on its side or roof through snow
- **THEN** it pushes snow along and leaves a heap where it stops

### Requirement: Snow gets deeper during the race
If snow falls during a race, the track SHALL be covered dynamically: as the race progresses the snow gets deeper, capped at a reasonable amount. (Owner, 2026-11-26.)

#### Scenario: Check: a long race in snowfall
- **WHEN** a race runs for several minutes while it snows
- **THEN** the snow on the track is deeper at the end than at the start, and stops growing at its cap

### Requirement: Snow collects on the cars
Snow SHALL collect slightly in the cars' wheel arches, and in some cases on the car as well. DR Monstaa and M A S H E E N can collect snow in their trunks, and a hard landing knocks it out. Ramming another car makes snow fly off. (Owner, 2026-11-26.)

#### Scenario: Check: driving in the snow
- **WHEN** a car drives a while in snowfall
- **THEN** snow sits in its wheel arches

#### Scenario: Check: a hard landing
- **WHEN** DR Monstaa or M A S H E E N lands hard with snow in its trunk, or a snowy car is rammed
- **THEN** the snow is knocked out or flies off

### Requirement: Dry spots under the cars at the start
If a race starts in rain, the ground under each car on the starting grid SHALL be dry. (Owner, 2026-11-26.) The dry spot SHALL be a slightly brighter patch under each car. (Owner, 2026-12-01.) In snow the grid SHALL have no spots: it is as white as the rest. (Owner, 2026-12-02: picked "Remove them", "the start grid has no spots".)

#### Scenario: Check: the grid in the rain
- **WHEN** a race starts in rain and the cars drive off
- **THEN** a dry spot shows where each car stood

#### Scenario: Check: the grid in the snow
- **WHEN** a race starts in snow and the cars drive off
- **THEN** no spot shows where they stood

### Requirement: Snow trails
The trails cars leave in the snow SHALL be visible. (Owner, 2026-11-26.)

#### Scenario: Check: driving through fresh snow
- **WHEN** a car drives through snow
- **THEN** its wheels leave tracks that stay behind it

### Requirement: Blasts throw the snow about, and nothing bares the ground
An explosion SHALL throw the snow around it into heaps, and the ground SHALL stay white: no dark patch after a blast, round a burning wreck or on the grid. Heaps and drifts SHALL make a soft thump only when they are hit hard. (Owner, 2026-12-02: picked "Remove them", with the note "A: remove the slumps."; this replaces "Explosions and fire clear snow" of 2026-11-26.)

#### Scenario: Check: a blast and a wreck in the snow
- **WHEN** a dynamite stick blows up on snow, and a car burns on snow
- **THEN** the snow round the blast lies in heaps at its edge with white ground under it, and no dark patch shows at the blast or round the burning car

#### Scenario: Check: a slow car through a drift
- **WHEN** a car drives slowly through a drift, and another hits one fast
- **THEN** only the fast one is heard

### Requirement: Rain and snow have more oomph
Rain and snow SHALL be enhanced beyond the first version: the weather effects need more "oomph". (Owner, 2026-11-27.)

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in rain, and another in snow
- **THEN** both read as stronger weather than the first version did, and the owner signs it off

### Requirement: Snow is a bed over the whole map
Snow SHALL lie as a bed across the entire map, not only in places: everywhere there is a plain of snow. It can accumulate, and a car SHALL leave marks in it, a bit like the snow in Forza Horizon 3, where the car's shape actually changes the snow. (Owner, 2026-11-27.)

#### Scenario: Check: marks anywhere on the map
- **WHEN** a car drives through the snow far from the track
- **THEN** it leaves marks in the snow there as it does on the track

#### Scenario: Check: the car's shape in the snow
- **WHEN** a car lands in the snow, or comes to rest in it on its side
- **THEN** it leaves a mark of its own shape

#### Scenario: Check: the bed gets deeper
- **WHEN** a race runs for several minutes while it snows
- **THEN** the bed is deeper at the end, and the marks cars leave in it are deeper too

### Requirement: Snow does not show through things
Blocks of snow under a car, and snow as it accumulates, SHALL NOT render through things. (Owner, 2026-11-27: "Same bug with the blocks of snow, when they are under the car or when they accumulate, they render through things, and this should be fixed.")

#### Scenario: Check: snow under and beside a car
- **WHEN** a car stands or drives in the snow and is looked at from every side
- **THEN** the snow under it, at its wheels and heaped against it is hidden where the car stands in front of it

### Requirement: Snowfall stays light while driving
The snowfall SHALL look while driving, even slowly, as it does at a standstill: it SHALL NOT get stronger, and the snowflakes SHALL NOT get long at speed. (Owner, 2026-11-27: "Snow effect looked okay when on a standstill, but was wayy too strong when driving, even slowly. I see the snowflakes get very "long" when driving at speed, so this needs to be scaled down majorly.") Nor SHALL the snowfall disappear while driving. (Owner, 2026-12-01.)

#### Scenario: Check: standing and at speed
- **WHEN** the same snowfall is seen from a standing car, a slow one and one at top speed
- **THEN** no more of the picture is covered by flakes while driving than standing, and no flake is drawn out into a streak

### Requirement: Rain streaks stay short while driving
Raindrops SHALL NOT stretch into long streaks when driving; the amount of rain is right as it is. (Owner, 2026-12-01.)

#### Scenario: Check: rain at speed
- **WHEN** the same rain is seen from a standing car and from one at 110 a tick
- **THEN** the longest drop at speed is at most three times the longest standing, and about as many drops are shown

### Requirement: The wet tarmac shows the lights
Rain SHALL leave a slight reflection of the cars' head and tail lights on tarmac only. (Owner, 2026-12-01.)

#### Scenario: Check: lights on the wet road
- **WHEN** a car stands on wet tarmac, and then on dirt, seen from behind and from ahead
- **THEN** a faint streak of its tail lights (stronger while it brakes) or its headlights shows on the tarmac, and nothing on dirt

### Requirement: Slides and rams throw spray and snow
A powerslide or a ram SHALL throw many more snow and rain particles from under the wheels, more with speed, and put more of them on the screen. (Owner, 2026-12-01.)

#### Scenario: Check: a slide and a ram
- **WHEN** a car powerslides fast in rain and in snow, and when two cars ram
- **THEN** spray or snow bursts from the sliding wheels and from between the rammed cars, and the player's screen is splashed

### Requirement: Snow lies about forty centimetres deep at most, and cars plough through it
Snow SHALL be dynamic and 3D, SHALL accumulate during the race, and SHALL be pressed by what touches it as in real life. Its level lies about 40 cm deep; its wind-cut drifts stand about a metre high, up to about 1.2 m in the lee of a road, as in concept B. It is a look only. (Owner, 2026-12-01; 2026-12-03 about 40 cm; 2026-12-12 picked concept B.)

#### Scenario: Check: the bed at its cap
- **WHEN** snow has fallen until the bed stops growing, and a car drives through it
- **THEN** the bed's level is at most 30 units, no snow stands higher than 78 units (1.3 m), each wheel leaves a rut below the bed's top with snow heaped beside it, and nowhere under the car does the snow stand above its underside

### Requirement: Tyres are heard on the wet road and in the snow without a loop
With the 3D sound every car's tyres SHALL be heard from the car on the wet road and in the snow, as loud as the car rolls on the ground and silent in the air: on the wet road a hiss, with the water thrown up at speed; in snow a press through the snow, not footsteps, with a swish of wet snow at speed. They SHALL be real recordings laid so that no loop point or rhythm is heard. Classic sound hears none of it. (Owner, 2026-12-02, picked "A: continuous tyre-surface beds".)

#### Scenario: Check: tyres rolling in the weather
- **WHEN** a car drives in snow and in rain, slower and faster, in the air and standing, and the race ends
- **THEN** its tyres are heard in snow and on the wet road, louder the faster it rolls, not at all in the air, standing or after the race; and the recordings as they are laid repeat themselves at their own length far less than a loop of them would

### Requirement: Snow lies as a faceted bed the trails are cut into
Off the road the snow SHALL lie as a faceted bed of white and pale-blue facets reaching far out from the eye, each facet catching the light differently, cut by the wind into drifts as in concept B, and the trails SHALL be cut into it: a floor below its top, walls down to the floor, berms of the pushed-aside snow. A look only. (Owner, 2026-12-02; 2026-12-03; 2026-12-12 picked concept B.)

#### Scenario: Check: the faceted bed and its trails
- **WHEN** a car drives through snow at its cap and the eye looks along its trails from above, from under the ground, and beside a road
- **THEN** hundreds of facets in many shades lie between the ground and the drifts' crests, none nearer the eye than the falling snow, none on the road and none from under the ground; and the trails near the eye are drawn with a floor below the bed's top, berms above it, and their faces turned from the eye left out

### Requirement: Snow stands in banks along the roads, and the road is packed and rutted
In snow the roads SHALL have chunky banks of snow along their edges, and the road SHALL be packed snow with ruts running along it, lower than the snow beside it, as in concept B. It is a look only. (Owner, 2026-12-03, picked "Deep like the picture"; 2026-12-12 picked concept B: "I also like how the road is lower than the rest of the track".)

#### Scenario: Check: banks along the road, and the road packed and rutted
- **WHEN** a race starts in snow and the eye looks along a road, and then a car drives off the road through a bank
- **THEN** banks of snow stand along both edges of the road and none on it, the road is packed snow lower than the bed beside it with ruts running along it, and the car breaks the bank where it goes through, the snowfall building it up again

### Requirement: Rain and snow are seen clearly in the car lights
When the cars' lamps are on, as on a night stage, the streaks of rain and the snowflakes in a car's headlight beams and by its tail lights SHALL be clearly seen: bright, solid and many, while what falls in the dark stays faint. (Owner, 2026-12-04: "you can clearly see the streaks of rain or snow, and only when we have our headlights active. Same for taillights. Right now, it is a bit too subtle.")

#### Scenario: Check: rain and snow in the lights at night
- **WHEN** a car stands in the rain and in the snow on a night stage, seen from ahead and from behind
- **THEN** the drops in its headlight beams and by its tail lights are drawn bright and solid in their light's colour, several times as plainly as those in the dark, and the flakes in the light are bigger than those in the dark

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a night race in the rain and one in the snow
- **THEN** the streaks of rain and the flakes in the headlights and by the tail lights read clearly, and the owner signs it off

### Requirement: Lights that are off light no rain or snow
Rain and snow SHALL be lit only by lights that are on: by day the headlights light no rain or snow, and the tail lights only while the car brakes. (Owner, 2026-12-04: "only when we have our headlights active. Same for taillights.") By day what a braking car's tail lights light SHALL be faint, far fainter than at night. (Owner, 2026-12-05: "The snow/rain highlights with the car lights: its too pronounced during daytime stages. Should be more faint.")

#### Scenario: Check: rain and snow in the lights by day
- **WHEN** a car stands in the rain and in the snow on a day stage, seen from ahead and from behind, rolling and then braking
- **THEN** no drop or flake is lit while it rolls, and while it brakes only those by its tail lights are

#### Scenario: Check: faint by day
- **WHEN** a car brakes in the rain and in the snow, once on a day stage and once on a night stage, seen from behind
- **THEN** by day at most a third as many drops or flakes are lit by its tail lights as at night, each lit at most half as brightly

### Requirement: A headlight's beam reaches far and fades out smoothly
At night a headlight's beam SHALL light the rain and snow further out than before and fade out smoothly towards its end and its edges, as light does, with no edge where the lit streaks stop. (Owner, 2026-12-05: "for nighttime though, the cone seems too small, and too harsh at the ends. It should be more natural. Further out, and smoother at the ends.")

#### Scenario: Check: a longer beam that fades out smoothly
- **WHEN** a car stands in the rain and in the snow on a night stage, and the drops its headlights light are counted and their brightness measured in slices along the beam and across it
- **THEN** lit drops are seen at least twice as far ahead as before (beyond 2,000 units), and from the beam's brightest part to its end and to its edges both how many are lit and how brightly fall off step by step, no slice dropping to less than half of the one before it

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a night race in the rain and one in the snow
- **THEN** the beams reach far and fade out naturally, and the owner signs it off

### Requirement: Snow has depth, as in the first picture
Snow SHALL have real depth, like Forza Horizon 3; concept B (`nfm-lit/round-1212/concepts/concept-B.png`), picked by the owner, now sets the bed's look and colours in place of the first picture, and the cars' marks follow how real snow is pressed. A look only. (Owner, 2026-12-05; 2026-12-10; 2026-12-12 picked concept B.)

#### Scenario: Check: the game beside the picture
- **WHEN** a race in snow at its cap is drawn behind the cars on stage 1's first straight and set beside concept B
- **THEN** the bed lies in wind-cut drifts lit from one side, in the concept's colours but for the sky, which is the stage's own ("Snow keeps each stage's own sky"), and the road lies lower than the bed between chunky windrows

#### Scenario: Check: a car sits in the snow
- **WHEN** a car drives through snow at its cap and is drawn from behind and from the side
- **THEN** the snow in front of its wheels and lower body hides them where it is nearer, and no snow is drawn over the car where the car is in front

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in snow
- **THEN** the snow reads as deep, and the owner signs it off

### Requirement: The weather is picked in the stage select
On the stage select the player SHALL pick the weather as well as the stage: left and right pick the stage, up and down the weather (Dry, Rain, Rain and fog, Snow), shown on the screen, and the race is run in the weather picked. It is the game's Weather setting, kept for the next time. (Owner, 2026-12-05: "weather selection should be there during the stage selection. Left-right selects track, up-down should select weather then.")

#### Scenario: Check: picking the weather
- **WHEN** on the stage select the player presses up and down, on the keyboard, a controller's pad and by clicking the arrows, then left and right, then starts the race
- **THEN** each press of up or down shows the next or the one before of Dry, Rain, Rain and fog and Snow, left and right change only the stage, the race is run in the weather shown, and the Weather setting holds it after the game is started again

### Requirement: Snow keeps each stage's own sky
Snow races SHALL keep each stage's own sky and light; the sky is the one difference from the first picture, by choice. (Owner, 2026-12-06: picked "Keep each stage's own sky": "Snow keeps the stage's sky and light, as now; the sky stays the one difference from the picture by choice.")

#### Scenario: Check: the sky in snow
- **WHEN** a stage is loaded in snow
- **THEN** its sky and light are the stage's own, paled as snow pales them, and not the first picture's sky

### Requirement: Snow is deep across the whole map
The snow SHALL have depth across the whole map, as in the first picture, not only near the cars: as far as the stage is drawn, the snow is a bed with height, never a flat colour or texture on the ground (flat counts as no depth). (Owner, 2026-12-06: "As in the original screenshot, snow must have depth across all the map, not just a texture on the ground (which means original depth = 0 depth). All map must hav edepth, like forza horizon 3.")

#### Scenario: Check: depth across the whole map
- **WHEN** a race in snow at its cap is drawn on a stage drawn far, and the snow's facets are measured out to where the stage is drawn
- **THEN** the bed's facets reach as far as the stage is drawn, rising and falling within the bed's depth and lit by their slopes all the way out, bigger far off as the picture's far snow is, with no gap between them

#### Scenario: Check: the horizon in the game
- **WHEN** a race in snow is drawn on stage 1 and on a stage that is drawn far, looking along the longest view each has
- **THEN** the snow out to the horizon reads as a deep bed of facets, not a flat ground

### Requirement: The rain in the lights looks right
The rain in the cars' headlights and tail lights SHALL look better than it did on 2026-12-09, when it felt "a bit weird". (Owner, 2026-12-10: "perhaps make rain look better in the headlights/taillights. Feels a bit weird atm.")

#### Scenario: Check: lights in the rain at night
- **WHEN** cars stand in the rain on a night stage, seen from ahead and from behind
- **THEN** the light shows in the wet air along each beam and round each tail light, the lit streaks are fine lines of uneven brightness, and the owner signs it off

### Requirement: Rain and snow collect in craters
Rain and snow SHALL collect in the explosions' craters. (Owner, 2026-12-10: "Rain should collect + snow.")

#### Scenario: Check: a crater in rain and in snow
- **WHEN** a crater is dug in the rain, and another in the snow, and the race goes on
- **THEN** water gathers in the first and snow in the second, deeper as the race goes, up to a cap

### Requirement: Snow lies in the world, about forty centimetres deep
Snow SHALL be fully dynamic and in the world, with actual depth, not a texture on the ground: its level about 40 cm, its drifts higher, as in concept B. (Owner, 2026-12-10: "Lets aim for 40cm depth."; 2026-12-12 picked concept B.)

#### Scenario: Check: the bed's depth
- **WHEN** snow lies at its cap and a car drives through it
- **THEN** the bed's level stands about 24 units (40 cm) above the ground across the map, its drifts higher, the car's wheels press ruts into it down to where they stand, and the owner signs it off

### Requirement: Rain runs down the screen in streaks
In rain the streaks on the screen SHALL be enhanced: the drops on the screen run and leave streaks behind them. (Owner, 2026-12-10: "enhance rain streaks on the screen (viewport)".)

#### Scenario: Check: at rest and at speed
- **WHEN** the player's car stands in the rain for ten seconds, then drives flat out for ten
- **THEN** running drops leave tapering see-through trails at least four times as long as the drop is wide; at rest they run down; at speed more of them run, faster, and outwards from the middle; and a wiper's pass clears the trails it crosses

#### Scenario: Check: every view
- **WHEN** it rains in the chase view, from the helmet, in split screen, and in windows of 1720x720 and 2560x1080
- **THEN** the streaks are drawn in each, inside their own picture or pane

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in the rain
- **THEN** the streaks on the screen read as rain running off glass, and the owner signs it off

### Requirement: The wipers on the cars are seen again
The windscreen wiper that was visible on the car SHALL be added back. (Owner, 2026-12-10: "add back windscreen wiper that was visible on car previously".)

#### Scenario: Check: seen in every weather
- **WHEN** a car with a windscreen is looked at from ahead of it in the dry (with Damage and heat on), in the rain and in the snow
- **THEN** its wipers are drawn in each, at least twice as thick as before, wiping in the rain and in the snow, and the card's depth test hides none of them (the draw-order probe)

#### Scenario: Check: from the helmet in snow
- **WHEN** the player drives a closed car in the snow, seen from the helmet
- **THEN** the wipers pass over the windscreen and clear the flakes that settled on the screen

#### Scenario: Check: the owner looks
- **WHEN** the owner looks at their car and the others in the rain and in the snow
- **THEN** the wipers are seen as before, and the owner signs it off

### Requirement: The wind carries the snow, and is heard when it does
Snow SHALL be enhanced further: the wind carries the snow and moves the snowfall, and the wind is dynamic, so that when it is heard it happens. (Owner, 2026-12-10: "enhance snow some more. Wind should carry snow a bit, it should move snowfall, and wind should be dynamic so if I hear it then it happens.")

#### Scenario: Check: gusts and lulls over two minutes
- **WHEN** a snow race runs two minutes and the wind's loudness, the flakes' sideways speed and the snow blown off the bed are sampled every tick
- **THEN** the wind rises and falls at least six times; in the calmest tenth of the time it is at most a third as loud as in the gustiest tenth; the flakes move sideways at least three times as fast in the gustiest tenth as in the calmest, and more snow blows off the bed; loudness and sideways speed rise and fall together (correlation 0.9 or more); and the wind's direction veers by 30 degrees or more

#### Scenario: Check: the same every time
- **WHEN** the race is played back, and when rollback takes it back 50 ticks
- **THEN** the wind and what it carries are the same at the same tick, and the 20 recorded races match with the weather on

#### Scenario: Check: the owner looks and listens
- **WHEN** the owner drives a race in the snow with the 3D sound
- **THEN** each time the wind is heard the snow is seen carried by it, and the owner signs it off

### Requirement: The rain in the player's lights is as full as when only the player lit it
The raindrops and flakes the player's own headlights and tail lights light SHALL be no fewer now that every racer's lights light the rain than when only the player's car lit it. (Owner, 2026-12-10: "Comparing the rain highlights in the tail and front lights, I can see that the amount of raindrops that headlights highlight has lessened.")

#### Scenario: Check: with and without the others' lights
- **WHEN** it rains at night with seven cars round the player, once with every car's lamps lit and once with only the player's
- **THEN** the drops lit by the player's lamps with all lit are at least 95% of those lit with only the player's, and the least lit other car within 2,000 units still has at least half as many as the player

### Requirement: Rain, snow and the lights stay light enough to race in
Rain and snow, by day and at night, and the cars' lamps lighting them SHALL be light enough that the race reads clearly through them, lighter than on 2026-12-10 and still reading as rain and snow. (Owner, 2026-12-10: "the game is so barely visible with rain. Its too heavy. same with headlights effect. Looks great, but if it wasnt so heavily distracting from the game.")

#### Scenario: Check: lighter than before
- **WHEN** the weather's looks are measured against those of 2026-12-10
- **THEN** a near drop covers at most 0.45 of its pixels (0.70 before) and a near flake at most 0.65 (0.95), the lit drops at most 3 more for their light (7) and glow at most 0.4 (0.8), the beams' haze covers at most 0.08 (0.16) and the tail halos 0.25 (0.42), the fog starts at least 0.85 of the stage's own distance in rain and 0.8 in snow (0.7 and 0.6), and at most 0.75 drops land on the screen a tick at full speed (1.0)

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in the rain by day and at night, and one in the snow
- **THEN** the race reads clearly through the weather and the lights, and the owner signs it off

### Requirement: Rain runs off the screen like water on glass
The drops running on the screen SHALL look like water on glass: a running drop goes in fits, catching and creeping then slipping on, and its streak is a faint wet film with beads left along it, never a bright line. (Owner, 2026-12-10: "rain streaks on screen dont look the best.")

#### Scenario: Check: in fits, a faint film
- **WHEN** rain runs on the screen for ten seconds
- **THEN** some running drops are caught creeping while more slide, the streak's film covers at most 0.2 of its pixels and its beads at most 0.35

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in the rain
- **THEN** the streaks on the screen read as water running off glass, and the owner signs it off

### Requirement: Snow lies deep from the start
The snow SHALL read as deep from the start of a race, not only at its cap: its top on the whole at least 16 units (about 27 cm) up when a race starts and at least 21 units (35 cm) at its cap, its crests at most 78 units (1.3 m). (Owner, 2026-12-10: "Doesnt seem deep at all."; 2026-12-12 picked concept B, drifts to about 1.2 m.)

#### Scenario: Check: the bed's top at the start and at the cap
- **WHEN** the bed's height is worked out at the start of a race and at its cap
- **THEN** its top on the whole is at least 16 units up at the start and 21 at the cap, and its crests at most 78

### Requirement: Trails in the snow keep up with the car, and the berms it drives through lie flat
The ruts a car presses SHALL reach the car in every frame, not catch up once a tick, and snow a car drives over SHALL never stand through it. (Owner, 2026-12-10: "skidmarks from behind car dont appear dynamically, they appear slower than the game"; "Snow brings a lot of snow objects, all of which render somewhat bad. In front of other objects, they render.")

#### Scenario: Check: the newest trail moves, a berm crossed lies flat
- **WHEN** a car drives through snow at speed, then across another car's ruts and heaps
- **THEN** in every frame the snow is pressed under each wheel and under any part of the body lower than the snow, and no heap stands through the car

### Requirement: Wheels press the snow, the body only where it is lower
The snow SHALL be marked by what touches it: each wheel on the ground presses its own rut, deeper and wider the more weight is on it, none while in the air; the body only where its underside is lower than the snow, down to its own height; a drifting car pushes a small, realistic hill to the outside of its slide. A look only. (Owner, 2026-12-10: "The only thing that leaves like snow marks might be the wheels [...] If you drift in snow, then it can leave like a little hill".)

#### Scenario: Check: a rut per wheel, by its load
- **WHEN** a car drives straight through snow at its cap, then corners hard, then jumps and lands
- **THEN** each wheel leaves its own rut, one rut a tyre wide per wheel and no channel as wide as the body; the ruts of the outside wheels in the corner and of the landing are deeper or wider than those of a straight run; no rut lies where the wheels were in the air

#### Scenario: Check: the body only where it is lower
- **WHEN** a car with a low underside and one with a high underside stand in snow at its cap
- **THEN** under each the snow's top lies at or below its underside everywhere, the low car's floor scrapes the snow between its ruts to its own height and the high car's leaves it as it was

#### Scenario: Check: a little hill outside a drift
- **WHEN** a car slides sideways through snow
- **THEN** a hill of snow at most a third of the bed's depth high builds up on the outside of the slide, higher than beside a straight run

### Requirement: Ruts and heaps in the snow are smooth
The ruts, heaps and hills the cars leave SHALL look like snow, smooth and rounded, never choppy: no blocks, no steps along a rut, and no pieces that jump on once a tick. (Owner, 2026-12-10: "snow trenches left by the car driving, they are very choppy. It's as if they don't look like snow [...] So it needs to become 100% more dynamic. Think of a different system".)

#### Scenario: Check: no steps along a rut
- **WHEN** a car drives a curve through snow and its rut is sampled along its middle every 6 units
- **THEN** the rut's floor changes by at most 2 units from one sample to the next and its walls rise smoothly from the floor to the bed, with no step of more than a third of the bed's depth between neighbouring points of the surface

#### Scenario: Check: the other AI looks
- **WHEN** pictures of cars driving, cornering, drifting and landing in snow are shown to the other AI with the question whether the snow looks realistic
- **THEN** its answer is given in the report, and anything it finds unrealistic is fixed or reported

### Requirement: The wind shapes the snow in waves across the map
The bed SHALL have a dynamic height across the whole map, shaped by the wind as waves: ridges across the wind with a long gentle side to the wind and a short steep side away from it, rising and dying along their length. A look only. (Owner, 2026-12-10: "it can be a little bit mimicking the waves"; 2026-12-12 picked concept B.)

#### Scenario: Check: waves across the wind
- **WHEN** the bed's top is sampled along the wind and across it on a race in snow
- **THEN** along the wind it rises and falls in waves, each rising over at least twice the way it falls, by at least a quarter of the bed's depth from trough to crest, and across the wind each crest varies in height along its length; its crests stay at most 78 units (1.3 m) up

### Requirement: Snow lies on ramps and obstacles
In snow, snow SHALL lie on every upward-facing face of the stage, ramps and the tops of obstacles included, as much as on level ground where it is nearly level and less the steeper it is. (Owner, 2026-12-10: "Some obstacles don't have like a good snow cover on them, for example, some ramps".)

#### Scenario: Check: a ramp in the snow
- **WHEN** a stage with ramps is drawn in snow
- **THEN** a ramp's upper face sloped up to 30 degrees is covered as fully as a level road, a steeper face less, and a wall's side not at all

### Requirement: The stage's far land and pieces suit the weather
In snow and in rain the stage's background (its far hills), its ground and the colours of its pieces SHALL suit the weather, so no stage keeps a colour that looks out of place with it: in snow cold and snowy, in rain darker and greyer. (Owner, 2026-12-10: "some maps have a sort of a background and terrain color which does not coincide well with rain or like snow, makes it look weird. So fix that also.")

#### Scenario: Check: the far hills and the pieces in the weather
- **WHEN** a stage with warm-coloured hills, ground and pieces is loaded in snow and in rain
- **THEN** in snow its far hills are pale and cold, nearer white than their own colour, and its pieces' sides are cooler than their own colour; in rain the hills, the ground and the pieces are darker and greyer than their own colour; dry weather leaves them as they were

### Requirement: Raindrops on a car stay on it and behind its nearer parts
The rain splashing on a car SHALL stay on the car in every frame, turning and moving with it, and SHALL be hidden by the parts of the car in front of it, as the car's own parts are. (Owner, 2026-12-12: "raindrops on the car seem to be stuttery, and they have a bad render order.")

#### Scenario: Check: on the car between ticks
- **WHEN** a race in the rain is probed at 8 moments through each of 40 ticks, without run-ahead and with it
- **THEN** no crown on a car moves off its place on the car between the ticks (each is drawn in the car's own frame), and none jumps more than 1 pixel at a tick

#### Scenario: Check: behind the car's nearer parts
- **WHEN** a car with crowns on its bonnet and boot is drawn from behind and from ahead
- **THEN** each crown is drawn among the car's own polygons right after the face it lies on, so a nearer part of the car (its roof, its cabin) is drawn over it, in software with the game's order alone too

### Requirement: Snow is sculpted into tall faceted drifts, as in concept B
In snow the bed SHALL look as concept B (`nfm-lit/round-1212/concepts/concept-B.png`) as closely as the game can draw it: chunky, irregular flat-shaded facets, smaller near the eye; wind-cut drifts with a long gentle slope up from the wind, a sharp crest and a steep blue lee, about a metre high, rising and dying along their length, over broad swells. A look only. (Owner, 2026-12-12: "Attempt to mimic this snow in as much similarity as possible.")

#### Scenario: Check: the drifts' shape and height
- **WHEN** the bed's top is sampled every 8 units across the wind and along it, away from roads, at the snow's cap
- **THEN** each drift rises over at least twice the way it falls; its crest stands at most 66 units (1.1 m) above the ground and the tallest crests at least 50 (concept B's run from about 0.45 to 1.1 m), troughs between 8 and 24; along a crest its height changes by at least a third; and the highest point within 2000 units differs from the lowest by at least 40 units

#### Scenario: Check: chunky facets
- **WHEN** the bed is drawn from a race's chase camera at the snow's cap
- **THEN** the facets within 1500 units of the eye are at most 160 units on a side (concept B's lie about 90 apart there), smaller than those far off, and their corners lie off a regular grid

#### Scenario: Check: beside the concept
- **WHEN** a hidden race in snow at its cap is pictured from the chase camera on stage 1, off the road beside it, and set beside concept B
- **THEN** the picture shows the same parts as the concept: drifts with lit slopes and blue lees across the field, the road lower between chunky windrows, a taller drift in the lee of the road, the car in its mould and shards blowing off the crests; and its snow is in the concept's colours: how much bluer than red and how bright its pixels are, at the middle and at the 90th in a hundred, within 8 of the concept's

### Requirement: The road lies lower than the snow, between chunky windrows
In snow the road's packed snow SHALL lie near the ground, lower than the snow beside it, with a chunky ploughed windrow along each edge (a steep face up from the road, a lumpy crest, a slope to the field) and a drift up to about 1.2 m downwind of the road. A car breaks a windrow; the snowfall builds it again. A look only. (Owner, 2026-12-12: "I also like how the road is lower than the rest of the track, and that its somewhat chunky".)

#### Scenario: Check: across a road
- **WHEN** a race starts in snow at its cap and the snow is sampled across a straight road and 600 units out to both sides
- **THEN** the road's snow lies at most 4 units above the ground, each windrow's crest at least 30 units above the road's snow within 150 units of the edge, its height varying by at least a quarter along the road; on the downwind side the snow 100 to 450 units out stands at least 10 units higher than on the upwind side, its highest at most 78 units (1.3 m)

#### Scenario: Check: through a windrow
- **WHEN** a car drives off the road through a windrow
- **THEN** the windrow is broken where it went through, and the snowfall builds it up again

### Requirement: The whole car moulds deep snow
Where the snow stands higher than a car's body, the car SHALL press its own shape into it, as in concept B: a trench as wide as the body with crisp walls, the wheels' ruts in its floor, the pushed-out snow in berms beside it and before its nose. A look only. (Owner, 2026-12-12: "the car as a model would dynamically deform the snow"; picked concept B.)

#### Scenario: Check: a car through a drift
- **WHEN** a car drives straight through a drift taller than its body, then stops
- **THEN** behind it lies a trench at least as wide as its body down to its underside, with the wheels' ruts lower in its floor, walls rising at least 1 unit per unit across, berms above the snow beside it on both sides, and snow heaped before its nose where it stopped; nowhere does the snow stand inside the car

### Requirement: The wind tears shards off the drifts
In snow the wind SHALL tear small triangle shards of snow off the drifts' crests and drive them downwind low over the field, more in a gust and fewer in a lull, as in concept B; the falling flakes are small triangles too. A look only. (Owner, 2026-12-12: "the snow particles perhaps could be enhanced that are occurring due to the wind"; picked concept B: "The wind tears small triangle shards off the crests".)

#### Scenario: Check: shards in a gust and a lull
- **WHEN** a snow race is drawn in the gustiest and the calmest tenth of two minutes
- **THEN** triangle shards are drawn starting at drifts' crests and moving downwind, at least twice as many in the gust as in the lull, each a triangle; and every falling flake is drawn as a triangle

### Requirement: Snow runs as smoothly as rain
A race in snow SHALL run as smoothly as the same race in rain: the snow SHALL NOT make the game stutter. (Owner, 2026-12-12: "toggling on snow was quite stuttery. And if I put on rain, it immediately did not stutter. So snow is very stuttery right now.")

#### Scenario: Check: garbage and pauses in snow and rain
- **WHEN** the same hidden race is run in snow and in rain and the memory the snow's code allocates and the collector's pauses are recorded
- **THEN** the snow's code allocates under 40 MB in the race, and the snow race has at most a fifth more young collections than the rain race
