## 1. SonarQube on demand

- [x] 1.1 `cloud/sonar.sh` (start, scan, report, stop, status) and `sonar-project.properties`
- [x] 1.2 README: how to run it
- [x] 1.3 Run from a clean state (1 min 33 s): server up on 127.0.0.1 only, scan, report written, `sonar list issues` connected; second run reuses the server (34 s); Elasticsearch without mmap where vm.max_map_count is low
- [x] 1.4 Cleanup pass (/simplify): one token, credentials kept with the server, settings passed per start, shared download check

## 2. Finish

- [x] 2.1 Cloud gates: `cloud/build.sh`, `cloud/check.sh` (20 matched, golden same, extras pass); `openspec validate --specs --strict` and every requirement with a `Check:` scenario (what `test\spec-check.ps1` checks)
- [ ] 2.1b PC gates (`build.ps1`, `test\verify-races.ps1`, `test\spec-check.ps1`; `test\perf.ps1` paused by the owner on 2026-12-04): not run, since no game file changes and the tool is Linux-only; the gap is reported
- [x] 2.2 Blind review `-Base f82c70c` (Codex is not reachable from the cloud: a reviewer with no word from the author, against the specs only), twice: docs/reviews/2026-12-10-2330-318ef26.md and 2026-12-10-2350-e6300cd.md, needs-attention; every finding fixed but the PC gates (2.1b)
- [ ] 2.3 Archive, refresh the specs copy in the project files
