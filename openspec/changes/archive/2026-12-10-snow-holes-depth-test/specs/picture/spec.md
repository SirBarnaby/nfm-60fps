# Spec Delta

## ADDED Requirements

### Requirement: Snow holes, then a depth test
The draw-order bugs left SHALL be fixed in two steps: first the snow's trenches become real holes in the snow, then the graphics card tests depth, so that far things never cover near ones. Before/after pictures of the depth test come first. (Owner, 2026-12-06: picked "Snow holes, then a depth test": "Trenches become real holes in the snow, then the card tests depth so far things never cover near ones; before/after first.")

#### Scenario: Check: the snow's holes
- **WHEN** the harness's draw-order check runs over the probed scenes in snow
- **THEN** no trench or wheel cut near the camera is drawn over the snow's bed under it: the bed has a hole there, and no pixel of the stage shows through a seam in the trench

#### Scenario: Check: before and after the depth test
- **WHEN** the same moments of recorded races are drawn by the graphics card with the depth test and without it
- **THEN** the two are shown to the owner side by side, and in the pictures with the depth test nothing far is drawn over a thing in front of it
