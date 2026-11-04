# Roadmap — MIKR.US Manager (Android)

Praca w małych, weryfikowalnych etapach. Każdy etap kończy się działającym buildem.

> **Status (2026-10-06): Etap 0 ✅ i Etap 1 ✅ ukończone.**
> Etap 0: projekt Gradle (AGP 9.4.1, Kotlin 2.4.20, Gradle 9.8, SDK 37), motyw marki, warstwy, 3 testy.
> Etap 1: profile serwerów (zaszyfrowany magazyn), dodawanie z „Test połączenia”, lista/przełącznik,
> dashboard (RAM/dysk/load/procesy/abonament), amfetamina z cooldownem 30 min/6 h, restart, logi.
> Zweryfikowane na emulatorze z **prawdziwym API**; 15 testów jednostkowych OK.
> Dodatkowo: nazwa i ikona zgodne z mikr.us (znak „M”), dodawanie/usuwanie serwerów, automatyczne odświeżanie
> z licznikiem i cooldownem po limicie 5/10 s.
> Menu hamburger (szuflada): Serwery / Start / Ustawienia. Częstotliwość odświeżania przeniesiona do Ustawień.
> Ekran Start: link polecający (zakup) + recykling (5 zł). Powiadomienia o nowych serwerach w recyklingu (WorkManager,
> źródło: `https://mikr.us/recykling.txt`). 19 testów jednostkowych.
> Następny krok: Etap 2 (widget Glance).
>
> **Aktualizacja:** potwierdzony format recyklingu (`ID | Wersja | Parametry | Pozostało dni`, np.
> `adam123 3.0 2048MB / 25GB 364`) → parser wyciąga parametry. PRO wykrywane z `/info` (`mikrus_pro`);
> licznik amfetaminy na żywo (aktywna 30 min / cooldown 4 h dla PRO, 6 h bez). 22 testy.
>
> **Aktualizacja UI:** hamburger po lewej, odświeżanie jako „zegar” z pierścieniem po prawej (odporny na aparat
> w centrum — górny rząd bez tekstu, tytuł niżej, `statusBarsPadding`), znaczek **Mikrus PRO (🚀⭐)** przy koncie
> w menu i na dashboardzie (gdy `/info.mikrus_pro == "tak"`).
>
> **Aktualizacja:** zegar odświeżania działa też jako przycisk — jeśli czas nie minął, pokazuje w aplikacji komunikat
> (ostatnia aktualizacja, następne za X s, maks. częstotliwość). Parser `/stats` zwraca **wszystkie punkty montowania**
> (`df`) → na dashboardzie pod głównym dyskiem widać „Podmontowane dyski” (np. `/cytrus`, `/storage`). 26 testów.
>
> **Aktualizacja UI:** usunięto kartę „Odświeżanie” — odświeżanie realizuje wyłącznie zegar (prawy górny róg).
> Czas ostatniej aktualizacji pokazany drobnym drukiem w prawym górnym rogu karty „Serwer”.
>
> **Aktualizacja UI 2:** nagłówek dashboardu bez tekstu (koniec powielania nazwy serwera), obciążenie CPU w trzech
> kolumnach 1/5/15 min (bez zawijania).
>
> **Aktualizacja:** czas aktualizacji przeniesiony na wysokość nagłówka „SERWER” (prawa strona). Zegar = przełącznik
> trybu **A/M** (A = automatyczne co interwał, M = ręczne przez pull-to-refresh); pierścień pokazuje postęp.
> Dodano przycisk **WebSSH** w Akcjach oraz kartę **Bazy danych** (`/db`, MySQL/PostgreSQL/MongoDB)
> z hasłami ukrytymi do momentu uwierzytelnienia **odciskiem palca lub kodem/wzorem**. 30 testów.
>
> **Aktualizacja:** adres WebSSH poprawiony na `mikrus.cc`. Przydomek serwera pobierany z API (`/info.server_name`,
> np. „alias-1”/„alias-2”) i zapisywany w profilu — pokazywany zamiast nazwy własnej (lista serwerów + dashboard).
> Usunięto pole nazwy przy dodawaniu. Pasek RAM bez zmian (kolory progowe); **przy amfetaminie skaluje się do pamięci
> z bonusem, zielony do standardu i pomarańczowy powyżej**. Amfetamina: tytuł bez „(TURBO)”, interwał „co X h” małą
> czcionką po prawej (z API/PRO). Logi: pierwsza linia, reszta po dotknięciu.
>
> **Aktualizacja recykling + konta:** potwierdzony realny format `recykling.txt`
> (`id;wersja;RAM/dysk;dni=NN;status=...`, np. `karol136;3.5;4096M/40G;dni=100;status=wolny`) → lista pokazuje
> wersję, RAM, dysk, dni i status. Potwierdzone, że **`/serwery` zwraca wszystkie serwery konta** panelu;
> w ekranie dodawania jest przycisk „Dodaj wszystkie serwery z konta”. 31 testów.
> *(Korekta 2026-10-16: lista `/serwery` jest szersza niż dostęp klucza — `/info` może odrzucić klucz
> innego serwera z tej samej listy (`403`); **potwierdzone: każdy serwer ma własny klucz API**, więc
> auto-dodane serwery zakładamy bez klucza. Patrz sekcje „Logi w strefie telefonu + okno «Podaj klucz API»”
> oraz „Klucz per serwer + szybszy dashboard”.)*
>
> **Aktualizacja:** lista recyklingu jako karty z **ikoną statusu** (🔓 wolny/odblokowany, 🔒 zablokowany/zajęty, ❓ nieznany).
> Gdy brak serwerów, aplikacja startuje na ekranie **Start** (zakup/recykling) z opcją **„Dodaj istniejący serwer”**
> (dodawanie usunięte z zakładki Serwery). Naprawiono crash: `MainActivity` wraca do `ComponentActivity`, a odblokowanie
> haseł baz używa **systemowego BiometricPrompt** (API 30+) z fallbackiem do ekranu blokady (bez `FragmentActivity`).
> W kartach recyklingu „X dni” jest większe (jak id) i bliżej środka, zamek większy po prawej.
>
> **Aktualizacja:** dodano opcję **„Przypomnij o starcie sprzedaży (północ)”** — dzienne powiadomienie o otwarciu
> sprzedaży w recyklingu, z wyprzedzeniem do wyboru (o północy / −5 / −15 / −30 / −60 min), przez WorkManager.
> Wersja VPS w kartach recyklingu jak nazwa (pomarańczowa). 34 testy.
>
> **Aktualizacja:** przypomnienia przebudowane — **pole na minuty przed północą + lista wielu przypomnień**
> (dodawanie/usuwanie), po jednym zadaniu WorkManager na wyprzedzenie. Powiadomienie leci **tylko gdy w recyklingu
> faktycznie coś jest** (worker sprawdza `recykling.txt`). Wpisy na **pełną szerokość**, **maks. 2** przypomnienia.
>
> **Aktualizacja:** gwiazdka przy nazwie konta/serwera — złota gdy PRO (`/info.mikrus_pro == "tak"`), szara bez PRO
> (rozmiar zwiększony). Dane dostępowe do baz pokazują się teraz w **oknie popup** nad aplikacją, które **znika
> automatycznie** (30 s); ponowne pokazanie wymaga **ponownej autoryzacji**. Dokument z wynikami wszystkich zapytań API:
> `docs/API-RESPONSES.md`. Artefakt do testów na telefonie: **`dist/mikrus-manager-0.1.0.apk`** (podpisany). 34 testy.
>
> **Aktualizacja (dane z API):** na dashboardzie dodano **ostatnie logowanie (panel)** i **czas pracy serwera**;
> przy dysku `/storage` — **data wykupienia storage**; na liście serwerów — **„Wykupiony do: …”** (z `/serwery`).
> Naprawiono wyścig klucza: sekret profilu zapisywany **przed** profilem (koniec sporadycznych 400 na `/info`). 34 testy.
>
> **Aktualizacja:** dane DB pobierane są teraz **po autoryzacji** (klik „Pobierz dane dostępowe” → uwierzytelnienie →
> pobranie → popup). Dodano **powiadomienia o amfetaminie**: „wygasła” i „znów dostępna” (WorkManager). Amfetamina
> dostępna także jako **przycisk u góry** z licznikiem (⚡ aktywna / ⏳ cooldown), obok zegara i menu.
>
> **Aktualizacja UI:** ujednolicono wysokość przycisków w górnym pasku (amfetamina + zegar = 40 dp).
> Na liście recyklingu dodano **„do &lt;data&gt;”** (wyliczane z `dni=NN`) oraz linijkę **„Dodatkowo: …”**, gdy źródło
> zawiera pary `klucz=wartość` (np. usługi dodatkowe/dysk). Release: `dist/mikrus-manager-0.1.0.apk`. 34 testy.
>
> **Aktualizacja (korekta):** wycofano dodatki na recyklingu (było OK). Usługi/dysk pokazywane są przy **moich
> serwerach** (RAM/dysk + „Wykupiony do”, z `/serwery`). Na dashboardzie karta „Serwer” odchudzona; **szczegóły
> (plan, abonament, storage, ostatnie logowanie, czas pracy) w popupie** po dotknięciu karty.
>
> **Aktualizacja:** przy moich serwerach pokazywany jest **dokupowany storage** — rozmiar dopisany do dysku,
> np. `Dysk: 15 GB +123 GB` (rozmiar `/storage` z `/stats`; `expires_storage` dostępny w popupie szczegółów).
>
> **Aktualizacja:** lista serwerów — czytelniejszy opis (storage na pomarańczowo) + **pull-to-refresh**; przy
> odświeżeniu nowe serwery konta (`/serwery`) **dodają się automatycznie** jako profile (np. świeżo kupiony).
> Szczegóły serwerów (RAM/dysk/expires/storage) są **zapisywane lokalnie** i pokazywane **od razu** z pamięci,
> a odświeżane w tle / przy pull-to-refresh.
>
> **Aktualizacja:** przy wejściu na listę serwerów **nie ma automatycznego odświeżania** — dane pochodzą z pamięci,
> a aktualizacja jest **wyłącznie ręczna** (pull-to-refresh).
>
> **Aktualizacja UI:** przycisk **🛒 zakupu serwera** (link polecający) w górnym pasku (obok amfetaminy i zegara) oraz
> w nagłówku listy serwerów. Usunięto tytuł „mikr.us Monitor” z nagłówka listy (zostało „Twoje serwery”).
> Nazwa serwera = **przydomek z API** (`server_name`); gdy nieustawiony — pokazywana jest **domyślna nazwa serwera (srv)**.
> Mniejszy dopisek z `srv` pojawia się tylko wtedy, gdy przydomek jest ustawiony (bez duplikatów).
>
> **Etap 2 (widget Glance):** dodano widget pulpitu „mikr.us Monitor” — pokazuje nazwę serwera, **RAM %**, **dysk %**,
> **load**, czas aktualizacji; dotknięcie otwiera aplikację, „↻” odświeża. **Konfiguracja per instancja**: wybór
> serwera (profilu) i interwału (15/30/60 min); można dodać **wiele widgetów** dla różnych serwerów. Odświeżanie:
> WorkManager co 15 min z poszanowaniem indywidualnego interwału. Usunięto plakietkę „Aktywny”.
>
> **Aktualizacja widgetu:** częstotliwość do wyboru **15 s / 30 s / 1 min / 5 min / 15 min** (AlarmManager,
> samo-przeprogramowujący się; WorkManager ma minimum 15 min). Wskaźniki w formie **zegarów/pierścieni** (RAM, Dysk, CPU)
> rysowane bitmapowo w kolorystyce aplikacji (zielony/pomarańczowy/czerwony), kompaktowo.
>
> **Obciążenie (Load 1/5/15):** trzy współśrodkowe pierścienie = **load average 1 / 5 / 15 min** z `/stats`
> (`uptime`). **Nie używamy `/exec`** (oszczędność zapytań). W środku wartość z 1 min, pod spodem „1.0/5.0/15.0”.
> **Skala względna:** największy z trzech loadów jest ~pełny (×1.2), pozostałe proporcjonalnie — pierścienie
> pokazują **trend** (rośnie/spada), a nie są zawsze pełne. Uwaga: `load average` w LXC jest **host-wide**
> (współdzielony host), więc pokazuje obciążenie **hosta**, nie samego VPS-a — to jedyna wartość „obciążenia”
> dostępna z API.
>
> **RAM / amfetamina:** piorun na wskaźniku RAM — **żółty = aktywna**, **szary = cooldown (zablokowana)**,
> brak = można aktywować. Stan liczony z `/logs` (`AmfetaminaCalculator`, PRO 4 h / zwykłe 6 h) z fallbackiem
> „RAM live > bazowy” z `/info.param_ram`.
>
> **Przycisk amfetaminy w widgecie:** czwarta kolumna — **okrągły przycisk tej samej wielkości co pierścienie**
> (pomarańczowy = gotowa, zielony = aktywna, szary = cooldown; podpis „Gotowa/Aktywna/Cooldown”).
> Dotknięcie aktywuje ją **tylko gdy jest gotowa** (`WidgetAmfetaminaCallback`); w trakcie aktywności/cooldownu
> tylko odświeża stan (bez aktywacji).
> **Pierścień pokazuje czas:** gdy **aktywna** — ile zostało do deaktywacji (30 min), gdy **cooldown** — ile
> do ponownej aktywacji (6 h / 4 h PRO); pierścień maleje wraz z upływem czasu. Pod pierścieniem czas podany
> **wyłącznie w minutach** (np. „28 min”, „360 min”) — bez godzin. Po udanym kliknięciu widget
> od razu przechodzi w stan „Aktywna” (`WidgetStore.markAmfetaminaActive`), nie czekając na sieć.
> **Frog nie pojawia się w konfiguratorze widgetu** (brak API → nie da się go monitorować).
>
> **Ikony:** w środku pierścieni mniejsze, jednolite ikonki (RAM / dysk / CPU). Czas ostatniej aktualizacji
> (`HH:mm`) przeniesiony do wiersza z nazwą, żeby widget był niższy. Wiele widgetów dla różnych serwerów/interwałów.
>
> **Wygląd wskaźników:** w środku każdego pierścienia jest **ikonka** (RAM / dysk / CPU), a pod pierścieniem
> **realne wartości**: RAM „użyte / całkowite MB”, dysk „użyte / całkowite GB”, Load „1/5/15 min”.
>
> **Podgląd w aplikacji:** Ustawienia → „Podgląd widgetu” pokazuje te same wskaźniki (RAM/Dysk/CPU) na żywo,
> bez konieczności umieszczania widgetu na pulpicie (`WidgetGaugeRenderer` współdzielony przez widget i podgląd).
>
> **Lista serwerów:** bez przycisków akcji — **dotknięcie karty** otwiera dashboard, **przesunięcie w lewo**
> usuwa serwer (z potwierdzeniem), a **długie przytrzymanie + przeciągnięcie** zmienia kolejność (drag & drop,
> zapisywana w `ProfileStore` — kolejność listy JSON profili). Aktualizacja wyłącznie przez pull-to-refresh.
> **Usuwanie z kluczem API:** jeśli profil ma zapisany klucz API, dialog to komunikuje („ma przypisany klucz
> API… usunięcie usunie go także z aplikacji, na koncie Mikrus pozostanie”) i — gdy tym samym kluczem posługują
> się inne serwery — dopisuje, ilu ich jeszcze używa; zawsze prosi o potwierdzenie („Usuń”/„Anuluj”).
>
> **Klik w widget:** otwiera dashboard **monitorowanego** serwera (`EXTRA_START_SRV` → `MainActivity` ustawia
> profil jako aktywny **przed** startem UI, więc dashboard od razu wczytuje właściwy serwer). Odświeżenie widgetu
> uruchamiane jest przy wyjściu z aplikacji (`MainActivity.onStop`), żeby nie kolidowało z zapytaniami dashboardu/listy.
>
> **Rozmiar widgetu:** `minHeight=60dp`, `targetCellHeight=1`, `resizeMode=horizontal|vertical` +
> **`SizeMode.Responsive`** z dwoma układami (niski ~1 komórka i wyższy). W wariancie kompaktowym pierścienie są
> mniejsze (46dp), a w wyższym większe (68dp) i wyśrodkowane w pionie — dzięki temu przy zmniejszeniu nic się nie
> ucina i nie ma pustej przestrzeni.
>
> **Dashboard — karta serwera:** usunięto „Abonament do” oraz **czas pracy** z karty (jest na liście serwerów
> i w szczegółach). **Czas pracy** (`uptime`) pokazywany jest tylko w oknie **„Szczegóły serwera”**
> (`UptimeInfo.uptimeText`), razem z planem, abonamentem, storage i ostatnim logowaniem.
>
> **Serwery Frog (🐸):** darmowe VPS-y o nazwie `f<ID>` (np. `f1001`), **bez dostępu do API** (patrz wiki `frog`).
> Wykrywane przez `isFrogServer`; na liście mają znaczek 🐸, a kliknięcie odtwarza **rechot żaby**
> (`res/raw/frog_croak.ogg`, dźwięk z freesound — egomassive #536759, odtwarzany przez `MediaPlayer`) + Toast
> i **nie otwiera dashboardu** (bo i tak nic tam nie działa).
>
> **Status amfetaminy na liście:** każda karta pokazuje **piorun** (rysowany wektorowo — emoji ignoruje kolor):
> **żółty = aktywna**, **szary = cooldown**, brak = można aktywować. Stan liczony z `/logs` przy odświeżeniu
> (`AmfetaminaCalculator`, PRO-aware), tak samo jak na widgecie.
>
> **Nazwa w szczegółach:** pokazuje **bieżący** `server_name` z `/info` (a gdy pseudonim zniknie — `srv`).
> Alias profilu jest aktualizowany razem z nazwą z API i **czyszczony**, gdy API zwróci brak pseudonimu
> (wcześniej zostawała nieaktualna nazwa, np. „alias-2”).
>
> **Dashboard:** usunięto dolną kartę „Amfetamina” oraz kartę „Akcje”. Wszystkie akcje są w **górnym pasku**:
> ⚡ amfetamina · **WebSSH** · **restart** · 🛒 zakup · zegar A/M. Dzięki temu mniej przewijania.
> **Restart** wymaga **autoryzacji urządzenia** (odcisk/kod), a po jej przejściu jeszcze **potwierdzenia**
> („Zrestartować serwer?”) — operacja uprzywilejowana. WebSSH otwiera `https://<srv>.mikrus.cc`.
>
> **Błędy (np. „Zbyt wiele requestów…”):** zamiast stałego bannera pokazujemy je jako **popup (snackbar)**,
> który **sam znika** (`LaunchedEffect(state.error)` → `showSnackbar` → `consumeError`).
>
> **Sieć i dodatki (osobne karty):** **Porty** (`/porty`, chipy; notka „standardowo 5, z PRO do 30”),
> **Domeny** (`/domain` — odczyt zwraca tablicę `[{"name":"..."}]`; **klik otwiera** `https://<domena>`),
> **Cloud** (`/cloud`; brak → „Brak usług cloud”). Osobne karty, bo to osobne zapytania.
> `/domain` i `/cloud` dopisane do klienta API; `/domain` w cache klienta **300 s** (u nas tryb odczytu).
>
> **Budowanie pulpitu (bezpośrednio na dashboardzie, per serwer):** **bez osobnego ekranu/menu**.
> - **Długie przytrzymanie + przeciągnięcie** sekcji → zmiana kolejności (drag & drop).
> - **Przesunięcie sekcji w lewo** → ukrycie jej (i wyłączenie pobierania danych tej sekcji). Pokazuje się
>   snackbar **„Ukryto: … / Cofnij”**.
> - **Przywracanie:** na dole pulpitu karta **„Ukryte sekcje”** z chipami `+ NAZWA` (wielkie litery, jak nagłówki
> sekcji; **posortowane alfabetycznie**) — dotknięcie przywraca.
> - **Snackbar „Ukryto…/Cofnij”** znika sam po ~10 s (`SnackbarDuration.Long`) **lub** można go odsunąć w bok
>   (własny `SnackbarHost` z `detectHorizontalDragGestures`).
> - Sekcja **„Serwer (plan)” jest przypięta na górze** (🔒) i nie da się jej ukryć ani przestawić.
> Konfiguracja per serwer w `DashboardConfigStore` (`ServerDashboardConfig`: kolejność + wyłączone).
> Wyłączone sekcje **nie są pobierane** (oszczędność limitu API).
>
> **Dane dostępowe do baz → górny pasek:** przycisk **DB** (ikona cylindra) obok restartu. Kliknięcie najpierw
> wymaga **autoryzacji urządzenia**, dopiero potem pobiera `/db` i pokazuje popup (auto-zamknięcie; ponowne
> pokazanie = ponowna autoryzacja). Z tego powodu **usunięto sekcję „Bazy danych”** z personalizacji pulpitu
> i z listy kart dashboardu.
>
> **Układ górnego paska (stały):** **bez przestawiania** przycisków. Grupa **wyśrodkowana na ekranie**
> (od lewej: **restart, SSH, DB, licznik**), a przycisk **amfetaminy wyrównany do prawej krawędzi**
> (`ScreenHeader` ma sloty `centerActions` / `endActions`).
>
> **Przycisk amfetaminy:** **bez dialogu potwierdzenia**. Aktywna → brak możliwości uruchomienia (tylko krótkie
> powiadomienie „Amfetamina jest aktywna…”), cooldown → tylko powiadomienie „Kolejna aktywacja za …”, gotowa →
> **od razu aktywacja**. Stan uwzględnia też **podbity RAM** (`live > bazowy` z `/info`) — gdy logi nie mówią wprost,
> że działa, ale RAM jest podniesiony, przyjmujemy że amfetamina jest aktywna (blokuje ponowne uruchomienie).
>
> **Stan z czasu ostatniej aktywacji:** źródłem jest **czas ostatniej aktywacji z logów** (`AmfetaminaCalculator`),
> zapamiętywany per serwer w `AmfetaminaStore` — więc działa też, gdy wpis wypadnie z 10 ostatnich logów.
> W „Szczegółach serwera” pokazujemy **„Amfetamina — ostatnia aktywacja”** i **„następna możliwa”**.
>
> **Ustawienia:** usunięto kartę **„Podgląd widgetu”** (zostały tylko Recykling i „O aplikacji”).
>
> **Odświeżanie:** **całkowicie usunięto z Ustawień** — sterowanie jest tylko na dashboardzie (zegar w górnym pasku
> → `toggleRefreshMode`, z komunikatem). Tryb działa **per serwer** (zapisywany w `DashboardModeStore`) i odświeża
> **nie częściej niż co 60 s** (API i tak cache'uje 60 s).
>
> **Zegar odświeżania:** w trybie **auto** w środku pokazuje **liczbę sekund** do kolejnego odświeżenia (duże,
> pogrubione; pierścień się opróżnia). Po przełączeniu na **ręczny** pokazuje **strzałkę „pull-to-refresh” (w dół)**
> — **szarą** w trakcie cooldownu po ręcznym odświeżeniu (pierścień odlicza), a **kolorową**, gdy znów można
> odświeżyć ręcznie. Kółko zegara ma ten sam rozmiar co pozostałe przyciski górnego paska.
>
> **Limit API:** odświeżenie widgetu przy wyjściu z aplikacji (`onStop`) ma **10 s opóźnienia**, żeby nie odbierać
> limitu dashboardowi, gdy użytkownik szybko wróci do aplikacji.
>
> **Zapytania (stan obecny, po rozszerzeniu API 2026-10-16):**
> - Lista serwerów: `POST /serwery` + `POST /info` (per serwer, w tym stan amfetaminy)
>   + `POST /stats` **tylko** gdy brak zapamiętanego rozmiaru `/storage` (potem pomijane).
> - Dashboard: `POST /info` + `POST /stats` + `POST /logs` (auto co `refreshIntervalSec`, domyślnie 30 s).
>   Sekcje sieciowe (`/porty`, `/domain`, `/cloud`) dociągają się **leniwie**, gdy karta wjedzie na ekran.
> - Widget: `POST /stats` + `POST /info` (oba cache 60 s; **bez `/exec`** i **bez `/logs`**).
>   Min. interwał **15 min** (do wyboru 15/30 min), a przycisk ↻ na widgecie wymusza pobranie od razu.
>
> **Cache dashboardu (60 s):** wejście na serwer najpierw sprawdza `DashboardMemoryCache` (stan per serwer).
> Jeśli dane są **świeże (< 60 s)** — pokazujemy je od razu i **nie odpytujemy API**; gdy brak lub starsze niż minuta —
> dashboard odświeża. Dzięki temu ponowne wejście w ciągu minuty jest natychmiastowe i nie zużywa limitu.
>
> **Cache per endpoint (lokalny):** wszystko odczytowe cache'ujemy lokalnie z TTL per endpoint:
> **60 s** dla `/info`, `/serwery`, `/stats`, `/db`, `/porty` (API też je cache'uje — nie ma sensu pytać częściej),
> **30 s** dla `/logs`, `/cloud`, `/domain`. Gdy serwer zwróci **429/5xx**, oddajemy **naszą (nawet przeterminowaną)
> kopię** z cache. Auto-odświeżanie dashboardu = **30 s** (endpointy 60-s i tak trafiają do sieci max co 60 s),
> ręczne odświeżenie ma cooldown **60 s**.
>
> **Znaczek cache:** karty, których dane są cache'owane 60 s (Serwer, Zasoby, Porty), mają po prawej mały znaczek
> **„🕐 60 s”** (ikona zegara + tekst).
>
> **Optymalizacje:** **cache 60 s po stronie klienta** (`CacheInterceptor`/`ApiCache`) dla endpointów cache'owanych
> przez API (`/info`, `/serwery`, `/stats`, `/db`, `/porty`) — trafienie nie zużywa limitu; cache rozmiaru `/storage`
> (mniej `/stats`); **Frog w ogóle nie odpytuje `/info`** (i tak zwraca 400) — bierze
> dane z `/serwery`; opóźnienie refreshu widgetu na wyjściu; globalny limiter 5/10 s (tło 3) z retry na 429;
> **leniwe sekcje sieciowe** (wejście na dashboard = 3 zapytania).
> „Wiszące” zapytania wynikają z limitu 5/10 s — mniej zapytań + cache + rzadszy interwał pomagają.
>
> **Trwałość listy:** dane z `/serwery` (RAM/dysk/data) zapisujemy też dla Froga, a **stan amfetaminy** (piorun)
> jest cache'owany w `ServerDetailsEntity` — dzięki temu po ponownym wejściu na listę nic nie „znika”
> (odświeżane przy pull-to-refresh).
>
> **Nazwy:** `server_name` z API bywa **pustym stringiem** (nie `null`) — wszędzie używamy `takeIf { isNotBlank() }`,
> więc przy braku pseudonimu pokazuje się `srv`. Alias profilu jest synchronizowany z API przy odświeżeniu listy
> i dashboardu (i czyszczony, gdy pseudonim zniknie). Frog nie ma abonamentu → etykieta **„Aktywny do”**.
> Karta pokazuje też **rozmiar `/storage`** (`Dysk: 15 GB +123 GB`) oraz **daty opłacenia**: „VPS opłacony do”
> (`/info.expires`) i „Storage opłacony do” (`/info.expires_storage`). Uwaga: `/serwery` **nie** zwraca
> `expires_storage`, dlatego potrzebne jest `/info` per serwer; gdy `/info` padnie, zachowujemy poprzednie dane.
> Serwer bez dostępu do API (np. `f1001`) zwraca z `/info` 400 — pokazujemy wtedy tylko dane z `/serwery`.
>
> **Nazwa aplikacji:** „MIKR.US Manager” (etykieta launchera, tytuł w menu, „O aplikacji”). Artefakt:
> `dist/mikrus-manager-0.1.0.apk`.
>
> **Limit API:** globalny limiter w warstwie sieci (`RateLimitInterceptor`, wspólny dla wszystkich klientów)
> trzyma **4 zapytania / 10 s** (zapas do limitu 5/10 s), a `safeApiCall`/`safeRawCall` ponawiają przy **429**.
> Dzięki temu widget i lista serwerów nie „zjadają” sobie limitu (wcześniej powodowało to 400/429 i gubienie danych).
>
> **Aktualizacja UI (ekrany):** dodawanie serwera przeniesione **na ekran „Serwery”** jako **okrągły przycisk „＋”
> w prawym górnym rogu** (`AddServerButton` w `DashboardTopButtons` — ten sam styl co przyciski dashboardu: 40 dp,
> tło `alpha 0.16` + obwódka `0.5`, przez `ScreenHeader.endActions`); na **samej górze listy** krótka notatka
> **„Wspierasz tę aplikację”** (klikalna karta → link polecający) — tytuł `titleMedium`, tekst `bodyMedium` na
> **pełnej szerokości karty**, więc jest kompletny i nie zawija się w wąskiej kolumnie. Dawny ekran
> **„Start / Kup serwer”** to teraz **„Recykling”** (tylko recykling: opis + „Otwórz stronę recyklingu” + lista
> dostępnych serwerów); świeża instalacja bez serwerów startuje na ekranie **Serwery**. Notatka jest pierwszym
> elementem `LazyColumn` (drag & drop kolejności działa dalej — pozycje dopasowywane po `key`, nie po indeksie).
> **Menu (szuflada):** usunięty wiersz **„Konto: …”** wraz z gwiazdką PRO; pozycje mają **ikony po lewej**
> (Serwery / Recykling / Ustawienia) rysowane wektorowo (`MenuIcons`, kolor z `LocalContentColor`) — bez
> dodatkowych zależności ikon.
> **Notatka o wsparciu:** link polecający → **oboje dostają +1 miesiąc abonamentu** (kupujący i autor), cena się
> nie zmienia, a zakup **motywuje autora do rozwoju aplikacji**. Pod tekstem jest **wyraźny przycisk
> „Kup z linku polecającego”** (sama klikalna karta nie była oczywista); karta też pozostaje klikalna.
> **Animowane podpowiedzi „Jak korzystać”** (`GestureHintCard`): miniatura karty + „wskaźnik dotyku”
> w pętli pokazują gesty, z podpisem i kropkami kroków. Na **liście serwerów** (dotknij / przeciągnij /
> przesuń w lewo) i na **dashboardzie** (przesuń w lewo = ukryj sekcję / przeciągnij = kolejność / dotknij =
> szczegóły; stopka o przywracaniu z „UKRYTE SEKCJE”). Pokazują się **tylko raz** — do zamknięcia **„✕”**
> (stan w `HintStore`); dashboard pokazuje ją przy **pierwszym wejściu**, lista po **dodaniu pierwszego serwera**.
> W **Ustawieniach** („Jak korzystać”) można je obejrzeć w oknie i przywrócić na ekranach
> („Pokaż ponownie na ekranach” → `HintStore.reset()`).

> **Optymalizacje i dobre praktyki (przegląd całości kodu):**
> - **Sieć:** klienty `OkHttp`/`Retrofit` są **cache'owane per klucz API** (`NetworkFactory.createFor`).
>   Wcześniej **każde** zapytanie „z kluczem” (widget, lista serwerów, test połączenia) budowało nowy klient
>   z własną pulą połączeń i wątków — teraz jest jeden klient na klucz konta.
> - **Release:** włączone **R8 (minify) + `shrinkResources`** z regułami dla kotlinx.serialization, Retrofit,
>   Glance (`ActionCallback`), WorkManager i enumów → APK **11,8 MB → 2,7 MB** (≈ −77%). Zweryfikowane na
>   urządzeniu (dashboard, parsery, widget i akcja „↻” widgetu, worker, recykling).
> - **Logowanie:** `HttpLoggingInterceptor` **tylko w buildach debug** — w release nie logujemy ruchu
>   (prywatność + mniej pracy).
> - **Limiter API:** nie trzymamy blokady na czas `Thread.sleep` — akcje użytkownika (amfetamina/restart)
>   naprawdę mają priorytet, zamiast czekać za śpiącym wątkiem tła.
> - **Dashboard:** licznik w tle budzi się rzadziej (5 s zamiast 1 s), a nowy stan jest emitowany **tylko gdy
>   coś się realnie zmieniło** — mniej rekompozycji UI i pracy CPU/baterii.
> - **Formatowanie czasu:** wspólne formatery `TimeFormats` (`ThreadLocal`) zamiast tworzenia
>   `SimpleDateFormat` przy każdym wywołaniu (było w kilku miejscach UI i w widgecie).
> - **Cache klienta:** sprzątanie wygasłych wpisów (limit 256) — brak nieograniczonego wzrostu pamięci.
> - **Porządki:** usunięty martwy kod (`formatDuration`, historia CPU w `WidgetStore`), uporządkowane importy.

> **Wielojęzyczność (PL/EN):** wszystkie teksty UI przeniesione do zasobów —
> `res/values/strings.xml` (polski, **domyślny**) i `res/values-en/strings.xml` (angielski).
> Język wybierany **automatycznie wg języka systemu** (na Androidzie 13+ można też ustawić język
> per aplikacja w ustawieniach systemowych). Objęte: menu, lista serwerów, recykling, ustawienia,
> dodawanie serwera, konfigurator widgetu, dashboard (sekcje, karty, dialogi), podpowiedzi gestów,
> powiadomienia, etykiety widgetu oraz komunikaty błędów i trybu odświeżania.
> Etykiety sekcji dashboardu (`DashboardSection`) trzymają `@StringRes` (nie gotowe teksty),
> a komunikaty zegara/trybu budujemy z szablonów zasobów (`clockNotice` przyjmuje szablony — logika
> bez zmian i dalej testowana). `ApiResult.errorMessage(context, …)` dokłada komunikat po stronie UI.
> (`app_name` = „MIKR.US Manager” w obu językach; `widget_description` przetłumaczony.)
>
> **Powiadomienie o trybie odświeżania:** bez skrótów „A”/„M” — wprost
> „Automatyczne odświeżanie włączone — co 30 s.” / „…wyłączone — odświeżaj, przeciągając ekran w dół.”

> **Amfetamina wprost z API (2026-10-16, na wniosek autora aplikacji):** `/info` zwraca teraz
> `amfetamina_active` (`TAK`/`NIE`), `amfetamina_until` i `amfetamina_available_at` — czyli „czy działa,
> do kiedy i kiedy znów można”. Dzięki temu:
> - **Koniec liczenia z logów** (`AmfetaminaCalculator.status` zostaje tylko jako ścieżka awaryjna,
>   gdy API nie poda tych pól) i **koniec zależności od Mikrus PRO** — cooldown (6 h, 4 h z PRO)
>   wynika wprost ze znaczników (`available_at − until + 30 min`).
> - **Widżet robi 2 zapytania zamiast 3**: `/stats` (RAM/dysk/load) + `/info` (nazwa, PRO, bazowy RAM
>   i stan amfetaminy) — oba cache’owane po stronie API 60 s; wypada niecache’owany `/logs`.
>   Lista serwerów też nie dociąga już `/logs` (jedno `/info` na serwer mniej pracy).
> - **Strefy:** daty panelu w czasie **Europe/Warsaw** i **bez sekund** (`2026-10-16 11:25`),
>   a `/logs` w **UTC** — dlatego osobne parsery (`AmfetaminaCalculator.parsePanelEpochMs` dla panelu,
>   `LogTimes.parseUtc` dla logów; `parseEpochMs` deleguje do `LogTimes`).
>   **Korekta 2026-10-22:** pola amfetaminy w `/info` są w **UTC** — parser rozpoznaje oba warianty
>   (patrz blok „Amfetamina: API przeszło na UTC”).
>   Liczniki liczymy z zapisanych znaczników (`AmfetaminaStatus.at`), bez sieci.

> **Logi w strefie telefonu + okno „Podaj klucz API” (2026-10-16, na wniosek autora aplikacji):**
> - **Logi:** `/logs` podaje `when_created`/`when_done` w UTC, więc godzina myliła (np. aktywacja
>   pokazywana jako 08:55 zamiast 10:55). Nowy parser `LogTimes` jest **jednym źródłem prawdy**
>   o formacie: `parseUtc` (UTC → epoch ms, używane m.in. przez `AmfetaminaCalculator`) oraz
>   `toLocal` (ten sam format, strefa telefonu — tym wyświetlamy karty logów; nieparsowalne zostają bez zmian).
> - **Klucz API dla nowego serwera / po zmianie klucza:** `/serwery` zwraca **wszystkie** serwery konta
>   panelu, ale `/info` działa tylko dla serwera z dostępem do API — więc auto-dodany serwer może
>   odpowiadać `403` (`{"error":"Niepoprawny klucz API i/lub serwer nie ma dostepu do API"}`).
>   Dlatego: brak klucza dla profilu albo `403` na `/info`+`/stats` otwiera okno **„Podaj klucz API”**
>   (przy braku klucza od razu przy wejściu na dashboard, przy odrzuconym — po nieudanym odświeżeniu).
>   Klucz jest weryfikowany zapytaniem `ping` (`/info` tym kluczem), a po sukcesie zapisywany dla profilu
>   (`ProfileRepository.setApiKey`), cache serwera czyszczony i dane ściągane od nowa. Pusty klucz nie jest
>   zapisywany przy dodawaniu profilu (profil „bez klucza” celowo, żeby poprosić o niego na dashboardzie).
>   Lista serwerów oznacza profile bez klucza plakietką „🔑 Podaj klucz” (znaczniki odświeżane przy wejściu
>   na ekran; Froga nie oznaczamy — nie ma API i nie da się wejść w jego dashboard).
> - **Aktywacja jest asynchroniczna (do 3 minut)** — zaraz po `/amfetamina` panel jeszcze pokazuje `NIE`.
>   Aplikacja i widget trzymają wtedy jawny stan **„w toku”** (⏳, bez zmyślonych wartości) i dopytują,
>   aż API potwierdzi (dashboard co 30 s do 4 min; `/info` unieważniony w cache po mutacji).

> **Klucz per serwer + szybszy dashboard (2026-10-16, testy na koncie z 3 serwerami):**
> - **Każdy serwer ma WŁASNY klucz API** (test krzyżowy: `srv1`↔`srv1` = `200`,
>   `srv1`↔`srv2` = `403`, odwrotnie tak samo). `/serwery` zwraca całe konto panelu, ale `/info`
>   przechodzi tylko z kluczem danego serwera. Dlatego:
>   - serwer auto-dodany z `/serwery` powstaje **bez klucza** (wcześniej dostawał klucz aktywnego profilu →
>     `403` na dashboardzie i zmarnowane zapytanie); dotyczy to też „Dodaj wszystkie serwery z konta”
>     (klucz dostaje tylko przetestowany serwer),
>   - lista serwerów odpytuje `/info` **kluczem każdego serwera**, a profile bez klucza i Frog **wcale**
>     (koniec z gwarantowanymi `403`),
>   - usunięcie profilu usuwa też jego klucz (zweryfikowane: 4 → 3 wpisy w `EncryptedSharedPreferences`,
>     a po ponownym dodaniu serwer znów prosi o klucz).
> - **Okno „Podaj klucz API” nie jest nadpisywane** przez auto-odświeżanie (co 30 s) — wcześniej komunikat
>   o złym kluczu mrugał i znikał, bo ścieżka „brak klucza” tworzyła świeży `ApiKeyDialogState` (bez `error`).
>   Teraz istniejące okno jest zachowywane (także w ścieżce „klucz odrzucony”).
> - **Dashboard ładuje się progresywnie:** `/info`, `/stats` i `/logs` lecą równolegle i są pokazywane
>   natychmiast (karta SERWER ~0,4-0,6 s, ZASOBY ~0,5-1,7 s, bo API liczy `/stats` nawet 1,6 s), a sekcje
>   sieciowe (`/porty`, `/domain`, `/cloud`) dociągają się w kolejnym oknie limitu. Wcześniej ekran czekał
>   na **wszystkie** zapytania (nawet kilkanaście sekund).
> - **Limiter = realny limit API:** 5 zapytań / 10 s liczone dla **wszystkich** zapytań (także akcji
>   użytkownika), tło maks. 3 / 10 s. To usuwa `429` na ostatniej sekcji, wywołane `ping`-iem klucza chwilę
>   przed odświeżeniem. Ponowienie po `429` czeka pełne okno (~11 s) — i wtedy zwraca `200`; dodatkowo
>   `CacheInterceptor` oddaje przeterminowaną kopię, więc sekcja nie miga pustką.
> - **Zmierzone (emulator, PL):** zimny start ~2,6 s; wejście na serwer — góra ekranu po ~0,5-1,2 s,
>   pełny zestaw sekcji ~10,5 s (drugie okno limitu); auto-odświeżenie po 60 s to 1-4 zapytania
>   (reszta z cache: 30 s `/logs`, 60 s `/info|/stats|/porty|/serwery`, 300 s `/domain|/cloud`);
>   weryfikacja klucza (`ping`) 0,7-0,9 s (przy złym kluczu `403`).

> **Leniwe sekcje + nowy link polecający + jaśniejszy opis klucza (2026-10-16):**
> - **Wejście na dashboard to już tylko 3 zapytania** (`/info`, `/stats`, `/logs`) — dokładnie to, co widać
>   na górze ekranu. `/porty`, `/domain`, `/cloud` dociągają się, dopiero gdy ich karta **wjedzie na ekran**
>   (`DashboardViewModel.onSectionVisible` + `LaunchedEffect(section, lastUpdatedEpochMs)` w elemencie
>   `LazyColumn`). TTL pilnuje `DashboardSection.lazyTtlMs` (`/porty` 60 s, `/domain`|`/cloud` 300 s) —
>   te same wartości co `CacheInterceptor`, więc cache rozstrzyga, czy naprawdę wyjść do sieci.
> - **Zmierzone (emulator `Mikrus_API36`):** wejście na serwer = 3 żądania (`/logs` 814 ms, `/info` 808 ms,
>   `/stats` 2147 ms) i góra gotowa od razu; przewinięcie w dół = `/cloud` 62 ms, `/domain` 165 ms,
>   `/porty` 166 ms (wszystkie `200`); auto-odświeżanie co 30 s dokłada 1-3 żądania i **nie powtarza**
>   sekcji sieciowych, dopóki nie wygaśnie ich cache (sprawdzone: przez 2 min żadnego powtórzenia).
> - **Link polecający:** `https://mikr.us/?r=8c0eb94b` → **`https://mikr.us/?r=mikrusmanager`**
>   (`AppLinks.REFERRAL`; zaktualizowane też skille i `docs/`).
> - **Opis miejsca z kluczem API** poprawiony na realną ścieżkę panelu: **Panel mikr.us → Automatyzacja → API**
>   (PL/EN: okno „Podaj klucz API”, pusta lista serwerów, ekran dodawania serwera). Deep-link `API_PANEL`
>   pozostaje `https://mikr.us/panel/?a=api`.

> **Statusy recyklingu + naprawa widgetu + 15/30 min (2026-10-16, na wniosek autora aplikacji):**
> - **Statusy recyklingu:** `recykling.txt` używa dziś dwóch statusów — **`wolny`** i **`opłacany`**.
>   Nowy model `RecyclingStatus` (`FREE` / `PAID` / `LOCKED` / `UNKNOWN`) mapuje tekst źródła tolerancyjnie
>   (wielkość liter, polskie znaki: `opłacany` = `oplacany`, synonimy `paid`, `zajęty`, `odblokowany`).
>   Karta recyklingu ma teraz **znaczek z ikoną i podpisem**: 🟢 🔓 **Wolny**, 🟠 💰 **Opłacany**,
>   ⚠️ 🔒 **Zablokowany**, a dla statusów, których jeszcze nie znamy — **❓ „Nieznany”** (świadomy znak
>   zapytania: nie zgadujemy). 5 nowych testów (`RecyclingStatusTest`).
> - **Widget „nic nie wyświetlał” — naprawione.** Przyczyna (ustalona na podstawie źródeł Glance
>   1.2 i logów urządzenia): `GlanceAppWidget.update()` bywa **bezskuteczne**, gdy dla widgetu istnieje
>   „żywa” sesja Glance. `SessionManager.isSessionRunning` wymaga `isOpen`, którego launcher nie ustawia
>   (`wasOpen=false`), a WorkManager przy `ExistingWorkPolicy.REPLACE` podmienia zadanie sesji — więc nowa
>   kompozycja nie powstaje i widget zostaje na starym stanie albo na „Pobieram dane…” mimo zapisanej
>   migawki. Objaw w logu: `Closing session appWidget-11 wasOpen=false hasError=false events=[]`.
>   Dopiero ręczne ↻ (po wygaśnięciu sesji) go ratowało. Teraz:
>   - **stan Glance jako wyzwalacz przerysowania**: `MikrusWidget.provideGlance` czyta
>     `currentState(WIDGET_STATE_TICK)` i **dane w kompozycji**, a `WidgetUpdater.renderOne()` po każdym
>     zapisie robi `updateAppWidgetState` (podbija `dataTick`) **i** `update()`. Zmiana znacznika
>     przerysowuje widget natychmiast, także przy żywej sesji — zweryfikowane na emulatorze:
>     `compose: widgetId=10 tick=1792157353572 … notice=null` (widget, który wcześniej nie chciał się
>     odświeżyć, pokazał dane bez dotykania ↻),
>   - **druga próba bez sieci** za 20 s (`WidgetRefreshWork.runRenderLater` → `WidgetUpdater.render`)
>     jako siatka bezpieczeństwa (`render: widgety=[11, 10, 9]`),
>   - `WidgetBootReceiver` obsługuje **`MY_PACKAGE_REPLACED`** — po aktualizacji apki widgety odświeżają
>     się **same** (log `BootReceiver: MY_PACKAGE_REPLACED`, oba widgety dostały świeże dane bez dotykania),
>   - `provideGlance` **samonaprawia się**, gdy nie ma migawki (świeży widget, restart pulpitu) —
>     zleca `WidgetRefreshWork.runOnce` z blokadą `claimSelfHeal` (max raz na minutę),
>   - **nigdy nie ma pustki**: brak klucza API → „Brak klucza API — otwórz aplikację…”, usunięty serwer →
>     „Serwer usunięty z aplikacji…”, błąd sieci/limit → **stare dane + ⚠** obok godziny, brak danych →
>     „Pobieram dane…”. Powód zapisuje `WidgetStore.saveNotice` (`NO_KEY` / `NO_SERVER` / `API_ERROR`),
>   - `WidgetUpdater` łapie wyjątki **per widget** (jeden zepsuty nie blokuje reszty) i loguje decyzje
>     tagiem `MikrusWidget` (`update(force=…)`, `render: widgety=[…]`, `widget N: migawka zapisana`,
>     `compose: widgetId=… tick=…`).
> - **Częstotliwość widgetu: tylko 15 i 30 min** (koniec z 60 s / 5 min). `WidgetStore.getConfig` sprowadza
>   stare zapisane wartości do 15 min, `WidgetScheduler` ma podłogę 15 min. Wyjście z aplikacji odświeża
>   widgety z `force = false` (tylko gdy interwał minął), więc nie zjada limitu API.
> - **Większy przycisk ↻:** zamiast gołej literki — **kafel 32/38 dp** (okrągłe tło `#33FF8A3D` + pomarańczowy
>   ↻, `contentDescription` dla czytnika ekranu). Łatwo trafić palcem, także na niskim wariancie widgetu.
> - **Wyśrodkowanie ikony ↻ w kółku (poprawka).** Literka `↻` była rysowana jako tekst, a tekst w Glance jest
>   wyrównywany **linią pisma** (z zapasem na zejście), więc optycznie „uciekała” w górę kółka. Teraz ikona jest
>   **rysowana bitmapą** (`WidgetGaugeRenderer.refreshIcon()`: łuk + grot, środek łuku = środek bitmapy) —
>   pomiar na ekranie: środek ikony vs środek kółka = **0,6 dp**, marginesy 9,1 / 9,5 / 9,1 / 10,3 dp.
>   Zasada: **żadnych glifów czcionki na ikony w widgecie** — tylko bitmapy (tak jak zegary).
> - **Nazwa serwera i godzina wyrównane do środka przycisku ↻.** Wcześniej nazwa była dociśnięta do góry
>   (`Alignment.Top`), a przycisk ↻ sięgał niżej — wyglądało to jak dwa różne wiersze. Teraz cały nagłówek to
>   `Row(verticalAlignment = CenterVertically)`: **środek nazwy, środek godziny i środek kółka to jeden punkt**
>   (pomiar na zrzucie 1080×2400 @420 dpi: nazwa 598 px, godzina 598 px, przycisk 597,5 px → różnica **0,2 dp**).
>   Kółko wypełnia sobą „powietrze” nad i pod literami, więc nagłówek czyta się jak jeden rząd.
> - **Godzina ostatniego odświeżenia większa:** własny rozmiar `timeSize` (9/11/12 sp) zamiast rozmiaru podpisów
>   zegarów — na ekranie cyfry 17–18 px zamiast 14–15 px.
> - **Pierścień „Storage” (dokupiony dysk).** `df` z `/stats` zwraca poza `/` także podmontowane dyski —
>   `123G 28K 117G 1% /storage`. Widget pokazuje teraz **piąty pierścień** z osobną ikoną (stos „talerzy”,
>   rysowaną bitmapą), a pod nim „użyte / całe GB”. Pierścień pojawia się **tylko wtedy, gdy serwer naprawdę ma
>   `/storage`** (inaczej byłby wiecznie pustym, mylącym kołem) — serwer bez storage nadal ma cztery kolumny.
>   Dane bierzemy z **tej samej** odpowiedzi `/stats`, więc nie dochodzi żadne zapytanie do API.
>   W kodzie: `ServerStats.storage` (punkt montowania `/storage`), pola `storage*` w `WidgetSnapshot`
>   i `WidgetStore`, `WidgetGaugeRenderer.storage()/storageInfo()`.
> - **Prawdziwy powód „małych” wskaźników — zły wariant rozmiaru (ważne dla przyszłych zmian).**
>   `SizeMode.Responsive(180×58, 250×120)` sprawiał, że launcher **zawsze wybierał mniejszy wariant**, a
>   rozciągał tylko tło: zawartość była rysowana w rozmiarach wariantu „compact” (przycisk 32 dp, pierścienie
>   44 dp) i wisiała na środku karty 360 dp. Zmierzone na emulatorze 1:1 (przycisk 84 px = 32 dp przy 420 dpi,
>   padding 12 dp = 31,5 px) — **żadnego przeskalowania ~0,84**, o którym wcześniej pisałem. Teraz jest
>   **`SizeMode.Exact`**, a `LocalSize.current` w kompozycji zwraca prawdziwą komórkę pulpitu (**360,4 × 104 dp**).
>   Zasada: układ widgetu liczymy z `LocalSize`, nie z zaszytych sum.
> - **Trzy ligi wielkości + szerokość kolumny z miejsca.** `compact` (height < 90 dp, 1 komórka) / `tight`
>   (< 130 dp — typowa komórka telefonu ~104 dp) / luźna. Szerokość kolumny i pierścienia wynika z tego, ile
>   miejsca zostało: `gaugeWidth = (LocalSize.width - paddingi - odstępy) / liczba pierścieni`, a pierścień
>   dodatkowo ogranicza wysokość (`height - nagłówek - odstępy - podpis`). Dzięki temu i wąski widget
>   (266 dp → pierścień 40 dp, podpisy 8 sp), i szeroki (360 dp → pierścień 40 dp, podpisy 10 sp) mieszczą się
>   **bez obcinania** (pomiar karty 104 dp: nagłówek 7–39 dp, pierścień 45–82 dp, podpisy 89–96,4 dp).
> - **Podpisy pod pierścieniami dobierają czcionkę do najdłuższego tekstu.** Przy pięciu kolumnach
>   („29 / 1280 MB”, „23.0/14.2/12.5”) tekst kończył się wielokropkiem. Teraz: wartości `load` ≥ 10 bez
>   miejsca po przecinku („13/13/11”, a małe dalej „0.3/0.2/0.1” — nie tracą sensu na spokojnym serwerze),
>   a rozmiar czcionki wynika z najdłuższego podpisu i szerokości kolumny
>   (`gaugeWidth / (długość × 0,58)`, 7–10 sp). Glance nie umie zmierzyć tekstu, więc to szacunek —
>   `maxLines = 1` i zapas w mnożniku chronią przed ucięciem.
> - **Zweryfikowane na emulatorze `Mikrus_API36`:** trzy widgety (srv1 z `/storage` → pięć pierścieni,
>   srv2 bez storage → cztery) pokazują dane zaraz po instalacji; tap w ↻ (`update(force=true)`,
>   `migawka zapisana, przerysowuję`) odświeża dane. Testy jednostkowe: **62/62** (12 plików).

> **Widget czytelniejszy: średni ↻, wybór pierścieni, układ „flow” (2026-10-17, na wniosek autora aplikacji):**
> - **Przycisk ↻ w rozmiarze pośrednim.** Kafel 32/38 dp zjadał 38 % wysokości karty i przyciągał wzrok
>   mocniej niż dane. Teraz **28 dp** (`tight`) / 32 dp (luźna) / 24 dp (1 komórka) — „średni”: mniejszy od
>   poprzedniego, wciąż wyraźnie klikalny i nie dominuje nad pierścieniami.
> - **Zaoszczędzone dp poszły na pierścienie i podpisy.** Nagłówek schudł o 4–6 dp, więc na karcie 104 dp
>   pierścień ma **44 dp** (wcześniej 40), a podpisy **11 sp** (wcześniej 9): `29/1280 MB`, `0.8/15 GB`,
>   `0.0/123 GB`. Podpisy piszemy też zwięźlej, bez spacji przy „/” (`29 / 1280 MB` → `29/1280 MB`) —
>   bez tej zmiany większa czcionka nie zmieściłaby się przy pięciu kolumnach (64,1 dp).
> - **Wybór pierścieni per widget (prośba: „co ma być wyświetlane”).** Nowy `domain/model/WidgetMetric`
>   (`RAM`, `DISK`, `STORAGE`, `LOAD`, `AMFETAMINA`) trzymany jako **bitmaska** w `WidgetConfig.metrics`
>   i w `SharedPreferences` (`met_<id>`). Konfigurator widgetu ma sekcję **„Co pokazywać”** z checkboxami
>   (stan wczytuje się z zapisanej konfiguracji), a `mikrus_widget_info.xml` dostał
>   `widgetFeatures="reconfigurable"` — dzięki temu launcher (Android 12+) pozwala **edytować istniejący
>   widget** (długie przytrzymanie → Edytuj; na zrzucie widać podpowiedź „Tap to change widget settings”).
>   Ekran reaguje na tryb: przycisk mówi „Zapisz zmiany”, nie „Dodaj widget”. Mniej pierścieni = większe
>   koła i większe podpisy, więc to realna odpowiedź na „mało czytelne”, a nie kosmetyka.
>   Przy okazji naprawiony błąd: lista profili wczytuje się asynchronicznie i **pusty** `LaunchedEffect`
>   kasował serwer wybrany na starcie (konfiguracja otwierała się zawsze na pierwszym serwerze z listy).
> - **Pierścienie układają się w rzędy („flow”), gdy to się opłaca.** Glance nie ma `FlowRow`, więc
>   podział na rzędy liczy `WidgetLayout.plan()` (**czysta funkcja, testowana jednostkowo**): dla każdej
>   liczby rzędów sprawdza, jaki pierścień się zmieści (`min( szerokość kolumny, wysokość na rząd )`)
>   i wybiera układ z **największym kołem**, a przejście na kolejny rząd musi dać **zysk ≥ 8 %** (bez tego
>   układ „migał” przy zmianie rozmiaru o 2 dp). Efekt: przy 266 dp szerokości i 5 pierścieniach w wysokim
>   widżecie układ to **3 + 2** (pierścień 52,5 dp zamiast 40,4 dp), a rzędy są wyśrodkowane. Ważne
>   rozróżnienie: w **niskiej** karcie więcej rzędów tylko **zmniejsza** koła (wysokość dzieli się na rzędy),
>   więc wtedy zostaje jedna linia — a na „ciasno” odpowiedzią jest wybór mniejszej liczby pierścieni.
>   Gdy karta jest za niska nawet na podpisy, `showLabels = false` i rysowane są same pierścienie
>   (koniec obcinania tekstu w wariancie poziomym).
> - **Naprawione miganie języka podpisów (PL/EN).** Widget pokazywał raz „Gotowa”, raz „Ready” —
>   zależnie od tego, czy użytkownik był ostatnio w aplikacji. Przyczyna: proces bez aktywności na wierzchu
>   wraca do języka **systemu**, a język **per-app** (`pl`, `adb shell cmd locale get-app-locales`) ma tylko
>   wtedy, gdy aplikacja jest uruchomiona. Teraz `localizedContext()` czyta język aplikacji
>   (`LocaleManager.getApplicationLocales`, API 33+) i składa kontekst z tą konfiguracją. Sprawdzone:
>   po czystej instalacji (bez otwierania aplikacji) wszystkie trzy widgety mówią po polsku.
> - **Nigdy pustki, także przy „pustym” wyborze.** Jeśli wybrane pierścienie nic nie dają (np. zaznaczony
>   tylko „Storage”, a serwer go nie dokupił), widget pokazuje podpowiedź
>   („Nic tu nie widać — zaznacz wskaźniki w ustawieniach widgetu…”), a nie pustą kartę.
> - **Rozmiary w jednym miejscu:** `widget/WidgetStyle.kt` — trzy ligi (`oneCell` < 90 dp, `tight` < 130 dp,
>   luźna) z paddingami, odstępami, rozmiarem ↻, czcionkami, `minRing`/`maxRing`, `labelReserve`.
>   `MikrusWidget` tylko z nich korzysta.
> - **Zweryfikowane na emulatorze `Mikrus_API36`** (1080×2400 @420 dpi, `LocalSize` 360,4 × 104 dp):
>   szeroki widget `srv1` → 5 pierścieni 44 dp z podpisami 11 sp; wybór „tylko Storage” na serwerze bez
>   `/storage` → podpowiedź zamiast pustki; zapis konfiguracji → log `metrics=19` dla jednego widgetu i `31`
>   dla drugiego (konfiguracja jest **per instancja**). Testy jednostkowe: **73/73** (14 plików) — nowe
>   `WidgetLayoutTest` (7 testów: 1 linia, 3+2, brak dublowania rzędów, brak podpisów, brak przepełnienia
>   wysokości) i `WidgetMetricTest` (4 testy maski bitowej).

> **Nazwa serwera równo od lewej i od góry (2026-10-17, na wniosek autora aplikacji):**
> - **Objaw (zmierzony, nie „na oko”):** nazwa stała **12,2 dp od lewej, ale 16,0 dp od góry** — oko czytało to
>   jako zbyt duże „powietrze” nad nazwą. Przyczyna nie jest oczywista: nagłówek jest wyśrodkowany względem
>   kółka ↻ (28 dp), a linia pisma nazwy (14 sp) jest od kółka niższa, więc litera i tak startuje poniżej
>   `paddingTop`, a nad cyframi zostaje jeszcze światło linii pisma. Wzór:
>   `odstęp od góry = paddingTop + (refreshSize − wysokośćLinii)/2 + (ascent − capHeight) ≈ paddingTop + 8,8 dp`
>   (dla 28 dp i 14 sp) — dlatego `paddingTop` nie może być równy marginesowi bocznemu.
> - **Poprawka:** `paddingTop` 7 → **5 dp**, margines boczny 12 → **14 dp** (liga ciasna 5/14, luźna 4/14,
>   1-komórkowa 5/12). Nazwa stoi teraz **13,7 dp od lewej i 14,1 dp od góry (różnica 0,38 dp)**, a pierścień
>   urósł z 44 do **46 dp**. Kółko ↻ zostało 14 dp od prawej i 5 dp od góry — świadomie nie zmniejszałem
>   `paddingTop` bardziej, bo przy agresywnym promieniu zaokrąglenia launcherów (do 28 dp) przycisk zacząłby
>   wychodzić poza sylwetkę karty.
> - **Zasada w skillu:** `paddingTop` **musi** być mniejszy od `horizontalPadding` o światło linii pisma nazwy
>   (≈8,8 dp dla kółka 28 dp i nazwy 14 sp). Pilnować tego **pomiarem na zrzucie** (bbox białych pikseli nazwy
>   vs krawędzie karty), bo zmiana rozmiaru ↻ albo czcionki nazwy od razu to przesuwa.
> - `WidgetLayoutTest` przeliczony na nowe paddingi (kolumna 63,3 dp, pierścień 46 dp, podpisy 10,9 sp,
>   zamknięcie 3+2 dla 250 dp → 55,5 dp vs 39,6 dp w jednej linii). **73/73 testów**, `assembleDebug`
>   i `assembleRelease` zielone; `dist/mikrus-manager-0.1.0.apk` (2 946 291 B, SHA256 `7881E0E4E34A1749…`).

> **Limit API: 5/10 s jest PER KLUCZ, nie per IP — zmierzone (2026-10-17):**
> - **Po co:** przed optymalizacją limitera trzeba było ustalić, czy budżet 5/10 s dzielą wszyscy użytkownicy
>   (IP), całe konto panelu, czy pojedynczy klucz. Dokumentacja `api.mikr.us` mówi tylko „Nie przesadzaj z liczbą
>   requestów!”, a w repo krążyły sprzeczne zapisy („per klucz/IP” w `response-fields.md`, „na klucz” w
>   `API-RESPONSES.md`) — czyli hipoteza, nie pomiar.
> - **Metoda:** dwa klucze **jednego konta** (`srv1`, `srv2` — `/serwery` zwraca oba), jeden publiczny
>   IP, ta sama krawędź Cloudflare (`CF-RAY: …-WAW`). Sekwencja: 5× `POST /logs` kluczem A (do `429`), potem
>   **natychmiast** 1× `POST /logs` kluczem B, na końcu 5× `POST /stats` kluczem A (endpoint z cache 60 s).
> - **Zakres:** klucz A dostaje `429` na **6. żądaniu**, a klucz B w tej samej sekundzie zwraca `200` → limit
>   jest **per klucz API** (per IP i per konto wykluczone). Jeden licznik obsługuje wszystkie endpointy klucza
>   (`/info` + `/logs` dzielą budżet).
> - **Cache a limit:** 5× ten sam `/stats` (z cache, 75–93 ms) → 5× `200`, **6. → `429`**. Czyli trafienie w
>   cache serwera **zużywa slot**, mimo że zimny start tego samego endpointu to 1709 ms. Jedyną realną
>   oszczędnością jest cache **klienta** (nasz `CacheInterceptor` nie wysyła żądania — nie liczy się do limitu).
> - **Nagłówki:** `429` bez `Retry-After` i bez `X-RateLimit-*`; `Server: cloudflare`, `cf-cache-status: DYNAMIC`
>   (Cloudflare nie cache'uje — cache 60 s liczy aplikacja mikr.us). Powrót klucza do `200` po **11 s**, co
>   potwierdza `RETRY_AFTER_MS = 11_000` w `ApiCall.kt`.
> - **Konsekwencja → zrobione (2026-10-17):** nasz `ApiRateLimiter` trzymał **jeden globalny licznik 5/10 s dla
>   wszystkich kluczy**, więc przy trzech serwerach marnował większość dostępnego budżetu i dławił odświeżanie
>   serwerów wzajemnie (to źródło „wiszących” zapytań opisanych wyżej). Limiter przepisany na **per klucz** —
>   szczegóły i pomiar w bloku „Limiter per klucz API” niżej.
> - **Zapisane w:** [`docs/API-NOTES.md`](API-NOTES.md) (kontrakt + „Tempo”), [`docs/API-RESPONSES.md`](API-RESPONSES.md)
>   (nagłówek + „Tempo”), [`docs/PLAY-REQUEST.md`](PLAY-REQUEST.md) (limiter + zakres).

> **Limiter per klucz API (2026-10-17, zmierzone na emulatorze):**
> - **Co było nie tak:** `ApiRateLimiter` trzymał **jeden licznik na proces** (5/10 s łącznie, tło 3/10 s łącznie),
>   choć zmierzony budżet należy do **klucza**. Przy dwóch–trzech monitorowanych serwerach tło jednego serwera
>   zjadało rezerwę pozostałych, a nadwyżkowe żądania czekały w `acquire` do 10 s (stąd „wiszące” odświeżenia).
> - **Co jest teraz:** licznik jest **per klucz** — klucz mapy to **skrót SHA-256** wartości nagłówka
>   `Authorization` (plaintekst klucza nie trafia do mapy ani do logów), mapa ma `MAX_KEYS = 16` i czyszczenie
>   wpisów bez aktywnych slotów (LRU w ostateczności). Każdy klucz ma własne okno 5/10 s, a zapytania bez
>   priorytetu (tło: odświeżanie, widget) mieszczą się w **3/10 s na klucz** — dwa sloty zostają wolne na akcję
>   użytkownika. Akcje użytkownika (`/restart`, `/amfetamina`, `/db`) nie czekają za kolejką tła, ale nadal
>   respektują twardy limit 5/10 s. Sen trzyma blokadę **tylko na czas sprawdzenia stanu** (nie na czas
>   oczekiwania), więc jedno śpiące żądanie nie blokuje innych kluczy ani akcji użytkownika.
> - **Nagłówek `X-Mikrus-Priority`** (nasz wewnętrzny znacznik priorytetu) jest **zdejmowany** z żądania przed
>   `chain.proceed` — do `api.mikr.us` nie wysyłamy własnych nagłówków.
> - **Testy:** `ApiRateLimiterTest` (14 testów) na wstrzykiwanym zegarze (`sleep` przesuwa zegar, więc testy nie
>   śpią, a widać **czy i kiedy** limiter przepuścił żądanie) + testy okablowania interceptora (klucz czytany
>   z `Authorization`, nagłówek priorytetu zdjęty). Sprawdzone w obie strony: po chwilowym zwróceniu stałego
>   skrótu klucza (stan „jeden licznik dla wszystkich”) **4 testy czerwienieją**, z poprawką są zielone.
>   **91/91 testów.**
> - **Pomiar (emulator `Mikrus_API36`, odświeżenie 3 widgetów = 2 klucze × 2 zapytania, konto z `srv1`
>   i `srv2`):** z licznikiem globalnym czwarte żądanie czekało do wygaśnięcia pierwszego slotu —
>   `--> /stats` 09:31:36.321, `--> /info` **09:31:46.471** (dokładnie +10,15 s); z licznikiem per klucz ten sam
>   przebieg: 09:32:44.834 i **09:32:46.929** (żądania idą jedno po drugim, przerwy to tylko czas odpowiedzi API).
> - **Pliki:** `data/remote/interceptor/RateLimitInterceptor.kt` (limiter + interceptor),
>   `app/src/test/.../data/remote/interceptor/ApiRateLimiterTest.kt`.
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 947 087 B, SHA256 `2A90D335200BEACB…`).
> - **Zapisane w:** [`docs/API-NOTES.md`](API-NOTES.md) („Tempo”), [`docs/API-RESPONSES.md`](API-RESPONSES.md) („Tempo”),
>   `RateLimitInterceptor.kt` (implementacja).

> **P1 z audytu — naprawy poprawnościowe (2026-10-17, zmierzone na emulatorze):**
> - **P1-A anulowanie korutyny w `ApiCall.kt`.** `safeApiCall`/`safeRawCall` łapały `catch (e: Exception)`,
>   a `CancellationException` **jest** `Exception` — anulowanie zamieniało się więc na `ApiResult` i kod po
>   wywołaniu biegł dalej. Skutek: `collectLatest` w dashboardzie, po zmianie serwera, dopisywał do stanu UI
>   dane **starego** profilu (a przy `429` ponowienie po 11 s wykonywało się już po anulowaniu). Dodane
>   `catch (e: CancellationException) { throw e }` przed `IOException` w obu funkcjach. To samo w `WidgetUpdater`
>   — pętla po widgetach w `WidgetRefreshWork` po połknięciu anulowania szłaby dalej do API i marnowała limit.
> - **Test, który tego pilnuje:** `ApiCallTest` (4 testy) — po `job.cancel()` kod za wywołaniem **nie może**
>   się wykonać. Sprawdzone w obie strony: ze starym zachowaniem test **czerwienieje**, z poprawką jest zielony.
>   **77/77 testów**, `assembleDebug` i `assembleRelease` zielone.
> - **P1-B `runBlocking` w `MainActivity.onCreate`.** Deep-link z widgetu blokował wątek główny (odczyt DataStore
>   + zapis `setActive`) jeszcze przed `setContent`. Usunięty; profil przełącza `AppNav` w `LaunchedEffect`.
>   Aby nie zgubić intencji („dashboard od razu na właściwym serwerze”), doszła **bramka deep-linku**: gdy
>   `start_srv` wskazuje profil, który nie jest jeszcze aktywny, `AppNav` czeka z wejściem na dashboard na
>   przełączenie profilu (gdy takiego serwera nie ma w aplikacji — nie czeka, więc nie ma pustego ekranu).
>   - **Pomiar (aktywny `srv2`, klik w widget `srv1`):** z bramką **6 zapytań, wszystkie `200`**;
>     po chwilowym wyłączeniu bramki **8 zapytań**, w tym **`429`** (dashboard zdążył pobrać dane starego
>     profilu) i dwa **`403`** (`/domain`, `/cloud` poszły już z kluczem nowego serwera, a ciało żądania było
>     zbudowane dla starego — czyli mieszanka dwóch profili). Zrzut ekranu potwierdza, że dashboard pokazuje
>     `srv1`, a nie stary serwer.
> - **P1-C `allowBackup` + EncryptedSharedPreferences.** Kopia zapasowa mogła przywrócić `mikrus_secrets.xml`
>   na innym urządzeniu, gdzie nie ma klucza głównego Keystore → `EncryptedSharedPreferences.create` rzuca
>   wyjątek, a że magazyn powstaje w `AppContainer` (`MikrusApp.onCreate`), **aplikacja nie wstaje** (bez
>   żadnego ekranu i bez szansy na reakcję użytkownika).
>   - Dodane `res/xml/backup_rules.xml` (`android:fullBackupContent`, Android ≤ 11) i
>     `res/xml/data_extraction_rules.xml` (`android:dataExtractionRules`, Android 12+: kopia w chmurze **i**
>     transfer urządzenie→urządzenie) — oba wykluczają `mikrus_secrets.xml`. Reszta danych (profile,
>     konfiguracja widgetów) kopiuje się dalej, bo nie zawiera sekretów.
>   - Samonaprawa w `SecretStore.openOrRecreate`: nieodszyfrowywalny plik jest usuwany i zakładany od nowa,
>     a użytkownik wpisuje klucze ponownie (dashboard pokazuje wtedy „🔑 Podaj klucz”).
>   - **Pomiar (symulacja przywrócenia kopii):** keyset w `mikrus_secrets.xml` podmieniony na
>     nieodszyfrowywalny → logcat `MikrusSecrets: … can't read keyset … not a valid hex string`, stos przez
>     `SecretStore.create → openOrRecreate → SecretStore.<init> → AppContainer.<init> → MikrusApp.onCreate`,
>     ale **proces żyje, brak `FATAL EXCEPTION`**, plik odtworzony z nowym keysetem, UI pokazuje listę serwerów
>     z „🔑 Podaj klucz”. Po odtworzeniu backupu kluczy (ten sam Keystore) zapytania znów `200`.
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 947 087 B, SHA256 `1C302775FEA78BF6…`).
> - **Zapisane w:** [`docs/ADR-0001-stack.md`](ADR-0001-stack.md) (warstwy, sieć, bezpieczeństwo) oraz
>   `SecretStore`/`SecretStorage` (implementacja).

> **P2 z audytu — higiena wykonania (2026-10-17, zmierzone na emulatorze):**
> - **P2-A krypto poza wątkiem głównym + leniwe otwarcie magazynu kluczy.** `SecretStorage` ma teraz metody
>   `suspend`, a `SecretStore` otwiera `EncryptedSharedPreferences` **leniwie** — pierwsze użycie wypada już
>   w `withContext(Dispatchers.IO)`. Wcześniej magazyn powstawał w konstruktorze `AppContainer`, czyli na
>   **wątku głównym `MikrusApp.onCreate`** (ten sam stos, który wyszedł w P1-C), a każde `getApiKey` (odszyfrowanie
>   AES-GCM kluczem z Keystore) leciało na dyspozytorze wołającego, najczęściej `Dispatchers.Main` z `viewModelScope`.
>   - **Pomiar (ta sama metoda co P1-C — keyset podmieniony na niepoprawny, potem przywrócony z kopii):**
>     stos idzie teraz `SecretStore.getApiKey → SynchronizedLazyImpl.getValue → SecretStore.prefs (linia 27) →
>     openOrRecreate → EncryptedSharedPreferences.create`, wywołany z `DispatchedTask.run` na wątku **6127**
>     (wątek główny procesu to **6110**) i **bez** `MikrusApp.onCreate`/`AppContainer.<init>` w śladzie.
>     Proces żyje, brak `FATAL EXCEPTION`, plik odtworzony (1144 B), po przywróceniu kluczy zapytania znów `200`.
> - **P2-B cache bitmap pierścieni widgetu.** `WidgetGaugeRenderer` trzyma gotowe bitmapy w LRU (24 szt. ≈ 2,5 MB)
>   pod kluczami **rozłącznymi między pierścieniami** (`ram:`/`disk:`/`storage:`/`amf:`; stan amfetaminy należy
>   do klucza RAM), a ikona ↻ jest jedną instancją (`by lazy`). Pierścienia `load` **nie** cache'ujemy: wartości
>   są ciągłe, więc trafienie byłoby przypadkiem, a pamięć zostałaby zajęta na stałe.
>   - **Pomiar (3 widgety, 2 klucze; chwilowa instrumentacja HIT/MISS):** **33 z 39** renderów to trafienia —
>     `MISS` to tylko 6 pierwszych narysowań (po jednym na różny klucz, ~1–3 ms), a każde kolejne przerysowanie
>     Glance (jest ich kilka na jedno odświeżenie) jest darmowe.
>   - **Test:** `WidgetGaugeRendererTest` (5 testów) — klucze różnych pierścieni nie mogą się zlać (to pokazałoby
>     np. procent RAM na pierścieniu dysku ani piorun ze starego stanu), brak danych ≠ 0%, ułamek amfetaminy
>     zaokrąglany do 1% (3,6° — poniżej progu widoczności). Samych bitmap nie da się w teście JVM utworzyć.
> - **P2-C cache dashboardu bez haseł i z ograniczeniem rozmiaru.** `DashboardMemoryCache` zapisuje stan
>   **bez** danych z `/db` (czyści `databases`, `databasesLoaded = false`) — cache jest **statyczny**, więc
>   hasła nie mogą w nim czekać po wyjściu z ekranu (wpis serwera, do którego już nie wrócimy, trzymałby je
>   do końca życia procesu). Dane z `/db` i tak pobieramy na żądanie, po biometrii, do okna, które samo się zamyka.
>   Mapa to teraz LRU na 4 serwery (wcześniej rosła z liczbą kiedykolwiek odwiedzonych serwerów).
>   - **Test:** `DashboardMemoryCacheTest` (3 testy) — hasła nie przechodzą przez cache, reszta stanu zostaje,
>     najstarszy serwer wypada z LRU.
> - **P2-D odbiorniki nie robią sieci.** `WidgetUpdateReceiver` i `WidgetBootReceiver` tylko **zlecają**
>   odświeżenie (`WidgetRefreshWork.runOnce`) i planują alarm; sieć wykonuje `WidgetRefreshWorker`. Transmisja
>   ma ~10 s budżetu (`goAsync()`) i po tym czasie system uznaje odbiornik za zawieszony, a odświeżenie kilku
>   widgetów potrafi czekać na zwolnienie slotu limitera (per klucz) — czyli wcześniej dało się ten budżet przekroczyć.
>   - **Pomiar:** `MY_PACKAGE_REPLACED` → `WM-SystemJobScheduler: Scheduling work … WidgetRefreshWorker`
>     (09:59:16.212) → `Worker result SUCCESS` (09:59:21.558); brak `Timeout of broadcast` i ANR.
> - **Testy i artefakt:** **99/99 testów** (+8: `DashboardMemoryCacheTest` 3, `WidgetGaugeRendererTest` 5),
>   `assembleDebug` i `assembleRelease` zielone; `dist/mikrus-manager-0.1.0.apk` (2 963 471 B,
>   SHA256 `A88535E1D21C8754…`).
> - **Zapisane w:** kod `data/` i `widget/` oraz [`docs/API-NOTES.md`](API-NOTES.md) i
>   [`docs/DESIGN-TOKENS.md`](DESIGN-TOKENS.md).

> **Spójność dokumentacji — decyzje A1–A8 (2026-10-17):**
> Przegląd `docs/` pod kątem rozjazdów z kodem. Ustalenia i decyzje (autora aplikacji):
> - **A1 `/exec` poza zakresem.** Aplikacja **nie wykonuje** `/exec` i nie ma go w kliencie API (usunięte
>   `MikrusApi.exec()`); CPU = `load average` z `/stats`. Wykreślone z wymagań (FR-6 → „poza zakresem”),
>   Etapu 3 i dokumentacji API (komendy na serwerze tylko informacyjnie).
> - **A2 nazwa „MIKR.US Manager”.** Ujednolicona w `REQUIREMENTS.md`, tym pliku, `strings.xml` i kodzie.
> - **A3 program poleceń: polecający +2 mies., polecony +1 mies.** W UI (PL i EN) komunikujemy to ogólnie —
>   „zyskujemy oboje, Ty dostajesz +1 miesiąc” (bez „ja +2”: pokazywanie, że autor zyskuje więcej, zniechęca).
>   Reguła tonu zapisana w [`docs/PLAY-REQUEST.md`](PLAY-REQUEST.md); wcześniej teksty UI mówiły „oboje +1 miesiąc”.
> - **A4 widget: interwały 15 / 30 min** (krótsze niedostępne) — poprawione w `PLAY-REQUEST`
>   (harmonogram = `AlarmManager`, nie `PeriodicWorkRequest`) i wymaganiach (FR-10).
> - **A5 powiadomienia progowe = przyszłość** (dziś tylko amfetamina + recykling) — tak oznaczone w FR-12 i Etapie 2.
> - **A6 martwe funkcje usunięte z wymagań i kodu**: „ulubiony/domyślny” (`isFavorite` — nieużywane) oraz `/logs/ID`
>   (`MikrusApi.logById()`). Lista `/logs` (10 wpisów z `output`) wystarcza.
> - **A7 domeny: tylko odczyt** (bez nadawania). *Przyszłość:* domena w grupie „Domeny” ma wyglądać jak wyraźny
>   link do strony (klik otwiera `https://<domena>`).
> - **A8 start = otwarte zadanie wydajnościowe**: budżet ~1,5 s, zmierzony zimny start ~2,6 s (sekcja niefunkcjonalna).
> - **Pozostałe korekty (B):** „throttling ≥2,5 s” → limiter per klucz (3/10 s w tle); amfetamina „z logów” → `/info`
>   (`PLAY-REQUEST`); cache `/domain` 60 s → 300 s; duplikat sekcji `/cloud` w `API-RESPONSES`; licznik testów
>   w `DEV-ENVIRONMENT`/`ADR-0001` (3 → 99); źródło CPU z `/exec` → `load average` (`API-NOTES`).
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 947 115 B, SHA256 `DE71A0C6EEF09E2C…`);
>   **99/99 testów**, `assembleDebug` i `assembleRelease` zielone.

> **Naprawa crashu ekranu Recykling (2026-10-21, zgłoszenie z telefonu):**
> Objaw: przy **niepustej** liście serwerów wejście w „Recykling" zamykało aplikację; przy pustej liście ekran działał.
> - **Przyczyna:** `recycling_days` miało format `%1$d dni`, a `RecyclingServer.daysLeft` jest **Stringiem**
>   (tak przychodzi z `recykling.txt`). `stringResource(R.string.recycling_days, it)` → `String.format("%d", "153")`
>   → `java.util.IllegalFormatConversionException: d != java.lang.String`. Gdy lista jest pusta, `RecyclingItem`
>   w ogóle się nie komponuje — dlatego menu działało.
> - **Dowód:** `adb logcat -b crash` po wejściu na ekran (źródło miało wtedy
>   `adrian141;2.1;1024M/10G;dni=153;status=wolny`): `IllegalFormatConversionException: d != java.lang.String`
>   → `StringResources_androidKt.stringResource` → `StartScreenKt.RecyclingItem$lambda$0(StartScreen.kt:169)`.
> - **Poprawka:** `recycling_days` = `%1$s dni` / `%1$s days` (PL i EN). Format `%s` przyjmie też liczbę,
>   więc zasób jest odporny na oba typy.
> - **Test-regresja:** `RecyclingStringsTest` pilnuje, że `recycling_days` nie używa `%d`. Kontrpróba:
>   po chwilowym przywróceniu `%1$d` test **czerwienieje**, z poprawką jest zielony.
> - **Weryfikacja:** emulator `Mikrus_API36`, ta sama niepusta lista → ekran pokazuje
>   `adrian141 · 2.1 · 1024 MB / 10 GB · 153 dni · 🔓 Wolny`, brak `FATAL EXCEPTION`, proces żyje.
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 947 115 B, SHA256 `F9F19F1C4A855063…`); **100/100 testów**.

