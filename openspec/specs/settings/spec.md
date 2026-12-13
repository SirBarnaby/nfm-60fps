# Settings

## Purpose
Where settings live: in the game, like a normal game, with the developer console kept for testing.

## Requirements

### Requirement: Settings live in the game
Every setting a player needs SHALL be on the in-game settings screen, like in a normal game. (Owner, 2026-11-21, R1 Q20.)

#### Scenario: Check: a new setting
- **WHEN** a change adds a player-facing setting
- **THEN** it can be changed on the in-game settings screen, and the change is kept after a restart

### Requirement: The developer console stays
The hidden developer console SHALL be kept beside the settings screen, for testing. (Owner, 2026-11-21, R2 A11, read as "keep both".)

#### Scenario: Check: console opens
- **WHEN** the developer opens the console in the game
- **THEN** its commands still work

### Requirement: Description pictures come later
Settings SHALL NOT need description pictures for now; pictures may be added later. (Owner, 2026-11-21, R1 Q21.)

#### Scenario: Check: a new setting without a picture
- **WHEN** a change adds a setting
- **THEN** it works and is complete without a description picture

### Requirement: Gameplay switches cannot be changed during a race
Toggles that are not meant to be changed during live gameplay SHALL NOT be changeable during it, since they add needless complexity: all gameplay-changing things, such as the Extras tab. (Owner, 2026-11-26.)

#### Scenario: Check: settings opened in a race
- **WHEN** the player opens the settings during a race
- **THEN** the gameplay-changing switches cannot be changed there, and can from the menus

### Requirement: A cheat code unlocks everything
A cheat code SHALL unlock everything. (Owner, 2026-11-26.)

#### Scenario: Check: entering the code
- **WHEN** the player enters the cheat code
- **THEN** every car and every stage is unlocked

### Requirement: Changing a setting never freezes the game
Changing a setting SHALL NOT freeze the game: settings are saved when changing them is over, not on each change. (Owner, 2026-12-01.)

#### Scenario: Check: changing settings quickly
- **WHEN** several settings are changed one after another
- **THEN** no frame waits on saving, and the settings are saved once after the last change

### Requirement: Extras keep running after a setting is changed
The extras and custom mods SHALL keep working when a setting is changed. (Owner, 2026-12-01: "all custom mods stop as soon as a setting is changed".)

#### Scenario: Check: settings from the pause menu
- **WHEN** the settings are opened from a paused race and closed again
- **THEN** every extra that was on is still running

### Requirement: Extras presets
The Extras settings SHALL offer presets that set every extra at once: Classic (no extra on), LIT (every extra that changes the look or the sound, the races as they always were) and Everything (every extra). Changing any extra afterwards shows Custom. The weather and an extra's details keep their own choice. (Owner, 2026-12-02, picked "Extras presets (Classic / LIT / Everything)".)

#### Scenario: Check: choosing a preset
- **WHEN** LIT, then Everything, then one extra, then Classic is chosen
- **THEN** LIT has the look and sound extras on and the race ones off, Everything has all on, the one change shows Custom, Classic has none on, and the weather and the skidmarks' detail are as they were

### Requirement: The chase camera is the player's to set
The settings SHALL let the player set the chase view: its field of view, how far behind and how high above the car it follows, and how smoothly it follows (off, the game's own, to heavy); looking back stays on its keys. It is drawing only: the race keeps the game's own camera, so at the game's own settings nothing is drawn differently, and races and replays play as before in every setting. (Owner, 2026-12-02, picked "Camera settings: FOV, chase distance and height, smoothing, a look-back key".)

#### Scenario: Check: setting the chase camera
- **WHEN** the chase camera is set farther, higher, wider and smoother, and back to the game's own
- **THEN** each frame is drawn from as far behind and as high as set with the car where the game shows it, as wide as set, the heading and height eased by the smoothing; at the game's own settings the camera is not moved

### Requirement: The chase view keeps the game's own stop after a crash
At the game's own chase settings, the chase view SHALL keep the game's own way of stopping its turn for a tick when the car slows right down after a crash; drawing does not ease it away. (Owner, 2026-12-04, picked "Keep the game's own chase camera" over easing that stop.)

#### Scenario: Check: the chase view after a crash
- **WHEN** a recorded race in which the player's car slows right down after a crash is played with the chase view at the game's own settings
- **THEN** the frames between the ticks hold the view's heading for that tick as the game does: the golden frames and the seam probe's camera motion are as before

### Requirement: Snow deformation quality
The settings SHALL offer a snow deformation quality, as Forza Horizon 3 does: Low, Medium, High and Ultra, from coarse marks kept near the cars to fine marks kept far out; the higher, the finer the snow the cars press and the farther the marks are kept and drawn. It changes the look only. (Owner, 2026-12-12: "we could have a deformation quality option in the settings menu. For the snow, I mean, for example, the way it is in Forza Horizon 3, that there is a snow deformation quality selection.")

#### Scenario: Check: each quality
- **WHEN** the same car presses the same ruts at Low, Medium, High and Ultra
- **THEN** each step up presses the snow in finer cells and keeps and draws them farther out; the setting is in the in-game settings, the developer console and as `-Dnfm.snowdeform`, it is kept for the next start, and hidden test runs use High
