# Proposal

## Why

The owner, 2026-12-12, after a test run: "on the car selection screen, it is 25 frames per second when the car drops down from the top of the view to the bottom, but when it starts spinning, then it is immediately again like unlimited FPS. So I think this could be fixed, could be streamlined. And along with that, we could perhaps streamline and enhance a little bit of the UI, do some fixes and some cleanup. Because when we start the game, then the initial loading bar, for example, stutters a bit, and maybe we can speed up the resource loading."

What was found, from the owner's own log of that run (`Desktop\nfm-lit-latest\logs\nfm.lit.RunApp-2026-12-12.log`) and the code:

- **The car's drop.** The car select draws frames between its 25-a-second ticks only while the car stands on its turntable. While a new car drops in (10 ticks, 400 ms) and on the tick that swaps the cars, no frame comes between ticks: the log's car select line, "84 a second, half within 7.5 ms, 99% within 48.7 ms", is the turning at the display's rate and the drops at 25.
- **The loading bar.** A thread of its own drew the loading screen every 20 ms and asked Windows to paint it (`repaint()`), which puts a frame up when it gets round to it, perhaps half drawn, and drops the rest; the processor was busy loading on three threads. The images were read one at a time, each waited for in turn (74 images, 0.9 s: the longest part of the loading). Once loaded, the bar stood full while the graphics card started (915 ms in the log) on the first frame after the loading.

## What Changes

- **The car select at the display's rate throughout.** The frames between ticks move the car from where this tick drew it to where the next tick will: turned on its turntable, and dropping in from the top. The tick that swaps the cars, and the one the screen comes in on, keep their own picture until the next tick, as at 25. The ticks themselves and every picture they draw are as before.
- **The loading screen through the card, smooth.** The game thread draws the loading screen and puts it on screen as it does every other frame, up to 120 a second, through the graphics card, which starts with the first frame while the models, images and sounds load side by side on threads of their own. The bar eases towards what has loaded by the time gone, as it did, so it fills smoothly at any rate. The game no longer waits for the card after loading.
- **Faster loading.** The images are all handed to the image decoders before any is waited for, so they decode side by side; those made from others (the pressed buttons, the darker stage backdrops) are made once all are in.
- **Fixes and cleanup.** A line the car select printed every tick of a drop is gone, as are the car select's commented-out gate code and its fields, and a never-called loader of an image from a website.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `performance`: ADDED "The car select's car moves at the display's rate, dropping in too" and "The game starts quickly, its loading bar filling smoothly".

Existing specs touched: performance (the two added requirements; "The car select runs at the display's rate" and "No stuttering, ever" are kept as they are), race-screens (the pre-race loading screen is not changed), code-health (the cleanup pass), done-and-testing (the checks).

## Impact

`SelectFrames` (frames between ticks for any move of the car), `GameUi` (car select camera shared, loading split into start / done / finish, the loading screen drawn by the time gone, images decoded side by side), `ContO.reach` (the box an object is drawn within), `GameSparker` (the presenter starts before loading, the loading screen's frames, `-Dnfm.autotest.carswitch`). Menus only: no race code changes, so the recorded races and their golden frames stay the same.
