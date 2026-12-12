# Proposal

## Why

The owner, 2026-12-12: "I don't have too much tokens on my OpenAI account. So I'm thinking perhaps there is a way to make sure that we don't run into the problem that, hey, we're using OpenAI and oh no, we're running out of tokens all the time. Because it has happened twice. [...] If you find something to optimize, then go for it."

No requirement is modified or removed. Two requirements are ADDED to `done-and-testing`: the owner's pause of the speed tests (2026-12-04), which was in the project's instructions but never in the specs, and the owner's ask above. "A blind Codex review rates every change" stays as written: every commit is still rated by Codex, or, when Codex's quota is nearly used up, by hand against the specs, as the project's instructions already allow when Codex is capped.

What the PC's own Codex logs and the review history show (`evidence/pc-usage/codex-usage.log`, read 2026-12-12; no Codex command was run to get it):

- **The big model and a spend cap ran it out.** Every review that ran out ran on `gpt-6.2-astra`, the default model in the PC's Codex settings: from 3 to 6 December four stopped halfway (10.4 million tokens spent, no verdict) and four were refused at the start, each with "You hit your spend cap set by the owner of your workspace". A finished review on it took about 3.6 million tokens; worked out from the PC's figures, some 20 points of the weekly limit each. Since 10 December the reviews were run on `gpt-6-luna`, but only by naming it each time: started plainly, a review still asks for `gpt-6.2-astra`, which the account has refused since 11 December.
- **On the small model a review is cheap, but still big.** Ten reviews on `gpt-6-luna` took 1.14 million tokens on average (0.6 to 2.1 million, 16 requests each, the last request near 107,000 tokens); four of them together moved the weekly limit by less than a point. The other AI's look at the snow took 39,500 tokens a time and moved it not at all.
- **The same commits reviewed again and again.** In the 2026-12-11 round six Codex reviews all ran with `-Base f82c70c`, each over the whole round so far: 36 files and 0.4 MB of diff at the first, 161 files and 4.1 MB at the last. The 2026-12-06 round did the same five times with `-Base 4760661`.
- **Most of what Codex was pointed at was test output.** 3.6 MB of the last 4.1 MB was evidence logs (`openspec\changes\*\evidence\`). With more than two files changed the Codex plugin gives Codex only the list of files, test records included, and has it read the diff itself.
- **Every request carried the PC's own Codex setup**: its 18 plugins and 3 MCP servers, which a review never uses. The first request of a review was already 26,000 to 33,000 tokens, and a look at six pictures 38,000.
- **A verdict decided before the review starts.** The review's question asks Codex to judge frame rate and stutter, and the specs ask for `test\live.ps1` in every report, but the owner paused the speed tests on 2026-12-04, so they are never run. 16 of the 20 December reviews spend a finding on it, and the last one of the round (`2026-12-11-0915-05407a2.md`) has nothing else.
- **No brake and no meter.** Nothing looks at Codex's quota before a review starts, and the plugin runs reviews as threads Codex does not keep, so what a review cost had to be dug out of Codex's internal log database.

## What Changes

- **`test\blind-review.ps1`**
  - Runs on `gpt-6-luna` unless told otherwise (`-Model`), at high reasoning effort as every review so far (`-Effort`), and without the PC's own Codex settings (`--ignore-user-config`: its default model, plugins and MCP servers; the sign-in still comes from Codex's home folder).
  - Asks Codex for its quota first (the plugin's own app-server client, `account/rateLimits/read`, which uses no model tokens). When the 5-hour or the weekly limit is at `-MaxUsed` percent (80 by default) or more, or Codex says the workspace's spend cap is reached, Codex is not started: the script says how full each limit is and when it resets and exits 3, and the change is reviewed by hand against the specs. A run that hits a limit or the spend cap anyway also exits 3. `-Quota` only prints the limits, for the other AI's look and anything else that wants to check first.
  - Sends nothing to Codex when the range changes only test records (evidence folders and `docs\reviews`): it says so and exits 0.
  - Builds the review itself from the plugin's own adversarial-review prompt and output schema, and runs it with `codex exec` (read only, as before): the commit list, the change's files with the test records left out (only counted, readable on demand), and as much of the diff as 160 KB holds, whole files, smallest first, so Codex does not have to dig for most of it; the biggest files are named for it to read.
  - A follow-up review (`-Base` at the head of an earlier review in `docs\reviews`) is given that review's verdict and findings, so it rates only the fixes and says which earlier findings they settle, instead of the whole round again.
  - Tells Codex the owner paused the speed tests, so it judges speed from the code only and never asks for a live run.
  - Writes into the review file the tokens the review used, the commands Codex ran (and how many were refused), and how full the limits were before and after.
- **`AGENTS.md`** and **`openspec\config.yaml`**: one Codex review per round, at the end; at most one follow-up over the fixes; the other AI's look once per round on the final pictures, on `gpt-6-luna` without the PC's settings, after `-Quota` says there is room; live and perf runs paused.
- Specs: the two ADDED requirements.

Existing tools looked at: the Codex plugin's own `adversarial-review` command (what the script ran until now) cannot set the reasoning effort or leave the PC's Codex settings out, inlines the diff only when two files or fewer changed, cannot leave test records out, and runs reviews as threads Codex does not keep, so their tokens are recorded nowhere; `codex exec` does all of it (`--output-schema`, `-c model_reasoning_effort`, `--ignore-user-config`, `--json` with each turn's usage) and is what the other AI's look already used on the owner's PC. Codex's app-server answers `account/rateLimits/read` with no model tokens, through the plugin's own client. Codex's built-in `codex exec review` takes no output schema. The plugin's prompt and schema are read from the installed plugin, not copied, so the review stays OpenAI's own.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `done-and-testing`: ADDED "Speed tests are paused" and "Codex reviews spare the owner's quota".

Existing specs touched: done-and-testing (the weather spec's realism Check is unchanged; only how often it runs).
