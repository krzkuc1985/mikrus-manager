# Bruno — status MIKR.US

Kolekcja do ręcznego sprawdzenia publicznego statusu:

- **RSS — awarie infrastruktury**: `GET https://status.mikr.us/rss`
- **API — lista statusów**: `GET https://status.mikr.us/api/list`

## Otwarcie

W Bruno: **File → Open Collection** → wskaż katalog `bruno/status`.
Wybierz środowisko **Production** (zmienna `statusBase`).

## Ważne

- RSS jest **pusty, gdy nie ma awarii** — to poprawne zachowanie; `<item>` pojawiają się tylko przy zdarzeniach.
- Odpowiedź RSS ma `Content-Type: application/rss+xml; charset=UTF-8` i cache `max-age=30`.
- API statusu ma `Cache-Control: max-age=10`; nie ma sensu odpytywać częściej niż co kilka minut.
- RSS nie jest obecnie używany przez aplikację; służy do testów/monitoringu.
