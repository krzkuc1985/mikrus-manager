# Pola odpowiedzi API mikr.us — POTWIERDZONE

> **Notatki lokalne agenta.** Kanonem dla repozytorium jest `docs/API-NOTES.md`. Ten plik zawiera
> surowsze obserwacje i może zawierać prawdziwe identyfikatory — **nie publikować**.

Ustalone empirycznie dla serwera `srv1` (API 2026-10-06, rozszerzenie amfetaminy 2026-10-16).
Fixtures źródłowe: `references/fixtures/*.json`. Wartości wrażliwe zredagowane.

## Format dat — WAŻNE

| Źródło | Format | Strefa |
| --- | --- | --- |
| `/info`: `expires`, `expires_storage`, `lastlog_panel` | `YYYY-MM-DD HH:MM:SS` | strefa niepotwierdzona (aplikacja pokazuje surowy tekst) |
| `/info`: `amfetamina_until`, `amfetamina_available_at` | `YYYY-MM-DD HH:MM` (**bez sekund!**) | **UTC od 2026-10-22** (wcześniej czas lokalny — patrz niżej) |
| `/logs`: `when_created`, `when_done` | `YYYY-MM-DD HH:MM:SS` | **UTC** |

**Strefa pól amfetaminy zmieniła się.** 2026-10-16 (aktywacja 08:54:48 UTC) API zwracało
`amfetamina_until = "11:25"` = 09:25 UTC, czyli czas **lokalny** (Europe/Warsaw). 2026-10-22 to samo
konto: log `06:55:26` UTC + 6 h = `available_at "12:55"` (tylko UTC się zgadza), a aktywacja
`07:46` UTC → `until "08:17"` (+30 min) i `available_at "13:46"` (+6 h) — czyli **UTC**.
Dlatego `AmfetaminaCalculator` parsuje **oba warianty** i wybiera spójny z `now`: `until` aktywnej
w najbliższych ~30 min, `available_at` w najbliższych ~6 h (4 h PRO); przy remisie — UTC.
`parsePanelEpochMs` zwraca UTC. Logi zawsze w UTC.

