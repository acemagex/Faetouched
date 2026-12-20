# Asks the author before a long, CPU-heavy run (the gas stub control) and waits for a click: a small window that stays
# on top until answered, so the run starts only when the author is ready. Exit code: 0 = start now (full speed),
# 2 = start light (fewer workers, the machine stays usable), 1 = not now (cancel), 3 = the window couldn't be shown.
# The caller decides the worker counts; this script only shows the choice.
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File tools\ask-start.ps1 -Title "..." -Message "..." `
#          [-FullLabel "Start now"] [-LightLabel "Start light"]
param(
  [Parameter(Mandatory = $true)][string]$Title,
  [Parameter(Mandatory = $true)][string]$Message,
  [string]$FullLabel = 'Start now',
  [string]$LightLabel = 'Start light'
)

try {
  Add-Type -AssemblyName System.Windows.Forms
  Add-Type -AssemblyName System.Drawing
  [System.Windows.Forms.Application]::EnableVisualStyles()

  $form = New-Object System.Windows.Forms.Form
  $form.Text = $Title
  $form.TopMost = $true
  $form.ShowInTaskbar = $true
  $form.FormBorderStyle = 'FixedDialog'
  $form.MaximizeBox = $false
  $form.MinimizeBox = $true
  $form.StartPosition = 'CenterScreen'
  $form.Font = New-Object System.Drawing.Font('Segoe UI', 10)
  $form.ClientSize = New-Object System.Drawing.Size(520, 210)

  $label = New-Object System.Windows.Forms.Label
  $label.Text = $Message
  $label.Location = New-Object System.Drawing.Point(16, 14)
  $label.Size = New-Object System.Drawing.Size(488, 130)
  $form.Controls.Add($label)

  # The choice lives on the form's Tag: a click handler made with GetNewClosure gets its own module scope, where
  # $script: would not reach this script. Closing the window any other way counts as "not now".
  # Only a mouse click counts (2026-11-22): the first version answered "start now" with no click the author saw. A
  # focused WinForms button is "clicked" by Enter or Space, and the window took focus (Activate) while the author was
  # typing elsewhere, so a keystroke most likely started a 45-minute run (cause unconfirmed). Now the buttons can't take
  # focus, react to the mouse only (MouseClick, which the keyboard never raises), stay disabled for the first 2 seconds,
  # and the form swallows every key.
  $form.Tag = 1
  $form.KeyPreview = $true
  $form.Add_KeyDown({ param($s, $e) $e.Handled = $true; $e.SuppressKeyPress = $true })
  $buttons = @()
  function Add-Choice([string]$text, [int]$code, [int]$x) {
    $b = New-Object System.Windows.Forms.Button
    $b.Text = $text
    $b.Tag = $code
    $b.TabStop = $false
    $b.Enabled = $false
    $b.Location = New-Object System.Drawing.Point($x, 156)
    $b.Size = New-Object System.Drawing.Size(150, 36)
    $b.Add_MouseClick({ param($s, $e) if ($e.Button -eq [System.Windows.Forms.MouseButtons]::Left) { $f = $this.FindForm(); $f.Tag = $this.Tag; $f.AccessibleDescription = 'mouse'; $f.Close() } })
    $form.Controls.Add($b)
    return $b
  }
  $buttons += Add-Choice $FullLabel 0 16
  $buttons += Add-Choice $LightLabel 2 185
  $buttons += Add-Choice 'Not now' 1 354
  $form.ActiveControl = $null
  $arm = New-Object System.Windows.Forms.Timer
  $arm.Interval = 2000
  $arm.Tag = $buttons
  $arm.Add_Tick({ $this.Stop(); foreach ($b in $this.Tag) { $b.Enabled = $true } })
  $form.Add_Shown({ $arm.Start() }.GetNewClosure())
  $shownAt = Get-Date
  [void]$form.ShowDialog()
  $arm.Dispose()
  $choice = [int]$form.Tag
  $names = @{ 0 = 'start now'; 1 = 'not now'; 2 = 'start light' }
  $secs = [int]((Get-Date) - $shownAt).TotalSeconds
  "ask-start: $($names[$choice]) ($(if ($form.AccessibleDescription -eq 'mouse') { 'a mouse click' } else { 'the window closed' }) after $secs s)"
  exit $choice
}
catch {
  "ask-start: the window couldn't be shown ($($_.Exception.Message))"
  exit 3
}