> **Nazwa, deweloper i struktura pakietu (2026-10-22, na wniosek autora aplikacji):**
> - **Nazwa:** „MIKR.US Manager" — potwierdzona; kod i `strings.xml` już ją miały, dokumentacja ujednolicona w A2.
> - **Deweloper:** Krzysztof Kucharski, **kkucharski.dev@gmail.com**.
>   - „O aplikacji": nowe wiersze **Deweloper** i klikalny e-mail (`mailto:`), PL i EN.
>   - `AppLinks.DEVELOPER_NAME` / `DEVELOPER_EMAIL` jako jedno źródło; e-mail dopisany do podpisu `docs/PLAY-REQUEST.md`.
> - **Package (reverse-DNS):** `pl.mikrusmonitor.app` → **`dev.kkucharski.mikrusmanager`** — zarówno `namespace`,
>   jak i `applicationId`. Przeniesione `app/src/{main,test}/java/dev/kkucharski/mikrusmanager`, zaktualizowane
>   importy, `proguard-rules.pro`, `AndroidManifest.xml`, `mikrus_widget_info.xml` (`android:configure`)
>   oraz `docs/DEV-ENVIRONMENT.md` (`run-as`/`am start`). Motyw `Theme.MikrusMonitor` → `Theme.MikrusManager`,
>   `rootProject.name` → `MikrusManager`. W źródłach i docs nie ma już `pl.mikrusmonitor`.
>   - **Skutek:** nowy `applicationId` oznacza **nową aplikację** — dane starej instalacji (profile, klucze, widgety)
>     nie migrują. Na emulatorze: `adb uninstall pl.mikrusmonitor.app`, instalacja nowej wersji, profile odtworzone
>     z `secrets/mikrus.local.json` przez debugowy seed (klucze nie były wypisywane; pliki tymczasowe usunięte).
> - **Weryfikacja:** `aapt2 dump badging` → `package: name='dev.kkucharski.mikrusmanager'`,
>   `application-label:'MIKR.US Manager'`, `launchable-activity: …dev.kkucharski.mikrusmanager.MainActivity`;
>   `clean` + `assembleDebug` + `assembleRelease` + **100/100 testów**.
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 964 451 B, SHA256 `76F8B175D528E962…`).

