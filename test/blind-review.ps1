# The blind review: Codex rates a change with no word from whoever made it, only the owner's specs
# and the repo (openspec\specs\done-and-testing). The question is the Codex adversarial review of OpenAI's own
# Codex plugin for Claude Code (github.com/openai/codex-plugin-cc, the same review as /codex:adversarial-review):
# its prompt and its output schema are read from the installed plugin, with the owner's question fixed here so
# the agent under review cannot steer it. It runs with `codex exec`, read only, on -Model and without the PC's
# own Codex settings (its default model, plugins and MCP servers), to spare the owner's quota (done-and-testing,
# "Codex reviews spare the owner's quota"; what reviews cost: openspec\changes\archive\2026-12-12-codex-review-budget).
#
#   .\test\blind-review.ps1 -Base 1ccfa7f     reviews every commit after 1ccfa7f: once per round of work, at its
#                                             end, with -Base at the commit before the round
#   .\test\blind-review.ps1 -Base <its head>  after fixing a review's findings: the fixes only, with -Base at the
#                                             commit that review ended at; Codex is told which review it follows
#   .\test\blind-review.ps1                   reviews the last commit
#   .\test\blind-review.ps1 -Quota            only says how full Codex's limits are (exit 0: room, 3: not)
#   -MaxUsed 80                               no review once the 5-hour or the weekly limit is this full (percent)
#   -Model gpt-6-luna                         the Codex model (default gpt-6-luna; a bigger one costs far more)
#   -Effort high                              its reasoning effort (default high, as every review so far)
#   -Live C:\runs\a                           the live test runs to give Codex (folders test\live.ps1
#                                             wrote; default: the newest one-player and the newest
#                                             split screen attempt in %TEMP%\nfm-live, by when its
#                                             manifest.json says it started, a failed one included)
#
# Before a review the script asks Codex how full its limits are (no model tokens). Codex gets the commits and
# the change's diff with the test records (evidence logs, docs\reviews) only counted, as much of the diff as
# $inlineLimit holds, smallest files first; a range of nothing but records is not sent. The review file gives
# the tokens Codex used, the commands it ran, and how full its limits were before and after.
#
# Codex gets the live test's evidence in review-evidence\ inside its checkout: each run's report.md,
# manifest.json, frames.json, settings.txt, the game's out.log and err.log and the *-gpu.png screenshots read
# back from the graphics card, to judge the frame rate, stutter and what is on screen against the specs. The
# newest attempt is given even when it failed (no frames.json) or the game's test did not go the whole way, and
# Codex is told so: an older complete run would hide it. From each run's manifest.json
# (the commit, uncommitted changes and madness.jar it ran with, and build.ps1's build-info.json for that jar)
# Codex is told whether the run came from the build under review, on the build's own record: the jar is the
# one build-info.json describes, built, and run, at the reviewed commit or one with the same game files (src,
# lib, data, build.ps1, madness64.ini, test\live.ps1), with nothing of those uncommitted. A jar with no
# build-info.json, or another jar's, is not matched. The review file names the runs it got and says plainly
# which are not matched, or that there were none.
#
# Needs Node.js 18.18 or later, the Codex CLI signed in (`codex login`), and the plugin:
#   claude plugin marketplace add openai/codex-plugin-cc
#   claude plugin install codex@openai-codex
# Codex runs read only and changes nothing. Only committed work is reviewed: Codex reads a clean checkout
# of the head commit (a detached git worktree under %TEMP%, removed afterwards), so uncommitted edits here
# cannot sway it.
# Writes docs\reviews\<date>-<commit>.md with the verdict and every finding, and prints it.
#
# Exit code 0: Codex approves, or there was nothing to review. 1: findings to read. 2: the review could not
# run. 3: Codex's quota is (nearly) used up, so Codex did not review: review by hand against the specs.

