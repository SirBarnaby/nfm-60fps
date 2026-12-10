## ADDED Requirements

### Requirement: Debris in the air turns smoothly
A piece of debris flying through the air SHALL be shown turning smoothly in every frame, not a step a tick. (Owner, 2026-12-10: "Debris was also stuttery.")

#### Scenario: Check: pieces in the air
- **WHEN** pieces fly after a blast and a frame is drawn
- **THEN** each flying piece is drawn turning on between ticks by its spin
