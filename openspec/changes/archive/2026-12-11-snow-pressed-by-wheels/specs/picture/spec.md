## ADDED Requirements

### Requirement: Both renderers draw what is nearest, for every addition
Whatever is nearest SHALL be what is seen, in software as on the graphics card, for everything in a race and every addition from now on, decided by where things are, not by drawing order; a check SHALL fail any extra that leaves something farther drawn over something nearer, and any snow inside a car. (Owner, 2026-12-10: "make something so that the render order for all of your future additions would also be fixed [...] whatever is logical, not by some order".)

#### Scenario: Check: the software picture tests depth
- **WHEN** a race in snow is drawn in software with the depth test, and the same moment again with the game's order alone
- **THEN** with the depth test no snow is drawn over a car where the car is nearer, and a polygon queued last but lying behind another is hidden by it, as on the card

#### Scenario: Check: every extra in the order it is seen
- **WHEN** the depth check draws polygons queued in an order that puts the farther one last, as any extra may queue them (a surface, a mark, a polygon with no depth of its own, a line), and a race in snow is drawn with cars in their ruts
- **THEN** with the depth test the nearer one shows at every pixel they share, a mark hides nothing, and no snow is drawn inside a car

#### Scenario: Check: the golden frames
- **WHEN** the recorded races are verified with the golden frames
- **THEN** they are drawn in the game's order as when they were made, and stay the same
