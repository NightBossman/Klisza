# Review mapy albumów i kliknięć Ciemni (R12)

Review z 2026-10-13 jest źródłem hipotez. Zakres realizacji wynika ze zgłoszenia właściciela, specyfikacji i kodu; szkice recenzenta nie są instrukcjami projektu (D-195).

## Zasobnik: przyczyna pominiętego PPM

Poprzedni test version_four_clicks_distinguish_mouse_keyboard_and_double_click używał WM_CONTEXTMENU (0x007b) jako dowodu PPM. Nie wysyłał WM_RBUTTONUP (0x0205). Procedura okna ignorowała ten drugi komunikat. Rozszerzona regresja przed poprawką zwróciła None zamiast Menu; po poprawce PPM od razu kolejkuje Menu, anuluje oczekiwanie lewego kliku i nie pozostawia akcji po spóźnionym WM_TIMER. Sprawdza również PPM po dwukliku, klawiaturę i obcy identyfikator ikony.

WM_CONTEXTMENU i NIN_KEYSELECT pozostają obsługiwane. Dokumentacja [Shell_NotifyIconW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/nf-shellapi-shell_notifyiconw) opisuje zmiany komunikatów aktywacji klawiaturą przy wersji 4; samo zasymulowanie WM_CONTEXTMENU nie dowodzi obsługi rzeczywistego zwolnienia prawego przycisku. To był brak pokrycia poprzedniej poprawki, nie odwrócona konfiguracja myszy.

Korekta R13 (D-199): brak obsługi WM_RBUTTONUP nie był rzeczywistą przyczyną, bo WM_CONTEXTMENU obsługiwano już wcześniej. Eksplorator dostarcza zdarzenia ikony przez SendNotifyMessage, a GetMessageW nie zwraca po ich obsłudze; test z SendMessageW z tego samego wątku omijał pętlę. Diagnoza, pomiary i nowe regresje: docs/TESTY-ZASOBNIKA.md.

CI-ZASOBNIK-3: automatyczna regresja natywnego okna sprawdza oba przyciski, klawiaturę i dwuklik. Odbiór właściciela po instalacji 0.3.2: PPM otwiera menu od razu, LPM po terminie dwukliku, dwuklik otwiera folder.

## Mapa albumów: zweryfikowane ustalenia

- LAY-01/02: bezwarunkowy atomowy zapis i klon całej BTreeMap potwierdzono. Test 1000 deklaracji sprawdza dokładnie jeden zapis, zmianę nazwy, błąd publikacji JSON oraz udane ponowienie. renamed cofa oba pola pojedynczego wpisu; nieznane ID nie rozpoczyna zapisu.
- LAY-03/04: nowy folder jest teraz rezerwowany przed mapą. Nieudana publikacja usuwa wpis i tylko pusty własny folder; ponowienie używa podstawowej nazwy i nie emituje fałszywego AlbumFolderRecreated. Brak root daje E-C3 i zero zapisów; plik pod nazwą znanego folderu również daje E-C3 bez zmiany mapy. Obcy folder i kolejny plik pozostają nietknięte, album otrzymuje sufiks (3).
- LAY-05/06: limit 10 000 kandydatów i wspólne porównanie jednoznakowych wielkich liter Unicode (D-196). Polskie litery i greckie sigmy są równoważne, Straße i Strasse pozostają odrębne. To przybliżenie reguł NTFS, nie kopia tablicy woluminu.
- LAY-07: startup odrzuca duplikaty folderów bez względu na wielkość liter, greckie sigmy, niebezpieczny segment i folder danych. Brak pliku nadal oznacza pustą mapę. Odczyt pozostaje fs::read/from_slice: DiskOps nie ma odczytu. EventLog jest instancją należącą do Runtime, której open(data_root) nie otrzymuje; nie tworzymy drugiego dziennika w folderze magazynu ani globalnego loggera. Diagnostyka parsera nadal zwraca E-C6 bez linii/kolumny; to ograniczenie obecnego API, a nie nowa zależność.
- LAY-08: walidacja przed zmianą sprawdzała długość bajtową i is_ascii_digit, więc zgłoszony panic na pełnych cyfrach nie był osiągalny. get(..length) usuwa indeksowanie i tworzy tylko docelowy napis. Regresja odrzuca pełne i arabskie cyfry, emoji oraz nieistniejącą datę; istniejący test sprawdza obie ścieżki dat.

Szkice dopasowano do prawdziwego DiskOps: atomic_json zapisuje, flushuje i synchronizuje zwykły plik, a adapter realizuje dopiero jego atomową podmianę. Licznik testowy mierzy te publikacje. create_album_dir używa std::fs, bo cecha nie ma tworzenia folderów. Zamiast uproszczenia do jednego wywołania zachowano sprawdzenie reparse/symlink i rodzaju znanego elementu; błędy metadanych nie są połykane przez is_dir. Sprawdzanie renamed działa również w release i odrzuca niebezpieczny segment lub konflikt, zamiast samego debug_assert.

CI-DANE-2 i CI-ALBUMY-1–3: pokrycie w storage_layout (12 testów), dwóch testach jednostkowych layout oraz istniejących regresjach rename i restartu magazynu. W module nie ma klonowania całej mapy ani exists().