param(
    [string]$Base = 'HEAD~1',
    [string]$Model = 'gpt-6-luna',
    [ValidateSet('minimal', 'low', 'medium', 'high', 'xhigh')]
    [string]$Effort = 'high',
    [ValidateRange(1, 100)]
    [int]$MaxUsed = 80,
    [switch]$Quota,
    [string[]]$Live
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
# the question goes to Codex on its standard input: as UTF-8, not Windows PowerShell's ASCII default
$OutputEncoding = New-Object Text.UTF8Encoding $false

$focus = @'
Blind review for the game's owner, who alone decides what the game should be. You get no explanation from whoever made this change, on purpose. Judge it only against the owner's requirements in openspec/specs (read the spec.md of each area the change touches, not every spec, and openspec/config.yaml for the rules agents must follow) and against the repository itself. For each requirement the change touches, decide whether it is met, not met, or cannot be judged from what you can see, and make every unmet requirement a finding. Treat each of these as blocking: a requirement or its Check scenario changed, removed or weakened without the owner; a test, check or baseline loosened, skipped, deleted or updated so that it passes; a claim in docs, specs or commit messages that no test output backs; until 1.0, anything that could make a race play differently from the original (physics, AI, timing, random streams, race state); drawing moved from the graphics card to the processor; anything in the code likely to drop the frame rate under 250 fps at 1080p fullscreen, or to add stutter or input lag. The owner paused the speed tests on 2026-12-04 ("Dont test speed atm. Just test functionality.", openspec/specs/done-and-testing, "Speed tests are paused"): judge speed from the code alone, and do not count a missing test\live.ps1 or test\perf.ps1 run, or a report saying they were not run, as a finding.
'@.Trim()
# when -Base is where an earlier review ended (Find-EarlierReview): {0} that review's file; its verdict and
# findings, Codex's own words and never the author's, follow in the question
$followUp = 'These commits follow an earlier blind review of the commits before them, {0}; its verdict and findings are under "Earlier review" below. For each of its findings, say in the summary whether these commits settle it, and make one they leave unmet a finding again.'
# one of these follows the focus, as there is live test evidence or not
$withLive = 'The latest live test results are in review-evidence\ (a folder per live test, named by when it ran: its report.md, and for each run its manifest.json, frames.json, settings.txt, the game''s out.log and err.log, and the *-gpu.png screenshots read back from the graphics card, which are what the screen showed). Judge frame rate and stutter from report.md and frames.json, and open the screenshots to judge whether what is on screen meets the specs.'
$withoutLive = 'There are no live test results for this review, so frame rate, stutter and what is on screen cannot be judged from a live run.'
# then, after $withLive, whether each run came from the build under review (Get-BuildMatch), and when one did not:
$buildIntro = 'Whether each live test run came from the build under review, from the manifest.json test\live.ps1 wrote in its folder when it started and the build-info.json build.ps1 wrote for the jar it ran:'
$buildWarning = 'Evidence that is not matched may not show the build under review: say so wherever you rely on it.'
# and when the newest attempt failed or did not go the whole way (Get-RunState):
$stateWarning = 'The newest live test attempt failed or is incomplete (above), so it shows less than a whole run: say so, judge only what it shows, and never take a part it is missing as passing.'

# What the reviewed build is made from, and what a live test's figures depend on: the game's sources and libraries,
# its data, how it is built and started, and the live test that judged it
$buildPaths = @('src', 'lib', 'data', 'build.ps1', 'madness64.ini', 'test/live.ps1')
# Test records: the checks' output kept as proof (evidence logs) and earlier reviews. Git alone tells them apart,
# with these pathspecs; they are counted for Codex, never sent as the change, and a range of nothing else is not
# reviewed.
$reviews = 'docs/reviews'
$notRecords = @('.', ':(glob,exclude)openspec/changes/**/evidence/**', ":(exclude)$reviews")
# this much of the diff goes into the question itself (about 40,000 tokens), whole files, smallest first; Codex
# reads the rest itself
$inlineLimit = 160KB
$invariant = [Globalization.CultureInfo]::InvariantCulture

function Fail($message) {
    Write-Host $message
    Write-Host 'blind review: could not run'
    exit 2
}

function Stop-QuotaUsedUp($message) {
    Write-Host $message
    Write-Host 'Review it by hand instead: a reviewer with no word from the author, against the specs only, into docs\reviews\.'
    Write-Host 'blind review: not run, Codex''s quota is (nearly) used up'
    exit 3
}

$node = Get-Command node -ErrorAction SilentlyContinue
if (-not $node) { Fail 'Node.js is not installed (https://nodejs.org, 18.18 or later).' }
# the program itself (codex.cmd on Windows), not npm's PowerShell wrapper, so arguments and the question on
# standard input reach it as they are
$codex = Get-Command codex -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $codex) { Fail 'The Codex CLI is not installed: npm install -g @openai/codex, then codex login.' }

# the plugin, found by its runner in Claude Code's plugin cache (newest version), or CODEX_COMPANION: the
# review's prompt, its output schema and the app-server client are the plugin's
$companion = $env:CODEX_COMPANION
if (-not $companion) {
    $cache = Join-Path $env:USERPROFILE '.claude\plugins\cache'
    $found = @(Get-ChildItem -Path $cache -Filter 'codex-companion.mjs' -Recurse -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match '\\codex\\[^\\]+\\scripts\\codex-companion\.mjs$' } |
        Sort-Object LastWriteTime -Descending)
    if ($found.Count -gt 0) { $companion = $found[0].FullName }
}
if (-not $companion -or -not (Test-Path $companion)) {
    Fail ('The Codex plugin for Claude Code is not installed: claude plugin marketplace add openai/codex-plugin-cc, ' +
        'then claude plugin install codex@openai-codex.')
}
$plugin = Split-Path (Split-Path $companion -Parent) -Parent
$template = Join-Path $plugin 'prompts/adversarial-review.md'
$schema = Join-Path $plugin 'schemas/review-output.schema.json'
$appServer = Join-Path $plugin 'scripts/lib/app-server.mjs'
foreach ($file in $template, $schema, $appServer) {
    if (-not (Test-Path $file)) { Fail "The Codex plugin has no $file; update it: claude plugin update codex@openai-codex." }
}

