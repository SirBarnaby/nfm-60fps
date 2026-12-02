## 1. Presets and loading card

- [x] 1.1 `FeatureSettings` presets, the settings row, `extras <classic|lit|everything>`, `-Dnfm.features=lit` (0ac9af6)
- [x] 1.2 The loading card: tip, best finish, loading bar (a31045b)

## 2. Results breakdown

- [x] 2.1 `RaceStats`, fed after each real tick; the panel in `GameUi.finish`
- [x] 2.2 `Replays.keep`, `-kept` names, tidying keeps them; K, a click, a pad's top face button
- [x] 2.3 `ResultsCheck` (a three-lap race tick by tick; a kept race outlives tidying)

## 3. Pad steering

- [x] 3.1 `Gamepads`: steering modes, dead zone, sensitivity, `Pulse`, button labels, prompts; `GameSparker` settings, cookies `stickcurve`, `stickzone`, `sticksens`; settings rows; `gamepad steering|deadzone|sensitivity`
- [x] 3.2 `PadCheck`; hidden runs with the made-up pad: Classic 200/200, Linear 76/200, Progressive 29/200

## 4. Camera settings

- [x] 4.1 `ChaseCamera`; `renderScene`, `poseSpan`, `paneSpan` hooks; easing per real tick; cookies `camfov`, `camdist`, `camheight`, `camsmooth`; settings rows; `camera` command
- [x] 4.2 `CameraCheck`; hidden runs (stage 3, split screen) drawn as set

## 5. Gates

- [x] 5.1 Races 20 matched, golden frames 95 same; extras 220 passed
- [ ] 5.2 On the PC: spec check, perf, the card's placement with the camera set (`-Dnfm.projectiontest=40`), blind review
