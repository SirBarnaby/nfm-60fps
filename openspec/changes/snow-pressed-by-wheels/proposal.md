# Proposal

## Why

MODIFIED: four snow requirements change because the owner's new words replace them ("a channel as wide as its body", "a trench between continuous berms of chunky white blocks", "the car cuts a trench into it down to its floor", "The trench ... a berm"). The owner asked for it in this prompt, so it goes ahead with the rest.

The owner, 2026-12-10, on the picture `nfm-lit/round-1210d/snow-deeper-trenches.png`: "You seem to fail in understanding what I want with the actual snow. [...] It seems to me still that the snow is not very deep. [...] What I want also is a bit of a dynamic height on snow across the map. So if wind carries snow, then it can be a little bit mimicking the waves, the pattern that is on the ground. Some obstacles don't have like a good snow cover on them, for example, some ramps, and also some maps have a sort of a background and terrain color which does not coincide well with rain or like snow, makes it look weird. So fix that also. And for the last time, make something so that the render order for all of your future additions would also be fixed. [...] the trenches of snow left behind from the wheels looks as if it's rendering above the cars. It should never do that. What should render on top should be whatever is logical [...] the bottom of the car has a different height. The only thing that leaves like snow marks might be the wheels or it might not, depends how you land, depends on the suspension [...] If you drift in snow, then it can leave like a little hill, but it should look realistic. Give it to the other AI and ask if it looks realistic. [...] snow trenches left by the car driving, they are very choppy [...] So it needs to become 100% more dynamic. Think of a different system and propose a different system and how it would look like, and generate a couple of pictures with AI [...] Generate 3 pictures and then pick one yourself and just go."

What was found: in the picture the berms of the body-wide channel stood where the car's body is (the channel was narrower than the body, its berms under the body's sides), and the cloud's software renderer drew in the game's order, so a berm queued after a car was painted over it. The card had a depth test; software had none. The trench was cut in pieces 30 to 160 units long with block berms: the "choppy" look.

## Three systems, one picked

Three concept pictures (made with code in the cloud: this environment has no image model), in the project files `nfm-lit/round-1210e/concepts/`:

- **A. Smoothed body channel**: one channel as wide as the car at its floor's height, rounded walls and berms. Still the body marking the snow everywhere: not what the owner describes.
- **B. Deformable snow**: the snow's top is one surface the cars press: a rut per wheel down to where the tyre stands, deeper and wider with the wheel's load (landing, the outside of a corner, braking) and none from a wheel in the air; the body presses only where its underside is lower than the snow, to its own height; the pressed snow heaps up softly beside the ruts, more to the outside of a slide; wind waves across the whole bed. **Picked**: it is how real snow behaves, and it has no pieces, so nothing is choppy.
- **C. Packed tracks**: shallow pressed tracks on a level bed, no berms. Reads as a few centimetres of snow: not deep.

## What Changes

- **Both renderers draw what is nearest.** Software gets the card's depth test (the nearest surface at each pixel, then the game's order where nothing nearer hides it), so every future addition with corners in the world is drawn in the order it is seen, in the cloud's pictures as on the card. A check fails any extra that leaves something farther drawn over something nearer, and the snow may never stand inside a car.
- **Deformable snow (B).** A pressed-snow surface replaces the trench, the channels, the imprints and the banks about the wheels: tiles of a fine height grid cut out of the faceted bed where cars have been, pressed by each wheel and by any part of a car lower than the snow, with soft heaps beside the ruts and a mound outside a slide; snowfall fills it in again.
- **Wind waves.** The bed's drifts read as waves: sharper crests, a steep lee in shade, ripples across the wind near the eye, swelling and dying along their length.
- **Snow on ramps and obstacles.** Snow lies on every upward face of the stage by its slope, ramps included, not only on level ones.
- **Background and ground matched to the weather.** In snow the far hills and the stage's pieces' sides take a cold, snowy cast; in rain they are darker and greyer, as the sky and ground already are.
- **The other AI looks.** Codex is shown the pictures and asked whether the snow looks realistic; its answer is in the report.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `weather`: ADDED "Wheels press the snow, the body only where it is lower", "Ruts and heaps in the snow are smooth", "The wind shapes the snow in waves across the map", "Snow lies on ramps and obstacles", "The stage's far land and pieces suit the weather", "The other AI judges the snow"; MODIFIED "Snow lies about forty centimetres deep at most, and cars plough through it", "Snow has depth, as in the first picture", "Snow lies in the world, about forty centimetres deep", "Trails in the snow keep up with the car, and the berms it drives through lie flat".
- `picture`: ADDED "Both renderers draw what is nearest, for every addition".

Existing specs touched: weather, picture, done-and-testing (the check), performance (nothing new drawn far).

## Impact

New `SnowPress` (pressed snow) and `SoftDepth` (software depth test); `SnowField` (holes for pressed tiles, waves), `Snow` (trench, channels and their pieces removed; stamps instead), `SnowBed` (imprints and banks about the wheels removed), `WeatherFeature`, `WeatherCheck`; `Plane` and `Medium` (cover by slope, far hills and pieces in the weather); `GameSparker` (software frames through the kept scene with the depth test). Looks only: the recorded races do not change; the hidden verify runs keep the game's order so the golden frames stay the same.
