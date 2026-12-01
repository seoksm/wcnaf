# System service full sync (4 syncAll APIs) using the ADMIN token in the clipboard.
# See the runbook (.md) in the same folder.
#
# - The token's cip claim is the api-gateway container IP (browser login goes through the gateway),
#   so the call is made from inside the api-gateway container to service-system:8092.
# - X-Org-Id must match one of the token's org ids (browser localStorage "OrgId").
# - The token is never printed or put on a command line (env var -> curl -K stdin).
#   The clipboard is cleared afterwards.
param(
  [int]$WaitSeconds = 300,
  [string]$OrgId = '00000000-0000-0000-0000-000000000000'
)

function Get-JwtFromClipboard {
  $raw = Get-Clipboard -Raw
  if (-not $raw) { return $null }
  $t = $raw.Trim().Trim('"')
  if ($t -like 'Bearer *') { $t = $t.Substring(7).Trim() }
  if ($t -match '^eyJ[\w-]+(\.[\w-]*){2,4}$') { return $t }
  return $null
}

'Waiting for the ADMIN token (localStorage jwtsessiontoken) in the clipboard ...'
$deadline = (Get-Date).AddSeconds($WaitSeconds)
$token = $null
while ((Get-Date) -lt $deadline) {
  $token = Get-JwtFromClipboard
  if ($token) { break }
  Start-Sleep -Seconds 2
}
if (-not $token) { 'TIMEOUT: no JWT found in the clipboard'; exit 1 }
'token found ({0:HH:mm:ss})' -f (Get-Date)

$env:WJ_TOKEN = $token
$env:WJ_ORG = $OrgId
$fail = 0
try {
  foreach ($p in 'program/action/syncAll',
                 'authorization-group/menu-permission/syncAll',
                 'authorization-group/user/syncAll',
                 'user/syncAllCommonUser') {
    # Windows PowerShell 5.1 does not escape double quotes inside native arguments, so \042 is used for ".
    $sh = 'printf ''header = \042Authorization: Bearer %s\042\nheader = \042X-Org-Id: %s\042\n'' $WJ_TOKEN $WJ_ORG | curl -s -m 120 -K - -w ''\n%{http_code}'' http://service-system:8092/api/v1/system/' + $p
    $lines = @(docker exec -e WJ_TOKEN -e WJ_ORG api-gateway sh -c $sh)
    $code = $lines[-1]
    $body = ($lines[0..([Math]::Max(0, $lines.Count - 2))] -join "`n")
    $result = $body
    try { $j = $body | ConvertFrom-Json; $result = $j.result; if ($j.message) { $result = '{0} {1}' -f $j.result, $j.message } } catch { }
    if ($code -ne '200') { $fail++ }
    '{0} -> HTTP {1} {2}' -f $p, $code, $result
  }
} finally {
  Remove-Item Env:WJ_TOKEN, Env:WJ_ORG -ErrorAction SilentlyContinue
  $token = $null
  cmd /c 'echo off | clip'
  'clipboard cleared'
}
if ($fail) { exit 2 }
