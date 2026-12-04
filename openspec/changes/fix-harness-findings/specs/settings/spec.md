## ADDED Requirements

### Requirement: The chase view keeps the game's own stop after a crash
At the game's own chase settings, the chase view SHALL keep the game's own way of stopping its turn for a tick when the car slows right down after a crash; drawing does not ease it away. (Owner, 2026-12-04, picked "Keep the game's own chase camera" over easing that stop.)

#### Scenario: Check: the chase view after a crash
- **WHEN** a recorded race in which the player's car slows right down after a crash is played with the chase view at the game's own settings
- **THEN** the frames between the ticks hold the view's heading for that tick as the game does: the golden frames and the seam probe's camera motion are as before
