#!/usr/bin/env bash
# SonarQube for the game, on demand: a private SonarQube Community Build server
# on this machine (localhost only, no account, no token from anyone), a scan of
# src with the classes compiled as cloud/build.sh compiles them, and a report.
# Nothing here touches the game or its checks; SonarQube never blocks a change.
#
#   cloud/sonar.sh            start the server if it is not up, scan, write out/sonar/
#   cloud/sonar.sh start      only start the server (the first start downloads ~0.9 GB, once)
#   cloud/sonar.sh stop       stop the server
#   cloud/sonar.sh status     is it up, and where
#
# The report: out/sonar/report.md (measures, issues by rule and by file, every
# issue with its line) and out/sonar/issues.json (the raw issues). The server
# keeps running afterwards for the dashboard (http://localhost:9000, user admin,
# password in $SONAR_HOME/admin-password) and for the SonarQube plugin's skills:
#   source "$SONAR_HOME/cli.env"   then e.g.   sonar list issues -p nfm-lit
# (sonarqube-cli is installed into ~/.local/share/sonarqube-cli on the first run).
#
# Linux only, as the rest of cloud/. The server runs on JDK 21 (installed with
# apt if missing); the scan compiles with the JDK 25 cloud/setup.sh installs.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_TOOL_OPTIONS=
SQ_VERSION=26.11.0.134175
SCANNER_VERSION=8.5.0.16571
DIST=https://binaries.sonarsource.com/Distribution
# as root the server runs as user sonar, which cannot reach into /root
SONAR_HOME=${SONAR_HOME:-$([ "$(id -u)" = 0 ] && echo /opt/nfm-sonar || echo "$HOME/.cache/nfm-sonar")}
URL=http://localhost:9000
KEY=nfm-lit
jdk=${JDK_HOME:-/usr/lib/jvm/java-25-openjdk-amd64}
server=$SONAR_HOME/sonarqube-$SQ_VERSION
sqctl=$server/bin/linux-x86-64/sonar.sh
scanner=$SONAR_HOME/sonar-scanner-$SCANNER_VERSION
cli_bin=$HOME/.local/share/sonarqube-cli/bin
mkdir -p "$SONAR_HOME"

