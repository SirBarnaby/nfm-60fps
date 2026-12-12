# Codex's quota: the model costs more than everything else together

*12 Dec 2026, from the owner's "I don't have too much tokens on my OpenAI account ... it has happened twice", measured from the PC's own Codex logs (`openspec\changes\archive\2026-12-12-codex-review-budget\evidence\pc-usage\codex-usage.log`).*

## The lesson

Before trimming a review's question, look at which model it ran on.

- On `gpt-6.2-astra` (the PC's Codex default) a blind review took about 3.6 million tokens and, worked out, some 20 points of the weekly limit. Every review that ran out ran on it: the workspace's spend cap ("You hit your spend cap set by the owner of your workspace") stopped four halfway, 10.4 million tokens spent with no verdict, and refused four more.
- On `gpt-6-luna` a review took 1.14 million tokens on average, and four of them together moved the weekly limit by less than a point. A look at six pictures took 39,500 tokens and moved it not at all.
- Since 11 December the account refuses `gpt-6.2-astra` outright, so a review started without naming a model failed at once.

## Where a review's tokens go

A review is about 16 model requests. Each one sends everything so far again (mostly cached): Codex's own instructions, the tools of every plugin and MCP server in the PC's Codex settings (none of which a review uses), the question, and all the review has read. The first request was already 26,000 to 33,000 tokens; the last near 107,000. So the cost grows with what Codex has to dig for, and with each review run over the same commits again.

## What the review does now

`test\blind-review.ps1` runs `codex exec --ignore-user-config -m gpt-6-luna`, asks Codex's app-server for the limits first (`account/rateLimits/read`, no model tokens) and stops with exit 3 at 80% or the spend cap, leaves evidence logs and earlier reviews out of what it hands Codex, puts as much of the diff as 160 KB holds in the question (smallest files first), and writes the tokens, the commands Codex ran and the limits before and after into the review. One review per round; a follow-up is told which review it follows and rates only the fixes.

## Gotchas

- The Codex plugin runs its reviews as threads Codex does not keep, so they are not in `%USERPROFILE%\.codex\sessions`; their figures were only in Codex's internal `logs_2.sqlite`. `codex exec` keeps its sessions, and the review file now says what it used.
- `--ignore-user-config` skips `config.toml` only; the sign-in (`auth.json`) still comes from Codex's home folder.
- Making pictures with Codex is dear: fifteen image edits for the weather look on 2 December took 47 points of a 5-hour window and 7 of the week.
- A `429` in an error message can be part of a request id: match it as a word.
- The workspace's spend cap is not the plan's quota. On 12 December Codex answered `spendControlReached: true` beside `ordinaryUsageAllowed: true` with the week at 9%: the cap stops paid use beyond the plan, not the plan's own use. Read the cap as full only when included use is not allowed (as Codex's own status line does), or every review goes by hand for nothing.
