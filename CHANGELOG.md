# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/pl/1.1.0/), wersjonowanie: [SemVer](https://semver.org/lang/pl/).
Schemat i checklista wydania: `docs/VERSIONING.md`.

## [1.0.8] — 2026-11-30

### Stabilność widgetu i nawigacji

- Naprawiony crash przy przejściu z widgetu do dashboardu na zimnym starcie:
  nawigacja czeka teraz na ustawienie grafu `NavController`, zamiast wywoływać
  `navigate()` zbyt wcześnie (`Navigation graph has not been set`).
- Naprawiony NPE w `ServersViewModel`: stan `Mutex`/retry jest inicjalizowany przed
  uruchomieniem korutyn w `init`, więc dashboard nie zamyka się natychmiast po otwarciu.
- Odświeżanie widgetu używa **expedited WorkManager** na Androidzie 12+, żeby nie
  czekało w kolejce, gdy system lub Samsung uzna aplikację za ograniczoną w tle.
- Naprawiony crash `Expedited jobs cannot be delayed`: expedited work nie jest już
  łączony z `setInitialDelay` (dotyczyło m.in. wyjścia z aplikacji).
- Dodane logi `MikrusWidget` dla alarmów, harmonogramu, startu workera i pominiętych
  odświeżeń — łatwiejsza diagnostyka na urządzeniu.
- W Ustawieniach nowa karta **„Niezawodność widgetu”**: pokazuje stan optymalizacji
  baterii i prowadzi do systemowych ustawień baterii.

### Weryfikacja

- **527 testów jednostkowych/integracyjnych** i **7 testów Compose UI**; `assembleDebug`
  i `testDebugUnitTest` bez błędów.

## [1.0.5] — 2026-11-04

### Lista serwerów na koncie

- Ekran dodawania serwera pokazuje na liście „serwery na koncie” tylko `server_id` i parametry
  (RAM/dysk); `server_name` nie jest już wyświetlany, bo bywa długi i nie pomaga w wyborze.
- Regresja `AddServerAccountRowTest` pilnuje braku `server_name` w wierszu.

### Polityka prywatności

- Dokument 1.6 (4 listopada 2026): konfiguracja widgetu obejmuje również sposób wyświetlania nazwy
  (`server_id`/`server_name`); bez zmian kategorii danych, odbiorców i braku analityki.

### Weryfikacja

- **527 testów jednostkowych/integracyjnych** i **7 testów Compose UI**; `assembleDebug` i
  `lintDebug` bez błędów.

## [1.0.4] — 2026-11-03

### Wieloserwerowość i izolacja danych

- Każdy profil ma **własny klucz API** (szyfrowany w Android Keystore); brak globalnego klucza
  i brak możliwości użycia klucza innego profilu. Cache i migawki są powiązane z odciskiem klucza.
- Import wszystkich serwerów z `/serwery`, profile bez klucza oraz metadane (RAM, dysk, termin).
- Aktywny profil jest zapisywany **przed** nawigacją do dashboardu — pierwsze kliknięcie serwera
  otwiera właściwy dashboard (koniec z wyświetlaniem poprzedniego VPS).
- Atomowe operacje profili, ochrona importu i trwały licznik identyfikatorów.

### Dashboard i niezawodność

- Sesje dashboardu z kontrolą generacji, latest-wins i anulowaniem nieaktualnych operacji;
  spóźnione odpowiedzi API nie nadpisują danych innego serwera.
- Cache 60 s i wspólna baza `/info` + `/stats` dla dashboardu, listy i widgetu; sekcje sieciowe
  dociągane leniwie. Ostatnie dane pozostają widoczne bez sieci.
- Odporność na błąd odczytu sekretu: brak fałszywego „brak klucza”, ponowienie z backoffem.
- Nieudane `/info` (sieć, 403, brak pola) nie czyści zapisanej nazwy serwera — `server_name`
  znika tylko wtedy, gdy API zwróci nową, niepustą nazwę lub użytkownik usunie profil.

### Widget

- Wiele instancji dla różnych serwerów, interwał 15/30 min, wybór pierścieni (RAM, dysk, storage,
  load, amfetamina) i akcja turbo.
- **Wyświetlana nazwa serwera**: `server_id` (domyślnie) albo `server_name`; wybór nazwy jest
  nieaktywny, gdy serwer nie ma nazwy, a widżet wtedy pokazuje `server_id`.
- Wspólny stan amfetaminy i statusu hosta; powiadomienia o wygaśnięciu i dostępności turbo.

### Status i powiadomienia

- Wykrywanie hosta VPS (`srvNN`) i publiczny status infrastruktury; pill na liście/dashboardzie,
  powiadomienia o pogorszeniu i powrocie do normy.
- Powiadomienia o amfetaminie oraz o nowych serwerach w recyklingu.

### Interfejs

- `server_id` jako główny tekst nagłówka, `server_name` drugą linią; kłódka przy braku klucza
  o wysokości pigułki statusu.
- Kompaktowy konfigurator widgetu (jeden wiersz wyboru nazwy, bez zbędnych opisów).
- Teksty wielowierszowe (Ustawienia, Recykling, karta polecająca, okna klucza API i konfiguracji
  widgetu, polityka prywatności) mają wyrównanie obustronne.

### Stabilizacja i testy

- `invalidateSession()` anuluje oczekujące ponowienie odczytu klucza należące do starej sesji.
- Testy dashboardu sprzątają `viewModelScope` także przy niepowodzeniu asercji.
- **525 testów jednostkowych/integracyjnych** i **7 testów Compose UI** na emulatorze API 36;
  w tym regresje kolejności otwierania serwerów, izolacji kluczy, spóźnionych odpowiedzi,
  cache i bezpieczeństwa sesji.

### Bezpieczeństwo i zgodność

- Bez analityki, reklam i crash reportingu; klucze wykluczone z kopii zapasowej Androida.
- HTTPS do API, cleartext wyłącznie dla jednorazowego wykrywania hosta `mikrus.xyz` (bez klucza).
- `targetSdk`/`compileSdk` 37, `minSdk` 26; R8 + shrinkResources w release.

### Odporność na błędny odczyt klucza API

