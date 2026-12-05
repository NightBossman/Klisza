# Specyfikacja Ciemni

Ciemnia to komponent Windows, który odbiera pliki z Kliszy i zapisuje je na dysku (D-001). Działa w tle stale, więc oszczędność zasobów jest wymaganiem nadrzędnym (D-072).

- Komunikację opisuje `docs/PROTOCOL.md`. Ten dokument opisuje wszystko inne.
- Pojęcia pochodzą z `docs/SLOWNIK.md`, a uzasadnienia z `docs/DECISIONS.md`.
- Wymagania mają identyfikatory `CI-<OBSZAR>-<n>`.

## 1. Zakres

**W zakresie:**
- odbiór plików;
- ikona i menu w zasobniku;
- okno parowania;
- strażnik plików;
- zapis z układem podfolderów;
- dziennik odbiorów;
- powiadomienia;
- autostart;
- samoinstalacja, aktualizacja i odinstalowanie;
- dziennik zdarzeń.

**Poza zakresem:**
- przeglądanie odebranych plików;
- wysyłanie czegokolwiek do telefonu;
- instalator MSI;
- więcej niż jedno sparowane urządzenie;
- okna ustawień poza menu zasobnika;
- samoczynne aktualizacje z internetu.

## 2. Platforma i budowanie

- **CI-PLATFORMA-1** Obsługiwane systemy to Windows 10 22H2 i Windows 11, na architekturze x86_64.
- **CI-PLATFORMA-2** Cel kompilacji `x86_64-pc-windows-msvc` ze statycznie linkowanym CRT (`+crt-static`). Plik działa bez instalowania pakietu Visual C++ Redistributable.
- **CI-PLATFORMA-3** Manifest aplikacji deklaruje:
  - świadomość DPI per-monitor v2,
  - obsługę długich ścieżek (`longPathAware`),
  - zgodność z Windows 10 i 11.

  W pliku osadzone są ikona `.ico` (D-047) oraz informacje o wersji (D-008).
- **CI-PLATFORMA-4** Podsystem `windows`, czyli bez okna konsoli. Przełączniki wiersza poleceń (sekcja 4) wypisują wynik do konsoli wywołującej przez `AttachConsole(ATTACH_PARENT_PROCESS)`.
- **CI-PLATFORMA-5** Profil release według D-072.
- **CI-PLATFORMA-6** Plik nie jest podpisany certyfikatem kodu. README opisuje ostrzeżenie SmartScreen (D-016).

## 3. Architektura

- **CI-ARCH-1** Kod dzieli się na dwa crate'y:
  - `desktop/ciemnia-core`: biblioteka bez zależności od Win32. Zawiera protokół i serwer, strażnika plików, zapis, dziennik odbiorów, mapę albumów, konfigurację i mDNS.
  - `desktop/ciemnia`: plik wykonywalny Windows. Zawiera zasobnik, okna, powiadomienia, autostart, instalację i ochronę klucza przez DPAPI.
- **CI-ARCH-2** Z `ciemnia-core` korzystają także `tools/mock-ciemnia` i `tools/mock-phone`, a testy rdzenia nie potrzebują Windows. Elementy zależne od systemu, czyli przechowywanie sekretów i powiadomienia, są ukryte za cechami (traits) z implementacją Windows w binarce i prostą implementacją w narzędziach.
- **CI-ARCH-3** Wątki:
  - **główny:** pętla komunikatów Win32, która obsługuje zasobnik, okna i powiadomienia;
  - **sieciowy:** serwer HTTPS;
  - **wątek biblioteki mDNS.**

  Rdzeń powiadamia interfejs przez kanał i `PostMessageW(WM_APP + n)`, co budzi pętlę komunikatów. Nigdzie nie ma aktywnego czekania ani odpytywania (D-072).
- **CI-ARCH-4** Skrót SHA-256 jest liczony w wątku sieciowym przyrostowo, przy zapisie kolejnych kawałków.

## 4. Cykl życia

