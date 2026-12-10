#!/usr/bin/env bash
# Drives into a dynamite crater in two hidden races on stage 1 (powerups on)
# and reads the player's car off the telemetry (powerups spec, "Craters are
# real bowls the cars drive in", Check: driving in):
#   slow: about 30 a tick, a stick blown up 1200 ahead (the test key C): the
#         car must sink at least 35 below the level and come out again;
#   fast: flat out (about 220 a tick), the same: the car must leave the
#         ground at least 20 above the level off the far side (the wide,
#         shallow craters of 2026-12-10).
# Build first (cloud/build.sh). Takes about eight minutes.
set -uo pipefail
cd "$(dirname "$0")/.."
export JAVA_TOOL_OPTIONS=
cp="madness.jar:$(ls cloud/natives/*.jar 2>/dev/null | tr '\n' ':')"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
status=0
for run in slow:120:0:U,6:,30:C fast:76:0:U,60:UC; do
    name=${run%%:*}
    rest=${run#*:}
    until=${rest%%:*}
    keys=${rest#*:}
    mkdir "$out/$name"
    timeout 420 xvfb-run -a -s "-screen 0 1280x720x24" java --enable-native-access=ALL-UNNAMED \
        -Dnfm.autotest="$out/$name" -Dnfm.autotest.shots=false -Dnfm.seed=7 -Dnfm.features=powerups \
        -Dnfm.autotest.stage=1 -Dnfm.autotest.keys="$keys" -Dnfm.autotest.telemetry="$out/$name/tel.txt" \
        -cp "$cp" nfm.lit.RunApp > "$out/$name/log.txt" 2>&1
    # the level: the car's height on the flat ground before the blast; then its lowest and highest after it
    # (only until tick $until: past that, stage 1's own ramp)
    read -r level low high < <(awk -v from="${keys##*,}" -v until="$until" 'NR > 1 && $1 <= until {
            split(from, f, ":"); if ($1 < f[1]) { level = $4; next }
            if (low == "" || $4 > low) low = $4; if (high == "" || $4 < high) high = $4 }
        END { print level, low, high }' "$out/$name/tel.txt")
    if [ -z "$level" ] || [ -z "$low" ]; then
        echo "[crater] $name: no telemetry (the run did not race)"; status=1; continue
    fi
    sank=$((low - level)); rose=$((level - high))
    if [ "$name" = slow ]; then
        back=$(awk -v l="$level" -v until="$until" 'NR > 1 && $1 <= until { last = $4 } END { print (last == l) ? "yes" : "no" }' "$out/$name/tel.txt")
        ok=$([ "$sank" -ge 35 ] && [ "$back" = yes ] && echo ok || echo FAILED)
        echo "[crater] slow: sank $sank below the level, out again: $back: $ok"
    else
        ok=$([ "$rose" -ge 20 ] && echo ok || echo FAILED)
        echo "[crater] fast: thrown $rose above the level: $ok"
    fi
    [ "$ok" = ok ] || status=1
done
exit $status