- Błąd odczytu sekretu (uszkodzony wpis, problem z odszyfrowaniem, IO) nie powoduje już awarii
  aplikacji i nie jest traktowany jak brak klucza. Dashboard i lista serwerów pokazują ostatnie
  poprawne dane, nie wykonują zapytań z niezweryfikowanym kluczem i same wznawiają pracę po
  odzyskaniu dostępu do sekretu (ponowienie z backoffem 2–60 s).
- Akcja widgetu (amfetamina) nie uruchamia operacji na VPS, gdy klucza nie udało się odczytać.
- Anulowanie korutyny nie jest pochłaniane przez obsługę błędów odczytu.

### Polityka prywatności

- Dokument 1.5 (2 listopada 2026): doprecyzowane kategorie danych lokalnych (odciski SHA-256 kluczy,
  sekcje sieciowe, konfiguracja i migawki widgetów), cache `/db` w pamięci, standardowe dane
  techniczne połączeń, kopia zapasowa Androida i zasady usuwania danych.

## [1.0.3] — 2026-10-30

### Bez zbędnego banera po aktywacji amfetaminy

- Usunięty komunikat „Amfetamina aktywna — +512 MB RAM.” po udanej aktywacji. Efekt widać
  na przycisku (zielony pierścień z licznikiem) oraz w RAM („standard … + 512 MB”).
- Komunikat restartu nie jest już zahardkodowany po polsku — korzysta z zasobu
  `dash_restart_queued` (PL/EN).

### Weryfikacja

- Testy: **230/230**; `assembleRelease`, `bundleRelease` i `lintDebug` zielone.

## [1.0.2] — 2026-10-30

### Widget → dashboard: właściwy serwer po każdym kliknięciu

- **Osobny `data` URI na serwer** w intencie widgetu (`mikrusmanager://dashboard/<srv>`).
  Wcześniej `PendingIntent` porównywał intenty przez `filterEquals`, które **ignoruje extras** —
  kolejny widget nadpisywał intent poprzedniego, więc klik zawsze otwierał dashboard ostatnio
  dodanego VPS.
- **`MainActivity` w trybie `singleTop` + `onNewIntent`**: klik w widget, gdy aplikacja już działa,
  przekazuje nowy serwer (wcześniej intent był ignorowany i zostawał poprzedni dashboard).
- **Nawigacja z każdego ekranu:** nowy deep-link ustawia profil jako aktywny i przechodzi na
  dashboard, także gdy użytkownik jest w Ustawieniach/Recyklingu.
- Ponowne kliknięcie **tego samego** widgetu też przełącza ekran (licznik zdarzeń deep-linku).

### Weryfikacja

- Na emulatorze, dwa profile: `srv1` → `srv2` → `srv1`, każde kliknięcie
  otwiera dashboard wskazanego serwera (potwierdzone w logach i UI).
- Testy: **230/230**; `assembleRelease` zielony.

## [1.0.1] — 2026-10-29

### Amfetamina: uczciwy wynik aktywacji

- **Wykrywanie błędu w HTTP 200**: API potrafi odpowiedzieć `200` z ciałem `{"error": "..."}`
  (np. gdy aktywacja nie może się wykonać). Wcześniej aplikacja uznawała to za sukces, pokazywała
  „+512 MB RAM” i dopiero po 4 minutach wracała do faktycznego stanu. Teraz taka odpowiedź jest
  błędem z komunikatem z API.
- To samo dotyczy `restart`.
- Po oknie potwierdzenia (4 min), jeśli panel nadal nie pokazuje aktywnej amfetaminy, aplikacja
  pokazuje raz komunikat „Panel nie potwierdził aktywacji amfetaminy — sprawdź panel mikr.us.”
- Nowe testy `ApiErrorBodyTest` (4 przypadki).

### Weryfikacja

- Testy: **230/230**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone.

## [1.0.0] — 2026-10-29

### Wersja do publikacji w Google Play

- **Kontrola tłumaczeń:** pełna zgodność kluczy PL/EN (291 stringów + 6 liczby mnogie);
  `notif_status_more` zamienione na `plurals` (poprawne formy dla 1/2–4/5+).
- **Zgodność z Play:** usunięte uprawnienie `SCHEDULE_EXACT_ALARM` — widget i licznik amfetaminy
  korzystają z alarmów niedokładnych (`setAndAllowWhileIdle`), więc nie trzeba przechodzić
  deklaracji „alarms & reminders”.
- **Poprawne języki w AAB:** wyłączony split językowy (`bundle.language.enableSplit = false`),
  bo widget tłumaczy się na język wybrany w aplikacji, a nie w systemie.
- **Porządki:** usunięta redundantna etykieta `MainActivity`, „OK” w dialogu z zasobu.
- **Polityka prywatności 1.4** (29.10.2026): jawnie „brak zewnętrznych SDK reklamowych
  i społecznościowych”, zaktualizowane uprawnienia (alarmy niedokładne) i wersja aplikacji.
- **Data safety:** arkusz zaktualizowany dla 1.0.0; brak zbierania/udostępniania danych.

### Weryfikacja

- Testy: **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone.

## [0.12.31] — 2026-10-29

### Kółko odświeżania jak kółko amfetaminy

- Przycisk odświeżania ma teraz **tę samą obwiednię** co amfetamina: wypełnione kółko
  (kolor przyciemniony do 16%) z 1 dp obwódki, a pierścień postępu rysowany **w środku**.
- Automatyczny: pomarańczowe kółko, pomarańczowy łuk i licznik sekund w tym samym kolorze.
- Ręczny: szare kółko, szary łuk postępu i pauza — bez licznika.
- Wcześniej zmieniony był tylko sam rysunek pierścienia, więc przycisk nadal wyglądał jak „goły”
  okrąg; teraz wygląda jak pozostałe akcje nagłówka.

### Weryfikacja

- Testy: **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.30] — 2026-10-29

### Wspólny pierścień odświeżania i amfetaminy

- Pierścień przycisku odświeżania (tryb automatyczny i ręczny) korzysta teraz z tego samego
  komponentu (`ProgressRing`) co amfetamina: cieńszy łuk 2,5 dp z zaokrągloną końcówką na
  ciemnym torze, start od godziny 12.
- Tryb automatyczny: bez zmian — pomarańczowy łuk i licznik sekund.
- Tryb ręczny: szary łuk postępu, **bez licznika** — nadal tylko symbol pauzy.
- Zmiana dotyczy wyłącznie pierścienia; kolory i układ przycisków pozostają bez zmian.