> **Amfetamina: 200 = start, wspólny stan i natychmiastowy RAM (2026-10-22, uwagi z testów):**
> - **Problem 1:** po aktywacji z widgetu aplikacja na liście serwerów nie pokazywała pioruna —
>   widget zapisywał tylko własny znacznik „w toku” (`WidgetStore`), a lista czytała `ServerDetailsStore`.
> - **Problem 2:** widget pokazywał piorun, ale RAM (MB) zmieniał się dopiero po kilku minutach —
>   `/stats` oddaje nowy total dopiero po zaaplikowaniu przez panel.
> - **Rozwiązanie:** `AmfetaminaStore` jest wspólnym, trwałym stanem per serwer (`optStart_*`/`optCd_*`
>   + `StateFlow changes`). Po HTTP 200: natychmiast ACTIVE, projekcja RAM `base + 512 MB`, powiadomienia
>   i aktualizacja **wszystkich** widgetów tego serwera bez sieci. Lista serwerów nasłuchuje `changes`
>   i pokazuje piorun od razu (dodany `content-desc` dla dostępności). Po **4 min** osobna praca
>   `widget_reconcile_once` pobiera `/info` i koryguje, jeśli panel nie przyjął (200 ≠ gwarancja).
>   `WidgetRefreshWork.runOnce` używa `REPLACE`, więc korekta ma **własną nazwę** pracy.
> - **Testy:** `AmfetaminaOptimisticTest` (4) + `WidgetRamProjectionTest` (4) — okno potwierdzenia,
>   30 min, PRO 4 h, brak dublowania +512 MB, projekcja tylko przy ACTIVE. **108/108.**
> - **Weryfikacja:** emulator — wstrzyknięty świeży stan optymistyczny dla `srv1` → lista pokazuje
>   piorun (`content-desc="Active"`); stan testowy usunięty (bez realnej aktywacji konta).
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 964 767 B, SHA256 `B777C02E189DC313…`).

