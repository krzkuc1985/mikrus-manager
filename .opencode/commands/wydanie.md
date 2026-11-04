---
description: Przygotuj wydanie — wersja, changelog, dokumentacja, build release
agent: mikrus-android
---

Przygotuj wydanie MIKR.US Manager w wersji **$ARGUMENTS** (jeśli puste — zaproponuj kolejny numer
na podstawie `app/build.gradle.kts` i zapytaj o akceptację).

1. Podnieś `appVersionName` w `app/build.gradle.kts`. `versionCode` liczy się automatycznie z SemVer.
2. Dopisz sekcję w `CHANGELOG.md` (data, zmiany, weryfikacja) — po polsku, rzeczowo.
3. Zsynchronizuj:
   - `docs/REQUIREMENTS.md` (nagłówek wersji i stan realizacji),
   - `docs/PLAY-STORE.md` (wersja, `versionCode`, release notes),
   - `docs/ROADMAP.md` tylko jeśli wydanie zamyka etap lub istotną decyzję.
4. Przygotuj materiały do Play Console **w obu językach (PL i EN)**:
   - krótki i pełny opis aplikacji (PL + EN),
   - listę zmian „What's new” (PL + EN),
   - zrzuty ekranu dla PL i EN (te same ekrany, 1080×1920).
   Wzór i gotowe teksty: `docs/PLAY-LISTING.md`; grafiki: `dist/store/` (poza repo).
5. Uruchom:

   ```powershell
   .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease
   ```

6. Sprawdź, że APK jest podpisany i podaj: ścieżkę, rozmiar, SHA-256.
7. **Nie kopiuj APK do repozytorium.** Artefakt zostaje poza repo (np. `dist/` w katalogu roboczym
   lub GitHub Releases).
8. Na koniec wypisz checklistę: co zostało do zrobienia ręcznie (test na urządzeniu, publikacja, polityka).

Jeśli brakuje `keystore.properties` lub pliku keystore, zatrzymaj się przed `assembleRelease`
i wyjaśnij, czego brakuje — nie próbuj podpisywać debugowym kluczem.
