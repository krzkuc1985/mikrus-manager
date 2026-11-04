---
name: Mikrus Extended Web
description: ETAP 2 — funkcje spoza API przez analizę panelu WWW mikr.us, z sesją, throttlingiem i zgodnością z regulaminem
---

# Skill: Rozszerzone funkcje przez panel WWW (ETAP 2)

> **Status: NIEAKTYWNY.** Etap 1 jest ukończony, ale etap 2 nie został rozpoczęty i wymaga jawnej
> decyzji autora. Nie implementuj tych funkcji bez polecenia.

> **Warunek wejścia**: ukończony i stabilny etap 1. Funkcja **opt-in**, jawnie włączana przez użytkownika,
> z ostrzeżeniem i zgodą. API pozostaje podstawą — scraping to ostateczność.

Cel: udostępnić w aplikacji funkcje, których **nie ma w API** (reinstalacja, hasło roota itd.), przez analizę
formularzy panelu `https://mikr.us/panel/`. Nie zastępuj tym API.

## Zasady bezpieczeństwa i zgodności

- **Regulamin**: przed implementacją sprawdź regulamin mikr.us i `robots.txt`; nie obchodź zabezpieczeń.
- **Throttling**: minimalne odstępy między requestami, brak równoległego „młócenia” panelu; respektuj cache i limity.
- **Opt-in**: funkcja ukryta za ustawieniem „Funkcje eksperymentalne (poza API)”; wyłączenie = brak requestów do panelu.
- **Sekrety**: dane logowania/hasła trzymaj w Keystore, nie loguj, nie wysyłaj nigdzie poza `mikr.us`.
- **Odporność**: jeśli struktura panelu się zmieni, funkcja ma się wyłączyć z czytelnym komunikatem, nie sypać błędami.
- **Preferuj deep-link**: jeśli akcja jest jednorazowa (DPA, MCP, upgrade), otwórz panel w przeglądarce/WebView zamiast scrapować.

## Kandydaci (potwierdzić, co realnie jest poza API)

- Reinstalacja systemu (Ubuntu/Debian/Rocky/Alpine/CentOS/Oracle) z ostrzeżeniem o utracie danych.
- Zmiana hasła roota.
- Zarządzanie subdomenami w panelu (jeśli nie wystarcza `/domain`).
- Aktywacja MCP (`?a=mcp`).
- Podsumowanie abonamentu/upgrade (deep-link + ewentualny odczyt ceny).
- Zarządzanie miejscami backupu (strych) / portami, o ile nie są dostępne z API.

## Podejście techniczne

1. **Rozpoznanie**: ręcznie przez przeglądarkę/DOM udokumentuj dla każdej akcji:
   URL, metodę, pola formularza, wymagane nagłówki, tokeny CSRF, komunikat sukcesu/błędu.
   Zapisz w `references/panel-<funkcja>.md`.
2. **Sesja**: użyj `WebView` do logowania i przechwytywania cookies (CookieManager) albo poproś użytkownika o sesję.
   Nigdy nie hardkoduj danych logowania.
3. **Warstwa klienta**: osobny `PanelApi`/`PanelScraper` z parserem HTML (Jsoup), oddzielony od `MikrusApi`.
4. **Mapowanie na domenę**: te same modele/usecase co etap 1, aby UI nie wiedziało, skąd dane.
5. **Testy**: fixtures HTML (`references/fixtures/`), testy parsera; test „panel się zmienił → kontrolowany błąd”.
6. **Rollout**: feature flag, domyślnie off; osobny ekran informujący o ryzyku.

## Kryteria akceptacji

1. Użytkownik świadomie włącza funkcje poza API; bez zgody zero requestów do panelu.
2. Co najmniej jedna realna funkcja działa (np. odczyt stanu konta) i jest pokryta testem parsera.
3. Zmiana struktury HTML nie crashuje aplikacji — pojawia się komunikat „funkcja tymczasowo niedostępna”.
4. Dokumentacja w `references/` opisuje selektory i sposób ich aktualizacji.

## Antywzorce

- Scrapowanie danych, które są dostępne w API (dublowanie, ryzyko).
- Automatyczne mutacje (reinstalacja/hasło) bez wyraźnego potwierdzenia i ostrzeżenia.
- Zależność krytycznej funkcji od scrapingu bez fallbacku do API/deep-linku.