- **CI-ZYCIE-1** Pierwsze uruchomienie z dowolnego miejsca, np. z folderu Pobrane:
  1. Ciemnia kopiuje się do `%LOCALAPPDATA%\Ciemnia\ciemnia.exe`;
  2. rejestruje autostart (D-078);
  3. uruchamia skopiowany plik i kończy działanie.

  Zainstalowana instancja pokazuje powiadomienie powitalne (sekcja 12).
- **CI-ZYCIE-2** Aktualizacja: uruchomienie nowszej wersji spoza katalogu instalacji.
  - Gdy działająca instancja nie odbiera, nowa wersja prosi ją o zamknięcie (komunikat do ukrytego okna), czeka do 10 s, nadpisuje plik i uruchamia go.
  - Gdy trwa odbieranie, pokazuje komunikat „Trwa odbieranie plików. Uruchom aktualizację po jego zakończeniu.” i kończy działanie.
  - Uruchomienie starszej wersji niż zainstalowana kończy się komunikatem, bez zmian.
- **CI-ZYCIE-3** Jedna instancja, pilnowana muteksem `Local\Ciemnia.SingleInstance`. Druga instancja tej samej wersji daje znać pierwszej, która pokazuje dymek „Ciemnia już działa”, i kończy działanie.
- **CI-ZYCIE-4** Start, w tej kolejności:
  1. konfiguracja,
  2. certyfikat (wygenerowanie przy braku, PR-TLS-1),
  3. indeks dziennika odbiorów,
  4. mapa albumów,
  5. sprzątanie starych plików `.part` (PR-TRANSFER-7),
  6. uruchomienie serwera według CI-SERWER-2.
- **CI-ZYCIE-5** „Zakończ” w trakcie transferu wymaga potwierdzenia: „Trwa odbieranie (6/14). Zakończyć?”. Zamknięcie zatrzymuje serwer (Klisza wznowi przerwane pliki), wycofuje ogłoszenie mDNS, zapisuje stan i usuwa ikonę.
- **CI-ZYCIE-6** Wylogowanie i zamknięcie systemu (`WM_QUERYENDSESSION`, `WM_ENDSESSION`) zamykają Ciemnię bez pytań.
- **CI-ZYCIE-7** Uśpienie i zmiany sieci są obsługiwane zdarzeniami, bez odpytywania. Po wybudzeniu (`WM_POWERBROADCAST`) oraz przy zmianie adresów sieciowych (`NotifyIpInterfaceChange`) Ciemnia odświeża listę adresów i ponawia ogłoszenie mDNS.
- **CI-ZYCIE-8** Odinstalowanie przez `ciemnia.exe --uninstall`:
  - usuwa wpis autostartu i katalog programu;
  - dane w `%APPDATA%\Ciemnia` usuwa po osobnym potwierdzeniu w oknie dialogowym;
  - **odebrane pliki nigdy nie są usuwane.**

  `ciemnia.exe --version` wypisuje wersję aplikacji i protokołu.

## 5. Zasobnik

- **CI-ZASOBNIK-1** Ikona ma pięć stanów:
  - bezczynna: gotowa, sparowana;
  - odbiera;
  - wstrzymana: odbieranie wyłączone;
  - niesparowana;
  - błąd: folder zapisu niedostępny albo port nie dał się otworzyć.

  Każdy stan ma warianty dla jasnego i ciemnego paska zadań. Motyw paska pochodzi z wartości `SystemUsesLightTheme` (a nie `AppsUseLightTheme`) i jest odczytywany ponownie po komunikacie `WM_SETTINGCHANGE`.
- **CI-ZASOBNIK-2** Podpowiedź ma najwyżej 127 znaków:
  - „Ciemnia · Online · POCO X3 Pro” (nazwa handlowa telefonu z ostatniej paczki, D-389),
  - „Ciemnia · odbieranie 6/14 · 46 MB/s”,
  - „Ciemnia · wstrzymana”,
  - „Ciemnia · niesparowana”,
  - „Ciemnia · błąd: folder zapisu niedostępny (C3)”.
