# B-109 diagnosis: waits for the scratch server's JVM (a java.exe whose command line holds "nogui"), starts a flight
# recording in it as early as the attach works (dumped when the JVM exits), and every -Every seconds saves each
# thread's CPU time (the header lines of jcmd Thread.print) and the code cache state, until the JVM exits.
# Run it beside run.js, one server at a time. It writes only into -Out.
#   powershell -File watch-server.ps1 -Out <dir> -Slot <slot> [-Jfc <settings .jfc>] [-Every 10] [-WaitMinutes 10]
# A settings file with every compilation recorded:
#   jfr configure --input profile --output b109.jfc jdk.Compilation#threshold=0ms jdk.OldObjectSample#enabled=false
# -Slot (required since the headless slots, B-143): the slot of the server to watch (pack-1, pack-2, pack-3), matched
# against the server's -Dfaetouched.slot=<slot> marker, so it never attaches to another session's server.
param([Parameter(Mandatory = $true)][string]$Out, [Parameter(Mandatory = $true)][string]$Slot, [string]$Jfc = 'profile', [int]$Every = 10, [int]$WaitMinutes = 10)
$marker = '-Dfaetouched\.slot=' + [regex]::Escape($Slot) + '(\s|$)'
$jcmd = Join-Path $env:APPDATA 'PrismLauncher\java\java-runtime-delta\bin\jcmd.exe'
New-Item -ItemType Directory -Force $Out | Out-Null
$log = Join-Path $Out 'watch.log'
function Write-Note([string]$t) { Add-Content -Path $log -Value ("{0} {1}" -f (Get-Date).ToUniversalTime().ToString('o'), $t) -Encoding utf8 }
$deadline = (Get-Date).AddMinutes($WaitMinutes)
$proc = $null
while (-not $proc -and (Get-Date) -lt $deadline) {
  $proc = Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'nogui' -and $_.CommandLine -match $marker } | Select-Object -First 1
  if (-not $proc) { Start-Sleep -Milliseconds 500 }
}
if (-not $proc) { Write-Note 'no server JVM appeared'; exit 1 }
$serverPid = $proc.ProcessId
Write-Note "server JVM pid $serverPid"
$jfr = Join-Path $Out 'rec.jfr'
$started = $false
for ($i = 0; $i -lt 120 -and -not $started; $i++) {
  $r = & $jcmd $serverPid JFR.start name=b109 "settings=$Jfc" "filename=$jfr" dumponexit=true maxsize=4g 2>&1 | Out-String
  if ($r -match 'Started recording') { $started = $true; Write-Note ("JFR started after {0} tries: {1}" -f ($i + 1), ($r -replace '\s+', ' ')) }
  else { Start-Sleep -Milliseconds 500 }
}
if (-not $started) { Write-Note "JFR did not start: $r" }
$t0 = Get-Date
while (Get-Process -Id $serverPid -ErrorAction SilentlyContinue) {
  $s = [int]((Get-Date) - $t0).TotalSeconds
  $stamp = (Get-Date).ToUniversalTime().ToString('o')
  $th = & $jcmd $serverPid Thread.print 2>&1
  $heads = @($th | Where-Object { $_ -match '^"' })
  if ($heads.Count) { Set-Content -Path (Join-Path $Out ("threads-{0:D4}.txt" -f $s)) -Value (@("# $stamp") + $heads) -Encoding utf8 }
  $cc = & $jcmd $serverPid Compiler.codecache 2>&1 | Out-String
  Add-Content -Path (Join-Path $Out 'codecache.txt') -Value "# $stamp t=$s`n$cc" -Encoding utf8
  Start-Sleep -Seconds $Every
}
Write-Note 'server JVM exited'