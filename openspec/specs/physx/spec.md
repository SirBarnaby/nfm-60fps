# PhysX

## Purpose
PhysX in the game, to try it out. It is merely a visual thing: what it moves is seen, and no race depends on it.

## Requirements

### Requirement: PhysX to try out
The game SHALL have PhysX built in, so the owner can try it out. (Owner, 2026-11-27.)

#### Scenario: Check: PhysX moves things in a race
- **WHEN** a race is played with PhysX switched on and cars crash
- **THEN** PhysX moves loose pieces through the world: they fall, tumble, come to rest, and a car that drives into them pushes them away

### Requirement: PhysX is only visual
PhysX SHALL be merely a visual thing. Its results need not be 100% identical from one run to the next. (Owner, 2026-11-27.)

#### Scenario: Check: the same race with PhysX on
- **WHEN** a recorded race is replayed with PhysX switched on
- **THEN** every car ends where it ended in the recording

### Requirement: Pieces move smoothly in every frame
Loose pieces and particles (PhysX's pieces, flying debris, smoke, dust, spray, clods, sparks, grit) SHALL move smoothly from frame to frame, with no jump or stutter at the race's ticks. (Owner, 2026-12-12: "NVIDIA physics particles are stuttery across different frames".)

#### Scenario: Check: no seam at a tick
- **WHEN** a race with PhysX, explosions and sliding cars is probed at 8 moments through each of 40 ticks, without run-ahead and with it
- **THEN** no piece or particle jumps more than 1 pixel from where the last tick left it, except where it lands, bounces or is born, and none shrinks and grows again within a tick

### Requirement: Pieces and particles come in different shapes
Loose pieces and particles SHALL not all be squares: most small ones are triangles, others shards of four or five corners, each its own shape, and PhysX's pieces are wedges, shards and plates that lie and tumble as they look. (Owner, 2026-12-12: "all physics particles right now seem to be squares, which is maybe not ideal, because I think triangles are a bit quicker to render. And perhaps we should even use a bit different shapes.")

#### Scenario: Check: shapes
- **WHEN** a hundred clods, chips and grit are thrown, and an explosion and a crash throw PhysX pieces
- **THEN** more than half of the small ones are drawn with three corners and no two neighbouring ones alike; no PhysX piece is a box, and each comes to rest on one of its own faces, touching the ground

#### Scenario: Check: the owner looks
- **WHEN** the owner races with explosions and crashes
- **THEN** the owner signs off the pieces' shapes
