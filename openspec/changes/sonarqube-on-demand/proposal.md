# Proposal

## Why

The owner, 2026-12-10, after asking for "a code quality run also, with sonarqube" and hearing that SonarQube was installed neither on the PC nor in the cloud: "Make sonarqube available."

No requirement is modified or removed. "Cleanup pass after bigger features" still says SonarQube scans are not required for this game; this change makes a scan available whenever one is wanted, it does not make one a gate.

## What Changes

- **`cloud/sonar.sh`**: one command that starts a private SonarQube Community Build server on the machine it runs on (localhost only, no account, no token from anyone, the default admin password replaced on first start), compiles the game's classes the way `cloud/build.sh` does, scans `src`, and writes `out/sonar/report.md` (measures, issues by rule and by file, every issue with its line) and `out/sonar/issues.json`. The server stays up for its dashboard and for the SonarQube plugin's skills (a pinned `sonarqube-cli`, downloaded on the first scan and checked against its sha256, pointed at the server by `cli.env`).
- **`sonar-project.properties`**: the project's key and scan settings, read by the scanner and by the plugin's skills.
- README: how to run it.

Existing tools looked at: SonarQube Cloud (free for public repos, but needs the owner to sign in and create an organization: not hands-free); the SonarQube plugin's `sonar-integrate` (needs a server to log in to, and a browser login or a token; this change supplies both); SonarQube Server in Docker (no Docker daemon in the cloud workspace). The zip distribution runs wherever the cloud gates run, on JDK 21 from apt.

## Capabilities

### New Capabilities
(none)

### Modified Capabilities
- `code-health`: ADDED "SonarQube is available on demand".

Existing specs touched: code-health.
