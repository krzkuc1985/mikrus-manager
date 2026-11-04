# Czasy odpowiedzi API mikr.us

**Data pomiaru:** 2026-10-29  
**Środowisko:** Windows, Python 3.9, bezpośrednie `POST` do `https://api.mikr.us`, nowe połączenie TLS dla każdego żądania.  
**Cache:** zimny = po 65 s bez żądania do endpointu; ciepły = 1–4 s po pierwszym żądaniu, w oknie 60 s.  
**Zakres:** jeden testowy VPS i jego klucz API (klucz nie jest zapisany w tym pliku).

## Wyniki

| Endpoint | Rozmiar odpowiedzi | Zimny cache | Ciepły cache (mediana) | Zysk z cache |
|---|---:|---:|---:|---:|
| `/stats` | 2 509 B | **414,3 ms** | 78,3 ms | **336,0 ms** |
| `/info` | 325 B | **306,1 ms** | 85,2 ms | **220,9 ms** |
| `/db` | 301 B | **295,1 ms** | 76,6 ms | **218,5 ms** |
| `/domain` (odczyt) | 26 B | 233,7 ms | 184,8 ms | 48,9 ms |
| `/porty` | 13 B | 231,4 ms | 96,3 ms | 135,1 ms |
| `/logs` | 2 391 B | 230,3 ms | **206,6 ms** | 23,7 ms |
| `/cloud` | 2 B | 122,6 ms | 101,5 ms | 21,1 ms |
| `/serwery` | 340 B | 85,6 ms | 102,6 ms | brak |

Ciepłe wartości to mediana z dwóch pomiarów w tym samym oknie 60 s. Wcześniejsza runda kontrolna potwierdziła te same rzędy wielkości.

## Wnioski

- Cache 60 s wyraźnie pomaga dla `/stats`, `/info`, `/db` i `/porty`.
- `/logs`, `/domain`, `/cloud` i `/serwery` nie mają istotnego zysku z cache 60 s.
- Największy koszt zimny: `/stats` (~414 ms), potem `/info` (~306 ms) i `/db` (~295 ms).
- Największy koszt ciepły: `/logs` (~207 ms), potem `/domain` (~185 ms).
- Dashboard odświeża `/info` + `/stats` + `/logs`; na zimno dominuje `/stats`, na ciepło `/logs`.
- Widget odświeża `/stats` + `/info`; na zimno dominuje `/stats`, na ciepło są one już szybkie.

## Dashboard w aplikacji (emulator, build debug)

Pomiar logami `DashboardTiming` i OkHttp, ten sam serwer co wyżej:

| Scenariusz | Czas | Co się dzieje |
|---|---:|---|
| Zimny cache, sekcje leniwe wystartowały pierwsze | **10,5–10,7 s** | `/porty`, `/domain`, `/cloud` zajmują 3 sloty tła; `/info`, `/stats`, `/logs` czekają do końca okna 10 s |
| Zimny cache, rdzeń wystartował pierwszy | **~1,1 s** | `/info`, `/stats`, `/logs` zdążą przed sekcjami leniwymi |
| Proces zimny, ale `/info` + `/stats` w `ServerDataStore` | **~10,5 s** | pozostaje `/logs`; również czeka za sekcjami leniwymi |
| Powrót do dashboardu z pamięci aplikacji | bez nowego refreshu | dane z `DashboardMemoryCache`, odszyfrowanie klucza ~0,1–0,5 s |

### Przyczyna

`DashboardScreen` uruchamia `onSectionVisible` dla widocznych kart jeszcze przed zakończeniem
głównego `refresh`. Sekcje `/porty`, `/domain`, `/cloud` są zapytaniami tła. Gdy wystartują przed
`/info` + `/stats` + `/logs`, wyczerpują limit **3 zapytania tła / 10 s na klucz**. Pozostałe
zapytania czekają pełne 10 s — to odpowiada obserwowanym ~9 s ładowania.

`/logs` jest tu szczególnie kosztowne, bo nie korzysta z cache 60 s; w wariancie z ciepłym
`/info` + `/stats` to właśnie ono czeka najdłużej.

### Po zmianie (0.12.25)

- Rdzeń dashboardu startuje przed sekcjami leniwymi.
- **Zimny start rdzenia: ~0,96 s** (wcześniej 10,5–10,7 s) — zysk ~9,5 s, czyli ok. **90%**.
- Ciepły start z pamięci aplikacji: bez nowego refreshu, dane od razu.
- Sekcje leniwe startują po rdzeniu; w pomiarze ich pierwsze zapytania wyszły ~9,4 s później
  z powodu zajętych slotów limitera, ale **nie blokują już dashboardu**.
- Przy ponownym wejściu w tej samej sesji karty pokazują wartości z `DashboardMemoryCache`
  i równolegle odświeżają się z API.
- Na zimnym procesie `/porty`, `/domain` i `/cloud` nie miały trwałego cache — to zostało dodane
  w **0.12.26**: karty pokazują ostatnie wartości z 24 h, a świeże dane dociągają leniwie.

### Po zmianie (0.12.26)

- Trwały cache sekcji działa per serwer; po zimnym starcie karta nie jest pusta, jeśli była
  wcześniej otwierana.
- Przy przełączaniu serwera stare porty/domeny/cloud są czyszczone i zastępowane cache nowego VPS.

### Kierunki dalszej poprawy (do decyzji)

1. Ewentualnie zdjąć `/logs` z głównego refreshu i dociągać je po wejściu karty logów.
2. Ewentualnie oznaczyć rdzeniowe zapytania dashboardu jako priorytetowe w limiterze.

## Poza zakresem

Nie wywoływano mutacji: `/restart`, `/amfetamina`, `/upload`, zmiana `/domain` ani `/exec`.
Ich pomiar wymaga osobnego, jednorazowego serwera testowego i świadomej zgody, bo zmieniają stan.
