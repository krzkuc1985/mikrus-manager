---
name: Mikrus Brand
description: Zgodność wizualna ze stroną mikr.us — kolory, typografia, komponenty i mapowanie na Material 3 w Jetpack Compose
---

# Skill: Brand i UI

Pełne wartości: `docs/DESIGN-TOKENS.md`. Ten skill pokazuje, **jak je zastosować w Compose**.

## Motyw (ciemny)

```kotlin
val MikrusOrange = Color(0xFFEE7225)
val MikrusOrangeBright = Color(0xFFFF8A3D)
val MikrusBg = Color(0xFF0B0C0E)
val MikrusSurface = Color(0xFF131418)
val MikrusSurface2 = Color(0xFF1B1C22)
val MikrusBorder = Color(0xFF26272E)
val MikrusText = Color(0xFFE9E9EC)
val MikrusMuted = Color(0xFF9A9AA5)
val MikrusSuccess = Color(0xFF21D07A)
val MikrusWarning = Color(0xFFFEBC2E)
val MikrusDanger = Color(0xFFFF4D4D)

private val DarkColors = darkColorScheme(
    primary = MikrusOrange,
    onPrimary = Color.White,
    secondary = MikrusOrangeBright,
    background = MikrusBg,
    onBackground = MikrusText,
    surface = MikrusSurface,
    onSurface = MikrusText,
    surfaceVariant = MikrusSurface2,
    onSurfaceVariant = MikrusMuted,
    outline = Color(0xFF34353D),
    outlineVariant = MikrusBorder,
    error = MikrusDanger,
)
```

- Aplikacja startuje w trybie ciemnym (jak strona). Nie wymuszaj jasnego.
- Tło `#0B0C0E`, karty `#131418` z obramowaniem `#26272E`; głębia bez ciężkich cieni.

## Typografia

- Dołącz **Inter** (`res/font/inter_regular.xml` itd. lub Google Fonts Downloadable Fonts).
- Nagłówki: `FontWeight.Bold`, `letterSpacing = (-0.03).em`, `lineHeight` ~1.1×.
- Treść: `Typography.bodyLarge` 16sp, interlinia ~1.6×.
- Etykieta „eyebrow” (pigułka nad nagłówkiem): 12.5sp, uppercase, `letterSpacing +0.06em`, `color = MikrusOrangeBright`,
  tło `MikrusOrange.copy(alpha = 0.12f)`, obramowanie `MikrusOrange.copy(alpha = 0.35f)`, radius `100.dp`.

## Komponenty

- **PrimaryButton**: `Brush.verticalGradient(listOf(MikrusOrangeBright, MikrusOrange))`, biały tekst, radius `12.dp`.
- **GhostButton**: tło `white.copy(alpha=0.03f)`, obramowanie `outline`, tekst `MikrusText`.
- **StatCard**: `surface`, obramowanie `border`, radius `16.dp`, tytuł + duża wartość + pasek.
- **ResourceBar(percent)**: tło `surface-2`, wypełnienie zależne od progu:
  `<60% → success`, `60–85% → warning`, `>85% → danger`; wysokość 6–8.dp, mocno zaokrąglone.
- **StatusDot**: zielony (`success`) = działa; żółty = ostrzeżenie; czerwony = krytyczny/offline.
- **Ikony**: liniowe, stroke ~2.dp, zaokrąglone końce (spójne z SVG na stronie).

## Zasady spójności

- Nie wprowadzaj nowych akcentów poza paletą (wyjątek: `accent-purple` dla funkcji AI/n8n).
- CTA na ekranie = jeden wyraźny pomarańczowy przycisk; reszta akcji „ghost”.
- Puste stany: krótki tekst + jedna akcja (np. „Dodaj serwer”), w stylu marki.
- Ekran „O aplikacji”: wyraźne zastrzeżenie, że aplikacja jest **nieoficjalna** i niezwiązana z mikr.us.
