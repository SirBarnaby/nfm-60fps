## ADDED Requirements

### Requirement: SonarQube is available on demand
A SonarQube scan of the game SHALL be available whenever one is wanted, with one command, without the owner having to sign up, sign in or hand over a token. Its findings are a report to read; a scan is still not a gate, as "Cleanup pass after bigger features" says. (Owner, 2026-12-10: "Make sonarqube available.")

#### Scenario: Check: a scan from a fresh workspace
- **WHEN** the owner, or Claude Code for them, runs `cloud/sonar.sh` in a fresh cloud workspace after `cloud/setup.sh`
- **THEN** it starts a local SonarQube server, scans `src`, and writes `out/sonar/report.md` with the measures and every open issue, with no account or token asked for
