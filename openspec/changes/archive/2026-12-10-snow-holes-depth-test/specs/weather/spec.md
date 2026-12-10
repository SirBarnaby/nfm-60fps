# Spec Delta

## MODIFIED Requirements

### Requirement: Snow has depth, as in the first picture
Snow SHALL have real depth, like Forza Horizon 3, made as near 1:1 as the game can with the first picture of it the owner was shown (`nfm-lit/weather-1202/variants/snow-A-deep-bed.png` in the project files). It is a look only. (Owner, 2026-12-05: "The snow STILL has no depth. It is not like the first preview image. fix that, give the snow actual depth. See the first image you made. Try to make it 1:1, still.")

#### Scenario: Check: the game beside the picture
- **WHEN** a race in snow at its cap is drawn as the picture was, behind the cars on stage 1's first straight, at the picture's size, and set beside the picture
- **THEN** what the picture shows is there and looks as it does: the bed in wind-cut drifts lit from one side; each car in a trench between continuous berms of chunky white blocks over tall blue walls, with no gap between the blocks, down to a packed floor with deep tyre ruts; the road's snow meeting the bed with no seam; and the picture's colours, but for the sky, which is the stage's own ("Snow keeps each stage's own sky")

#### Scenario: Check: a car sits in the snow
- **WHEN** a car ploughs through snow at its cap and is drawn from behind and from the side
- **THEN** the berms beside and behind it are drawn over the lower part of its body and its wheels where they are in front of them, and nowhere over the car where the car is in front

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in snow
- **THEN** the snow reads as deep as in the picture, and the owner signs it off

## ADDED Requirements

### Requirement: Snow keeps each stage's own sky
Snow races SHALL keep each stage's own sky and light; the sky is the one difference from the first picture, by choice. (Owner, 2026-12-06: picked "Keep each stage's own sky": "Snow keeps the stage's sky and light, as now; the sky stays the one difference from the picture by choice.")

#### Scenario: Check: the sky in snow
- **WHEN** a stage is loaded in snow
- **THEN** its sky and light are the stage's own, paled as snow pales them, and not the first picture's sky

### Requirement: Snow is deep across the whole map
The snow SHALL have depth across the whole map, as in the first picture, not only near the cars: as far as the stage is drawn, the snow is a bed with height, never a flat colour or texture on the ground (flat counts as no depth). (Owner, 2026-12-06: "As in the original screenshot, snow must have depth across all the map, not just a texture on the ground (which means original depth = 0 depth). All map must hav edepth, like forza horizon 3.")

#### Scenario: Check: depth across the whole map
- **WHEN** a race in snow at its cap is drawn on a stage drawn far, and the snow's facets are measured out to where the stage is drawn
- **THEN** the bed's facets reach as far as the stage is drawn, rising and falling within the bed's depth and lit by their slopes all the way out, bigger far off as the picture's far snow is, with no gap between them

#### Scenario: Check: the horizon in the game
- **WHEN** a race in snow is drawn on stage 1 and on a stage that is drawn far, looking along the longest view each has
- **THEN** the snow out to the horizon reads as a deep bed of facets, not a flat ground
