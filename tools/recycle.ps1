<#
.SYNOPSIS
  Moves files or folders to the Windows Recycle Bin instead of deleting them.

.DESCRIPTION
  The project's only sanctioned way to delete things: everything stays
  recoverable from the Recycle Bin until the author empties it.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\recycle.ps1 minecraft\kubejs\old_script.js
#>
param([Parameter(Mandatory = $true, ValueFromRemainingArguments = $true)][string[]]$Paths)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName Microsoft.VisualBasic
$fs = [Microsoft.VisualBasic.FileIO.FileSystem]
$ui = [Microsoft.VisualBasic.FileIO.UIOption]::OnlyErrorDialogs
$bin = [Microsoft.VisualBasic.FileIO.RecycleOption]::SendToRecycleBin

foreach ($p in $Paths) {
    $full = (Resolve-Path -LiteralPath $p).Path
    if (Test-Path -LiteralPath $full -PathType Container) {
        $fs::DeleteDirectory($full, $ui, $bin)
    } else {
        $fs::DeleteFile($full, $ui, $bin)
    }
    "Recycled: $full"
}
