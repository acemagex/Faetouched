# CPU sampler for prototypes/unium-bench/run.js (B-109). Every 2 s prints one line:
#   <unix ms> <name>=<CPU seconds>;<name>=<CPU seconds>;...
# One entry per headless server, named by its slot (tools/headless-test.js starts every server with
# -Dfaetouched.slot=<slot>, B-143: pack-1, pack-2, pack-3, bare, or none), and one entry "other" summing every other
# java or javaw process (Gradle builds, the game). run.js picks its own slot's entry as the server and treats the
# other slots' entries as overlapping servers. Runs until killed. Reads only; writes nothing but stdout.

while ($true) {
    $ms = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    $slotOf = @{}
    try {
        foreach ($c in @(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction Stop)) {
            if ($c.CommandLine -match '-Dfaetouched\.slot=([A-Za-z0-9-]+)') { $slotOf[[int]$c.ProcessId] = $Matches[1] }
            # A server from a copy of headless-test.js older than the slots has no marker: still a server.
            elseif ($c.CommandLine -match 'nogui') { $slotOf[[int]$c.ProcessId] = "unmarked-$($c.ProcessId)" }
        }
    } catch { }
    $sums = @{}
    $other = 0.0
    foreach ($p in @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue)) {
        $cpu = 0.0
        if ($null -ne $p.CPU) { $cpu = [double]$p.CPU }
        if ($slotOf.ContainsKey($p.Id)) {
            $name = $slotOf[$p.Id]
            if ($sums.ContainsKey($name)) { $sums[$name] += $cpu } else { $sums[$name] = $cpu }
        } else { $other += $cpu }
    }
    $parts = @()
    foreach ($k in ($sums.Keys | Sort-Object)) { $parts += ("{0}={1}" -f $k, [math]::Round($sums[$k], 2)) }
    $parts += ("other={0}" -f [math]::Round($other, 2))
    Write-Output ("{0} {1}" -f $ms, ($parts -join ';'))
    Start-Sleep -Seconds 2
}
