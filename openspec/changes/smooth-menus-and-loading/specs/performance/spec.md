## ADDED Requirements

### Requirement: The car select's car moves at the display's rate, dropping in too
In the car select the car SHALL move at the display's rate while it drops in from the top of the picture after another car is picked, as it does while it turns on its turntable; not at 25 frames a second. (Owner, 2026-12-12: "on the car selection screen, it is 25 frames per second when the car drops down from the top of the view to the bottom, but when it starts spinning, then it is immediately again like unlimited FPS. So I think this could be fixed, could be streamlined.")

#### Scenario: Check: picking cars in the car select
- **WHEN** a hidden run stays in the car select with a 120 fps limit and picks the next car every second (`-Dnfm.autotest.carhold=8000 -Dnfm.autotest.carswitch=1000`)
- **THEN** the car select's frames come more than 100 a second, and the pictures taken while a car drops in (`carselect-dropping`) show it on its way down, whole

### Requirement: The game starts quickly, its loading bar filling smoothly
When the game is launched, its loading bar SHALL fill smoothly, with no jerks, and the game SHALL load its files as fast as it can. (Owner, 2026-12-12: "when we start the game, then the initial loading bar, for example, stutters a bit, and maybe we can speed up the resource loading.")

#### Scenario: Check: a launch on the owner's PC
- **WHEN** the game is launched on the owner's PC, through the graphics card (a hidden run, then the game's log is read)
- **THEN** the log's loading line shows the loading screen's frames with no gap over 50 ms after the first, and the splash after the loading starts sooner after launch than on the commit before
