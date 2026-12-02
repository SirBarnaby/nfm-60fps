# Controls

## Purpose
How players drive the game: keyboard and controllers, every control rebindable, with as little input lag as possible.

## Requirements

### Requirement: Keyboard and controllers
The game SHALL be playable with a keyboard and with game controllers. A steering wheel is not needed for 1.0 and may come later. (Owner, 2026-11-21, R1 Q17, R2 A7.)

#### Scenario: Check: a controller drives a race
- **WHEN** a controller is connected and the player starts a race
- **THEN** the controller steers, accelerates and brakes the car, as the keyboard does

### Requirement: A game controller's stick steers as finely as the player sets it
A game controller's left stick SHALL steer in a race as the player sets it in the Controls settings: Classic, the whole lock once past the dead zone as the game always had it (the default); or Linear or Progressive, by how far it is pushed, with a sensitivity; and with a dead zone the player sets. The race still sees only the game's keys, so races recorded with a pad replay as before. While a pad was used last, the screens SHALL name its buttons where they name keys, as printed on that pad (A, Cross or B for Enter). (Owner, 2026-12-02, picked "Pad steering: sensitivity, dead zone and curve, plus button glyphs".)

#### Scenario: Check: steering with the stick
- **WHEN** the stick is pushed part way in a race with Linear or Progressive steering, and the screens are drawn after a pad and after the keyboard was used
- **THEN** the steering key is held for that share of the race ticks, spread evenly (Classic holds it whole past the dead zone), and the screens name the pad's buttons, then the keys again

### Requirement: Every control can be rebound
The player SHALL be able to rebind the controls in the game, for one player and for every split-screen player. (Owner, 2026-11-21, R1 Q17.)

#### Scenario: Check: rebind a key
- **WHEN** the player rebinds accelerate to another key in the settings and restarts the game
- **THEN** the new key accelerates the car and the choice is kept

### Requirement: Escape goes back
In the menus Escape SHALL go back a screen, never forwards. The menus SHALL be friendly to use. (Owner, 2026-12-01.)

#### Scenario: Check: Escape in the menus
- **WHEN** Escape is pressed in the car select, the stage select, the instructions and the credits
- **THEN** each goes back to the screen before it

### Requirement: Credits are near the end of the menu
Credits SHALL be almost last in the main menu. (Owner, 2026-12-01.)

#### Scenario: Check: the main menu
- **WHEN** the main menu is shown
- **THEN** Credits is the second last entry
