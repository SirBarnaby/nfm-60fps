# Race screens

## Purpose
The screens around a race, before it and after it: what they tell the player about the stage and the race just run.

## Requirements

### Requirement: The loading screen tells about the stage
The screen before a race, as the game loads the stage, SHALL show the stage's name, the player's best finish on it, a tip, and how far the loading is as a bar. It stays the game's own screen: the coach gives the tip in his speech bubble, on a stage without a hint of its own, and a stage with one keeps it. (Owner, 2026-12-02, picked "Loading card: stage name, best time, a tip, a progress bar".)

#### Scenario: Check: loading a stage
- **WHEN** a stage without a hint of its own is loaded, with a finish on it among the kept replays, and another stage with none
- **THEN** the screen shows its name, the coach's tip, the bar filling until it is full when loading is complete, and the best finish's time on the first stage and no time line on the second
