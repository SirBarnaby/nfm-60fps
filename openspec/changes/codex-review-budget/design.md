# Design

## What costs what

Measured on the owner's PC from Codex's own logs (`evidence/pc-usage/codex-usage.log`):

| | Runs | Tokens each | Weekly limit |
| --- | --- | --- | --- |
| Blind review, gpt-6.2-astra (the PC's default) | 2 finished, 4 cut off, 4 refused | 3.6 million finished | about 20 points each (worked out, not recorded) |
| Blind review, gpt-6-luna | 10 | 1.14 million (0.6 to 2.1) | 4 of them together under 1 point |
| Look at six pictures, gpt-6-luna | 6 | 39,500 | 0 points |

So the model decides almost everything, and the run-outs were the workspace's spend cap on the big model. Next come the number of reviews (six over one growing range in one round) and the size of each (16 requests a review, each carrying the question, the PC's plugins and MCP tools, and everything read so far).

## The review

`test\blind-review.ps1` keeps the review OpenAI's own: the plugin's adversarial-review prompt (`prompts\adversarial-review.md`) and output schema (`schemas\review-output.schema.json`) are read from the installed plugin and filled in the way the plugin fills them (`{{TARGET_LABEL}}`, `{{USER_FOCUS}}`, `{{REVIEW_COLLECTION_GUIDANCE}}`, `{{REVIEW_INPUT}}`). What changes is how it runs:

- **`codex exec`** instead of the plugin's runner: `--json` (each event a line; `turn.completed` carries the turn's tokens), `--output-schema` and `-o` (the verdict as JSON), `--sandbox read-only`, `-C` the clean checkout, the question on standard input (no quoting trouble in Windows PowerShell, and `$OutputEncoding` set to UTF-8 so nothing outside ASCII turns into `?`). No broker is started, so the old broker clean-up is gone.
- **`-m gpt-6-luna`** by default, **`-c model_reasoning_effort=high`** by default (what every review ran at; the effort is not where the cost was).
- **`--ignore-user-config`**: the PC's `config.toml` is not loaded, so the review does not carry the PC's plugins and MCP servers (their tool lists ride along in every request) or its default model. Sign-in still comes from Codex's home folder (the CLI's own help). The repo's `AGENTS.md` is still read. The review file counts the commands Codex ran and how many the sandbox or approval rules refused, so a review that could not read the repo shows it.
- **What Codex is given**: the commit list; the diff stat and diff with the test records left out (`':(glob,exclude)openspec/changes/**/evidence/**'`, `':(exclude)docs/reviews'`) and only counted; as much of the diff as 160 KB holds (about 40,000 tokens), whole files, smallest first, and the rest named with their sizes for Codex to read with `git diff`. Every pass of the 2026-12-11 round (29 to 62 KB) fits whole; the whole round, now one review, would have been 43 files and 505 KB instead of 161 files and 4.1 MB, 36 of them given in the question and the 7 biggest (22 to 113 KB) named.
- **Follow-ups**: when `-Base` is the head of an earlier review in `docs\reviews\` (its first line, `# Blind review of <from>..<to>`), the question carries that review's verdict and findings and asks Codex to say which of them the new commits settle. They are Codex's own words, not the author's, so the review stays blind.
- **Records only**: a range whose every file is a test record is not sent; exit 0, "nothing to review".
- **The question** says the owner paused the speed tests and that evidence logs and earlier reviews are output of the checks, to be opened only to check a claim.
- **The plugin's template** is checked before anything is sent: if it asks for other placeholders than the four the script fills, the script stops (exit 2) instead of sending a question with a hole in it.

## The quota

`Get-CodexLimits` runs a few lines of Node with the plugin's `CodexAppServerClient` (`disableBroker: true`, so it starts its own `codex app-server`, the same way the plugin does on Windows, and closes it) and asks `account/rateLimits/read`, which uses no model tokens. From the answer: each window's `usedPercent`, `windowDurationMins` (300 is the 5-hour limit, 10080 the weekly one) and `resetsAt`; `rateLimitReachedType` or `spendControlReached` set, or `ordinaryUsageAllowed` false, means no more may be used now. At `-MaxUsed` (80) or more, or with no more allowed, the script exits 3 before making the checkout. If the limits cannot be read the review goes ahead (Codex itself will say if it is out). If a review stops without a verdict, the limits are read again, and the script exits 3 when they are full or Codex's message names a usage limit, a rate limit or the spend cap (which need not show in the limits); any other failure is exit 2. Exit 3 means: review by hand against the specs into `docs\reviews\`, as the project's rules already allow when Codex is capped. The limits are read again after a review, and both readings go in the review file, so each review shows its share of the week.

80% leaves a fifth of the week for the owner's own Codex use, which on the PC's figures is far bigger than the reviews (one session of theirs on 23 November moved the week from 19% to 44%).

## The routine (AGENTS.md)

- One review per round, at its end, `-Base` the commit before the round.
- After fixing its findings, at most one follow-up, `-Base` the commit that review ended at.
- The other AI's look once per round on the final pictures, `codex exec --ignore-user-config --sandbox read-only -m gpt-6-luna -i ...`, after `-Quota` says there is room.
- `test\live.ps1` and `test\perf.ps1` stay paused until the owner lifts the pause.

## Races, speed and the card

Nothing in the game changes: no file under `src`, `lib` or `data`, so races stay identical (the cloud gates show it) and the frame rate is untouched. Nothing is drawn.

## What can only be proven on the PC

The cloud has PowerShell 7 and Codex CLI 0.171.0 (the PC's version) but no Codex sign-in and no Windows PowerShell 5.1. In the cloud every path of the script ran against a stand-in Codex (room, no room, spend cap, limits unreadable, a review, findings, a refused model, a cap hit mid-review, a follow-up, a range bigger than the inline budget, a range of records only, a plugin template that changed), and the real Codex 0.171.0 accepted every argument and got as far as its sign-in. The review of this change on the PC, with `-Base` at the commit before it, is the first real run: Windows PowerShell 5.1, `codex.cmd`, the question on standard input, `--ignore-user-config` with the Windows sandbox, and the real limits.
