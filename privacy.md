# MIKR.US Manager — Privacy Policy / Polityka prywatności

**Wersja dokumentu / Document version:** 1.6
**Data / Date:** 4 listopada 2026 / 4 November 2026
**Aplikacja / App:** MIKR.US Manager (`dev.kkucharski.mikrusmanager`)  
**Deweloper / Developer:** Krzysztof Kucharski · kkucharski.dev@gmail.com

To jest publiczna polityka prywatności aplikacji **MIKR.US Manager**.  
This is the public privacy policy of the **MIKR.US Manager** app.

---

## Polski

### 1. Administrator i kontakt

Aplikacja **MIKR.US Manager** jest rozwijana przez **Krzysztofa Kucharskiego**.
Kontakt: **kkucharski.dev@gmail.com**.

Aplikacja jest **nieoficjalna** i nie jest powiązana z mikr.us.

### 2. Jakie dane są przetwarzane

Aplikacja **nie zakłada konta, nie zbiera danych osobowych, nie używa analityki ani telemetrii**.
**Obecnie nie wyświetla też reklam.** Dane nie są wysyłane do dewelopera. Aplikacja nie wysyła
raportów awarii i nie prowadzi zdalnej diagnostyki.

Lokalnie na urządzeniu przechowywane są:

- **klucze API do mikr.us** — w `EncryptedSharedPreferences`, szyfrowane kluczem z Android Keystore;
- **profile serwerów** (nazwa, alias, identyfikator, kolejność, aktywny profil);
- **ostatnie dane serwerów** (RAM, dysk, obciążenie, stan amfetaminy, termin wygaśnięcia) — do szybkiego
  podglądu i pracy offline;
- **odciski (skróty SHA-256) kluczy API** przy zapisanych danych serwerów — pozwalają przypisać dane
  do właściwego profilu bez przechowywania samego klucza; z odcisku nie da się odtworzyć klucza;
- **sekcje sieciowe** — porty, domeny i usługi w chmurze przypisane do profilu;
- **mapowanie serwerów VPS na hosty statusu** i ostatni odczyt statusu infrastruktury — do wyświetlania
  i powiadomień;
- **konfiguracja widgetów** (przypisany profil i serwer, interwał, wybrane wskaźniki, sposób wyświetlania nazwy: `server_id`/`server_name`) oraz ich ostatnie
  migawki (nazwa serwera, RAM, dysk, obciążenie, stan amfetaminy, status hosta);
- **ustawienia aplikacji, pulpitu i podpowiedzi** oraz lokalne znaczniki (np. przeczytane oferty
  recyklingu, czas aktywacji amfetaminy).

Dane dostępowe do baz (`/db`) **nie są zapisywane trwale** — są pokazywane po biometrii i po zamknięciu
okna nie są już wyświetlane. Mogą pozostać w pamięci procesu do 60 s jako cache odpowiedzi API
i znikają po zamknięciu aplikacji.

W systemowym logu Androida mogą pojawić się techniczne komunikaty (np. nazwa serwera przy odświeżaniu
widgetu). Nie zawierają klucza API i nie są nigdzie przesyłane.

### 3. Połączenia sieciowe

Aplikacja sama łączy się tylko z:

- `https://api.mikr.us/` — oficjalne API mikr.us (klucz API w nagłówku `Authorization`, nazwa serwera w żądaniu);
- `https://mikr.us/recykling.txt` — publiczna lista serwerów w recyklingu;
- `https://status.mikr.us/api/list` — publiczny status hostów i usług (bez klucza API), odpytywany
  cyklicznie, gdy włączysz monitorowanie statusu;
- `http://<srv>.mikrus.xyz/` — jednorazowe sprawdzenie przekierowania do hosta (np. `srv43`) przy dodaniu
  serwera lub odświeżeniu listy; tylko VPS, bez klucza API. Frog nie jest sprawdzany.

Każde połączenie sieciowe niesie ze sobą standardowe dane techniczne (adres IP, nagłówki HTTP,
w tym `User-Agent`). Wynikają one z samej komunikacji i obsługują je dostawcy wymienionych usług.

Linki otwierane w przeglądarce (poza aplikacją) prowadzą do:

- stron mikr.us: link polecający, strona recyklingu, panel API, strona statusu i wiki;
- strony serwera `https://<srv>.mikrus.cc/` (WebSSH) oraz przypisanych domen `https://<domena>`
  — tylko po Twoim kliknięciu.

Dostawcą usług mikr.us jest **mikr.us** — obowiązuje jego polityka prywatności. Aplikacja nie pośredniczy w płatnościach.

### 4. Uprawnienia

- **Internet** — pobieranie danych z API.
- **Powiadomienia** (opcjonalne) — amfetamina, recykling, status VPS.
- **Alarmy** (niedokładne; system może je przesunąć w trybie oszczędzania baterii) — odświeżanie widgetu 15/30 min
  oraz lokalny licznik amfetaminy.
