# Race screens

## Purpose
The screens around a race, before it and after it: what they tell the player about the stage and the race just run.

## Requirements

### Requirement: The loading screen tells about the stage
The screen before a race, as the game loads the stage, SHALL show the stage's name, the player's best finish on it, a tip, and how far the loading is as a bar. It stays the game's own screen: the coach gives the tip in his speech bubble, on a stage without a hint of its own, and a stage with one keeps it. (Owner, 2026-12-02, picked "Loading card: stage name, best time, a tip, a progress bar".)

#### Scenario: Check: loading a stage
- **WHEN** a stage without a hint of its own is loaded, with a finish on it among the kept replays, and another stage with none
- **THEN** the screen shows its name, the coach's tip, the bar filling until it is full when loading is complete, and the best finish's time on the first stage and no time line on the second

### Requirement: The results show how the race went
The results screen after a race SHALL sum up the player's race beside the game's own results: the time, against the best finish on the stage, each lap's time on a stage of more than one lap, the top speed, the time in the air and the longest jump, the stunts and the best of them, and the damage taken; and it SHALL let the player keep the race's replay for good, past the tidying that deletes old races. It reads the race and never changes it, and a split-screen race, which is not kept, is not summed up. (Owner, 2026-12-02, picked "Results breakdown: splits, top speed, airtime, stunts, damage, 'save highlight'".)

#### Scenario: Check: the results of a race
- **WHEN** a race of three laps is run with jumps, stunts, damage and a repair, and the player keeps it from the results
- **THEN** the breakdown gives its time as its replay counts it, each lap's time, the top speed, the airtime and the longest jump, the stunts that earned power and the best, and the damage with the repair; and the kept race stays when tidying deletes the races round it
