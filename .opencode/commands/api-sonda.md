---
description: Potwierdź zachowanie endpointu API i zaktualizuj dokumentację kontraktu
agent: mikrus-android
---

Zbadaj endpoint lub pole API mikr.us: **$ARGUMENTS**.

1. Załaduj skill `mikrus-api` i przeczytaj `docs/API-NOTES.md` (kanon) oraz odpowiedni fragment
   `docs/API-RESPONSES.md`.
2. Ustal, co dokładnie chcesz potwierdzić i jak odróżnisz wynik pewny od niepewnego.
3. Jeśli potrzebujesz `srv` i klucza API — **poproś użytkownika wprost**. Nie szukaj kluczy w plikach.
4. Wykonaj **minimalną** liczbę żądań (limit 5/10 s na klucz). Nie powtarzaj przy `429` szybciej niż po ~11 s.
5. Zaktualizuj `docs/API-NOTES.md`:
   - potwierdzone pola i zachowania,
   - usuń `TODO(verify)` tylko wtedy, gdy masz dowód,
   - nowe wątpliwości oznacz jako `TODO(verify)`.
6. Surowe odpowiedzi możesz zapisać **lokalnie** w `.opencode/skills/mikrus-api/references/fixtures/`
   po usunięciu danych wrażliwych. Ten katalog nie trafia do repozytorium.
7. Nigdy nie zapisuj klucza API, nagłówka `Authorization` ani danych logowania do bazy.

Na koniec podaj: co potwierdzone, co nadal niepewne, ile żądań wysłano.
