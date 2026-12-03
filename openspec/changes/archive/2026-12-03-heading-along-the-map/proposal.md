## Why

The owner, 3 Dec 2026 14:55 UTC: "The reversing bug still happens, when driving forward." Their four races of that afternoon show it: a car going exactly along the map's north-south line is worked out as going the opposite way at about four speeds in ten, so the camera swings round, the computer drivers aim wrong, and after a landing the car backs up. The owner then picked "With the extras on" (15:59 UTC): races with any race extra use the fixed maths; the classic game stays exactly like the original NFM2. This adds that decision as a requirement; no requirement is modified or removed.

## What Changes

- **The way a car goes** (`handling`): `Madness.travelHeading` holds the cosine it works the way of travel out from to -1 to 1 in a race with a race extra (`Features.raceTravelCos`), so a car going exactly along -z goes that way at every speed. A classic race keeps the original's line.
- **Recording format 11** marks the rule; a recording made before it plays back by the original's maths, as it was recorded (`Features.rule(HEADING)`).
- **`HeadingCheck`** (`test\extras-check.ps1 race`): failed on the build before the fix (2043 of 4800 speeds the opposite way), passes after it (none), and proves a classic race and an older recording keep the original's 2043.

Looked at first (rule: search before building): the cause is the original game's own line, `acos` of a cosine rounded past -1 (the same line is in the upstream port, which uses `Math.acos`); holding the argument of `acos` to [-1, 1] is the standard remedy for it, so nothing outside the game was needed.

## Capabilities

### Modified Capabilities
- `handling`: "With a race extra on, a car goes the way it drives" (added, the owner's decision of 2026-12-03).
