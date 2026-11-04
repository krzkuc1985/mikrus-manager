# Mikr.us API — wyniki zapytań (referencja)

Zrzut zachowania publicznego API `https://api.mikr.us/` oraz materiałów okołotematycznych.
Dane zebrane na koncie testowym (2026-10-06). Wartości wrażliwe (hasła DB, identyfikatory serwerów)
zredagowane lub zastąpione placeholderami `srv1`, `srv2`, `f1001`.

> Zwięzłe podsumowanie kontraktu: [`API-NOTES.md`](API-NOTES.md). Ten plik to surowy zapis obserwacji,
> w tym pełne pomiary tempa.

- Klucz: `https://mikr.us/panel/?a=api`
- Metoda: **POST** (`application/x-www-form-urlencoded`)
- `srv` = nazwa serwera, `key` = klucz (lub nagłówek `Authorization`)
- JSON domyślnie; wariant `.bash` (np. `/info.bash`) zwraca zmienne shellowe
- **Limit tempa: 5 requestów / 10 s — per klucz API** (potwierdzone komunikatem `429`; **zakres zmierzony
  2026-10-17**: nie per IP i nie per konto panelu, a trafienie w cache też zużywa slot — patrz „Tempo” niżej)
- Cache 60 s: `/info`, `/serwery`, `/stats`, `/db`, `/porty`

---

## Endpointy odczytu

### `POST /info`
```json
{
  "server_id": "srv1",
  "imie_id": "srv1",
  "server_name": null,
  "expires": "2029-01-06 21:33:08",
  "expires_storage": "2027-03-29 00:00:00",
  "param_ram": "1280",
  "param_disk": "15",
  "lastlog_panel": "2026-10-16 07:12:33",
  "mikrus_pro": "nie",
  "amfetamina_active": "NIE",
  "amfetamina_until": "",
  "amfetamina_available_at": "2026-10-16 16:54"
}
```
- Liczby jako stringi: `param_ram` [MB], `param_disk` [GB].
- `server_name` = **przydomek** z panelu (użytkownik zmienił go na „alias-1”, potem „alias-2”; bywa `null`).
- `mikrus_pro` = `"tak"`/`"nie"` — **tak wykrywamy PRO**.
- **Amfetamina (rozszerzenie 2026-10-16, na prośbę autora aplikacji):**
  `amfetamina_active` = `"TAK"`/`"NIE"`, `amfetamina_until` = koniec działania (albo `""`),
  `amfetamina_available_at` = najbliższy możliwy ponowny start (albo `""`).
  Format **bez sekund** (`YYYY-MM-DD HH:MM`) i **UTC** (od 2026-10-22; wcześniej czas lokalny) —
  inaczej niż logi, które są w **UTC**. Przykład z 2026-10-16: aktywacja `10:54:48` lokalnie
  → `until = "11:25"`, `available_at = "16:54"`, a `/logs` pokazuje `when_created = "08:54:48"` (UTC).
- Aktywacja jest **asynchroniczna**: `/amfetamina` odpowiada `{"msg":"… (to zajmie do 3 minut)","task_id":…}`,
  a `/info` jeszcze przez chwilę zwraca `"NIE"` z pustym `until`.

### `POST /info.bash`
```
server_id="srv1"
imie_id="srv1"
server_name=""
expires="2029-01-06 21:33:08"
expires_storage="2027-03-29 00:00:00"
param_ram="1280"
param_disk="15"
lastlog_panel="2026-10-06 10:01:23"
mikrus_pro="nie"
```
> `TODO(verify)`: czy po rozszerzeniu z 2026-10-16 `.bash` zawiera też `amfetamina_active`/`_until`/`_available_at`
> (aplikacja **nie używa** `.bash`, więc nie było potrzeby tego sprawdzać).

### `POST /serwery` (wymaga `srv`)
```json
[
  {"server_id":"f1001","server_name":null,"expires":"2026-11-30 07:10:15","param_ram":"256","param_disk":"10"},
  {"server_id":"srv1","server_name":null,"expires":"2029-01-06 21:33:08","param_ram":"1280","param_disk":"15"}
]
```
- **`/serwery` działa z kluczem dowolnego serwera konta** i zwraca **wszystkie** serwery panelu. Uwaga:
  pozostałe endpointy per serwer wymagają klucza **tego właśnie** serwera (patrz „Zasięg klucza” niżej).
- Bez `srv` → `400`.