### Weryfikacja

- Testy: **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.29] — 2026-10-29

### Amfetamina: piorun, licznik i pierścień

- Gdy amfetamina jest gotowa, przycisk pokazuje sam **piorun** (jak wcześniej).
- Po aktywacji: **licznik minut do wygaśnięcia** + pierścień pokazujący, ile czasu zostało
  (wzór jak przy przycisku odświeżania), bez klepsydry.
- W cooldownie: **licznik minut do kolejnej aktywacji** + pierścień zużycia cooldownu.
- Kolory zgodne z widżetem: gotowa — pomarańcz, aktywna — zieleń, cooldown — szary,
  aktywacja w toku — bursztyn (klepsydra).
- Przycisk pozostaje okrągły w każdym stanie.

### Weryfikacja

- Testy: **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.28] — 2026-10-29

### Okrągła amfetamina i czytelniejsza stopka menu

- Przycisk amfetaminy w nagłówku dashboardu jest kółkiem tej samej wielkości co restart/SSH/bazy;
  wcześniej emoji rozpychało go w owal. Ikony błyskawicy i klepsydry są rysowane wektorowo
  w tym samym stylu co pozostałe akcje, a pozostały czas (`167 min`) jest dopisany drobnym
  tekstem pod ikoną — kształt pozostaje okrągły w każdym stanie.
- Stopka menu: „Aplikacja nieoficjalna” i „niepowiązana z mikr.us” mają teraz wyraźny odstęp
  (usunięty ujemny offset i zwiększona interlinia).

### Weryfikacja

- Testy: **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.27] — 2026-10-29

### Czasy bez sekund i responsywny nagłówek

- Godziny w dashboardzie i szczegółach serwera są bez sekund (`Aktualizacja`, `Ostatnie logowanie`).
- Terminy abonamentu i storage na liście serwerów oraz w dodawaniu serwera są bez sekund.
- Górne akcje dashboardu mają wspólny, responsywny rząd: na węższym ekranie przyciski zmniejszają
  się do 44 dp i skracają etykietę amfetaminy, więc nie nachodzą na menu ani na siebie.
- Dodane testy formatowania dat (`TimeFormats.withoutSeconds`).

### Weryfikacja

- Testy: **226/226**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.26] — 2026-10-29

### Cache sekcji dashboardu

- Dodany trwały cache **`/porty`, `/domain`, `/cloud`** per serwer (24 h).
- Po zimnym starcie karty pokazują ostatnie wartości od razu, a następnie dociągają świeże dane
  w trybie leniwym po zakończeniu rdzenia.
- Naprawione pozostawanie portów/domen/cloud z poprzedniego serwera przy przełączaniu profilu.
- `sectionFetchedAt` jest czyszczony przy zmianie serwera.

### Weryfikacja

- Testy: **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.25] — 2026-10-29

### Wydajność dashboardu

- Rdzeń `/info` + `/stats` + `/logs` startuje teraz **przed** leniwymi sekcjami
  `/porty`, `/domain`, `/cloud`.
- Sekcje leniwe czekają na `coreLoaded`; pokazują dostępne dane z cache i dopiero potem
  dociągają świeże dane z API.
- Usunięte „kradnięcie” slotów limitera przez sekcje leniwe.
- **Zimny start dashboardu: ~0,96 s** zamiast 10,5–10,7 s (zysk ~90%).
- Czyszczony licznik `sectionFetchedAt` przy zmianie serwera.

### Weryfikacja

- Testy: **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.24] — 2026-10-29

### Poprawka UI

- Stopka menu: napis **mikr.us** i strzałka są nadal pomarańczowe i klikalne,
  ale **bez tła i obramowania pigułki**.

### Weryfikacja

- Testy: **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.23] — 2026-10-29

### Poprawki UI

- Karta „Wspierasz tę aplikację” wróciła **nad listę serwerów**.
- Przywrócone **zielone serduszko** w karcie polecającej.
- Stopka menu: „aplikacja nieoficjalna **niepowiązana z** mikr.us” — „niepowiązana” z małej litery.

### Weryfikacja

- Testy: **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.22] — 2026-10-29

### Design system

- Dołączona czcionka **Inter** (400/500/600/700/800) i pełna typografia dla wszystkich stylów M3;
  licencja OFL jest w APK (`res/raw/inter_ofl.txt`).
- Uzupełnione role Material 3: drawer, dialogi i snackbar nie używają już domyślnych fioletów;
  wybrana pozycja menu jest w kolorze marki.
- Wspólne `PrimaryButton` (gradient, 12 dp) i `GhostButton`; zastąpione wszystkie jednorazowe
  Materialowe przyciski.
- Ujednolicona paleta: `MikrusInfo`, `MikrusGold`, usunięte pojedyncze odcienie złota/szarości
  z UI i widgetu; load 15 w widżecie nie używa już fioletu zarezerwowanego dla AI/n8n.
- Tytuły na ekranach Serwery i Dashboard, karta polecająca przeniesiona pod listę serwerów.
- Większe pola dotyku (48 dp) dla akcji w nagłówkach; poprawiona czytelność dłuższych opisów.
- Zaktualizowane tokeny designu (`docs/DESIGN-TOKENS.md`) i podgląd widgetu (`demo` zamiast nazwy serwera).

### Weryfikacja

- Testy: **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 46 ostrzeżeń).

## [0.12.21] — 2026-10-28

### Poprawki

- **Widget odświeża się od razu po odświeżeniu dashboardu.** Dane `/info` + `/stats` są przekazywane
  do widgetów tego samego serwera bez dodatkowych zapytań do API, więc godzina i metryki nie zostają
  stare do czasu wyjścia z aplikacji.
- Ustawienia recyklingu: etykieta „Przypomnij o starcie sprzedaży” bez dopisku „(północ)”.
- Testy: **223/223** — 6 nowych testów migawki widgetu budowanej z dashboardu.

### Weryfikacja

- Testy: **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
  (0 błędów, 51 ostrzeżeń).

## [0.12.20] — 2026-10-28

### Poprawki i jakość

- Nowe testy jednostkowe: **217/217** — m.in. harmonogram recyklingu (23:50), parser `/cloud`,
  wykrywanie hosta VPS, stany amfetaminy, formatki dashboardu i parity tłumaczeń PL/EN.
