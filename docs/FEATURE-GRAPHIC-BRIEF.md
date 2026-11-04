# Grafika promocyjna 1024×500 — brief + prompty dla AI

Dokument dla drugiego AI / grafika. Cel: **ładniejsza grafika główna (feature graphic)** do Google Play
dla aplikacji **MIKR.US Manager**. Wszystkie teksty po **angielsku**. Nie wolno wymyślać interfejsu —
na grafice ma być **prawdziwy zrzut aplikacji** (`dist/store/1.0.4/pl/03-dashboard-aktywna.png`).

## 1. Specyfikacja techniczna

| Parametr | Wartość |
| --- | --- |
| Format | PNG, RGB (bez przezroczystości) |
| Rozmiar | **1024×500 px** |
| Bezpieczny margines | 56 px z każdej strony (Play może przyciąć krawędzie) |
| Maks. rozmiar pliku | 1 MB |
| Tekst | tylko angielski, minimum 22 px, bez cienkich wag |
| Logo | nie używaj logo mikr.us; dopuszczalny znak aplikacji (pomarańczowe „M”) |
| Zrzut | prawdziwy dashboard w ramce telefonu, bez przerabiania UI |

## 2. Paleta i typografia (z aplikacji)

| Rola | HEX |
| --- | --- |
| Tło | `#0B0C0E` |
| Karta / panel | `#131418` |
| Obramowanie | `#26272E` |
| Akcent (marka) | `#EE7225` |
| Sukces / online | `#3BC46A` |
| Tekst główny | `#FFFFFF` |
| Tekst pomocniczy | `#C9C9D2` |
| Tekst wyciszony | `#8F8F9A` |

Typografia: **Inter** (ExtraBold nagłówki, Medium/SemiBold reszta). Pliki: `app/src/main/res/font/`.

## 3. Treść obowiązkowa

- **Nagłówek:** `MIKR.US Manager`
- **Podtytuł:** `Your mikr.us VPS at a glance`
- **Badge (wyróżniony):** `GET 1 MONTH FREE`
- **Trzy punkty:**
  - `Monitor RAM, disk and load`
  - `Home screen widget with one-tap boost`
  - `Many servers, encrypted keys`
- **Stopka:** `Buy via the app · No account · No ads`
- **Prawa strona:** prawdziwy zrzut dashboardu (plik `1.0.4/pl/03-dashboard-aktywna.png`), przycięty do
  proporcji ~0.8, w zaokrąglonej ramce telefonu, delikatny cień.

## 4. Kierunek artystyczny

- Ciemne, „premium”, spójne z aplikacją: czarne tło, delikatna pomarańczowa poświata po prawej,
  subtelne koncentryczne pierścienie w tle (nawiązanie do pierścieni RAM/dysku).
- Dużo oddechu po lewej, tekst wyrównany do lewej, hierarchia: nagłówek → podtytuł → punkty → badge.
- Bez stockowych zdjęć, bez ludzi, bez tęczowych gradientów, bez „AI-glare”.
- Badge ma być jedynym elementem w pełnym pomarańczu (tło 20–25% + obrys), żeby nie konkurował
  z przyciskiem na zrzucie.

## 5. Czego unikać

- ❌ Wymyślonego UI, fałszywych wykresów, „mockowanych” liczb.
- ❌ Logo mikr.us, imitacji oficjalnej aplikacji, sugerowania afiliacji.
- ❌ Tekstu mniejszego niż 22 px i cienkich fontów.
- ❌ Emoji (poza ewentualnym 🐸 na zrzucie).
- ❌ Napisów „Download now”, „#1 app” itp. (Play nie lubi obietnic).

## 6. Gotowe prompty

### A) Midjourney / DALL·E — samo tło (potem dograć tekst i zrzut)

```
Premium dark app store banner background, 1024x500, near-black #0B0C0E base with a subtle warm
orange glow (#EE7225) in the right third, faint concentric thin rings suggesting dashboard gauges,
very subtle noise texture, cinematic soft light, lots of empty space on the left for typography,
minimal, elegant, no text, no logos, no devices, no people. Flat graphic design, 4k, clean.
--ar 1024:500 --style raw
```

### B) Ideogram / Recraft — grafika z tekstem (najbliżej finalnej)

```
App store feature graphic 1024x500, dark premium UI style. Background #0B0C0E with a soft orange
radial glow on the right and thin concentric rings. Left aligned white Inter ExtraBold headline
"MIKR.US Manager", below it grey subtitle "Your mikr.us VPS at a glance", then three small bullet
lines: "Monitor RAM, disk and load", "Home screen widget with one-tap boost", "Many servers,
encrypted keys". Under them a rounded outline badge with orange text "GET 1 MONTH FREE". Bottom
small grey line "Buy via the app · No account · No ads". On the right, a rounded phone frame
containing a real dark monitoring dashboard (leave this area empty — it will be replaced with a
real screenshot). Palette: #0B0C0E, #131418, #EE7225, #3BC46A, white. Minimal, high-end, high
contrast, no stock photos.
```

### C) Brief do Figmy / Photoshopa (jeśli AI nie utrzyma tekstu)

1. Tło 1024×500 `#0B0C0E` + radialny gradient `#EE7225` (8–12% krycia) w prawym górnym rogu.
2. 3 cienkie okręgi (1.5 px, `#EE7225` 12–16%) wyśrodkowane za telefonem.
3. Lewa kolumna od x=56: nagłówek 48 px Inter ExtraBold, podtytuł 20 px, punkty 15 px (kropka 6 px
   `#EE7225`), badge 32 px wys. z obrysem `#EE7225`.
4. Prawa kolumna: ramka 372×456 (r=34), cień 0/10/30 rgba(0,0,0,.35), w środku
   `1.0.4/pl/03-dashboard-aktywna.png` przycięty do 348×432 (r=26).
5. Eksport PNG 1024×500, sprawdź czytelność po zmniejszeniu do 30%.

## 7. Pliki referencyjne

- `dist/store/1.0.4/pl/03-dashboard-aktywna.png` — zrzut do wklejenia w ramkę,
- `dist/store/icon-play-512.png` — ikona (znak „M”),
- `dist/store/feature-graphic-1024x500.png` — obecna wersja (dobry układ, do podniesienia jakości),
- `docs/DESIGN-TOKENS.md` — pełne tokeny marki.

## 8. Kryteria akceptacji

- [ ] 1024×500 PNG < 1 MB, tekst czytelny przy 30% skali.
- [ ] Wszystkie teksty po angielsku, bez literówek.
- [ ] Zrzut w ramce to prawdziwy dashboard (bez przeróbek UI).
- [ ] Widoczne `MIKR.US Manager` i `GET 1 MONTH FREE`.
- [ ] Brak logo mikr.us i sugestii, że aplikacja jest oficjalna.
