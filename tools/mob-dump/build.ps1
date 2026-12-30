<#
.SYNOPSIS
  Builds the Faetouched mob dump mod (B-042) with Prism's bundled JDK, and
  installs or removes it.

.DESCRIPTION
  Compiles tools\mob-dump\src against the game's own jars (Mojang names, as
  NeoForge 1.21.1 runs them) and packs tools\mob-dump\build\faetouched-mobdump.jar.
  The jar is a one-off tool: install it for a dump run, then remove it. It never
  stays in the pack (no .index file, no modlist or dump refresh).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\mob-dump\build.ps1
  powershell -ExecutionPolicy Bypass -File tools\mob-dump\build.ps1 -Install
  powershell -ExecutionPolicy Bypass -File tools\mob-dump\build.ps1 -Remove
#>
param([switch]$Install, [switch]$Remove)
$ErrorActionPreference = 'Stop'

$here = $PSScriptRoot
$repo = (Resolve-Path (Join-Path $here '..\..')).Path
$mods = Join-Path $repo 'minecraft\mods'
$installed = Join-Path $mods 'faetouched-mobdump.jar'

if ($Remove) {
    if (Test-Path -LiteralPath $installed) {
        & powershell -ExecutionPolicy Bypass -File (Join-Path $repo 'tools\recycle.ps1') $installed
        if ($LASTEXITCODE -ne 0) { throw "recycle.ps1 failed ($LASTEXITCODE)" }
        Write-Output "Removed $installed (to the Recycle Bin)."
    } else {
        Write-Output "Not installed: $installed"
    }
    exit 0
}

# Prism's data folder, found as tools/prism-data.js finds it.
$prism = if ($env:PRISMLAUNCHER_DATA_DIR) { $env:PRISMLAUNCHER_DATA_DIR } else { Join-Path $env:APPDATA 'PrismLauncher' } # prism-data: ok
$jdk = Join-Path $prism 'java\java-runtime-delta\bin'
$javac = Join-Path $jdk 'javac.exe'
$jarExe = Join-Path $jdk 'jar.exe'
foreach ($t in @($javac, $jarExe)) { if (-not (Test-Path -LiteralPath $t)) { throw "Missing $t (Prism's bundled Java runtime)" } }

# The classpath from Prism's metadata for this instance's versions (classpath.js says why).
$jars = & node (Join-Path $here 'classpath.js')
if ($LASTEXITCODE -ne 0) { throw "classpath.js failed ($LASTEXITCODE)" }
$cp = ($jars | Where-Object { $_ }) -join ';'

$build = Join-Path $here 'build'
$classes = Join-Path $build 'classes'
New-Item -ItemType Directory -Force $classes | Out-Null
$sources = Get-ChildItem -LiteralPath (Join-Path $here 'src') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$argFile = Join-Path $build 'javac.args'
# An argument file keeps the long classpath off the command line.
$lines = @('-encoding', 'UTF-8', '--release', '21', '-nowarn', '-d', ('"' + $classes.Replace('\', '/') + '"'), '-cp', ('"' + $cp.Replace('\', '/') + '"')) + ($sources | ForEach-Object { '"' + $_.Replace('\', '/') + '"' })
[IO.File]::WriteAllLines($argFile, $lines)
& $javac "@$argFile"
if ($LASTEXITCODE -ne 0) { throw "javac failed ($LASTEXITCODE)" }

$meta = Join-Path $classes 'META-INF'
New-Item -ItemType Directory -Force $meta | Out-Null
Copy-Item -LiteralPath (Join-Path $here 'neoforge.mods.toml') -Destination (Join-Path $meta 'neoforge.mods.toml') -Force

$out = Join-Path $build 'faetouched-mobdump.jar'
& $jarExe --create --file $out -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed ($LASTEXITCODE)" }
Write-Output "Built $out"

if ($Install) {
    Copy-Item -LiteralPath $out -Destination $installed -Force
    Write-Output "Installed $installed. Start the game, open a world, run /mobdump; then build.ps1 -Remove."
}