- Poprawki brzegowe: start recyklingu dokładnie o 23:50, zachowanie flag przy nieznanym końcu
  amfetaminy, ukrywanie przypiętej sekcji PLAN w starej konfiguracji, jednolite formatowanie
  rozmiarów w powiadomieniach.
- Polityka prywatności **1.3**: doprecyzowane strony `.mikrus.cc` i przypisane domeny otwierane
  w przeglądarce; usunięte nieaktualne pozycje MCP/upgrade/DPA.
- Tłumaczenia PL/EN: poprawne liczby mnogie (serwery, dni recyklingu, limit przypomnień),
  „Obciążenie” w widżecie, „Zadanie” w logach, porządki w tekstach; test parity tłumaczeń.

### Weryfikacja

- Testy: **217/217**; `assembleDebug` i `lintDebug` zielone (0 błędów, 50 ostrzeżeń).

## [0.12.19] — 2026-10-28

### Porządki po zmianach

- Usunięte martwe pola i metody interwałów: `autoRefreshEnabled`, `refreshIntervalSec`,
  `recyclingCheckIntervalMinutes`, `statusCheckIntervalMinutes` oraz ich settery.
- `StatusWork.schedule` przyjmuje stałe **15 min** bez parametru.
- Usunięte nieużywane importy i zasoby (`status_pill`, `servers_status_host`).
- Zachowanie aplikacji bez zmian.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` i `lintDebug` zielone.

## [0.12.18] — 2026-10-28

### Zmienione

- **Rozwinięcie powiadomienia recyklingu** pokazuje RAM i dysk każdego serwera:
  ```text
  karol136 · 3.5 · 100 dni
  RAM: 2 GB · Dysk: 25 GB
  ```
- Zwinięta treść nadal pokazuje tylko `nazwa · model · ile dni`.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.17] — 2026-10-28

### Zmienione

- **Powiadomienie o nowych serwerach w recyklingu** ma czytelny format
  `nazwa · model · ile dni` (np. `karol136 · 3.5 · 100 dni`) zamiast surowego wiersza pliku.
- **Powiadomienie o wygaśnięciu amfetaminy** bez dopisku „(30 min minęło)” — treść kończy się
  na „parametry wróciły do normy”.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.16] — 2026-10-28

### Zmienione

- **Ustawienia recyklingu wróciły do Ustawień.** Na ekranie Recyklingu ich nie ma.
- Opis skrócony do: „Sprawdzam listę «używanych» VPS-ów (po 5 zł) co godzinę.”
  Usunięta informacja o godzinie `23:50` i starcie sprzedaży.
- Harmonogram wewnętrznie bez zmian: co 1 h, pierwsze o 23:50.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.15] — 2026-10-28

### Zmienione

- **Ustawienia recyklingu przeniesione z Ustawień na ekran Recyklingu:**
  monitorowanie nowych serwerów i przypomnienia o sprzedaży.
- **Sprawdzanie recyklingu stałe co 1 h**, pierwsze o **23:50**, potem 00:50, 01:50 itd.
- Usunięty wybór interwału recyklingu z Ustawień.
- Stary harmonogram WorkManagera jest anulowany przy aktualizacji; nowy działa jako `recycling_check_v2`.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.14] — 2026-10-28

### Zmienione

- **Status serwerów: tylko włącz/wyłącz, bez wyboru częstotliwości.** Sprawdzanie stałe **co 15 min**.
- **Gdy monitoring wyłączony:** status nie jest pokazywany na widgecie, liście serwerów ani w karcie
  SERVER na dashboardzie; worker statusu jest zatrzymany.
- Domyślnie monitoring statusu pozostaje **włączony**.
- Ustawienia recyklingu **bez zmian** w tym wydaniu.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.13] — 2026-10-28

### Zmienione

- **Mniejszy odstęp w stopce menu:** `lineHeight` stopki zmniejszony do 16 sp
  i usunięty dodatkowy spacer między „Aplikacja nieoficjalna” a „Niepowiązana z …”.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.12] — 2026-10-28

### Zmienione

- **Stopka menu większa:** `bodySmall` → **`bodyMedium`** (14 sp); tytuł półgruby.
- **Węższa szuflada:** szerokość ograniczona do **280 dp** (wcześniej domyślna, szersza).

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.11] — 2026-10-28

### Zmienione

- **Pigułka `mikr.us ↗` bez obrysu.** Usunięta ramka wokół linku w stopce menu;
  pozostało subtelne tło i pomarańczowy napis.
- **Cała stopka menu odrobinę większa** — z `labelSmall` na `bodySmall` (tytuł, „Niepowiązana z”
  i link `mikr.us ↗`).

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.10] — 2026-10-28

### Zmienione

- **`mikr.us` w stopce menu jest linkiem.** Kliknięcie otwiera
  `https://mikr.us/?r=mikrusmanager` (link polecający autora) w przeglądarce.
- Link jest osobną, dyskretną pigułką `mikr.us ↗` (bez podkreślenia w środku zdania);
  nad nim informacja „Aplikacja nieoficjalna”, obok „Niepowiązana z”.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.9] — 2026-10-28

### Dodane

- **Status hosta w karcie SERVER na dashboardzie.** Ten sam pill co w menu serwerów:
  `● W normie · srv25`, z kolorami i etykietami stanu. Dane pochodzą ze wspólnego `StatusStore`,
  więc aktualizują się po odczycie workera/widgetu bez dodatkowych zapytań.
- Wspólny komponent `HostStatusPill` używany teraz zarówno na liście serwerów, jak i w dashboardzie.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.8] — 2026-10-28

### Poprawione

- **Blokada ręcznego odświeżania przez pełne 60 s.** Wcześniej `onPullRefresh` sprawdzał tylko
  cooldown API (`manualCooldownSec`), a nie 60-sekundowy cooldown trybu manualnego
  (`manualReadyInSec`). Można było odświeżyć ponownie zaraz po pierwszym pobraniu, mimo że dane
  były jeszcze cache'owane.
- Cooldown jest teraz liczony także od **ostatniego pobrania danych** — przez 60 s od udanego
  odświeżenia/wejścia ring pokazuje odliczanie, a pull pokazuje komunikat zamiast wysyłać żądanie.

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.7] — 2026-10-28

### Zmienione

- **Nazewnictwo trybów:** „tryb A” → **tryb automatyczny**, „tryb M” → **tryb manualny**.
  Dotyczy komunikatów, dokumentacji i komentarzy w kodzie.
