---
name: Mikrus Android Widget
description: Implementacja widgetu na pulpit (Jetpack Glance) z CPU/RAM/dyskiem, dokupionym storage i przyciskiem amfetaminy dla wielu serwerów
---

# Skill: Widget Glance (pulpit)

Cel: widget na pulpicie pokazujący dla wybranego serwera **CPU, RAM, dysk, dokupiony storage** oraz
**przycisk Amfetamina (turbo)**. Wiele instancji widgetu odpowiada wielu serwerom.

## Technologia

- **Jetpack Glance** (`androidx.glance:glance-appwidget`) — deklaratywne Compose dla widgetów.
- Odświeżanie: harmonogram trzyma **`AlarmManager`** (`WidgetScheduler`, interwały 15/30 min), a samo odświeżenie
  wykonuje jednorazowy **`WorkManager`**; dodatkowo odświeżenie natychmiastowe po interakcji. (`PeriodicWorkRequest`
  ma minimum 15 min, więc nie nadaje się do krótkich interwałów.)
- Widget wymaga `AppWidgetProviderInfo` (`res/xml/mikrus_widget_info.xml`), min. 4×2 komórki.

## Gdzie co mieszka

- `widget/MikrusWidget.kt` — kompozycja (`WidgetContent`), nagłówek, przycisk ↻, akcje.
- `widget/WidgetStyle.kt` — **rozmiary** trzech lig (`oneCell` / `tight` / luźna); tu zmieniasz wygląd.
- `widget/WidgetLayout.kt` — podział pierścieni na rzędy („flow”), **czysta logika + testy**.
- `widget/WidgetGaugeRenderer.kt` — bitmapy pierścieni i ikon (nigdy glify czcionki).
- `widget/WidgetStore.kt` — konfiguracja **per instancja** (`srv`, `int`, `met`), migawka i powód braku danych.
- `widget/WidgetUpdater.kt` / `WidgetScheduler.kt` / `WidgetRefreshWork.kt` — pobranie i przerysowanie.
- `ui/widgetconfig/WidgetConfigActivity.kt` — konfigurator: serwer, interwał, **wybór pierścieni**.
- `domain/model/WidgetMetric.kt` — które pierścienie (`RAM`, `DISK`, `STORAGE`, `LOAD`, `AMFETAMINA`).
- `domain/model/WidgetSnapshot.kt` — migawka danych (RAM/dysk/storage/load/amfetamina + `updatedAt`).

## Model stanu widgetu

```kotlin
data class WidgetSnapshot(
    val name: String,
    val ramPercent: Int?, val ramUsedMb: Long?, val ramTotalMb: Long?,
    val diskPercent: Int?, val diskUsedGb: Double?, val diskTotalGb: Double?,
    val storagePercent: Int?, val storageUsedGb: Double?, val storageTotalGb: Double?, // tylko /storage
    val load1: Double?, val load5: Double?, val load15: Double?,
    val amfetaminaState: WidgetAmfetaminaState, // READY / ACTIVE / COOLDOWN
    val amfetaminaPending: Boolean, val amfetaminaRemainingSec: Int?, val amfetaminaTotalSec: Int?,
    val updatedAt: Long,
)
```

- Stan zapisuj w `DataStore`/plikach współdzielonych, aby widget mógł renderować ostatnie dane bez sieci.
- Mapuj profile serwerów na identyfikatory instancji widgetu (`GlanceAppWidgetId`), aby każdy widget miał swój serwer.

## Akcje

- `ActionCallback` dla przycisku **Amfetamina**: wywołuje usecase (przez repozytorium), pokazuje stan „włączam…”,
  potem sukces lub błąd (w tym cooldown 6 h i brak wsparcia na FROG).
- Ponieważ widget nie ma pełnego dialogu, potwierdzenie realizuj dwustopniowo (przycisk → stan „potwierdź”) albo
  przenieś potwierdzenie do Activity po kliknięciu. **Nie** wykonuj mutacji bez świadomej akcji użytkownika.
- `actionStartActivity` z deep-linkiem do dashboardu danego serwera.

## Cykl odświeżania

- Interwały do wyboru: **15 min i 30 min** (nic krótszego — widget pokazuje tendencję, nie wykres na żywo).
  Harmonogram trzyma `AlarmManager` (`WidgetScheduler`), bo `PeriodicWorkRequest` ma minimum 15 min.
