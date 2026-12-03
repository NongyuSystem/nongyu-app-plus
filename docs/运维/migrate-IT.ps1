# Migrate D:\IT to H:\IT and leave a directory symbolic link behind.
#
# Usage (MUST run in an ELEVATED PowerShell):
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\migrate-IT.ps1 -Mode Check
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\migrate-IT.ps1 -Mode Run
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\migrate-IT.ps1 -Mode Rollback
#
# Phases: Copy -> Verify -> Swap -> Validate.
# Fail-safe: the source is never deleted by this script until you confirm manually.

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
$log    = Join-Path $logDir "migrate-$stamp.log"
$md5Log = Join-Path $logDir "hash-diff-$stamp.txt"

function Log([string]$msg) {
    $line = ('[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $msg)
    Write-Host $line
    Add-Content -Path $log -Value $line -Encoding UTF8
}

function Fail([string]$msg) {
    Log ('FAILED: ' + $msg)
    Log ('Source ' + $Source + ' is untouched. It is safe to retry.')
    exit 1
}

function Test-Admin {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    $pr = New-Object Security.Principal.WindowsPrincipal($id)
    return $pr.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
}

function Invoke-Check {
    Log '===== PRECHECK ====='

    if (-not (Test-Admin)) {
        Fail 'Administrator privileges required (symlink creation + cross-volume rename).'
    }
    Log 'Admin: yes'

    if (-not (Test-Path -LiteralPath $Source)) { Fail ('Source missing: ' + $Source) }
    if (Test-Path -LiteralPath $Target)        { Fail ('Target already exists: ' + $Target) }
    if (Test-Path -LiteralPath $SourceBak)     { Fail ('Backup name in use: ' + $SourceBak) }

    $vol = Get-Volume -DriveLetter H
    Log ('H: {0} / {1} / free {2} GB' -f $vol.FileSystem, $vol.DriveType, [math]::Round($vol.SizeRemaining / 1GB, 2))
    if ($vol.FileSystem -ne 'NTFS') { Fail ('Target volume is not NTFS: ' + $vol.FileSystem) }
    if ($vol.DriveType  -ne 'Fixed') { Fail ('Target volume is not a local fixed disk: ' + $vol.DriveType) }

    $sum = (Get-ChildItem -LiteralPath $Source -Recurse -File -Force -ErrorAction SilentlyContinue |
            Measure-Object -Property Length -Sum).Sum
    $needGB = [math]::Round($sum / 1GB, 2)
    $freeGB = [math]::Round($vol.SizeRemaining / 1GB, 2)
    Log ('Payload: {0} GB ; target free: {1} GB' -f $needGB, $freeGB)
    if ($freeGB -lt ($needGB * 1.1)) {
        Fail ('Not enough space on target. Need about {0} GB.' -f [math]::Round($needGB * 1.1, 1))
    }

    Log '===== PROCESSES THAT MAY HOLD THE SOURCE OPEN ====='
    $suspects = @('Bluestacks','HD-Player','BstkSVC','java','javaw','node','Code','Cursor','trae',
                  'Docker Desktop','docker','gradle','adb','devenv','idea64')
    foreach ($p in (Get-Process -ErrorAction SilentlyContinue | Where-Object { $suspects -contains $_.ProcessName })) {
        Log ('  PID {0}  {1}' -f $p.Id, $p.ProcessName)
    }
    Log 'Close every editor, terminal and emulator before running -Mode Run.'
    Log 'PRECHECK OK.'
}

function Invoke-Run {
    Invoke-Check
    Log '===== MIGRATION START ====='

    Log 'Phase 1/4: copying (about 97 GB / 1,000,000 files, expect 30-90 min)'
    $t0 = Get-Date
    # IMPORTANT: robocopy CANNOT copy junctions as junctions.
    #   /SL  -> junctions are followed and copied as REAL directories (doubles the file count)
    #   /XJ  -> junctions are skipped entirely
    # So we use /XJ here and recreate every junction afterwards with mklink /J.
    # A junction manifest is produced beforehand so we know exactly what to rebuild.
    $manifest = Join-Path $logDir ('junctions-' + $stamp + '.csv')
    Log ('Phase 0: scanning junctions -> ' + $manifest)
    $jrs = Get-ChildItem -LiteralPath $Source -Recurse -Force -Directory -ErrorAction SilentlyContinue |
           Where-Object { $_.LinkType -eq 'Junction' } |
           Select-Object FullName, @{n='Target';e={$_.Target}}
    $jrs | Export-Csv -LiteralPath $manifest -NoTypeInformation -Encoding UTF8
    Log ('Junctions found: ' + @($jrs).Count)

    # /COPY:DAT + /DCOPY:DAT preserve timestamps and attributes
    # /XJ  excludes junctions (they are rebuilt in step 2b)
    # robocopy exit codes below 8 mean success
    $rc = Start-Process robocopy.exe -Wait -PassThru -NoNewWindow -ArgumentList @(
        ('"' + $Source + '"'), ('"' + $Target + '"'),
        '/E', '/COPY:DAT', '/DCOPY:DAT', '/XJ', '/R:2', '/W:2',
        '/MT:16', '/NP', '/NFL', '/NDL', ('/LOG+:' + $log)
    )
    if ($rc.ExitCode -ge 8) { Fail ('robocopy failed with code ' + $rc.ExitCode + ' - see ' + $log) }
    Log ('Copy done in {0:N1} min, robocopy code {1}' -f ((Get-Date) - $t0).TotalMinutes, $rc.ExitCode)

    Log 'Phase 1b/4: recreating junctions on the target'
    $jbad = 0
    foreach ($jr in $jrs) {
        $link = $Target + $jr.FullName.Substring($Source.Length)
        $tgt  = $Target + $jr.Target.Substring($Source.Length)
        if (-not (Test-Path -LiteralPath $tgt)) {
            Log ('  SKIP (target missing): ' + $link)
            $jbad++; continue
        }
        if (Test-Path -LiteralPath $link) { Remove-Item -LiteralPath $link -Recurse -Force }
        $parent = Split-Path $link -Parent
        if (-not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
        $null = cmd /c ('mklink /J "' + $link + '" "' + $tgt + '"')
        if ($LASTEXITCODE -ne 0) { $jbad++ }
    }
    Log ('Junctions rebuilt: ' + (@($jrs).Count - $jbad) + ' / ' + @($jrs).Count)
    if ($jbad -gt 0) { Fail ('Junction rebuild failed for ' + $jbad + ' entries') }

    Log 'Phase 2/4: verifying file counts and link counts'
    $srcFiles = @(Get-ChildItem -LiteralPath $Source -Recurse -File -Force -ErrorAction SilentlyContinue).Count
    $dstFiles = @(Get-ChildItem -LiteralPath $Target -Recurse -File -Force -ErrorAction SilentlyContinue).Count
    Log ('Files: source {0} / target {1}' -f $srcFiles, $dstFiles)
    if ($srcFiles -ne $dstFiles) { Fail ('File count mismatch. Target kept at ' + $Target) }

    $srcLinks = @(Get-ChildItem -LiteralPath $Source -Recurse -Force -ErrorAction SilentlyContinue |
                  Where-Object { $_.LinkType -eq 'SymbolicLink' -or $_.LinkType -eq 'Junction' }).Count
    $dstLinks = @(Get-ChildItem -LiteralPath $Target -Recurse -Force -ErrorAction SilentlyContinue |
                  Where-Object { $_.LinkType -eq 'SymbolicLink' -or $_.LinkType -eq 'Junction' }).Count
    Log ('Links: source {0} / target {1}' -f $srcLinks, $dstLinks)
    if ($srcLinks -ne $dstLinks) { Fail ('Link count mismatch - pnpm tree may be broken. Do NOT switch.') }

    Log 'Phase 3/4: sampling 200 largest files for hash equality'
    $sample = @(Get-ChildItem -LiteralPath $Source -Recurse -File -Force -ErrorAction SilentlyContinue |
                Sort-Object Length -Descending | Select-Object -First 200)
    $bad = 0
    $i = 0
    foreach ($f in $sample) {
        $i++
        $rel     = $f.FullName.Substring($Source.Length).TrimStart('\')
        $dstPath = Join-Path $Target $rel
        if (-not (Test-Path -LiteralPath $dstPath)) {
            Add-Content $md5Log ('MISSING ' + $rel) -Encoding UTF8; $bad++; continue
        }
        $a = (Get-FileHash -LiteralPath $f.FullName -Algorithm MD5).Hash
        $b = (Get-FileHash -LiteralPath $dstPath  -Algorithm MD5).Hash
        if ($a -ne $b) { Add-Content $md5Log ('MISMATCH ' + $rel) -Encoding UTF8; $bad++ }
        if ($i % 50 -eq 0) { Log ('  compared ' + $i + '/200') }
    }
    Log ('Sampling done, mismatches: ' + $bad + ' (see ' + $md5Log + ')')
    if ($bad -gt 0) { Fail 'Hash mismatches found.' }

    Log 'Phase 4/4: swap (rename source, then create the symlink)'
    try {
        Rename-Item -LiteralPath $Source -NewName (Split-Path $SourceBak -Leaf) -ErrorAction Stop
    } catch {
        Fail ('Rename of source failed (something is still holding it): ' + $_.Exception.Message)
    }
    Log ('Source renamed to ' + $SourceBak)

    try {
        New-Item -ItemType SymbolicLink -Path $Source -Target $Target -ErrorAction Stop | Out-Null
        Log ('Symlink created: ' + $Source + ' -> ' + $Target)
    } catch {
        Log ('Symlink creation failed: ' + $_.Exception.Message)
        Rename-Item -LiteralPath $SourceBak -NewName (Split-Path $Source -Leaf) -ErrorAction SilentlyContinue
        Fail 'Rolled the source directory back.'
    }

    Log '===== VALIDATION ====='
    $item = Get-Item -LiteralPath $Source -Force
    Log ('LinkType: ' + $item.LinkType + ' ; Target: ' + ($item.Target -join ','))
    $probe = Join-Path $Source 'program'
    $ok = Test-Path -LiteralPath $probe
    Log ('Through-link access to ' + $probe + ' : ' + $ok)
    if (-not $ok) { Fail 'Symlink is not traversable. Run -Mode Rollback now.' }
    Log ('Entries under ' + $probe + ' : ' + @(Get-ChildItem -LiteralPath $probe -Force).Count)

    Log ''
    Log '===== MIGRATION SUCCEEDED ====='
    Log ('New location : ' + $Target)
    Log ('Old location : ' + $Source + '   (symbolic link)')
    Log ('Backup kept  : ' + $SourceBak)
    Log ''
    Log 'Open a few projects to verify. Only after that, delete the backup:'
    Log ('  Remove-Item -LiteralPath ''' + $SourceBak + ''' -Recurse -Force')
    Log 'If anything looks wrong, run -Mode Rollback.'
}

function Invoke-Rollback {
    Log '===== ROLLBACK ====='
    $item = Get-Item -LiteralPath $Source -Force -ErrorAction SilentlyContinue
    if ($item -and $item.LinkType -eq 'SymbolicLink') {
        Log ('Removing symlink ' + $Source)
        [System.IO.Directory]::Delete($Source, $false)
    }
    if (Test-Path -LiteralPath $SourceBak) {
        Log ('Restoring ' + $SourceBak + ' -> ' + $Source)
        Rename-Item -LiteralPath $SourceBak -NewName (Split-Path $Source -Leaf)
    }
    Log ('Rollback done. ' + $Target + ' left in place for manual inspection.')
}

switch ($Mode) {
    'Check'    { Invoke-Check }
    'Run'      { Invoke-Run }
    'Rollback' { Invoke-Rollback }
}

Log ('Log file: ' + $log)
