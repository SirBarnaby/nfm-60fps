# Proposal

## Why

A requirement's Check scenario is MODIFIED (done-and-testing, "Codex reviews spare the owner's quota", scenario "no Codex when the quota is nearly used up"), within the owner's decision of 2026-12-12 that the requirement already carries; its text is unchanged.

The first real run of the new `test\blind-review.ps1` on the PC (2026-12-12, `archive/2026-12-12-codex-review-budget/evidence/pc-bd0afae/quota.log`) stopped before the review: Codex's 5-hour limit was at 0% and its weekly limit at 9%, but the account answer also said the workspace's spend cap was reached (`spendControlReached: true`) next to `ordinaryUsageAllowed: true`, and the script took the spend cap alone as "no more may be used now".

The spend cap is the workspace's ceiling on paid use beyond the plan. Codex's own status line counts the account as usable while it still allows the plan's included use, and only blocks credits once the cap is reached; the reviews on `gpt-6-luna` run on the plan's included use (four moved the weekly limit by less than a point). So the reading was too strict: every review would have gone by hand while the owner's plan had 91% of its week left, which the owner did not ask for.

This MODIFIES the Check scenario "no Codex when the quota is nearly used up" of "Codex reviews spare the owner's quota" (Owner, 2026-12-12), within that same decision: the requirement's own text is unchanged; only the scenario's words "or its spend cap is reached", which were the agent's reading of Codex's answer, become what Codex itself reports. Nothing else in the specs changes.

## What Changes

- `test\blind-review.ps1`: a review is not started when a limit is at `-MaxUsed` or more, Codex reports a limit reached (`rateLimitReachedType`), or it does not allow the plan's included use (`ordinaryUsageAllowed` false, or the spend cap reached with that permission missing). With the spend cap reached but included use allowed, the review runs, and the limits line says so. A review that hits the cap or a limit anyway still exits 3 as before.
- Spec `done-and-testing`: the scenario's WHEN says "Codex says no more may be used (a limit reached, or the workspace's spend cap reached while the plan's own use is not allowed)".
- `docs\solutions\codex-quota.md`: the gotcha.

## Impact

- One script and one scenario; no game code, no gate, no baseline.
