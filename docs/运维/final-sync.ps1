# Final incremental sync: catch files created/modified after the first copy.
# Does NOT touch junctions (/XJ). Fast: robocopy skips identical files.
#
# Usage (elevated PowerShell, cwd must NOT be inside D:\IT):
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\final-sync.ps1 -Mode DryRun
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\final-sync.ps1 -Mode Run

param(
    [ValidateSet('DryRun','Run')]
    [string]$Mode = 'DryRun',
    [string]$Source = 'D:\IT',
    [string]$Target = 'H:\IT'
)

$ErrorActionPreference = 'Stop'
$stamp  = Get-Date -Format 'yyyyMMdd-HHmmss'
$logDir = 'C:\IT-migrate-logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$log = Join-Path $logDir "finalsync-$stamp.log"

function Log([string]$m) {
    $line = ('[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m)
    Write-Host $line
    Add-Content -Path $log -Value $line -Encoding UTF8
}

Log ('Mode: ' + $Mode)

# /L  = list only (dry run), omit for real run
# /XJ = skip junctions; they are already rebuilt on the target and must NOT be
#       followed (following them would re-expand them, which is the earlier bug)
# /MIR is deliberately NOT used: it could delete junctions on the target.
$args = @(
    ('"' + $Source + '"'), ('"' + $Target + '"'),
    '/E', '/COPY:DAT', '/DCOPY:DAT', '/XJ', '/R:2', '/W:2',
    '/MT:16', '/NP', '/NDL', '/NJH', '/NJS'
)
if ($Mode -eq 'DryRun') { $args += '/L' }
$args += ('/LOG+:' + $log)

$rc = Start-Process robocopy.exe -Wait -PassThru -NoNewWindow -ArgumentList $args
Log ('robocopy exit code: ' + $rc.ExitCode)
if ($rc.ExitCode -ge 8) { throw ('robocopy failed: ' + $rc.ExitCode) }

if ($Mode -eq 'DryRun') {
    Log 'Dry run finished - see the log for what WOULD be copied.'
    Log ('Log: ' + $log)
    exit 0
}

Log 'Recounting files'
$src = @(Get-ChildItem -LiteralPath $Source -Recurse -File -Force -ErrorAction SilentlyContinue).Count
$dst = @(Get-ChildItem -LiteralPath $Target -Recurse -File -Force -ErrorAction SilentlyContinue).Count
Log ('Source files: ' + $src)
Log ('Target files: ' + $dst)
if ($src -ne $dst) {
    Log 'COUNT MISMATCH - do NOT switch. Investigate first.'
    exit 1
}
Log 'Counts match. Ready for the swap step.'
Log ('Log: ' + $log)
