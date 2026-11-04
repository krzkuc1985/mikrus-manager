# Wersjonowanie i wydania

## Schemat

- **SemVer**: `MAJOR.MINOR.PATCH` (np. `0.9.0`). Pre-release: `-rcN` (nie wchodzi do `versionCode`).
- `versionName` = SemVer; `versionCode` = `MAJOR * 10000 + MINOR * 100 + PATCH`
  (np. `0.9.0` → `900`, `1.0.0` → `10000`). Kod zawsze rośnie.
- **Jedno źródło prawdy**: `appVersionName` w `app/build.gradle.kts`; `versionCode` liczy
  `semverVersionCode`. Ekran „O aplikacji” pokazuje `BuildConfig.VERSION_NAME` / `VERSION_CODE`.
- Nie zmieniaj samego `versionCode` ani samego `versionName` — podnoś nazwę, kod policzy się sam.

## Kiedy podnosić

| Zmiana | Wersja |
| --- | --- |
| nowa funkcja, bez breaking changes | MINOR |
| poprawki błędów, wydajność, teksty | PATCH |
| niekompatybilna zmiana (format danych, usunięcie funkcji) | MAJOR |
| wydanie testowe przed publikacją | `-rcN` (np. `1.0.0-rc1`) |

## Checklista wydania

1. Podnieś `appVersionName` w `app/build.gradle.kts` i dopisz wpis w `CHANGELOG.md`.
2. `./gradlew :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest` — wszystko zielone.
3. Skopiuj artefakty do `dist/`:
   - `mikrus-manager-<wersja>.apk`,
   - `mapping-<wersja>.zip` (lokalnie, z `app/build/outputs/mapping/release/mapping.txt`);
     do Google Play wgraj **surowy** `mapping.txt`.
4. Policz SHA256 i wpisz do `dist/README.md` oraz bloku wydania w `docs/ROADMAP.md`.
5. Test na urządzeniu/emulatorze: `install -r`, kluczowe ekrany, widget, amfetamina.
6. Publikacja: AAB (`bundleRelease`), Play App Signing, **polityka prywatności (URL)**, Data Safety.
   Przygotuj **PL i EN**: krótki i pełny opis, „What's new” oraz zrzuty ekranu (te same ekrany,
   1080×1920). Wzór: `docs/PLAY-LISTING.md`; grafiki: `dist/store/` (poza repo).
   W konsoli Play `versionCode` musi być większy niż poprzedni.
7. Oznacz wersję w historii (tag/commit), gdy projekt będzie w repozytorium.

## Zasady

- **Nie zmieniaj `applicationId`** po pierwszej publikacji — to tożsamość aplikacji.
- `versionCode` musi rosnąć przy każdym wydaniu (wymóg Google Play).
- `dist/` trzymaj małe: najnowszy APK + mapping; starsze wersje archiwizuj poza projektem.
- Wersję w „O aplikacji” bierz z `BuildConfig`, nigdy nie wpisuj jej ręcznie w tekstach.
