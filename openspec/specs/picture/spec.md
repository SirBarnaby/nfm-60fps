# Picture

## Purpose
How the picture fits any screen: no black bars, everything sharp and in shape at every size, as in a very modern game.

## Requirements

### Requirement: No black bars
The game SHALL never show black bars, at any window or screen shape: everything scales to fill, as in modern games. (Owner, 2026-11-21, R1 Q10.)

#### Scenario: Check: screenshots at many shapes
- **WHEN** autotest screenshots are taken at 1920x1080, 2560x1080, 3840x1080 (32:9), 1920x1200 and 1720x720
- **THEN** none shows a black bar or an unfilled area, in a race or in a menu

### Requirement: Everything stays sharp and in shape at any size
At any screen size and shape, nothing SHALL get blurry or be pulled out of shape. The menus and the HUD SHALL be scaled only in whole steps (1x, 2x, 4x) so their pixels stay crisp, and the race SHALL be drawn at the screen's full resolution. (Owner, 2026-11-21, R1 Q11, R2 A9.)

#### Scenario: Check: sharp at 4K
- **WHEN** an autotest screenshot is taken at 3840x2160
- **THEN** the menus and HUD are drawn at a whole-number scale with crisp pixels, and the race fills the screen at 3840x2160

#### Scenario: Check: nothing skewed
- **WHEN** autotest screenshots are taken at 16:9, 21:9 and 32:9, in a race and in split screen
- **THEN** the 3D view is not skewed or stretched: round wheels stay round and the horizon is level

### Requirement: Screen size changes behave logically
Changing the window size, the shape or going fullscreen SHALL keep the game the same, only scaled correctly, like a very modern game. (Owner, 2026-11-21, R1 Q11.)

#### Scenario: Check: live fullscreen switch
- **WHEN** `test\live.ps1` switches fullscreen off and on again
- **THEN** the game keeps running with no flag, and the screenshots after the switch fill the screen

### Requirement: Nothing is drawn over what is in front of it
Nothing in a race SHALL be drawn over something that is in front of it: no car part, car, piece of the stage or effect shows through what is nearer the camera. The wrong-order bugs SHALL be found with the test harness and fixed. (Owner, 2026-12-05: "Some items still render before others. Use the new testing harness to find these wrong-render-order bugs.")

#### Scenario: Check: the harness's draw-order check
- **WHEN** the harness's draw-order check runs over the recorded races, with the looks and the weather on, and works out for every pixel which polygon is nearest the camera
- **THEN** it lists every place where the game drew a polygon over a nearer one, by what drew the two (a car's body or wheels, the stage, an effect), and no such place is left where one thing lies wholly in front of the other, except where two polygons cross each other or touch (each partly in front)

### Requirement: Snow holes, then a depth test
The draw-order bugs left SHALL be fixed in two steps: first the snow's trenches become real holes in the snow, then the graphics card tests depth, so that far things never cover near ones. Before/after pictures of the depth test come first. (Owner, 2026-12-06: picked "Snow holes, then a depth test": "Trenches become real holes in the snow, then the card tests depth so far things never cover near ones; before/after first.")

#### Scenario: Check: the snow's holes
- **WHEN** the harness's draw-order check runs over the probed scenes in snow
- **THEN** no trench or wheel cut near the camera is drawn over the snow's bed under it: the bed has a hole there, and no pixel of the stage shows through a seam in the trench

#### Scenario: Check: before and after the depth test
- **WHEN** the same moments of recorded races are drawn by the graphics card with the depth test and without it
- **THEN** the two are shown to the owner side by side, and in the pictures with the depth test nothing far is drawn over a thing in front of it