- **CI-ZASOBNIK-3** Lewy i prawy klik otwierają menu, a dwuklik otwiera folder zapisu.
- **CI-ZASOBNIK-4** Menu:
  ```
    Ciemnia · Online · POCO X3 Pro             (linia stanu, nieaktywna)
  ─────────────────────────────────────────
  ✓ Odbieranie włączone
    Otwórz folder odebranych
    Folder zapisu: D:\Zdjęcia\Z telefonu…
    Układ podfolderów        ► ○ Brak / ○ Rok\Miesiąc / ○ Rok\Miesiąc\Dzień / ● Według albumu
    Powiadomienia            ► ○ Wszystkie / ● Tylko zakończenie / ○ Wyłączone
    Więcej                   ► Limit rozmiaru pliku ► 1 / 2 / ● 4 / 8 / 16 GB
                               Duplikaty z innych folderów ► ● Kopiuj / ○ Twarde dowiązanie
                               Otwórz dziennik zdarzeń
                               O programie Ciemnia
  ✓ Autostart
  ─────────────────────────────────────────
    Sparuj nowe urządzenie…
    Zapomnij urządzenie (POCO X3 Pro)
    Zakończ
  ```
  - Ścieżka folderu jest skracana w środku, jeśli przekracza 40 znaków.
  - „Zapomnij urządzenie” jest nieaktywne, gdy nic nie jest sparowane.
  - „O programie Ciemnia” pokazuje wersję aplikacji i protokołu oraz licencje zależności (D-104, uwaga właściciela z 2026-10-13 / D-192). Okno ma tytuł i ikonę Ciemni, nagłówek, czytelną typografię oraz przewijaną treść z nagłówkami, pogrubieniami i klikalnymi odnośnikami; nie pokazuje surowych znaczników Markdown.
- **CI-ZASOBNIK-5** Po komunikacie `TaskbarCreated`, czyli po restarcie Eksploratora, Ciemnia dodaje ikonę ponownie. Bez tego ikona znika po każdej awarii Eksploratora.
- **CI-ZASOBNIK-6** README informuje, że Windows 11 domyślnie chowa nowe ikony w obszarze przepełnienia, i podaje, jak przypiąć ikonę Ciemni na pasku.

## 6. Okno parowania

- **CI-PAROWANIE-1** Natywne okno Win32 o stałym rozmiarze, wyśrodkowane, na wierzchu do zamknięcia. Zawiera:
  - tytuł „Sparuj Kliszę”;
  - kod QR (PR-PAROWANIE-3);
  - instrukcję „W Kliszy otwórz Centrum Ciemni i wybierz Sparuj, a potem zeskanuj kod”;
  - nazwę komputera, adresy i port zapisane tekstem;
  - odliczanie od 5:00;
  - przycisk „Anuluj”.
- **CI-PAROWANIE-2** Kod QR:
  - ma co najmniej 280×280 px przy 100% skalowania i rośnie razem z DPI;
  - zawsze jest ciemny na białym tle, także w ciemnym motywie, bo odwrócone kody QR odczytuje tylko część skanerów;
  - ma margines ciszy szerokości 4 modułów, wymagany przez standard QR.
- **CI-PAROWANIE-3** Okno jest w motywie aplikacji Windows (`AppsUseLightTheme`). Zamyka się po sukcesie, po wygaśnięciu kodu, po 5 błędnych próbach i po „Anuluj” (PR-PAROWANIE-2 do PR-PAROWANIE-6).
- **CI-PAROWANIE-4** Przy istniejącym sparowaniu okno otwiera się dopiero po potwierdzeniu z PR-PAROWANIE-1.

## 7. Konfiguracja i dane