### `POST /stats`
```json
{
  "free": "total ... used ... free ... Mem: 1280 705 41 0 60 ...",
  "df": "Filesystem Size Used Avail Use% Mounted on\n/dev/... 15G 4.3G 9.7G 31% /\n... 49G ... 3% /cytrus\n... 123G ... 1% /storage",
  "uptime": "15:19:07 up 54 min, 0 user, load average: 10.85, 13.63, 13.15",
  "ps": "USER PID %CPU %MEM VSZ RSS TTY STAT START TIME COMMAND\n..."
}
```
- Wszystko to **surowe wyjścia tekstowe** (`free`, `df`, `uptime`, `ps auxf`) — wymagają parsowania.
- CPU: `load average` z `uptime` (nie ma wprost %CPU).
- **Uwaga (potwierdzone empirycznie):** w LXC `load average` jest **host-wide** i nie opisuje kontenera
  (np. `load average: 12.00` przy bezczynnym kontenerze). Dodatkowo `nproc` i `/proc/cpuinfo` zwracają **1**
  (afiniczność), a `nproc --all`/`/sys/devices/system/cpu` → 12 (host). Dlatego `load/rdzenie` daje stałe **100%**.
  Realne zużycie CPU kontenera: cgroup (`/sys/fs/cgroup/cpu.stat` → `usage_usec`, v1: `cpuacct.usage`).

### `POST /porty` (cache=60s)
```json
[20657, 30657]
```
- Przypisane porty TCP/UDP.

### `POST /domain`
```json
[{"name":"ntfy.example.com"}]
```
- **Bez** pól `port`/`domain` → **odczyt** przypisanych domen (tablica!).
- Z polami `port` + `domain` (lub `-`, by system nadał) → **ustawienie** domeny (mutacja).

### `POST /cloud`
```json
[]
```
- Usługi cloud konta ze statystykami. Konto bez cloud → `[]`. Kształt niepustej: `TODO(verify)`
  (parser aplikacji czyta luźno: `name`/`id`/`service`/`type` + pozostałe pola skalarne jako opis).

### `POST /db`
```json
{
  "mysql": "Server: mysql.mikr.us\nlogin: srv1\nHaslo: REDACTED\nBaza: db_srv1",
  "psql":  "Server: psql01.mikr.us\nlogin: srv1\nHaslo: REDACTED\nBaza: db_srv1",
  "mongo": "Baza zalozona\nLogin: srv1\nBaza: db_srv1\nHaslo: REDACTED\nHost: mongodb.mikr.dev\nPort: 27017\n"
}
```
- Wartości to **tekst**; hasła w liniach `Haslo:`.

### `POST /logs`
```json
[
  {"id":"3596","server_id":"srv1","task":"restart","when_created":"2026-10-06 14:23:22","when_done":"2026-10-06 14:24:15","output":"OK\n"},
  {"id":"3594","server_id":"srv1","task":"amfetamina","when_created":"2026-10-06 11:36:36","when_done":"2026-10-06 11:37:02","output":"== AMFETAMINA ==\n\nDorzucilem Ci dodatkowe 512MB pamieci RAM\nPamiec wroci do normy za 30 minut\n"}
]
```
- Zaobserwowane `task`: `restart`, `amfetamina`, `diag`. `/logs` zwraca 10 ostatnich.

### `POST /logs/{ID}`
```json
{"id":"3596","server_id":"srv1","task":"restart","when_created":"2026-10-06 14:23:22","when_done":"2026-10-06 14:24:15","output":"OK"}
```

---

## Endpointy mutujące (zachować ostrożnie)

### `POST /exec` — pole `cmd` (limit 60 s) · **nieużywane w aplikacji**
```json
{"output":"hello-mikrus\n1\n 15:19:07 up 54 min,  0 user,  load average: 10.85, 13.63, 13.15"}
```
- Zawsze koperta `{"output":"..."}`. Uwaga: limit czasu 60 s.
- **Próbkowanie CPU przez `/exec`** (zapisane na przyszłość; **nieużywane w aplikacji** — CPU bierzemy z `load average`
  w `/stats`): odczyt skumulowanego czasu CPU kontenera w µs jednym szybkim `exec`, bez `sleep`:
  ```
  if [ -r /sys/fs/cgroup/cpu.stat ]; then echo "u=$(awk '/usage_usec/{print $2}' /sys/fs/cgroup/cpu.stat)"; else U=$(cat /sys/fs/cgroup/cpuacct/cpuacct.usage 2>/dev/null); [ -n "$U" ] || U=$(cat /sys/fs/cgroup/cpu,cpuacct/cpuacct.usage 2>/dev/null); echo "u=$(( U/1000 ))"; fi
  ```
  Okna **1 / 5 / 15 min** liczy się z historii próbek: `% = Δusage_µs / (Δczas_ms × 1000) × 100`.

### `POST /amfetamina`
```json
{"msg":"zlecono aktywację amfetaminy na srv1 (to zajmie do 3 minut)","task_id":3594}
```
- „Zlecenie” jest asynchroniczne; efekt (`+512 MB`) i log pojawiają się do ~3 min.
- Cooldown: 6 h (4 h z Mikrus PRO); nie działa na FROG.

