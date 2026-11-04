# Prośba o zgodę na publikację aplikacji w Google Play

> Wiadomość do: **właściciela mikr.us** (adres e-mail w prywatnej korespondencji)
> Temat: **MIKR.US Manager — nieoficjalna aplikacja Android: prośba o zgodę na publikację w Google Play**

---

Dzień dobry, Panie Jakubie,

nazywam się Krzysztof Kucharski. Napisałem **nieoficjalną, darmową aplikację na Androida** do monitorowania
serwerów mikr.us — **„MIKR.US Manager”** — i chciałbym zapytać, czy wyraża Pan zgodę na jej publikację
w Google Play. Aplikacja jest w pełni darmowa (bez reklam, bez zakupów w aplikacji, bez subskrypcji),
a w kodzie i w opisie jasno zaznaczam, że **nie jest oficjalnym produktem mikr.us i nie jest z mikr.us powiązana**.

Poniżej opisuję, co potrafi, jak korzysta z API (i jak pilnuję limitów) oraz co chciałbym jeszcze z Pana pomocą
poprawić.

## Co potrafi aplikacja

- **Lista wielu serwerów** z jednego konta — `/serwery` pokazuje wszystkie serwery konta, ale każdy
  serwer ma **własny klucz API** (klucz jednego serwera nie działa dla innego) — nazwa, RAM/dysk, rozmiar
  dokupionego `/storage`, daty opłacenia VPS i storage; nowe serwery z konta dodają się same.
- **Dashboard serwera**: obłożenie RAM i dysków (także podmontowanych, np. `/cytrus`, `/storage`), obciążenie
  1 / 5 / 15 min, lista procesów (top RAM), porty, domeny, usługi cloud, ostatnie zadania (logi), dane dostępowe
  do baz (za biometrią/potwierdzeniem), restart i „amfetamina”.
- **Amfetamina**: stan (aktywna / cooldown / gotowa) z `/info` (od 2026-10-16), licznik czasu do dezaktywacji i do
  ponownej aktywacji, powiadomienia o wygaśnięciu i o końcu cooldownu.
- **Widżet na pulpicie (Jetpack Glance)**: pierścienie RAM / Dysk / Load, piorun amfetaminy oraz **okrągły
  przycisk aktywacji amfetaminy** ze stanem i czasem (np. „20 min”). Wiele instancji = wiele serwerów, interwał
  15 min lub 30 min.
- **Powiadomienia o recyklingu** (używane VPS-y po 5 zł) + ekran recyklingu z listą dostępnych serwerów.
- **Podpowiedzi „jak korzystać”** w formie krótkich animacji (bez ścian tekstu).
- **Tryb PRO** wykrywany automatycznie; **serwery Frog** obsłużone żartobliwie (nie mają API, więc nie są monitorowane).

## Jak aplikacja korzysta z API (i jak pilnuje limitów)

Zapytania są **POST**-ami z kluczem w nagłówku `Authorization`; **nie używam `/exec`** ani żadnych operacji
poza tymi poniżej. Bardzo zależy mi na tym, żeby nie nadwyrężać Waszego API, dlatego:

- **Limit i cache**: API cache'uje `/info`, `/serwery`, `/stats`, `/db`, `/porty` przez **60 s** — aplikacja ma
  **własny cache o tych samych TTL** (60 s), więc ponowne pytanie w tym oknie **w ogóle nie leci do sieci**
  i nie zużywa limitu. `/logs` cache'uję 30 s, `/cloud` i `/domain` 5 min.
- **429/5xx**: gdy serwer odmówi, aplikacja oddaje **własną, wcześniej pobraną kopię** zamiast ponawiać na siłę.
- **Limiter i jego zakres**: aplikacja pilnuje limitu własnym licznikiem — **do 5 zapytań / 10 s** (w tym
  akcje użytkownika), z czego w tle najwyżej 3, żeby amfetamina/restart nie czekały w kolejce. Zmierzyłem
  (2026-10-17), że **Wasz limit 5/10 s jest liczony per klucz API** (nie per IP ani per konto: wyczerpany
  klucz jednego serwera dostaje `429`, gdy klucz innego serwera z tego samego konta działa dalej) i że
  **trafienie w Wasz cache 60 s też zużywa slot**. Dlatego cache'uję po swojej stronie (trafienie nie leci
  do sieci), a licznik prowadzę **per klucz** — nadal nie więcej niż 5/10 s na klucz, ale bez dławienia
  serwerów wzajemnie (wdrożone i zmierzone 2026-10-17: przy dwóch kluczach żądania idą jedno po drugim,
  zamiast czekać na wspólne okno).
