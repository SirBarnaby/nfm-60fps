# Done and testing

## Purpose
What "done" means for a change and how it is proven: built as described, nothing else broken, and tested the way the owner actually plays, so "the tests passed" matches what the owner sees.

## Requirements

### Requirement: Done means built as described and nothing broken
A change SHALL count as done only when it does what the owner described, works together with the rest of the game as you would expect, and breaks nothing else. (Owner, 2026-11-21, R1 Q26, R2 B14.)

#### Scenario: Check: the gates
- **WHEN** a change is reported done
- **THEN** `build.ps1`, `test\verify-races.ps1`, `test\perf.ps1` and `test\spec-check.ps1` have passed, and the report names their results

### Requirement: Some tests are realistic
Hidden test runs alone SHALL NOT be enough to call a change done. The live test SHALL run the real game on the owner's PC with the owner's own settings, because stutters and low frame rates show up there. A report SHALL NOT claim the game runs well unless the live test says so. (Owner, 2026-11-21, R2 B14, B15.)

#### Scenario: Check: live test in every report
- **WHEN** a change that touches the game is reported done
- **THEN** the report includes `test\live.ps1` results from the owner's PC (and `-Split` for anything in a race), with frames a second and flags per part

### Requirement: Every requirement has a check
Every requirement in these specs SHALL have at least one scenario whose name starts with `Check:` and says how it is checked: a command in `test\`, a test property, or a step for the owner. Checks SHALL be automatic where possible. (Owner, 2026-11-21, R2 B23.)

#### Scenario: Check: spec check
- **WHEN** `test\spec-check.ps1` runs
- **THEN** it exits 0: every spec is valid and every requirement has a `Check:` scenario whose `test\` files exist

### Requirement: Specs a blind reviewer can judge
Specs SHALL be written in plain language, so a reviewer with no context (such as the Codex adversarial review, which only sees the result) can judge the game against them. (Owner, 2026-11-21, R1 Q32, R2 A13.)

#### Scenario: Check: a review with no context
- **WHEN** a reviewer is given only the specs and the built game
- **THEN** they can tell for each requirement whether it is met, without reading code or chat history

### Requirement: A blind Codex review rates every change
Before a change is reported done, a Codex review SHALL rate it with no context from whoever made it: it sees only the owner's specs and the repo, never the agent's explanation or chat. The report SHALL give its verdict and its findings. (Owner, 2026-11-21, R1 Q32, R2 B13; set up at the owner's request the same day.)

#### Scenario: Check: blind review
- **WHEN** a change is reported done
- **THEN** `test\blind-review.ps1` has run on its commits, its review is in `docs\reviews\`, and the change's report gives the verdict and findings

### Requirement: Stutter with no frame limit is caught
The live test SHALL catch the stutter the player sees, not only frames that come late. A race part that shows the race standing still and then jumping SHALL fail it, even when the frames themselves come evenly. The live test SHALL play the race with no frame limit and at a 120 fps limit. A stutter with no frame limit that the 120 fps limit does not have SHALL fail it. (Owner, 2026-11-21: smooth when locked at 120 fps, "crazy stutters" unlocked, and the test harness did not detect it.)

#### Scenario: Check: no frame limit and 120 fps compared
- **WHEN** `test\live.ps1` runs on the owner's PC (by default it plays the owner's settings with no frame limit and at 120 fps)
- **THEN** a race part that shows the race moving unevenly with no limit but evenly at 120 fps is flagged `stutters with no frame limit, not at 120 fps`, the report compares the two per race part, and the test exits 1

#### Scenario: Check: only the frame limit differs between the two runs
- **WHEN** `test\live.ps1` compares the run with no frame limit and the one at 120 fps
- **THEN** both runs race the same seed (`-Seed`, `-Dnfm.seed`), and it compares them only when each is held by its own limit alone, vsync is the same in both and both raced the same stage and seed; otherwise the report says `not comparable` and why, and the run is inconclusive

#### Scenario: Check: uneven motion fails a race part
- **WHEN** `test\live.ps1` runs and a race part has over 1% of its frames more than 4 ms off even progress, or frames in a row off it for 100 ms or longer, its first frames included
- **THEN** that part is flagged `motion uneven` or `motion hitch` and the test exits 1, whatever its frame times were

#### Scenario: Check: a race part with no motion data fails
- **WHEN** `test\live.ps1` runs and `frames.json` has no motion for a race part (a build from before it was measured, or a frame log that lost it)
- **THEN** that part is flagged `motion not measured` and the test exits 1, and the no-limit comparison says the part was not compared

### Requirement: Speed tests are paused
While the owner's pause holds, `test\live.ps1` and `test\perf.ps1` SHALL NOT be run, and the requirements that ask for them stay as written for when the owner lifts it. A report SHALL say they were not run because of the pause, and a review SHALL NOT count their absence as a requirement unmet. What can be judged from the code alone, such as work added to every frame or drawing moved off the graphics card, is still judged. (Owner, 2026-12-04: "Dont test speed atm. Just test functionality.")

#### Scenario: Check: the review knows about the pause
- **WHEN** `test\blind-review.ps1` puts its question to Codex
- **THEN** the question says the owner paused the speed tests on 2026-12-04 and asks Codex not to count a missing `test\live.ps1` or `test\perf.ps1` run, and the change's report says neither was run because of the pause

### Requirement: Codex reviews spare the owner's quota
The blind review and the other AI's look at pictures SHALL use as little of the owner's Codex quota as they can while every change is still rated, so that Codex does not run out in the middle of the work. (Owner, 2026-12-12: "I don't have too much tokens on my OpenAI account. [...] make sure that we don't run into the problem that, hey, we're using OpenAI and oh no, we're running out of tokens all the time. [...] If you find something to optimize, then go for it.")

#### Scenario: Check: no Codex when the quota is nearly used up
- **WHEN** `test\blind-review.ps1` starts and Codex's 5-hour or weekly limit is at 80% or more (`-MaxUsed`), or Codex says no more may be used (a limit reached, or the workspace's spend cap reached while the plan's own use is not allowed), or a review hits a limit or the spend cap
- **THEN** it says how full each limit is and when it resets, exits 3 without starting a review, and the change's report has a review written by hand against the specs in `docs\reviews\`

#### Scenario: Check: one review per round, follow-ups over the fixes only
- **WHEN** a round of work is reviewed
- **THEN** one `test\blind-review.ps1` run rates the whole round at its end, a run after its findings are fixed uses `-Base` at the commit that review ended at and is told which review it follows, and there is at most one such run per round

#### Scenario: Check: test records are not sent as the change
- **WHEN** `test\blind-review.ps1` reviews a range that adds evidence logs or review files
- **THEN** Codex is given the change's other files and only the number of those records, and a range of nothing but records is not sent to Codex at all

#### Scenario: Check: the other AI looks once per round
- **WHEN** pictures are shown to the other AI (a look that a Check asks for, such as whether the snow looks realistic)
- **THEN** it looks once per round, at the round's final pictures, after `test\blind-review.ps1 -Quota` says there is room, and the report gives its answer

#### Scenario: Check: tokens written down
- **WHEN** a Codex review finishes
- **THEN** its file in `docs\reviews\` gives the tokens it used (input, of it cached, output, of it reasoning) and the reasoning effort it ran at