> **Amfetamina: API przeszło na UTC + test end-to-end (2026-10-22):**
> - **Test na żywo (`srv2`, aktywacja z widgetu):** `POST /amfetamina` → `200`, `task_id=2294`;
>   widget natychmiast `29/4096 MB` → **`29/4608 MB`** i `Ready` → **`30 min`**; lista serwerów pokazała
>   piorun (`content-desc="Active"`); dashboard pokazał ACTIVE + `standard 4096 MB + 512 MB (amfetamina)`.
> - **Wykryty błąd strefy:** dashboard pokazywał cooldown **238 min** i RAM 4096 mimo aktywacji.
>   `/info` zwracało `active=TAK`, `until=08:17`, `available_at=13:46`; parser traktował je jako
>   `Europe/Warsaw` (pomiar z 2026-10-16), a **API od 2026-10-22 podaje UTC**. `until` wypadało 2 h
>   w przeszłości → `at(now)` gasiło `isActive`, a cooldown był o 2 h za krótki.
> - **Dowód UTC:** `srv1` log `06:55:26` UTC + 6 h = `available_at 12:55`; aktywacja `srv2`
>   `07:46` UTC → `until 08:17` (+30 min), `available_at 13:46` (+6 h). Tylko UTC się zgadza.
> - **Poprawka:** `AmfetaminaCalculator` parsuje **oba warianty** (UTC i Warszawa) i wybiera spójny
>   z `now` (`until` w ~30 min, `available_at` w ~6 h/4 h PRO); przy remisie UTC. `parsePanelEpochMs`
>   = UTC. Po poprawce dashboard w cooldownie pokazuje **316–318 min** (nie 238).
> - **Testy:** +2 (`biezace API ... UTC`, `starsze API ... lokalny`), łącznie **110/110**.
> - **Dodatkowo:** Ustawienia → karta **„Widget na pulpicie” → „Dodaj widget do pulpitu”**
>   (`requestPinAppWidget`) — po zmianie package widgety przepadły, a to najprostsza droga ich dodania.
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 967 067 B, SHA256 `C4DD6F419ADCF7A0…`).

