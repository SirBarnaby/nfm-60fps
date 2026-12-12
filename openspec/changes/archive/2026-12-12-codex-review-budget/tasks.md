## 1. Measure

- [x] 1.1 PC, read only, no Codex command: Codex's token use of every blind review and look since it kept figures (`evidence/pc-usage/codex-usage.log`): the run-outs were all `gpt-6.2-astra` hitting the workspace's spend cap; `gpt-6-luna` reviews 1.14 million tokens on average, under a point of the week for four
- [x] 1.2 Cloud, from the repo: six reviews of the 2026-12-11 round over one growing range (`-Base f82c70c`), 3.6 MB of its last 4.1 MB diff evidence logs; 16 of 20 December reviews flag the paused speed tests

## 2. The review

- [x] 2.1 `test\blind-review.ps1`: `codex exec` with the plugin's own prompt and schema, `gpt-6-luna` and high effort by default, without the PC's Codex settings, the question on standard input
- [x] 2.2 Quota first (`account/rateLimits/read` through the plugin's client): at `-MaxUsed` 80% or the spend cap, exit 3; a cap hit mid-review exits 3; `-Quota` only reports
- [x] 2.3 Test records left out and counted (git pathspecs the only rule); as much diff as 160 KB holds, smallest files first, the rest named; a range of records only is not sent
- [x] 2.4 Follow-ups: `-Base` at an earlier review's head puts that review's verdict and findings in the question
- [x] 2.5 The owner's speed-test pause in the question; tokens, commands and the limits before and after in the review file
- [x] 2.6 Cloud test, PowerShell 7.7 with a stand-in Codex: room, no room, spend cap, limits unreadable, approve, findings, refused model, cap mid-review (by the limits and by the message), follow-up, a round bigger than the inline budget, records only, a changed plugin template; and the real Codex CLI 0.171.0 (the PC's): every argument accepted, stopped at sign-in, exit 2, checkout removed
- [x] 2.7 Cleanup pass (/simplify, four reviewers): one rule for test records, the limits always one shape, the plugin's app-server path checked with its other files, one inline decision, the earlier review inline, the template checked, a shorter header; kept: the diff stat beside the diff, the review title written and read in two places

## 3. Routine and specs

- [x] 3.1 AGENTS.md: the speed tests paused; one review per round, one follow-up, exit 3 means by hand; the other AI's look once per round on `gpt-6-luna` after `-Quota`
- [x] 3.2 `openspec\config.yaml` task rule: the pause and once per round
- [x] 3.3 Specs: ADDED "Speed tests are paused" (Owner, 2026-12-04) and "Codex reviews spare the owner's quota" (Owner, 2026-12-12)
- [x] 3.4 Lesson in `docs\solutions\codex-quota.md`

## 4. Finish

- [x] 4.1 Cloud gates: `cloud/build.sh`, `cloud/check.sh` (no game file changes), `openspec validate --specs --strict`, `test\spec-check.ps1` under PowerShell 7
- [ ] 4.2 PC: `test\spec-check.ps1` under Windows PowerShell 5.1, `test\blind-review.ps1 -Quota`, then `test\blind-review.ps1 -Base 1ee8c5e` (the first real run of the new script); `test\perf.ps1` and `test\live.ps1` paused by the owner
- [x] 4.3 Archive (before the PC review, so Codex reads the two new requirements in openspec\specs), refresh the specs copy in the project files
