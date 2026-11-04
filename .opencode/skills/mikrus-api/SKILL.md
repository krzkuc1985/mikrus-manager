---
name: Mikrus API
description: Kontrakt, uwierzytelnianie i zasady użycia publicznego API api.mikr.us (VPS) — używaj przy implementacji klienta API, modeli, obsługi błędów i limitów
---

# Skill: Mikrus API

Źródło: <https://api.mikr.us/> · klucz API: <https://mikr.us/panel/?a=api>.

## Uwierzytelnianie i format

- Bazowy adres: `https://api.mikr.us`.
- Metoda: **POST** (formularz `application/x-www-form-urlencoded`).
- Nazwa serwera w polu `srv`, klucz w polu `key` **lub** w nagłówku `Authorization`.
  W aplikacji stosuj nagłówek `Authorization` — nie umieszczaj klucza w query stringu ani w logach.
- Domyślnie odpowiedź w **JSON**. Dopisek `.bash` do ścieżki (np. `/info.bash`) zwraca zmienne shellowe —
  w aplikacji **nie używamy** `.bash`.
- Moduł `/serwery` nie wymaga `srv` (zwraca wszystkie serwery konta).

## Endpointy

| Ścieżka | Metoda | Parametry | Rodzaj | Cache | Opis |
| --- | --- | --- | --- | --- | --- |
| `/info` | POST | `srv`,`key` | read | 60 s | Informacje o serwerze (m.in. RAM, dysk, wygaśnięcie, **stan amfetaminy**). |
| `/serwery` | POST | `srv`,`key` | read | 60 s | Tablica podsumowań wszystkich serwerów konta (**wymaga `srv`**, inaczej 400). |
| `/stats` | POST | `srv`,`key` | read | 60 s | **Surowe wyjścia tekstowe** `free`, `df`, `uptime`, `ps` — do parsowania. |
| `/porty` | POST | `srv`,`key` | read | 60 s | Przypisane porty TCP/UDP. |
| `/db` | POST | `srv`,`key` | read/wrażliwe | 60 s | Dane dostępowe do baz (psql/mysql/mongo). |
| `/cloud` | POST | `srv`,`key` | read | — | Usługi cloud konta + statystyki. |
| `/logs` | POST | `srv`,`key` | read | — | Ostatnie 10 wpisów logów. |
| `/logs/ID` | POST | `srv`,`key` | read | — | Konkretny wpis logu (w aplikacji **nieużywane** — wystarcza lista `/logs`). |
| `/restart` | POST | `srv`,`key` | **mutacja** | — | Restart serwera. |
| `/amfetamina` | POST | `srv`,`key` | **mutacja** | — | Turbo: +RAM, zdjęty limit zapisu (30 min, 1×/6 h, nie FROG). |
| `/exec` | POST | `srv`,`key`,`cmd` | **mutacja** | — | Wykonanie polecenia; limit **60 s**. **Nieużywane w aplikacji** (poza zakresem). |
| `/upload` | POST | `srv`,`key`,`dest_dir`,`mode`,`files[]` | **mutacja** | — | Multipart; max 20 plików / 20 MB. |
| `/domain` | POST | `srv`,`key`,`port`,`domain` | **mutacja** | — | Nadanie domeny; `domain=-` = auto. |

Dokładne kształty JSON trzeba **potwierdzić empirycznie** — patrz `references/response-fields.md`.
Nie zgaduj nazw pól.

## Zasady użycia (ważne)