> **Wspólna baza `/info` + `/stats` — `ServerDataStore` (2026-10-22, na wniosek autora aplikacji):**
> - **Cel:** jedna trwała baza zamiast trzech niezależnych migawek. Widget, lista i dashboard czytają
>   **najpierw** z `mikrus_server_data` (SharedPreferences, odczyt synchroniczny), a do API idą po 60 s.
> - **Co zapisujemy:** surowe DTO `/info` + `/stats` + `infoAt`/`statsAt` (bez `/db` i bez logów).
>   `ServerDataStore.changes` (StateFlow) odświeża listę bez sieci.
> - **Single-flight:** `Mutex` per `info|srv` / `stats|srv` w `ServerRepositoryImpl` — widget i dashboard
>   nie pobiorą tego samego równolegle.
> - **Mutacje:** `/amfetamina`/`/restart` → `invalidate(srv)` (obok unieważnienia `ApiCache`).
> - **Lista:** `ServersViewModel` czyta bazę w `init` i nasłuchuje `changes` — widać dane z widgetu bez
>   pull-to-refresh. Usunięty `ServerDetailsStore` (jedna baza).
> - **Etykiety:** „Updated”/`updatedAt` = najstarszy `infoAt`/`statsAt` (dane mogą mieć do 60 s),
>   a nie moment odrysowania.
> - **Weryfikacja:** wejście na dashboard (`/stats`+`/info`+`/logs`), powrót <60 s → **zero nowych
>   zapytań** `/info`/`/stats`; lista od razu pokazuje dane; „Updated: 09:48:27” to czas danych.
>   **113/113 testów.**
> - **Artefakt:** `dist/mikrus-manager-0.1.0.apk` (2 967 067 B, SHA256 `CBBCB4A680B06238…`).

