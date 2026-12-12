## ADDED Requirements

### Requirement: Raindrops on a car stay on it and behind its nearer parts
The rain splashing on a car SHALL stay on the car in every frame, turning and moving with it, and SHALL be hidden by the parts of the car in front of it, as the car's own parts are. (Owner, 2026-12-12: "raindrops on the car seem to be stuttery, and they have a bad render order.")

#### Scenario: Check: on the car between ticks
- **WHEN** a race in the rain is probed at 8 moments through each of 40 ticks, without run-ahead and with it
- **THEN** no crown on a car moves off its place on the car between the ticks (each is drawn in the car's own frame), and none jumps more than 1 pixel at a tick

#### Scenario: Check: behind the car's nearer parts
- **WHEN** a car with crowns on its bonnet and boot is drawn from behind and from ahead
- **THEN** each crown is drawn among the car's own polygons right after the face it lies on, so a nearer part of the car (its roof, its cabin) is drawn over it, in software with the game's order alone too
