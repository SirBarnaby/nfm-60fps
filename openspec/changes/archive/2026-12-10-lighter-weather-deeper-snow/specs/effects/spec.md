## ADDED Requirements

### Requirement: A skidmark keeps up with its tyre
A sliding wheel's skidmark SHALL run right up to its tyre in every frame, not catch up once a tick. (Owner, 2026-12-10: "skidmarks from behind car dont appear dynamically, they appear slower than the game.")

#### Scenario: Check: the live end of a mark
- **WHEN** a car power slides and a frame is drawn between ticks
- **THEN** each sliding wheel's mark has a piece from its newest piece's end that moves on with the wheel
