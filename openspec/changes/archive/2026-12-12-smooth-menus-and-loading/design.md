# Design

## Context

The menus tick 25 times a second and draw themselves as they tick; every timer in them counts those ticks (see proposal.md, Why). The car select already draws frames between its ticks (`SelectFrames`, 2026-12-01): each tick is drawn in three layers (under the car, the car, over it on a clear layer), and a frame between ticks puts the under and over layers back round the car turned on by the share of the tick gone. It did so only while the car stood still on its turntable (`selectSteady`: no car sliding, the screen in).

The game starts in `GameSparker.run`: the models load on a thread of their own; `GameUi.loaddata` started a drawing thread (`runtyp` 176: `loading()` then `repaint()` every 20 ms) and a sounds thread, read the images on the game thread one at a time, then the game read its settings, started the presenter thread and entered the loop, whose first frame started the graphics card (`openGpu`, on the presenter thread on Windows).

## Goals / Non-Goals

**Goals:** the car select's car at the display's rate whatever it does; the loading screen drawn and shown evenly, through the card; the game at its splash sooner after launch.

**Non-Goals:** the menus' own ticks, timers and pictures (each tick's picture stays exactly as it was); the other menus that move once a tick (main menu, stage select, instructions, splash), which stay at 25 as the original; the pre-race loading screen (race-screens).

## Decisions

**Frames between ticks interpolate the car's whole pose.** Each car select tick draws the car where the last tick left it, then moves it (turns it, drops it 100 units, or swaps it for another). So once a tick is over, the car stands where the next tick will draw it: the frames between ticks place it at `drawn + (next - drawn) × share` for x, y, z and its three angles and the wheels' roll (the angles the short way round 360 degrees, the wheels' 45), with the race's own `GameSparker.mix` and `mixPeriodic`. Alternative considered: keep a list of the car select's moves (turn, drop) and play each forward; rejected, it would copy the car select's own logic and break when it changes.
- When the tick swapped the car (the model shown is not the one drawn) or the screen came in (the flash over the backdrop, after which the car was drawn where it last stood), no frames come between it and the next tick: its picture stands, as at 25.
- **Where the frames draw.** The box of the pixels the car and its shadow changed in the middle of the tick's picture, grown by what five degrees can add, as before. While the car moves on the picture, it also takes in the box its bounding sphere covers on the picture where this tick drew it and where the next will (`ContO.reach`, projected as `ContO.d` projects), so a car dropping in from above the picture, which the tick's picture does not show, is drawn as it comes in.

**The loading screen is drawn by the game thread and shown as every frame is.** `showLoading` draws `GameUi.drawLoading` and calls `presentFrame` up to 120 times a second (fewer if the frame limit or the battery cap says so) until the three loader threads end; the presenter starts before the loading, so the first frame starts the card while the files load. So the display settings (frame limit, battery cap, vsync, fullscreen resolution, MSAA, supersampling, dynamic resolution, HDR) are read before that first frame, not after loading as before. The loaders no longer call `System.gc()` (a full collection stops every thread, the loading screen's too); the one after loading stays. The bar's easing (a quarter of the way to what is loaded each 20 ms) is kept, by the time gone between frames, so its speed does not depend on the frame rate. Alternative considered: keep the drawing thread and paint with Windows while the card starts on another thread; rejected: Direct3D and Windows' painting in one window at once is what the game avoids everywhere else ("a window Direct3D has drawn in cannot go back to GDI"), and it cannot be tried in the cloud.
- The loading frames go into the frame log as a part named `loading`, and a log line sums them up (frames, longest gap, time), since the loading is shorter than the 2 s the frame log sums up in the log.

**Images decode side by side.** Each image is handed to its own `MediaTracker` id, all start decoding (`checkAll(true)`), then each is waited for in turn and counted on the bar. The images and their pixels are the same: Java's own decoders, as before. Those made from others (`bressed`, `dodgen`, `pressed`, the placed portrait, the pause box) are made once all are in.

**Hidden runs.** They draw the loading frames too, in software or on the card as they draw everything else; nothing in a race reads them, and the golden frames are taken in races. `-Dnfm.autotest.carswitch=<ms>` picks the next car that often while `-Dnfm.autotest.carhold` holds the car select, unlocking the cars so the run can go on with whichever it ends on, and takes a picture 200 ms into each drop.

**Speed and stutter.** The frames between ticks draw a box round the car, as before, a taller one while it drops; the tick looks for the car's pixels in the middle of the picture once, as before. The loading frames cost the game thread a 1280x720 picture each, at most 120 a second for under a second. Races are not touched: `test\verify-races.ps1` stays 20 matched, golden frames the same.

## Risks / Trade-offs

- [The card takes as long to start as the files take to load, so the loading screen is shown briefly, nearly full] → it is shown at once if the card is quicker; either way the game reaches its splash about a second sooner and no longer stands with a full bar while the card starts. Measured on the owner's PC (tasks 3.x).
- [A car select drawn into a picture that is not 32-bit (no pixel compare)] → the region is the whole middle, as before.
- [Untested on the card until the PC run] → the PC check runs a hidden car select with car switches and a launch through the card before reporting.