- **Odświeżanie**: dashboard domyślnie w trybie **manualnym** (pull-to-refresh); tryb **automatyczny**
  włącza użytkownik, a wtedy odświeżanie odbywa się **co 60 s**. Ręczne odświeżenie ma cooldown 60 s
  i działa **tylko gdy ekran jest widoczny**. Lista serwerów odświeża się **wyłącznie ręcznie**.
  Widżet odświeża się co **15 lub 30 min**.

**Z jakich endpointów korzystam**: `POST /info`, `/serwery`, `/stats`, `/logs`, `/porty`, `/domain`, `/cloud`,
`/db`, `/restart`, `/amfetamina`. (Nie używam `/exec`.)

### Ile zapytań realnie potrzeba

| Ekran / operacja | Zapytania |
|---|---|
| **Odświeżenie widżetu** | **2 zapytania**: `POST /stats` + `POST /info` — oba cache’owane po stronie API 60 s (od 2026-10-16 stan amfetaminy jest w `/info`, więc `/logs` wyleciał) |
| Dashboard (auto) | `/info` + `/stats` + `/logs` (+ `/porty`, `/domain`, `/cloud` tylko dla włączonych sekcji) |
| Lista serwerów (ręcznie) | `/serwery` + po jednym `/info` na serwer (+ `/stats` rzadko, do rozmiaru `/storage`) |

## Prośba o drobne usprawnienie w API — ✅ **ZREALIZOWANE (2026-10-16)**

Poprosiłem o **dodanie stanu amfetaminy do informacji statusowych (`/info`)** i **zostało to zrobione**:

- `amfetamina_active` — czy działa teraz (`"TAK"`/`"NIE"`),
- `amfetamina_until` — do kiedy działa (np. `"2026-10-16 11:25"`),
- `amfetamina_available_at` — kiedy znów można ją aktywować (np. `"2026-10-16 16:54"`).

Efekt dla aplikacji: widżet odświeża się **dwoma zapytaniami zamiast trzech** (oba cache’owane 60 s),
lista serwerów nie dociąga już `/logs`, a stan amfetaminy **nie wymaga liczenia z logów ani wiedzy o Mikrus PRO** —
cooldown (6 h, 4 h z PRO) wynika wprost ze znaczników. Potwierdzenie w [`API-NOTES.md`](API-NOTES.md).
Dziękuję — to realnie zmniejsza ruch do Waszego API.

## O mnie i dlaczego proszę o zgodę

To **moja pierwsza publiczna aplikacja** — traktuję ją jako naukę i portfolio. Zależy mi, żeby robić to
**uczciwie i w porozumieniu z Wami**, dlatego pytam o zgodę zamiast publikować „z zaskoczenia”.

Nie pobieram żadnych opłat i niczego nie sprzedaję w aplikacji. Jeśli z tytułu popularyzacji mikr.us coś
„skapnie” — np. darmowy miesiąc z linku polecającego, a jeszcze lepiej **dodatkowy darmowy serwer do testów** —
byłoby to dla mnie bardzo pomocne: mógłbym testować aplikację na **wielu serwerach jednocześnie** (Frog, PRO,
różne plany) i szybciej ją rozwijać dla Waszych użytkowników.

Gdyby uzyskanie zgody na Google Play wymagało czegokolwiek od Was po stronie technicznej lub formalnej
(np. reguł dot. limitów, API, nazwy/logo), chętnie się dostosuję — mogę też na Wasze życzenie udostępnić kod
źródłowy lub APK do wglądu przed publikacją.

Zrzuty ekranu z aplikacji wykonuję lokalnie z builda release (nie są wersjonowane w repozytorium).

Z góry dziękuję za czas i pozdrawiam,
**Krzysztof Kucharski**
`kkucharski.dev@gmail.com`

---

## Zrzuty ekranu (do wykonania lokalnie, poza repozytorium)

1. `01-lista-serwerow.png` — lista serwerów + animowana podpowiedź „Jak korzystać”
2. `02-dashboard.png` — dashboard: RAM, dyski (także podmontowane), obciążenie, procesy
3. `03-widget.png` — widżet na pulpicie (RAM / Dysk / Load / przycisk amfetaminy)
4. `04-recykling.png` — ekran recyklingu z listą dostępnych serwerów
5. `05-ustawienia.png` — ustawienia (recykling, podpowiedzi, „O aplikacji”)
6. `06-dodaj-serwer.png` — dodawanie serwera (nazwa + klucz API, test połączenia)
7. `07-szczegoly-serwera.png` — szczegóły serwera (plan, abonament, storage, amfetamina)