- **Uruchomienie po restarcie** — ponowne zaplanowanie widgetu.
- **Biometria** — odsłonięcie danych baz i potwierdzenie restartu; dane biometryczne zostają w systemie.

### 5. Udostępnianie, sprzedaż i kopia zapasowa

**Nie sprzedajemy, nie udostępniamy i nie przekazujemy danych** podmiotom trzecim.
Aplikacja nie zawiera SDK analitycznych ani żadnych zewnętrznych SDK reklamowych czy społecznościowych.
**Obecnie nie wyświetla reklam**; jeśli w przyszłości wprowadzimy reklamy (np. małe banery),
zaktualizujemy tę politykę przed ich uruchomieniem i wskażemy dostawcę oraz zakres ewentualnych danych.

Dane trafiają wyłącznie do usług niezbędnych do działania aplikacji: `api.mikr.us` (wykonywanie zapytań
o Twoje serwery) oraz publicznych plików `mikr.us` / `status.mikr.us` (bez klucza API).

**Kopia zapasowa Androida:** jeśli masz ją włączoną, system może zapisać w kopii w chmurze dostawcy
(np. Google) dane aplikacji, które nie są sekretami — listę profili (bez kluczy), ustawienia i cache.
**Klucze API są z kopii wykluczone.** Po przywróceniu kopii na innym urządzeniu klucze trzeba wpisać ponownie.

Aplikacja jest dystrybuowana przez **Google Play**. Sam sklep może zbierać własne dane instalacyjne
i diagnostyczne zgodnie z polityką Google — nie mamy do nich wglądu i ich nie otrzymujemy.

### 6. Okres przechowywania i usuwanie

Dane pozostają na urządzeniu do chwili usunięcia profilu, wyczyszczenia danych aplikacji lub odinstalowania.
Usunięcie profilu usuwa jego klucz API i przypisane mu dane; wspólne dane serwera (np. cache `/info`)
są usuwane, gdy żaden inny profil nie wskazuje tego samego serwera. Konfiguracja widgetu pozostaje,
ale jego migawka jest czyszczona — do chwili usunięcia widgetu z pulpitu.
**Odinstalowanie aplikacji usuwa wszystkie dane lokalne** (z zastrzeżeniem kopii zapasowej opisanej w pkt 5).

### 7. Bezpieczeństwo

Klucze są szyfrowane (Android Keystore) i **wykluczone z kopii zapasowej**; nie są zapisywane w logach.
Połączenia z API odbywają się przez HTTPS.
Żadna metoda nie daje 100% bezpieczeństwa — chroń urządzenie i klucz API.

### 8. Dzieci i młodzież

Aplikacja nie zawiera treści niedozwolonych dla dzieci ani nie promuje działań niezgodnych z prawem,
więc nie ma przeciwwskazań wiekowych po stronie samych treści. Nie jest jednak specjalnie kierowana
do dzieci i nie zbiera świadomie danych osób niepełnoletnich. Ze względu na funkcje zarządzania serwerem
i płatności realizowane po stronie mikr.us, osobom niepełnoletnim zalecamy korzystanie za wiedzą
i zgodą rodzica lub opiekuna.

### 9. Zmiany polityki

Aktualna wersja jest dostępna w aplikacji (**Ustawienia → Polityka prywatności**) oraz pod publicznym adresem
podanym w opisie w Google Play. Zmiany komunikujemy w changelogu aplikacji. O istotnych zmianach
(np. wprowadzeniu reklam) poinformujemy przed ich wejściem w życie.

### 10. Twoje prawa

Ponieważ **nie przetwarzamy danych osobowych po stronie dewelopera**, nie istnieje zbiór danych do wglądu ani usunięcia.
W sprawach dotyczących prywatności napisz na **kkucharski.dev@gmail.com**.

### 11. Link polecający

Aplikacja jest darmowa. Zawiera **dobrowolny** link polecający do mikr.us. Jego użycie nie jest wymagane
i nie blokuje żadnej funkcji. Link otwiera stronę mikr.us w przeglądarce; aplikacja nie dołącza do niego
danych z aplikacji. Ewentualne korzyści z linku są opisane na stronie mikr.us i podlegają jej regulaminowi.

---

## English

### 1. Controller and contact

**MIKR.US Manager** is developed by **Krzysztof Kucharski**.
Contact: **kkucharski.dev@gmail.com**.

The app is **unofficial** and is not affiliated with mikr.us.

### 2. What data is processed

The app **does not create an account, does not collect personal data, and uses no analytics or telemetry**.
**It currently displays no ads.** No data is sent to the developer. The app sends no crash reports and
performs no remote diagnostics.

The following is stored **locally on your device**:

