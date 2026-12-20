# Resumes a Gemini benchmark run that stopped on the quota (B-054), the author's call
# (2026-11-24): pick up where it left off rather than start over.
#   resume-run.ps1 -Id carbon-high-2 -At 2026-11-25T03:11:00Z -Fallback carbon-high-2r
#   resume-run.ps1 -Id npc-smith-a -At <now> -Conversation <id> -NothingBuilt -Reason "by the operator"
# B-072 options: -Conversation gives the conversation ID when agy printed no transcript (the
# guard's tools.log names it: the brain folder); -NothingBuilt resumes a run stopped before it
# opened a project; -Reason says in the resume prompt why it stopped (default "by a usage limit").
# 1. Waits until -At, then until agy's Gemini five-hour window has -MinFiveHour percent left
#    (checked every 5 minutes, for at most 3 hours).
# 2. Checks the slot's Blockbench still has a project open (more MCP tools than the 17 of an
#    empty window); if not, there is nothing to resume. With -NothingBuilt it checks the
#    opposite: the window must be empty, and the resume prompt says so.
# 3. Reopens the run's agy conversation in its own folder (same guard, same server), with a
#    note that it was stopped and should finish the brief. Logs go to *-resume.* beside the
#    first attempt's, which stay as they were, except tools.log, which the guard keeps
#    appending to (result-resume.json records where the resume's calls begin). It also
#    records whether agy really continued the same conversation.
# If there is nothing to resume, or the resume fails within 3 minutes, it runs -Fallback as a
# fresh run through rounds.ps1 instead. Log: C:\Users\Ace\blockbench-bench\resume-<id>.log (resume.log before B-072)
param(
  [Parameter(Mandatory = $true)][string]$Id,
  [Parameter(Mandatory = $true)][datetime]$At,
  [string]$Fallback = '',
  [int]$MinFiveHour = 30,
  [int]$Minutes = 60,
  # B-072: a run stopped before agy printed its transcript has no conversation_id there; the
  # guard's tools.log names its brain folder, which is the conversation ID.
  [string]$Conversation = '',
  # B-072: the run was stopped before it opened a project (its copy shows the empty window's 17
  # tools), so there is no project to check for; resume the conversation anyway.
  [switch]$NothingBuilt,
  [string]$Reason = 'by a usage limit'
)
$ErrorActionPreference = 'Stop'
$bench = Split-Path -Parent $MyInvocation.MyCommand.Path
$dir = "C:\Users\Ace\blockbench-bench\runs\$Id"
# One log per run: two resumes started together collided on one shared file (B-072, 2026-11-25).
$log = "C:\Users\Ace\blockbench-bench\resume-$Id.log"
function Write-Log([string]$m) { $line = "$((Get-Date).ToUniversalTime().ToString('o')) $m"; Add-Content -Path $log -Value $line; Write-Output $line }
function Get-FiveHourLeft {
  $env:MSYS_NO_PATHCONV = '1'
  $u = ''
  try { $ErrorActionPreference = 'Continue'; $u = agy -p "/usage" 2>&1 | Out-String } catch { $u = '' }
  if ($u -match 'Gemini Models\s+Five Hour Limit Remaining\s+(\d+)%') { return [int]$Matches[1] }
  return -1
}
function Invoke-Fallback([string]$why) {
  Write-Log "$Id not resumed: $why"
  if (-not $Fallback) { Write-Log 'no fallback given: stopping'; return }
  Write-Log "running the fresh rerun $Fallback instead"
  # The same meter floor as the resume (a single run needs far less than rounds.ps1's pair default).
  & "$bench\rounds.ps1" -Pair gemini -Ids $Fallback -MinFiveHour $MinFiveHour | ForEach-Object { Write-Log "  $_" }
}

$meta = Get-Content "$dir\run.json" -Raw | ConvertFrom-Json
$subject = if ($meta.subject) { $meta.subject } else { 'tailor' }
$conv = $Conversation
if (-not $conv) { $conv = (Get-Content "$dir\transcript.json" -Raw | ConvertFrom-Json).conversation_id }
if (-not $conv) { throw "$Id has no conversation_id in transcript.json (pass -Conversation)" }
if ($conv -notmatch '^[0-9a-f-]{36}$') { throw "not a conversation ID: $conv" }
foreach ($f in 'result-resume.json', 'transcript-resume.json', 'stderr-resume.log') {
  if (Test-Path "$dir\$f") { throw "$Id has a resume attempt already ($f): look at it before trying again" }
}
Write-Log "$Id ($($meta.model), conversation $conv): waiting until $($At.ToUniversalTime().ToString('o'))"
while ((Get-Date).ToUniversalTime() -lt $At.ToUniversalTime()) { Start-Sleep 30 }

