# Design tokens — zgodność z mikr.us

Wartości wyekstrahowane bezpośrednio z `https://mikr.us/` (inline `:root` oraz `full.0053.css`).
To jest **jedyne źródło prawdy** dla kolorystyki i typografii. Nie dodawaj kolorów spoza tej listy
bez udokumentowania wyjątku.

## Paleta bazowa

| Token | HEX | Zastosowanie |
| --- | --- | --- |
| `bg` | `#0B0C0E` | Tło aplikacji / motyw ciemny |
| `surface` | `#131418` | Karty, arkusze |
| `surface-2` | `#1B1C22` | Karty zagnieżdżone, pola |
| `surface-3` | `#212228` | Podniesione elementy |
| `border` | `#26272E` | Obramowania subtelne |
| `border-strong` | `#34353D` | Obramowania kontrolek |
| `text` | `#E9E9EC` | Tekst podstawowy |
| `text-strong` | `#FFFFFF` | Nagłówki, akcenty tekstowe |
| `muted` | `#9A9AA5` | Tekst pomocniczy, etykiety |
| `primary` | `#EE7225` | Akcent marki / CTA |
| `primary-bright` | `#FF8A3D` | Górny stopień gradientu CTA |
| `primary-deep` | `#B8501A` | Dociśnięty stan CTA |
| `primary-soft` | `rgba(238,114,37,0.12)` | Tło pigułek/eyebrow |
| `primary-line` | `rgba(238,114,37,0.35)` | Obramowanie pigułek |
| `success` | `#21D07A` | Status OK, kropka „live” |
| `success-bright` | `#2EE08C` | Terminal / wykresy |
| `warning` | `#FEBC2E` | Ostrzeżenia, próg |
| `danger` | `#FF4D4D` | Błąd, krytyczny próg |
| `info` | `#6EA8FE` | Informacja |
| `pro-gold` | `#FFC83D` | PRO / aktywna amfetamina — świadomy akcent semantyczny |
| `accent-purple` | `#8B5CF6` | Odznaki AI / n8n |
| `accent-purple-light` | `#A78BFA` | Tekst na fioletowym tle |

Tła tintowane (stany): sukces `#04140C`/`#10201A`, uwaga `#251811`/`#1A0F06`.
Kolory „terminala”: czerwony `#FF5F57`, żółty `#FEBC2E`, zielony `#28C840`.

## Gradient i promienie

- Przycisk główny: `linear-gradient(180deg, #FF8A3D, #EE7225)`, tekst biały.
- Promień przycisków: `12dp`, pigułek/eyebrow: `100dp`, kart: `14–16dp`.
- Cień: minimalny; głębia budowana tłem i obramowaniem, nie cieniem.

## Typografia

- Rodzina: **Inter** (400/500/600/700/800). Na Androidzie dołącz `inter-*.ttf` lub użyj
  `res/font/inter.xml` z Google Fonts; fallback `sans-serif`.
- Nagłówki: waga 700, ujemny letter-spacing (`-0.03em` do `-0.04em`), ciasna interlinia (`1.05`).
- Treść: 16sp, interlinia `1.6`, letter-spacing `-0.01em`.
- Etykiety/eyebrow: 12.5sp, uppercase, letter-spacing `+0.06em`, kolor `primary-bright`.

## Mapowanie na Material 3 (ColorScheme dark)

| Rola M3 | Token |
| --- | --- |
| `background` / `surface` | `bg` / `surface` |
| `surfaceVariant` | `surface-2` |
| `outline` / `outlineVariant` | `border-strong` / `border` |
| `onBackground` / `onSurface` | `text` |
| `onSurfaceVariant` | `muted` |
| `primary` / `onPrimary` | `primary` / `#FFFFFF` |
| `secondary` | `primary-bright` |
| `tertiary` | `accent-purple` |
| `error` | `danger` |

Motyw: **dark-first** (aplikacja domyślnie ciemna, jak strona). Opcjonalny jasny wariant dozwolony tylko
jako dodatek i musi pozostać spójny wizualnie (akcent pomarańczowy).

## Zasady UI

- CTA: pomarańczowy przycisk z gradientem; akcje drugorzędne — „ghost” (`surface` + `border-strong`).
- Statusy serwera: zielony = działa, żółty = ostrzeżenie/próg, czerwony = krytyczny/offline.
- Paski postępu CPU/RAM/dysk: wypełnienie kolorem zależnym od progu (zielony → pomarańczowy → czerwony),
  tło `surface-2`, wysokość 6–8dp, mocno zaokrąglone.
- Ikony: styl liniowy, stroke ~2dp, zaokrąglone końce (spójne z SVG na stronie).
