# Google Play — Data Safety (arkusz odpowiedzi)

Dokument pomocniczy do wypełnienia formularza **Data safety** w Play Console.
Stan na wersję **1.0.3** (2026-10-30).

## Podsumowanie

| Pytanie | Odpowiedź |
| --- | --- |
| Czy aplikacja zbiera lub udostępnia dane użytkownika? | **Nie** (deweloper nie otrzymuje danych) |
| Czy dane są szyfrowane w tranzycie? | **Tak dla API i stron mikr.us (HTTPS).** Jedno jednorazowe sprawdzenie redirectu `http://<srv>.mikrus.xyz/` jest HTTP i zawiera tylko nazwę `srv` — bez klucza API i bez danych osobowych |
| Czy użytkownik może zażądać usunięcia danych? | **Tak** — usunięcie profilu / wyczyszczenie danych / odinstalowanie |
| Reklamy | **Brak (obecnie)** — jeśli dojdą, zaktualizuj arkusz i politykę |
| Analityka / telemetria / crash reporting | **Brak** |
| SDK podmiotów trzecich | **Brak** (tylko AndroidX/OkHttp/Retrofit/Glance/WorkManager) |
| Zakupy w aplikacji | **Brak** |
| Konto użytkownika | **Brak** |

## Co jest przetwarzane lokalnie (nie „zbierane” przez dewelopera)

- **Klucze API mikr.us** — `EncryptedSharedPreferences` + Android Keystore; wysyłane wyłącznie do
  `api.mikr.us` w nagłówku `Authorization`, aby wykonać żądanie użytkownika.
- **Profile serwerów** (nazwa/alias/id) — lokalnie.
- **Ostatnie dane serwerów** (RAM, dysk, obciążenie, stan amfetaminy) — lokalnie, do podglądu/offline.
- **Ustawienia aplikacji i widgetów** — lokalnie.
- **Dane `/db`** — **nie zapisywane trwale**; tylko w pamięci po biometrii, znikają po zamknięciu.

## Status infrastruktury

- `https://status.mikr.us/api/list` — publiczny JSON z listą hostów/usług; bez klucza API.
  Aplikacja odpytuje go co 15 min (WorkManager), tylko gdy monitorowanie statusu jest włączone.
- `http://<srv>.mikrus.xyz/` — **jednorazowe** sprawdzenie przekierowania do hosta przy dodaniu
  serwera lub odświeżeniu listy; bez klucza API. Frog nie jest sprawdzany.
- Nazwa hosta jest zapisywana lokalnie razem z ostatnim statusem; nie wysyłamy jej do dewelopera.

## Przesyłanie do usługi mikr.us

Aplikacja wysyła do `api.mikr.us`:
- klucz API (nagłówek `Authorization`),
- nazwę serwera (`srv`) i parametry endpointu.

Jest to **funkcjonalność aplikacji** (monitorowanie serwerów użytkownika), a nie zbieranie danych przez dewelopera.
Nie wysyłamy nic do dewelopera ani do analityki.

## Uprawnienia — uzasadnienie w Play

| Uprawnienie | Po co |
| --- | --- |
| `INTERNET` | pobieranie danych z API mikr.us i publicznych plików |
| `POST_NOTIFICATIONS` | powiadomienia o amfetaminie i recyklingu (opcjonalne) |
| `SCHEDULE_EXACT_ALARM` | **nieużywane** — odświeżanie widgetu 15/30 min i lokalny licznik amfetaminy korzystają z alarmów **niedokładnych** (`setAndAllowWhileIdle`); nie deklarujemy tego uprawnienia, bo nie spełnia polityki Google Play |
| `RECEIVE_BOOT_COMPLETED` | ponowne zaplanowanie widgetu po restarcie |
| Biometria (systemowa) | odsłonięcie `/db` i potwierdzenie restartu |

## Usuwanie danych

- Profil: Ustawienia/lista → usuń serwer (kasuje też klucz i wspólną migawkę danych).
- Wszystkie dane: Ustawienia systemowe → Aplikacje → MIKR.US Manager → Wyczyść dane.
- Odinstalowanie aplikacji usuwa wszystkie dane lokalne.

## Do potwierdzenia przed publikacją

- [ ] Publiczny URL polityki prywatności (hosting `docs/PRIVACY.md`).
- [ ] Adres e-mail dewelopera w Play Console: `kkucharski.dev@gmail.com`.
- [ ] Jeśli w przyszłości dojdzie analityka/crash reporting lub **reklamy** — **zaktualizuj ten arkusz
      i politykę** (wskaż dostawcę SDK i zakres danych).
- [ ] Grupa docelowa w Play Console: aplikacja jest narzędziem dla użytkowników VPS, **nie jest kierowana
      do dzieci**; treści nie są niedozwolone dla dzieci (patrz polityka, pkt 8).
- [ ] Sprawdź, czy Play nie zakwalifikuje klucza API jako „Personal info → User IDs”
      (to poświadczenie usługi, nie identyfikator użytkownika; w razie wątpliwości opisz w komentarzu do recenzji).