### `POST /restart`
- Odpowiedź binarnego kształtu bezpośrednio nie zarejestrowano; w logach zadanie `restart` z `output: "OK"`.

### `POST /domain` — pola `port`, `domain` (`-` = auto)
- Kształt odpowiedzi: `TODO(verify)` (tworzy subdomenę — nie wywoływano).

### `POST /upload` — multipart, `dest_dir`, `mode`, `files[]`
- Limit: 20 plików / 20 MB. Kształt: `TODO(verify)`.

---

## Błędy (potwierdzone)

| Kod | Treść |
| --- | --- |
| `400` | `{"error":"Nie podano numeru serwera, jest on niepoprawny lub serwer nie ma dostepu do API"}` |
| `403` | `{"error":"Niepoprawny klucz API i/lub serwer nie ma dostepu do API"}` (brak/zły klucz — potwierdzone 2026-10-16) |
| `410` | `{"error":"Serwer nie zostal znaleziony - wygasl?"}` |
| `429` | `{"error":"Zbyt wiele requestow. Limit: 5 requestow na 10 sekund"}` |

**Zasięg klucza — każdy serwer ma własny klucz (potwierdzone 2026-10-16 testem krzyżowym):**

| klucz \ `srv` | `srv1` | `srv2` |
| --- | --- | --- |
| `srv1` | `200` | `403` |
| `srv2` | `403` | `200` |

`/serwery` zwraca wszystkie serwery konta panelu (klucz `srv1` → `srv1`, `srv2`,
`f1001`), ale `/info` i pozostałe endpointy per serwer działają **tylko z kluczem tego serwera**.
Dlatego:

- serwer dodany automatycznie z listy `/serwery` powstaje **bez klucza** — aplikacja prosi o niego
  oknem „Podaj klucz API” (wklejenie klucza aktywnego profilu kończyło się `403` i marnowało limit),
- klucz jest zapisywany i używany **per profil** (lista serwerów odpytuje `/info` każdego serwera jego
  własnym kluczem; serwery bez klucza i Frog nie są odpytywane wcale).

**Tempo:** limit to **5 zapytań / 10 s na klucz API** — i to jest **zmierzone**, nie założone (2026-10-17).
Odpowiedzi `429` nie warto ponawiać szybciej niż po pełnym oknie (~11 s) — szybsze ponowienie trafia w to
samo okno. Aplikacja ma limiter (**3 zapytania tła + do 5 łącznie na 10 s, osobno dla każdego klucza**)
i przy `429` oddaje własną kopię z cache.

