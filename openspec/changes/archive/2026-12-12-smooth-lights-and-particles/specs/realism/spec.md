## ADDED Requirements

### Requirement: Lights take more to break
A car's headlights and tail lights SHALL take more to break than on 2026-12-12: one hard hit on an end no longer breaks its lamps; a second hard hit there, or one heavy hit, does. (Owner, 2026-12-12: "the headlights and taillights of a car should brake a little bit harder. Right now they brake quite easily.")

#### Scenario: Check: one hard hit, then another
- **WHEN** a car takes one hard hit on its front, then a second one there, and another car one heavy hit on its rear
- **THEN** after the first hard hit its headlights still light, after the second they are dark, and the other car's tail lights are dark after its one heavy hit

## MODIFIED Requirements

### Requirement: Lights work and break
Brake lights SHALL light up when a car brakes, and its lights SHALL break after front or rear hits. (Owner, 2026-11-23: brainstorm kept with "Keep those in also".)

#### Scenario: Check: braking and a rear hit
- **WHEN** a car brakes, and later takes a heavy rear hit (or two hard ones, owner, 2026-12-12)
- **THEN** its brake lights light up while it brakes, and after the hit its rear lights stay dark
