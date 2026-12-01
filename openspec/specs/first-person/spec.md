# First person

## Purpose
A first-person view done well, for a game with a lot of stunting.

## Requirements

### Requirement: Helmet-cam first-person view
The game SHALL have a first-person view from the driver's head, approach A, "Helmet cam": the head sits on springs, so braking throws it forward, acceleration back, corners to the side, and landings jolt it; it looks into the corner ahead; and the edges of the view darken under g-force. (Owner, 2026-11-23: extras brief "First person must be done well", then picked A of three approaches.)

#### Scenario: Check: hard braking
- **WHEN** the car brakes hard in first person
- **THEN** the view moves forward, and settles back with a little overshoot when the braking ends

### Requirement: G-forces are visible in first person
In first person, appropriate g-forces SHALL be visible, in the spirit of NFS: Shift 2. (Owner, 2026-11-23, extras brief.)

#### Scenario: Check: a lap in first person
- **WHEN** the owner drives a lap with hard braking, a fast corner, a jump and a landing in first person
- **THEN** each one moves the view the way the force pushes the driver, and the owner signs it off

### Requirement: The helmet cam shows a car interior
In the helmet cam the bottom half of the screen SHALL NOT be one polygon, and it SHALL NOT clip. The view SHALL emulate a vehicle interior: a very basic mesh that can apply to most vehicle types suffices, and it can be drawn on the client side only. (Owner, 2026-11-26.)

#### Scenario: Check: a lap in the helmet cam
- **WHEN** the owner drives a lap in the helmet cam in several cars
- **THEN** an interior is seen around the view (not one flat polygon), nothing clips through it, and the owner signs it off

### Requirement: The first-person view is playable
The first-person camera SHALL be tuned for playability: the road ahead well in view over the dashboard, the HUD never drawn over the car's pillars or roof, and the head's look into corners calm. (Owner, 2026-12-01: the first-person camera "needs major playability tweaks".)

#### Scenario: Check: a lap in first person
- **WHEN** the owner drives a lap in first person in several cars
- **THEN** the road and the bonnet take a good share of the view, the lap, position and rank list are on clear sky, and the owner signs it off
