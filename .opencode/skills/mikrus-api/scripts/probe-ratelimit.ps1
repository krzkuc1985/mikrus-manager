# Pomiar zakresu limitu 5/10 s oraz cache 60 s po stronie api.mikr.us.
#
# Uruchomienie (z katalogu repo, w PowerShellu):
#   .\.opencode\skills\mikrus-api\scripts\probe-ratelimit.ps1
#
# Skrypt czyta klucze z `secrets/mikrus.local.json` (plik trzymamy poza repozytorium i nigdy nie logujemy),
# a w wypisywanych treściach podmienia klucz na `REDACTED`. Zużywa limit 5/10 s obu kluczy — uruchamiaj
# świadomie, najlepiej gdy aplikacja nie odświeża akurat dashboardu ani widżetów.
#
# Sekwencje: warm-up (TLS), 6× `/logs` kluczem A (do `429`), 1× `/logs` kluczem B (dyskryminator
# per-klucz vs per-IP/per-konto), po 11 s powrót klucza A, na końcu dwa razy ten sam `/stats`
# (endpoint z cache 60 s — pokazuje, że trafienie w cache serwera też zużywa slot).
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\..')).Path
$secrets = Get-Content (Join-Path $root 'secrets\mikrus.local.json') -Raw | ConvertFrom-Json

$keys = @{}
if ($secrets.PSObject.Properties.Name -contains 'keys') {
    foreach ($p in $secrets.keys.PSObject.Properties) { $keys[$p.Name] = [string]$p.Value }
} else {
    $keys[$secrets.srv] = [string]$secrets.key
}

$srvA = 'srv1'; $keyA = $keys[$srvA]
$srvB = 'srv2'; $keyB = $keys[$srvB]

function Invoke-Probe {
    param([string]$Path, [string]$Srv, [string]$Key, [string]$Tag)
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $code = -1; $body = ''; $server = ''; $retryAfter = ''
    try {
        $r = Invoke-WebRequest -Uri "https://api.mikr.us/$Path" -Method POST -Body @{ srv = $Srv; key = $Key } -UseBasicParsing -TimeoutSec 30
        $code = [int]$r.StatusCode; $body = [string]$r.Content
        $server = [string]$r.Headers['Server']; $retryAfter = [string]$r.Headers['Retry-After']
    } catch {
        $resp = $_.Exception.Response
        if ($resp) {
            $code = [int]$resp.StatusCode.value__
            $body = (New-Object System.IO.StreamReader($resp.GetResponseStream())).ReadToEnd()
            $server = [string]$resp.Headers['Server']; $retryAfter = [string]$resp.Headers['Retry-After']
        } else { $body = $_.Exception.Message }
    }
    $sw.Stop()
    if ($body) { $body = $body.Replace($Key, 'REDACTED') }
    if ($body.Length -gt 110) { $body = $body.Substring(0, 110) + '...' }
    $ms = [math]::Round($sw.Elapsed.TotalMilliseconds)
    Write-Host ("{0,-34} {1,5} ms  HTTP {2}  srv={3}  {4}" -f $Tag, $ms, $code, $Srv, $body)
    if ($server -or $retryAfter) { Write-Host ("      headers: Server={0} Retry-After={1}" -f $server, $retryAfter) }
    return [pscustomobject]@{ tag = $Tag; ms = $ms; code = $code }
}

$all = @()
Write-Host "=== FAZA 0: warm-up (TLS/TCP) ===" -ForegroundColor Cyan
$all += Invoke-Probe -Path 'info' -Srv $srvA -Key $keyA -Tag 'warmup A /info'
$all += Invoke-Probe -Path 'info' -Srv $srvB -Key $keyB -Tag 'warmup B /info'

Write-Host ""
Write-Host "=== FAZA 1: 6x /logs kluczem A bez przerw (liczymy 429) ===" -ForegroundColor Cyan
for ($i = 1; $i -le 6; $i++) {
    $all += Invoke-Probe -Path 'logs' -Srv $srvA -Key $keyA -Tag "A /logs #$i"
}

Write-Host ""
Write-Host "=== FAZA 2: natychmiast 1x /logs kluczem B (dyskryminator per-klucz vs per-IP) ===" -ForegroundColor Cyan
$all += Invoke-Probe -Path 'logs' -Srv $srvB -Key $keyB -Tag 'B /logs (po 429 A)'

Write-Host ""
Write-Host "=== FAZA 3: po 11 s powrot klucza A ===" -ForegroundColor Cyan
Start-Sleep -Seconds 11
$all += Invoke-Probe -Path 'logs' -Srv $srvA -Key $keyA -Tag 'A /logs po 11 s'

Write-Host ""
Write-Host "=== FAZA 4: cache 60 s - dwa razy ten sam /stats ===" -ForegroundColor Cyan
$all += Invoke-Probe -Path 'stats' -Srv $srvA -Key $keyA -Tag 'A /stats #1 (cold)'
$all += Invoke-Probe -Path 'stats' -Srv $srvA -Key $keyA -Tag 'A /stats #2 (cache?)'

Write-Host ""
Write-Host "=== PODSUMOWANIE ===" -ForegroundColor Green
$all | Format-Table -AutoSize
Write-Host ("429 wystapil: {0}" -f (($all | Where-Object { $_.code -eq 429 }).Count))