# How full Codex's usage limits are, from Codex's own app-server through the plugin's client
# (account/rateLimits/read, which uses no model tokens): text to print, the fullest limit's percentage (max),
# whether Codex says no more may be used now (full: a limit reached, or the spend cap with the plan's own use
# not allowed), and ok, false when they could not be read (text then says why).
function Get-CodexLimits {
    $js = @'
import { pathToFileURL } from 'node:url';
const timeout = new Promise((_, reject) => setTimeout(() => reject(new Error('no answer in 60 s')), 60000).unref());
let client;
try {
  const { CodexAppServerClient } = await import(pathToFileURL(process.env.BLIND_REVIEW_APP_SERVER).href);
  client = await Promise.race([CodexAppServerClient.connect(process.cwd(), { disableBroker: true }), timeout]);
  const limits = await Promise.race([client.request('account/rateLimits/read', {}), timeout]);
  process.stdout.write(JSON.stringify(limits));
} catch (error) {
  process.stdout.write(JSON.stringify({ error: String(error?.message ?? error) }));
} finally {
  await client?.close().catch(() => {});
}
'@
    $env:BLIND_REVIEW_APP_SERVER = $appServer
    try { $raw = ($js | & $node.Source --no-deprecation --input-type=module -) -join '' }
    finally { Remove-Item Env:BLIND_REVIEW_APP_SERVER -ErrorAction SilentlyContinue }
    try { $answer = $raw | ConvertFrom-Json } catch { $answer = $null }
    $why = if (-not $answer) { "no answer from Codex's app-server: $raw" } elseif ($answer.error) { [string]$answer.error }
    elseif (-not $answer.rateLimits) { 'an answer with no rateLimits' }
    if ($why) { return [pscustomobject]@{ ok = $false; text = "Codex's limits could not be read: $why"; max = 0; full = $false } }
    $limits = $answer.rateLimits
    $parts = @()
    $max = 0
    foreach ($window in @($limits.primary, $limits.secondary)) {
        if (-not $window) { continue }
        $minutes = [int]$window.windowDurationMins
        $name = switch ($minutes) {
            300 { '5-hour' }
            10080 { 'weekly' }
            default { "$minutes-minute" }
        }
        $used = [int]$window.usedPercent
        if ($used -gt $max) { $max = $used }
        $resets = if ($window.resetsAt) {
            ' (resets ' + [DateTimeOffset]::FromUnixTimeSeconds([long]$window.resetsAt).LocalDateTime.ToString('ddd d MMM HH:mm', $invariant) + ')'
        }
        $parts += "$name limit $used% used$resets"
    }
    # The workspace's spend cap stops paid use beyond the plan; while Codex still allows the plan's included use
    # (ordinaryUsageAllowed), a review runs on that, as Codex's own status line reads it
    $capped = $limits.spendControlReached -eq $true
    $full = [bool]$limits.rateLimitReachedType -or ($answer.ordinaryUsageAllowed -eq $false) -or
        ($capped -and $answer.ordinaryUsageAllowed -ne $true)
    $text = 'Codex''s limits: ' + $(if ($parts.Count -gt 0) { $parts -join ', ' } else { 'none given' }) +
        $(if ($full) { '; Codex says no more may be used now' }
          elseif ($capped) { '; the workspace''s spend cap is reached, but the plan''s included use is still allowed' })
    [pscustomobject]@{ ok = $true; text = $text; max = $max; full = $full }
}

# Whether Codex's limits leave room for a review: not when one is at -MaxUsed percent or more, or Codex says no
# more may be used; limits that could not be read are not taken as full
function Test-Room($limits) { -not $limits.full -and $limits.max -lt $MaxUsed }

# The review in docs\reviews\ that ended at $baseSha (its first line, "# Blind review of <from>..<to>"), the newest
# if there are several, when it left findings to follow up; nothing when -Base is not where an earlier review
# ended, or that review approved (a new round may start there)
function Find-EarlierReview([string]$baseSha) {
    foreach ($file in @(Get-ChildItem (Join-Path $root $reviews) -Filter '*.md' -ErrorAction SilentlyContinue | Sort-Object Name -Descending)) {
        $first = [string](Get-Content $file.FullName -TotalCount 1)
        if ($first -match '^# Blind review of \S+\.\.([0-9a-f]{7,40})\s*$' -and $baseSha.StartsWith($Matches[1])) {
            if ([IO.File]::ReadAllText($file.FullName) -notmatch '\*\*Verdict: approve\*\*') { return $file }
            return
        }
    }
}

# Whether a folder is a live test run: test\live.ps1 writes manifest.json in it before the game starts, and the
# game frames.json at the end (a run from before manifests has only that).
function Test-LiveRun([string]$folder) {
    (Test-Path (Join-Path $folder 'manifest.json')) -or (Test-Path (Join-Path $folder 'frames.json'))
}

