# Wymagania — MIKR.US Manager (Android)

Nieoficjalna aplikacja Android do monitorowania i podstawowego zarządzania serwerami VPS mikr.us.

**Stan dokumentu: wersja aplikacji 1.0.3 (2026-10-30).** Etap 1 jest w praktyce ukończony;
poniżej opis wymagań wraz ze stanem realizacji. Elementy przyszłe są oznaczone jako `[ ]`.

## 1. Kontekst i cel

- Użytkownik może mieć **wiele serwerów** (także na różnych kontach/kluczach) — aplikacja obsługuje
  wiele profili, kolejność, aliasy i osobne klucze API.
- Aplikacja jest **darmowa**, finansowana wyłącznie dobrowolnym ruchem z linku polecającego:
  `https://mikr.us/?r=mikrusmanager`. Autor nie żąda opłat.
- Wygląd i kolorystyka są zgodne ze stroną `https://mikr.us/` (`docs/DESIGN-TOKENS.md`).
- Dane podstawowe pochodzą z **oficjalnego API** `https://api.mikr.us/`. Funkcje poza API są etapem 2.

## 2. Stan realizacji (1.0.3)

| Obszar | Stan |
|---|---|
| Wiele profili, klucze API, dodawanie/usuwanie, kolejność | ✅ |
| Dashboard: plan, RAM/dysk/storage/load/procesy, porty, domeny, cloud, logi | ✅ |
| Amfetamina: aktywacja, cooldown, lokalny licznik, powiadomienia | ✅ |
| Restart i logi | ✅ |
| Bazy danych za biometrią, auto-zamknięcie | ✅ |
| Widget Glance: metryki, wiele instancji, 15/30 min, miniatura | ✅ |
| Wspólny cache danych i statusów | ✅ |
| Status infrastruktury: wykrywanie hosta, stałe 15 min, powiadomienia, ukrywanie po wyłączeniu | ✅ |
| Link polecający i ekran Start | ✅ |
| Prywatność PL/EN, dokumenty Play | ✅ |
| Motyw jasny/ciemny do wyboru | `[ ]` (dark-first) |
| Progi CPU/RAM/dysku, „serwer niedostępny” | `[ ]` |
| Pełny scraping panelu, reinstalacja, hasło roota | `[ ]` (etap 2) |

## 3. Wymagania funkcjonalne — etap 1

### FR-1 Konta i serwery

- Dodawanie serwera: nazwa (`srv`) + klucz API; „Test połączenia” przed zapisem.
- Import wszystkich serwerów konta z `/serwery`; profile bez klucza są widoczne i oznaczone.
- Każdy profil ma własny klucz API (`EncryptedSharedPreferences`/Keystore); klucz nie jest logowany.
- Lista profili: przełączanie, usuwanie z potwierdzeniem, zmiana kolejności (drag & drop).
- Alias profilu jest synchronizowany z nazwą z API; w razie braku nazwy używany jest `srv`.
- Frog (`f<ID>`) jest rozpoznawany, nie wymaga klucza API i nie jest odpytywany przez `/info`.
- `[ ]` pełna ręczna edycja aliasu w UI (obecnie alias pochodzi z API).

### FR-2 Dashboard serwera

- `/info`: `server_id`, `server_name`, `expires`, `expires_storage`, `param_ram`, `param_disk`,
  `mikrus_pro`, pola amfetaminy; dane z `/serwery` jako fallback dla Frogów/serwerów bez klucza.
- `/stats`: RAM (`free`), dyski i punkty montowania (`df`), uptime i load average (`uptime`), procesy (`ps`).
- CPU jest prezentowane jako **load average 1/5/15**, nie przez `/exec`.
- Karty: Plan/Serwer, Zasoby, Porty, Domeny, Cloud, Logi; sekcje można ukrywać i przestawiać.
- Domyślnie widoczne zasoby, porty, domeny, cloud, logi; „Serwer” jest przypięty na górze.
- Domeny są klikalne i otwierają `https://<domena>`.
- Pull-to-refresh i tryb odświeżania: **manualny** (domyślny) albo **automatyczny co 60 s**.
- **Status hosta VPS** w karcie „Serwer”: pill `● W normie · srv25` (ten sam co na liście),
  aktualizowany ze wspólnego `StatusStore` bez dodatkowych zapytań do API.
