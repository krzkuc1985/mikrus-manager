# API mikr.us — notatki o kontrakcie (dla czytających kod)

Zwięzły, oczyszczony zapis **potwierdzonych empirycznie** zachowań publicznego API
`https://api.mikr.us/`. Wszystkie identyfikatory serwerów, nazwy i hasła zastąpiono
placeholderami. Pełny, surowy zapis obserwacji (w tym pomiary tempa) jest w
[`API-RESPONSES.md`](API-RESPONSES.md).

- Klucz API: <https://mikr.us/panel/?a=api>
- Metoda: **POST**, `application/x-www-form-urlencoded`
- Parametry: `srv` (nazwa serwera) i `key` (klucz API) albo nagłówek `Authorization`
- Odpowiedź: JSON; wariant `.bash` (np. `/info.bash`) zwraca zmienne shellowe
- Cache po stronie API: **60 s** dla `/info`, `/serwery`, `/stats`, `/db`, `/porty`
- Limit tempa: **5 żądań / 10 s na klucz API** (szczegóły w sekcji „Tempo”)

> `TODO(verify)` oznacza pole lub kształt odpowiedzi, którego nie udało się potwierdzić.
> Aplikacja takich pól nie zakłada „na wiarę” — parsuje je tolerancyjnie albo ich nie używa.

---

## Format dat — najczęstsze źródło błędów

| Źródło | Format | Strefa |
| --- | --- | --- |
| `/info`: `expires`, `expires_storage`, `lastlog_panel` | `YYYY-MM-DD HH:MM:SS` | niepotwierdzona — aplikacja pokazuje surowy tekst |
| `/info`: `amfetamina_until`, `amfetamina_available_at` | `YYYY-MM-DD HH:MM` (**bez sekund**) | **UTC** od 2026-10-22; wcześniej czas lokalny |
| `/logs`: `when_created`, `when_done` | `YYYY-MM-DD HH:MM:SS` | **UTC** |

Pola amfetaminy zmieniły strefę w trakcie rozwoju API. `AmfetaminaCalculator` parsuje **oba warianty**
i wybiera ten spójny z bieżącym czasem: `until` aktywnej w najbliższych ~30 min,
`available_at` w najbliższych ~6 h (4 h dla PRO); przy remisie — UTC. `parsePanelEpochMs` zwraca UTC.
Logi zawsze w UTC.

---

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
| `server_id` | string | Identyfikator serwera. |
| `imie_id` | string | Identyfikator profilu (zwykle równy `server_id`). |
| `server_name` | string\|null | Przydomek z panelu; `null`, gdy nieustawiony. |
| `expires` | string | Wygaśnięcie abonamentu VPS. |
| `expires_storage` | string\|null | Wygaśnięcie dokupionego storage. |
| `param_ram` | string (MB) | RAM **jako string**, np. `"1280"`. |
| `param_disk` | string (GB) | Dysk **jako string**, np. `"15"`. |
| `lastlog_panel` | string | Ostatnia aktywność w panelu. |
| `mikrus_pro` | string | `"tak"`/`"nie"` — jedyne miejsce, w którym widać PRO. |
| `amfetamina_active` | string | `"TAK"`/`"NIE"` — czy amfetamina działa. |
| `amfetamina_until` | string | Koniec działania; `""`, gdy nieaktywna. |
| `amfetamina_available_at` | string | Najbliższy ponowny start; `""`, gdy dostępna od razu. |

### Amfetamina

| `active` | `until` | `available_at` | Stan |
| --- | --- | --- | --- |
| `"TAK"` | przyszłość | przyszłość | **aktywna** — licznik do `until` |
| `"NIE"` | `""` | przyszłość | **cooldown** — licznik do `available_at` |
| `"NIE"` | `""` | `""` | **gotowa** — można uruchomić |

- Cooldown wynika wprost z API: `available_at − until + 30 min` = 6 h (4 h z PRO). Nie trzeba znać `mikrus_pro`.
- **Aktywacja jest asynchroniczna**: `/amfetamina` zwraca `{"msg":"… (to zajmie do 3 minut)","task_id":…}`,
  a `/info` przez ~3 minuty pokazuje jeszcze `"NIE"`. Aplikacja trzyma wtedy lokalny stan „w toku”.
- Efekt aktywacji (potwierdzony w `/logs`): **+512 MB RAM na 30 minut**.
- Brak pól (starsze API) → fallback na wyliczenia z `/logs` (`AmfetaminaCalculator.status`).

### Mikrus PRO

