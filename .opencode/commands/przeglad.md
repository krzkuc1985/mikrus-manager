---
description: Przegląd kodu pod kątem błędów, wycieków, limitów API i brakujących testów
agent: plan
---

Zrób przegląd kodu bez modyfikowania plików. Zakres: **$ARGUMENTS** (jeśli puste — ostatnie zmiany
lub wskaż najbardziej ryzykowne miejsca).

Szukaj w tej kolejności:

1. **Poprawność** — błędne warunki, obsługa `null`, wyścigi, anulowanie coroutine, błędy w mapowaniu DTO.
2. **Bezpieczeństwo** — klucze API w logach/cache/wyjątkach, brak biometrii przy operacjach uprzywilejowanych,
   sekrety w testach lub dokumentacji.
3. **Pamięć i cykl życia** — wycieki kontekstu, nieanulowane kolektory, zbyt duże cache, bitmapy widgetu.
4. **API** — brak limitu tempa, ignorowanie `429`, nadmierne odpytywanie, wymyślone pola.
5. **Testy** — brak pokrycia nowej logiki, testy przechodzące przypadkiem.

Dla każdego znaleziska podaj: plik i linię, skutek, propozycję poprawki, priorytet (P1/P2/P3).
Nie zgłaszaj preferencji stylistycznych jako błędów. Jeśli nie ma znalezisk — napisz to wprost.