- **CI-DANE-1** Program leży w `%LOCALAPPDATA%\Ciemnia\`, a dane w `%APPDATA%\Ciemnia\` (D-078):
  - `config.toml`: odbieranie, folder zapisu, układ podfolderów, tryb powiadomień, limit rozmiaru pliku, strategia duplikatów, preferowany port;
  - `device.json`: `deviceId`, nazwa urządzenia, skrót tokenu, data sparowania;
  - `cert\`: certyfikat (DER) i klucz prywatny zaszyfrowany DPAPI w zakresie bieżącego użytkownika;
  - `receipts.jsonl`: dziennik odbiorów (sekcja 11);
  - `albums.json`: mapa albumów (sekcja 11);
  - `logs\`: dziennik zdarzeń (sekcja 13).
- **CI-DANE-2** Pliki danych są zapisywane atomowo: do pliku tymczasowego, a potem podmiana. Awaria w trakcie zapisu nie uszkadza konfiguracji.
- **CI-DANE-3** Uszkodzony `config.toml` jest zachowywany jako `config.toml.bak`. Ciemnia startuje z wartościami domyślnymi i pokazuje powiadomienie.
- **CI-DANE-4** Domyślny folder zapisu to `<Obrazy>\Ciemnia`. Folder Obrazy jest odczytywany jako znany folder systemu (`FOLDERID_Pictures`), więc respektuje przekierowanie. Gdy Obrazy leżą w OneDrive, powiadomienie powitalne zaznacza, że pliki trafią także do chmury, i podpowiada zmianę folderu.
- **CI-DANE-5** Wartości domyślne:
  - odbieranie włączone;
  - układ „Według albumu” (D-076);
  - powiadomienia „Tylko zakończenie”, a wartość `ALL` zapisana w `config.toml` przez wcześniejsze wersje też oznacza „Tylko zakończenie” (D-388);
  - limit pliku 4 GB;
  - duplikaty „Kopiuj”;
  - port 50850.

## 8. Serwer i wykrywanie

- **CI-SERWER-1** Ciemnia implementuje w całości `docs/PROTOCOL.md` w wersji 1.
- **CI-SERWER-2** Serwer słucha tylko wtedy, gdy odbieranie jest włączone i jednocześnie istnieje sparowane urządzenie albo okno parowania jest otwarte. W pozostałych przypadkach port jest zamknięty.
- **CI-SERWER-3** Nasłuch na IPv4 (`0.0.0.0`), z filtrem adresów prywatnych (PR-OGOLNE-10). Ciemnia przyjmuje najwyżej 2 równoległe wysyłki (`maxParallelUploads`).
- **CI-SERWER-4** Ogłoszenie mDNS według PR-WYKRYWANIE-1 do PR-WYKRYWANIE-3, aktywne dokładnie wtedy, gdy serwer słucha (CI-SERWER-2).
  - Obejmuje wszystkie aktywne prywatne adresy IPv4.
  - Wycofanie wysyła pakiety pożegnalne (TTL 0), więc Klisza od razu wie, że Ciemnia zniknęła, zamiast czekać na wygaśnięcie wpisu.
- **CI-SERWER-5** Ciemnia nie dodaje reguł zapory, bo wymagałoby to uprawnień administratora. Powiadomienie powitalne uprzedza o oknie zapory Windows i prosi o zezwolenie w sieciach prywatnych.
- **CI-SERWER-6** Gdy port nie da się otworzyć, Ciemnia próbuje kolejnych. Jeśli żaden się nie otworzy, ikona przechodzi w stan błędu z powiadomieniem.

## 9. Strażnik plików

- **CI-STRAZ-1** Plik jest przyjmowany tylko wtedy, gdy rozszerzenie, `mimeType` i sygnatura zawartości wskazują ten sam typ z listy dozwolonych (PROTOCOL sekcja 8, D-080).
- **CI-STRAZ-2** Oczyszczanie nazwy pliku, w tej kolejności:
  1. Pozostaje tylko ostatni segment nazwy. Wszystko przed ostatnim `/` lub `\` jest odrzucane.
  2. Normalizacja Unicode do NFC.
  3. Usunięcie znaków sterujących (U+0000–U+001F) i sterujących kierunkiem tekstu (U+200E, U+200F, U+202A–U+202E, U+2066–U+2069).
  4. Zamiana znaków `<>:"/\|?*` na `_`.
  5. Usunięcie kropek i spacji z końca nazwy bazowej.
  6. Gdy nazwa bazowa jest zarezerwowana (`CON`, `PRN`, `AUX`, `NUL`, `COM1`–`COM9`, `LPT1`–`LPT9`, również `COM¹`–`COM³` i `LPT¹`–`LPT³`, bez względu na wielkość liter i rozszerzenie), dopisanie `_` na jej końcu.
  7. Skrócenie nazwy bazowej tak, by całość miała najwyżej 200 znaków, z zachowaniem rozszerzenia.
  8. Gdy nazwa bazowa jest pusta, użycie `plik`.

  Polskie znaki są zachowywane.
