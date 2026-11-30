# MIKR.US Manager

Nieoficjalna aplikacja Android do monitorowania serwerów VPS **mikr.us**.
Projekt rozwija **Krzysztof Kucharski**; aplikacja nie jest powiązana z mikr.us.

> **Wersja:** 1.0.8 (2026-11-30), `versionCode` 10008<br>
> **Android:** minSdk 26, compileSdk/targetSdk 37<br>
> **Technologie:** Kotlin + Jetpack Compose + Material 3 + Glance + WorkManager

## Funkcje

- wiele profili i serwerów, każdy z **osobnym, szyfrowanym kluczem API** (Android Keystore),
- import wszystkich serwerów z `/serwery`, profile bez klucza i metadane (RAM, dysk, termin),
- dashboard: RAM, dyski i `/storage`, load average, procesy, porty, domeny, Cloud, logi,
- status hosta VPS (publiczny `status.mikr.us`) na liście i dashboardzie; powiadomienia o zmianach,
- amfetamina: aktywacja, cooldown, lokalny licznik, powiadomienia o wygaśnięciu i dostępności,
- restart z biometrią, dane baz danych po biometrii, szczegóły serwera,
- widget Glance: wiele instancji, wybór pierścieni, interwał 15/30 min, tytuł `server_id`/`server_name`,
- recykling serwerów, link polecający, Ustawienia i polityka prywatności PL/EN.

Szczegóły wymagań: [`docs/REQUIREMENTS.md`](docs/REQUIREMENTS.md).<br>
Historia zmian: [`CHANGELOG.md`](CHANGELOG.md).<br>
Roadmapa: [`docs/ROADMAP.md`](docs/ROADMAP.md).<br>
Kontrakt API: [`docs/API-NOTES.md`](docs/API-NOTES.md); przykłady odpowiedzi: [`docs/API-RESPONSES.md`](docs/API-RESPONSES.md).

## Wymagania

- JDK **21**,
- Android SDK **37** (platforma + Build Tools 37),
- Windows/macOS/Linux; budowanie przez Gradle Wrapper (Gradle 9.8).

## Otwarcie projektu

1. Otwórz katalog główny w Android Studio (najnowsza wersja obsługująca AGP 9.4.1).
2. Skopiuj `local.properties.example` do `local.properties` i wpisz `sdk.dir`.
3. Poczekaj na synchronizację Gradle; nie commituj `local.properties`.

```powershell
Copy-Item local.properties.example local.properties
# uzupełnij sdk.dir
```

## Build i testy

```powershell
# debug + testy jednostkowe
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest

# lint i pełny build release (bez podpisywania)
.\gradlew.bat :app:lintDebug :app:assembleRelease :app:bundleRelease

# testy Compose UI na emulatorze/urządzeniu (API 36+)
.\gradlew.bat :app:connectedDebugAndroidTest
```

Wyniki:
- debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- release APK/AAB: `app/build/outputs/apk/release/`, `app/build/outputs/bundle/release/`

Stan na 1.0.8: **527 testów jednostkowych/integracyjnych** i **7 testów Compose UI**;
`lintDebug`/`lintRelease`: 0 errors, 45 warnings.

## Podpisywanie release

Konfiguracja podpisywania **nie jest wersjonowana**. Skopiuj przykład i uzupełnij lokalnie:

```powershell
Copy-Item keystore.properties.example keystore.properties
# wskaż istniejący upload keystore (najlepiej poza repo) w storeFile
.\gradlew.bat :app:bundleRelease
```

**Nigdy nie commituj** `keystore.properties`, plików `*.jks`/`*.keystore` ani `keystore/`.
Są wpisane do `.gitignore`. Do Google Play używaj istniejącego upload key i Play App Signing;
AAB podpisany lokalnie nie jest tym samym, co APK dystrybuowany przez Play.

## Struktura

```text
app/                    aplikacja Android
  src/main/java/        warstwy data/domain/ui/widget/worker
  src/main/res/         zasoby, teksty PL/EN, polityka prywatności (raw)
  src/test/             testy jednostkowe i integracyjne (JVM)
  src/androidTest/      testy Compose UI (emulator/urządzenie)
bruno/status/           kolekcja Bruno dla publicznego statusu mikr.us
docs/                   wymagania, API, design, Play, polityka prywatności
.opencode/              agenci, komendy i skille dla OpenCode
tools/                  skrypty pomocnicze (np. generator HTML polityki)
privacy.md              publiczna polityka prywatności (PL + EN)
AGENTS.md               zasady pracy agentów w repozytorium
```

Lokalne artefakty wydania (`dist/release/`) i zrzuty do sklepu (`dist/store/`) nie są wersjonowane.

## Polityka prywatności

- pełna polityka (wersja 1.6): [`docs/PRIVACY.md`](docs/PRIVACY.md) (PL) i [`docs/PRIVACY.en.md`](docs/PRIVACY.en.md) (EN),
- wersja w aplikacji: `app/src/main/res/raw/privacy_pl.txt` / `privacy_en.txt`,
- wersja publiczna: [`privacy.md`](privacy.md),
- publiczny URL nie został jeszcze wybrany; po decyzji trafi do `docs/PLAY-STORE.md` i Play Console.

Aplikacja nie zawiera analityki, reklam ani crash reportingu. Klucze API są wykluczone
z kopii zapasowej Androida.

## Licencja

Projekt **nie ma jeszcze wybranej licencji**. Przed publicznym udostępnieniem dodaj `LICENSE`
(decyzja autora). Czcionka **Inter** jest używana na licencji SIL Open Font License 1.1 —
tekst w `app/src/main/res/raw/inter_ofl.txt`.

## Zastrzeżenie

MIKR.US Manager jest **nieoficjalny**. „mikr.us” jest znakiem jego właściciela; aplikacja korzysta
wyłącznie z publicznego API i publicznych stron mikr.us.