- Worker pobiera **dokładnie 2 zapytania**: `/stats` (żywe RAM/dysk/load) + `/info` (nazwa, PRO, bazowy RAM
  i **stan amfetaminy** — `amfetamina_active` / `until` / `available_at`). Oba cache’owane przez API 60 s.
  **Bez `/logs`** (stan amfetaminy nie jest już liczony z logów), **bez `/exec`** i bez zależności od Mikrus PRO.
- Wyjście z aplikacji odświeża widgety z `force = false` (tylko gdy minął interwał) — nie marnuje limitu API.
  Przycisk ↻ i `MY_PACKAGE_REPLACED` używają `force = true`.
- Widget to **tło tego serwera**: jego zapytania nie mają nagłówka `X-Mikrus-Priority: user`, więc liczą się do
  rezerwy **3/10 s na klucz tego serwera** (`ApiRateLimiter`), a przycisk ↻ też zużywa slot. Dlatego ↻ nie ma
  własnego, krótkiego cooldownu w kodzie — pilnuje go limiter, a kliknięcia z rzędu mogą poczekać do końca okna
  (to zamierzone: lepiej poczekać niż dostać `429`). Kliknięcie ↻ na jednym widżecie odświeża **wszystkie**
  widgety, ale każdy klucz ma własny budżet — serwery nie dławią się wzajemnie.
- Po **HTTP 200** z `/amfetamina` uznajemy, że amfetamina **wystartowała** (panel robi to asynchronicznie,
  do 3 min). Widget od razu pokazuje ACTIVE i **+512 MB** (projekcja RAM, dopóki `/stats` nie odda nowego
  totalu) — bez czekania na `/info`, bo świeży cache (60 s) mógłby jeszcze mówić `NIE`. Stan zapisuje
  wspólny `AmfetaminaStore` (per serwer), więc piorun pojawia się też na liście serwerów i w dashboardzie.
  Po **4 min** `WidgetRefreshWork.runReconcileLater` pobiera `/info`: jeśli panel nie przyjął aktywacji,
  stan wraca do prawdy (korekta). `markAmfetaminaPending` to już tylko ścieżka zgodności dla starych migawek.
- Respektuj cache 60 s API — rzadsze odpytywanie jest zamierzone.
- Gdy `/info` zwróci 429/5xx, `CacheInterceptor` oddaje ostatnią kopię — stan amfetaminy i tak się nie „psuje”.
- **Odbiorniki tylko zlecają pracę.** `WidgetUpdateReceiver` (alarm) i `WidgetBootReceiver` (`BOOT_COMPLETED`,
  `MY_PACKAGE_REPLACED`) wołają `WidgetRefreshWork.runOnce(...)` + `WidgetScheduler.schedule(...)` i **wracają**;
  sieć wykonuje `WidgetRefreshWorker`. Powód: transmisja ma ~10 s budżetu `goAsync()`, a odświeżenie trzech
  widgetów z jednym kluczem potrafi czekać na slot limitera i przekroczyć go (system uznaje wtedy odbiornik
  za zawieszony). Weryfikacja: `adb logcat -s WM-SystemJobScheduler WM-WorkerWrapper` — po
  `MY_PACKAGE_REPLACED` ma pojawić się `WidgetRefreshWorker` z `Worker result SUCCESS`, a **nie**
  `Timeout of broadcast`.

## Nigdy nie zostawiaj pustego widgetu

Widget nie może świecić pustką ani wiecznym „brak danych” — użytkownik nie widzi logów. Zasady:

- `WidgetUpdater` zapisuje **powód braku danych** (`WidgetStore.saveNotice`): `NO_KEY`, `NO_SERVER`,
  `API_ERROR` i od razu przerenderowuje widget. Przy `API_ERROR` zostają **stare dane + ⚠** obok godziny.
- `provideGlance` **samonaprawia się**: gdy nie ma migawki (świeży widget, restart pulpitu, aktualizacja apki),
  sam zleca `WidgetRefreshWork.runOnce` — z blokadą `WidgetStore.claimSelfHeal` (max raz na minutę), żeby nie
  wpadać w pętlę.
