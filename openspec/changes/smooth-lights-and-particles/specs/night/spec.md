## ADDED Requirements

### Requirement: Car lights move with their car in every frame
A car's headlights and tail lights, and the light they make, SHALL stay on the car in every frame between the race's ticks, turning with it, never lagging behind it or catching up once a tick. (Owner, 2026-12-12: "car headlights and taillights also seem to like lag behind, like the viewport, like they are stuttery a little bit. So we are still having temporal issues.")

#### Scenario: Check: no seam at a tick
- **WHEN** a night race in the rain is probed at 8 moments through each of 40 ticks (`-Dnfm.motiontest.seams`), without run-ahead and with it
- **THEN** no light's polygon whose shape the tick leaves as it was jumps more than 2 pixels from where the last tick left it while the car under it does not jump, and with run-ahead none jumps more than the car itself does where run-ahead's guess missed

#### Scenario: Check: the lights turn with the car
- **WHEN** a car turns between two ticks with its lamps lit
- **THEN** its patches of light, glow, glare and beams are drawn in the car's own frame, so at every moment between the ticks they lie where the car's lamps point
