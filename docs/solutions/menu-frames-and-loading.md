# A car that dropped at 25 and a loading bar that jerked

*12 Dec 2026, from the owner's "it is 25 frames per second when the car drops
down from the top of the view ... the initial loading bar stutters a bit, and
maybe we can speed up the resource loading".*

## What happened

On the car select the car turned at the display's rate, but a newly picked
car fell from the top of the picture at 25 frames a second. The first loading
screen's bar moved in jerks, then stood full while the graphics card started
(915 ms in the owner's log, after the files had loaded).

## The causes

- `SelectFrames` moved only the turn between two ticks. The drop (100 units
  a tick, `flipo`) was left to the ticks, and the box drawn again between
  ticks was the pixels the car changed in the middle of the picture: a car
  above the picture changed none, so even moving it would have drawn nothing.
- The loading screen was drawn by a thread of its own every 20 ms and put up
  with `repaint()`: Windows painted when it got round to it and dropped the
  rest. The card started only at the first frame after loading, and images,
  sounds and models loaded one after another, each image waited for before
  the next was handed to the decoder.

## The fix

- Between ticks the whole pose moves (x, y, z, the turns, the wheels) with
  the race's own `GameSparker.mix` / `mixPeriodic`. When the car moves on the
  picture, the box drawn again takes in the car's reach (`ContO.reach`: its
  bounding sphere put on the picture) where this tick drew it and where the
  next will. The tick the screen comes in on (a flash over the last picture)
  and the tick that swaps the car hold their own picture.
- The game thread shows the loading screen through `presentFrame` like every
  other frame (`GameSparker.showLoading`), so its first frame starts the card
  while the files load; the bar eases by the time gone, not by the frame.
  Images and sounds load on threads of their own beside the models; the
  images are all handed to the decoders before any is waited for. The
  `System.gc()` calls inside the loaders are gone (a full collection stops
  every thread, the loading screen's too); the one after loading stays.
- The display settings (frame limit, battery cap, vsync, fullscreen
  resolution, MSAA, supersampling, dynamic resolution, HDR) are read before
  the loading screen's first frame, since that frame now opens the card.

## Checks

`-Dnfm.autotest.carswitch=1000` picks the next car every second while the car
select is held and saves a picture 200 ms into each drop. Cloud, 1920x1080,
120 fps limit: car select 118 frames a second with a drop every second (was
25 during each drop). The game's log has a line `Loaded in ... the loading
screen's first frame after ... the longest gap ...` for every start.

## Lesson

Anything that moves between ticks must have its whole path drawn again, not
the pixels it covered last tick: a thing coming in from off the picture
covers none. And when a frame path starts something heavy (the card), every
setting that frame path reads must be read before its first frame.
