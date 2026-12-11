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
# password in <server>/nfm/admin-password) and for the SonarQube plugin's skills:
#   source <server>/nfm/cli.env   then e.g.   sonar list issues -p nfm-lit
# (<server> is $SONAR_HOME/sonarqube-<version>, by default under /opt/nfm-sonar as
# root, else ~/.cache/nfm-sonar; the credentials go with the server's database).
#
# Linux x86-64 only, as the rest of cloud/. The server runs on JDK 21 (installed
# with apt if missing); the scan compiles with the JDK 25 cloud/setup.sh installs.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_TOOL_OPTIONS=
SQ_VERSION=26.11.0.134175
SCANNER_VERSION=8.5.0.16571
CLI_VERSION=1.14.0.18819
DIST=https://binaries.sonarsource.com/Distribution
# as root the server runs as user sonar, which cannot reach into /root
SONAR_HOME=${SONAR_HOME:-$([ "$(id -u)" = 0 ] && echo /opt/nfm-sonar || echo "$HOME/.cache/nfm-sonar")}
URL=http://localhost:9000
KEY=nfm-lit
jdk=${JDK_HOME:-/usr/lib/jvm/java-25-openjdk-amd64}
server=$SONAR_HOME/sonarqube-$SQ_VERSION
sqctl=$server/bin/linux-x86-64/sonar.sh
scanner=$SONAR_HOME/sonar-scanner-$SCANNER_VERSION
cli_bin=$SONAR_HOME/sonarqube-cli-$CLI_VERSION
# the admin password and the token belong to the server's own database, so they live and die with it
creds=$server/nfm
mkdir -p "$SONAR_HOME"

# download a file from SonarSource and check it against their sha256
download() {
    local url=$1 to=$2
    echo "Downloading ${url##*/} ..."
    curl -fsSL --retry 4 -o "$to" "$url"
    [ "$(curl -fsSL --retry 4 "$url.sha256" | cut -c1-64)" = "$(sha256sum "$to" | cut -c1-64)" ] \
        || { echo "Checksum of ${url##*/} does not match SonarSource's."; rm -f "$to"; exit 1; }
}