- Komunikaty: `Tryb automatyczny włączony – odświeżanie co 60 s.` oraz
  `Tryb manualny – odświeżaj, przeciągając ekran w dół.`

### Weryfikacja

- Testy: **137/137**; `assembleDebug`/`assembleRelease` zielone.

## [0.12.6] — 2026-10-28

### Zmienione

- **Domyślnie tryb ręczny (M).** Po dodaniu serwera dashboard nie odświeża się automatycznie;
  automatyczne odświeżanie włącza użytkownik klikając zegar.
- **Interwał automatyczny: 60 s** (było 30 s).
- **Usunięte odświeżanie pojedynczych grup.** Zniknęły przyciski ↻ przy kartach Plan, Zasoby,
  Porty, Domeny, Cloud i Logi. Odświeżanie dotyczy teraz całego dashboardu: pull-to-refresh
  albo tryb automatyczny.
- **Nowa ikona trybu ręcznego:** szary pierścień + symbol pauzy zamiast pomarańczowej strzałki
  „pull-to-refresh”.

### Weryfikacja

- Testy: **137/137**; `lintDebug`: **0 błędów, 63 ostrzeżenia**.
- `assembleDebug` i `assembleRelease` zielone.

## [0.12.5] — 2026-10-27

### Poprawione

- **Czarny ekran przy przejściu dashboard → menu serwerów**, częstszy po wejściu z widgetu.
  `AppScaffold` mógł chwilowo ustawić `initialRoute = null` (deep-link z widgetu, przełączanie
  aktywnego profilu) i podmienić cały `NavHost` na pusty `Box`; boczne menu działało, ale treść
  była czarna. Start destination jest teraz ustalany raz, a ładowanie pokazuje spinner.
- **Nawigacja z szuflady:** `popUpTo(SERVERS, inclusive = true)` usuwało kotwicę stosu. Teraz
  `SERVERS` zostaje na stosie, a szuflada zamyka się (`snapTo`) **przed** zmianą ekranu — znika
  czarna warstwa/scrim i wyścig z animacją.

### Weryfikacja

- Testy: **137/137**; `assembleRelease` zielony.
- Emulator: 12/12 przejść dashboard → menu serwerów bez czarnego ekranu; deep-link z widgetu
  (`start_srv`) otwiera właściwy dashboard, a menu serwerów działa po nim.

## [0.12.4] — 2026-10-27

### Zmienione

- **Powiadomienia o statusie hostów mają pełną treść zamiast „Alert”.** Tytuł zależy od stanu
  (`W normie`, `Okno serwisowe`, `Podwyższone obciążenie`, `Problemy z hostem`, `Brak danych`),
  a rozwinięcie podaje opis, listę serwerów, wskazówkę i godzinę odczytu.
- **Limit 3 nazw i kolejność z menu serwerów.** Powiadomienie pokazuje pierwsze trzy VPS
  w kolejności drag & drop, pozostałe jako `+N więcej`; jedno powiadomienie na host.
- **Warianty przejść:** `Pogorszenie`, `Poprawa` i `Po serwisie`.
- **Kolory tylko w UI:** lista serwerów i widget mają zielony/niebieski/żółty/czerwony/szary;
  powiadomienia są neutralne. Okno serwisowe zmieniło kolor z fioletu na niebieski (`#3B82F6`).
- **Dashboard startuje z lokalnego cache.** Przy zimnym starcie `/info` i `/stats` z `ServerDataStore`
  (≤24 h) są widoczne od razu; świeże dane mają `Aktualizacja: …`, starsze niż 60 s —
  `Z lokalnego cache: …` (albo `wczoraj …`). Dane >24 h są ignorowane, a błąd odświeżania daje `⚠`.
- **Przycisk ↻ na każdej karcie** odświeża tylko swoją grupę (`/info`, `/stats`, `/porty`, `/domain`,
  `/cloud`, `/logs`). Zastąpił znaczek „60 s”; po wejściu jedno odświeżenie jest automatyczne,
  kolejne zależą od trybu A/M.

### Poprawione

- **Lint: 11 błędów Compose (`LocalContextConfigurationRead` / `LocalContextGetResourceValueCall`).**
  `PrivacyScreen` czyta konfigurację przez `LocalConfiguration.current`, a teksty w `AuthGate`
  i `DashboardScreen` są liczone przez `stringResource` w kompozycji zamiast `context.getString`
  w lambdach.

### Weryfikacja

- Testy: **137/137** (127 + 5 w `StatusNotificationPlanTest` + 5 w `DashboardCachePolicyTest`).
- `assembleDebug` zielony; `lintDebug`: **0 błędów, 63 ostrzeżenia** (styl, zależności, ikony).
- APK release nie był przebudowywany w tym kroku — wymaga lokalnego keystore poza repo.

## [0.12.3] — 2026-10-23

### Poprawione / zoptymalizowane po przeglądzie

- **`ApiCache` ma twardy limit 256 wpisów** — wcześniej przy samych świeżych wpisach mapa mogła rosnąć
  powyżej limitu; teraz usuwany jest też najstarszy wpis.
- **Klucze cache i LRU klientów HTTP nie przechowują surowego klucza API** — używany jest SHA-256.
- **Wykrywanie hosta nie blokuje Main** — blokujące `OkHttp.execute()` przeniesione na `Dispatchers.IO`.
- **Dodane `USE_BIOMETRIC`** do manifestu; powiadomienia sprawdzają runtime `POST_NOTIFICATIONS`
  przed `notify`.
- **Lint:** usunięte fałszywe alarmy `StaticFieldLeak` (kontekst aplikacji), `RestrictedApi`,
  `ModifierParameter`; `targetCell*` mają `tools:targetApi`; `mutableIntStateOf` w drag & drop.

### Weryfikacja

- Testy: **127/127**; `assembleDebug`/`assembleRelease` zielone.
- `lintDebug`: nadal zgłasza 11 pozycji, głównie stylistyczne, aktualizacje zależności,
  `AppBundleLocaleChanges` i ikony; brak błędów pamięciowych/uprawnień wymagających poprawki.

## [0.12.2] — 2026-10-23

### Zmienione