- **Start z cache:** po wejściu dane `/info` + `/stats` z lokalnego cache (≤24 h) są widoczne od razu.
  Świeże dane mają etykietę `Aktualizacja: …`; dane starsze niż 60 s i jeszcze nieodświeżone —
  `Z lokalnego cache: …` (z `wczoraj`, gdy dotyczy poprzedniego dnia). Dane >24 h są ignorowane.
- **Błąd odświeżania cache:** dane zostają, a przy etykiecie pojawia się `⚠` (jak na widgecie).
- **Bez odświeżania pojedynczych grup:** pull-to-refresh lub tryb automatyczny odświeża cały dashboard.
- **Ręczne odświeżenie ma twardy cooldown 60 s od ostatniego pobrania danych**; wcześniejszy pull
  pokazuje licznik i nie wysyła żądania (dane i tak są cache'owane).
- Po wejściu wykonywane jest jedno pobranie danych (także w trybie manualnym); kolejne tylko ręcznie
  albo zgodnie z włączonym trybem automatycznym.
- Okno „Szczegóły serwera”: plan, abonament, `Dysk /storage do`, aktywność, status i daty amfetaminy.
- `[ ]` progi CPU/RAM/dysku i powiadomienia o przekroczeniu.

### FR-3 Amfetamina (turbo)

- Aktywacja z aplikacji i widgetu; +512 MB RAM jest od razu projektowane w widoku.
- Stan z `/info` (`amfetamina_active`, `amfetamina_until`, `amfetamina_available_at`), z logów tylko
  jako awaryjna ścieżka dla starszego API.
- Cooldown: 6 h, a z Mikrus PRO 4 h; Frog nie obsługuje amfetaminy.
- **Licznik lokalny:** absolutne znaczniki w migawce; przejście ACTIVE → COOLDOWN → READY bez API.
- Widget odświeża licznik co minutę (AlarmManager), a dashboard co sekundę.
- Powiadomienia o wygaśnięciu i ponownej dostępności zawierają **nazwę serwera**; osobny kanał.
- Osobne prace i ID powiadomień per serwer.

### FR-4 Restart

- Restart z potwierdzeniem i informacją o skutkach.
- Przed restartem wymagana jest autoryzacja urządzenia (biometria/kod), jeśli jest dostępna.

### FR-5 Logi

- `/logs`: 10 ostatnich zadań; lista zadań, daty i wynik; bez `/exec`.

### FR-6 Exec — świadomie poza zakresem

- Aplikacja **nie wykonuje** `/exec` i nie ma go w kliencie API.
- CPU bierzemy z `load average`; uruchamianie poleceń należy do panelu/SSH.

### FR-7 Porty i domeny

- `/porty`: przypisane porty TCP/UDP (z etykietą PRO).
- `/domain`: tylko odczyt; domena jest linkiem otwierającym `https://<domena>`.
- `[ ]` nadawanie/zwalnianie domen (nie ma potrzeby w aplikacji monitorującej).

### FR-8 Bazy danych

- `/db`: dane psql/mysql/mongo; sekcja za biometrią.
- Okno poświadczeń: karty baz, login/hasło/baza, hasło w monospace i zieleni, wyróżnione
  ostrzeżenie o automatycznym zamknięciu (30 s) i ponownej autoryzacji.
- Hasła nie są zapisywane trwale.

### FR-9 Cloud

- `/cloud`: usługi cloud konta wraz ze statystykami; puste stany są czytelnie opisane.

### FR-10 Widget (pulpit)

- Glance, wiele instancji = wiele serwerów; wybór metryk: RAM, dysk, storage, load, amfetamina.
- RAM/dysk/storage jako pierścienie; load jako wartości 1/5/15; amfetamina jako przycisk.
- Interwał **15 / 30 min** (`AlarmManager` + WorkManager); ↻ odświeża na żądanie.
- **Lokalny licznik amfetaminy** co minutę (lub na koniec fazy) bez sieci.
- **Status hosta** jako kropka + etykieta (`● W normie`, `● Obciążenie`, `● Problemy`, `● Serwis`) obok nazwy.
  Kolory: zielony / żółty / czerwony / niebieski / szary — zgodnie z legendą `status.mikr.us`.
- **Miniaturka w wyborze widgetów** (`android:previewImage`).
- Ostrzeżenie `⚠` przy godzinie oznacza stare dane (`WidgetNotice`: `API_ERROR`/`NO_KEY`), nie status hosta.
- `[ ]` konfigurowalny wygląd/kolor widgetu.

### FR-11 Link polecający (darmowość)

- Link `https://mikr.us/?r=mikrusmanager` w ekranie Start i na liście serwerów; otwiera przeglądarkę.
- Jasna informacja o darmowości i korzyściach; brak obowiązku, dark patterns i blokowania funkcji.
- Ekran Start zawiera też skrót do recyklingu.
- `[ ]` kopiowanie linku, systemowy share i kod QR.

### FR-12 Ustawienia i powiadomienia

- Ustawienia: **status VPS** (włącz/wyłącz, powiadomienia, stałe 15 min), **recykling**
  (monitorowanie nowych serwerów, przypomnienia), „Jak korzystać”, „O aplikacji”, polityka prywatności.
- „Jak korzystać”: po wyłączeniu podpowiedzi widoczna jest tylko akcja przywrócenia; po przywróceniu
  dwa kompaktowe podglądy. Animacje używają `server_id`, nie rzeczywistej nazwy serwera.
- Powiadomienia: amfetamina (z nazwą serwera), recykling, status hostów; kanały „Amfetamina”,
  „Recykling serwerów”, „Status infrastruktury”.
- `[ ]` globalna blokada biometryczna aplikacji, wybór motywu, progi zasobów.

### FR-13 Status infrastruktury

- Źródło: publiczne `https://status.mikr.us/api/list` (bez auth i klucza API).
- **Wykrywanie hosta VPS:** jednorazowe `http://<srv>.mikrus.xyz/` → `Location` (`srvNN`),
  walidowane z listą statusu; wykonywane przy dodaniu serwera i odświeżeniu listy. Frog pomijany.
- Mapa `VPS → host` jest unikalna i zapisana lokalnie; kilka VPS może dzielić jeden host.
- Worker **co 15 min** (`NetworkType.CONNECTED`) aktualizuje wspólny `StatusStore`.
- Statusy i znaczenie: `0` = w normie (zielony), `4` = okno serwisowe (niebieski),
  `1` = podwyższone obciążenie (żółty), `2` = problemy odczuwalne dla użytkowników (czerwony),
  nieznany = brak danych (szary).
- Kolory występują **tylko na liście serwerów i w widgecie**; powiadomienia są neutralne kolorystycznie.
- **Wyłączony monitoring:** status nie jest pokazywany na liście, dashboardzie ani widgecie;
  worker i powiadomienia statusu są zatrzymane.
- Lista: pigułka `● W normie · srv43` po prawej; widget: kropka/etykieta.
- **Powiadomienie:** tytuł `Stan: host`, zwinięta treść z nazwą (1 VPS), dwiema nazwami (2 VPS)
  albo liczbą (`3 serwery na srv43`, `5 serwerów…`). Rozwinięcie zawiera opis stanu, listę serwerów,
  wskazówkę i godzinę odczytu.
- **Kolejność i limit nazw:** kolejność jak w menu serwerów (drag & drop); pokazujemy maks. **3** nazwy,
  pozostałe jako `+N więcej`. Jedno powiadomienie na host, niezależnie od liczby VPS.
- **Warianty przejść:** `Pogorszenie` (żółty→czerwony), `Poprawa` (czerwony→żółty),
  `Po serwisie` (serwis→żółty). Powrót do normy ma tytuł `W normie`.
- **Ograniczenie:** publiczne API nie mapuje VPS na host automatycznie po `srv`; dlatego używamy
  wykrytego redirectu, a przy jego braku status pozostaje `UNKNOWN`. Nie wysyłamy klucza API
  do statusu ani do `.mikrus.xyz`.
- `[ ]` monitorowanie usług globalnych (`Cytrus`, `PostgreSQL`, `mws…`) i ręczne mapowanie VPS→host w UI.

### FR-14 Wspólny cache i offline

- `ServerDataStore`: `/info`, `/stats`, podsumowanie `/serwery`; TTL 60 s; wspólne dla listy, dashboardu
  i widgetu.
- **Dashboard przy zimnym starcie** czyta trwały cache przed siecią: pokazuje dane ≤24 h, oznacza je
  `Z lokalnego cache: …` (jeśli mają >60 s) i od razu uruchamia jedno odświeżenie w tle. Starsze niż
  24 h są traktowane jak brak danych.
- `StatusStore`: mapa VPS→host + ostatni `/api/list`; wspólne dla listy, widgetu i powiadomień.
- Widget pokazuje ostatnie dane z czasem aktualizacji; przy błędzie sieci/limitu zostaje stara migawka
  z ostrzeżeniem `⚠`.
- `[ ]` trwała historia statusów i wykresy awarii.

## 4. Wymagania funkcjonalne — etap 2 (poza API, przez panel WWW)

Realizowane tylko po ukończeniu etapu 1, za zgodą użytkownika, z throttlingiem.

- Reinstalacja systemu, zmiana hasła roota, zarządzanie subdomenami w panelu.
- Deep-linki/sekcje: upgrade serwera (`?a=upgrade`), MCP (`?a=mcp`), DPA (`?a=dpa`), lista polskiego DC.
- Launcher WebSSH (`<srv>.mikrus.cc`) — **✅ zaimplementowany** jako przycisk w dashboardzie.
- Polecenia platformowe (`vpn`, `stack`, `domena`) są wyłącznie informacyjne; brak `/exec`.
- Scraping panelu tylko dla funkcji realnie nieobecnych w API; selektory w `references/`, testy odporności.

## 5. Wymagania niefunkcjonalne

- **Bezpieczeństwo:** klucz API w `EncryptedSharedPreferences`/Keystore; brak logowania sekretów;
  biometria dla `/db` i restartu; brak telemetrii stron trzecich.
- **Szanowanie API:** limit **5 żądań / 10 s per klucz**, cache 60 s, limiter w tle (3/10 s),
  obsługa `429` i backoff; minimalna liczba zapytań.
- **Status API:** cache `max-age=10`; aplikacja odpytuje **co 15 min**, nie częściej.
- **HTTP:** cleartext dozwolony tylko dla `*.mikrus.xyz` (wykrywanie hosta); pozostały ruch HTTPS.
- **Offline:** ostatnie dane i statusy z cache; czytelne oznaczenie nieświeżych danych.
- **Wydajność:** docelowy zimny start ~1,5 s; obecnie ok. 2,6 s — otwarte zadanie optymalizacyjne.
- **Dostępność:** kontrast WCAG AA na `#0B0C0E`, skalowanie czcionek, opisy akcji dla TalkBack.
- **Język:** PL domyślnie, EN przez zasoby; UI i komunikaty po polsku.
- **Zgodność:** Android minSdk 26, targetSdk 37, Glance; AGP 9/Kotlin wbudowany.
- **Prawne:** aplikacja nieoficjalna, zastrzeżenie w „O aplikacji”; regulamin mikr.us; polityka
  prywatności PL/EN w aplikacji i `docs/`.
- **Jakość:** testy jednostkowe logiki (stan **230/230**), `assembleDebug` i `assembleRelease`.

## 6. Poza zakresem (na razie)

- Płatności w aplikacji (aplikacja finansowana linkiem polecającym, nie sprzedaje usług).
- Hosting serwerów gier/radia — niezgodne z regulaminem mikr.us.
- Pełny klient SSH (etap 2: tylko launcher WebSSH/deep-link).
- Wykonywanie dowolnych poleceń (`/exec`) — patrz FR-6.
- Reklamy — obecnie brak; ewentualne wprowadzenie wymaga aktualizacji polityki i Data Safety.