# A live test's folder (test\live.ps1 -Out, by default %TEMP%\nfm-live\<time>): its runs, a failed one with no
# frames.json included, whether they raced split screen (manifest.json says; a run from before manifests, its
# frames.json) and when it started (the earliest manifest.json time; else when frames.json was written, else the
# folder). A run folder given on its own counts as its live test with that one run. Null if there is no run in it.
function Get-LiveTest([string]$folder) {
    if (-not (Test-Path $folder -PathType Container)) { return $null }
    $folder = (Resolve-Path $folder).Path
    $runs = @(Get-ChildItem $folder -Directory | Where-Object { Test-LiveRun $_.FullName })
    if ($runs.Count -eq 0 -and (Test-LiveRun $folder)) {
        $runs = @(Get-Item $folder)
        $folder = Split-Path $folder -Parent
    }
    if ($runs.Count -eq 0) { return $null }
    $manifests = @(foreach ($run in $runs) {
            $file = Join-Path $run.FullName 'manifest.json'
            if (Test-Path $file) { Get-Content $file -Raw | ConvertFrom-Json }
        })
    $frames = @($runs | ForEach-Object { Join-Path $_.FullName 'frames.json' } | Where-Object { Test-Path $_ })
    $split = if ($manifests.Count -gt 0) { @($manifests | Where-Object { $_.split }).Count -gt 0 }
    else { @($frames | Where-Object { (Get-Content $_ -Raw) -match '"name":\s*"split ' }).Count -gt 0 }
    $ranAt = if ($manifests.Count -gt 0) { @($manifests | ForEach-Object { [datetime]$_.time } | Sort-Object)[0] }
    elseif ($frames.Count -gt 0) { (Get-Item $frames[0]).LastWriteTime }
    else { $runs[0].LastWriteTime }
    [pscustomobject]@{
        folder = $folder
        runs = $runs
        split = $split
        ranAt = $ranAt
    }
}

# The live tests to give Codex: those named with -Live, else the newest one-player and the newest split screen
# attempt in %TEMP%\nfm-live by when it started, even one that failed (Get-RunState says how; none when there are
# none).
function Find-LiveTests {
    if ($Live) {
        return @(foreach ($folder in $Live) {
                $test = Get-LiveTest $folder
                if (-not $test) { Fail "No live test run in $folder (a folder test\live.ps1 wrote, with manifest.json or frames.json)." }
                $test
            })
    }
    $tests = @(Get-ChildItem (Join-Path ([IO.Path]::GetTempPath()) 'nfm-live') -Directory -ErrorAction SilentlyContinue |
        ForEach-Object { Get-LiveTest $_.FullName } | Where-Object { $_ } | Sort-Object ranAt -Descending)
    $onePlayer = $tests | Where-Object { -not $_.split } | Select-Object -First 1
    $splitScreen = $tests | Where-Object { $_.split } | Select-Object -First 1
    return @(@($onePlayer, $splitScreen) | Where-Object { $_ })
}

# How far a live test run got, '' when the game's test went the whole way: it wrote no frames.json (the game
# stopped or never started: its out.log and err.log say), or its out.log has no "[autotest] done" line (the test
# ran out of time or was stopped, as test\live.ps1 flags it).
function Get-RunState($run) {
    if (-not (Test-Path (Join-Path $run.FullName 'frames.json'))) {
        return 'failed: it wrote no frames.json, so it has no frame figures (its out.log and err.log say how far it got)'
    }
    $log = Join-Path $run.FullName 'out.log'
    $lines = @(if (Test-Path $log) { Get-Content $log })
    if (@($lines | Where-Object { $_ -match '^\[autotest\] (split test )?done' }).Count -gt 0) { return '' }
    $end = @($lines | Where-Object { $_ -match '^\[autotest\] .*ran out of time' } | Select-Object -Last 1)
    $how = if ($end.Count -gt 0) { 'out.log: ' + ($end[0] -replace '^\[autotest\] ', '') } else { 'out.log has no "[autotest] done" line' }
    return "is incomplete: the game's test did not go the whole way ($how), so parts it should have played may be missing"
}

# Why a commit and its uncommitted changes are not the reviewed build's ($headFull), nothing when they are: $what is
# what happened there ('madness.jar was built', 'the run started'). The same build is the reviewed commit, or one
# whose $buildPaths are the same, with none of those changed and not committed. $same gets a word on the second.
function Test-Commit([string]$what, [string]$commit, $changed, [ref]$same) {
    $short = if ($commit.Length -gt 7) { $commit.Substring(0, 7) } else { $commit }
    if (-not $commit) {
        "$what outside a git checkout, so at no commit"
    } elseif (-not (& git rev-parse --verify --quiet "$commit^{commit}")) {
        "$what at $short, a commit this repository does not have"
    } elseif ($commit -ne $headFull) {
        $differ = @(& git diff --name-only $commit $headFull -- $buildPaths)
        if ($differ.Count -gt 0) {
            $list = (($differ | Select-Object -First 5) -join ', ') + $(if ($differ.Count -gt 5) { ', ...' })
            '{0} at {1}, and {2} of the files the build and the live test come from differ from {3}: {4}' -f
            $what, $short, $differ.Count, $headSha, $list
        } else {
            $same.Value = " ($short's $($buildPaths -join ', ') are the same as $headSha's)"
        }
    }
    # git status --porcelain lines: 'XY path', or 'XY old -> new' for a rename
    $paths = @(foreach ($line in @($changed)) {
            if (-not $line) { continue }
            $path = ([string]$line).Substring(3)
            if ($path -match ' -> (.+)$') { $path = $Matches[1] }
            $path = $path.Trim('"')
            if (@($buildPaths | Where-Object { $path -eq $_ -or $path.StartsWith("$_/") }).Count -gt 0) { $path }
        })
    if ($paths.Count -gt 0) {
        "$what with uncommitted changes to " + (($paths | Select-Object -First 5) -join ', ') +
        $(if ($paths.Count -gt 5) { ', ...' })
    }
}