- **mikr.us API keys** — in `EncryptedSharedPreferences`, encrypted with a key from Android Keystore;
- **server profiles** (name, alias, identifier, order, active profile);
- **latest server data** (RAM, disk, load, amfetamina state, expiry) — for quick preview and offline use;
- **API key fingerprints (SHA-256)** stored with cached server data — they let the app match data to the
  right profile without keeping the key itself; a fingerprint cannot be used to recover the key;
- **network sections** — ports, domains and cloud services assigned to a profile;
- **VPS-to-status-host mapping** and the latest infrastructure status — for display and notifications;
- **widget configuration** (assigned profile and server, interval, selected metrics, displayed name: `server_id`/`server_name`) and their latest
  snapshots (server name, RAM, disk, load, amfetamina state, host status);
- **app, dashboard and hint settings** and local markers (e.g. seen recycling offers, amfetamina timestamps).

Database credentials (`/db`) are **not stored persistently** — they are shown after biometric authentication
and are no longer displayed once the window closes. They may stay in the process memory for up to 60 s
as an API response cache and disappear when the app is closed.

Technical messages may appear in the Android system log (e.g. a server name when a widget refreshes).
They contain no API key and are never transmitted.

### 3. Network connections

The app itself connects only to:

- `https://api.mikr.us/` — the official mikr.us API (API key in the `Authorization` header, server name in the request);
- `https://mikr.us/recykling.txt` — the public recycling list;
- `https://status.mikr.us/api/list` — public host and service status (no API key), polled while
  status monitoring is enabled;
- `http://<srv>.mikrus.xyz/` — a one-off redirect check to discover the host (e.g. `srv43`) when adding
  a server or refreshing the list; VPS only, no API key. Frogs are not checked.

Every network connection carries standard technical data (IP address, HTTP headers including
`User-Agent`). It follows from the communication itself and is handled by the providers of those services.

Links opened in your browser (outside the app) lead to:

- mikr.us pages: referral link, recycling page, API panel, status page and wiki;
- the server page `https://<srv>.mikrus.cc/` (WebSSH) and assigned domains `https://<domain>`
  — only after you tap them.

Those services are provided by **mikr.us** — its privacy policy applies. The app does not process payments.

### 4. Permissions

- **Internet** — fetching data from the API.
- **Notifications** (optional) — amfetamina, recycling, VPS status.
- **Alarms** (inexact; the system may delay them in battery-saver mode) — widget refresh every 15/30 min
  and the local amfetamina countdown.
- **Run after reboot** — rescheduling the widget.
- **Biometrics** — revealing database credentials and confirming restart; biometric data stays in the system.

### 5. Sharing, selling and backup

**We do not sell, share or transfer data** to third parties.
The app contains no analytics SDKs and no third-party advertising or social SDKs. **It currently displays
no ads**; if we introduce ads in the future (e.g. small banners), we will update this policy before they
go live and identify the provider and any data involved.

Data goes only to the services required for the app to work: `api.mikr.us` (executing requests for your
servers) and the public `mikr.us` / `status.mikr.us` files (no API key).

**Android backup:** if enabled, the system may store app data that is not secret — the profile list
(without keys), settings and cache — in the device provider's cloud backup (e.g. Google).
**API keys are excluded from backups.** After restoring a backup on another device, keys must be entered again.

The app is distributed via **Google Play**. The store itself may collect its own install and diagnostic
data under Google's policy — we have no access to it and do not receive it.

### 6. Retention and deletion

Data stays on the device until you delete a profile, clear app data or uninstall the app.
Deleting a profile removes its API key and the data assigned to it; shared server data (e.g. the `/info`
cache) is removed when no other profile points to the same server. The widget configuration remains,
but its snapshot is cleared — until the widget is removed from the home screen.
**Uninstalling removes all local data** (subject to the backup described in section 5).

### 7. Security

Keys are encrypted (Android Keystore) and **excluded from backups**; they are never written to logs.
API traffic uses HTTPS.
No method is 100% secure — protect your device and API key.

### 8. Children and young people

The app contains no content that is prohibited for children and does not promote unlawful activities,
so there are no content-based age restrictions. It is not specifically directed to children, however,
and does not knowingly collect data from minors. Because of server-management features and payments
handled by mikr.us, minors should use the app with the knowledge and consent of a parent or guardian.

### 9. Policy changes

The current version is available in the app (**Settings → Privacy policy**) and at the public URL
provided in the Google Play listing. Changes are announced in the app changelog. Material changes
(e.g. the introduction of ads) will be announced before they take effect.

### 10. Your rights

Because **we do not process personal data on the developer side**, there is no data set to access or delete.
For privacy matters, email **kkucharski.dev@gmail.com**.

### 11. Referral link

The app is free. It contains an **optional** mikr.us referral link.
Using it is not required and does not block any feature. The link opens the mikr.us website in your browser;
the app does not attach any app data to it. Any referral benefits are described on mikr.us and subject
to its terms.
