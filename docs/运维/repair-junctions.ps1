# Repair junctions that robocopy expanded into real directories.
# Runs WITHOUT re-copying any data: it deletes the expanded duplicates and
# recreates each junction pointing at the migrated location on the target.
#
# Usage (elevated PowerShell, cwd must NOT be inside D:\IT):
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\repair-junctions.ps1 -Mode DryRun
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\repair-junctions.ps1 -Mode Run

param(
    [ValidateSet('DryRun','Run')]
    [string]$Mode = 'DryRun',
    [string]$Csv       = "$env:TEMP\it-junctions.csv",
    [string]$SourceOld = 'D:\IT',
    [string]$Target    = 'H:\IT'
)

$ErrorActionPreference = 'Stop'
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$logDir = 'C:\IT-migrate-logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$log = Join-Path $logDir "repair-$stamp.log"

function Log([string]$m) {
    $line = ('[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m)
    Write-Host $line
    Add-Content -Path $log -Value $line -Encoding UTF8
}

if (-not (Test-Path $Csv)) { throw "Junction manifest not found: $Csv" }
$rows = Import-Csv $Csv -Encoding UTF8
Log ('Loaded {0} junction records' -f $rows.Count)

# Build the plan: for each junction, compute the migrated (target-side) link path
# and the migrated target path.
$plan = foreach ($r in $rows) {
    $srcLink = $r.FullName
    $srcTgt  = $r.Target
    if (-not $srcLink.StartsWith($SourceOld)) { continue }
    if (-not $srcTgt)  { Log ('SKIP (no target): ' + $srcLink); continue }
    if (-not $srcTgt.StartsWith($SourceOld)) {
        # Link points outside the migrated tree (e.g. another drive). Keep as-is.
        Log ('SKIP (external target): ' + $srcLink + ' -> ' + $srcTgt)
        continue
    }
    [PSCustomObject]@{
        LinkPath   = $Target + $srcLink.Substring($SourceOld.Length)
        TargetPath = $Target + $srcTgt.Substring($SourceOld.Length)
    }
}

Log ('Planned repairs: {0}' -f @($plan).Count)

$ok = 0; $skip = 0; $fail = 0
$i = 0
foreach ($p in $plan) {
    $i++
    $link = $p.LinkPath
    $tgt  = $p.TargetPath

    if (-not (Test-Path -LiteralPath $tgt)) {
        Log ('FAIL (target missing on H): ' + $link + ' -> ' + $tgt)
        $fail++; continue
    }

    $existing = Get-Item -LiteralPath $link -Force -ErrorAction SilentlyContinue
    if ($existing -and $existing.LinkType -eq 'Junction') {
        $skip++; continue   # already correct
    }

    if ($Mode -eq 'DryRun') {
        if ($i -le 10) { Log ('WOULD repair: ' + $link) }
        $ok++; continue
    }

    try {
        # Remove the wrongly expanded real directory / package copy.
        # This is safe: the authoritative files live under .pnpm, which is
        # itself a real directory in the migrated tree.
        if ($existing) {
            Remove-Item -LiteralPath $link -Recurse -Force -ErrorAction Stop
        }
        $parent = Split-Path $link -Parent
        if (-not (Test-Path -LiteralPath $parent)) {
            New-Item -ItemType Directory -Force -Path $parent | Out-Null
        }
        # /J creates a directory junction; cmd needs the raw path.
        $out = cmd /c ('mklink /J "' + $link + '" "' + $tgt + '"') 2>&1
        if ($LASTEXITCODE -ne 0) { throw ($out -join ' ') }
        $ok++
    } catch {
        Log ('FAIL: ' + $link + ' :: ' + $_.Exception.Message)
        $fail++
    }

    if ($i % 500 -eq 0) { Log ('  progress {0}/{1}  ok={2} fail={3}' -f $i, @($plan).Count, $ok, $fail) }
}

Log ('DONE. repaired/simulated={0} already-ok={1} failed={2}' -f $ok, $skip, $fail)
Log ('Log: ' + $log)
if ($fail -gt 0) { exit 1 }
