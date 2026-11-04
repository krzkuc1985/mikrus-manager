---
name: Mikrus Android Architecture
description: Stack, struktura modułów, DI, sieć, bezpieczne przechowywanie kluczy i wieloserwerowość dla aplikacji Android MIKR.US Manager
---

# Skill: Architektura aplikacji Android

Stosuj przy zmianach w warstwach, DI, sieci, cache i przechowywaniu sekretów. Stan projektu: **0.12.3**,
**127 testów**.

## Stack (zweryfikowany)

- Kotlin 2.4.20, AGP 9.4.1 (**wbudowany Kotlin — NIE stosuj pluginu `org.jetbrains.kotlin.android`**), Gradle 9.8.
- compileSdk = targetSdk = 37 (platform `android-37.0`), minSdk 26. Material 3, dark-first.
- Compose BOM 2026.09.00 + plugin `org.jetbrains.kotlin.plugin.compose:2.4.20`.
- Retrofit 3.0.0 + OkHttp 5.5.0 + `converter-kotlinx-serialization` + `kotlinx-serialization-json:1.11.0`.
- MVVM + unidirectional data flow; `ViewModel` z `StateFlow<UiState>`.
- DI: **ręczny kontener** (`di/AppContainer`) na razie; Hilt dopiero po potwierdzeniu zgodności KSP
  (KSP ma własną numerację 2.3.x, rozjechaną z Kotlinem 2.4.x — ryzyko blokady builda).
- DataStore 1.2.1, security-crypto 1.1.0, WorkManager 2.12.0, Glance 1.2.0.
- Coroutines + Flow; `Result`/`ApiResult` zamiast wyjątków w UI.
- Testy: JUnit4, `kotlinx-coroutines-test`, MockWebServer.

Szczegóły wersji i komendy budowania: `docs/DEV-ENVIRONMENT.md`, decyzje: `docs/ADR-0001-stack.md`.

## Struktura pakietów (warstwowa)

```
app/src/main/java/<pkg>/
├── MikrusApp.kt
├── di/                 # kontener DI (ręczny; Hilt później)
├── data/
│   ├── remote/         # MikrusApi (Retrofit), DTO, interceptory (Authorization)
│   ├── local/          # DataStore, EncryptedSharedPreferences, DAO cache
│   ├── mapper/         # DTO -> domain
│   └── repository/     # implementacje repozytoriów (cache, retry read-only)
├── domain/
│   ├── model/          # ServerProfile, ServerInfo, ServerStats, AmfetaminaState...
│   ├── repository/     # interfejsy
│   └── usecase/        # GetServers, RefreshStats, TriggerAmfetamina...
├── ui/
│   ├── theme/          # kolor/typografia/kształt na tokenach marki
│   ├── servers/        # lista + dodawanie/edycja profilu
│   ├── dashboard/      # karty CPU/RAM/dysk + akcje
│   ├── logs/ db/ ports/ cloud/ referral/ settings/
│   └── components/     # wspólne composable
├── widget/             # Glance
├── worker/             # WorkManager
└── notifications/
```

## Wieloserwerowość (wymóg kluczowy)

- Encja `ServerProfile(id, srv, alias?)` — **klucz API NIE jest** częścią modelu domenowego
  wyświetlanego w UI.
- Klucze trzymane osobno, per profil, w `EncryptedSharedPreferences` (alias np. `api_key_<id>`).
- Aktywny profil w DataStore; dashboard i widget operują na wskazanym profilu.
- Dodawanie profilu: najpierw „Test połączenia” (`/info` lub `/serwery`), potem zapis.
- Lista serwerów konta (`/serwery`) może różnić się od profili — nie zakładaj 1:1; pokaż oba konteksty.

## Sieć i bezpieczeństwo

- Klucz API wyłącznie w nagłówku `Authorization` przez `Interceptor`. Zakaz logowania nagłówka (OkHttp `HttpLoggingInterceptor`
  z redakcją lub wyłącznie w debug bez nagłówków).
- `ApiResult<T>` rozróżnia: `Success`, `HttpError(code, message)`, `Network`, `Timeout`, `Unauthorized`.
- Retry/backoff tylko dla operacji **read**; mutacje bez automatycznego retry.
- Certyfikaty: brak pinowania na start (API na HTTPS); rozważ pinowanie w przyszłości.
- Biometria (`BiometricPrompt`) przed odsłonięciem `/db`.
- **Klucze nie idą w kopię zapasową.** `mikrus_secrets.xml` jest wykluczony w `res/xml/backup_rules.xml`
  (`android:fullBackupContent`, Android ≤ 11) i `res/xml/data_extraction_rules.xml`
  (`android:dataExtractionRules`, Android 12+: kopia w chmurze **i** transfer urządzenie→urządzenie),
  bo `EncryptedSharedPreferences` szyfruje kluczem głównym Keystore **konkretnego urządzenia** — po
  przywróceniu na innym telefonie `EncryptedSharedPreferences.create` rzuca wyjątek i **aplikacja nie wstaje**.
  `SecretStore.openOrRecreate` dodatkowo usuwa nieodszyfrowywalny plik i zakłada nowy: wtedy poproś użytkownika
  o klucz (dashboard ma na to „Podaj klucz”), nigdy nie loguj i nie zgaduj treści.
