## Why

The owner, 2 Dec 2026 21:23 UTC, on the round's brainstorm: "yes, I picked the things. Continue now." The quality-of-life picks were: extras presets, the loading card, pad steering ("sensitivity, dead zone and curve, plus button glyphs"), the results breakdown ("splits, top speed, airtime, stunts, damage, 'save highlight'") and camera settings ("FOV, chase distance and height, smoothing, a look-back key"). Each became a requirement, tagged with the owner's pick, in the same commit as its code.

## What Changes

- **Extras presets** (`settings`, 0ac9af6): Classic, LIT and Everything set every extra at once; Custom shows after a change.
- **Loading card** (`race-screens`, a31045b): the stage's name, the best finish from the kept replays, the coach's tip, and a loading bar.
- **Results breakdown** (`race-screens`, 155124a): `RaceStats` reads the player's car once a real tick, never writing the race; the results show the time against the best, each lap, top speed, airtime and the longest jump, stunts, damage and repairs. K (a pad's top face button) or a click keeps the race's replay for good (`-kept`, never tidied). The loading card's best is timed from the go, as the results are (the countdown is 39 ticks in all 20 recorded races).
- **Pad steering** (`controls`, d51c4d1): Classic (the default, the game's own), Linear or Progressive stick steering with a dead zone and a sensitivity; a part push holds the steering key for that share of the race ticks (`Gamepads.Pulse`), so the race still sees only keys. The screens name the pad's buttons while it was used last.
- **Camera settings** (`settings`, c327cac): `ChaseCamera` moves the game's chase camera for drawing only: field of view, distance, height and smoothing, in software, the kept scene's spans and split screen's panes. The look-back keys already existed.

Looked at first (rule: search before building): a stick turned into a digital key held for part of the time is the usual way to give analog-like control to a game with on/off steering (MAME's analog-to-digital driving controls, https://wiki.arcadecontrols.com/index.php/Driving_Controls; keyboard modulation for racing games, https://forum.arduino.cc/t/mechanically-modulate-keybord-input-to-get-analog-like-control-in-racing-games/1337685; reaxis, https://reaxis-app.itch.io/reaxis-analog-precision-for-keyboards, which does the reverse). Those run outside a game and pulse on a clock; here the pulse is decided once per latched race tick, so the share is exact and replays stay keys. SDL 3 names a pad's face buttons (`SDL_GetGamepadButtonLabel`), used for the prompts. Nothing existing fitted the camera or the results: they are the game's own screens.

## Capabilities

### New Capabilities
- `race-screens`: the screens around a race (the loading card, the results).

### Modified Capabilities
- `settings`: extras presets; the chase camera.
- `controls`: the stick's steering and the pad's button names.
