# Design

## Where it runs

In the cloud workspace, next to the other `cloud/` scripts. The PC is left out on purpose: the server download is 0.9 GB over the owner's phone hotspot, and the PC is shared with other projects' lab runs. SonarQube reads the source, not the running game, so a cloud scan of a commit is the same scan the PC would make.

## Server

SonarQube Community Build 26.11.0.134175, SonarScanner CLI 8.5.0.16571 and sonarqube-cli 1.14.0.18819, pinned, downloaded once from binaries.sonarsource.com and checked against SonarSource's sha256. The server needs a full JDK 21 (installed with apt if missing): the JRE inside the SonarQube zip lacks `jdk.jlink`, which its Elasticsearch needs. Its Elasticsearch refuses to run as root, so as root it runs as a `sonar` user from `/opt/nfm-sonar` (`/root` is closed to other users); `vm.max_map_count` is raised when possible, else Elasticsearch runs without mmap; both that and listening on 127.0.0.1 only are passed as `SONAR_*` variables for the one start, so the unpacked server is never edited. On first start the default `admin/admin` password is replaced with a random one that meets SonarQube's rules (12+ characters, upper and lower case, a digit, a sign), saved before it is sent; one user token is made for the scan, the report and `sonarqube-cli`, and checked on every start (made again if the server no longer knows it). Both are kept in the server folder's `nfm/` (mode 700), so they go with the database they belong to, and passwords never go on a command line.

## Scan

The Java rules read bytecode, so the script compiles `src` with the same `javac` flags as `cloud/build.sh` plus `-g`, into a temporary folder, and passes it as `sonar.java.binaries`, with `lib/*.jar` as libraries and Java 25 as the source level. The scan waits for the server to finish (`sonar.qualitygate.wait`) and then reads every open issue and the main measures through the server's web API into the report.

## Races, speed and the picture

Nothing in the game changes: no source file is touched, so races, frames, sound and speed are as before. The gates are still run to prove the commit leaves them alone.