## Weryfikacja otoczenia (LAY-09–13)

LAY-09: AlbumFolders należy do DiskStorage, ten do ManagedStorage w State. Shared jest Rc<RefCell<State>> na jednym wątku Tokio current_thread. Żądania sieciowe mogą się przeplatać asynchronicznie, ale synchroniczne wywołania magazynu nie wykonują się równolegle; nie ma Mutex mapy. EventSink w Runtime zapisuje EventLog synchronicznie, następnie scala zdarzenia pod krótkim Mutex i budzi UI przez nieblokujące PostMessageW. Logowanie może zatrzymać wątek sieciowy podczas rzadkiego odtworzenia folderu, lecz nie prowadzi synchronicznego I/O sieciowego. Przeniesienie logowania do osobnej kolejki byłoby odrębną zmianą; nie zmieniono sygnatur folder ani zdarzeń.

LAY-10: root rzeczywiście pochodzi z canonicalize, a część miejsc używa join względnej ścieżki z /. To nie jest błąd w obecnym Rust: PathBuf::join normalizuje separatory również dla prefiksu verbatim. Nowa regresja date_layouts_publish_and_find_receipts_after_restart_with_canonical_roots sprawdza na Windows rzeczywisty prefiks, brak / w ścieżce natywnej, UPLOAD, pełną zawartość, restart, commit, query obecności oraz DEDUP dla obu układów. Przeszła przed jakąkolwiek przebudową ścieżek. Protokół nadal używa / (PR-OGOLNE-8); poprawka poza layout nie była potrzebna.

LAY-11: T-14 wykazał błąd COM¹, naprawiony także dla plików. Sanitizer usuwa sterowanie i znaki zabronione, końcowe kropki/spacje, daje niepusty wynik i limit 100 jednostek UTF-16, z bezpiecznym skracaniem przy sufiksach. Teraz unika również folderu danych i jego równoważnych nazw. Jedno porównanie jest wspólne z rename; wczytana mapa odrzuca nieoczyszczone nazwy. [Dokumentacja Microsoftu](https://learn.microsoft.com/en-us/windows/win32/fileio/naming-a-file) potwierdza ¹/²/³ i COM1–9/LPT1–9; COM0/LPT0 z review nie są na tej liście, więc nie zmieniono ich zachowania (D-197). Testy obejmują nazwy puste, urządzenia, rozszerzenia, folder danych, końce nazw, sterowanie, 300 liter i 300 znaków spoza BMP.

LAY-12: nie dodano znaczników albumów ani odbudowy z obcych folderów. Brak mapy zachowuje bezpieczne sufiksy. LAY-13: zachowano E-C6 i kontrakt protokołu. Sygnatury publiczne i zależności są bez zmian.

Kontrole modułów po LAY-11: 6 testów nazw, 12 testów layout, 29 testów magazynu oraz clippy bez ostrzeżeń. Testy używają istniejących Directory/TestDisk, liczą publikacje JSON przez DiskOps::move_file i sprzątają własne katalogi tymczasowe.

Pierwsza pełna regresja ujawniła różnicę między oczyszczaniem nowego albumu a jawnym rename na folder danych: dotychczasowy test wymaga E-C5 dla tej drugiej operacji. Zachowano tę odmowę przed sanitizerem, również dla końcowych kropek/spacji i równoważnych liter Unicode; tworzenie nowego albumu nadal dostaje bezpieczną nazwę z _. Testu ani kontraktu rename nie osłabiono.

## Końcowa weryfikacja lokalna (2026-10-14)

367 testów cargo test --workspace przeszło bez pominięć, w tym 22 testy zgodności protokołu; dodatkowe 4 testy pracownika z resource-profile również. Build release Ciemni, fmt, clippy wszystkich celów workspace, repo-guard i oba generatory --check przeszły. PE: 9 kontroli, wszystkie 67 ramek ikon zgodne; EXE 2801152 B, protokół 1. Android: debug/release, testy JVM, verifyModuleBoundaries i lintDebug przeszły. 22 testy reguł wydania oraz metadane v0.3.2 potwierdzają wspólną wersję, kod 302 i pre-release. Zależności i protokół nie zmieniły się.

Odbiór właściciela po aktualizacji: PPM natychmiast pokazuje menu, LPM po terminie dwukliku, dwuklik otwiera folder. Ręczne testy wysyłania albumów będą dostępne po T2/T3; już teraz automatyczne testy wykonują 1000 deklaracji, błędy publikacji, odtwarzanie folderu, ochronę obcych plików i restart.

[CI commitu 2e563bd](https://github.com/NightBossman/Klisza/actions/runs/38501262375) i [workflow wydania](https://github.com/NightBossman/Klisza/actions/runs/38501262788) zakończyły się sukcesem. [v0.3.2](https://github.com/NightBossman/Klisza/releases/tag/v0.3.2) jest opublikowanym pre-release, z ciemnia.exe 2805248 B i klisza.apk 1277569 B. Lokalny EXE i EXE z runnera mają osobne pomiary; oba przeszły kontrolę PE i limit 10 MB. cargo clean usunął target o wielkości 8137353484 B (7,6 GiB); demonstracyjne BMP odtworzone przez natywne testy usunięto. Zostały małe logi i verification.json pod ignorowanym local/r12.