- **Twardy limit tempa: 5 requestów na 10 sekund — liczone PER KLUCZ API** (potwierdzone pomiarem 2026-10-17,
  szczegóły w `references/response-fields.md` → „Zasięg limitu tempa”). Nie per IP i nie per konto panelu.
  Tempa pilnuje własny limiter (patrz niżej) — **nie ustawiaj „ręcznych” odstępów w warstwie repozytoriów**.
  Odpowiedź `429` obsłuż odczekaniem pełnego okna (~11 s). Konsekwencje projektowe:
  - **Jeden licznik na klucz obejmuje wszystkie endpointy tego klucza** — `/info` + `/stats` + `/logs` dzielą
    jeden budżet 5/10 s.
  - **Trafienie w cache 60 s też zużywa slot** — `429` pojawia się przy 6. żądaniu nawet do endpointu, który
    odpowiada z cache (zmierzone: 5× `200`, 6. → `429`). Oszczędność daje wyłącznie cache po stronie klienta.
  - **Klient trzyma osobny licznik per klucz** (5/10 s, w tle 3/10 s z rezerwą na akcję użytkownika), a nie
    jeden wspólny dla wszystkich kluczy — inaczej odświeżanie jednego serwera dławi pozostałe i marnuje budżet.
    Tak działa `ApiRateLimiter` (`data/remote/interceptor/RateLimitInterceptor.kt`): budżet liczy się **per klucz**,
    a kluczem mapy jest skrót SHA-256 nagłówka `Authorization` (plaintekst klucza nie trafia do mapy; mapa ma
    limit rozmiaru i czyszczenie wygasłych wpisów). Klucz wysyła ograniczoną liczbę żądań, więc programista
    **nie musi** sam pilnować odstępów w warstwie repozytoriów — limiter czeka zamiast dostać `429`
    (czekanie jest lepsze niż zmarnowane żądanie; żądanie użytkownika ma priorytet i nie czeka za kolejką tła).
  - **Odpowiedź `429` nie ma `Retry-After`**; klucz wraca po ~10 s, więc ponawiaj po ~11 s (`RETRY_AFTER_MS`).
  - **Pomiar tych reguł:** `scripts/probe-ratelimit.ps1` (czyta klucze z `secrets/mikrus.local.json`,
    w wydruku podmienia je na `REDACTED`; sekwencja „6× `/logs` kluczem A → `429`, potem klucz B → `200`”
    to dowód, że budżet jest per klucz). Zużywa limit — uruchamiaj świadomie.
