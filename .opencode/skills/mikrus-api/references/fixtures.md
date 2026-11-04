# Fixtures — przechwytywanie odpowiedzi API

Cel: modele i testy opierać na **realnych** odpowiedziach, nie na domysłach.

## Procedura

1. Miej pod ręką własny `srv` i klucz API (z `https://mikr.us/panel/?a=api`). **Nigdy** nie wklejaj klucza do repo.
2. Wykonaj request (przykład, PowerShell) i zapisz **tylko treść**, zredagowaną z danych wrażliwych:

```powershell
$body = @{ srv = "twojserwer"; key = "TWOJ_KLUCZ" }
Invoke-WebRequest -Uri "https://api.mikr.us/info" -Method POST -Body $body -UseBasicParsing |
  Select-Object -ExpandProperty Content | Set-Content fixtures/info.json
```

3. Zredaguj: podmień ewentualne sekrety/tokeny na `REDACTED`, zachowując strukturę i typy.
4. Zapisz plik jako `fixtures/<endpoint>.json`. W testach używaj MockWebServer z tymi plikami.
5. Zaktualizuj `references/response-fields.md`, zmieniając `TODO(verify)` na potwierdzoną dokumentację.

## Endpointy do zebrania

Odczyt — **zebrane 2026-10-06** (`fixtures/`):
- [x] `/info`
- [x] `/serwery` (wymaga `srv`)
- [x] `/stats` (surowe wyjścia tekstowe)
- [x] `/porty`
- [x] `/db` (hasła zredagowane)
- [x] `/logs`
- [x] `/cloud` (konto bez usług → `[]`; kształt niepusty: TODO)

Do zebrania przy okazji testów mutacji (osobno, świadomie, z throttlingiem):
- [ ] `/restart` (sukces/błąd)
- [ ] `/amfetamina` (sukces/cooldown/FROG) — spodziewane `+512 MB RAM`, 30 min
- [ ] `/domain` (auto i własna)
- [/] `/exec`, `/logs/ID` — **poza zakresem aplikacji** (nie zbieramy)

## Tempo

API ma limit **5 requestów / 10 sekund — liczone per klucz API** (potwierdzone `429`, zakres zmierzony
2026-10-17: `response-fields.md` → „Zasięg limitu tempa”). Trafienie w cache 60 s **również** zużywa slot,
więc przy sondowaniu endpointów z cache licz żądania, nie „prawdziwe” trafienia. Skrypt `scripts/probe.ps1`
domyślnie śpi 2500 ms między requestami. Przy dłuższych seriach zwiększ `-DelayMs`.

## Uwaga

Nie commituj surowych odpowiedzi z danymi osobowymi lub sekretami. Fixtures trzymaj minimalne i zanonimizowane.