## `/info` (200)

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
  "amfetamina_active": "TAK",
  "amfetamina_until": "2026-10-16 11:25",
  "amfetamina_available_at": "2026-10-16 16:54"
}
```

| Pole | Typ | Znaczenie |
| --- | --- | --- |
| `server_id` | string | Identyfikator serwera (`srv`). |
| `imie_id` | string | Identyfikator „imienia”/profilu (zwykle = `server_id`). |
| `server_name` | string\|null | Nazwa własna; `null` gdy nieustawiona. |
| `expires` | string | Data wygaśnięcia abonamentu VPS. |
| `expires_storage` | string\|null | Wygaśnięcie storage (może być nieobecne/`null`). |
| `param_ram` | string (MB) | RAM w megabajtach, **jako string** (np. `"1280"`). |
| `param_disk` | string (GB) | Dysk w GB, **jako string** (np. `"15"`). |
| `lastlog_panel` | string | Ostatnia aktywność w panelu. |
| `mikrus_pro` | string | `"tak"`/`"nie"` — czy plan PRO. **Tak wykrywamy PRO z API.** |
| `amfetamina_active` | string | `"TAK"`/`"NIE"` — czy amfetamina działa teraz. **Rozszerzenie z 2026-10-16.** |
| `amfetamina_until` | string | Koniec działania, np. `"2026-10-16 11:25"`; `""` gdy nieaktywna. |
| `amfetamina_available_at` | string | Najbliższy możliwy ponowny start, np. `"2026-10-16 16:54"`; `""` gdy dostępna od razu. |

### Amfetamina — pełna logika z API (od 2026-10-16)

Nie trzeba już czytać `/logs` ani znać Mikrus PRO, żeby ustalić „aktywna do kiedy” i „kiedy znów można”:

| `amfetamina_active` | `amfetamina_until` | `amfetamina_available_at` | Stan |
| --- | --- | --- | --- |
| `"TAK"` | przyszłość | przyszłość | **aktywna** (licznik do `until`) |
| `"NIE"` | `""` | przyszłość | **cooldown** (licznik do `available_at`) |
| `"NIE"` | `""` | `""` | **gotowa** — można uruchomić od razu |

- Cooldown można wyliczyć dokładnie: `available_at - until + 30 min` (6 h; 4 h z Mikrus PRO) — bez zaglądania do `mikrus_pro`.
- **Aktywacja nie działa natychmiast** — `/amfetamina` zwraca `{"msg":"zlecono aktywację ... (to zajmie do 3 minut)","task_id":3624}`,
  a `/info` pokazuje `"NIE"` jeszcze do ~3 minut. Aplikacja trzyma wtedy lokalny stan „w toku”, zamiast zgadywać wartości.
- Pole `null` (nieobecne) = starsze API → fallback na wyliczenia z `/logs` (`AmfetaminaCalculator.status`).

### Wpływ Mikrus PRO (do logiki aplikacji)

- Amfetamina: cooldown **4 h** zamiast 6 h. Od 2026-10-16 wynika to wprost z `amfetamina_available_at` + `amfetamina_until`;
  `mikrus_pro` służy już tylko jako wartość zapasowa do proporcji pierścienia w widżecie.
- Limity: do 30 dodatkowych portów TCP, do 10 dodatkowych IPv6, 50 akcji w dashboardzie, Docker na 1.0.
- To jedyne pole o PRO w `/info`; nie ma osobnego endpointu PRO.

## `/serwery` (200)

**Wymaga `srv`** — bez niego zwraca `400`. Zwraca tablicę podsumowań wszystkich serwerów konta:

```json
[
  {"server_id":"srv3","server_name":null,"expires":"2026-11-30 07:10:15","param_ram":"256","param_disk":"10"},
  {"server_id":"srv1","server_name":null,"expires":"2029-01-06 21:33:08","param_ram":"1280","param_disk":"15"}
]
```

Podsumowanie ma podzbiór pól `/info`: `server_id`, `server_name`, `expires`, `param_ram`, `param_disk`.
To potwierdza obsługę **wielu serwerów**.

## `/stats` (200) — surowe wyjścia poleceń (tekst!)

```json
{
  "free": "total ... used ... free ... Mem: 1280 742 476 ...",
  "df": "Filesystem Size Used Avail Use% Mounted on ...",
  "uptime": "08:07:37 up 35 days, ... load average: 12.67, 11.05, 10.80",
  "ps": "USER PID %CPU %MEM VSZ RSS TTY STAT START TIME COMMAND\n..."
}
```

- Wszystkie pola to **bloki tekstowe** z `free`, `df`, `uptime` i `ps auxf` — trzeba je parsować.
- RAM: z `free` (linia `Mem:` → total/used/free/available; `Swap` osobno).
- Dysk: z `df` (Size/Used/Avail/Use%/Mount) — uwaga na wiele punktów montowania (`/`, `/cytrus`, `/storage`).
- Uptime i **load average**: z `uptime`.
- Procesy: z `ps` (USER, PID, %CPU, %MEM, RSS, COMMAND).
- **CPU nie jest podane wprost.** Źródłem CPU dla dashboardu i widgetu jest **`load average` z `uptime`**
  (decyzja 2026-10-17; `/exec` jest poza zakresem aplikacji). Uwaga: `load average` w LXC jest host-wide.

## `/porty` (200)

```json
[20657, 30657]
```

Tablica liczb (porty TCP). Nie zaobserwowano rozróżnienia TCP/UDP w odpowiedzi.

## `/db` (200)

```json
{
  "mysql": "Server: mysql.mikr.us\nlogin: <user>\nHaslo: <secret>\nBaza: db_<user>",
  "psql":  "Server: psql01.mikr.us\nlogin: <user>\nHaslo: <secret>\nBaza: db_<user>",
  "mongo": "Baza zalozona\nLogin: <user>\nBaza: db_<user>\nHaslo: <secret>\nHost: mongodb.mikr.dev\nPort: 27017\n"
}
```

- Klucze: `mysql`, `psql`, `mongo`; wartości to **tekst** z polami `Server`/`login`/`Haslo`/`Baza` (`mongo` dodatkowo `Host`/`Port`).
- Sekcja wrażliwa: odsłanianie za biometrią, bez logowania, bez wysyłania dalej.

## `/cloud` (200)

- Dla konta bez usług cloud zwraca `[]`. Kształt niepustej odpowiedzi: `TODO(verify)` (potrzebne konto z usługą cloud).

## `/logs` (200)

```json
[
  {"id":"3568","server_id":"srv1","task":"restart","when_created":"2026-08-31 16:07:24","when_done":"2026-08-31 16:08:15","output":"OK\n"},
  {"id":"3567","server_id":"srv1","task":"amfetamina","when_created":"2026-08-31 10:21:30","when_done":"2026-08-31 10:22:02","output":"== AMFETAMINA ==\nDorzucilem Ci dodatkowe 512MB pamieci RAM\nPamiec wroci do normy za 30 minut\n"}
]
```

| Pole | Typ | Znaczenie |
| --- | --- | --- |
| `id` | string | ID wpisu (użyj w `/logs/ID`). |
| `server_id` | string | Serwer. |
| `task` | string | Rodzaj zadania, zaobserwowane: `restart`, `amfetamina`, `diag`. |
| `when_created` | string\|null | Start zadania. |
| `when_done` | string\|null | Zakończenie. |
| `output` | string | Wyjście tekstowe (np. `OK`, opis amfetaminy). |

**Amfetamina (potwierdzone w `output`):** dodaje **+512 MB RAM**, obowiązuje **30 minut**.
Od 2026-10-16 **nie używamy `/logs` do ustalania stanu amfetaminy** — służy do tego `/info`
(`amfetamina_active` / `amfetamina_until` / `amfetamina_available_at`). Uwaga: `when_created`/`when_done` są w **UTC**.

## Błędy (potwierdzone)

| Kod | Treść | Kiedy |
| --- | --- | --- |
| `400` | `{"error":"Nie podano numeru serwera, jest on niepoprawny lub serwer nie ma dostepu do API"}` | Brak/zły `srv` (także `/serwery` bez `srv`, a także Frog `f<ID>`). |
| `403` | `{"error":"Niepoprawny klucz API i/lub serwer nie ma dostepu do API"}` | Brak klucza albo klucz nie pasuje do tego serwera (zmieniony/unieważniony, brak dostępu do API). Potwierdzone 2026-10-16. |
| `410` | `{"error":"Serwer nie zostal znaleziony - wygasl?"}` | Serwer nieaktywny/wygasły (nieznane `srv` daje 410 niezależnie od klucza). |
| `429` | `{"error":"Zbyt wiele requestow. Limit: 5 requestow na 10 sekund"}` | Przekroczony limit tempa: 5 żądań / 10 s **per klucz API** (nie per IP, nie per konto). Bez `Retry-After`, bez `X-RateLimit-*`; odpowiedź przychodzi w ~60 ms, powrót do `200` po ~10 s. |

**Zasięg klucza — każdy serwer ma własny klucz (potwierdzone 2026-10-16, test krzyżowy na koncie testowym):**

| klucz \ `srv` | `srv1` | `srv2` |
| --- | --- | --- |
| `srv1` | `200` | `403` |
| `srv2` | `403` | `200` |

`/serwery` (dowolnym kluczem konta) zwraca **wszystkie** serwery panelu — `srv1`, `srv2`
i Frog `srv3` — ale `/info` (i pozostałe endpointy per serwer) przechodzi tylko z kluczem tego serwera.
Czyli lista konta jest szersza niż dostęp pojedynczego klucza:

- auto-dodawanie serwera z `/serwery` rób **bez klucza** (dashboard poprosi o właściwy),
- klucz trzymaj i używaj **per profil/serwer**, nie globalnie,
- `403` obsługuj prośbą o klucz / wskazówką o włączeniu dostępu do API w panelu.

## Tempo (potwierdzone)

**Limit: 5 requestów na 10 sekund — per klucz API.** W aplikacji: własny limiter `ApiRateLimiter`
(5/10 s na klucz, w tle 3/10 s), respektowanie `429` (odczekaj pełne okno ~11 s i ponów), cache klienta 60 s
dla `/info`/`/serwery`/`/stats`/`/db`/`/porty`.

### Zasięg limitu tempa — PER KLUCZ (pomiar 2026-10-17)

Wcześniejszy zapis „per klucz/IP” był niepotwierdzoną hipotezą. Zmierzone na dwóch kluczach **jednego konta**
(`srv1`, `srv2` — `/serwery` zwraca oba), z jednego publicznego IP, na tej samej krawędzi Cloudflare
(`CF-RAY: …-WAW`):

| # | Żądanie | Klucz | HTTP | Czas |
| --- | --- | --- | --- | --- |
| 1 | `POST /logs` srv=srv1 | A | 200 | 203 ms |
| 2–5 | `POST /logs` bez przerw | A | 200 | ~204 ms |
| **6** | `POST /logs` | A | **429** | 104 ms |
| 7 | `POST /logs` **natychmiast** | **B** | **200** | 181 ms |
| 8 | `POST /logs` po 11 s | A | 200 | 206 ms |

| # | `POST /stats` (endpoint z cache 60 s) | HTTP | Czas |
| --- | --- | --- | --- |
| 1 | srv=srv1, klucz A (zimno) | 200 | 1709 ms |
| 2–5 | ten sam `/stats` (z cache) | 200 | 93 / 82 / 76 / 75 ms |
| **6** | ten sam `/stats` (z cache) | **429** | 62 ms |

Wnioski (obowiązujące w kodzie):

1. **Budżet należy do klucza API** — wyczerpany klucz A dostaje `429`, a klucz B z tego samego konta, z tego
   samego IP, w tej samej sekundzie zwraca `200`. Wyklucza to limit per IP i per konto.
2. **Jeden licznik na klucz dla wszystkich endpointów** — `/info` + `/logs` dzielą budżet (krok 1 zużył slot).
3. **Trafienie w cache serwera zużywa slot** — 6. żądanie do cache'owanego `/stats` kończy się `429`,
   mimo że 5 poprzednich odpowiedzi przyszło z cache. Limit można oszczędzać **tylko po stronie klienta**
   (brak żądania = brak slotu).
4. **`429` nie niesie `Retry-After`** — trzeba samemu odczekać pełne okno (~11 s na pewno wystarcza: krok 8).
5. **Cloudflare nie cache'uje** (`cf-cache-status: DYNAMIC`, `Server: cloudflare`) — cache 60 s jest po stronie
   aplikacji mikr.us; nagłówków `X-RateLimit-*` nie ma.

Ograniczenie pomiaru: dysponuję kluczami jednego konta, więc teoretycznie „per klucz” mogłoby być
„per klucz + coś jeszcze”; per-IP i per-konto są jednak **wykluczone** przez punkt 1.

**W aplikacji (2026-10-17):** budżet jest realizowany jako **osobny licznik na klucz** — `ApiRateLimiter`
(`app/src/main/java/dev/kkucharski/mikrusmanager/data/remote/interceptor/RateLimitInterceptor.kt`): 5/10 s na klucz,
tło najwyżej 3/10 s na klucz (2 sloty zostają na akcję użytkownika, która nie czeka za kolejką tła), klucz mapy
to skrót SHA-256 nagłówka `Authorization` (plaintekst klucza nie trafia do pamięci mapy), mapa ma
`MAX_KEYS = 16` i czyszczenie wygasłych wpisów. Własny nagłówek `X-Mikrus-Priority` jest zdejmowany przed
wysłaniem żądania. Kontrpróba na emulatorze (2 klucze × 2 zapytania w jednym odświeżeniu widgetów): przy
liczniku globalnym czwarte żądanie czekało do `pierwsze + 10,15 s`, przy licznikach per klucz poszło
natychmiast (przerwy = tylko czas odpowiedzi API).