**Zakres limitu (pomiar 2026-10-17, dwa klucze jednego konta, jeden publiczny IP):** wyczerpany klucz
`srv1` dostaje `429` na 6. żądaniu, a klucz `srv2` (to samo konto, ten sam IP, ta sama sekunda)
zwraca `200` → budżet jest **per klucz**, nie per IP ani per konto. Jeden licznik obejmuje wszystkie
endpointy klucza (`/info` + `/logs` dzielą budżet). Klucz wraca do `200` po ~10 s, a `429` **nie ma**
nagłówka `Retry-After`; `Server: cloudflare`, `cf-cache-status: DYNAMIC` (Cloudflare nie cache'uje).
**Trafienie w cache 60 s również zużywa slot:** 5× `POST /stats` (z cache, 75–93 ms) dało `200`, szóste
żądanie — `429`, mimo zimnego startu 1709 ms w tym samym oknie. Cache klienta (nasz `CacheInterceptor`)
jest więc jedyną realną oszczędnością limitu, bo w ogóle nie wysyła żądania.

**Zrobione (2026-10-17):** licznik jest **per klucz** (`ApiRateLimiter` w `RateLimitInterceptor.kt`):
5/10 s na klucz, tło najwyżej 3/10 s na klucz (2 sloty zostają wolne dla akcji użytkownika, które
dodatkowo nie czekają za kolejką tła). Kluczem mapy jest **skrót SHA-256** wartości nagłówka
`Authorization` — plaintekst klucza nie trafia do mapy; mapa ma limit rozmiaru (`MAX_KEYS = 16`) i czyszczenie
wpisów, których sloty już wygasły. Wcześniejszy jeden licznik na proces był nadmiarowo ostry: przy dwóch–trzech
serwerach marnował większość budżetu i dławił odświeżanie serwerów wzajemnie.
Dowód (emulator, 2 klucze × 2 zapytania w jednym odświeżeniu widgetów): z licznikiem globalnym czwarte żądanie
wyszło dopiero po **10,15 s** od pierwszego (09:31:36.321 → czwarte `-->` 09:31:46.471), a z licznikiem per klucz
— natychmiast po poprzednim (09:32:44.834 i 09:32:46.929). Nagłówek `X-Mikrus-Priority` (nasz wewnętrzny) jest
zdejmowany z żądania przed wysłaniem do API.
Pełny zapis pomiaru: „Zasięg limitu tempa” w [`API-NOTES.md`](API-NOTES.md).

**Leniwe sekcje (2026-10-16):** wejście na dashboard wysyła **3 zapytania** (`/info`, `/stats`, `/logs`)
— to wystarcza do narysowania góry ekranu; sekcje górne pokazują się w ~0,8–2,1 s. `/porty`, `/domain`
i `/cloud` dociągają się dopiero, gdy ich karta wjedzie na ekran (`DashboardSection.lazyTtlMs`: `/porty`
60 s, `/domain` i `/cloud` 300 s). Zmierzone na emulatorze (`Mikrus_API36`): pierwsze trzy odpowiedzi
808/2147/814 ms, dociągnięcie sekcji 62–166 ms, a kolejne auto-odświeżenia (co 30 s) dokładają tylko
1–3 zapytania — sekcje sieciowe nie są powtarzane, dopóki nie wygaśnie ich cache.

**Strefy czasu:** daty z `/info` (`expires`, `expires_storage`, `lastlog_panel`) mają niepotwierdzoną strefę
i aplikacja pokazuje je jako surowy tekst. Pola `amfetamina_until` / `amfetamina_available_at` są w **UTC**
(od 2026-10-22; wcześniej czas lokalny — parser rozpoznaje oba warianty).
`when_created`/`when_done` z `/logs` są w **UTC** — aplikacja przelicza je na
strefę telefonu przed pokazaniem (`LogTimes.toLocal`).

---

## Źródła poza `api.mikr.us` (nieoficjalne / okołotematyczne)

- **`https://mikr.us/recykling.txt`** — publiczna lista recyklingu, format:
  `id;wersja;RAM/dysk;dni=NN;status=...`, np. `karol136;3.5;4096M/40G;dni=100;status=wolny`.
  - **Statusy (2026-10-16):** źródło używa **dwóch** wartości: `wolny` (można kupić) i `opłacany`
    (ktoś już kupił/opłaca). Mapujemy je tolerancyjnie (`RecyclingStatus.from`: wielkość liter, brak
    polskich znaków, synonimy `paid`/`zajęty`/`odblokowany`), a **każdy inny/nowy status → `UNKNOWN`
    i znak zapytania ❓** w UI — nie zgadujemy znaczenia. Gdy lista jest pusta, plik zwraca
    `Baza jest aktualnie pusta` (parser daje wtedy pustą listę).
  - **Uwaga:** `recykling.html` ma osobny mechanizm **blokady na czas zakupu** (pasek „do zwolnienia”,
    `data-lock`/`data-locktime`) — to nie jest `status=` z pliku txt i nie korzystamy z tego w aplikacji.
- **`https://status.mikr.us/status/mikrus`** — publiczny status infrastruktury (bez auth).
- **WebSSH**: `https://<srv>.mikrus.cc` (potwierdzone DNS; `.mikr.cc` nie istnieje).
- **SSH**: `ssh root@<srv>.mikrus.us -p <port>` (port z panelu).
- **Komendy na serwerze**: `vpn help` (WireGuard), `stack` (co zjada RAM), `domena <port> [domena]` (subdomena IPv6).
- **MCP**: `https://mikr.us/panel/?a=mcp` (domyślnie wyłączony) — zarządzanie z agentów AI.
- **Klienty społeczności** (wzorce endpointów):
  - `github.com/qba73/mikrus` (Go) — komendy: info, servers, restart, logs, amfetamina, db, exec, stats, ports, cloud, domain, ctx, ssh, status.
  - `github.com/Ativ3k/mikrus-api` (TS) — info, servers, restart, logs(ById), amfetamina, db(ByType), exec, stats, porty, domain.
  - `github.com/pwittchen/mikrus-cli` (Rust) — jak wyżej + profile, `status` z `status.mikr.us`, MCP server.
  - `github.com/paulomac1000/mikrus-mcp` (Python) — MCP + SSH.
- **Panel (deep-linki)**: `?a=api`, `?a=upgrade` (samodzielny upgrade), `?a=dpa` (RODO), `?a=mcp`.

## Mikrus PRO (z panelu)
Jednorazowo 60 zł; m.in.: +30 portów TCP, +10 IPv6, Docker na 1.0, **amfetamina co 4 h**, do 50 akcji w dashboardzie.
W API widoczne wyłącznie jako `mikrus_pro` w `/info`.

---

## Fixtures w repo

Surowe odpowiedzi API **nie są wersjonowane** — zawierały dane konkretnego konta. Kontrakt pól
i zachowań opisuje [`API-NOTES.md`](API-NOTES.md); przykładowe, zredagowane JSON-y są w sekcjach
tego dokumentu.