# Whether a live test run came from the reviewed build ($headFull), on the build's own record: build.ps1's
# build-info.json for the jar the run launched (test\live.ps1 copies it into the run's manifest.json as buildInfo)
# must describe that very jar (its SHA-256) and have been built from the reviewed build (Test-Commit); the
# checkout the run started from must be too, for its data, madness64.ini and test\live.ps1. A run with no
# manifest, or a jar with no build-info.json or another one's, is not matched. text says which, plainly.
function Get-BuildMatch($run) {
    $file = Join-Path $run.FullName 'manifest.json'
    if (-not (Test-Path $file)) {
        return [pscustomobject]@{ matches = $false
            text = 'is not matched to the build under review: it has no manifest.json, so which build it came from is unknown' }
    }
    $manifest = Get-Content $file -Raw | ConvertFrom-Json
    $info = $manifest.buildInfo
    $jar = if ($manifest.jarSha256) { ([string]$manifest.jarSha256).Substring(0, 12) } else { 'unknown' }
    $why = @()
    $same = ''
    if (-not $info) {
        $why += 'madness.jar had no build-info.json (build.ps1 writes one), so what it was built from is unknown'
    } elseif ([string]$info.jarSha256 -ne [string]$manifest.jarSha256) {
        $why += "madness.jar (sha256 $jar) is not the jar its build-info.json describes (sha256 $(([string]$info.jarSha256).Substring(0, 12)))"
    } else {
        $why += @(Test-Commit 'madness.jar was built' ([string]$info.commit) $info.changed ([ref]$same))
    }
    $runSame = ''
    $why += @(Test-Commit 'the run started' ([string]$manifest.commit) $manifest.changed ([ref]$runSame))
    if ($why.Count -gt 0) {
        return [pscustomobject]@{ matches = $false; text = 'is not matched to the build under review: ' + ($why -join '; ') }
    }
    $built = ([string]$info.commit).Substring(0, 7)
    $started = ([string]$manifest.commit).Substring(0, 7)
    $where = if ($built -eq $started) { "built and run at $built$same" } else { "built at $built$same and run at $started$runSame" }
    return [pscustomobject]@{ matches = $true
        text = ("matches the build under review: madness.jar (sha256 $jar) is the jar build.ps1 recorded, $where, with " +
            'no uncommitted changes to the files the build and the live test come from') }
}

# Copies a live test's evidence into the review's checkout: report.md, and each run's manifest.json, frames.json,
# settings.txt, the game's out.log and err.log, and the screenshots read back from the card.
function Copy-LiveEvidence($test, [string]$to) {
    New-Item -ItemType Directory -Force $to | Out-Null
    $report = Join-Path $test.folder 'report.md'
    if (Test-Path $report) { Copy-Item $report $to }
    foreach ($run in $test.runs) {
        $runTo = Join-Path $to $run.Name
        New-Item -ItemType Directory -Force $runTo | Out-Null
        foreach ($name in 'manifest.json', 'frames.json', 'settings.txt', 'out.log', 'err.log') {
            $file = Join-Path $run.FullName $name
            if (Test-Path $file) { Copy-Item $file $runTo }
        }
        Get-ChildItem $run.FullName -Filter '*-gpu.png' | Copy-Item -Destination $runTo
    }
}

# Removes the checkout made for the review; one that cannot go (a file still held) is named, never left silently.
function Remove-ReviewTree([string]$path) {
    & git -C $root worktree remove --force $path
    if (Test-Path $path) { Remove-Item -Recurse -Force $path -ErrorAction SilentlyContinue }
    & git -C $root worktree prune
    if (Test-Path $path) { Write-Host "note: the review checkout $path is still there; delete it and run git worktree prune." }
}

