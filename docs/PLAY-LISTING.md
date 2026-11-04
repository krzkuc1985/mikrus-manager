# Google Play — treści do skopiowania (1.0.3)

Gotowe do wklejenia w Play Console. Wersja: **1.0.3** (`versionCode 10003`), 30.10.2026.

## Nazwa aplikacji

```
MIKR.US Manager
```

## Krótki opis (≤80 znaków)

**PL**

```
Monitoruj serwery VPS mikr.us: RAM, dysk, obciążenie i widget.
```

**EN**

```
Monitor your mikr.us VPS: RAM, disk, load and a home screen widget.
```

## Pełny opis — PL

```
MIKR.US Manager to nieoficjalna, darmowa aplikacja do monitorowania serwerów VPS mikr.us.

W jednym miejscu zobaczysz:
• RAM, dysk i obciążenie (load average) — także podmontowane dyski i dokupiony /storage,
• procesy zajmujące najwięcej pamięci,
• terminy abonamentu VPS i storage,
• amfetaminę — aktywację, licznik czasu i powiadomienia o wygaśnięciu oraz końcu cooldownu,
• porty, domeny i usługi cloud,
• logi oraz dane dostępowe do baz (za biometrią),
• status hosta VPS — automatyczne wykrycie i powiadomienia o problemach oraz powrocie do normy,
• recykling używanych serwerów po 5 zł.

Dodaj widget na pulpit: RAM, dysk, storage, obciążenie, przycisk amfetaminy i status hosta.
Możesz mieć wiele widgetów, po jednym na serwer, z interwałem 15 lub 30 minut. Widget odświeżysz
też ręcznie przyciskiem ↻, a licznik amfetaminy działa lokalnie, bez dodatkowych zapytań do API.

Aplikacja obsługuje wiele serwerów i kont (klucz API per serwer), synchronizuje dane między
widgetem, listą i dashboardem oraz działa offline na ostatnio pobranych danych.

Prywatność: bez konta, bez reklam, bez analityki. Klucze API są szyfrowane w Android Keystore
i nie opuszczają urządzenia poza zapytaniami do api.mikr.us.

Darmowość: aplikacja jest darmowa. Zawiera dobrowolny link polecający do mikr.us — jego użycie
nie jest wymagane i nie blokuje funkcji. Kupując VPS z tego linku, otrzymujesz +1 miesiąc
abonamentu w ramach programu poleceń mikr.us.

Zastrzeżenie: MIKR.US Manager nie jest oficjalnym produktem mikr.us i nie jest z mikr.us powiązany.
„mikr.us” jest znakiem jego właściciela; aplikacja korzysta wyłącznie z publicznego API.
```

## Full description — EN

```
MIKR.US Manager is an unofficial, free app for monitoring mikr.us VPS servers.

In one place you get:
• RAM, disk and load average — including mounted disks and extra /storage,
• top processes by memory,
• VPS and storage subscription dates,
• amfetamina (turbo) — activation, countdown and notifications about expiry and cooldown,
• ports, domains and cloud services,
• logs and database credentials (behind biometrics),
• VPS host status — automatic detection plus problem/recovery notifications,
• recycling of used servers for 5 PLN.

Add a home screen widget with RAM, disk, storage, load, an amfetamina button and host status.
You can have multiple widgets, one per server, with a 15 or 30 minute interval. You can also refresh
it manually with ↻; the amfetamina countdown updates locally without extra API calls.

The app supports multiple servers and accounts (one API key per server), keeps the widget, list and
dashboard in sync, and works offline on the last fetched data.

Privacy: no account, no ads, no analytics. API keys are encrypted with Android Keystore and never
leave your device except in requests to api.mikr.us.

Free: the app is free. It contains an optional mikr.us referral link — using it is not required and
does not block any feature. Buying a VPS through that link gives you +1 month of subscription as
part of the mikr.us referral programme.

Disclaimer: MIKR.US Manager is not an official mikr.us product and is not affiliated with mikr.us.
“mikr.us” is a trademark of its owner; the app only uses the public API.
```

## What's new (1.0.3)

**PL**

```
<pl-PL>
• Usunięty zbędny komunikat po aktywacji amfetaminy — efekt widać na przycisku i w RAM.
• Widget otwiera dashboard właściwego serwera po każdym kliknięciu.
• Poprawki tłumaczeń i stabilności.
</pl-PL>
<en-US>
• Removed the redundant message after amfetamina activation — the result is visible on the button and in RAM.
• Widgets now open the dashboard of the correct server on every tap.
• Translation and stability fixes.
</en-US>
```

## Metadane

| Pole | Wartość |
| --- | --- |
| Kategoria | Narzędzia |
| Kontakt | kkucharski.dev@gmail.com |
| Polityka prywatności | `https://mikrusmanager.cytr.us/` (po wgraniu `docs/privacy.html`) |
| Cena | Darmowa, bez reklam, bez zakupów w aplikacji |
| Grupa docelowa | 18+ |
| Ocena treści | Everyone / Wszyscy |
| App access | „All functionality is available without special access” |
| Reklamy | Brak |
| Data safety | wg `docs/PLAY-DATA-SAFETY.md` |

## Grafiki (`dist/store/`)

- `icon-play-512.png` — 512×512
- `feature-graphic-1024x500.png` — 1024×500 (EN, real dashboard, „GET 1 MONTH FREE”)
- `1.0.4/pl/` i `1.0.4/en/` — po **7 zrzutów 1080×1920** (24-bit PNG, bez alfa):
  1. `01-serwery` / `01-servers` — lista serwerów ze statusem hosta i stanem amfetaminy
  2. `02-widget` — trzy widgety na tapecie (aktywna amfetamina, cooldown, gotowa)
  3. `03-dashboard-aktywna` / `03-dashboard-active` — dashboard z aktywną amfetaminą
  4. `04-dashboard-cooldown` — dashboard w cooldownie amfetaminy
  5. `05-dodaj-serwer` / `05-add-server` — dodawanie serwera
  6. `06-ustawienia` / `06-settings` — monitorowanie statusu VPS i powiadomienia
  7. `07-recykling` / `07-recycling` — recykling i lista serwerów dostępnych teraz
- Opisy alt: `1.0.4/ALT-TEXT-PL.txt`, `1.0.4/ALT-TEXT-EN.txt`

> Zrzuty 1.0.4 pokazują wyłącznie dane testowe (`srvA/Alfa`, `srvB/Beta`, `srvC/Gamma`).
> Widgety są osadzone na przygotowanej tapecie w trybie debug — bez innych aplikacji i widgetów.

Brief i gotowe prompty do wygenerowania ładniejszej grafiki głównej:
`docs/FEATURE-GRAPHIC-BRIEF.md`.
