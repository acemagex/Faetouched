<#
.SYNOPSIS
  Updates the installed Claude Code mods from the acemagex-mods marketplace.

.DESCRIPTION
  Two steps, because one isn't enough: `plugin marketplace update` refreshes
  only the catalog, and each installed plugin then needs `plugin update`.
  Covers every plugin from the marketplace installed for this project or at
  user scope, and prints the versions before and after.

  Hooks have been seen to reload in the running session after an update;
  start a new session anyway to be sure skills, agents and commands reload.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\update-mods.ps1
#>
param([string]$Marketplace = 'acemagex-mods')
$ErrorActionPreference = 'Stop'

$root = Split-Path $PSScriptRoot -Parent
$cli = Join-Path $PSScriptRoot 'claude.ps1'
# Project-scope plugins are matched to the current folder, so run from the project root.
Push-Location $root
try {
    function Invoke-Claude { & powershell -NoProfile -ExecutionPolicy Bypass -File $cli @args }

    function Get-Installed {
        $json = (Invoke-Claude plugin list --json) -join "`n"
        if ($LASTEXITCODE) { throw 'plugin list failed' }
        # Parentheses matter: in PowerShell 5.1, ConvertFrom-Json emits a JSON array as one object.
        ($json | ConvertFrom-Json) | Where-Object {
            $_.id -like "*@$Marketplace" -and ($_.scope -eq 'user' -or $_.projectPath -eq $root)
        }
    }

    $before = @{}
    foreach ($p in Get-Installed) { $before[$p.id] = $p.version }
    if (-not $before.Count) { throw "No plugins from $Marketplace are installed for $root." }

    Invoke-Claude plugin marketplace update $Marketplace
    if ($LASTEXITCODE) { throw "marketplace update failed ($LASTEXITCODE)" }

    $failed = @()
    foreach ($id in $before.Keys | Sort-Object) {
        Invoke-Claude plugin update $id
        if ($LASTEXITCODE) { $failed += $id }
    }

    ''
    'Installed versions:'
    $changed = $false
    foreach ($p in Get-Installed | Sort-Object id) {
        $old = $before[$p.id]
        if ($old -ne $p.version) { $changed = $true; '  {0}: {1} -> {2}' -f $p.id, $old, $p.version }
        else { '  {0}: {1} (unchanged)' -f $p.id, $p.version }
    }
    if ($failed) { "Update failed for: $($failed -join ', ')"; exit 1 }
    if ($changed) { 'Start a new session to load the new versions, then check .claude/*.status.json.' }
}
finally { Pop-Location }
