## ADDED Requirements

### Requirement: Speed tests are paused
While the owner's pause holds, `test\live.ps1` and `test\perf.ps1` SHALL NOT be run, and the requirements that ask for them stay as written for when the owner lifts it. A report SHALL say they were not run because of the pause, and a review SHALL NOT count their absence as a requirement unmet. What can be judged from the code alone, such as work added to every frame or drawing moved off the graphics card, is still judged. (Owner, 2026-12-04: "Dont test speed atm. Just test functionality.")

#### Scenario: Check: the review knows about the pause
- **WHEN** `test\blind-review.ps1` puts its question to Codex
- **THEN** the question says the owner paused the speed tests on 2026-12-04 and asks Codex not to count a missing `test\live.ps1` or `test\perf.ps1` run, and the change's report says neither was run because of the pause

### Requirement: Codex reviews spare the owner's quota
The blind review and the other AI's look at pictures SHALL use as little of the owner's Codex quota as they can while every change is still rated, so that Codex does not run out in the middle of the work. (Owner, 2026-12-12: "I don't have too much tokens on my OpenAI account. [...] make sure that we don't run into the problem that, hey, we're using OpenAI and oh no, we're running out of tokens all the time. [...] If you find something to optimize, then go for it.")

#### Scenario: Check: no Codex when the quota is nearly used up
- **WHEN** `test\blind-review.ps1` starts and Codex's 5-hour or weekly limit is at 80% or more (`-MaxUsed`) or its spend cap is reached, or a review hits a limit or the cap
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