$deadline = (Get-Date).AddHours(3)
$left = Get-FiveHourLeft
while ($left -lt $MinFiveHour -and (Get-Date) -lt $deadline) { Write-Log "Gemini five-hour window: $left% left, waiting"; Start-Sleep 300; $left = Get-FiveHourLeft }
if ($left -lt $MinFiveHour) { Write-Log "Gemini five-hour window still $left% after 3 hours: stopping"; exit 1 }
Write-Log "Gemini five-hour window: $left% left"

# Is the stopped run's project still open in its Blockbench?
$hs = node "$bench\handshake.js" $meta.port 2>&1 | Out-String
if ($hs -notmatch '(\d+) tools') { Invoke-Fallback "its Blockbench (port $($meta.port)) doesn't answer: $($hs.Trim())"; exit 0 }
if ($NothingBuilt) {
  if ([int]$Matches[1] -gt 17) { Write-Log "-NothingBuilt, but its Blockbench has a project open ($($Matches[1]) tools): stopping"; exit 1 }
  Write-Log "nothing was built: its Blockbench is empty ($($Matches[1]) tools), as expected"
  $prompt = "You were stopped partway through $Reason, before you had opened a project. Blockbench is open with no project, and out/ holds only the blank $subject.png. Carry on from where you stopped and do everything brief.md asks, including saving out/$subject.bbmodel and out/$subject.png and writing out/notes.md."
} else {
  if ([int]$Matches[1] -le 17) { Invoke-Fallback "its Blockbench has no project open ($($Matches[1]) tools)"; exit 0 }
  Write-Log "its Blockbench still has the project open ($($Matches[1]) tools)"
  $prompt = "You were stopped partway through $Reason. The Blockbench project is still open exactly as you left it, and your files in out/ are as you left them. Carry on from where you stopped and finish everything brief.md asks, including saving out/$subject.bbmodel and out/$subject.png and completing out/notes.md."
}
# The guard keeps appending to the same tools.log: note where the resume's calls begin.
$toolsBefore = @(Get-Content "$dir\tools.log" -ErrorAction SilentlyContinue).Count
$started = (Get-Date).ToUniversalTime()
$p = Start-Process -FilePath 'agy' -ArgumentList "--conversation $conv -p `"$prompt`" --model $($meta.model) --output-format json --print-timeout $($Minutes)m" `
  -WorkingDirectory $dir -NoNewWindow -PassThru -RedirectStandardOutput "$dir\transcript-resume.json" -RedirectStandardError "$dir\stderr-resume.log"
$null = $p.Handle
Write-Log "$Id resumed (pid $($p.Id))"
$timedOut = -not $p.WaitForExit(($Minutes + 5) * 60 * 1000)
if ($timedOut) { & taskkill /PID $p.Id /T /F | Out-Null }
$ended = (Get-Date).ToUniversalTime()
# Did agy really continue the stopped conversation, or start a new one that remembers nothing?
$newConv = $null
try { $newConv = (Get-Content "$dir\transcript-resume.json" -Raw | ConvertFrom-Json).conversation_id } catch { }
$toolsAfter = @(Get-Content "$dir\tools.log" -ErrorAction SilentlyContinue).Count
$result = [ordered]@{
  id = $Id; resumedConversation = $conv; conversationAfter = $newConv; sameConversation = ($newConv -eq $conv)
  toolsLogLinesBefore = $toolsBefore; toolCallsInResume = ($toolsAfter - $toolsBefore)
  started = $started.ToString('o'); ended = $ended.ToString('o')
  minutes = [Math]::Round(($ended - $started).TotalMinutes, 1)
  exitCode = $(if ($timedOut) { $null } else { $p.ExitCode }); timedOut = $timedOut
  outputs = @(Get-ChildItem "$dir\out" | ForEach-Object { $_.Name })
}
[IO.File]::WriteAllText("$dir\result-resume.json", ($result | ConvertTo-Json), (New-Object Text.UTF8Encoding($false)))
Write-Log "$Id resume ended: $($result.minutes) min, exit $($result.exitCode), $($result.toolCallsInResume) tool calls, out: $($result.outputs -join ', ')"
if (-not $result.sameConversation) { Write-Log "WARNING: agy answered in conversation '$newConv', not ${conv}: this was not a true resume" }
if (-not (Test-Path "$dir\out\$subject.bbmodel") -and $result.minutes -lt 3) {
  Invoke-Fallback "the resume ended within 3 minutes without a model: $((Get-Content "$dir\stderr-resume.log" -Raw -ErrorAction SilentlyContinue) -replace '\s+', ' ')"
}