- **CI-STRAZ-3** Nazwy folderów albumów przechodzą to samo oczyszczanie, z limitem 100 znaków. Nowy album o nazwie równoważnej folderowi danych `.ciemnia` otrzymuje dodatkowe `_`; jawna zmiana nazwy istniejącego folderu na folder danych pozostaje odrzucana przez E-C5 (D-197).
- **CI-STRAZ-4** Nazwa z podwójnym rozszerzeniem kończącym się typem spoza listy (np. `foto.jpg.exe`) jest odrzucana (`E-F3`) i logowana osobno. Nazwa `foto.exe.jpg` z zawartością JPEG jest przyjmowana, bo decyduje ostatnie rozszerzenie i zawartość.
- **CI-STRAZ-5** Ciemnia nigdy nie otwiera ani nie uruchamia odebranych plików. Jedyna akcja na nich to otwarcie folderu w Eksploratorze.
- **CI-STRAZ-6** Testy jednostkowe obejmują co najmniej:
  - `..\..\Windows\x.jpg`;
  - `CON.jpg` i `con.JPG`;
  - `zdjecie‮gpj.exe` (z U+202E);
  - `a.jpg.exe`;
  - `.jpg`;
  - nazwę z kropką i spacją na końcu;
  - nazwę o długości 300 znaków;
  - nazwy z `ąęłńóśźż`;
  - plik `.exe` przemianowany na `.jpg`;
  - pliki MKV i WebM o tej samej sygnaturze;
  - MP4 z nietypową marką główną i znaną marką zgodną.

## 10. Zapis plików

