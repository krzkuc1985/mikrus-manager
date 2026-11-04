# Probe mikr.us API (read-only) -> saves redacted fixtures.
# Usage:
#   powershell -ExecutionPolicy Bypass -File .opencode\skills\mikrus-api\scripts\probe.ps1
# Optional:
#   -SecretsPath <file>  -OutDir <dir>  -DelayMs <ms>  -Srv <nazwa>
# Secrets file: either flat { "srv": "...", "key": "..." } or multi
#   { "srv": "...", "keys": { "srv1": "key1", "srv2": "key2" } }.
# NOTE: keep this file ASCII-only (Windows PowerShell 5.1 reads .ps1 as ANSI).
[CmdletBinding()]
param(
    [string]$SecretsPath,
    [string]$OutDir,
    [int]$DelayMs = 2500,
    [string]$Srv
)

$ErrorActionPreference = 'Stop'

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\..')).Path
if (-not $SecretsPath) { $SecretsPath = Join-Path $root 'secrets\mikrus.local.json' }
if (-not $OutDir) { $OutDir = Join-Path $PSScriptRoot '..\references\fixtures' }

if (-not (Test-Path $SecretsPath)) {
    throw "Missing secrets file: $SecretsPath`nCopy secrets\mikrus.local.template.json -> secrets\mikrus.local.json and fill it in."
}

$secrets = Get-Content $SecretsPath -Raw | ConvertFrom-Json
$srv = if ($PSBoundParameters.ContainsKey('Srv') -and $Srv) { $Srv } else { $secrets.srv }
# Multi-server file: use "keys" map; flat file: use "key".
$key = $null
if ($secrets.PSObject.Properties.Name -contains 'keys') {
    $key = $secrets.keys.$srv
    if ([string]::IsNullOrWhiteSpace($key)) {
        $known = ($secrets.keys.PSObject.Properties.Name -join ', ')
        throw "No key for '$srv' in $SecretsPath (known: $known)."
    }
} else {
    $key = $secrets.key
}

if ([string]::IsNullOrWhiteSpace($key) -or $key -match 'WKLEJ|TUTAJ') {
    throw "Fill in the key in $SecretsPath."
}
if ([string]::IsNullOrWhiteSpace($srv)) {
    throw "Fill in 'srv' in $SecretsPath."
}

Write-Host "Server: $srv" -ForegroundColor Cyan

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

function Redact-Text {
    param([string]$Text, [string]$Key)
    if ($null -eq $Text) { return $Text }
    $t = $Text
    # 1) literal API key value
    if ($Key) { $t = $t.Replace($Key, 'REDACTED') }
    # 2) JSON string values of sensitive-looking fields
    $t = [regex]::Replace($t, '(?i)("(?:[^"]*)(?:pass|has.o|secret|token|api_?key|key|hash|salt)(?:[^"]*)"\s*:\s*)"(?:[^"\\]|\\.)*"', '$1"REDACTED"')
    # 3) inline credential lines in text blobs, e.g. "Haslo: abc123" / "Password = xyz"
    #    no \b: inside JSON strings the value is often preceded by a literal "\n" escape
    $t = [regex]::Replace($t, '(?im)(password|passwd|has.o|pass)(\s*[:=]\s*)([^\s\\]+)', '$1$2REDACTED')
    return $t
}

# Read-only endpoints. API limit observed: 5 requests / 10 seconds.
$endpoints = @(
    @{ name = 'info';    body = @{ srv = $srv; key = $key } },
    @{ name = 'serwery'; body = @{ srv = $srv; key = $key } },
    @{ name = 'stats';   body = @{ srv = $srv; key = $key } },
    @{ name = 'porty';   body = @{ srv = $srv; key = $key } },
    @{ name = 'db';      body = @{ srv = $srv; key = $key } },
    @{ name = 'cloud';   body = @{ srv = $srv; key = $key } },
    @{ name = 'logs';    body = @{ srv = $srv; key = $key } }
)

$results = @()
foreach ($e in $endpoints) {
    $url = "https://api.mikr.us/$($e.name)"
    $status = $null
    $content = $null
    try {
        $r = Invoke-WebRequest -Uri $url -Method POST -Body $e.body -UseBasicParsing -TimeoutSec 30
        $status = [int]$r.StatusCode
        $content = $r.Content
    } catch {
        $resp = $_.Exception.Response
        if ($resp) {
            $status = [int]$resp.StatusCode.value__
            $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
            $content = $reader.ReadToEnd()
        } else {
            $content = $_.Exception.Message
        }
    }

    $redacted = Redact-Text -Text $content -Key $key
    $file = Join-Path $OutDir "$($e.name).json"
    $redacted | Set-Content -Path $file -Encoding UTF8

    $results += [pscustomobject]@{ Endpoint = $e.name; Status = $status; File = $file }
    Start-Sleep -Milliseconds $DelayMs
}

Write-Host ""
Write-Host "Done. Redacted responses saved to: $OutDir" -ForegroundColor Green
$results | Format-Table -AutoSize
Write-Host "Reminder: revoke the temporary API key when the analysis is finished." -ForegroundColor Yellow