- Amfetamina: cooldown **4 h** zamiast 6 h.
- Limity: +30 portów TCP, +10 IPv6, 50 akcji w dashboardzie, Docker 1.0.
- W API widoczne **wyłącznie** jako `mikrus_pro` w `/info` — nie ma osobnego endpointu.

---

## `/serwery` (200)

**Wymaga `srv`** — bez niego `400`. Zwraca tablicę podsumowań **wszystkich** serwerów konta:

```json
[
  {"server_id":"srv1","server_name":null,"expires":"2026-11-30 07:10:15","param_ram":"256","param_disk":"10"},
  {"server_id":"srv2","server_name":null,"expires":"2029-01-06 21:33:08","param_ram":"1280","param_disk":"15"}
]
```

Podsumowanie to podzbiór `/info`: `server_id`, `server_name`, `expires`, `param_ram`, `param_disk`.

---

## `/stats` (200) — surowe wyjścia poleceń

```json
{
  "free": "total ... used ... free ... Mem: 1280 742 476 ...",
  "df": "Filesystem Size Used Avail Use% Mounted on ...",
  "uptime": "08:07:37 up 35 days, ... load average: 12.67, 11.05, 10.80",
  "ps": "USER PID %CPU %MEM VSZ RSS TTY STAT START TIME COMMAND\n..."
}
```

- Wszystkie pola to **bloki tekstowe** z `free`, `df`, `uptime` i `ps auxf` — trzeba je parsować.
- RAM: `free`, linia `Mem:` (total/used/free/available), `Swap` osobno.
- Dysk: `df` — wiele punktów montowania (`/`, `/cytrus`, `/storage`).
- Load average: `uptime`.
- Procesy: `ps` (USER, PID, %CPU, %MEM, RSS, COMMAND).
- **CPU nie jest podane wprost.** Dashboard i widget używają `load average` z `uptime`;
  `/exec` jest świadomie poza zakresem aplikacji. Uwaga: w LXC `load average` jest **host-wide**
  i nie opisuje kontenera.

---

## `/porty` (200)

```json
[20001, 30001]
```

Tablica liczb — przypisane porty. Brak rozróżnienia TCP/UDP w odpowiedzi.

---

## `/db` (200)

```json
{
  "mysql": "Server: mysql.mikr.us\nlogin: user1\nHaslo: <secret>\nBaza: db_user1",
  "psql":  "Server: psql01.mikr.us\nlogin: user1\nHaslo: <secret>\nBaza: db_user1",
  "mongo": "Baza zalozona\nLogin: user1\nBaza: db_user1\nHaslo: <secret>\nHost: mongodb.mikr.dev\nPort: 27017\n"
}
```

- Klucze: `mysql`, `psql`, `mongo`; wartości to **tekst** (`Server`/`login`/`Haslo`/`Baza`,
  dla mongo dodatkowo `Host`/`Port`).
- Sekcja wrażliwa: odsłaniana po biometrii, nigdy nie logowana i nie wysyłana dalej.

---

## `/cloud` (200)

Konto bez usług cloud zwraca `[]`. Kształt niepustej odpowiedzi: `TODO(verify)`.
Parser czyta luźno: `name`/`id`/`service`/`type` + pozostałe pola skalarne jako opis.

---

## `/logs` (200)

```json
[
  {"id":"1001","server_id":"srv1","task":"restart","when_created":"2026-08-31 16:07:24","when_done":"2026-08-31 16:08:15","output":"OK\n"},
  {"id":"1000","server_id":"srv1","task":"amfetamina","when_created":"2026-08-31 10:21:30","when_done":"2026-08-31 10:22:02","output":"== AMFETAMINA ==\nDorzucilem Ci dodatkowe 512MB pamieci RAM\n…\n"}
]
```

| Pole | Typ | Znaczenie |
| --- | --- | --- |
| `id` | string | ID wpisu (użyj w `/logs/{ID}`). |
| `server_id` | string | Serwer. |
| `task` | string | Zaobserwowane: `restart`, `amfetamina`, `diag`. |
| `when_created` | string\|null | Start zadania (UTC). |
| `when_done` | string\|null | Zakończenie (UTC). |
| `output` | string | Wyjście tekstowe, np. `OK`. |

Od 2026-10-16 stan amfetaminy bierzemy z `/info`, a nie z `/logs`.

---

## `/domain` (200)

```json
[{"name":"app.example.com"}]
```

- **Bez** pól `port`/`domain` → odczyt przypisanych domen (tablica).
- Z polami `port` + `domain` (lub `-`, by system nadał) → ustawienie domeny (mutacja).
- Kształt odpowiedzi mutacji: `TODO(verify)`.

---

## Endpointy mutujące — używane ostrożnie

