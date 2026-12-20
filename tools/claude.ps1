<#
.SYNOPSIS
  Runs the Claude Code CLI that ships with the Claude desktop app (the newest
  installed version), so docs never need a version-specific path.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\claude.ps1 plugin list
#>
# The Store (MSIX) build of the app keeps it under LOCALAPPDATA\Claude-Data\claude_<id>.
$exe = Get-ChildItem "$env:APPDATA\Claude\claude-code\*\*\claude.exe", "$env:LOCALAPPDATA\Claude-Data\*\claude-code\*\*\claude.exe" -ErrorAction SilentlyContinue |
    Sort-Object { [version]($_.Directory.Parent.Name -replace '[^\d.]', '') } -Descending |
    Select-Object -First 1
if (-not $exe) { $cmd = Get-Command claude -ErrorAction SilentlyContinue; if ($cmd) { $exe = $cmd.Source } }
if (-not $exe) { Write-Error 'Claude Code CLI not found. Is the Claude desktop app installed?'; exit 1 }
# The CLI needs git on PATH for marketplaces; make sure a fresh PATH is used.
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
& $exe @args
exit $LASTEXITCODE
