<#
.SYNOPSIS
  Positive and negative controls for secret-scan.ps1, in a throwaway repository.
  Fake secrets are generated at run time, so none are ever committed.
#>
$ErrorActionPreference = 'Stop'
$scanner = Join-Path $PSScriptRoot 'secret-scan.ps1'
$git = (Get-Command git -ErrorAction SilentlyContinue).Source
if (-not $git) { $git = 'C:\Program Files\Git\cmd\git.exe' }
$repo = Join-Path (Split-Path $PSScriptRoot) ("local/temp/scan-test-" + [guid]::NewGuid().ToString('N').Substring(0, 8))
New-Item -ItemType Directory $repo | Out-Null
$savedCeiling = $env:GIT_CEILING_DIRECTORIES
Push-Location $repo
$failures = 0
function Test-Scan([string]$name, [int]$expect, [string[]]$scanArgs = @('-Staged')) {
    & powershell -NoProfile -ExecutionPolicy Bypass -File $scanner @scanArgs | Out-Null
    $got = $LASTEXITCODE
    if ($got -ne $expect) { "FAIL: ${name}: exit $got, expected $expect"; $script:failures++ } else { "ok: $name" }
}
try {
    & $git init -q
    & $git config user.email 'test@example.com'
    & $git config user.name 'test'
    $rand = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 40 | ForEach-Object { [char]$_ })
    $cases = @(
        @{ name = 'labelled'; text = "{`"auth`": `"$($rand.Substring(0, 30))`"}"; expect = 1 },
        @{ name = 'github format'; text = "token ghp_$rand"; expect = 1 },
        @{ name = 'unlabelled random'; text = "key = $rand"; expect = 1 },
        @{ name = 'clean config'; text = "enabled = true`nshaderPack = ComplementaryReimagined_r5.6.1.zip`nshowStressInfoInTooltips = false"; expect = 0 },
        @{ name = 'sha1 hash'; text = "hash = 'c06111569e30af58d1cec4b4ee4b545f0021172a'"; expect = 0 },
        @{ name = 'secret at the end of a 2 MB file'; text = ('x' * 2MB) + "`ntoken = ghp_$rand"; expect = 1 },
        @{ name = 'file over 10 MB fails closed'; text = ('y ' * 6MB); expect = 1 }
    )
    foreach ($c in $cases) {
        [IO.File]::WriteAllText((Join-Path $repo 'f.txt'), $c.text)
        & $git add f.txt
        Test-Scan $c.name $c.expect
    }
    & $git rm -q --cached f.txt

    # A staged deletion has nothing to scan.
    [IO.File]::WriteAllText((Join-Path $repo 'd.txt'), 'clean')
    & $git add d.txt
    & $git commit -q -m d
    & $git rm -q d.txt
    Test-Scan 'a staged deletion is skipped' 0
    & $git reset -q

    # Staged content git can't read (its object is gone) fails closed.
    [IO.File]::WriteAllText((Join-Path $repo 'u.txt'), 'plain text')
    & $git add u.txt
    $sha = (& $git rev-parse ':u.txt').Trim()
    $object = Join-Path $repo ".git/objects/$($sha.Substring(0, 2))/$($sha.Substring(2))"
    Move-Item -LiteralPath $object -Destination "$object.gone"
    Test-Scan 'unreadable staged content fails closed' 1
    Move-Item -LiteralPath "$object.gone" -Destination $object
    & $git rm -q --cached u.txt

    # Outside a repository git can't list anything: fail closed, not "OK".
    # The ceiling stops git from finding the test repository above.
    $outside = Join-Path $repo 'outside'
    New-Item -ItemType Directory $outside | Out-Null
    $env:GIT_CEILING_DIRECTORIES = (& $git rev-parse --show-toplevel).Trim()
    Push-Location $outside
    Test-Scan 'outside a repository (-Staged) fails closed' 1
    Test-Scan 'outside a repository (all files) fails closed' 1 @()
    Pop-Location
} finally {
    $env:GIT_CEILING_DIRECTORIES = $savedCeiling
    Pop-Location
    Remove-Item -Recurse -Force $repo
}
if ($failures) { exit 1 }
'secret scan controls OK'