- **Stan amfetaminy bierz z `/info`** (`amfetamina_active`, `amfetamina_until`, `amfetamina_available_at`, rozszerzenie
  2026-10-16) — nie trzeba do tego `/logs` ani `mikrus_pro`. To pozwala ograniczyć ruch aplikacji i widżetu
  do `/stats` + `/info` (dwa cache'owane odczyty). Aktywacja jest **asynchroniczna (do 3 minut)** —
  **HTTP 200 = zlecenie przyjęte**: aplikacja może od razu pokazać stan aktywny (optymistycznie, +512 MB)
  i skorygować po ~4 min, jeśli `/info` nadal mówi `NIE`. Nie zmyślaj wartości bez znacznika startu.
- **Nie przesadzaj z liczbą requestów.** `/info`, `/serwery`, `/stats`, `/db`, `/porty` mają cache 60 s po stronie
  serwera — odpytywanie częściej nie daje świeższych danych, a obciąża usługę. Uwaga: cache serwera
  **nie chroni limitu** (patrz wyżej) — pominięcie sieci robi dopiero cache klienta (odpowiedź syntetyczna).
  API stoi za Cloudflare (`Server: cloudflare`, `cf-cache-status: DYNAMIC`), więc cache 60 s należy do
  aplikacji mikr.us, nie do CDN.
- **CPU nie ma wprost w `/stats`** (tylko `load average` z `uptime` i `%CPU` procesów z `ps`). Dlatego źródłem CPU
  dla dashboardu i widgetu jest **`load average` z `uptime`** — `/exec` jest poza zakresem aplikacji.
  Uwaga: `load average` w LXC jest **host-wide**.
- `/restart`, `/amfetamina`, `/upload`, `/domain` **zmieniają stan** — zawsze potwierdzenie w UI,
  brak automatycznych retry mutacji przy błędzie/timeoucie (ryzyko podwójnego efektu).
- `/db` traktuj jako wrażliwe: nie loguj, odsłaniaj za biometrią, nie wysyłaj do krytyki/telemetrii.

## Błędy

Serwer zwraca sensowne kody HTTP i kopertę `{"error":"..."}` (potwierdzone przykłady):

- `400` — `{"error":"Nie podano numeru serwera, jest on niepoprawny lub serwer nie ma dostepu do API"}` (np. brak/zły `srv`, także `/serwery` bez `srv`, a także Frog `f<ID>` — nie ma API).
- `403` — `{"error":"Niepoprawny klucz API i/lub serwer nie ma dostepu do API"}` — **brak lub zły klucz**
  (potwierdzone 2026-10-16 dla pustego i niepoprawnego klucza). W aplikacji 403 przy `/info` + `/stats`
  traktujemy jako powód do ponownego podania klucza (okno „Podaj klucz API”).
- `410` — `{"error":"Serwer nie zostal znaleziony - wygasl?"}` (serwer nieaktywny/wygasły; nieznane `srv` daje 410 niezależnie od klucza).
- `429` — `{"error":"Zbyt wiele requestow. Limit: 5 requestow na 10 sekund"}` (limit tempa; odczekaj
  **pełne okno ~11 s** i ponów — szybsze ponowienie trafia w to samo okno i marnuje zapytanie).

**Zasięg klucza — każdy serwer ma WŁASNY klucz (potwierdzone 2026-10-16, test krzyżowy):**
`/serwery` zwraca **wszystkie serwery konta panelu**, ale `/info` (i pozostałe endpointy per serwer)
działa tylko z kluczem tego serwera:

| klucz \ `srv` | `srv1` | `srv2` |
|---|---|---|
| `srv1` | `200` | `403` |
| `srv2` | `403` | `200` |

Ten sam klucz/`srv` → `200`; dowolna inna para → `403` („Niepoprawny klucz API…”). Dlatego:

- **Nie zakładaj, że klucz aktywnego profilu zadziała dla nowo wykrytego serwera** — przy auto-dodawaniu
  z `/serwery` zakładaj profil **bez klucza** i poproś o niego na dashboardzie (albo daj użytkownikowi
  wybór), bo wklejenie cudzego klucza kończy się `403` i marnowaniem limitu.
- Klucz zapisuj **per profil/serwer**, nigdy globalnie.
- Frog (`f<ID>`) nie ma API w ogóle (`400`), więc nie ma o co pytać.

Model błędów w aplikacji:

1. Rozróżnij: błąd sieci/offline, timeout, HTTP 4xx (konfiguracja/klucz/serwer), HTTP 5xx (po stronie mikr.us), błąd cooldownu amfetaminy.
2. Komunikaty po polsku, przyjazne (np. 410 → „Serwer nieaktywny lub abonament wygasł”).
3. Retry z backoffem tylko dla błędów przejściowych i tylko dla operacji **read**.
4. Nie ujawniaj w UI treści technicznych zawierających klucz; filtruj logi.

## Sugerowana implementacja (Kotlin)

```kotlin
interface MikrusApi {
    @FormUrlEncoded
    @POST("info")
    suspend fun info(@Field("srv") srv: String): ServerInfo

    @FormUrlEncoded
    @POST("serwery")
    suspend fun servers(): List<ServerSummary>
    // ... reszta endpointów
}
```

- Klucz wstrzykuj przez OkHttp `Interceptor` (nagłówek `Authorization`), nie przez pola w każdym wywołaniu.
- `srv` i klucz pochodzą z aktywnego profilu serwera (patrz skill `mikrus-android-architecture`).
- Dla `/amfetamina` stan bierz z `/info` (`amfetamina_active` / `until` / `available_at`): aktywacja trwa 30 min
  i jest **zleceniem asynchronicznym (do 3 min)**, a cooldown (6 h, 4 h z PRO) wynika z `available_at`.
  Na FROG (`f<ID>`) amfetamina nie działa.

## Powiązane materiały

- `docs/API-NOTES.md` — **kanon kontraktu** (potwierdzone pola, błędy, tempo); czytelny dla człowieka.
- `docs/API-RESPONSES.md` — surowe obserwacje i pełne pomiary.
- `references/response-fields.md` — notatki warsztatowe agenta (lokalne, nie w repo).
- `references/fixtures.md` — jak przechwytywać i zapisywać przykładowe odpowiedzi (**tylko lokalnie**).
- Reguły domen (auto): `*.tojest.dev`, `*.bieda.it`, `*.toadres.pl`, `*.byst.re` (potwierdzić w panelu).