- **Nie ufaj samemu `GlanceAppWidget.update()`.** Gdy istnieje „żywa” sesja widgetu, `update()` bywa
  bezskuteczne: `SessionManager.isSessionRunning` wymaga `isOpen`, czego launcher nie ustawia
  (`wasOpen=false`), a WorkManager przy `REPLACE` podmienia zadanie sesji. Widget zostawał wtedy na starym
  stanie albo na „Pobieram dane…” mimo zapisanej migawki (diagnoza: `adb logcat -s MikrusWidget`,
  `Closing session appWidget-N wasOpen=false events=[]`).
  Dlatego obowiązują dwie zasady:
  1. **Dane czytaj w kompozycji i subskrybuj stan Glance**: `provideGlance` czyta `currentState(WIDGET_STATE_TICK)`
     oraz `WidgetStore` **wewnątrz** `provideContent { }`.
  2. **Zapisuj znacznik stanu**: `WidgetUpdater.renderOne()` robi `updateAppWidgetState` (podbija
     `WIDGET_STATE_TICK`) **i** `GlanceAppWidget.update()`. Zmiana znacznika przerysowuje widget natychmiast,
     nawet gdy sesja żyje; `update()` startuje sesję, gdy żadnej nie ma.
- `WidgetUpdater.update()` planuje dodatkowo **drugą próbę** (`WidgetRefreshWork.runRenderLater`, +20 s →
  `WidgetUpdater.render()`) — siatka bezpieczeństwa bez sieci, na wypadek gdyby jedno z powyższych nie zadziałało.
- `WidgetBootReceiver` obsługuje `BOOT_COMPLETED` **i `MY_PACKAGE_REPLACED`** — po wgraniu nowej wersji
  aplikacji widgety odświeżają się same.
- Jeden zepsuty widget nie może blokować reszty: `WidgetUpdater` łapie wyjątki per instancja i loguje
  (tag `MikrusWidget`: `update(...)`, `render: widgety=[...]`, `widget N: migawka zapisana`, `provideGlance: ...`).
- Szybka diagnoza na urządzeniu: `adb logcat -s MikrusWidget`.

## Ograniczenia Glance (pamiętaj)

- Brak dowolnych animacji i części composable; pisz prosto (Row/Column, paski przez `Canvas`/`Box` z modyfikatorami).
- Ograniczona liczba komponentów — trzy paski postępu + etykiety + przycisk muszą się zmieścić.
- Zawsze ustaw `contentDescription` dla dostępności i czytelny stan błędu zamiast pustego widgetu.
- Kolory pobieraj z motywu marki (`docs/DESIGN-TOKENS.md`), nie hardkoduj poza `GlanceTheme`.
- **Ikony rysuj bitmapą (`Canvas`), nie glifami czcionki.** `Text("↻")` w `Box(contentAlignment = Center)`
  nie jest optycznie wyśrodkowany — Glance centruje **linię pisma**, a glif siedzi nad linią bazową i „ucieka”
  w górę kółka. Wzorzec: `WidgetGaugeRenderer.refreshIcon()` (środek łuku = środek bitmapy), potem
  `Image(provider = ImageProvider(bitmap), modifier = GlanceModifier.size(26.dp))`.
- **Bitmapy pierścieni są cache'owane (LRU), a klucz musi być rozłączny.** `WidgetGaugeRenderer` trzyma gotowe
  bitmapy w LRU 24 szt. (≈2,5 MB; jedna bitmapa 160×160 ARGB to ~102 kB) pod kluczami `ram:`/`disk:`/`storage:`/`amf:`
  — pierścienie zależą od **całego** procentu, więc przy przerysowaniu (Glance komponuje kilka razy na jedno
  odświeżenie, a jest jeszcze podgląd w Ustawieniach i ↻ bez zmiany wartości) powstawały w kółko. Stan amfetaminy
  **należy do klucza RAM** (piorun zmienia wygląd), ułamek amfetaminy zaokrąglaj do 1% (3,6° — niewidoczne),
  a brak danych (`null`) nie może zlać się z 0%. Pierścienia `load` **nie** cache'uj (wartości ciągłe → trafienia
  przypadkowe, pamięć zajęta na stałe). Ikona ↻ to jedna instancja (`by lazy`). Klucze pilnuje `WidgetGaugeRendererTest`
  — zlanie kluczy pokazałoby np. procent RAM na pierścieniu dysku. Bitmap **nigdy nie modyfikuj** po narysowaniu
  (są współdzielone przez widgety i podgląd; Glance kopiuje je przy pakowaniu do `RemoteViews`).
- **Nagłówek: nazwa i godzina wyśrodkowane względem przycisku ↻.** `Row(verticalAlignment = CenterVertically)`
  → środki nazwy, godziny i kółka leżą w jednej linii (pomiar: różnica **0,2 dp**). Nie wyrównuj nagłówka do
  góry: nazwa „odklejała się” wtedy od przycisku i nagłówek czytał się jak dwa osobne wiersze.
