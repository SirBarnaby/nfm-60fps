## MODIFIED Requirements

### Requirement: Explosions leave big craters
Explosions SHALL deform the ground, leaving craters about four times larger than before. (Owner, 2026-12-01; wider and bigger still, Owner, 2026-12-10.)

#### Scenario: Check: a dynamite stick and a bomb
- **WHEN** a dynamite stick explodes on the ground, and a bomb bangs under a car
- **THEN** each leaves a crater, the stick's scorch reaching about 400 units out (it was 200), farther round a crater dug in the race

### Requirement: Craters are real bowls the cars drive in
A crater SHALL be a real bowl the cars drive in: dynamite on flat ground digs one wide and shallow, about 60 deep and 860 across in a low lip (a bomb's half that, a wreck's three quarters). A slow car dips in and climbs out; a fast one is thrown up off its far side. It is drawn where the wheels find it, is part of the race, and the computer drivers steer round it. None on raised roads, ramps or roofs; smaller beside a wall. (Owner, 2026-12-02; "wider and bigger, but not as deep", 2026-12-10.)

#### Scenario: Check: the bowl and the wheels
- **WHEN** a dynamite stick blows up on the flat ground
- **THEN** the ground the wheels find is 45 to 75 lower at the crater's middle, level along its mouth (260 to 660 out, by the direction), higher on its crest and level again past its lip, and every corner drawn of the bowl and the lip lies on that ground, the wheels on the same flat facets as are drawn

#### Scenario: Check: where a crater is dug
- **WHEN** an explosion goes off on a raised road, in a race recorded before 2026-12-02, 400 from a wall and 150 from one
- **THEN** no crater on the raised road or in the old race, a smaller one 400 from the wall with its whole lip clear of the wall, and none 150 from it

#### Scenario: Check: part of the race
- **WHEN** the race is saved, a crater dug and the race restored
- **THEN** the crater is gone again, and the recorded races without powerups play exactly as before

#### Scenario: Check: the computer drivers
- **WHEN** a crater lies in a computer driver's way, beside it or behind it
- **THEN** it steers to pass wide of the crater's lip ahead, and holds its way for one beside or behind it

#### Scenario: Check: driving in (hidden runs, `cloud/crater-drive.sh`)
- **WHEN** a car coasts slowly into a crater, and another drives into one flat out
- **THEN** the slow car sinks at least 35 into the bowl and climbs out, and the fast one leaves the ground off its far side, at least 20 up

## ADDED Requirements

### Requirement: Craters are wide, shallow and irregular
An explosion's crater SHALL be wider and bigger than before but not as deep, and a bit chunkier, like Red Faction's: a bit randomized in shape, not a circle. (Owner, 2026-12-10: "Explosion craters should be wider and bigger, but not as deep, and a bit chunkier like Red Faction. A bit randomized in shape, if you will. Not circles.")

#### Scenario: Check: twenty craters measured
- **WHEN** twenty dynamite sticks blow up in different places on the flat ground
- **THEN** their mouths are 840 across or more on average (it was 560), none is more than 75 deep (it was 100), each is at least 1.15 times as long one way as across, no two have the same outline, and none stays within 10% of a circle all the way round

#### Scenario: Check: chunks
- **WHEN** a crater is drawn
- **THEN** its outline has at most 16 straight edges (it had 22), its bowl is drawn in flat facets whose neighbours differ in depth, and rubble blocks bigger than before lie on its lip and its ledges

#### Scenario: Check: earlier recordings
- **WHEN** a race recorded before this change (recording format 11 or older) with a crater in it is played back
- **THEN** its crater has the shape it was recorded with, and the race plays back as it was recorded

#### Scenario: Check: the owner looks
- **WHEN** the owner blows up a few sticks and drives through the craters
- **THEN** they read as wide, shallow, chunky holes, each its own shape, and the owner signs it off

### Requirement: Nothing of a crater shows through the ground
A crater SHALL be drawn as a hole is seen: only what the eye can see through its mouth, with nothing of its inside showing through the ground around it, by the graphics card as by the software renderer. (Owner, 2026-12-10: "If you look closely, you can see inside of crater rendering from user perspective. So, rendering is not ideal.")

#### Scenario: Check: from low and from high
- **WHEN** a crater is drawn from eight directions round it, from a low eye (150 above the ground, 1,500 away), a middling one and from above
- **THEN** every drawn part of it that lies below the ground is seen through its mouth (inside the mouth's outline as the eye sees it, within 2 units), no face turned away from the eye is drawn, and the near lip is drawn after the inside it stands before

#### Scenario: Check: the card (the draw-order probe in the cloud, depth shots on the PC)
- **WHEN** a stick blows up on a road and a car drives into the crater
- **THEN** the card's depth test hides under 2% of the bowl's pixels behind the road (it hid the whole bowl), and none of the car's wheels

#### Scenario: Check: a blast where no bowl is dug
- **WHEN** a stick blows up on a raised road
- **THEN** a scorched mark and rubble lie on the road, and nothing is drawn below its surface

#### Scenario: Check: the owner looks
- **WHEN** the owner looks closely at craters on the road and on the open ground, from the chase camera and from the helmet
- **THEN** no inside shows through the ground, and the owner signs it off
