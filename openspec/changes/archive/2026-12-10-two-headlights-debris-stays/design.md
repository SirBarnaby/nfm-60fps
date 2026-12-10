# Design

## Races stay the original's
Everything here is drawing: NightLights, Fall, Explosions' debris, the new
`Strewn` store and PhysX read the race's copy after real ticks and draw from
their own random streams (`Dice`). Craters' race code is untouched. Gates:
the 20 recorded races (`cloud/check.sh`, `test\verify-races.ps1`, rollback
50, the looks run with powerups, night, rain and snow).

## Two headlights
`NightLights` keeps one fan per lamp (cars x 2): each fan starts at its lamp,
aims along the car, is blocked by walls and cars on its own (`blocked` per
fan), and is drawn as before. Each fan's bands cover a little less than the
old single fan's so the overlap ahead is about as bright as the old middle
(a lit pixel is two dithers of about 0.27 over each other). Car faces in a
beam: the brighter of the two lamps lights them. Glare is already per lamp.
The fans' cost doubles: on the software renderer the night's drawing was
0.47 ms a scene; budget 1.0 ms.

## The rain in the player's lights
`Fall.lit` gave every lit region an even share of one budget (2,400), so the
player's beams got a seventh of what they had alone. Now the budget is per
car: the regions of the car whose lamps are nearest the eye (the player)
share 2,400 as before; every other car's regions share a budget of their own,
2,400 at most, and all the others together at most 4,800 (even shares by
car). The checks count a drop that two cars' beams hold for both cars
(`Fall.countShared`, set by the checks only): counting it only for the car
whose region showed it first had made a car beside the player look starved
where their beams cross, which the even share hid by starving the player.
Measured: the others' counts are the same with 4,800 and with 14,400 for
the others, so their budget does not bind (the review's finding 2).

## Debris that stays: `Strewn`
One store for the whole race that never takes a piece away: it starts at
32,768 pieces and doubles when full (a piece is 28 bytes: a million is 28
MB), so every piece that lands stays (the review's finding 1: a cap broke
"all particles stay"). Realism's "up to a cap, oldest first" ring is gone
with its owner-asked keep-everything replacement. Each piece: x, y, z,
size, turn, colour, kind (chip: a flat irregular polygon; slab or clod: a
low box drawn as a top and the two sides turned to the eye when near). A
hash grid of 640-unit cells holds them; a piece is put in its cell when it
lands and taken out when kicked.

Drawing: the extras' framework (`Features`) queues it after every feature:
each cell within 6,000 of the eye and not behind it is one queue item (a
ground item; a cell with raised pieces is queued at its middle so the ramp
under it is drawn first). Cells are taken nearest first and their pieces
picked when queued, flying pieces first, until 3,000 are picked (so the far
cells, drawn first, never take the budget from the near ones, and pieces in
the air count in it: the PC review's finding 1); a piece smaller than 1.2
pixels on screen is left out; slabs
beyond 1,500 are drawn as their top only. So the cost is bounded by the
budget, not by the pieces lying.

Kicks: after each tick every car moving faster than 6 a tick looks in the
cells about it; a piece within its radius and near its height leaves the
store and flies again (Strewn's own `Particles` pool, kept), with the car's
speed and a lift, and lands again.

Who feeds it: `Particles` kept pieces (the store is always there in a race,
not only with the Damage extra: `CarLooks.debris()` returns it); realism's
own debris ring goes (its drawing moves to `Strewn`), its oil stays;
PhysX chunks, once asleep or past their time, are handed over as slabs in
their colour and leave PhysX (its 160 bodies then never run out while
pieces stay).

## Debris and craters by terrain
`RaceView` gets each piece's colour and surface. At a blast, the ground under
it: the last level piece on the flat ground that holds the point (its colour;
surface 0 road, 1-2 loose, 3-4 bumpy), else the stage's ground; green-ish is
grass, in snow the snow. Palettes: road (the piece's grey, darker chips,
asphalt slabs), grass (greens, turf clods green on top with earth), dirt/sand
(the ground's colour lighter and darker, clods), snow (white clumps, earth
clods), rain darkens all (mud). A stick throws 140 pieces (a bomb 70, a wreck
100): most small and far (out to 1,600), a dozen slabs or clods near. With
the PhysX extra on its own chunks take the terrain's colours.

The crater: rubble and the scorch take the terrain (road: slabs of the road's
colour tilted on the lip, the bowl earth; grass: green torn edges; snow:
white thrown edges with earth beneath). Eight to ten dark rays run out
from the lip across the ground (flat polygons, dithered, on the ground under
them), drawn with the scorch.

## The card
Nothing new on the card: pieces, rays and fans are polygons through `Canvas`
as before (kept scenes; marks unchanged). Untested on the card until the PC
check.

## The other AI's review
`test\blind-review.ps1 -Base <first extras commit>` on the PC through Remote
Control: Codex reviews the extras against the specs; findings land in
`docs\reviews\`; real bugs are fixed and the rest reported.