> **Wersjonowanie i wydanie 0.9.0 (2026-10-22):**
> - **Schemat:** SemVer. `versionName` w `appVersionName` (`app/build.gradle.kts`), `versionCode`
>   liczony jako `MAJOR*10000 + MINOR*100 + PATCH` (`0.9.0` → `900`). Opis: `docs/VERSIONING.md`.
> - **W UI:** „O aplikacji” pokazuje `BuildConfig.VERSION_NAME` i `VERSION_CODE` (PL/EN).
> - **Changelog:** `CHANGELOG.md` (Keep a Changelog) — wpis 0.9.0.
> - **Dystrybucja:** `dist/mikrus-manager-0.9.0.apk` + `dist/mapping-0.9.0.txt`; SHA256 w `dist/README.md`.
> - **0.9.0 = release candidate**; `1.0.0` przy publikacji w Play (po polityce prywatności i testach).
> - **Artefakt:** `dist/mikrus-manager-0.9.0.apk` (2 967 535 B, SHA256 `B0DED8549A1932A4…`).

> **P1 z przeglądu + polityka/Play (2026-10-22, wersja 0.10.0):**
> - **Polityka prywatności:** ekran w aplikacji (PL/EN, `res/raw/privacy_*.txt`), dokumenty
>   `docs/PRIVACY.md`, `docs/PRIVACY.en.md`, `docs/PLAY-DATA-SAFETY.md` i `docs/PLAY-STORE.md`
>   (opis sklepu PL/EN). Publiczny URL polityki — **TODO przed publikacją** (hostować `docs/PRIVACY.md`).
> - **Use case’y:** `LoadInfo`, `LoadStats`, `LoadLogs`, `ActivateAmfetamina`, `RestartServer`,
>   `LoadDatabases`; `AmfetaminaStateStore` jako interfejs domenowy dla `AmfetaminaStore`.
> - **Dashboard:** 1199 → **667** linii; wydzielone `DashboardCards` (433), `DashboardDialogs` (307),
>   `DashboardFormatters` (31). Zachowana faza 1a/1b (info przed stats).
> - **`errorMessage`** przeniesione z `domain.model.ApiResult` do `ui.ApiErrorMessage` — domena bez Androida.
> - **Wspólne TTL** w `CacheTtl` (API, wspólna baza, pamięć dashboardu, ręczne odświeżanie, okno amfetaminy).
> - **`NetworkFactory`**: klienci HTTP w LRU (max 16), `connectionPool.evictAll` przy eviction.
> - **Testy:** 113/113; `assembleDebug`/`assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.10.0.apk` (2 971 935 B, SHA256 `6B8C4E1B142AC967…`).

> **Poprawki 0.10.1 — dashboard po widgetcie + Frog (2026-10-23, zgłoszenie autora):**
> - **Dashboard nie aktualizował RAM po aktywacji z widgetu.** `DashboardMemoryCache` (60 s) przy ponownym
>   wejściu pokazywał stary stan i **nie odświeżał**. Teraz dashboard nasłuchuje `AmfetaminaStore.changes`,
>   nadkłada bieżący stan (optymistyczny ACTIVE), czyści cache i dociąga świeże `/stats`.
>   Zweryfikowane: widget `29/4608 MB` / `30 min` → dashboard `29/4608 MB` + bonus `+512 MB`.
> - **Frog tracił dane po usunięciu `ServerDetailsStore`.** `ServerDataStore` zapisuje teraz także
>   podsumowanie `/serwery` (`summary`), więc Frog i serwery bez klucza są widoczne po restarcie.
>   Zweryfikowane: `f1001` (256 MB / 10 GB) po `force-stop` bez odświeżania.
> - **Testy:** 113/113; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.10.1.apk` (2 971 935 B, SHA256 `9931A250E58F06B7…`).

> **Lokalny licznik amfetaminy (2026-10-23, wersja 0.11.0):**
> - **Widget nie czeka już na `/info`:** migawka przechowuje absolutne `amfetaminaActiveUntilMs` /
>   `amfetaminaAvailableAtMs` oraz długość cooldownu; osobny alarm `ACTION_TICK` co minutę (lub na koniec
>   fazy) przerysowuje pierścień i podpis **bez sieci**. Przejście ACTIVE → COOLDOWN → READY jest lokalne.
> - **Compose pomijał treść**, bo zmieniał się tylko czas, a nie migawka — `tick` jest teraz parametrem
>   `WidgetContent` i wejściem do `amfetaminaDisplay(now)`.
> - **Cooldown po ACTIVE:** pełna długość (`21600 s` / PRO `14400 s`), nie 30 min; gdy API nie poda
>   `available_at` w trakcie aktywności, koniec liczymy z `activeUntil` + długości cooldownu.
> - **Aktywacja po cooldownie** działa od razu (przycisk patrzy na stan lokalny, nie na zapisany z `/info`).
> - **Weryfikacja:** widget `326 → 324 → 322 min` i `311 → 310 min` bez `POST`; dashboard `309 → 308 min`.
> - **Testy:** 119/119; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.0.apk` (2 971 935 B, SHA256 `EBB6160ED595E2C3…`).

> **Porządki w Ustawieniach + polityka 1.1 (2026-10-23, wersja 0.11.1):**
> - **Usunięto kartę „Widget na pulpicie”** z Ustawień — dodawanie widgetu należy do pulpitu
>   (długie przytrzymanie → Widgety); konfigurator i funkcje widgetu bez zmian.
> - **Polityka prywatności 1.1:** dzieci i młodzież (brak treści niedozwolonych, brak przeciwwskazań
>   wiekowych po stronie treści, brak świadomego zbierania danych niepełnoletnich, zalecenie zgody opiekuna
>   przy płatnościach), obecny brak reklam + zasady future-proof, doprecyzowany link polecający.
> - **Dokumenty:** `PRIVACY.md` / `PRIVACY.en.md` / `privacy_*.txt`, `PLAY-DATA-SAFETY.md`, `PLAY-STORE.md`.
> - **Testy:** 119/119; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.1.apk` (2 970 435 B, SHA256 `E3FBC8121B758666…`).

> **Drag & drop sekcji pulpitu (2026-10-23, wersja 0.11.2):**
> - **Ukryte sekcje psuły mapowanie indeksów:** gest używał indeksu widocznej listy, a `move()`
>   indeksu pełnej listy (`order` zawiera też ukryte). Przenoszona była zła karta, często ukryta,
>   a „Zasoby” zostawały na górze. Teraz `moveByKey()` operuje na kluczach sekcji.
> - **Seria przeskoków:** przeciągana karta jest śledzona po kluczu (nie po indeksie), a zamiana
>   jest ograniczona do jednej na klatkę — layout zdąży przeliczyć offsety.
> - **Histereza kierunku:** w ruchu w górę można zamieniać tylko z celami wyżej (i odwrotnie),
>   więc karta nie wraca od razu, gdy palec wciąż jest nad starym sąsiadem.
> - **Test regresyjny:** `DashboardConfigOrderTest` (ukryta sekcja w środku kolejności + histereza).
> - **Weryfikacja:** srv1, ukryty `cloud`: `logs` przed `resources` → **jedna** zamiana i zapis
>   `[logs, resources, cloud, ports, domains]` (bez odbijania); powrót `resources` na górę działa.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.2.apk` (2 970 435 B, SHA256 `0D07D132EF56A53D…`).

> **Okno szczegółów serwera (2026-10-23, wersja 0.11.3):**
> - **Nowy układ:** nagłówek z nazwą serwera, PRO/żabką i statusem amfetaminy; sekcje **Plan**,
>   **Abonament**, **Aktywność**, **Amfetamina** z nagłówkami w kolorze marki i subtelnymi liniami.
> - **Czytelność:** RAM i dysk w osobnych wierszach, wartości wyrównane do prawej/zawijane, data
>   ostatniej aktualizacji na dole; długie etykiety nie wypychają wartości.
> - **Teksty:** nowe PL/EN dla sekcji, „Dysk” i „Status”.
> - **Weryfikacja:** okno otwarte z karty „Serwer” na emulatorze — wszystkie sekcje mieszczą się,
>   daty wyrównane, brak nachodzenia tekstu.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.3.apk` (2 988 947 B, SHA256 `DCDE9C39FE364586…`).

> **Dopracowanie szczegółów serwera (2026-10-23, wersja 0.11.4):**
> - **Status amfetaminy usunięty spod nazwy serwera** — zostaje wyłącznie w sekcji **Amfetamina**
>   na dole (Status + daty).
> - **Pełne etykiety:** `Status`, `Active until`, `Last activation`, `Next activation`
>   (PL: Status, Aktywna do, Ostatnia aktywacja, Następna aktywacja) — bez prefiksu „Amfetamina —”.
> - **Weryfikacja:** emulator, `srv1`: nagłówek bez statusu; na dole `Status: Cooldown`,
>   `Last activation` i `Next activation` z datami.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.4.apk` (2 972 475 B, SHA256 `F9C2B07A679B0857…`).

> **Okno danych do baz (2026-10-23, wersja 0.11.5):**
> - **Karty baz:** typ + host, poniżej Login, Hasło, Baza; poświadczenia w monospace, wartości
>   wyrównane do prawej, hasło w kolorze zielonym, długie ciągi zawijane.
> - **Auto-zamknięcie** jako wyróżniona ramka na dole; pusty stan na osobnej karcie.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.5.apk` (2 988 827 B, SHA256 `43F3C7B94C16AF4F…`).

> **Nazwa serwera w powiadomieniach (2026-10-23, wersja 0.11.6):**
> - **Amfetamina per serwer:** tytuł np. `Amfetamina znów dostępna — srv1`, treść `Serwer srv1: …`;
>   nazwa jedzie w `inputData` (`KEY_SRV`) do `AmfetaminaWorker`.
> - **Wiele serwerów:** osobne nazwy prac (`amfetamina_*_<srv>`) i ID powiadomień; stare globalne prace
>   są anulowane. Nowy kanał **Amfetamina** (recykling zostaje osobno).
> - **Szczegóły serwera:** `Storage do` → **`Dysk /storage do`** (EN `Disk /storage until`).
> - **Weryfikacja:** WorkManager DB — `amfetamina_available_srv1` z `srv=srv1`; kanał `amfetamina`.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.6.apk` (2 990 351 B, SHA256 `9B63348F08A99A03…`).