# download a zip once, check it against SonarSource's sha256, unpack it into $SONAR_HOME
fetch() {
    local url=$1 zip=$SONAR_HOME/${1##*/}
    [ -f "$zip.ok" ] && return
    echo "Downloading ${url##*/} ..."
    curl -fsSL --retry 4 -o "$zip" "$url"
    [ "$(curl -fsSL --retry 4 "$url.sha256" | cut -c1-64)" = "$(sha256sum "$zip" | cut -c1-64)" ] \
        || { echo "Checksum of ${zip##*/} does not match SonarSource's."; rm -f "$zip"; exit 1; }
    unzip -q -o "$zip" -d "$SONAR_HOME"
    rm -f "$zip"
    touch "$zip.ok"
}

up() { curl -fs "$URL/api/system/status" 2>/dev/null | grep -q '"status":"UP"'; }

# a full JDK 21 for the server: the JRE inside the SonarQube download lacks jdk.jlink, which its Elasticsearch needs
java21() {
    local java=/usr/lib/jvm/java-21-openjdk-amd64/bin/java
    [ -x "$java" ] || apt-get install -y -qq openjdk-21-jdk-headless >/dev/null
    echo "$java"
}

# run the server's launcher as a plain user (its Elasticsearch refuses root), with any SONAR_* settings given
server_cmd() {
    local run=()
    if [ "$(id -u)" = 0 ]; then
        id sonar >/dev/null 2>&1 || useradd -r -m -s /bin/bash sonar
        [ "$(stat -c %U "$server")" = sonar ] || chown -R sonar "$server"
        run=(runuser -u sonar --)
    fi
    "${run[@]}" env SONAR_JAVA_PATH="$(java21)" "$@"
}

start() {
    fetch "$DIST/sonarqube/sonarqube-$SQ_VERSION.zip"
    if ! up; then
        # settings for this start only, as SONAR_* variables: localhost only, and where Elasticsearch's
        # vm.max_map_count >= 262144 cannot be had, Elasticsearch without mmap
        local opts=(SONAR_WEB_HOST=127.0.0.1)
        if [ "$(cat /proc/sys/vm/max_map_count)" -lt 262144 ] && ! sysctl -qw vm.max_map_count=262144 2>/dev/null; then
            opts+=(SONAR_SEARCH_JAVAADDITIONALOPTS=-Dnode.store.allow_mmap=false)
        fi
        server_cmd "${opts[@]}" "$sqctl" start
        for _ in $(seq 120); do up && break; server_cmd "$sqctl" status >/dev/null || break; sleep 2; done
        up || { echo "SonarQube did not come up; see $server/logs/sonar.log"; tail -20 "$server/logs/sonar.log"; exit 1; }
    fi
    # first start: replace the default admin password, and make the one token the scan, the report and the CLI use
    if [ ! -f "$SONAR_HOME/admin-password" ]; then
        local pw; pw="Nfm-$(head -c 18 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')"
        curl -fsS -u admin:admin -X POST "$URL/api/users/change_password" \
            --data-urlencode login=admin --data-urlencode previousPassword=admin --data-urlencode "password=$pw"
        (umask 077; echo "$pw" > "$SONAR_HOME/admin-password")
    fi
    if [ ! -f "$SONAR_HOME/cli.env" ]; then
        local token
        token=$(curl -fsS -u "admin:$(cat "$SONAR_HOME/admin-password")" -X POST "$URL/api/user_tokens/generate" \
            -d "name=nfm-$(date +%s)" -d type=USER_TOKEN | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')
        (umask 077; printf 'export SONARQUBE_CLI_SERVER=%s\nexport SONARQUBE_CLI_TOKEN=%s\nexport PATH="%s:$PATH"\n' \
            "$URL" "$token" "$cli_bin" > "$SONAR_HOME/cli.env")
    fi
    echo "SonarQube $SQ_VERSION is up at $URL (admin / $SONAR_HOME/admin-password)."
}

cli() {
    [ -x "$cli_bin/sonar" ] && return
    echo 'Installing sonarqube-cli (for the SonarQube plugin skills) ...'
    curl -fsSL --retry 4 https://raw.githubusercontent.com/SonarSource/sonarqube-cli/refs/heads/master/user-scripts/install.sh \
        | PROFILE=/dev/null bash >/dev/null || echo 'sonarqube-cli did not install; the scan and report do not need it.'
}

scan() {
    start
    fetch "$DIST/sonar-scanner-cli/sonar-scanner-cli-$SCANNER_VERSION.zip"
    cli
    work=$(mktemp -d)
    trap 'rm -rf "$work"' EXIT
    # the classes, compiled as cloud/build.sh compiles them (keep the two in step) but with debug info:
    # the Java rules read the bytecode
    find src -name '*.java' > "$work/sources.txt"
    "$jdk/bin/javac" -nowarn -g -encoding UTF-8 --release 25 -cp "$(ls lib/*.jar | tr '\n' ':')" \
        -d "$work/classes" "@$work/sources.txt" > "$work/javac.log" 2>&1 \
        || { cat "$work/javac.log"; echo 'Compilation failed.'; exit 1; }
    source "$SONAR_HOME/cli.env"
    # the rest of the settings are in sonar-project.properties; waiting for the quality gate waits for the
    # server to finish the analysis, so the report reads the new results (a failed gate is not a failure here)
    SONAR_TOKEN=$SONARQUBE_CLI_TOKEN "$scanner/bin/sonar-scanner" -Dsonar.host.url="$URL" \
        -Dsonar.java.binaries="$work/classes" -Dsonar.working.directory="$work/scannerwork" \
        -Dsonar.qualitygate.wait=true > "$work/scan.log" 2>&1 \
        || grep -q 'QUALITY GATE STATUS: FAILED' "$work/scan.log" || { tail -30 "$work/scan.log"; exit 1; }
    mkdir -p out/sonar
    cp "$work/scan.log" out/sonar/scan.log
    SONAR_TOKEN=$SONARQUBE_CLI_TOKEN report
}

# out/sonar/report.md and issues.json from the server's API
report() {
    python3 - "$URL" "$KEY" "$(git rev-parse --short HEAD)" <<'PY'
import base64, collections, json, os, sys, urllib.request
url, key, commit = sys.argv[1:]
auth = 'Basic ' + base64.b64encode((os.environ['SONAR_TOKEN'] + ':').encode()).decode()
def get(path):
    req = urllib.request.Request(url + path, headers={'Authorization': auth})
    with urllib.request.urlopen(req) as r:
        return json.load(r)
issues, rules, page = [], {}, 1
while True:
    d = get(f'/api/issues/search?componentKeys={key}&resolved=false&ps=500&p={page}&additionalFields=rules')
    issues += d['issues']
    rules.update({r['key']: r['name'] for r in d.get('rules', [])})
    if page * 500 >= d['paging']['total']:
        break
    page += 1
shown = [('bugs', 'Bugs'), ('vulnerabilities', 'Vulnerabilities'), ('code_smells', 'Code smells'),
         ('security_hotspots', 'Security hotspots'), ('duplicated_lines_density', 'Duplicated lines %'),
         ('cognitive_complexity', 'Cognitive complexity'), ('reliability_rating', 'Reliability rating'),
         ('security_rating', 'Security rating'), ('sqale_rating', 'Maintainability rating')]
metrics = ','.join([k for k, _ in shown] + ['ncloc', 'files', 'alert_status'])
m = {x['metric']: x.get('value', '') for x in get(f'/api/measures/component?component={key}&metricKeys={metrics}')['component']['measures']}
rating = lambda v: 'ABCDE'[int(float(v)) - 1] if v else ''
json.dump(issues, open('out/sonar/issues.json', 'w'), indent=1)
path = lambda i: i['component'].split(':', 1)[1]
out = [f'# SonarQube report for {key} at {commit}', '',
       f'{m.get("ncloc")} lines of code in {m.get("files")} files. Quality gate: {m.get("alert_status")}.', '',
       '| Measure | Value |', '| --- | --- |']
for k, label in shown:
    out.append(f'| {label} | {rating(m.get(k)) if k.endswith("rating") else m.get(k)} |')
out += ['', f'## {len(issues)} open issues by rule', '', '| Count | Severity | Type | Rule |', '| ---: | --- | --- | --- |']
by_rule = collections.Counter(i['rule'] for i in issues)
first = {i['rule']: i for i in reversed(issues)}
for r, n in by_rule.most_common():
    out.append(f'| {n} | {first[r]["severity"]} | {first[r]["type"]} | {r}: {rules.get(r, "")} |')
out += ['', '## Files with the most issues', '', '| Count | File |', '| ---: | --- |']
for f, n in collections.Counter(path(i) for i in issues).most_common(20):
    out.append(f'| {n} | {f} |')
out += ['', '## Every issue', '']
for i in sorted(issues, key=lambda i: (path(i), i.get('line', 0))):
    out.append(f'- `{path(i)}:{i.get("line", "")}` {i["rule"]} ({i["severity"]}): {i["message"]}')
open('out/sonar/report.md', 'w').write('\n'.join(out) + '\n')
print(f'{len(issues)} open issues ({m.get("bugs")} bugs, {m.get("vulnerabilities")} vulnerabilities, '
      f'{m.get("code_smells")} code smells) in {m.get("ncloc")} lines; quality gate {m.get("alert_status")}.')
print('Report: out/sonar/report.md (raw issues: out/sonar/issues.json). Dashboard: ' + url + '/dashboard?id=' + key)
PY
}

case ${1:-scan} in
    scan) scan ;;
    start) start ;;
    stop) [ -d "$server" ] && server_cmd "$sqctl" stop || echo 'Not installed.' ;;
    status) up && echo "SonarQube is up at $URL." || echo 'SonarQube is not running.' ;;
    *) sed -n '2,20p' "$0"; exit 2 ;;
esac
