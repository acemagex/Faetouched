# Shows a Windows notification to the author: used by long, CPU-heavy runs (the gas stub control) so the author knows
# when the machine will be busy and when it is free again. A Windows toast (shown in the notification centre); if the
# toast API isn't available, a tray balloon. Never fails the caller: errors are printed and the exit code is 0.
# Usage: powershell -NoProfile -ExecutionPolicy Bypass -File tools\notify.ps1 -Title "..." -Message "..."
param(
  [Parameter(Mandatory = $true)][string]$Title,
  [Parameter(Mandatory = $true)][string]$Message
)

function Show-Toast([string]$t, [string]$m) {
  [void][Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime]
  [void][Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime]
  $esc = { param($s) [System.Security.SecurityElement]::Escape($s) }
  $xml = New-Object Windows.Data.Xml.Dom.XmlDocument
  $xml.LoadXml("<toast><visual><binding template=""ToastGeneric""><text>$(& $esc $t)</text><text>$(& $esc $m)</text></binding></visual></toast>")
  # PowerShell's own app id, so the toast needs no registered app.
  $appId = '{1AC14E77-02E7-4E5D-B744-2EB1AE5198B7}\WindowsPowerShell\v1.0\powershell.exe'
  [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier($appId).Show([Windows.UI.Notifications.ToastNotification]::new($xml))
}

function Show-Balloon([string]$t, [string]$m) {
  Add-Type -AssemblyName System.Windows.Forms
  Add-Type -AssemblyName System.Drawing
  $icon = New-Object System.Windows.Forms.NotifyIcon
  $icon.Icon = [System.Drawing.SystemIcons]::Information
  $icon.Visible = $true
  $icon.ShowBalloonTip(10000, $t, $m, [System.Windows.Forms.ToolTipIcon]::Info)
  Start-Sleep -Seconds 10
  $icon.Dispose()
}

try { Show-Toast $Title $Message; 'notify: toast shown' }
catch {
  "notify: toast failed ($($_.Exception.Message)); trying a tray balloon"
  try { Show-Balloon $Title $Message; 'notify: balloon shown' } catch { "notify: balloon failed too ($($_.Exception.Message))" }
}
exit 0