| Endpoint | Uwagi |
| --- | --- |
| `POST /restart` | Efekt potwierdzony w `/logs` (`task: restart`, `output: OK`). W aplikacji za biometrią. |
| `POST /amfetamina` | Asynchroniczne, do ~3 min. Nie działa na Frog. |
| `POST /domain` | Tworzy/zmienia subdomenę. Odpowiedź: `TODO(verify)`. |
| `POST /upload` | Multipart: `dest_dir`, `mode`, `files[]`; limit 20 plików / 20 MB. Odpowiedź: `TODO(verify)`. |
| `POST /exec` | **Świadomie nieużywane w aplikacji** — brak dowolnych poleceń. Limit 60 s. |

---

## Błędy (potwierdzone)

| Kod | Treść | Kiedy |
| --- | --- | --- |
| `400` | `{"error":"Nie podano numeru serwera, jest on niepoprawny lub serwer nie ma dostepu do API"}` | Brak/zły `srv`; także `/serwery` bez `srv` i Frog `f<ID>`. |
| `403` | `{"error":"Niepoprawny klucz API i/lub serwer nie ma dostepu do API"}` | Brak klucza, klucz innego serwera, brak dostępu do API w panelu. |
| `410` | `{"error":"Serwer nie zostal znaleziony - wygasl?"}` | Serwer nieaktywny/wygasły (nieznane `srv`). |
| `429` | `{"error":"Zbyt wiele requestow. Limit: 5 requestow na 10 sekund"}` | Przekroczony limit tempa. Bez `Retry-After`. |

### Zasięg klucza — każdy serwer ma własny klucz

| klucz \ `srv` | `srv1` | `srv2` |
| --- | --- | --- |
| `srv1` | `200` | `403` |
| `srv2` | `403` | `200` |

`/serwery` działa z kluczem **dowolnego** serwera konta i zwraca wszystkie serwery panelu,
ale `/info` i pozostałe endpointy per serwer wymagają klucza **tego** serwera.

Konsekwencje w aplikacji:

- serwer dodany z `/serwery` powstaje **bez klucza** — aplikacja prosi o niego osobno,
- klucz jest trzymany i używany **per profil**, nie globalnie,
- `403` kończy się prośbą o klucz lub wskazówką o włączeniu API w panelu.

---

## Tempo

**5 żądań / 10 s — per klucz API** (zmierzone 2026-10-17, nie założone).

- Budżet należy do klucza: wyczerpany klucz A dostaje `429`, a klucz B z tego samego konta
  i IP w tej samej sekundzie zwraca `200`. Per-IP i per-konto są wykluczone.
- Jeden licznik obejmuje **wszystkie** endpointy klucza (`/info` + `/logs` dzielą budżet).
- **Trafienie w cache 60 s również zużywa slot** — limit oszczędza tylko cache po stronie klienta
  (brak żądania = brak slotu).
- `429` nie niesie `Retry-After`; pełne okno to ~11 s.
- Cloudflare nie cache'uje (`cf-cache-status: DYNAMIC`), brak nagłówków `X-RateLimit-*`.

W aplikacji: `ApiRateLimiter` w `RateLimitInterceptor.kt` — 5/10 s na klucz, w tle 3/10 s
(2 sloty zostają dla akcji użytkownika), mapa kluczowana **SHA-256** nagłówka `Authorization`,
maks. 16 kluczy. Własny nagłówek `X-Mikrus-Priority` jest zdejmowany przed wysłaniem.

---

## Źródła poza `api.mikr.us`

- `https://mikr.us/recykling.txt` — publiczna lista recyklingu, format
  `id;wersja;RAM/dysk;dni=NN;status=...`. Statusy: `wolny`, `opłacany`; każdy inny → `UNKNOWN` (❓ w UI).
  Pusty plik zwraca `Baza jest aktualnie pusta`.
- `https://status.mikr.us/status/mikrus` — publiczny status infrastruktury (bez auth).
- WebSSH: `https://<srv>.mikrus.cc`; SSH: `ssh root@<srv>.mikrus.us -p <port>`.
- Komendy na serwerze: `vpn help`, `stack`, `domena <port> [domena]`.
- MCP: <https://mikr.us/panel/?a=mcp> — domyślnie wyłączony.
- Deep-linki panelu: `?a=api`, `?a=upgrade`, `?a=dpa`, `?a=mcp`.

---

## Ograniczenia aplikacji

- `/exec` jest **poza zakresem** — aplikacja nie wysyła dowolnych poleceń.
- Klucz API nigdy nie trafia do logów, analityki ani cache w postaci jawnej.
- Dane z `/db` są ulotne: pokazywane po biometrii, bez zapisu na dysk.
