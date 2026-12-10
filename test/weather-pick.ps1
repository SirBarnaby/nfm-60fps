# The stage select's weather pick (openspec\specs\weather, "The weather is picked in the stage select"),
# played in two hidden test runs. The first presses up and down on the keyboard, on a made-up game
# controller's d-pad and by clicking the weather's arrows, and left and right on the keyboard and the
# d-pad: each press must step the weather (up and down) or the stage (left and right) alone, and the race
# is run in the weather picked. The second starts the game again: its stage select must open with that
# weather, step round past Dry and back, and race in it.
#
#   .\test\weather-pick.ps1                     (about three minutes)
#   .\test\weather-pick.ps1 -Out C:\somewhere   where the runs go (default: out\weather-pick)
#
# Both runs keep what they save in a throwaway file of their own (-Dnfm.autotest.cookies), deleted at the
# end, never in your settings. No window shows and no sound plays; the made-up controller is the only one
# they read, so a controller on the desk neither drives them nor shakes. Each run's folder has a screenshot
# after each press (NN-stageselect-weather-K.png) and the console (out.log).
#
# Exit code 0: every press did what it should and the weather was kept. 1: not (the lines say what).
# 2: a run could not be made. Build first with build.ps1: this uses madness.jar and the runtime it makes.

param([string]$Out)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$java = Join-Path $root 'runtime\bin\java.exe'
$jar = Join-Path $root 'madness.jar'
if (-not (Test-Path $java) -or -not (Test-Path $jar)) {
    Write-Host 'madness.jar or runtime\ is missing: run build.ps1 first.'
    exit 2
}
if (-not $Out) { $Out = Join-Path $root 'out\weather-pick' }
$throwaway = Join-Path ([System.IO.Path]::GetTempPath()) "nfm-weather-pick-$PID"
$cookies = Join-Path $throwaway 'cookies.radq'
$esc = [char]27

# every kind of press, from Dry on stage 1 to Snow on stage 1 (up from Dry goes round to Snow)
$firstPicks = 'down,right,padup,paddown,padright,left,padleft,clickdown,clickup,up,up'
$againPicks = 'down,up'

# One hidden run with these presses; its weather lines, the console's colours taken off.
function Invoke-Run([string]$name, [string]$picks) {
    $dir = Join-Path $Out $name
    if (Test-Path $dir) { Remove-Item -Recurse -Force $dir }
    New-Item -ItemType Directory -Force $dir | Out-Null
    $arguments = @('--enable-native-access=ALL-UNNAMED', "-Dnfm.autotest=$dir", "-Dnfm.autotest.weatherpick=$picks",
        "-Dnfm.autotest.cookies=$cookies", '-Dnfm.gamepad=on', '-Dnfm.gamepad.test=true', '-jar', $jar)
    $p = Start-Process $java -ArgumentList $arguments -WorkingDirectory $root -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput "$dir\out.log" -RedirectStandardError "$dir\err.log"
    $null = $p.Handle # kept, so the exit code can be read once it is gone
    if (-not $p.WaitForExit(6 * 60 * 1000)) {
        $p.Kill()
        $p.WaitForExit(10000) | Out-Null
        Write-Host "[weather pick] the $name run went on for 6 minutes and was stopped"
    }
    Write-Host "[weather pick] $name run (exit code $($p.ExitCode)): $picks"
    $lines = @(Get-Content "$dir\out.log" | ForEach-Object { $_ -replace "$esc\[[0-9;]*m", '' } |
        Where-Object { $_ -match '\[autotest\] (stage select opened|after |weather pick)|\[extras\] weather:' } |
        ForEach-Object { $_ -replace '^.*?(\[autotest\]|\[extras\])', '$1' })
    $lines | ForEach-Object { Write-Host "  $_" }
    return , $lines
}

# The weather a run's stage select ended on ('' if it did not get that far), and whether the race was run in it.
function Get-Picked([string[]]$lines) {
    $last = @($lines | Where-Object { $_ -match '^\[autotest\] (after |stage select opened)' }) | Select-Object -Last 1
    # the line ends with the time of day picked (", day" or ", night", night mode of 2026-12-10)
    if ($last -notmatch 'weather ([^,]+)(, (day|night))?$') { return '' }
    return $Matches[1]
}

function Test-Raced([string[]]$lines, [string]$weather) {
    # the race names the Weather setting's value: Off where the stage select says Dry
    $setting = if ($weather -eq 'Dry') { 'Off' } else { $weather }
    if ($setting -eq 'Off') { return -not ($lines -match '^\[extras\] weather:') }
    return [bool]($lines -match "^\[extras\] weather: $([regex]::Escape($setting)) on stage")
}

$faults = @()
try {
    $first = Invoke-Run 'first' $firstPicks
    $again = Invoke-Run 'again' $againPicks
} catch {
    Write-Host "[weather pick] a run could not be made: $_"
    exit 2
} finally {
    Remove-Item -Recurse -Force $throwaway -ErrorAction SilentlyContinue
}

$picked = Get-Picked $first
foreach ($run in @(@{ name = 'first'; lines = $first }, @{ name = 'again'; lines = $again })) {
    $ok = @($run.lines -match '^\[autotest\] weather pick: ok')
    if ($ok.Count -eq 0) {
        $said = @($run.lines -match '^\[autotest\] weather pick:') | Select-Object -First 1
        $faults += "the $($run.name) run's presses: $(if ($said) { $said } else { 'it never got through the stage select' })"
    }
    $weather = Get-Picked $run.lines
    if ($weather -and -not (Test-Raced $run.lines $weather)) {
        $faults += "the $($run.name) run's race was not run in $weather"
    }
}
$opened = @($again -match '^\[autotest\] stage select opened:') | Select-Object -First 1
if (-not $picked) {
    $faults += 'the first run picked no weather'
} elseif ($opened -notmatch ('weather ' + [regex]::Escape($picked) + '(, (day|night))?$')) {
    $faults += "the weather was not kept: the first run picked $picked, then $(if ($opened) { $opened } else { 'the stage select never opened' })"
}

if ($faults.Count -gt 0) {
    $faults | ForEach-Object { Write-Host "[weather pick] $_" }
    Write-Host 'weather pick: FAILED'
    exit 1
}
Write-Host "weather pick: passed (every press stepped the weather or the stage alone, $picked kept after a restart)"
exit 0