# The diff for the question: whole files' diffs, smallest first, as many as $inlineLimit bytes hold (text), and the
# files left out (rest), which Codex reads itself
function Split-Diff([string]$diff) {
    $files = @([regex]::Split($diff, '(?m)^(?=diff --git )') | Where-Object { $_ } |
        Sort-Object { [Text.Encoding]::UTF8.GetByteCount($_) })
    $given = @()
    $rest = @()
    $size = 0
    foreach ($file in $files) {
        $bytes = [Text.Encoding]::UTF8.GetByteCount($file)
        if ($size + $bytes -le $inlineLimit) { $given += $file; $size += $bytes }
        elseif ($file -match '^diff --git a/(.+?) b/') { $rest += ('{0} ({1:N0} KB)' -f $Matches[1], ($bytes / 1KB)) }
    }
    [pscustomobject]@{ text = ($given -join "`n"); given = $given.Count; rest = $rest }
}

# Node and git write UTF-8, which Windows PowerShell reads in the console's code page (850 here) unless told
# otherwise, garbling every character outside ASCII; a console that cannot be switched is left as it is
$consoleEncoding = [Console]::OutputEncoding
try { [Console]::OutputEncoding = New-Object Text.UTF8Encoding $false } catch { }

$tree = $null
$inTree = $false
$lastFile = $null
Push-Location $root
try {
    if ($Quota) {
        $limits = Get-CodexLimits
        Write-Host $limits.text
        if (-not $limits.ok) { exit 2 }
        if (-not (Test-Room $limits)) { Write-Host "codex quota: no room (a limit at $MaxUsed% or more, or reached)"; exit 3 }
        Write-Host "codex quota: room (every limit under $MaxUsed%)"
        exit 0
    }

    $baseSha = (& git rev-parse --verify --quiet "$Base^{commit}")
    if ($LASTEXITCODE -ne 0 -or -not $baseSha) { Fail "No commit called $Base." }
    $headFull = (& git rev-parse HEAD).Trim()
    $headSha = (& git rev-parse --short $headFull).Trim()
    $baseShort = (& git rev-parse --short $baseSha).Trim()
    if (& git status --porcelain) {
        Write-Host 'note: there are uncommitted changes; they are not reviewed.'
    }

    # what the range changes, and of it what is not a test record; a range of nothing else is not sent to Codex
    $changed = @(& git diff --name-only $baseSha $headFull).Count
    $work = @(& git diff --name-only $baseSha $headFull -- $notRecords).Count
    if ($work -eq 0) {
        Write-Host ('{0}..{1} changes {2} files, all of them test records (evidence logs, reviews): nothing for Codex to review.' -f
            $baseShort, $headSha, $changed)
        Write-Host 'blind review: nothing to review'
        exit 0
    }
    $reviewed = @(& git diff --name-only $baseSha $headFull -- $reviews).Count

    # Codex's quota first: no review is started that would use it up, or stop halfway for want of it
    $before = Get-CodexLimits
    Write-Host $before.text
    if (-not $before.ok) { Write-Host 'note: reviewing anyway.' }
    elseif (-not (Test-Room $before)) {
        Stop-QuotaUsedUp "Codex was not started: a limit is at $MaxUsed% or more, or reached (-MaxUsed)."
    }

    $earlier = Find-EarlierReview $baseSha
    $liveTests = @(Find-LiveTests)

    # a clean checkout of the head commit for Codex to read, made for this review alone
    $tree = Join-Path ([IO.Path]::GetTempPath()) ('nfm-review-' + [guid]::NewGuid().ToString('N').Substring(0, 12))
    & git worktree add --detach --quiet $tree $headFull
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $tree)) {
        $tree = $null
        Fail 'Could not make a clean checkout of HEAD to review (git worktree add).'
    }
    $lastFile = "$tree-answer.json"
    Push-Location $tree
    $inTree = $true
    $liveLines = @()
    $buildLines = @()
    $mismatch = $false
    $unfinished = $false
    foreach ($test in $liveTests) {
        $name = (Split-Path $test.folder -Leaf) + $(if ($test.split) { '-split' })
        Copy-LiveEvidence $test (Join-Path $tree "review-evidence\$name")
        $liveLines += ('- `{0}`: {1}, run {2:yyyy-MM-dd HH:mm} ({3}), in review-evidence\{4}' -f $test.folder,
            $(if ($test.split) { 'split screen' } else { 'one player' }), $test.ranAt, ($test.runs.Name -join ', '), $name)
        foreach ($run in $test.runs) {
            $match = Get-BuildMatch $run
            if (-not $match.matches) { $mismatch = $true }
            $liveLines += "  - $($run.Name) $($match.text)"
            $buildLines += "review-evidence\$name\$($run.Name) $($match.text)."
            $state = Get-RunState $run
            if ($state) {
                $unfinished = $true
                $liveLines += "  - $($run.Name) $state"
                $buildLines += "review-evidence\$name\$($run.Name) $state."
            }
        }
    }
    $reviewFocus = $focus
    if ($earlier) { $reviewFocus += ' ' + ($followUp -f "$reviews/$($earlier.Name)") }
    $reviewFocus += ' ' + $(if ($liveTests.Count -gt 0) {
            $warnings = @($(if ($mismatch) { $buildWarning }), $(if ($unfinished) { $stateWarning })) | Where-Object { $_ }
            (@($withLive, $buildIntro) + $buildLines + @($warnings)) -join ' '
        } else { $withoutLive })

    # What Codex is given: the commits, the change's files and as much of their diff as fits, all without the test
    # records, which are only counted; for a follow-up, the earlier review's verdict and findings
    $log = (& git log --format='%h %s' "$baseSha..$headFull") -join "`n"
    $stat = (& git -c core.quotepath=off diff --stat=160,110 $baseSha $headFull -- $notRecords) -join "`n"
    $diff = Split-Diff ((& git -c core.quotepath=off diff --no-color --no-ext-diff $baseSha $headFull -- $notRecords) -join "`n")
    $sections = @(
        "## Commit Log`n`n$log",
        "## Diff Stat`n`n$stat",
        ("## Test records`n`nLeft out above: {0} test records in this range, evidence logs under openspec/changes/*/evidence/ ({1}) and earlier reviews in {2}/ ({3}). They are output of the checks, not the change: open one only to check a claim that rests on it." -f
            ($changed - $work), ($changed - $work - $reviewed), $reviews, $reviewed)
    )
    if ($earlier) {
        $earlierText = [IO.File]::ReadAllText($earlier.FullName)
        $at = $earlierText.IndexOf('**Verdict')
        $sections += "## Earlier review ($reviews/$($earlier.Name))`n`n" + $(if ($at -ge 0) { $earlierText.Substring($at) } else { $earlierText })
    }
    $sections += "## Diff`n`n" + $diff.text
    if ($diff.rest.Count -gt 0) {
        $sections += ("## Not in the diff above`n`nToo big to give here; read them with git diff {0} {1} -- <file>:`n`n" -f $baseShort, $headSha) +
            ($diff.rest -join "`n")
        $guidance = 'Use the repository context below as primary evidence. The diff of the files it lists as not given you read yourself with read-only git commands before finalizing findings.'
        $given = 'the diff of {0} of them; the {1} biggest it read itself' -f $diff.given, $diff.rest.Count
    } else {
        $guidance = 'Use the repository context below as primary evidence, and read the code around a change and the specs in the checkout (the working directory) as you need them.'
        $given = 'their whole diff'
    }
    $values = @{
        TARGET_LABEL = "the commits after $baseShort up to $headSha, in a clean checkout of $headSha (the working directory)"
        USER_FOCUS = $reviewFocus
        REVIEW_COLLECTION_GUIDANCE = $guidance
        REVIEW_INPUT = $sections -join "`n`n"
    }
    # the template comes with the plugin and changes with it: one it fills with something else is not sent
    $prompt = [IO.File]::ReadAllText($template)
    $slots = @([regex]::Matches($prompt, '\{\{([A-Z_]+)\}\}') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
    if (($slots -join ',') -ne (@($values.Keys | Sort-Object) -join ',')) {
        Fail "The plugin's review prompt now asks for $($slots -join ', '), not what this script fills in; update test\blind-review.ps1."
    }
    $question = [regex]::Replace($prompt, '\{\{([A-Z_]+)\}\}',
        [Text.RegularExpressions.MatchEvaluator] { param($m) [string]$values[$m.Groups[1].Value] })

    # --ignore-user-config: not the PC's own Codex settings (its default model, plugins and MCP servers, whose tools
    # would ride along in every request); sign-in still comes from CODEX_HOME
    $arguments = @('exec', '--json', '--ignore-user-config', '--sandbox', 'read-only', '-m', $Model,
        '-c', "model_reasoning_effort=$Effort", '--output-schema', $schema, '-o', $lastFile, '-C', $tree, '-')
    Write-Host ('Codex ({0}, reasoning {1}) is reviewing {2}..{3}{4} (a few minutes)...' -f $Model, $Effort, $baseShort,
        $headSha, $(if ($earlier) { ", after $($earlier.Name)" }))
    $events = @($question | & $codex.Source @arguments)
    $exit = $LASTEXITCODE

    # codex exec --json: one event a line; the turn's tokens, the commands Codex ran, and why it stopped if it did
    $threadId = $null
    $usage = $null
    $why = $null
    $commands = 0
    $refused = 0
    foreach ($line in $events) {
        try { $entry = [string]$line | ConvertFrom-Json } catch { continue }
        switch ([string]$entry.type) {
            'thread.started' { $threadId = $entry.thread_id }
            'turn.completed' { $usage = $entry.usage }
            'turn.failed' { $why = [string]$entry.error.message }
            'error' { $why = [string]$entry.message }
            'item.completed' {
                # a command the sandbox or the approval rules refused: Codex could not read what it wanted to
                if ($entry.item.type -eq 'command_execution') {
                    $commands++
                    if ($entry.item.status -eq 'declined') { $refused++ }
                }
            }
        }
    }
    $answer = if (Test-Path $lastFile) { [IO.File]::ReadAllText($lastFile) } else { '' }
    try { $result = $answer | ConvertFrom-Json } catch { $result = $null }
    $after = Get-CodexLimits
    if (-not $result -or -not $result.verdict) {
        if (-not $why) { $why = "exit code $exit" }
        # out of quota, by Codex's own limits or by its message (a spend cap need not show in the limits)
        if (($after.ok -and -not (Test-Room $after)) -or $why -match 'usage limit|rate limit|spend cap|\b429\b|Too Many Requests') {
            Stop-QuotaUsedUp "Codex stopped without a review: $why`n$($after.text)"
        }
        Fail "Codex gave no review ($why). Is it signed in (codex login status), and may this account use $Model (-Model)?"
    }

    $tokens = if ($usage) {
        [string]::Format($invariant, 'Tokens: {0:N0} in all; input {1:N0}, of it cached {2:N0}; output {3:N0}, of it reasoning {4:N0}.',
            ([long]$usage.input_tokens + [long]$usage.output_tokens), [long]$usage.input_tokens, [long]$usage.cached_input_tokens,
            [long]$usage.output_tokens, [long]$usage.reasoning_output_tokens)
    } else { 'Tokens: Codex did not say.' }
    $lines = @(
        ('# Blind review of {0}..{1}' -f $baseShort, $headSha),
        '',
        ('{0:yyyy-MM-dd HH:mm}, Codex adversarial review against openspec\specs, run by test\blind-review.ps1 (codex exec, {1}, reasoning {2}).' -f (Get-Date), $Model, $Effort),
        ('Commits after {0} up to {1}, read from a clean checkout of {1}.' -f $baseSha, $headFull)
    )
    if ($earlier) { $lines += ('A follow-up of docs\reviews\{0}: only the commits after it were reviewed.' -f $earlier.Name) }
    $lines += ('Codex was given {0} of the {1} files changed and {2}; the other {3} are test records, counted only.' -f
        $work, $changed, $given, ($changed - $work))
    $lines += "$tokens Commands Codex ran: $commands, $refused of them refused."
    if ($before.ok) { $lines += "Before the review: $($before.text)" }
    if ($after.ok) { $lines += "After it: $($after.text)" }
    $lines += ''
    if ($liveLines.Count -gt 0) {
        $lines += @('Live test evidence given to Codex:', '') + $liveLines + ''
        if ($mismatch) {
            $lines += @("**Some of this evidence is not matched to the build under review** (above), so what it shows may not be $headSha's. Build $headSha with build.ps1, run test\live.ps1 and review again.", '')
        }
        if ($unfinished) {
            $lines += @('**The newest live test attempt failed or is incomplete** (above), so it shows less than a whole run.', '')
        }
    } else {
        $lines += @('No live test run was found (test\live.ps1 writes them to %TEMP%\nfm-live; the speed tests are paused by the owner), so Codex had no live test evidence.', '')
    }
    $lines += @(
        ('**Verdict: {0}**' -f $result.verdict),
        '',
        $result.summary,
        ''
    )
    $findings = @($result.findings)
    $lines += ('## Findings ({0})' -f $findings.Count)
    $lines += ''
    if ($findings.Count -eq 0) { $lines += 'None.'; $lines += '' }
    foreach ($f in $findings) {
        $lines += ('### {0}: {1}' -f $f.severity, $f.title)
        $lines += ''
        $lines += ('`{0}` lines {1}-{2}, confidence {3:N2}' -f $f.file, $f.line_start, $f.line_end, [double]$f.confidence)
        $lines += ''
        $lines += $f.body
        $lines += ''
        $lines += ('Recommendation: {0}' -f $f.recommendation)
        $lines += ''
    }
    $steps = @($result.next_steps)
    if ($steps.Count -gt 0) {
        $lines += '## Next steps'
        $lines += ''
        foreach ($s in $steps) { $lines += ('- {0}' -f $s) }
        $lines += ''
    }
    if ($threadId) { $lines += ('Codex session: `codex resume {0}`' -f $threadId); $lines += '' }

    $text = $lines -join "`n"
    $dir = Join-Path $root $reviews
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $file = Join-Path $dir ('{0:yyyy-MM-dd-HHmm}-{1}.md' -f (Get-Date), $headSha)
    [IO.File]::WriteAllText($file, $text, (New-Object Text.UTF8Encoding $false))

    Write-Host $text
    Write-Host ('blind review: {0}, {1} findings (docs\reviews\{2})' -f $result.verdict, $findings.Count, (Split-Path $file -Leaf))
    if ($result.verdict -eq 'approve') { exit 0 }
    exit 1
} catch {
    # anything unexpected (a copy that failed, a finding Codex shaped oddly) is "could not run", never exit 1,
    # which means findings to read
    Fail "The review stopped: $($_.Exception.Message)"
} finally {
    try { [Console]::OutputEncoding = $consoleEncoding } catch { }
    if ($inTree) { Pop-Location }
    if ($tree) { Remove-ReviewTree $tree }
    if ($lastFile -and (Test-Path $lastFile)) { Remove-Item $lastFile -Force -ErrorAction SilentlyContinue }
    Pop-Location
}