- **CI-ZAPIS-1** Katalog roboczy to `<folder zapisu>\.ciemnia\tmp\`, z atrybutem ukrytym. Trafiają do niego pliki `<fileId>.part` i `<fileId>.json` z metadanymi zgłoszenia (PR-TRANSFER-4). Katalog leży na tym samym wolumenie co folder docelowy, więc przeniesienie jest atomowe.
- **CI-ZAPIS-2** Folder docelowy zależy od układu:
  - **Brak:** folder zapisu;
  - **Rok\Miesiąc:** `RRRR\MM`;
  - **Rok\Miesiąc\Dzień:** `RRRR\MM\DD`;
  - **Według albumu:** folder z mapy albumów (sekcja 11).

  Daty pochodzą z `takenLocalDate`. Brakujące foldery są tworzone.
- **CI-ZAPIS-3** Zatwierdzenie pliku:
  1. sprawdzenie długości;
  2. sprawdzenie skrótu (`E-F2`);
  3. `FlushFileBuffers`;
  4. rozwiązanie nazwy według D-052: gdy w folderze docelowym istnieje plik o tej nazwie i tym samym rozmiarze, liczony jest jego skrót. Identyczny oznacza wynik `DEDUP` i usunięcie `.part`. Inny oznacza sufiks ` (2)`, ` (3)` itd.;
  5. `MoveFileExW` bez nadpisywania, z `MOVEFILE_WRITE_THROUGH`;
  6. ustawienie czasu modyfikacji i utworzenia na `mtimeMs`;
  7. wpis do dziennika odbiorów;
  8. odpowiedź z potwierdzeniem odbioru.
- **CI-ZAPIS-4** Kopia lokalna (`COPIED_ON_PC`) jest używana, gdy skrót jest znany z innego folderu, a plik tam istnieje i ma zgodny rozmiar.
  - Strategia „Kopiuj” używa `CopyFileExW`.
  - Strategia „Twarde dowiązanie” używa `CreateHardLinkW`. Gdy foldery leżą na różnych wolumenach, Ciemnia przechodzi na kopię.
  - Daty i dziennik odbiorów jak w CI-ZAPIS-3.
  - Gdy plik źródłowy zniknął, Ciemnia odpowiada `UPLOAD`.
- **CI-ZAPIS-5** Przed `UPLOAD` i przed kopią lokalną Ciemnia sprawdza wolne miejsce (`GetDiskFreeSpaceExW`), z zapasem 1 GiB.
- **CI-ZAPIS-6** Błędy systemowe są mapowane na kody:
  - brak folderu lub dysku: `E-C3`;
  - brak dostępu: `E-C4`;
  - pełny dysk w trakcie zapisu: `E-C2`;
  - pozostałe błędy wejścia/wyjścia: `E-C6`.
- **CI-ZAPIS-7** Zmiana folderu zapisu w trakcie transferu dotyczy tylko nowych plików. Trwające kończą się w starym folderze (D-075).

## 11. Dziennik odbiorów i mapa albumów

- **CI-ODBIORY-1** `receipts.jsonl` ma jeden wpis JSON na linię, z polami `sha256`, `relativePath`, `size`, `receivedAt`, `via` i `albumId`.
- **CI-ODBIORY-2** W pamięci Ciemnia trzyma tylko indeks skrótów z położeniem wpisów w pliku, a szczegóły czyta na żądanie. Przy 100 000 wpisów cały proces nadal mieści się w limicie z D-072. Zamiast pliku JSON Lines agent może użyć SQLite, jeśli zmieści się w tym samym limicie, i odnotowuje to w dzienniku decyzji.
- **CI-ODBIORY-3** Obecność pliku (PROTOCOL 7.5) oznacza, że istnieje i ma zapisany rozmiar. Wpis z brakującym plikiem zostaje w dzienniku jako historia, z `present: false`.
- **CI-ALBUMY-1** `albums.json` przypisuje `albumId` do względnego folderu i zapamiętuje ostatnią nazwę albumu. Przy pierwszej wysyłce z albumu folder dostaje oczyszczoną nazwę albumu (CI-STRAZ-3). Gdy nazwa jest zajęta przez inny album, dostaje sufiks ` (2)`.
- **CI-ALBUMY-2** Zmiana nazwy folderu (PROTOCOL 7.6):
  - folder zmienia nazwę przez `MoveFileExW`;
  - mapa jest aktualizowana;
  - ścieżki w dzienniku odbiorów są poprawiane, przez przepisanie pliku albo wpis przemianowania, według decyzji agenta. Bez tego sprawdzanie obecności zgłaszałoby przeniesione pliki jako brakujące.
- **CI-ALBUMY-3** Gdy folder z mapy zniknął, bo właściciel przeniósł go ręcznie na PC, następna wysyłka tworzy go od nowa pod nazwą z mapy, z wpisem w dzienniku zdarzeń.

## 12. Powiadomienia

- **CI-POWIAD-1** Powiadomienia to dymki `Shell_NotifyIcon` z flagą `NIF_INFO`, które Windows wyświetla jako toasty (D-079). Kliknięcie obsługuje `NIN_BALLOONUSERCLICK`.
- **CI-POWIAD-2** Treści:

| Zdarzenie | Tryb | Tekst | Kliknięcie |
|---|---|---|---|
| Start paczki | Wszystkie | „Odbieram 14 obrazów z POCO X3 Pro…” | — |
| Koniec paczki | Wszystkie, Tylko zakończenie | „Odebrano 14 obrazów (312,48 MB)”, druga linia: „1 duplikat pominięto · 1 plik odrzucono (F3)” | Otwiera folder: wspólny folder paczki albo folder zapisu |

  Rodzaj: same zdjęcia to obrazy, same filmy to filmy, a mieszanka to multimedia, np. „Odebrano 7 multimediów (11,53 MB)”. Gdy Klisza nie podała liczby filmów, start paczki mówi o plikach. Rozmiar ma dwa miejsca po przecinku w KB, MB albo GB (D-388).
| Sparowano | zawsze | „Sparowano z POCO X3 Pro” | — |
| Błąd krytyczny | zawsze | np. „Folder zapisu niedostępny (C3). Odbieranie wstrzymane.” | Otwiera menu |
| Powitanie | raz, przy instalacji | „Ciemnia działa w zasobniku. Gdy Windows zapyta o zaporę, zezwól w sieciach prywatnych.” | Otwiera menu |

  Błędy krytyczne to sytuacje, w których Ciemnia nie może odbierać.
- **CI-POWIAD-3** Tryb „Nie przeszkadzać” w Windows wycisza powiadomienia samoczynnie. Ciemnia nie ma własnej logiki ciszy.

## 13. Dziennik zdarzeń

- **CI-DZIENNIK-1** Plik `logs\ciemnia.log` z rotacją do 3 plików po 1 MiB. Format linii:
  ```
  2026-10-04T12:30:00.123Z INFO batch=1f2e… file=7b0c… commit ok via=UPLOAD
  ```
- **CI-DZIENNIK-2** Dziennik zawiera zdarzenia, kody błędów, rozmiary i nazwy plików. Nigdy nie zawiera tokenów, kluczy ani treści plików.
- **CI-DZIENNIK-3** „Otwórz dziennik zdarzeń” otwiera folder `logs` w Eksploratorze. Dzienniki nigdy nie trafiają do repozytorium (D-103).

## 14. Zasoby i wydajność

Mierzone na komputerze właściciela, w buildzie release. Wyniki zapisywane są w `STATUS.md` przy zamknięciu kategorii R.

- **CI-ZASOBY-1** W spoczynku (sparowana, odbieranie włączone, bez transferu, pomiar przez 10 minut):
  - zestaw roboczy najwyżej 15 MB;
  - średnie zużycie CPU poniżej 0,1%.
- **CI-ZASOBY-2** Kod Ciemni nie tworzy timerów. Każde wybudzenie pochodzi z komunikatu okna, gniazda sieciowego albo zdarzenia systemowego.
- **CI-ZASOBY-3** Plik `ciemnia.exe` ma najwyżej 10 MB, a celem jest kilka MB. CI kończy się błędem po przekroczeniu limitu.
- **CI-ZASOBY-4** W trakcie transferu:
  - zużycie pamięci najwyżej 50 MB;
  - zapis z `mock-phone` przez pętlę zwrotną na dysk SSD co najmniej 200 MB/s, z liczeniem skrótu.

  Przy prawdziwej wysyłce ograniczeniem ma być sieć, a nie Ciemnia.
- **CI-ZASOBY-5** Skrypt `tools/measure-ciemnia.ps1` mierzy zestaw roboczy i CPU w zadanym czasie i drukuje wynik gotowy do wklejenia do `STATUS.md`.

## 15. Testy

- **CI-TEST-1** Testy jednostkowe `ciemnia-core` obejmują:
  - strażnika (CI-STRAZ-6);
  - oczyszczanie nazw folderów;
  - konflikty nazw;
  - wszystkie układy podfolderów, w tym daty z przełomu roku;
  - dziennik odbiorów: indeks, obecność, przemianowanie;
  - wygasanie kodu parowania;
  - kontrolę wersji protokołu.
- **CI-TEST-2** Testy integracyjne obejmują wszystkie scenariusze z PR-TEST-3, uruchamiane przez `mock-phone` na prawdziwym serwerze z `ciemnia-core`.
- **CI-TEST-3** CI na `windows-latest`: build release, testy, strażnik repozytorium, kontrola rozmiaru pliku wykonywalnego (CI-ZASOBY-3).
- **CI-TEST-4** Zasobnika, okien i powiadomień nie da się sprawdzić automatycznie. Krótka lista kontrolna do ręcznego odbioru przez właściciela powstaje w `docs/plans/LOOP-1.md`, przy kategorii R.
