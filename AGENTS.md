# AGENTS.md — MIKR.US Manager

Nieoficjalna aplikacja Android do monitorowania serwerów VPS **mikr.us**.
Ten katalog jest **publicznym źródłem projektu** (docelowo GitHub). Pliki agenta
(`AGENTS.md`, `.opencode/`, `opencode.jsonc`) są lokalne i **nie trafiają do repozytorium**.

## Stan projektu

- Wersja: **1.0.3** (`versionCode 10003`), minSdk 26, compileSdk/targetSdk 37.
- Testy: **230/230**; `assembleDebug` i `lintDebug` (0 błędów) przechodzą.
- Etap 1 ukończony. Etap 2 (funkcje poza API / scraping panelu) — **nieaktywny**, wymaga decyzji autora.
- Repozytorium Git **nie jest jeszcze zainicjalizowane**. Nie rób `git init`, `commit` ani `push` bez wyraźnej zgody.
- W repo **nie ma** i nie może być: `secrets/`, `keystore*`, `*.jks`, `dist/`, `screenshots/`, buildów ani logów.

## Zanim zaczniesz

1. Przeczytaj `docs/REQUIREMENTS.md` (zakres) i `docs/ROADMAP.md` (historia decyzji).
2. Załaduj skill odpowiedni do obszaru:
   - `mikrus-api` — kontrakt API, błędy, limity tempa,
   - `mikrus-android-architecture` — warstwy, DI, sieć, sekrety, wieloserwerowość,
   - `mikrus-android-widget` — Glance, odświeżanie, wiele instancji,
   - `mikrus-brand` — kolory, typografia, komponenty,
   - `mikrus-referral` — link polecający i jego etyka,
   - `mikrus-platform` — SSH/WebSSH, `vpn`, `stack`, upgrade, domeny, status,
   - `mikrus-extended-web` — tylko po jawnej decyzji o etapie 2.
3. Przy zadaniu nietrywialnym przedstaw krótki plan i kryteria akceptacji.

## Twarde zasady

- **Sekrety:** nigdy nie czytaj, nie loguj i nie kopiuj `secrets/`, `keystore.properties`, `*.jks`, `*.keystore`.
  Klucz API występuje wyłącznie w żądaniach do `api.mikr.us`.
- **API:** nie wymyślaj pól ani endpointów. Kanonem jest `docs/API-NOTES.md`; surowe obserwacje —
  `docs/API-RESPONSES.md`. Niepotwierdzone oznaczaj `TODO(verify)`.
- **Limity:** respektuj cache 60 s i limit **5 żądań / 10 s na klucz API**. Widget odświeża się 15/30 min.
- **`/exec` jest poza zakresem.** Aplikacja nie wysyła dowolnych poleceń; `restart` i `amfetamina` są
  operacjami uprzywilejowanymi (biometria / jawne potwierdzenie).
- **Zrzuty ekranu:** nie twórz katalogu `screenshots/` ani plików graficznych do sklepu.
- **Język:** UI, komunikaty, dokumentacja i commity po polsku; nazwy symboli w kodzie po angielsku.
- **Branding:** kolory i typografia wyłącznie z `docs/DESIGN-TOKENS.md`; aplikacja jest nieoficjalna.
- **Zmiany:** małe i tematyczne. Nie usuwaj plików, których przeznaczenia nie sprawdziłeś.
- **Git:** nie zmieniaj `.gitignore`, nie commituj i nie pushuj bez zgody autora.

## Weryfikacja

Windows (PowerShell):

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
```

- Nie mów „gotowe”, jeśli build lub testy nie przeszły.
- `lintDebug` zgłasza ~11 znanych, niekrytycznych pozycji (styl, wersje zależności, ikony).
  Nowe **błędy** lintu trzeba naprawić.
- Release wymaga `keystore.properties` i pliku keystore **poza repo**; bez nich buduje się tylko debug.

## Wydanie

1. Podnieś `appVersionName` w `app/build.gradle.kts` (SemVer; `versionCode` liczy się automatycznie).
2. Zaktualizuj `CHANGELOG.md`.
3. Zsynchronizuj `docs/REQUIREMENTS.md` i `docs/PLAY-STORE.md` (wersja, release notes).
4. Zbuduj `assembleRelease`, sprawdź podpis i rozmiar APK.
5. Nie wrzucaj APK do repo — artefakty trzymaj poza nim lub w GitHub Releases.

## Mapa dokumentów

| Plik | Rola |
| --- | --- |
| `docs/REQUIREMENTS.md` | zakres funkcjonalny i stan realizacji |
| `docs/ROADMAP.md` | historia decyzji i pomiarów |
| `docs/API-NOTES.md` | potwierdzony kontrakt API (czytelny dla człowieka) |
| `docs/API-RESPONSES.md` | surowe obserwacje odpowiedzi API |
| `docs/DESIGN-TOKENS.md` | kolory, typografia, komponenty |
| `docs/PLAY-STORE.md` | opis sklepu, Data safety, release notes |
| `privacy.md` | publiczna polityka PL/EN (sposób publikacji do ustalenia) |
| `docs/DEV-ENVIRONMENT.md` | SDK, JDK, emulator, komendy |

## Definicja „gotowe”

- kod się buduje, testy przechodzą,
- logika ma test jednostkowy (lub uzasadnienie, dlaczego nie),
- dokumentacja i wersja są zsynchronizowane,
- w diffie nie ma sekretów, buildów ani zrzutów,
- w odpowiedzi podano: co zmienione, jak zweryfikowane, co dalej.

## Aktualizacje w Google Play — zawsze PL + EN

Przy każdym wydaniu (testy zamknięte, testy otwarte, produkcja) przygotuj **obie wersje językowe**:

- krótki i pełny opis aplikacji (PL + EN),
- listę zmian „What's new” (PL + EN),
- zrzuty ekranu dla PL i EN (te same ekrany, 1080×1920).

Wzór tekstów: `docs/PLAY-LISTING.md`. Materiały graficzne: `dist/store/` (poza repo).
Nie publikuj wydania z opisem lub zrzutami tylko w jednym języku.