- **Nazwa ma stać w tej samej odległości od lewej i od góry karty — i nie wynika to z równych paddingów.**
  Wyśrodkowanie wiersza sprawia, że linia pisma nazwy jest **niżej** niż górny padding, a nad literami
  (cyfry = wysokość kapitalików) zostaje jeszcze światło linii pisma. Efekt:
  `odstęp od góry = paddingTop + (refreshSize − wysokośćLinii)/2 + (ascent − capHeight)`, czyli dla kółka
  28 dp i nazwy 14 sp **`paddingTop` + ~8,8 dp**. Zmierzone przy `paddingTop = 7 dp`: nazwa 12,2 dp od lewej,
  ale 16,0 dp od góry → `paddingTop` musi być **mniejszy** od `horizontalPadding` o te ~8,8 dp
  (dlatego w `tight` jest 5 dp przy 14 dp marginesu bocznego, w luźnej 4 dp przy 14 dp). Sprawdzaj to
  **pomiarem na zrzucie** (obcinanie Progiem bieli bbox nazwy vs krawędzie karty), bo zmiana rozmiaru ↻
  albo czcionki nazwy przesuwa tę różnicę.
- **Rozmiar licz z `LocalSize`, nigdy z zaszytych sum — i używaj `SizeMode.Exact`.**
  `SizeMode.Responsive(180×58, 250×120)` na Pixel Launcherze **zawsze wybierał mniejszy wariant** i rozciągał
  tylko tło: zawartość była malutka (przycisk 32 dp, pierścienie 44 dp) na środku karty 360 dp. Zmierzone 1:1
  (32 dp = 84 px, padding 12 dp = 31,5 px @420 dpi) — **żadnego skalowania**, o którym pisze stary mit „~0,84”.
  Z `SizeMode.Exact` `LocalSize.current` zwraca prawdziwą komórkę (np. **360,4 × 104 dp**). Dalej licz z niej:
  - kolumna pierścienia: `(width - paddingi - odstępy) / liczbaPierścieni`,
  - pierścień dodatkowo ograniczony wysokością: `height - paddingTop - nagłówek - odstępy - podpis`,
  - rozmiar podpisów wg szerokości kolumny **i długości najdłuższego tekstu** (7–11 sp) — nie używaj
    stałego rozmiaru: przy pięciu kolumnach „29/1280 MB” albo „23.0/14.2/12.5” wychodzi za kolumnę
    (wielokropek), a Glance nie zmierzy tekstu za Ciebie. Podpisy pisz **zwięźle** (bez spacji przy „/”):
    każdy znak to albo większa czcionka, albo węższa kolumna.
- **Rozmiary trzymaj w `widget/WidgetStyle.kt`, nie rozsypane po kompozycji.** Trzy ligi zależne od
  `LocalSize.height`: `oneCell` (< 90 dp), `tight` (< 130 dp — typowa komórka telefonu), luźna. Każda ma
  paddingi, odstępy, rozmiar ↻, czcionki, `labelReserve`, `minRing`/`maxRing`. Zmieniając wygląd, zmieniasz
  **jedno** miejsce i widzisz, ile dp zostaje na pierścienie.
- **Przycisk ↻ trzymaj „średni” (28 dp w lidze ciasnej).** Kafel 32/38 dp zjadał ~38 % wysokości karty i
  dominował nad danymi, a goły glif był za mały, by trafić palcem. 28 dp to kompromis: łatwo trafić, a
  zaoszczędzone 4–6 dp idzie na pierścień (40 → 46 dp) i podpisy (9 → 11 sp). Wysokość nagłówka =
  `paddingTop + refreshSize + headerGap` — to najdroższy kawałek karty, więc każde dp ma znaczenie.
  Sam `paddingTop` licz **mniejszy** od marginesu bocznego (patrz zasada wyżej o odległości nazwy).
- **Wybór pierścieni jest per widget** (`domain/model/WidgetMetric`: `RAM`, `DISK`, `STORAGE`, `LOAD`,
  `AMFETAMINA`; bitmaska w `WidgetConfig.metrics`, klucz `met_<id>` w `SharedPreferences`). Checkboxy są
  w konfiguratorze widgetu, a `widgetFeatures="reconfigurable"` w `mikrus_widget_info.xml` pozwala edytować
  **istniejący** widget z launchera (Android 12+). Wczytuj zapisaną konfigurację do stanu ekranu: użytkownik
  oczekuje, że „Edytuj” pokaże to, co ma, a nie domyślne. Uwaga na kolejność: lista serwerów ładuje się
  asynchronicznie — **pusty** `LaunchedEffect` nie może nadpisywać wyboru, bo skasuje wczytany serwer.
  Mniej pierścieni = większe koła i podpisy, więc ten wybór jest też lekarstwem na „nieczytelny” widget.
