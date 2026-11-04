---
name: Mikrus Referral
description: Ekran linku polecającego, darmowość aplikacji i etyczne zasady promowania linku https://mikr.us/?r=mikrusmanager
---

# Skill: Link polecający i darmowość

## Kontekst biznesowy

- Aplikacja jest **darmowa**. Autor nie pobiera opłat i nie sprzedaje niczego w aplikacji.
- Jedynym „podziękowaniem” jest ruch i ewentualne zakupy z linku polecającego:
  **`https://mikr.us/?r=mikrusmanager`**.
- Nie ma przymusu, progu ani blokady funkcji. Użytkownik może w ogóle nie korzystać z linku.

## Wymagania UI

- Ekran „Zaproś znajomych” dostępny z menu głównego i ustawień.
- Zawiera:
  - krótkie wyjaśnienie: „Aplikacja jest darmowa. Jeśli kupisz serwer Mikrusa z mojego linku, dostaniesz
    dodatkowy miesiąc gratis, a ja — dodatkowe miesiące na rozwój projektu.”
  - pełny link widoczny i kopiowalny (przycisk „Kopiuj link”).
  - przycisk „Udostępnij” (systemowy share sheet).
  - opcjonalnie kod QR wygenerowany lokalnie (bez wysyłania danych).
  - przycisk otwarcia linku w przeglądarce.
- Link zdefiniuj jako stałą w jednym miejscu (np. `ReferralConfig.LINK`), aby łatwo go zmienić.

## Zasady etyczne (twarde)

- **Żadnych dark patterns**: nie blokuj funkcji, nie ukrywaj „pomiń”, nie nękaj powiadomieniami o poleceniach.
- **Żadnego spamu**: nie generuj treści do wysyłania masowego; nie ułatwiaj wklejania na losowe grupy.
  Wspominaj, że promowanie musi być zgodne z zasadami miejsca, w którym się je publikuje.
- **Jawna informacja**: użytkownik ma wiedzieć, że to link polecający i że autor może odnieść korzyść.
- **Ton komunikacji**: eksponuj korzyść użytkownika (**+1 miesiąc**) i „zyskujemy oboje”. Nie wypisuj, że
  polecający zyskuje więcej („ja +2”) — to zniechęca („skoro on dostaje więcej, to nie kliknę”). Fakt, że to link
  polecający i autor odnosi korzyść, nadal jest jawny.
- **Zgodność z regulaminem mikr.us**: program poleceń jest oficjalny — **polecający dostaje 2 miesiące,
  polecony 1 miesiąc** abonamentu (potwierdzone 2026-10-17). Nie obiecuj kwot ani gwarancji.
- **Google Play**: przed publikacją zweryfikuj politykę dotyczącą programów poleceń i ujawnij charakter linku
  w opisie sklepu, jeśli to wymagane.

## Teksty (przykładowe, polskie)

- Tytuł: „Zaproś znajomych”
- Opis: „MIKR.US Manager jest darmowy. Kupując serwer VPS z mojego linku, wspierasz rozwój aplikacji —
  nie płacisz za to nic ponad standardową cenę, a możesz zyskać dodatkowy miesiąc.”
- Zastrzeżenie: „Korzystanie z linku jest całkowicie dobrowolne.”

## Czego nie robić

- Nie twierdź, że aplikacja jest oficjalnym produktem mikr.us.
- Nie oferuj korzyści w aplikacji warunkowanych użyciem linku (to już nie byłoby dobrowolne wsparcie).
