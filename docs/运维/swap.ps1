# Swap only: D:\IT -> H:\IT, then leave a symlink at D:\IT.
# Assumes the copy is already complete and verified (final-sync reported match).
# Does NOT copy any data and does NOT recount 1,000,000 files.
#
# Usage (ELEVATED PowerShell, cwd must NOT be inside D:\IT):
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\swap.ps1 -Mode Check
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\swap.ps1 -Mode Run
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\swap.ps1 -Mode Rollback

param(
    [ValidateSet('Check','Run','Rollback')]
    [string]$Mode = 'Check',
    [string]$Source    = 'D:\IT',
    [string]$Target    = 'H:\IT',
    [string]$SourceBak = 'D:\IT.old'
)

$ErrorActionPreference = 'Stop'
$stamp  = Get-Date -Format 'yyyyMMdd-HHmmss'
$logDir = 'C:\IT-migrate-logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$log = Join-Path $logDir "swap-$stamp.log"

function Log([string]$m) {
    $line = ('[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m)
    Write-Host $line
    Add-Content -Path $log -Value $line -Encoding UTF8
}
function Fail([string]$m) {
    Log ('FAILED: ' + $m)
    Log ('Source ' + $Source + ' untouched. Safe to retry.')
    exit 1
}
function Test-Admin {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    (New-Object Security.Principal.WindowsPrincipal($id)).IsInRole(
        [Security.Principal.WindowsBuiltInRole]::Administrator)
}

function Invoke-Check {
    Log '===== SWAP PRECHECK ====='
    if (-not (Test-Admin)) { Fail 'Administrator privileges required.' }
    Log 'Admin: yes'
    if (-not (Test-Path -LiteralPath $Source)) { Fail ('Source missing: ' + $Source) }
    if (-not (Test-Path -LiteralPath $Target)) { Fail ('Target missing: ' + $Target) }
    if (Test-Path -LiteralPath $SourceBak)     { Fail ('Backup name in use: ' + $SourceBak) }

    $item = Get-Item -LiteralPath $Source -Force
    if ($item.LinkType -eq 'SymbolicLink') { Fail 'Source is already a symlink - swap was done before.' }

    # Quick sanity: target must contain the main subtrees
    foreach ($must in @('program')) {
        if (-not (Test-Path -LiteralPath (Join-Path $Target $must))) {
            Fail ('Target missing expected subdirectory: ' + $must)
        }
    }
    Log ('Target looks complete (has ' + ($must -join ',') + ')')

    Log 'This will:'
    Log ('  1. rename ' + $Source + '  -> ' + $SourceBak)
    Log ('  2. create symlink ' + $Source + ' -> ' + $Target)
    Log 'Any program with an open handle inside the source will block step 1.'
}

function Invoke-Run {
    Invoke-Check

    Log 'Step 1/3: renaming source out of the way'
    try {
        Rename-Item -LiteralPath $Source -NewName (Split-Path $SourceBak -Leaf) -ErrorAction Stop
    } catch {
        Fail ('Rename failed (a process still holds the directory): ' + $_.Exception.Message)
    }
    Log ('Renamed to ' + $SourceBak)

    Log 'Step 2/3: creating the symlink'
    try {
        New-Item -ItemType SymbolicLink -Path $Source -Target $Target -ErrorAction Stop | Out-Null
        Log ('Created: ' + $Source + ' -> ' + $Target)
    } catch {
        Log ('Symlink failed: ' + $_.Exception.Message + ' - rolling back')
        Rename-Item -LiteralPath $SourceBak -NewName (Split-Path $Source -Leaf) -ErrorAction SilentlyContinue
        Fail 'Rolled back.'
    }

    Log 'Step 3/3: validating'
    $link = Get-Item -LiteralPath $Source -Force
    Log ('LinkType: ' + $link.LinkType + ' ; Target: ' + ($link.Target -join ','))
    $probe = Join-Path $Source 'program'
    if (-not (Test-Path -LiteralPath $probe)) {
        Fail 'Symlink is not traversable. Run -Mode Rollback immediately.'
    }
    Log ('Traversal OK. Entries under ' + $probe + ': ' + @(Get-ChildItem -LiteralPath $probe -Force).Count)

    Log ''
    Log '===== SWAP SUCCEEDED ====='
    Log ('D:\IT is now a symlink to ' + $Target)
    Log ('Old data preserved at ' + $SourceBak + ' (delete manually after verifying)')
    Log ('Free space on C: and D: check done separately.')
    Log ('Log: ' + $log)
}

function Invoke-Rollback {
    Log '===== ROLLBACK ====='
    $item = Get-Item -LiteralPath $Source -Force -ErrorAction SilentlyContinue
    if ($item -and $item.LinkType -eq 'SymbolicLink') {
        Log ('Deleting symlink ' + $Source + ' (link only, target untouched)')
        [System.IO.Directory]::Delete($Source, $false)
    }
    if (Test-Path -LiteralPath $SourceBak) {
        Log ('Restoring ' + $SourceBak + ' -> ' + $Source)
        Rename-Item -LiteralPath $SourceBak -NewName (Split-Path $Source -Leaf)
    }
    Log ('Rollback done. ' + $Target + ' kept for inspection.')
}

switch ($Mode) {
    'Check'    { Invoke-Check }
    'Run'      { Invoke-Run }
    'Rollback' { Invoke-Rollback }
}
