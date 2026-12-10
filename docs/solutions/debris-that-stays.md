# Debris that stays, and the rain counted fairly

*10 Dec 2026, from the owner's "Each car should have 2 headlights", "the amount of raindrops
that headlights highlight has lessened" and "physx particles which throw shit everywhere ...
I want all particles to stay, everywhere (and we need to keep it optimized, also)."*

## What happened

- With every racer's lights on, the player's beams showed a seventh of the lit rain they had
  alone: one budget of 2,400 lit drops was shared evenly by every lit region of every car.
- Debris vanished: realism kept 400 pieces (oldest first), a personality 96, PhysX's chunks
  faded after 28 s, an explosion's clods after two seconds.

## The causes, and what worked

- **A fairness check that measured the wrong thing.** "No car is favoured" counted each lit
  drop for the first car whose region showed it. Beside the player's wide beams a car's
  drops are mostly in the overlap, so it looked starved; the even share passed only by
  starving the player. Counting a drop for every car whose light holds it
  (`Fall.countShared`, checks only) showed the other cars' counts did not depend on their
  budget at all (the same with 4,800 and 14,400). Lesson: before raising a budget, check the
  measure; change both the cap and the count only with numbers from each.
- **A cap breaks "stays".** The other AI's review caught that the plan's 32,768 cap would
  take pieces away in a long race. A store that doubles costs about 50 bytes a piece; the
  frame's cost is bounded by the drawing budget (cells nearest first, 3,000 pieces), not by
  the pieces lying.
- **Spend a drawing budget when queueing, not when drawing.** The queue sorts far to near, so a
  budget counted while drawing is taken by the far cells first and the near ones go short; and
  pieces in the air, queued apart, slipped past it (the other AI's review). Pick the pieces
  nearest first in `queue`, flying ones included, and let `draw` only draw the picks.
- **Trigonometry per corner was most of the cost.** A frame of 2,837 pieces did about ten
  `Math.cos`/`sin` a piece: 0.37 ms in the cloud, 0.746 ms on the laptop (limit 0.6). Keeping
  each piece's cosine and sine and a table of polygon corners cut it to about 0.1 ms in the
  cloud. A number measured in the cloud is not the PC's: the laptop was twice as slow.
- **Bound what is looked at, not only what is drawn.** A drawing budget caps the pieces drawn,
  but a cell kept for one big piece still had every small piece in it walked (the second
  review). A cap on pieces looked at a frame (eight times the drawing budget) bounds the cost
  whatever lies in the cells; the check packs 100,000 small chips into one cell.
- **Culling with the camera's tilted look.** `DrawQueue.look` includes the pitch: its x and z
  are shortened by cos(pitch), and looking down from the around view the cells under and
  just behind the eye are in the picture. Level the way first, and let the eye's height
  widen the cull, or a high view draws 19 of 140 pieces.
- **Camouflage.** Asphalt chips in the road's own colour vanish on the road: darken them
  (the broken underside) and mix in earth, and make the pieces big enough to see (8 to 20
  across; slabs 30 to 58).
- **Checks share statics.** `CarLooks.debris`, `Ground.RACE`, `Weather.kind` and
  `Craters.SEEN` are static: one check left the store on, and PhysX's own checks then saw
  every piece handed over. Every check that turns a static on turns it off again at its end,
  and a check that depends on the ground being bare sets it.
- **Thrown pieces fly in the store.** The particle pools are rings that overwrite their
  oldest; an explosion's 1,500 smoke puffs would overwrite debris still in the air.

## How it is checked

`cloud/check.sh extras powerups` ("four grounds", "a race of 200 blasts, then 100,000
pieces", "lies on what is under it", "a road and grass"), `physx` ("a piece at rest lies on
with the race's others"), `realism` ("debris stays": after 100,000 more the first is where it
fell), `weather` ("as full as alone", "no car is favoured"), `night` ("two beams").