- **Krypto nie może lecieć na wątku głównym ani przy starcie.** `SecretStorage` ma metody **`suspend`**,
  a `SecretStore` otwiera magazyn **leniwie** (`prefs` jako `by lazy`) i każdą operację opakowuje w
  `withContext(Dispatchers.IO)`. Dwa powody: (1) `EncryptedSharedPreferences.create` rozmawia z Keystore —
  gdy stało w konstruktorze `AppContainer`, działo się to na wątku głównym w `MikrusApp.onCreate`;
  (2) każdy odczyt to odszyfrowanie AES-GCM kluczem z Keystore, a `getApiKey` bywa wołane z `Dispatchers.Main`
  (`viewModelScope`). Dispatch trzymaj **w implementacji magazynu**, nie u wołających: żaden przyszły wołający
  nie może o nim zapomnieć. Kontrola: podmiana keysetu na niepoprawny i odczyt stosu z logcat — ma prowadzić
  przez `SecretStore.getApiKey → prefs (lazy) → openOrRecreate` i wątek IO, a **nie** przez `MikrusApp.onCreate`.
- **Anulowanie korutyny nie jest błędem.** W każdym `catch (e: Exception)` przed `IOException` musi być
  `catch (e: CancellationException) { throw e }` (`ApiCall.kt`, `WidgetUpdater`, workery). Połknięcie
  anulowania to albo nieświeże dane dopisane do stanu UI (np. `collectLatest` po zmianie serwera), albo
  dalsze dopytywanie API po anulowaniu zadania — czyli zmarnowany budżet 5/10 s.
- **Limiter tempa jest per klucz API** (`ApiRateLimiter` w `RateLimitInterceptor.kt`): 5/10 s na klucz,
  tło (bez nagłówka `X-Mikrus-Priority: user`) najwyżej 3/10 s na klucz, żeby zostały dwa sloty na akcję
  użytkownika. Klucz mapy to skrót SHA-256 nagłówka `Authorization` — **nie trzymaj plaintekstu klucza**
  jako klucza mapy ani w logach; mapa musi mieć ograniczenie rozmiaru i czyszczenie wygasłych wpisów.
  Nagłówki własne (jak `X-Mikrus-Priority`) zdejmuj przed `chain.proceed`. Kolejność interceptorów
  `Auth → Cache → RateLimit` jest istotna: trafienie w cache klienta jest darmowe i nie zajmuje slotu.
- **Sen/blokada w limiterze tylko na czas sprawdzenia stanu** — nigdy na czas oczekiwania, bo jedno śpiące
  żądanie zablokowałoby inne klucze i akcje użytkownika. Logikę limitera testuj na **wstrzykiwanym zegarze**
  (`now`/`sleep`), żeby testy nie spały, a mimo to pokazywały, czy i kiedy coś czekało.

## Buforowanie i offline

- Cache 60 s dla `/info`, `/serwery`, `/stats`, `/db`, `/porty` — odzwierciedlaj TTL, nie odpytywać częściej.
- Ostatnie udane dane zapisuj lokalnie (Room/DataStore/plik) — UI i widget pokazują je offline ze znacznikiem „ostatnia aktualizacja”.
- **Jedna wspólna baza dla `/info` + `/stats` (`ServerDataStore`).** Widget, lista i dashboard czytają
  **najpierw** z niej (SharedPreferences, odczyt synchroniczny), a do API idą dopiero po TTL (60 s, jak
  `ApiCache`). Po każdym udanym pobraniu zapisuje tam repozytorium — dlatego odświeżenie widgetu sprzed 50 s
  jest od razu widoczne w aplikacji (i odwrotnie), bez zużywania limitu. `ServerDataStore.changes` (StateFlow)
  pozwala ekranom odświeżyć się bez sieci. **Nie wkładaj tu `/db` ani logów** (sekrety/ulotne). `Mutex` per
  endpoint+serwer daje single-flight (widget i dashboard nie pobiorą tego samego równolegle). Po mutacji
  (`/amfetamina`, `/restart`) wołaj `invalidate(srv)`, bo stary `/info`/`/stats` przestał być prawdą.
- **Cache w pamięci nigdy nie trzyma sekretów i ma ograniczenie rozmiaru.** `DashboardMemoryCache` (60 s per
  serwer) czyści przed zapisem dane z `/db` (`databases`, `databasesLoaded = false`): jest **statyczny**, więc
  wpis serwera, do którego już nie wrócimy, trzymałby hasła do końca życia procesu. Mapa to LRU na kilka serwerów
  — bez tego rośnie z liczbą kiedykolwiek odwiedzonych. Te dwie rzeczy pilnuje `DashboardMemoryCacheTest`.
- **Sieć tylko w `Worker`/`ViewModel`, nie w `BroadcastReceiver.onReceive`.** Transmisja ma ~10 s budżetu
  (`goAsync()`), a jedno odświeżenie widgetów potrafi czekać na slot limitera per klucz — receiver ma więc tylko
  **zlecać** pracę (`WidgetRefreshWork.runOnce(...)`) i wracać.

## Konwencje

- Nazwy klas po angielsku, teksty UI po polsku (`strings.xml`, format `snake_case`).
- Jeden `ViewModel` = jeden ekran; mapowanie DTO→domenа w `mapper/`.
- Feature flagi dla etapu 2 (scraping): domyślnie wyłączone.
- Nie dodawaj bibliotek bez potrzeby; każda nowa zależność = krótkie uzasadnienie.

## Weryfikacja

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug   # opcjonalnie; ~11 znanych ostrzeżeń
```

Każda funkcja: test logiki (usecase/repository z MockWebServer) + manualny test kluczowego przepływu.