> **Miniaturka widgetu + status (2026-10-23, wersja 0.11.7):**
> - **Podgląd widgetu w pickerze:** `android:previewImage="@drawable/widget_preview"`; PNG w
>   `drawable-nodpi` to zrzut rzeczywistego widgetu z zaokrąglonymi narożnikami.
> - **Status infrastruktury:** aplikacja **nie odpytuje** `status.mikr.us`; ma tylko nieużywany
>   `AppLinks.STATUS` i wzmiankę w polityce. Publiczny status oferuje JSON
>   `https://status.mikr.us/api/list[?srv=...]` (0=ok, 1=alert, 2=critical, 4=maintenance) — do
>   ewentualnego przyszłego użycia.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.7.apk` (3 036 567 B, SHA256 `4FA77F31C2528477…`).

> **Anonimizacja zrzutów (2026-10-23, wersja 0.11.8):**
> - **Widget i sklep:** w `widget_preview.png` oraz `screenshots/app/*` nazwy serwerów zastąpione
>   `mikr.us` / `frog`; OCR nie znajduje już `srv1`, `srv2`, `f1001`, `wanda233`.
> - **Dokumenty:** `screenshots/app/README.md`, `docs/PLAY-STORE.md`.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.8.apk` (3 039 891 B, SHA256 `DE3CE8E84CF8AB5D…`).

> **Wycofanie anonimizacji zrzutów (2026-10-23, wersja 0.11.9):**
> - Przywrócono `widget_preview.png` i `screenshots/app/*` do stanu z **0.11.7** oraz opisy
>   w `screenshots/app/README.md` / `docs/PLAY-STORE.md`.
> - **Testy:** 124/124; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.11.9.apk` (3 036 567 B, SHA256 `3F9DDD6C88D3298B…`).

> **Monitor statusu VPS (2026-10-23, wersja 0.12.0):**
> - **Wykrywanie hosta:** `http://<srv>.mikrus.xyz/` → `Location` (`srv2 → srv43`,
>   `srv1 → srv25`), walidacja z `/api/list`; tylko VPS, Frog pomijany. Mapowanie zapisane lokalnie.
> - **Wspólny cache:** `StatusStore` (mapa VPS→host + ostatni `/api/list`), czytany przez listę, widget
>   i powiadomienia. Worker 15/30 min (`NetworkType.CONNECTED`).
> - **Powiadomienia:** problem i powrót do normy, z nazwą VPS, hostem i typem; kanał „Status infrastruktury”.
> - **UI:** pigułka statusu na liście (`● OK · srv43`), kropka/etykieta na widgecie, ustawienia
>   monitorowania/powiadomień/interwału.
> - **Bezpieczeństwo:** cleartext HTTP tylko dla `*.mikrus.xyz` (wykrywanie hosta).
> - **Weryfikacja:** po restarcie emulatora auto-wykrycie dało `srv2 → srv43`,
>   `srv1 → srv25`; lista `● OK · srv43/srv25`, widget `● OK`; powiadomienia problem/recovery
>   sprawdzone kontrolowaną zmianą cache (`Problem: srv38`, `Recovered: srv43`).
> - **Testy:** 127/127; `assembleDebug` i `assembleRelease` zielone.
> - **Artefakt:** `dist/mikrus-manager-0.12.0.apk` (3 045 607 B, SHA256 `571BD7E190DD1999…`).

> **Status po prawej na liście (2026-10-23, wersja 0.12.1):**
> - Pigułka statusu (`● OK · srv43`) wyrównana do prawej krawędzi wiersza; reszta układu bez zmian.
> - **Testy:** 127/127; buildy zielone.
> - **Artefakt:** `dist/mikrus-manager-0.12.1.apk` (3 045 607 B, SHA256 `89FD8CFEA87F872D…`).

> **Ustawienia / podpowiedzi / widget (2026-10-23, wersja 0.12.2):**
> - **„Jak korzystać”** po wyłączeniu obu podpowiedzi pokazuje tylko stan + jedną akcję przywrócenia;
>   po przywróceniu — dwa kompaktowe przyciski podglądu.
> - **Animacje:** makieta używa `server_id` zamiast `srv1`.
> - **Żółty trójkąt na widgecie:** `WidgetNotice` przy starych danych (`API_ERROR`/`NO_KEY`),
>   nie jest to błąd statusu hosta; opis w `CHANGELOG`.
> - **Testy:** 127/127; buildy zielone.
> - **Artefakt:** `dist/mikrus-manager-0.12.2.apk` (3 046 299 B, SHA256 `9CF465A16275C258…`).

> **Przegląd pamięci/wydajności (2026-10-23, wersja 0.12.3):**
> - **Cache:** twardy limit 256 wpisów (`ApiCache`), klucze bez surowego API key (SHA-256).
> - **HTTP:** wykrywanie hosta `.mikrus.xyz` na `Dispatchers.IO`; LRU klientów po skrócie klucza.
> - **Bezpieczeństwo:** `USE_BIOMETRIC` w manifeście, runtime check powiadomień.
> - **Lint:** usunięte fałszywe alarmy pamięciowe; pozostałe pozycje to styl/zależności/ikony.
> - **Testy:** 127/127; buildy zielone.
> - **Artefakt:** `dist/mikrus-manager-0.12.3.apk` (3 046 331 B, SHA256 `8C4D3E87A78A2E8E…`).

> **Treść powiadomień statusu (2026-10-27, wersja 0.12.4):**
> - **Stan i kolory:** `0` w normie (zielony), `4` okno serwisowe (niebieski), `1` podwyższone
>   obciążenie (żółty), `2` problemy odczuwalne dla użytkowników (czerwony), brak danych (szary).
>   Kolory wyłącznie na liście serwerów i w widgecie; powiadomienia bez akcentu kolorystycznego.
> - **Powiadomienie:** tytuł `Stan: host`; zwinięta treść z nazwą (1 VPS), dwiema nazwami (2 VPS)
>   lub liczbą (`3 serwery`, `5 serwerów`); rozwinięcie z opisem, wskazówką i godziną odczytu.
> - **Limit i kolejność:** maks. **3** nazwy w kolejności menu serwerów, reszta jako `+N więcej`;
>   jedno powiadomienie na host, niezależnie od liczby VPS.
> - **Warianty:** `Pogorszenie`, `Poprawa`, `Po serwisie`; powrót do normy = `W normie`.
> - **UI:** serwis zmienia kolor z fioletu na niebieski (`#3B82F6`); etykiety `W normie`,
>   `Obciążenie`, `Problemy`, `Serwis`, `Brak danych`.
> - **Dashboard z cache:** przy zimnym starcie `/info` + `/stats` z `ServerDataStore` (≤24 h) są
>   widoczne od razu. Etykieta `Aktualizacja: …` dla świeżych, `Z lokalnego cache: …` po 60 s
>   (z `wczoraj` dla poprzedniego dnia); dane >24 h ignorowane. Błąd odświeżania → `⚠`.
> - **Przycisk ↻ na kartach:** zastąpił znaczek „60 s” i odświeża tylko swoją grupę
>   (`/info`, `/stats`, `/porty`, `/domain`, `/cloud`, `/logs`); jedno odświeżenie po wejściu,
>   kolejne wg trybu A/M.
> - **Lint:** naprawione 11 błędów Compose (`LocalContextConfigurationRead` / `LocalContextGetResourceValueCall`)
>   w `PrivacyScreen`, `AuthGate` i `DashboardScreen`; pozostały tylko ostrzeżenia stylistyczne.
> - **Testy:** **137/137** (127 + 5 `StatusNotificationPlanTest` + 5 `DashboardCachePolicyTest`);
>   `assembleDebug` i `lintDebug` zielone (0 błędów, 63 ostrzeżenia).
> - **Artefakt:** brak — release APK nie był przebudowywany w tym kroku.

> **Bez banera po aktywacji amfetaminy (2026-10-30, wersja 1.0.3):**
> - Usunięty komunikat „Amfetamina aktywna — +512 MB RAM.” — efekt widać na przycisku
>   (zielony pierścień z licznikiem) i w RAM („standard … + 512 MB”).
> - Komunikat restartu korzysta z zasobu `dash_restart_queued` (PL/EN) zamiast tekstu w kodzie.
> - **Testy:** **230/230**; `assembleRelease`, `bundleRelease` i `lintDebug` zielone.
> - **Artefakt:** `dist/mikrus-manager-1.0.3.apk` (4 101 259 B,
>   SHA256 `A789468F6EE5AC8DE620D3A2D906072F8BDC995382A13C05C0723E2C0EB869DC`);
>   AAB: `dist/mikrus-manager-1.0.3.aab` (7 777 403 B,
>   SHA256 `34AB2C3F7595538BB46DFBF861B989DBBC99303F2D8832803598A328E0CA445E`).

> **Widget → dashboard: właściwy serwer (2026-10-30, wersja 1.0.2):**
> - Intent widgetu ma unikalny `data` URI per serwer — `PendingIntent.filterEquals` ignoruje extras,
>   więc wcześniej kolejny widget nadpisywał intent poprzedniego i klik otwierał dashboard ostatniego VPS.
> - `MainActivity` w trybie `singleTop` + `onNewIntent`; każdy klik (także ten sam widget) ustawia
>   profil jako aktywny i nawiguje na dashboard z dowolnego ekranu.
> - **Testy:** **230/230**; `assembleRelease`, `bundleRelease` i `lintDebug` zielone.
> - **Artefakt:** `dist/mikrus-manager-1.0.2.apk` (4 101 295 B,
>   SHA256 `32233B135A85DB27A16F93A019B1FF6ADF58664286E044752D14622ED8688C8B`);
>   AAB: `dist/mikrus-manager-1.0.2.aab` (7 777 084 B,
>   SHA256 `1AD0C2FD3A9E4EE2B2DA1BE7BCF27028DDFE3FC336FDC803F1D3841F63434854`).

> **Przygotowanie do publikacji w Google Play (2026-10-29, wersja 1.0.1):**
> - **Amfetamina:** API potrafi zwrócić HTTP 200 z ciałem `{"error": "..."}` (np. „amfetamina może być
>   uruchamiana co 6h”). Wcześniej wyglądało to na sukces (banner „+512 MB”), a panel nic nie robił.
>   Teraz `ApiResult.rejectErrorBody()` zamienia taką odpowiedź na błąd z komunikatem API; dotyczy też restartu.
>   Po 4 min bez potwierdzenia panelu pojawia się raz komunikat `err_amf_not_confirmed`.
> - **Weryfikacja na emulatorze:** przy błędzie z API snackbar pokazuje „amfetamina może być uruchamiana co 6h”,
>   a przy poprawnym HTTP 200 stan zmienia się na zielony pierścień 30 min i +512 MB RAM.
> - **Play:** wyłączony split językowy w AAB (widget tłumaczy się na język aplikacji), usunięte
>   `SCHEDULE_EXACT_ALARM` (alarmy niedokładne — bez deklaracji „alarms & reminders”), `notif_status_more`
>   jako `plurals`, usunięta redundantna etykieta `MainActivity`, „OK” z zasobu.
> - **Polityka prywatności 1.4** (29.10.2026): brak zewnętrznych SDK reklamowych/społecznościowych,
>   alarmy niedokładne, wersja aplikacji 1.0.x; gotowa strona `docs/privacy.html` do hostingu.
> - **Materiały sklepu:** `dist/store/` — ikona 512, feature graphic 1024×500, 7 zrzutów 1080×1920.
> - **Testy:** **230/230**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
>   (0 błędów, 43 ostrzeżenia).
> - **Artefakt:** `dist/mikrus-manager-1.0.1.apk` (4 101 283 B,
>   SHA256 `A03B200A3DF2500DA0F60728500AF834215D6FAB17F46D1D9B8A9C3A8199859A`);
>   AAB: `dist/mikrus-manager-1.0.1.aab` (7 775 185 B,
>   SHA256 `3077B74DCC85659A963CDC5C491647CFF09F2F5A024CAD3F4A6613A9137998D9`).

> **Wersja 1.0.0 — kamień milowy (2026-10-29):** pierwsza wersja oznaczona jako gotowa do publikacji
> (wersjonowanie 1.0.0 / `versionCode 10000`). Zawiera pełny audyt tłumaczeń PL/EN, politykę
> prywatności 1.4 i porządki w manifeście. Szczegóły: `CHANGELOG.md` → 1.0.0 i 1.0.1.

> **Kółko odświeżania jak kółko amfetaminy (2026-10-29, wersja 0.12.31):**
> - Przycisk odświeżania dostał tę samą obwiednię co amfetamina: wypełnione kółko
>   (`ringColor` @ 16%) z 1 dp obwódki, a pierścień postępu rysowany w środku.
> - Automatyczny: pomarańczowe kółko + pomarańczowy łuk + licznik sekund w tym samym kolorze.
> - Ręczny: szare kółko + szary łuk + pauza, bez licznika.
> - W 0.12.30 zmienił się tylko rysunek pierścienia (2,5 dp, wspólny `ProgressRing`), więc przycisk
>   nadal nie miał wypełnienia i wyglądał inaczej niż reszta nagłówka.
> - **Testy:** **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.31.apk` (4 100 543 B,
>   SHA256 `FFAD8F9F86717F3C9DA001D582E34F9A677AE568716CF98551DD208E075242BE`);
>   AAB: `dist/mikrus-manager-0.12.31.aab` (7 775 643 B,
>   SHA256 `5FE4F37C0AF51D4EE7FC2DA18B12E4FCCA97A84A60858D699312D9924ECC73AB`).

> **Wspólny pierścień odświeżania i amfetaminy (2026-10-29, wersja 0.12.30):**
> - Styl pierścienia wyciągnięty do `ProgressRing`: tor `MikrusBorder`, łuk 2,5 dp z zaokrągloną
>   końcówką, start od godziny 12 — identyczny w kółku odświeżania i amfetaminy.
> - Automatyczne odświeżanie: pomarańczowy łuk + licznik sekund (bez zmian).
> - Ręczne: szary łuk postępu, **bez licznika** — w środku nadal pauza.
> - Zmieniony wyłącznie pierścień (wcześniej 3 dp i osobny kod rysowania).
> - **Testy:** **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.30.apk` (4 100 543 B,
>   SHA256 `4709BB11ED045EC220425430255B39FD05383B605C213574BDAA6DD2BA17C6DC`);
>   AAB: `dist/mikrus-manager-0.12.30.aab` (7 775 428 B,
>   SHA256 `0E2A9BB8300FE6B72F7C3FB7BE2221E732FDDA74A0E6B5521C994DCBB094E737`).

> **Amfetamina: piorun, licznik i pierścień (2026-10-29, wersja 0.12.29):**
> - Gotowa amfetamina = sam piorun (jak wcześniej), bez pierścienia.
> - Aktywna = licznik minut do wygaśnięcia + pierścień zużycia czasu (ten sam wzór co przy
>   przycisku odświeżania), bez klepsydry. Cooldown = licznik minut + pierścień cooldownu.
> - Kolory jak na widżecie: gotowa `MikrusOrangeBright`, aktywna `MikrusGreen`,
>   cooldown `MikrusMuted`, aktywacja w toku `MikrusWarning` (klepsydra).
> - Przycisk jest okrągły w każdym stanie; licznik to minuty (`148` + `min`).
> - **Testy:** **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.29.apk` (4 100 543 B,
>   SHA256 `9E9C44BDC117B5EA20556708A48B312194AA33DBAB21BAD8F97FDC3171855310`);
>   AAB: `dist/mikrus-manager-0.12.29.aab` (7 773 814 B,
>   SHA256 `0E182C186D82105F6A79305413383B76F8CED314584C64BD4EA79ED0ADC720D9`).

> **Okrągła amfetamina i stopka menu (2026-10-29, wersja 0.12.28):**
> - Przycisk amfetaminy ma kształt kółka jak restart/WebSSH/bazy — wcześniej emoji rozpychało go w owal.
>   Błyskawica i klepsydra są rysowane wektorowo; pozostały czas (`167 min`) jest pod ikoną, więc
>   kształt nie zmienia się w żadnym stanie.
> - Stopka menu: „Aplikacja nieoficjalna” i „niepowiązana z mikr.us” mają wyraźny odstęp
>   (usunięty ujemny offset `-6 dp`, interlinia 18 sp).
> - **Testy:** **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.28.apk` (4 100 123 B,
>   SHA256 `AFBD09E3049DC29579BA40E5BAAF791C05081519A4809014826A83BF887A6833`);
>   AAB: `dist/mikrus-manager-0.12.28.aab` (7 771 769 B,
>   SHA256 `30C30714389821E34111C0369BE2EAF10062B6B6D28C205004C588FF16387B4E`).

> **Czasy bez sekund i responsywny nagłówek (2026-10-29, wersja 0.12.27):**
> - Dashboard, szczegóły serwera i lista serwerów pokazują godziny oraz terminy abonamentu bez sekund
>   (`VPS opłacony do: 2029-01-06 21:33`, `Aktywny do: 2027-01-06 19:03`).
> - Górne akcje dashboardu (restart, WebSSH, bazy, licznik, amfetamina) są w jednym rzędzie,
>   bez nakładania: 48 dp normalnie, 44 dp poniżej 340 dp; etykieta amfetaminy skraca się poniżej 270 dp.
> - `ScreenHeader` ma jeden rząd akcji — usunięto wyśrodkowaną grupę, która nachodziła na menu i prawą krawędź.
> - **Testy:** **226/226**; `assembleDebug`, `assembleRelease`, `bundleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.27.apk` (4 100 123 B,
>   SHA256 `B863228C7CD4E2B79502C5915D3D9C5867FA652438407336E0743625C5D8410B`);
>   AAB: `dist/mikrus-manager-0.12.27.aab` (7 770 985 B,
>   SHA256 `FC1700A4B1D751DB3DDD2B4B83297E18CDB1880E89E59EC9404AC9ECE6FAF6D5`).

> **Trwały cache sekcji dashboardu (2026-10-29, wersja 0.12.26):**
> - `/porty`, `/domain` i `/cloud` mają trwały cache per serwer (24 h).
> - Po zimnym starcie karty pokazują ostatnie wartości od razu, a świeże dane dociągają leniwie.
> - Stare sekcje nie pozostają już po przełączeniu serwera.
> - **Testy:** **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.26.apk` (4 100 123 B,
>   SHA256 `9F8955E218D6962C72462466DAD0612A8020D8C86945BB6CA88D8262D1FDE5A5`);
>   AAB: `dist/mikrus-manager-0.12.26.aab` (7 766 321 B,
>   SHA256 `DAC7DC4F88B56E6BD5E4AF8C4A1D6C5AD557C9BB2B2B1C72DC1EC6415673E6BA`).

> **Kolejność zapytań dashboardu (2026-10-29, wersja 0.12.25):**
> - Rdzeń `/info` + `/stats` + `/logs` startuje przed sekcjami `/porty`, `/domain`, `/cloud`.
> - Sekcje leniwe czekają na `coreLoaded`; pokazują cache i dociągają świeże dane po rdzeniu.
> - **Zimny start dashboardu: ~0,96 s** zamiast 10,5–10,7 s (zysk ~90%).
> - **Testy:** **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.25.apk` (4 083 739 B,
>   SHA256 `4B32056389921557F556D7D6F7188FADC92162EECDB41A14AA5D1CF51F5DD727`);
>   AAB: `dist/mikrus-manager-0.12.25.aab` (7 761 317 B,
>   SHA256 `77E26FCE80764BA686A8B880FE95997ECFC866C1E8F7D852F356CB04F167E480`).

> **Stopka menu bez pigułki (2026-10-29, wersja 0.12.24):**
> - `mikr.us` i strzałka w stopce menu pozostają pomarańczowe i klikalne, ale bez tła
>   i obramowania pigułki.
> - **Testy:** **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.24.apk` (4 083 739 B,
>   SHA256 `EDE67004F3E8F7963C2D94E392442BD7697043114F9C5EA7D893AA4A18B5BDC3`);
>   AAB: `dist/mikrus-manager-0.12.24.aab` (7 760 082 B,
>   SHA256 `42406DC65A8F1DD7418A9484703001183FBAD48EAECA191F0EF733AB10082246`).

> **Karta wspierania i stopka menu (2026-10-29, wersja 0.12.23):**
> - Karta „Wspierasz tę aplikację” nad listą serwerów; przywrócone zielone serduszko.
> - Stopka menu: „aplikacja nieoficjalna niepowiązana z mikr.us” z małą literą.
> - **Testy:** **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.23.apk` (4 083 739 B,
>   SHA256 `0EC7A735DFFE7737759F5627C587D5DB82340FA2B177082A74F4BB4AA4EA3AC9`);
>   AAB: `dist/mikrus-manager-0.12.23.aab` (7 758 034 B,
>   SHA256 `5181DBDA0D6C8EEB7F4014E586E47BC09AAC4E42B47938BF611660DA8673122D`).

> **Spójny design system (2026-10-29, wersja 0.12.22):**
> - Inter 400/500/600/700/800 w APK; pełna typografia M3.
> - Poprawione role `secondaryContainer` i `surfaceContainer*`; menu, dialogi i snackbar w palecie marki.
> - Wspólne `PrimaryButton` (gradient, 12 dp) i `GhostButton`; 48 dp pola dotyku.
> - Ujednolicona paleta: `MikrusInfo`, `MikrusGold`, load 15 bez fioletu AI/n8n.
> - Tytuły Serwery/Dashboard, karta polecająca pod listą, podgląd widgetu `demo`.
> - **Testy:** **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
>   (0 błędów, 46 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.22.apk` (4 083 739 B,
>   SHA256 `4B8E39B8BBD731BEA07A172D068EF4645AEA5A52D1C4AB71E6D0FDBD02BC3FA4`);
>   AAB: `dist/mikrus-manager-0.12.22.aab` (7 758 065 B,
>   SHA256 `CC6613B4E4E283C3F7003A6905EBA334A0ECA5660A4F59BD38C37007CE2F2971`).

> **Widget po odświeżeniu dashboardu (2026-10-28, wersja 0.12.21):**
> - Dashboard przekazuje świeżą migawkę `/info` + `/stats` do widgetów tego samego serwera
>   **bez dodatkowych zapytań do API**; godzina i metryki nie czekają już na `onStop`.
> - Ustawienia recyklingu: etykieta „Przypomnij o starcie sprzedaży” bez „(północ)”.
> - **Testy:** **223/223**; `assembleDebug`, `assembleRelease` i `lintDebug` zielone
>   (0 błędów, 51 ostrzeżeń).
> - **Artefakt:** `dist/mikrus-manager-0.12.21.apk` (3 077 347 B,
>   SHA256 `ED3B2AEBF7591372950AEE4BF471108F62CED004AD3520B9B576996E5CD7D448`);
>   AAB: `dist/mikrus-manager-0.12.21.aab` (6 718 222 B,
>   SHA256 `B6E52AE14B9583FB24A8C229F0DF83ECFF4EC14882854C402A88BE1DA7C8AFC6`).

> **Testy, poprawki brzegowe i tłumaczenia (2026-10-28, wersja 0.12.20):**
> - Dodane 75 testów jednostkowych; razem **217/217** (m.in. harmonogram recyklingu, `/cloud`,
>   wykrywanie hosta, stany amfetaminy, formatki dashboardu, parity PL/EN).
> - Start recyklingu dokładnie o 23:50; amfetamina nie odblokowuje aktywacji przy braku końca
>   aktywności; PLAN nie wycieka ze starej konfiguracji; spójne rozmiary w powiadomieniach.
> - Polityka prywatności **1.3**: `.mikrus.cc` i przypisane domeny w przeglądarce; usunięte
>   nieaktualne MCP/upgrade/DPA.
> - Tłumaczenia PL/EN: liczby mnogie, „Obciążenie” w widżecie, „Zadanie” w logach;
>   `TranslationsParityTest` pilnuje kluczy i placeholderów.
> - **Testy:** **217/217**; `assembleDebug`, `assembleRelease` i `lintDebug`
>   (0 błędów, 50 ostrzeżeń) zielone.
> - **Artefakt:** `dist/mikrus-manager-0.12.20.apk` (3 077 371 B,
>   SHA256 `AF3EB0289C0BFCC071D865C92DE77E32049411A7089FDD0B4692D7949639791E`).

> **Porządki po zmianach (2026-10-28, wersja 0.12.19):**
> - Usunięte martwe pola interwałów z `AppSettings`, `SettingsStore` i repozytorium.
> - `StatusWork.schedule` ma stałe 15 min; usunięte nieużywane importy i zasoby.
> - Bez zmian funkcjonalnych; **testy 137/137**.

> **Treści powiadomień — recykling i amfetamina (2026-10-28, wersja 0.12.17):**
> - Recykling: `nazwa · model · ile dni` (np. `karol136 · 3.5 · 100 dni`) zamiast surowego wiersza.
> - Amfetamina wygasła: bez „(30 min minęło)”.
> - **Testy:** 137/137.

> **Recykling z powrotem w Ustawieniach (2026-10-28, wersja 0.12.16):**
> - Ustawienia monitorowania i przypomnień wróciły z ekranu Recyklingu do Ustawień.
> - Opis skrócony: „Sprawdzam listę «używanych» VPS-ów (po 5 zł) co godzinę.”
>   Bez informacji o 23:50 i starcie sprzedaży.
> - Harmonogram wewnętrznie bez zmian: co 1 h od 23:50.
> - **Testy:** 137/137.

> **Recykling na własnym ekranie (2026-10-28, wersja 0.12.15):**
> - Ustawienia monitorowania i przypomnień przeniesione z Ustawień na ekran Recyklingu.
> - Sprawdzanie stałe co 1 h, pierwsze o 23:50; wybór interwału usunięty.
> - Nowa nazwa WorkManagera `recycling_check_v2`, stary harmonogram anulowany.
> - **Testy:** 137/137.

> **Status serwerów — stałe 15 min i ukrywanie (2026-10-28, wersja 0.12.14):**
> - Ustawienia: tylko włącz/wyłącz monitoring + powiadomienia; brak wyboru 15/30.
> - Worker statusu co 15 min; po wyłączeniu kursor statusu znika z listy, dashboardu i widgetu.
> - **Testy:** 137/137.

> **Odstęp w stopce menu (2026-10-28, wersja 0.12.13):**
> - Odstęp w stopce zmniejszony przez `lineHeight = 16.sp` i usunięty spacer.
> - **Testy:** 137/137.

> **Stopka i szerokość menu (2026-10-28, wersja 0.12.12):**
> - Stopka menu `bodySmall` → `bodyMedium` (14 sp); tytuł półgruby.
> - Szuflada zwężona do **280 dp**.
> - **Testy:** 137/137.

> **Pigułka linku bez obrysu (2026-10-28, wersja 0.12.11):**
> - `mikr.us ↗` w stopce menu bez ramki; subtelne tło i pomarańczowy napis.
> - Cała stopka powiększona z `labelSmall` do `bodySmall`.
> - **Testy:** 137/137.

> **Link polecający w stopce menu (2026-10-28, wersja 0.12.10):**
> - `mikr.us` w stopce menu jest klikalnym linkiem do `https://mikr.us/?r=mikrusmanager`,
>   w formie osobnej pigułki `mikr.us ↗` (bez podkreślenia w zdaniu).
> - **Testy:** 137/137.

> **Status hosta w dashboardzie (2026-10-28, wersja 0.12.9):**
> - Karta SERVER pokazuje ten sam pill co lista serwerów: `● W normie · srv25`.
> - Wspólny komponent `HostStatusPill`; dane z `StatusStore` (worker/widget), bez dodatkowych zapytań.
> - **Testy:** 137/137; buildy zielone.

> **Poprawka cooldownu manualnego (2026-10-28, wersja 0.12.8):**
> - `onPullRefresh` sprawdzał tylko cooldown API, a nie 60-sekundowy cooldown manualny.
> - Teraz cooldown liczy się od ostatniego pobrania danych; wcześniejszy pull pokazuje komunikat
>   i nie wysyła żądania.
> - **Testy:** 137/137.

> **Nazewnictwo trybów (2026-10-28, wersja 0.12.7):**
> - „tryb A” → **tryb automatyczny**, „tryb M” → **tryb manualny** (UI, dokumentacja, komentarze).
> - Komunikaty: `Tryb automatyczny włączony – odświeżanie co 60 s.` / `Tryb manualny – odświeżaj, przeciągając ekran w dół.`
> - **Testy:** 137/137.

> **Tryb odświeżania i porządki w dashboardzie (2026-10-28, wersja 0.12.6):**
> - **Domyślnie tryb manualny.** Nowy dashboard startuje w trybie manualnym; tryb automatyczny
  włącza użytkownik.
> - **Auto co 60 s** zamiast 30 s.
> - **Usunięte przyciski ↻ per karta** — odświeżanie dotyczy całego dashboardu
>   (pull-to-refresh albo tryb automatyczny).
> - **Ikona trybu ręcznego:** szary pierścień + pauza zamiast pomarańczowej strzałki „pull-to-refresh”.
> - **Testy:** 137/137; `assembleDebug`/`assembleRelease` i `lintDebug` (0 błędów) zielone.

> **Poprawka nawigacji dashboard → menu (2026-10-27, wersja 0.12.5):**
> - **Przyczyna:** `AppScaffold` mógł chwilowo ustawić `initialRoute = null` (deep-link z widgetu,
>   przełączanie aktywnego profilu) i podmienić cały `NavHost` na pusty `Box`. Drawer działał,
>   bo jest poza `NavHost`, ale treść była czarna.
> - **Naprawa:** start destination ustalany raz (`rememberSaveable`), w czasie oczekiwania spinner
>   zamiast pustego `Box`; `popUpTo(SERVERS, inclusive = false)` zamiast usuwania kotwicy stosu;
>   szuflada zamykana `snapTo(Closed)` przed nawigacją.
> - **Weryfikacja:** emulator, 12/12 przejść dashboard → menu bez czarnego ekranu; deep-link
>   z widgetu (`start_srv`) otwiera właściwy dashboard, a menu działa po nim.
> - **Testy:** 137/137; `assembleRelease` zielony.

## Etap 0 — Fundament
- Inicjalizacja projektu Gradle (Kotlin, Compose, Material 3, minSdk 26).
- Moduł motywu na tokenach z `docs/DESIGN-TOKENS.md` (ciemny motyw + Inter).
- Szkielet warstw: `data/`, `domain/`, `ui/`, `widget/`, `worker/`.
- Klient HTTP (Retrofit + OkHttp) z podstawianiem `srv`/`key` i nagłówkiem `Authorization`.
- CI lokalne: `./gradlew assembleDebug testDebugUnitTest`.
- **Skill**: `mikrus-android-architecture`, `mikrus-brand`.

## Etap 1 — MVP monitoringu (API)
1. Modele + klient API dla: `/info`, `/serwery`, `/stats`, `/amfetamina`, `/restart`, `/logs`.
2. Ekran dodawania serwera (test połączenia) + lista serwerów + przełącznik.
3. Dashboard: karty CPU/RAM/dysk/uptime + wygasanie abonamentu.
4. Amfetamina: potwierdzenie, cooldown 30 min / 6 h, obsługa błędu/cooldownu, FROG.
5. Restart i logi.
6. **Skill**: `mikrus-api`.
- **Kryterium akceptacji**: dodam 2 serwery, widzę statystyki i uruchamiam amfetaminę; błędy obsłużone.

## Etap 2 — Widget + powiadomienia
1. Widget Glance: CPU/RAM/dysk + przycisk Amfetamina; wiele instancji = wiele serwerów.
2. Odświeżanie: `AlarmManager` (`WidgetScheduler`) + jednorazowy `WorkManager`, interwały 15/30 min plus ↻.
3. Powiadomienia: „amfetamina gotowa/wygasła” + recykling (✅). **Progowe (CPU/RAM/dysk) i „serwer niedostępny” — przyszłość.**
4. **Skill**: `mikrus-android-widget`.
- **Kryterium akceptacji**: widget na pulpicie pokazuje żywe dane, przycisk amfetaminy działa, jest cooldown.

## Etap 3 — Link polecający + dopracowanie
1. Ekran „Zaproś znajomych” (`?r=mikrusmanager`), kopiowanie/sharing/QR.
2. `/porty`, `/domain`, `/db`, `/cloud` (sekcje wrażliwe za biometrią). **Bez `/exec`** (poza zakresem).
3. Ustawienia, blokada biometryczna, polityka prywatności, „O aplikacji” (nieoficjalna).
4. **Skill**: `mikrus-referral`, `mikrus-platform`.

## Etap 4 — Ekstra poza API (analiza panelu WWW) — **opcjonalny**
1. Rozpoznanie panelu: formularze akcji nieobecne w API (reinstalacja, hasło roota, subdomeny).
2. Warstwa scrapingu z sesją użytkownika, throttlingiem, testami selektorów.
3. Deep-linki do upgrade/MCP/DPA/polskiego DC; launcher WebSSH (`<srv>.mikr.cc`).
4. **Skill**: `mikrus-extended-web`.
- **Kryterium akceptacji**: użytkownik świadomie włącza funkcję; API pozostaje podstawą; brak łamania regulaminu.

## Zasady pracy

- Etap 2 dopiero po zielonym etapie 1; etap 4 (scraping) dopiero po etapie 3.
- Każde nowe pole API: najpierw fixture w `references/`, potem model. Bez zgadywania.
- Każdy etap: aktualizacja `docs/` + testy + krótki changelog w commitach.
