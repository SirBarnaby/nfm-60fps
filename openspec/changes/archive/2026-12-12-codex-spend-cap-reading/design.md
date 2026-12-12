# Design

## What Codex's account answer means

`account/rateLimits/read` answers with `ordinaryUsageAllowed` ("backend permission for ordinary included usage"; missing means unknown) and `rateLimits` with the 5-hour and weekly windows, `rateLimitReachedType` and `spendControlReached` (the workspace's spend control). Codex's own status line (codex-rs `tui/src/chatwidget/backend_banners.rs`, `rate_limits.rs`) counts the account as usable again only when included use is allowed (or credits are usable), no limit is reached and the spend cap is not; with the cap reached it stops counting workspace credits, but it does not stop a turn: the backend decides, and refuses with "You hit your spend cap set by the owner of your workspace" only for use the cap covers.

## The rule

Full (exit 3, no review) when any of:

- `rateLimitReachedType` is set;
- `ordinaryUsageAllowed` is false;
- `spendControlReached` is true and `ordinaryUsageAllowed` is not true (the cap with no word that the plan's own use may go on).

Otherwise the `-MaxUsed` test on the two windows decides, as before. A review that runs and is refused anyway (the cap's message, or limits that read full afterwards) still exits 3, so the worst case is one refused first request, not a review cut off halfway: the cut-off reviews of 3-6 December ran on `gpt-6.2-astra`, which the account no longer allows.
