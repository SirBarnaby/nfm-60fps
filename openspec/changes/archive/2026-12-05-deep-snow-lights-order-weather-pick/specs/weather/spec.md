## MODIFIED Requirements

### Requirement: Lights that are off light no rain or snow
Rain and snow SHALL be lit only by lights that are on: by day the headlights light no rain or snow, and the tail lights only while the car brakes. (Owner, 2026-12-04: "only when we have our headlights active. Same for taillights.") By day what a braking car's tail lights light SHALL be faint, far fainter than at night. (Owner, 2026-12-05: "The snow/rain highlights with the car lights: its too pronounced during daytime stages. Should be more faint.")

#### Scenario: Check: rain and snow in the lights by day
- **WHEN** a car stands in the rain and in the snow on a day stage, seen from ahead and from behind, rolling and then braking
- **THEN** no drop or flake is lit while it rolls, and while it brakes only those by its tail lights are

#### Scenario: Check: faint by day
- **WHEN** a car brakes in the rain and in the snow, once on a day stage and once on a night stage, seen from behind
- **THEN** by day at most a third as many drops or flakes are lit by its tail lights as at night, each lit at most half as brightly

## ADDED Requirements

### Requirement: A headlight's beam reaches far and fades out smoothly
At night a headlight's beam SHALL light the rain and snow further out than before and fade out smoothly towards its end and its edges, as light does, with no edge where the lit streaks stop. (Owner, 2026-12-05: "for nighttime though, the cone seems too small, and too harsh at the ends. It should be more natural. Further out, and smoother at the ends.")

#### Scenario: Check: a longer beam that fades out smoothly
- **WHEN** a car stands in the rain and in the snow on a night stage, and the drops its headlights light are counted and their brightness measured in slices along the beam and across it
- **THEN** lit drops are seen at least twice as far ahead as before (beyond 2,000 units), and from the beam's brightest part to its end and to its edges both how many are lit and how brightly fall off step by step, no slice dropping to less than half of the one before it

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a night race in the rain and one in the snow
- **THEN** the beams reach far and fade out naturally, and the owner signs it off

### Requirement: Snow has depth, as in the first picture
Snow SHALL have real depth, like Forza Horizon 3, made as near 1:1 as the game can with the first picture of it the owner was shown (`nfm-lit/weather-1202/variants/snow-A-deep-bed.png` in the project files). It is a look only. (Owner, 2026-12-05: "The snow STILL has no depth. It is not like the first preview image. fix that, give the snow actual depth. See the first image you made. Try to make it 1:1, still.")

#### Scenario: Check: the game beside the picture
- **WHEN** a race in snow at its cap is drawn as the picture was, behind the cars on stage 1's first straight, at the picture's size, and set beside the picture
- **THEN** what the picture shows is there and looks as it does: the bed in wind-cut drifts lit from one side; each car in a trench between continuous berms of chunky white blocks over tall blue walls, with no gap between the blocks, down to a packed floor with deep tyre ruts; the road's snow meeting the bed with no seam; and the picture's colours

#### Scenario: Check: a car sits in the snow
- **WHEN** a car ploughs through snow at its cap and is drawn from behind and from the side
- **THEN** the berms beside and behind it are drawn over the lower part of its body and its wheels where they are in front of them, and nowhere over the car where the car is in front

#### Scenario: Check: the owner looks
- **WHEN** the owner drives a race in snow
- **THEN** the snow reads as deep as in the picture, and the owner signs it off

### Requirement: The weather is picked in the stage select
On the stage select the player SHALL pick the weather as well as the stage: left and right pick the stage, up and down the weather (Dry, Rain, Rain and fog, Snow), shown on the screen, and the race is run in the weather picked. It is the game's Weather setting, kept for the next time. (Owner, 2026-12-05: "weather selection should be there during the stage selection. Left-right selects track, up-down should select weather then.")

#### Scenario: Check: picking the weather
- **WHEN** on the stage select the player presses up and down, on the keyboard, a controller's pad and by clicking the arrows, then left and right, then starts the race
- **THEN** each press of up or down shows the next or the one before of Dry, Rain, Rain and fog and Snow, left and right change only the stage, the race is run in the weather shown, and the Weather setting holds it after the game is started again
