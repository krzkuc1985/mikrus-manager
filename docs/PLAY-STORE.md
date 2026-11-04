# Google Play — opis sklepu (PL/EN)

Dokument do skopiowania do Play Console. Stan na **1.0.3** (2026-10-30).

> **Skrót:** gotowe teksty (krótki/pełny opis, What's new, metadane) są w `docs/PLAY-LISTING.md`,
a brief i prompty do grafiki głównej w `docs/FEATURE-GRAPHIC-BRIEF.md`.

## Metadane

| Pole | Wartość |
| --- | --- |
| Nazwa | **MIKR.US Manager** |
| Pakiet | `dev.kkucharski.mikrusmanager` |
| Kategoria | Narzędzia (Tools) |
| Kontakt | `kkucharski.dev@gmail.com` |
| Polityka prywatności | **Treść gotowa:** `../privacy.md` (Markdown, PL + EN). Publiczny URL i sposób hostingu — **do ustalenia**; po publikacji wpisz URL w Play i Data safety |
| Cena | Darmowa, obecnie bez reklam, bez zakupów w aplikacji |
| Grupa docelowa | Użytkownicy VPS (aplikacja nie jest kierowana do dzieci; treści nie są niedozwolone dla dzieci) |
| Ocena treści | Wszyscy (brak treści wrażliwych, brak UGC) |

## Krótki opis (≤80 znaków)

**PL:** Monitoruj serwery VPS mikr.us: RAM, dysk, obciążenie i widget.

**EN:** Monitor your mikr.us VPS: RAM, disk, load and a home screen widget.

## Pełny opis — PL

**MIKR.US Manager** to nieoficjalna, darmowa aplikacja do monitorowania serwerów VPS **mikr.us**.

W jednym miejscu zobaczysz:

- **RAM, dysk i obciążenie** (load average) — także podmontowane dyski i dokupiony `/storage`,
- **procesy** zajmujące najwięcej pamięci,
- **abonament** VPS i storage,
- **amfetaminę** — aktywację, cooldown i powiadomienia,
- **porty, domeny i usługi cloud**,
- **logi** i **dane dostępowe do baz** (za biometrią),
- **status hosta VPS** — automatyczne wykrycie i powiadomienia o problemach oraz powrocie do normy,
- **recykling** używanych serwerów po 5 zł.

Dodaj **widget na pulpit** — RAM, dysk, storage, obciążenie, przycisk amfetaminy i status hosta.
Możesz mieć wiele widgetów, po jednym na serwer, z interwałem 15 lub 30 minut. Widget odświeżasz też
ręcznie przyciskiem ↻, a licznik amfetaminy działa lokalnie bez dodatkowych zapytań do API.

Aplikacja obsługuje **wiele serwerów i kont** (klucz API per serwer), synchronizuje dane między widgetem,
listą i dashboardem oraz działa offline na ostatnio pobranych danych.

**Prywatność:** bez konta, obecnie bez reklam, bez analityki. Klucze API są szyfrowane w Android Keystore
i nigdy nie opuszczają urządzenia poza zapytaniami do `api.mikr.us`.

**Darmowość:** aplikacja jest darmowa. Zawiera dobrowolny link polecający do mikr.us — jego użycie
nie jest wymagane i nie blokuje funkcji.

**Zastrzeżenie:** MIKR.US Manager nie jest oficjalnym produktem mikr.us i nie jest z mikr.us powiązany.
„mikr.us” jest znakiem jego właściciela; aplikacja tylko korzysta z publicznego API.

## Full description — EN

**MIKR.US Manager** is an unofficial, free app for monitoring **mikr.us** VPS servers.

In one place you get:

- **RAM, disk and load average** — including mounted disks and extra `/storage`,
- **top processes** by memory,
- **VPS and storage subscription** dates,
- **amfetamina** (turbo) — activation, cooldown and notifications,
- **ports, domains and cloud services**,
- **logs** and **database credentials** (behind biometrics),
- **VPS host status** — automatic detection plus problem/recovery notifications,
- **recycling** of used servers for 5 PLN.

Add a **home screen widget** with RAM, disk, storage, load, an amfetamina button and host status.
You can have multiple widgets, one per server, with a 15 or 30 minute interval. You can also refresh
it manually with ↻; the amfetamina countdown updates locally without extra API calls.

The app supports **multiple servers and accounts** (one API key per server), keeps the widget, list and
dashboard in sync, and works offline on the last fetched data.

**Privacy:** no account, currently no ads, no analytics. API keys are encrypted with Android Keystore and never leave
your device except in requests to `api.mikr.us`.

**Free:** the app is free. It contains an optional mikr.us referral link — using it is not required and does
not block any feature.

**Disclaimer:** MIKR.US Manager is not an official mikr.us product and is not affiliated with mikr.us.
“mikr.us” is a trademark of its owner; the app only uses the public API.

## Materiały graficzne (gotowe w `dist/store/`)

Wszystko poniżej przygotowano lokalnie z builda release **1.0.4** i **nie jest commitowane**
(`dist/` jest w `.gitignore`). Wgrywa się to bezpośrednio do Play Console.

| Plik | Wymóg Play | Rozmiar |
| --- | --- | --- |
| `icon-play-512.png` | ikona 512×512, PNG 32-bit | 512×512 |
| `feature-graphic-1024x500.png` | grafika promocyjna 1024×500 | 1024×500 |
| `1.0.4/pl/*.png` i `1.0.4/en/*.png` | 7 zrzutów telefonu 9:16 na język | 1080×1920 |

Zestaw 1.0.4 (PL i EN, te same ekrany): lista serwerów ze statusem hosta i amfetaminą, trzy widgety
na tapecie, dashboard z aktywną amfetaminą, dashboard w cooldownie, dodawanie serwera, ustawienia
monitorowania statusu i recykling z listą dostępnych serwerów. Zrzuty są **24-bit PNG bez kanału alfa**, przycięte do 1080×1920, i pokazują
wyłącznie dane testowe (`srvA/Alfa`, `srvB/Beta`, `srvC/Gamma`). Widgety są osadzone na przygotowanej
tapecie w trybie debug — bez innych aplikacji i widgetów.

Alt texty: `1.0.4/ALT-TEXT-PL.txt`, `1.0.4/ALT-TEXT-EN.txt`.
Kolejność w Play: lista serwerów → widget → dashboard (aktywna) → dashboard (cooldown) → dodawanie
serwera → ustawienia → recykling.

**Jak odtworzyć zrzuty:** ustaw język aplikacji na polski albo angielski
(`adb shell cmd locale set-app-locales dev.kkucharski.mikrusmanager --locales pl` / `en`),
włącz tryb ciemny (`cmd uimode night yes`) i zrób `adb exec-out screencap -p > plik.png` przy
rozdzielczości 1080×1920. Na zrzutach nie ma kluczy API — widoczne są tylko testowe nazwy serwerów
i metryki.

## App access (dostęp dla recenzenta)

Aplikacja **nie ma logowania ani konta**. Pełne monitorowanie wymaga klucza API mikr.us
(przycisk „Dodaj serwer” → nazwa `srv…` + klucz). Bez klucza działają: lista (pusta), recykling,
ustawienia i polityka prywatności — recenzent może więc ocenić UI bez danych.

W Play Console w „App access” wybierz **„All functionality is available without special access”**
i w komentarzu napisz: *„No account. To see live data, add any mikr.us server name (srv…) and its
API key from https://mikr.us/panel/?a=api. Without a key the app opens fully and shows empty states.”*

## Ocena treści (content rating)

- Przemoc, seks, narkotyki, hazard, wulgaryzmy: **brak**.
- Treści generowane przez użytkownika / czat: **brak**.
- Zakupy cyfrowe: **brak**. Reklamy: **brak**.
- Udostępnianie lokalizacji: **brak**.
- Wynik: **Everyone / Wszyscy** (narzędzia, nie kierowana do dzieci).

## Grupa docelowa

- Wiek: **18+** (narzędzie dla administratorów VPS; nie jest kierowane do dzieci).
- Nie należy wybierać programu „Designed for Families”.

## Polityka prywatności — hosting

Gotowy plik: **`docs/privacy.html`** (ciemna strona, PL+EN, nawigacja „Polski / English / ↑ Góra”,
bez zewnętrznych zasobów). Po każdej zmianie `privacy.md` wygeneruj go ponownie:

```bash
python tools/make_privacy_html.py
```

Opublikuj go pod stałym HTTPS, np.:

1. GitHub Pages: wrzuć `privacy.html` do gałęzi `gh-pages` (albo `docs/` z włączonym Pages)
   → URL w postaci `https://<konto>.github.io/<repo>/privacy.html`.
2. Dowolny statyczny hosting (Cloudflare Pages, Netlify) — wgraj pojedynczy plik.

Potem wpisz ten URL w Play Console („Privacy policy”) i w `docs/PLAY-DATA-SAFETY.md`.
**Ten sam tekst** jest w aplikacji (Ustawienia → Polityka prywatności), wersja **1.4** (29.10.2026).

## Notatki do wydania

- Wersja: **1.0.3**, `versionCode 10003`; AAB: `dist/mikrus-manager-1.0.1.aab`.
- „What's new” (PL, ≤500 znaków): patrz `CHANGELOG.md` → 1.0.1 (amfetamina: uczciwy wynik
  aktywacji, komunikat gdy panel nie potwierdzi; reszta jak 1.0.0).
- Historia: `CHANGELOG.md`; wersjonowanie: `docs/VERSIONING.md`.
- Przed wysłaniem: `bundleRelease` → AAB, Play App Signing, test zamknięty (internal testing),
  sprawdzenie Data safety i polityki prywatności (URL), zrzuty i grafika z `dist/store/`.
