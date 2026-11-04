# Polityka prywatności — MIKR.US Manager

**Wersja dokumentu:** 1.6 · **Data:** 4 listopada 2026

## 1. Administrator i kontakt

Aplikacja **MIKR.US Manager** jest rozwijana przez **Krzysztofa Kucharskiego**.
Kontakt: **kkucharski.dev@gmail.com**.

Aplikacja jest **nieoficjalna** i nie jest powiązana z mikr.us.

## 2. Jakie dane są przetwarzane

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

## 3. Połączenia sieciowe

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

## 4. Uprawnienia

- **Internet** — pobieranie danych z API.
- **Powiadomienia** (opcjonalne) — amfetamina, recykling, status VPS.
- **Alarmy** (niedokładne; system może je przesunąć w trybie oszczędzania baterii) — odświeżanie widgetu 15/30 min
  oraz lokalny licznik amfetaminy.
- **Uruchomienie po restarcie** — ponowne zaplanowanie widgetu.
- **Biometria** — odsłonięcie danych baz i potwierdzenie restartu; dane biometryczne zostają w systemie.

## 5. Udostępnianie, sprzedaż i kopia zapasowa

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

## 6. Okres przechowywania i usuwanie

Dane pozostają na urządzeniu do chwili usunięcia profilu, wyczyszczenia danych aplikacji lub odinstalowania.
Usunięcie profilu usuwa jego klucz API i przypisane mu dane; wspólne dane serwera (np. cache `/info`)
są usuwane, gdy żaden inny profil nie wskazuje tego samego serwera. Konfiguracja widgetu pozostaje,
ale jego migawka jest czyszczona — do chwili usunięcia widgetu z pulpitu.
**Odinstalowanie aplikacji usuwa wszystkie dane lokalne** (z zastrzeżeniem kopii zapasowej opisanej w pkt 5).

## 7. Bezpieczeństwo

Klucze są szyfrowane (Android Keystore) i **wykluczone z kopii zapasowej**; nie są zapisywane w logach.
Połączenia z API odbywają się przez HTTPS.
Żadna metoda nie daje 100% bezpieczeństwa — chroń urządzenie i klucz API.

## 8. Dzieci i młodzież

Aplikacja nie zawiera treści niedozwolonych dla dzieci ani nie promuje działań niezgodnych z prawem,
więc nie ma przeciwwskazań wiekowych po stronie samych treści. Nie jest jednak specjalnie kierowana
do dzieci i nie zbiera świadomie danych osób niepełnoletnich. Ze względu na funkcje zarządzania serwerem
i płatności realizowane po stronie mikr.us, osobom niepełnoletnim zalecamy korzystanie za wiedzą
i zgodą rodzica lub opiekuna.

## 9. Zmiany polityki

Aktualna wersja jest dostępna w aplikacji (**Ustawienia → Polityka prywatności**) oraz pod publicznym adresem
podanym w opisie w Google Play. Zmiany komunikujemy w changelogu aplikacji. O istotnych zmianach
(np. wprowadzeniu reklam) poinformujemy przed ich wejściem w życie.

## 10. Twoje prawa

Ponieważ **nie przetwarzamy danych osobowych po stronie dewelopera**, nie istnieje zbiór danych do wglądu ani usunięcia.
W sprawach dotyczących prywatności napisz na **kkucharski.dev@gmail.com**.

## 11. Link polecający

Aplikacja jest darmowa. Zawiera **dobrowolny** link polecający do mikr.us. Jego użycie nie jest wymagane
i nie blokuje żadnej funkcji. Link otwiera stronę mikr.us w przeglądarce; aplikacja nie dołącza do niego
danych z aplikacji. Ewentualne korzyści z linku są opisane na stronie mikr.us i podlegają jej regulaminowi.
