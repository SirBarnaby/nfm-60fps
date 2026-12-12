## 1. Fix

- [x] 1.1 `test\blind-review.ps1`: the spend cap stops a review only when Codex does not also allow the plan's included use; the limits line says when the cap is reached but included use is allowed
- [x] 1.2 Spec delta: the Check scenario's WHEN in Codex's own terms
- [x] 1.3 Lesson: the gotcha in `docs\solutions\codex-quota.md`

## 2. Proof

- [x] 2.1 Cloud, PowerShell 7.7 and the stand-in Codex: the PC's answer (spend cap reached, included use allowed, 0% and 9%) gives room and the review runs; cap without that permission, included use refused, a limit reached, 85% with the cap: exit 3; the cap's message mid-review: exit 3
- [x] 2.2 `openspec validate --strict`, `test\spec-check.ps1`; no game file changed, so the race gates' last results stand
- [ ] 2.3 PC: `test\blind-review.ps1 -Quota`, then the round's one review, `test\blind-review.ps1 -Base 1ee8c5e`