- **Ustawienia → „Jak korzystać”**: gdy obie podpowiedzi są już wyłączone, karta pokazuje tylko
  `Podpowiedzi są wyłączone` + jedną akcję **„Pokaż podpowiedzi ponownie”**. Po przywróceniu
  pojawiają się dwa kompaktowe przyciski podglądu (lista / dashboard) zamiast dwóch pełnych wierszy.
- **Animacje podpowiedzi** używają teraz nazwy `server_id` zamiast rzeczywistej nazwy serwera.
- **Wyjaśnienie żółtego trójkąta na widgecie:** to `WidgetNotice` przy nieodświeżonych danych —
  najczęściej `API_ERROR` (limit 429, brak internetu, 403), rzadziej `NO_KEY`; dane są wtedy stare.
  Ikona pojawia się obok godziny, bo tam widget pokazuje stan świeżości; szczegóły są w opisie
  dostępności (TalkBack), ale nie zmieniamy zachowania bez decyzji.

### Weryfikacja

- Emulator: karta ustawień pokazuje samą akcję przywrócenia; po kliknięciu — dwa kompaktowe
  przyciski; podgląd animacji zawiera `server_id` (bez `srv1`).
- Testy: **127/127**; `assembleDebug` i `assembleRelease` zielone.

## [0.12.1] — 2026-10-23

### Poprawione

- **Lista serwerów:** pigułka statusu (`● OK · srv43`) jest wyrównana do **prawej** krawędzi wiersza
  zamiast stać przy nazwie; nazwa, żabka i piorun amfetaminy zostały po lewej.

### Weryfikacja

- `assembleDebug`/`assembleRelease` i testy: **127/127** zielone.

## [0.12.0] — 2026-10-23

### Dodane

- **Monitorowanie statusu hostów VPS** z publicznego `https://status.mikr.us/api/list`:
  statusy `OK`, `Alert`, `Critical`, `Maintenance`; Frog jest pomijany.
- **Automatyczne wykrywanie hosta** przez jednorazowe `http://<srv>.mikrus.xyz/` + odczyt `Location`
  (`srv2 → srv43`, `srv1 → srv25`) przy dodaniu serwera i odświeżeniu listy. Wynik jest
  walidowany z listą hostów statusu; mapa `VPS → host` jest unikalna i zapisana lokalnie.
- **Wspólny cache** `StatusStore` — lista, widget i powiadomienia czytają ten sam ostatni status.
- **Worker 15/30 min** (WorkManager, `NetworkType.CONNECTED`) zgodnie z nowym ustawieniem w menu.
- **Powiadomienia o problemie i powrocie do normy** z nazwą VPS, hosta i typem statusu; osobny kanał
  „Status infrastruktury”.
- **Lista serwerów:** pigułka statusu z hostem (`● OK · srv43`).
- **Widget:** kropka + etykieta statusu obok nazwy serwera (w trybie compact sama kropka).
- **Ustawienia → Status serwerów VPS:** monitorowanie, powiadomienia, interwał 15/30 min.
- `network_security_config`: HTTP dozwolone **tylko** dla `*.mikrus.xyz` (potrzebne do wykrycia hosta);
  globalny cleartext pozostaje zablokowany.

### Weryfikacja

- Testy: **127/127**; `assembleDebug` i `assembleRelease` zielone.
- `ServerStatusTest`: mapowanie kodów 0/1/2/4/nieznany, walidacja hosta z `Location`, mapowanie nazw
  bez wielkości liter.
- Emulator po restarcie: DNS wrócił; automatyczne wykrycie hostów dało `srv2 → srv43`,
  `srv1 → srv25`; lista pokazała `● OK · srv43` / `● OK · srv25`; widget dostał `● OK`.
- Powiadomienia przetestowane przez kontrolowaną zmianę cache: problem `srv38` →
  `Problem: srv38` / `srv2 — Alert`, potem odzyskanie `srv43` → `Recovered: srv43` /
  `srv2 — host is back to normal`; kanał `status`.

## [0.11.9] — 2026-10-23

### Wycofane

- **Cofnięto anonimizację zrzutów z 0.11.8.** Przywrócono `widget_preview.png` oraz oficjalny zestaw
  `screenshots/app/` do stanu z **0.11.7** (z nazwami testowymi), a także opisy w README/PLAY-STORE.
- Wersja **0.11.8 pozostaje w historii** jako wydanie z anonimizacją; 0.11.9 przywraca poprzednie assety.

### Weryfikacja

- Pliki przywrócone z kopii sprzed anonimizacji; testy: **124/124**; buildy zielone.

## [0.11.8] — 2026-10-23

### Zmienione

- **Anonimizacja zrzutów:** w podglądzie widgetu (`widget_preview.png`) oraz w oficjalnym zestawie
  `screenshots/app/` rzeczywiste nazwy serwerów zastąpiono **`mikr.us`** i **`frog`**.
  Zaktualizowane opisy w `screenshots/app/README.md` i `docs/PLAY-STORE.md`.
- Zrzuty deweloperskie w `screenshots/` (niepublikowane) pozostają materiałem technicznym.

### Weryfikacja

- OCR po zmianie znajduje tylko `mikr.us` / `frog`; brak `srv1`, `srv2`, `srv3`, `wanda233`
  w oficjalnych zrzutach.
- Testy: **124/124**; `assembleDebug` i `assembleRelease` zielone.

## [0.11.7] — 2026-10-23

### Dodane

- **Miniaturka widgetu w wyborze widgetów.** Do `mikrus_widget_info.xml` dodano
  `android:previewImage="@drawable/widget_preview"`; PNG (`drawable-nodpi`) to rzeczywisty zrzut
  widgetu z zaokrąglonymi narożnikami, więc wybór widgetu pokazuje jego wygląd zamiast pustego pola.

### Wyjaśnienie: status.mikr.us

- Aplikacja **nie odpytuje** `status.mikr.us` — ma tylko stałą z linkiem `AppLinks.STATUS` (nieużywaną
  w UI) i wzmiankę w polityce prywatności. Statusy serwerów w aplikacji pochodzą z `/info` i `/stats`
  API mikr.us, nie ze strony statusu.
- Publiczny status ma jednak API JSON (`https://status.mikr.us/api/list`,
  opcjonalnie `?srv=...`), którego można użyć w przyszłości.

### Weryfikacja

- `assembleDebug` i testy: **124/124** zielone; zasób `widget_preview` obecny w APK.

