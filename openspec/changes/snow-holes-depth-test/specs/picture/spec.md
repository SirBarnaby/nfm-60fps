# Spec Delta

## MODIFIED Requirements

### Requirement: Nothing is drawn over what is in front of it
Nothing in a race SHALL be drawn over something that is in front of it: no car part, car, piece of the stage or effect shows through what is nearer the camera. The wrong-order bugs SHALL be found with the test harness and fixed. (Owner, 2026-12-05: "Some items still render before others. Use the new testing harness to find these wrong-render-order bugs.")

The rest SHALL be fixed in two steps: first the snow's trenches become real holes in the snow, then the graphics card tests depth, so that far things never cover near ones. Before/after pictures of the depth test come first. (Owner, 2026-12-06: picked "Snow holes, then a depth test": "Trenches become real holes in the snow, then the card tests depth so far things never cover near ones; before/after first.")

#### Scenario: Check: the harness's draw-order check
- **WHEN** the harness's draw-order check runs over the recorded races, with the looks and the weather on, and works out for every pixel which polygon is nearest the camera
- **THEN** it lists every place where the game drew a polygon over a nearer one, by what drew the two (a car's body or wheels, the stage, an effect), and no such place is left where one thing lies wholly in front of the other, except where two polygons cross each other or touch (each partly in front)

#### Scenario: Check: before and after the depth test
- **WHEN** the same moments of recorded races are drawn by the graphics card with the depth test and without it
- **THEN** the two are shown to the owner side by side, and in the pictures with the depth test nothing far is drawn over a thing in front of it
