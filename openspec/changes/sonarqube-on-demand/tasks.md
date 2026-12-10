## 1. SonarQube on demand

- [x] 1.1 `cloud/sonar.sh` (start, scan, report, stop, status) and `sonar-project.properties`
- [x] 1.2 README: how to run it
- [x] 1.3 Run from a clean state (1 min 33 s): server up on 127.0.0.1 only, scan, report written, `sonar list issues` connected; second run reuses the server (34 s); Elasticsearch without mmap where vm.max_map_count is low

## 2. Finish

- [x] 2.1 Cloud gates: `cloud/build.sh`, `cloud/check.sh` (20 matched, golden same, extras pass); `openspec validate --specs --strict`
- [x] 2.2 Blind review `-Base f82c70c` (Codex is not reachable from the cloud: a reviewer with no word from the author, against the specs only)
- [x] 2.3 Archive, refresh the specs copy in the project files
