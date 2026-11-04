---
description: Zbuduj projekt i uruchom testy jednostkowe; podaj wynik i przyczyny błędów
agent: mikrus-android
---

Zweryfikuj projekt MIKR.US Manager:

1. Uruchom na Windows:

   ```powershell
   .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
   ```

2. Jeśli build lub testy nie przechodzą:
   - wskaż pierwszy rzeczywisty błąd (nie kolejne objawy),
   - napraw **tylko** przyczynę (bez refaktoryzacji i zmian zachowania),
   - uruchom weryfikację ponownie.
3. Podaj:
   - wynik `BUILD SUCCESSFUL` / `FAILED`,
   - liczbę testów (oczytaj z `app/build/test-results/testDebugUnitTest/*.xml`),
   - listę zmienionych plików, jeśli były,
   - co dalej, jeśli coś nadal nie przechodzi.

Nie oznaczaj zadania jako gotowego bez zielonego builda i testów. Nie uruchamiaj `lintDebug`, chyba że
użytkownik o to poprosi.
