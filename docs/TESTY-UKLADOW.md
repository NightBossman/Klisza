# Review mapy albumów i kliknięć Ciemni (R12)

Review z 2026-10-13 jest źródłem hipotez. Zakres realizacji wynika ze zgłoszenia właściciela, specyfikacji i kodu; szkice recenzenta nie są instrukcjami projektu (D-195).

## Zasobnik: przyczyna pominiętego PPM

Poprzedni test version_four_clicks_distinguish_mouse_keyboard_and_double_click używał WM_CONTEXTMENU (0x007b) jako dowodu PPM. Nie wysyłał WM_RBUTTONUP (0x0205). Procedura okna ignorowała ten drugi komunikat. Rozszerzona regresja przed poprawką zwróciła None zamiast Menu; po poprawce PPM od razu kolejkuje Menu, anuluje oczekiwanie lewego kliku i nie pozostawia akcji po spóźnionym WM_TIMER. Sprawdza również PPM po dwukliku, klawiaturę i obcy identyfikator ikony.

WM_CONTEXTMENU i NIN_KEYSELECT pozostają obsługiwane. Dokumentacja [Shell_NotifyIconW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/nf-shellapi-shell_notifyiconw) opisuje zmiany komunikatów aktywacji klawiaturą przy wersji 4; samo zasymulowanie WM_CONTEXTMENU nie dowodzi obsługi rzeczywistego zwolnienia prawego przycisku. To był brak pokrycia poprzedniej poprawki, nie odwrócona konfiguracja myszy.

CI-ZASOBNIK-3: automatyczna regresja natywnego okna sprawdza oba przyciski, klawiaturę i dwuklik. Odbiór właściciela po instalacji 0.3.2: PPM otwiera menu od razu, LPM po terminie dwukliku, dwuklik otwiera folder.

## Mapa albumów: zweryfikowane ustalenia

- LAY-01/02: bezwarunkowy atomowy zapis i klon całej BTreeMap potwierdzono. Test 1000 deklaracji sprawdza dokładnie jeden zapis, zmianę nazwy, błąd publikacji JSON oraz udane ponowienie. renamed cofa oba pola pojedynczego wpisu; nieznane ID nie rozpoczyna zapisu.
- LAY-03/04: nowy folder jest teraz rezerwowany przed mapą. Nieudana publikacja usuwa wpis i tylko pusty własny folder; ponowienie używa podstawowej nazwy i nie emituje fałszywego AlbumFolderRecreated. Brak root daje E-C3 i zero zapisów; plik pod nazwą znanego folderu również daje E-C3 bez zmiany mapy. Obcy folder i kolejny plik pozostają nietknięte, album otrzymuje sufiks (3).
- LAY-05/06: limit 10 000 kandydatów i wspólne porównanie jednoznakowych wielkich liter Unicode (D-196). Polskie litery i greckie sigmy są równoważne, Straße i Strasse pozostają odrębne. To przybliżenie reguł NTFS, nie kopia tablicy woluminu.
- LAY-07: startup odrzuca duplikaty folderów bez względu na wielkość liter, greckie sigmy, niebezpieczny segment i folder danych. Brak pliku nadal oznacza pustą mapę. Odczyt pozostaje fs::read/from_slice: DiskOps nie ma odczytu. EventLog jest instancją należącą do Runtime, której open(data_root) nie otrzymuje; nie tworzymy drugiego dziennika w folderze magazynu ani globalnego loggera. Diagnostyka parsera nadal zwraca E-C6 bez linii/kolumny; to ograniczenie obecnego API, a nie nowa zależność.
- LAY-08: walidacja przed zmianą sprawdzała długość bajtową i is_ascii_digit, więc zgłoszony panic na pełnych cyfrach nie był osiągalny. get(..length) usuwa indeksowanie i tworzy tylko docelowy napis. Regresja odrzuca pełne i arabskie cyfry, emoji oraz nieistniejącą datę; istniejący test sprawdza obie ścieżki dat.

Szkice dopasowano do prawdziwego DiskOps: atomic_json zapisuje, flushuje i synchronizuje zwykły plik, a adapter realizuje dopiero jego atomową podmianę. Licznik testowy mierzy te publikacje. create_album_dir używa std::fs, bo cecha nie ma tworzenia folderów. Zamiast uproszczenia do jednego wywołania zachowano sprawdzenie reparse/symlink i rodzaju znanego elementu; błędy metadanych nie są połykane przez is_dir. Sprawdzanie renamed działa również w release i odrzuca niebezpieczny segment lub konflikt, zamiast samego debug_assert.

CI-DANE-2 i CI-ALBUMY-1–3: pokrycie w storage_layout (12 testów), dwóch testach jednostkowych layout oraz istniejących regresjach rename i restartu magazynu. W module nie ma klonowania całej mapy ani exists().