## [0.11.6] — 2026-10-23

### Dodane / poprawione

- **Nazwa serwera w powiadomieniach amfetaminy.** Tytuł ma postać np. `Amfetamina znów dostępna — srv1`,
  a treść zawiera `Serwer srv1: …`. Nazwa trafia przez `WorkManager` (`KEY_SRV`) do treści powiadomienia.
- **Powiadomienia per serwer:** osobne nazwy prac (`amfetamina_available_<srv>`) i osobne identyfikatory
  powiadomień, więc wiele serwerów nie nadpisuje sobie nawzajem powiadomień. Stare, globalne prace
  z poprzednich wersji są anulowane.
- **Osobny kanał „Amfetamina”** zamiast kanału recyklingu; kanał recyklingu zostaje dla powiadomień o serwerach.
- **Szczegóły serwera:** etykieta `Storage do` zmieniona na **`Dysk /storage do`**
  (EN: `Disk /storage until`).

### Weryfikacja

- WorkManager DB: nowa praca `amfetamina_available_srv1` ma w `inputData` wpis `srv=srv1`;
  w systemie istnieje kanał `amfetamina`.
- Testy: **124/124**; `assembleDebug` i `assembleRelease` zielone.

## [0.11.5] — 2026-10-23

### Zmienione

- **Okno „Dane dostępowe do baz” przeprojektowane** w stylu okna szczegółów serwera: każda baza
  ma osobną kartę z typem i hostem, a pod nimi czytelne wiersze **Login**, **Hasło**, **Baza**.
- **Poświadczenia w monospace** i wyrównane do prawej; hasło zachowuje zielony kolor, długie wartości
  zawijają się bez wychodzenia poza kartę.
- **Ostrzeżenie o auto-zamknięciu** jest teraz wyróżnioną ramką na dole; pusty stan dostał własną kartę.
- Etykiety PL/EN: `Login`, `Hasło`/`Password`, `Baza`/`Database`.

### Weryfikacja

- Kompilacja i testy: **124/124**; `assembleDebug` i `assembleRelease` zielone.
- Układ sprawdzony w kodzie pod kątem długich hostów/haseł i wielu kart (przewijanie dialogu).

## [0.11.4] — 2026-10-23

### Zmienione

- **„Szczegóły serwera”: status amfetaminy tylko w sekcji na dole.** Usunięto etykietę/kropkę
  `Cooldown` spod nazwy serwera — status jest teraz wyłącznie w sekcji **Amfetamina**, razem z datami.
- **Pełne etykiety zamiast prefiksu:** w sekcji amfetaminy jest `Status`, `Active until`,
  `Last activation` i `Next activation` (PL: `Aktywna do`, `Ostatnia aktywacja`, `Następna aktywacja`).
  Zniknęły długie „Amfetamina — …” i skrócone warianty.

### Weryfikacja

- Emulator: pod nazwą `srv1` nie ma już statusu; na dole w **AMFETAMINA** widać
  `Status: Cooldown`, `Last activation` i `Next activation` z pełnymi datami.
- Testy: **124/124**; `assembleDebug` i `assembleRelease` zielone.

## [0.11.3] — 2026-10-23

### Zmienione

- **Okno „Szczegóły serwera” przeprojektowane:** nagłówek z nazwą serwera, znacznikiem PRO/żabki
  i statusem amfetaminy (kropka + etykieta); treść podzielona na sekcje **Plan**, **Abonament**,
  **Aktywność** i **Amfetamina** z subtelnymi liniami i nagłówkami w kolorze marki.
- **Czytelniejsze wartości:** RAM i dysk w osobnych wierszach, wartości wyrównane do prawej i zawijane,
  data ostatniej aktualizacji na dole; dłuższe etykiety (np. amfetaminy) nie wypychają wartości.
- Nowe teksty PL/EN dla sekcji, „Dysk” i „Status”.

### Weryfikacja

- Emulator: okno otwiera się z dashboardu (karta „Serwer”); sekcje i wszystkie wiersze mieszczą się
  w dialogu, daty są wyrównane, długie etykiety zawijają się bez nachodzenia na wartości.
- Testy: **124/124**; `assembleDebug` i `assembleRelease` zielone.

## [0.11.2] — 2026-10-23

### Poprawione

- **Układanie sekcji pulpitu (drag & drop) przed „Zasobami”.** Kolejność była liczona indeksami
  **widocznych** kart, a zapis operował indeksami pełnej listy — jeśli jakaś sekcja była ukryta,
  przesuwała się zła karta (często ukryta), a „Zasoby” zostawały na górze. Teraz przenoszenie działa
  na **kluczach sekcji** (`moveByKey`), więc ukryte sekcje nie rozjeżdżają mapowania.
- **Koniec serii przeskoków podczas przeciągania.** Śledzimy przeciąganą kartę po kluczu, a nie po
  indeksie, i dopuszczamy jedną zamianę na klatkę. Dodatkowo obowiązuje **histereza kierunku**:
  podczas ruchu w górę można zamieniać tylko z celami wyżej (i odwrotnie), więc karta nie wraca
  od razu na poprzednie miejsce, gdy palec wciąż jest nad jej starym sąsiadem.
- Dodany test regresyjny `DashboardConfigOrderTest` (ukryta sekcja w środku listy + histereza).

### Weryfikacja

- Emulator, srv1: ukryty `cloud`, kolejność `[resources, cloud, logs, ports, domains]`;
  przeciągnięcie `logs` przed `resources` zapisało `[logs, resources, cloud, ports, domains]`
  (wcześniej przesuwał się ukryty `cloud`, a `resources` zostawało pierwsze). Powrót `resources`
  na górę również działa.
- Testy: **124/124**; `assembleDebug` i `assembleRelease` zielone.

## [0.11.1] — 2026-10-23

### Zmienione

- **Usunięto kartę „Widget na pulpicie” z Ustawień.** Widget dodaje się teraz wyłącznie z pulpitu
  (długie przytrzymanie → Widgety); ekran konfiguracji i sama funkcja widgetu zostają bez zmian.
- **Polityka prywatności 1.1:** sekcja „Dzieci i młodzież” mówi wprost, że treści nie są niedozwolone
  dla dzieci i nie ma przeciwwskazań wiekowych po stronie treści; dodano informację o obecnym braku
  reklam i zasadach ich ewentualnego wprowadzenia w przyszłości; doprecyzowano link polecający
  (otwiera stronę mikr.us, aplikacja nie dołącza do niego danych).