# download a zip once and unpack it into $SONAR_HOME
fetch() {
    local zip=$SONAR_HOME/${1##*/}
    [ -f "$zip.ok" ] && return
    download "$1" "$zip"
    unzip -q -o "$zip" -d "$SONAR_HOME"
    rm -f "$zip"
    touch "$zip.ok"
}

up() { curl -fs "$URL/api/system/status" 2>/dev/null | grep -q '"status":"UP"'; }

# a full JDK 21 for the server: the JRE inside the SonarQube download lacks jdk.jlink, which its Elasticsearch needs
java21=/usr/lib/jvm/java-21-openjdk-amd64/bin/java
need_java21() {
    [ -x "$java21" ] || { apt-get update -qq && apt-get install -y -qq openjdk-21-jdk-headless; } >/dev/null 2>&1 || true
    [ -x "$java21" ] || { echo "SonarQube needs JDK 21 at $java21 (apt package openjdk-21-jdk-headless)."; exit 1; }
}

# run the server's launcher as a plain user (its Elasticsearch refuses root), with any SONAR_* settings given
server_cmd() {
    local run=()
    if [ "$(id -u)" = 0 ]; then
        id sonar >/dev/null 2>&1 || useradd -r -m -s /bin/bash sonar
        [ "$(stat -c %U "$server")" = sonar ] || { chown -R sonar "$server"; chmod 750 "$server"; }
        run=(runuser -u sonar --)
    fi
    "${run[@]}" env SONAR_JAVA_PATH="$java21" "$@"
}

# credentials go to curl through -K, never on its command line (where ps shows them)
valid() { curl -fsS -K <(printf 'user = "%s"\n' "$1") "$URL/api/authentication/validate" 2>/dev/null | grep -q '"valid":true'; }
api() { curl -fsS -K <(printf 'user = "admin:%s"\n' "$(cat "$creds/admin-password")") "$@"; }

start() {
    fetch "$DIST/sonarqube/sonarqube-$SQ_VERSION.zip"
    need_java21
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
    # first start: replace the default admin password (SonarQube wants 12+ characters with upper and lower
    # case, a digit and a sign). It is saved before it is sent, and a saved one the server already took is kept
    mkdir -p -m 700 "$creds"
    if [ ! -f "$creds/admin-password" ]; then
        if ! { [ -f "$creds/admin-password.new" ] && valid "admin:$(cat "$creds/admin-password.new")"; }; then
            (umask 077; printf %s "Nfm-1$(head -c 18 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')" > "$creds/admin-password.new")
            curl -fsS -X POST "$URL/api/users/change_password" -K <(printf 'user = "admin:admin"\n') \
                --data-urlencode login=admin --data-urlencode previousPassword=admin \
                --data-urlencode "password@$creds/admin-password.new" || {
                echo "SonarQube refused the new admin password. Another server may be on port 9000 (stop it), or start"
                echo "this one over: cloud/sonar.sh stop, then delete $server/data and $creds."
                exit 1
            }
        fi
        mv "$creds/admin-password.new" "$creds/admin-password"
    fi
    # the one token the scan, the report and the CLI use; made again (the old one revoked) if the server no longer knows it
    if [ -f "$creds/cli.env" ]; then
        source "$creds/cli.env"
        valid "$SONARQUBE_CLI_TOKEN:" || rm "$creds/cli.env"
    fi
    if [ ! -f "$creds/cli.env" ]; then
        local token
        api -X POST "$URL/api/user_tokens/revoke" -d name=nfm-cli 2>/dev/null || true
        token=$(api -X POST "$URL/api/user_tokens/generate" -d name=nfm-cli -d type=USER_TOKEN \
            | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')
        (umask 077; printf 'export SONARQUBE_CLI_SERVER=%s\nexport SONARQUBE_CLI_TOKEN=%s\nexport PATH="%s:$PATH"\n' \
            "$URL" "$token" "$cli_bin" > "$creds/cli.env")
    fi
    echo "SonarQube $SQ_VERSION is up at $URL (admin / $creds/admin-password; CLI: source $creds/cli.env)."
}

# sonarqube-cli, for the SonarQube plugin's skills: one pinned, checked binary (the scan and report do not need it)
cli() {
    [ -x "$cli_bin/sonar" ] && return
    mkdir -p "$cli_bin"
    if (download "$DIST/sonarqube-cli/$CLI_VERSION/linux/sonarqube-cli-$CLI_VERSION-linux-x86-64.bin" "$cli_bin/sonar.part"); then
        chmod +x "$cli_bin/sonar.part" && mv "$cli_bin/sonar.part" "$cli_bin/sonar"
    else
        echo 'sonarqube-cli did not install; the scan and report do not need it.'
    fi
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
    source "$creds/cli.env"
    mkdir -p out/sonar
    # the rest of the settings are in sonar-project.properties; waiting for the quality gate waits for the
    # server to finish the analysis, so the report reads the new results (a failed gate is not a failure here)
    SONAR_TOKEN=$SONARQUBE_CLI_TOKEN "$scanner/bin/sonar-scanner" -Dsonar.host.url="$URL" \
        -Dsonar.java.binaries="$work/classes" -Dsonar.working.directory="$work/scannerwork" \
        -Dsonar.qualitygate.wait=true > out/sonar/scan.log 2>&1 \
        || grep -q 'QUALITY GATE STATUS: FAILED' out/sonar/scan.log || { tail -30 out/sonar/scan.log; echo 'Scan failed: out/sonar/scan.log'; exit 1; }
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
profiles = ', '.join(f"{q['languageName']}: {q['name']} ({q['activeRuleCount']} rules)"
                     for q in get(f'/api/qualityprofiles/search?project={key}')['profiles'] if q['language'] == 'java')
rating = lambda v: 'ABCDE'[int(float(v)) - 1] if v else ''
json.dump(issues, open('out/sonar/issues.json', 'w'), indent=1)
path = lambda i: i['component'].split(':', 1)[1]
out = [f'# SonarQube report for {key} at {commit}', '',
       f'{m.get("ncloc")} lines of code in {m.get("files")} files. Quality gate: {m.get("alert_status")}.',
       f'Rules: SonarQube\'s default quality profile, {profiles}.', '',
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
    stop) if [ -d "$server" ]; then server_cmd "$sqctl" stop; else echo 'Not installed.'; fi ;;
    status) up && echo "SonarQube is up at $URL." || echo 'SonarQube is not running.' ;;
    *) sed -n '2,21p' "$0"; exit 2 ;;
esac
