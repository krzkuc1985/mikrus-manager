---
name: Mikrus Platform
description: Wiedza o ekosystemie mikr.us — MCP, SSH/WebSSH, komendy vpn/stack, upgrade, domeny, DPA, status; do dodatków i deep-linków w aplikacji
---

# Skill: Ekosystem Mikrusa

Wiedza wykraczająca poza czyste API — użyteczna do ekranów informacyjnych, deep-linków i dodatków.
Wszystkie funkcje poza API są **etapem 2/opcjonalne** i wymagają zgody użytkownika.

## Dostęp do serwera

- **SSH**: pełny root; typowo `ssh root@<srv>.mikr.us -p <port>` (port podany w panelu).
- **WebSSH (przeglądarka)**: `<srv>.mikr.cc` — klient sam konfiguruje połączenie; użytkownik podaje hasło. Świetny deep-link z aplikacji.
- Publiczne IPv4 przez porty przekierowane; własny adres IPv6 (do 7 portów TCP/UDP wg FAQ).

## Komendy platformowe (informacyjnie — aplikacja ich nie wykonuje)

- `vpn` / `vpn help` — kreator WireGuard: instalacja, dodawanie/usuwanie klientów, generowanie kodów QR (Ubuntu/Debian).
- `stack` — pokazuje, co zjada RAM i ogólną kondycję serwera; sugestia upgrade przy złym stanie.
- `domena <port> [domena]` — darmowa subdomena (IPv6) skierowana na port; np. `domena 555`, `domena test.byst.re 1234`.

## Amfetamina (szczegóły)

- Dodaje RAM i znosi limit szybkości zapisu na dysk.
- Czas trwania ~30 min; aktywacja **raz na 6 h**; **nie działa na FROG**.

## Panel (deep-linki)

- Klucz API: `https://mikr.us/panel/?a=api`
- MCP: `https://mikr.us/panel/?a=mcp` (**domyślnie wyłączony**; connector do agentów AI)
- Upgrade planu (samodzielny): `https://mikr.us/panel/?a=upgrade` (proporcjonalne przeliczenie pozostałego abonamentu)
- Umowa DPA: `https://mikr.us/panel/?a=dpa`
- Lista oczekujących polskiego DC: `https://mikr.us/lista/polskiedc`

## Domeny dynamiczne

- `wykr.es` — `srv-port.wykr.es` (np. `stefan123-30123.wykr.es`).
- `mikrus.cloud` — działa po IPv6, dowolne porty; bez portu łączy się z 80 (`srv.mikrus.cloud`).

## Status i społeczność

- Status infrastruktury: `https://status.mikr.us/status/mikrus` (publiczny, bez auth).
- Wiki: `https://wiki.mikr.us/` · Discord · grupa FB · YouTube.

## Cloud

- Usługi cloud są zwracane przez `/cloud` (zestaw usług + statystyki).
- Przykład: N8N-cloud dostępny w wariantach 1024/2048 MB (512 MB wycofane).

## Recykling serwerów (tanie VPS-y po 5 zł)

- Strona: `https://mikr.us/recykling.html` — używane VPS-y, każdy po **5 zł**.
- **Automatyzacja bez scrapingu HTML**: oficjalny plik tekstowy `https://mikr.us/recykling.txt`
  (gdy pusto → „Baza jest aktualnie pusta”). To preferowane źródło dla aplikacji.
- Sprzedaż startuje **codziennie o północy** i zwykle kończy się w kilka minut.
- **Potwierdzony układ danych** (ze strony): `ID serwera | Wersja | Parametry | Pozostało dni`, np.
  `adam123 3.0 2048MB / 25GB 364`, `konrad197 2.1 1024MB / 10GB 94`.
  Parser aplikacji (`RecyclingParser`) toleruje separatory `;`/`|`/tab/spacje i wyciąga id, wersję, RAM, dysk, dni.
- Kupno odbywa się na stronie (Cloudflare Turnstile), więc deep-link do `recykling.html` jest właściwym podejściem.
- Transfery dni abonamentu z serwerów z recyklingu są zablokowane do odnowienia abonamentu (info ze strony).

## Jak to wykorzystać w aplikacji (etap 2/opcjonalnie)

- Ekran „Narzędzia”: skróty do WebSSH, `vpn help`, `stack`, status infrastruktury, upgrade, MCP, DPA.
- Nie duplikuj panelu — dla jednorazowych formalności używaj deep-linku, nie scrapingu.
- Polecenia `vpn`/`stack`/`domena` pokazuj jako **wskazówkę do wykonania przez SSH/WebSSH**, nie jako akcję
  aplikacji — aplikacja nie wysyła dowolnych poleceń (brak `/exec`).