### Weryfikacja

- Ustawienia na emulatorze: brak karty widgetu; „Privacy policy” pokazuje wersję **1.1** z nowymi sekcjami.
- Testy: **119/119**; `assembleDebug` i `assembleRelease` zielone.

## [0.11.0] — 2026-10-23

### Dodane

- **Lokalny licznik amfetaminy na widgecie i dashboardzie.** Widget zapisuje absolutne znaczniki
  (`amfetamina_until` / `available_at`) i co minutę przerysowuje pierścień oraz podpis **bez sieci**
  (`AlarmManager`, osobny `ACTION_TICK`). Przejście ACTIVE → COOLDOWN → READY odbywa się lokalnie;
  gdy API nie poda `available_at` w trakcie aktywności, koniec cooldownu liczymy z jego długości.
  Dashboard przelicza licznik co sekundę z tych samych znaczników.
- **Tick jest wejściem kompozycji Glance** (`tick` przekazany do `WidgetContent`) — bez tego Compose
  pomijał treść przy niezmienionej migawce i licznik stał w miejscu.
- **Aktywacja po lokalnym cooldownie:** przycisk amfetaminy korzysta ze stanu wyliczonego lokalnie,
  więc działa od razu po zakończeniu cooldownu, nie czekając na `/info`.

### Poprawione

- **Pierścień cooldownu** ma pełną długość (`amfetaminaCooldownTotalSec`), a nie 30 min z fazy ACTIVE.
- **Stare instancje widgetu o ID 0** (`INVALID_APPWIDGET_ID`) są pomijane — mniej błędów w logach.

### Weryfikacja

- Emulator: widget `326 min` → `324 min` → `322 min` → ... bez `POST` w trakcie ticków; po poprawce
  `tick` etykieta malała o minutę (np. `311 min` → `310 min`).
- Dashboard: `⏳ 309 min` → `308 min` (licznik lokalny; osobne odświeżanie danych).
- Testy: **119/119**; `assembleDebug` i `assembleRelease` zielone.

## [0.10.1] — 2026-10-23

### Poprawione

- **Dashboard reaguje na aktywację z widgetu:** po zmianie `AmfetaminaStore` od razu nadkłada stan
  ACTIVE i dociąga świeże `/stats`; pamięć podręczna dashboardu nie pokazuje już starego RAM.
  Zweryfikowane: widget `29/4608 MB`, `30 min` → dashboard `29/4608 MB`, bonus `+512 MB`.
- **Frog i serwery bez klucza:** podsumowanie z `/serwery` jest utrwalane w `ServerDataStore`
  (`summary`) i widoczne po restarcie aplikacji bez odświeżania (wcześniej ginęło z `ServerDetailsStore`).
  Zweryfikowane: `srv3` z RAM 256 MB / dysk 10 GB po `force-stop`.

## [0.10.0] — 2026-10-22

### Dodane

- **Polityka prywatności w aplikacji** (PL/EN, `res/raw`) + dokumenty `docs/PRIVACY.md`,
  `docs/PRIVACY.en.md`, `docs/PLAY-DATA-SAFETY.md`, `docs/PLAY-STORE.md` (opis sklepu PL/EN).
- **Warstwa use case’ów**: `LoadInfo`, `LoadStats`, `LoadLogs`, `ActivateAmfetamina`,
  `RestartServer`, `LoadDatabases` — logika poza ViewModelami.

### Zmienione

- Dashboard rozbity na `DashboardScreen` (667 linii), `DashboardCards`, `DashboardDialogs`,
  `DashboardFormatters` (wcześniej jeden plik 1199 linii).
- `errorMessage` przeniesione z domeny (`ApiResult`) do UI — domena nie zna Androida ani zasobów.
- Wspólne TTL w `CacheTtl` (API, wspólna baza, pamięć dashboardu, ręczne odświeżanie).
- `NetworkFactory` trzyma klientów HTTP w **LRU (max 16)** i zamyka bezczynne połączenia przy eviction.

## [0.9.0] — 2026-10-22

Pierwsze wydanie kandydujące do publikacji (nieoficjalna aplikacja **MIKR.US Manager**).

### Dodane

- Wiele profili serwerów, klucze API w `EncryptedSharedPreferences`, test połączenia przed zapisem.
- Dashboard: RAM/dysk (także podmontowane), load average, procesy, abonament, leniwe sekcje
  (porty/domeny/cloud), personalizacja kolejności i ukrywanie sekcji.
- Amfetamina: aktywacja z aplikacji i widgetu, cooldown 6 h (4 h PRO), powiadomienia,
  optymistyczne ACTIVE po HTTP 200 + korekta po 4 min, **+512 MB RAM od razu**.
- Widget Glance: RAM/dysk/storage/load/amfetamina, wybór pierścieni per widget,
  interwały 15/30 min, ↻, dodawanie przez „Dodaj widget do pulpitu”.
- Lista serwerów: statusy, brak klucza, piorun amfetaminy, recykling 5 zł, powiadomienia.
- Link polecający, ekran „Zaproś znajomych”, darmowość aplikacji.
- Logi, dane baz za biometrią, restart, WebSSH.
- **Wspólna baza `/info` + `/stats` (`ServerDataStore`)** — widget, lista i dashboard czytają ją
  przed API; świeże dane jednej powierzchni są od razu widoczne w pozostałych.
- Dwujęzyczność PL/EN (pełna parzystość stringów), branding mikr.us, zastrzeżenie „nieoficjalna”.
- 113 testów jednostkowych.

### Poprawione

- Strefa pól amfetaminy: API podaje **UTC** od 2026-10-22; parser rozpoznaje UTC i starszy czas lokalny.
- Crash ekranu recyklingu (`%d` z tekstem) + test regresji.
- Cache i limiter **per klucz API**, anulowanie korutyn, backup kluczy, odbiorniki widgetu przez WorkManager.

### Bezpieczeństwo

- Klucze API wyłącznie lokalnie (Keystore), wykluczone z backupu; brak telemetrii.
- `/db` tylko po biometrii; logi i hasła nie trafiają do wspólnej bazy.

## [0.1.0] — 2026-10-06

- Pierwszy działający szkielet: profile, dashboard, amfetamina, restart, logi.