- **Pierścienie układaj w rzędy sam („flow”), gdy to się opłaca — `WidgetLayout.plan()`.** Glance nie ma
  `FlowRow`. `plan()` to **czysta funkcja** (testowalna): dla każdej liczby rzędów liczy, jaki pierścień się
  zmieści (`min(szerokość kolumny, wysokość na rząd)`), bierze układ z **największym kołem**, a przejście na
  kolejny rząd musi dać **zysk ≥ 8 %** (bez histerezy układ „miga” przy zmianie rozmiaru o kilka dp). Rzędy
  dzielone są na pełne porcje (5 → 3 + 2) i wyśrodkowane. **Kluczowe rozróżnienie:** w niskiej karcie więcej
  rzędów tylko **zmniejsza** koła (ta sama wysokość dzieli się na rzędy), więc tam zostaje jedna linia —
  na „ciasno” odpowiadaj mniejszą liczbą pierścieni, a nie kolejnym rzędem. Gdy karta jest za niska nawet na
  podpisy, `plan()` zwraca `showLabels = false` (same koła) — lepiej niż obcięty tekst.
- **Język widgetu bierz z ustawień aplikacji, nie z tego, jaki ma proces.** Widget komponuje się także bez
  aktywności na wierzchu, a wtedy proces wraca do języka **systemu**: raz „Gotowa”, raz „Ready” w tym samym
  widżecie. `localizedContext()` czyta język per-app (`LocaleManager.getApplicationLocales`, API 33+) i tworzy
  kontekst z tą konfiguracją (`createConfigurationContext`); pusta lista = język systemu. Dotyczy **wszystkich**
  `getString` w widżecie, nie tylko etykiety amfetaminy.
- **Pięć pierścieni tylko wtedy, gdy serwer ma `/storage`.** Dokupiony storage to osobny punkt montowania w `df`
  z `/stats` (`123G ... 1% /storage`) — pokazuj go jako piąty pierścień z własną ikoną (stos „talerzy”).
  Gdy `df` go nie zwraca, rysuj cztery kolumny: pusty, wiecznie zerowy pierścień to mylący szum. `LocalSize`
  + liczenie szerokości z miejsca sprawiają, że oba warianty mieszczą się bez obcinania podpisów. Jeśli jednak
  wybór użytkownika nie daje **żadnego** pierścienia (np. sam „Storage” na serwerze bez storage), pokaż
  podpowiedź, co zmienić w ustawieniach — nigdy pustą kartę.
- **Uwaga przy pomiarach na zrzutach:** mierz **natywny plik** (narzędzie podglądu skaluje zrzut ~0,83).
  Odczytuj pozycje jasnych elementów, a granice karty wykrywaj po dokładnym kolorze tła karty (`#131418`) —
  tapeta jest ciemna i łatwo pomylić ją z kartą. Uchwyty zmiany rozmiaru (jasne kółka na ramce) znajdziesz
  skanując jasne piksele — ale **syntetyczny gest `input swipe`/`motionevent` na Pixel Launcherze nie łapie
  uchwytu**, więc układ wielorzędowy weryfikuj testami jednostkowymi `WidgetLayoutTest`.
- **Znane ograniczenie:** przy `SizeMode.Exact` launcher komponuje też wariant „poziomy” (na AVD `627 × 63 dp`,
  `compact = true`). Taka karta mieści dziś same pierścienie (bez podpisów) — do zrobienia: wartości
  **w środku** pierścieni, gdy podpisy się nie mieszczą.

## Kryteria akceptacji

1. Działają co najmniej 2 instancje widgetu dla różnych serwerów jednocześnie.
2. Po odświeżeniu w tle wartości CPU/RAM/dysk są sensowne; widać znacznik „ostatnia aktualizacja”.
3. Przycisk amfetaminy działa; po aktywacji widget pokazuje najpierw „w toku” (⏳), a po potwierdzeniu z API
   stan aktywny/cooldown; błąd FROG/cooldown jest czytelny.
4. Brak sieci → widget pokazuje ostatnie dane i status „offline”, nie pustkę.
