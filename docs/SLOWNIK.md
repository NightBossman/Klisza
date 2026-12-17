# Słownik projektu Klisza / Ciemnia

Jedno pojęcie = jedna nazwa w interfejsie (PL) i jedna nazwa w kodzie (EN).

## Zasady

- Teksty interfejsu używają dokładnie nazw z kolumny **Nazwa w UI**. Kod używa nazw z kolumny **Nazwa w kodzie**.
- Synonimy są zabronione. Paczka to zawsze „Paczka” i `Batch`, nigdy „Partia”, `TransferGroup` ani `Bundle`.
- Nowe pojęcie agent dopisuje na końcu właściwej sekcji z identyfikatorem etapu, np. `(C4)`.
- Zmiana istniejącej nazwy wymaga wpisu w `docs/DECISIONS.md`.
- Nazwy w kodzie Kotlin: typy w `PascalCase`, pola w `camelCase`, wartości wyliczeń w `UPPER_SNAKE_CASE`. W Rust: `snake_case` dla modułów i pól, `PascalCase` dla typów.

## Projekt i proces

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Klisza | moduł `klisza`, pakiet `pl.nightbosman.klisza` | Aplikacja-galeria na Androida. Główny produkt. |
| Ciemnia | crate `ciemnia`, plik `ciemnia.exe` | Komponent Windows odbierający pliki z Kliszy. Bez Kliszy nie ma celu. |
| Pętla | — | Cykl prac opisany jednym plikiem `docs/plans/LOOP-N.md`. |
| Kategoria | — | Tematyczna grupa prac oznaczona wielką literą, np. C (Przeglądanie). |
| Etap | — | Jednostka pracy w kategorii, np. `C3`. Kończy się commitem. |
| Odstępstwo | — | Świadome odejście od planu, wpisane do `STATUS.md` i do dziennika w `DECISIONS.md`. |
| Strażnik repozytorium | `repo-guard` (`tools/repo-guard`) | Narzędzie CI pilnujące limitów komentarzy, długości `STATUS.md` i braku sekretów w repo. |
| Generator danych demonstracyjnych | `demo-media` (`tools/demo-media`) | Tworzy syntetyczne pliki i manifest oczekiwanych metadanych do testów. (B1) |
| Kod błędu | `ErrorCode` | W dokumentach i kodzie zapisywany jako `E-N4`, w UI jako „N4”. Nie mylić z etapem (`C3`). |
| Klasa błędu | `ErrorClass` (`TRANSIENT`, `WAIT`, `PERMANENT`) | Przejściowy (ponawiany automatycznie) / Oczekujący (wznawiany, gdy ustąpi warunek) / Trwały (wymaga właściciela). |
| Identyfikator wymagania | — | `KL-<OBSZAR>-<n>` (Klisza), `CI-<OBSZAR>-<n>` (Ciemnia), `PR-<OBSZAR>-<n>` (protokół). |
| Atestacja pochodzenia | `actions/attest` w `release.yml` | Podpisane przez GitHub poświadczenie, że `klisza.apk` i `ciemnia.exe` zbudował workflow wydania tego repozytorium; sprawdzane przez `gh attestation verify`. (O2) |

## Media i indeks

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Element | `MediaItem` | Pojedyncze zdjęcie lub film widoczny w Kliszy. |
| Zdjęcie | `MediaType.IMAGE` | Element-obraz, w tym GIF i animowany WebP. |
| Film | `MediaType.VIDEO` | Element-wideo. |
| Zdjęcie ruchome | `isMotionPhoto`, `MotionPhoto` | Zdjęcie z osadzonym klipem. W Przeglądarce przytrzymanie uruchamia odtwarzanie klipu. (D1) |
| Indeks | `MediaIndex` | Lokalna baza Room: kopia robocza danych MediaStore plus własne metadane Kliszy. |
| Stan synchronizacji | `IndexSyncEntity` | Wersja MediaStore i zapamiętana generacja, osobno dla każdego wolumenu. (B2) |
| Klucz sortowania | `SortField` (`DATE`, `NAME`, `SIZE`, `PIXEL_AREA`, `DURATION`) | Dane porządkujące siatkę. (B2) |
| Kierunek sortowania | `SortDirection` (`ASCENDING`, `DESCENDING`) | Kolejność rosnąca albo malejąca. (B2) |
| Sortowanie | `MediaSort` | Klucz i kierunek porządkujące elementy, z polską kolacją i naturalnymi liczbami w nazwach. (C6) |
| Synchronizacja | `IndexSync` | Przyrostowe uzgadnianie indeksu z MediaStore (generacje + obserwator zmian). |
| Data wykonania | `takenAt` | Data elementu ustalona przez politykę dat. |
| Znana godzina wykonania | `takenAtHasTime` | Czy wybrane źródło zawiera godzinę; fałsz dla daty z nazwy WhatsAppa i elementu Bez daty. (B6) |
| Polityka dat | `DatePolicy` | Kolejność źródeł daty: data pobrania (pliki zapisane przez aplikacje) → EXIF → MediaStore → nazwa pliku → data modyfikacji. |
| Data pobrania | `DatePolicy.downloadedAtMs`, `DateSource.DOWNLOADED` | Chwila, w której plik zapisany przez aplikację trafił na telefon: wcześniejsza z `DATE_ADDED` i daty modyfikacji. W Szczegółach „Pobranie”. (D-433) |
| Podejrzana data | `isSuspiciousDate` | Wartość przed 1990-01-02 albo po teraz +1 dzień; znacznik elementu oznacza brak wiarygodnego źródła po odrzuceniu takich dat. (B6) |
| Bez daty | `undated` | Element, którego wszystkie źródła daty są podejrzane. Trafia na koniec osi czasu. |
| Źródło daty | `DateSource` (`DOWNLOADED`, `EXIF`, `MEDIA_STORE`, `FILE_NAME`, `MODIFIED`) | Źródło wybrane przez politykę dat; niezależne od aplikacji źródłowej. (B6) |
| Dane z nazwy pliku | `FileNameMetadata`, `FileNameParser`, `FileNameKind` | Rozpoznana lokalna data, znana godzina, rodzaj wzorca i pakiet zrzutu; wzorce: `CAMERA`, `WHATSAPP`, `SCREENSHOT`, `SCREEN_RECORDING`, `OTHER`. (B6) |
| Wymiary | `pixelArea` | Szerokość × wysokość w pikselach. Podstawa sortowania „Wymiary”. |
| Rzeczywisty format | `detectedFormat` | Format rozpoznany z zawartości pliku, a nie z rozszerzenia. |
| Źródło | `sourceApp` | Aplikacja, która utworzyła plik, albo była na ekranie podczas zrzutu. |
| Miniatura | `Thumbnail` | Pomniejszony obraz elementu w siatce. |
| Żądanie miniatury | `ThumbnailRequest`, `ThumbnailLoader` | Wersjonowany odczyt obrazu kafelka, z pamięcią RAM i dyskową `ThumbnailDiskCache`. (C3) |
| Ruch siatki | `GridMotion`, `GridScroll` | Kierunek i wstrzymanie ładowania według zmierzonej szybkości przewijania. (C3) |
| Kolejka miniatur | `GridThumbnails` | Widoczne miniatury przed trzema rzędami w kierunku ruchu; anulowanie po wyjściu i zmianie kierunku. (C3) |
| ThumbHash | `thumbHash` | Około 25-bajtowy rozmyty podgląd, wyświetlany przed załadowaniem miniatury. |
| Odczyt zawartości elementu | `MediaContentReader`, `FormatDetector` | Sygnatura, wymiary, orientacja i ThumbHash przygotowywane dla jednego elementu. (B6) |
| Wymiary po obrocie | `MediaDimensions.displayWidth`, `MediaDimensions.displayHeight` | Wymiary do wyświetlenia; surowe width/height i pixelArea zachowują wartości przed obrotem. (B6) |
| Pamięć źródeł | `SourceAppRepository`, `SourceAppInfo` | Trwale zapisane etykiety i ikony aplikacji źródłowych. (B6) |
| Wzbogacanie elementu | `MediaEnrichment`, `MediaEnrichmentStore` | Odczyt i zapis metadanych po sprawdzeniu, że element nadal wskazuje tę samą wersję pliku. (B6) |
| Kolejka wzbogacania | `MediaEnrichmentQueue` | Niewzbogacone rekordy indeksu, czytane w kolejności: widoczne, najnowsze, pozostałe; wspólne dla pierwszego planu i WorkManagera. (B6) |
| Przebieg wzbogacania | `EnrichmentPass` | Jedna próba przejścia kolejki z liczbą ukończonych, błędnych i oczekujących elementów. (B6) |
| Skrót | `contentHash` | SHA-256 zawartości pliku. Służy do duplikatów i weryfikacji transferu. |
| Hash percepcyjny | `perceptualHash` | Odcisk wyglądu obrazu, używany do wykrywania podobnych zdjęć. |
| Syntetyczne źródło danych | `SyntheticMediaSource` | Prywatne pliki i katalog 10 000 elementów dla testów oraz wariantu benchmark. (B1) |
| Katalog syntetyczny | `SyntheticMediaCatalog`, `SyntheticMediaRecord` | Leniwa lista stabilnych rekordów testowych, niezależna od Room i MediaStore. (B1) |
| Średnia jasność | `meanBrightness` | Średnia luminancja próbki zdjęcia w skali 0–1, używana w kategorii Bardzo ciemne. (H1) |
| Wariancja laplasjanu | `laplacianVariance` | Miara ostrości próbki zdjęcia, używana w kategorii Rozmazane. (H1) |

## Nawigacja i ekrany

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Zdjęcia | `PhotosTab` | Zakładka startowa: siatka wszystkich elementów. |
| Albumy | `AlbumsTab` | Zakładka z kolekcjami i siatką okładek albumów. |
| Stan nawigacji | `NavigationState`, `NavigationViewModel` | Zakładka `GalleryTab`, ekran `GalleryScreen`, otwarty album i zaznaczenie oraz kolejność powrotu. (C2) |
| Siatka | `MediaGrid` | Układ kafelków z elementami. |
| Dane kafelka | `GridMediaItem`, `PhotosState`, `PhotosViewModel` | Lekka projekcja indeksu oraz stan zakładki Zdjęcia, niezależne od przebiegu synchronizacji. (C3) |
| Kafelek | `Tile` | Pojedyncza miniatura w siatce. |
| Wstęga | `PhotosTimeline` | Ciągła oś czasu zakładki Zdjęcia. |
| Grupa wstęgi | `PhotosTimelineGroup`, `PhotosTimelineEntry` | Zakres dnia/miesiąca/Bez daty i mapowanie nagłówków oraz mediów na pozycje i rzędy siatki. (C4) |
| Szybkie przewijanie | `PhotosFastScroll`, `PhotosScroll`, `PhotosScrollTarget`, `PhotosYearMarker` | Uchwyt i dymek daty, geometria przewijania oraz znaczniki lat wstęgi. (C4) |
| Nagłówek dnia / miesiąca | `DateHeader.DAY` / `DateHeader.MONTH` | Lekki podpis grupy na wstędze: dni przy 4 kolumnach, miesiące przy 8 i 12. |
| Gęstość siatki | `GridDensity` (`COLS_4`, `COLS_8`, `COLS_12`) | Liczba kolumn siatki elementów. |
| Punkt zaczepienia siatki | `GridZoomChange.anchor`, `GridZoom`, `GridReflow` | Stabilny element pod środkiem palców oraz przeliczenie kolumny i przewinięcia podczas zmiany gęstości. (C3) |
| Znaczek | `TileBadge` | Mała ikona w rogu kafelka (typ, ulubione, na PC). |
| Tryb zaznaczania | `SelectionMode` | Stan siatki, w którym kafelki się zaznacza zamiast otwierać. |
| Licznik zaznaczenia | `SelectionSummary` | Liczba wybranych elementów, łączny rozmiar i liczba Na PC z bieżących danych siatki. (C5) |
| Przeglądarka | `Viewer` | Pełnoekranowy podgląd elementu. |
| Powiększenie zdjęcia | `ViewerZoom`, `ViewerRegions` | Powiększenie podwójnym tapnięciem lub szczypaniem i dekodowanie widocznego fragmentu. (D1) |
| Interfejs przeglądarki | `ViewerChrome.VISIBLE` | Stan z nagłówkiem i dolnym paskiem. |
| Tryb immersyjny | `ViewerChrome.HIDDEN` | Stan z samym elementem, bez interfejsu i pasków systemowych. |
| Opcje | `ViewerOptionsSheet` | Arkusz z dodatkowymi akcjami przeglądarki. |
| Pasek klatek | `Filmstrip` | Rząd klatek filmu nad dolnym paskiem przeglądarki. |
| Znacznik pozycji | `Playhead` | Pionowy wskaźnik bieżącej pozycji na pasku klatek. |
| Ikonka dźwięku | `AudioIndicator` (`MUTED`, `ON`, `NO_TRACK`) | Stan dźwięku filmu widoczny przed odtworzeniem. |
| Szczegóły | `DetailsPanel` | Pełne informacje o elemencie. |
| Znak wodny | `Watermark`, `WatermarkPreset` | Napis nakładany na kopię zdjęcia. |
| Motyw | `ThemeMode` (`LIGHT`, `DARK`, `SYSTEM`) | Jasny (domyślny), Ciemny, Systemowy. |
| Kolory z tapety | `AppSettings.dynamicColors` | Opcjonalne systemowe kolory akcentów; neutralne powierzchnie i marka pozostają własne. (C1) |
| System projektowy | `KliszaTheme`, `KliszaTypography`, `KliszaShapes`, `KliszaSpacing` | Wspólne motywy, typografia, kształty i odstępy wszystkich ekranów. (C1) |
| Haptyka | `KliszaHaptics`, `KliszaHaptic` | Semantyczne sygnały dotykowe z odpowiednikami dla Androida 13. (C1) |
| Polskie formatowanie | `PolishFormats`, `polishStringResource` | Polskie daty, liczby, jednostki i tekst z niełamliwymi spacjami. (C1) |
| Ustawienia Kliszy | `AppSettings`, `SettingsRepository` | Niezmienny stan preferencji i jego trwały zapis w DataStore. (B2) |
| Okno ciemni | `DarkroomStatusCard` | Ciemna karta stanu w Centrum Ciemni, taka sama w obu motywach. |
| Ekran pierwszego uruchomienia | `OnboardingScreen` | Uprawnienia i ustawienia MIUI przy pierwszym starcie. |
| Krok pierwszego uruchomienia | `OnboardingStep` | Powitanie, dostępy, MIUI, wybór własnych folderów i Gotowe. (B3/B5) |
| Dostęp do mediów | `MediaAccess` | Bieżący odczyt uprawnień do zdjęć, filmów, plików i lokalizacji. (B3) |
| Stan pierwszego indeksowania | `InitialIndexState` | Oczekiwanie, postęp, wynik lub błąd przygotowania indeksu. (B3) |
| Które foldery są twoje? | `ClaimFoldersStep` | Krok pierwszego uruchomienia do hurtowego oznaczenia folderów jako własnych. |

## Albumy i foldery

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Folder | `Folder` | Fizyczny katalog na dysku telefonu. |
| Album | `Album` (`albumId`) | Folder widziany w Kliszy. Identyfikowany stałym ID; ścieżka jest tylko atrybutem. |
| Kolekcja | `Collection` | Zbiór, który nie jest pojedynczym folderem: Ulubione, Filmy, Zrzuty ekranu, Kosz, Prywatne. |
| Kolekcja wirtualna | `VirtualCollection` | Kolekcja bez własnego folderu docelowego (Filmy, Zrzuty ekranu). Nie może być celem przeniesienia. |
| Ulubione | `isFavorite` | Znacznik elementu, nie folder. |
| Właściciel pliku w MediaStore | `ownerPackageName` | Pakiet, który dodał plik; niezależny od źródła rozpoznawanego podczas wzbogacania. (B5) |
| Klasa folderu | `FolderClass` | `SYSTEM` (Systemowy), `APP` (Aplikacji), `OWN` (Własny), `UNKNOWN` (Nieznany). |
| Oznacz jako mój folder | `claimFolder()` | Przeniesienie folderu z klasy `UNKNOWN` do `OWN`. |
| Okładka | `Cover` | Element wybrany jako obraz albumu. |
| Ukryty w Kliszy | `HideScope.APP` | Ukrycie zapisane w bazie Kliszy. |
| Ukryty w systemie | `HideScope.SYSTEM` | Ukrycie plikiem `.nomedia`, działające we wszystkich aplikacjach. |
| Reguła ukrywania | `HideRule` (`BY_FOLDER`, `BY_APP`) | Ukrycie pojedynczego folderu albo wszystkiego od danej aplikacji. |
| Ukryte foldery | `HiddenFoldersScreen` | Ekran w ustawieniach z listą ukryć i ich przywracaniem. |
| Sugestia ukrycia | `CacheFolderSuggestion` | Karta proponująca ukrycie folderów wyglądających na pamięć podręczną aplikacji. |
| Filtr małych obrazków | `smallImageFilter`, `smallImageThresholdPx` | Opcjonalne ukrycie małych obrazów z progiem w pikselach, domyślnie wyłączone. (B2) |
| Dodaj do albumu | `AddToAlbumSheet` | Arkusz wyboru albumu docelowego. |
| Ostatnio używane | `RecentTargets` | Albumy ostatnio wybierane jako cel dodawania. |
| Domyślna akcja dodawania | `AddToAlbumAction` (`ASK`, `MOVE`, `COPY`) | Pytaj, Zawsze przenoś albo Zawsze kopiuj w ustawieniach „Dodaj do albumu”. (B2, E2) |
| Nowy album | `NewAlbumDialog`, `NewAlbumMediaPicker` | Nazwanie własnego albumu i wybór elementów, gdy nie ma zaznaczenia. (E2) |
| Pusty album | `AlbumEntity.isDraft` | Nowy album zapisany w indeksie, oczekujący na pierwszy element. Kafelek pokazuje „Pusty”. (E2) |
| Sortowanie albumów | `AlbumSort` (`LAST_ITEM`, `NAME`, `COUNT`) | Ostatni element, nazwa albo liczba elementów. (B2) |
| Prywatne | `PrivateAlbum` | Album ukryty przed resztą Kliszy, otwierany odciskiem palca lub blokadą ekranu telefonu. |
| Album archiwizowany | `Album.archiveToCiemnia` | Album objęty kopią zapasową w Ciemni. |
| Zachowanie przy nowych plikach | `NewItemsPolicy` (`NONE`, `REMIND`, `AUTO`) | Brak / Przypominaj / Wysyłaj automatycznie. |
| Archiwizuj album | `ArchiveFlow` | Prowadzony przepływ: sprzątanie → wysyłka brakujących → zwolnienie miejsca. |
| Pokaż źródła | `AppSettings.screenshotSources` | Widoczność rzędu filtrów aplikacji źródłowych w Zrzutach ekranu, przełączana w menu ⋮. (D-444) |

## Kosz

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Kosz | `Trash` | Własny folder `/.Klisza/Kosz/` z plikiem `.nomedia`. |
| Retencja | `trashRetention` | Liczba dni do trwałego usunięcia elementu z kosza. |
| Manifest kosza | `trash-manifest.json` | Kopia metadanych kosza obok plików, do odtworzenia stanu po reinstalacji. |
| Wygasanie wstrzymane | `isExpiryHeld` | Element czeka na wysyłkę do Ciemni i nie zostanie trwale usunięty. |
| Przywróć | `restore()` | Powrót elementu na oryginalną ścieżkę. |
| Opróżnij kosz | `emptyTrash()` | Trwałe usunięcie całej zawartości kosza. |

## Sprzątacz i Statystyki

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Sprzątacz | `Cleaner` | Narzędzie podpowiadające, co można usunąć. |
| Kategoria Sprzątacza | `CleanerCategory` | `EXACT_DUPLICATES`, `SIMILAR`, `UNOPENED_LARGE`, `OLD_SCREENSHOTS`, `DARK`, `BLURRY`, `TINY`, `LARGE_VIDEOS`. |
| Duplikaty | `EXACT_DUPLICATES` | Pliki o identycznym skrócie. |
| Podobne | `SIMILAR` | Pliki o zbliżonym hashu percepcyjnym. |
| Duże i nieotwierane | `UNOPENED_LARGE` | Elementy powyżej ustawionego rozmiaru z dostatecznie długą historią bez otwarcia. (H2) |
| Stare zrzuty ekranu | `OLD_SCREENSHOTS` | Zrzuty ekranu starsze od ustawionego progu, pogrupowane według źródła. (H2) |
| Bardzo ciemne | `DARK` | Zdjęcia o średniej jasności poniżej progu. (H2) |
| Rozmazane | `BLURRY` | Zdjęcia o wariancji laplasjanu poniżej progu. (H2) |
| Malutkie obrazki | `TINY` | Zdjęcia z oboma bokami krótszymi od ustawionego progu. (H2) |
| Największe filmy | `LARGE_VIDEOS` | Filmy uporządkowane od największego pliku. (H2) |
| Do zachowania | `keeper` | Egzemplarz w grupie, który Sprzątacz proponuje zostawić. |
| Ignoruj | `CleanerIgnore` | Element wykluczony z przyszłych sugestii. |
| Statystyki | `Stats` | Ekran z liczbami, rekordami i podziałami galerii. |
| Rekord | `StatsRecord` | Element o skrajnej wartości danej miary, pokazywany z miniaturą i dwiema akcjami. (G1) |

## Ciemnia i transfer

| Nazwa w UI / dokumentach | Nazwa w kodzie | Znaczenie |
|---|---|---|
| Centrum Ciemni | `CiemniaHub` | Pełnoekranowy ekran transferów w Kliszy. |
| Wskaźnik Ciemni | `CiemniaStatusIcon` | Ikona w górnym pasku: `CONNECTED`, `TRANSFERRING`, `UNREACHABLE`, `ERROR`. |
| Paczka | `Batch` | Grupa elementów wysłana jedną akcją „Wyślij do Ciemni”. |
| Kolejka | `TransferQueue` | Trwała lista paczek czekających na wysyłkę. |
| W toku | `BatchProgress` | Sekcja aktywnej Paczki z licznikiem, prędkością i pozostałym czasem. (T4) |
| Historia | `history` | Sekcja zakończonych Paczek ze sposobem odbioru elementów. (T4) |
| Zgłoszenie pliku | `FileDeclaration` | Dane wysłane przed wysyłką kawałków, zachowywane do wznowienia tego samego identyfikatora. (T3) |
| Dane źródła wysyłki | `TransferSource` | Bieżący rekord elementu, wpis Kosza i album używany przy zgłoszeniu. (T3) |
| Tryb kolejki | `QueueMode` (`IMMEDIATE`, `MANUAL`) | „Wysyłaj od razu” / „Zbieraj i wyślij ręcznie”. |
| Stan transferu | `TransferState` | `QUEUED` W kolejce, `SENDING` Wysyłanie, `VERIFYING` Weryfikacja, `RECEIVED` Odebrano, `FAILED` Błąd, `CANCELLED` Anulowano, `PAUSED` Wstrzymano (Paczka). |
| Potwierdzenie odbioru | `Receipt` | Komunikat Ciemni: plik jest pod ostateczną nazwą i ma zgodny skrót. |
| Sposób odbioru | `ReceiptVia` (`UPLOAD`, `COPY`, `DEDUP`) | Wysyłka, kopia na PC albo już istniejący plik; odwzorowanie kontraktu w indeksie. (B2) |
| Na PC | `isOnPc` | Element ma potwierdzenie odbioru. |
| Wyślij brakujące | `sendMissing()` | Wysyłka tylko elementów bez potwierdzenia odbioru. |
| Usuń po potwierdzeniu odbioru | `DeleteAfterReceipt` | Usunięcie do kosza od razu, trwałe dopiero po odbiorze. Ten sam mechanizm obsługuje „Wyślij i zwolnij miejsce”. |
| Koordynator usuwania | `DeleteCoordinator` | Jedyna droga usuwania elementów w Kliszy. |
| Poziom ostrzeżeń | `DeleteWarningLevel` (`OFF`, `ARCHIVED_ONLY`, `ALL`) | Wyłączony / Tylko albumy archiwizowane / Wszystko. |
| Parowanie | `Pairing` | Jednorazowe powiązanie Kliszy z Ciemnią kodem QR. |
| Okno parowania | `PairingWindow` | Natywne okno Ciemni z QR, danymi komputera i czasem ważności kodu. (R6) |
| Sparowane urządzenie | `PairedDevice` | Druga strona zapamiętana po parowaniu. |
| Przypięty certyfikat | `pinnedCertFingerprint` | Odcisk certyfikatu Ciemni zapisany przy parowaniu. |
| Identyfikator Ciemni | `ciemniaId` | Pierwsze 16 znaków szesnastkowych odcisku certyfikatu Ciemni. |
| Kod parowania | `pairingToken` | Jednorazowy token w kodzie QR, ważny 5 minut. |
| Token urządzenia | `deviceToken` | Stały sekret Kliszy wydany przy parowaniu, wysyłany z każdym żądaniem. |
| Wersja protokołu | `protocolVersion` | Liczba całkowita z `docs/PROTOCOL.md`, wymieniana przy każdym połączeniu. |
| Katalog roboczy | `.ciemnia/tmp` | Ukryty katalog w folderze zapisu na pliki `.part` w trakcie odbioru. |
| Testuj połączenie | `Diagnostics` | Łańcuch kontroli od Wi-Fi do testu przepustowości. |
| Dziennik zdarzeń | `EventLog` | Ostatnie zdarzenia transferu, z przyciskiem „Kopiuj dziennik”. |
| Zasobnik | `tray` | Ikona Ciemni w obszarze powiadomień Windows. |
| Odbieranie | `receiving` | Włączone: port otwarty, Ciemnia ogłasza się w sieci. Wyłączone: ani jedno, ani drugie. |
| Folder zapisu | `save_root` | Katalog na PC, do którego trafiają odebrane pliki. |
| Układ podfolderów | `SubfolderLayout` | `None` Brak, `YearMonth` Rok\Miesiąc, `YearMonthDay` Rok\Miesiąc\Dzień, `ByAlbum` Według albumu. |
| Przypisanie folderów | `album_folder_map` | Trwałe powiązanie `albumId` z podfolderem na PC. |
| Strażnik plików | `file_guard` | Kontrola typu, zawartości i nazwy każdego odbieranego pliku. |
| Lista dozwolonych typów | `ALLOWED_TYPES` | Jedyne formaty, które Ciemnia przyjmuje. |
| Dziennik odbiorów | `receipt_log` | Skróty i ścieżki odebranych plików, do deduplikacji i sprawdzania obecności. |
| Autostart | `autostart` | Wpis w kluczu autostartu bieżącego użytkownika. Dawniej „Uruchamiaj razem z Windowsem” (D-389). |
| Konfiguracja Ciemni | `Config`, `ConfigStore` | Ustawienia PC zapisane atomowo w `config.toml`. (R5) |
| O programie Ciemnia | `AboutWindow` | Okno z wersją aplikacji i protokołu oraz czytelnymi licencjami zależności. (R11) |
| Tryb powiadomień | `NotificationMode` (`All`, `CompletionOnly`, `Off`) | Wszystkie / Tylko zakończenie / Wyłączone. (R5) |
| Powiadomienie | `Notification`, `NotificationAction` | Komunikat zasobnika Windows z tekstem i akcją kliknięcia: brak, menu albo folder. (R6) |
| Magazyn sekretów | `SecretFiles`, `SecretProtection` | Trwały certyfikat, chroniony klucz i skrót tokenu urządzenia; ochrona Windows przez DPAPI. (R5) |
| Stan zasobnika | `TrayStatus`, `TrayError` | Gotowa / odbieranie / wstrzymana / niesparowana / błąd; wybór ikony i podpowiedzi Windows. (R5) |
| Motyw paska zadań | `TaskbarTheme` (`Light`, `Dark`) | Jasny lub ciemny pasek Windows, odczytywany z SystemUsesLightTheme. (R5) |
| Postęp odbierania | `TransferProgress` | Liczba odebranych elementów, liczba wszystkich elementów i szybkość w MB/s. (R5) |
| Sesja zapisu | `ChunkOutput` | Uchwyt, pracownik, kontekst SHA-256 i trzy bufory 1 MiB utrzymywane pomiędzy PUT tego samego pliku; koniec PUT jest barierą. (R10) |
| Ikona zasobnika | `TrayIcon`, `TraySender` | Natywna ikona Windows oraz skrzynka ostatniego stanu budząca wątek UI komunikatem. (R5) |
| Klient protokołu | `CiemniaClient` | Sprawdza stan sieci, wykrywa sparowaną Ciemnię i otwiera sesję TLS. (T1) |
| Adres Ciemni | `CiemniaAddress` | Lokalny IPv4 i port Ciemni z wykrywania, ostatniego połączenia, kodu parowania albo ustawień. (T1) |
| Komunikat po wysłaniu | `AppSettings.sendNotice`, `EnqueueResult.Added.queuedBehind` | Pasek po „Wyślij do Ciemni”: „Wysyłanie”, gdy Paczka wychodzi od razu, albo „Dodano do kolejki”, gdy czeka; można go wyłączyć. (D-442) |

## Stałe etykiety UI

Te napisy mają brzmieć dokładnie tak w każdym miejscu interfejsu.

| Etykieta | Gdzie |
|---|---|
| Wyślij do Ciemni | Dolny pasek przeglądarki, pasek akcji zaznaczania |
| Dodaj do albumu | Opcje przeglądarki, pasek akcji zaznaczania |
| Wyjmij z Prywatnych | Opcje Przeglądarki i pasek akcji zaznaczania w Prywatnych (E5) |
| Przenieś · Kopiuj · Anuluj | Okienko po wyborze albumu docelowego |
| Cofnij | Pasek po operacjach na plikach |
| Usuń | Przeglądarka i pasek akcji zaznaczania (F1); także czerwony przycisk w pytaniu „Usunąć N elementów?” (D-445) |
| Przywróć | Pasek akcji zaznaczania w Koszu (F2) |
| Usuń album | Menu i potwierdzenie usunięcia albumu (F4) |
| Usuń na zawsze | Pasek akcji zaznaczenia i potwierdzenie w Koszu (F4) |
| Opróżnij kosz | Akcja widoku Kosza (F4) |
| Otwórz kosz · Przywróć wszystkie | Akcje powiadomienia Kosza (F3) |
| Kosz: przechowuj przez | Pliki w Ustawieniach (F3) |
| Powiadomienia Kosza | Powiadomienia w Ustawieniach (F3) |
| Przejdź | Pasek po przeniesieniu albo skopiowaniu do albumu (E2) |
| Nowy album | Arkusz Dodaj do albumu i tytuł okna nazywania albumu (E2) |
| Dodaj album | Rząd skrótów zakładki Albumy, między Prywatnymi a Koszem. Etykietę podał właściciel (D-383) |
| +N | Obok liczby pod okładką albumu: elementy dodane do folderu od północy. Czytnik ekranu czyta „Dziś dodano: N” (D-384) |
| Zmień nazwę | Menu własnego albumu i Opcje Przeglądarki (E3) |
| Ustaw okładkę | Menu albumu (E3) |
| Ustaw jako okładkę albumu | Opcje Przeglądarki (E3) |
| Usuń po potwierdzeniu odbioru | Ostrzeżenie przed usunięciem niewysłanych |
| Ostrzeżenia przed usunięciem | Pliki w Ustawieniach (T5) |
| Usuń tylko te, które już dotarły | Ostrzeżenie przed usunięciem niewysłanych (grupa) |
| Usuń wszystko mimo to | Ostrzeżenie przed usunięciem niewysłanych |
| Pomiń prywatne · Wyślij mimo to | Ostrzeżenie przy wysyłce elementów z Prywatnych |
| Oznacz jako mój folder | Menu albumu klasy Nieznany |
| Ukryj zamiast usuwać | Ostrzeżenie przy usuwaniu albumu klasy Aplikacji |
| Testuj połączenie · Rozłącz Kliszę | Okno ciemni w Centrum Ciemni. „Rozłącz Kliszę” usuwa sparowanie tak jak „Zapomnij Ciemnię” w Ustawieniach (D-374) |
| Aparat, filmy i zrzuty | Pierwsza sekcja Albumów: albumy aparatu, Filmy i Zrzuty ekranu (D-376) |
| Ponów | Centrum Ciemni, ponowienie nieudanych transferów (T3) |
| Wyślij kolejkę | Centrum Ciemni, wysyłka oczekujących Paczek w trybie ręcznym (T4) |
| Wstrzymaj · Wznów · Anuluj · Ponów nieudane | Centrum Ciemni, akcje Paczki (T4) |
| Wyślij teraz · Pomiń · Usuń z kolejki | Centrum Ciemni, akcje elementu Paczki (T4) |
| Sprawdź obecność na PC | Historia w Centrum Ciemni (T4) |
| Skanuj kod · Sparuj | Menu Centrum Ciemni i parowanie przed pierwszym sparowaniem (T2, D-430) |
| Kolejka | Menu Centrum Ciemni i tytuł strony kolejki (D-430) |
| Pokaż całą historię | Menu Centrum Ciemni (D-430, D-443) |
| Dziennik zdarzeń | Menu Centrum Ciemni i tytuł strony dziennika (D-443) |
| Wysyłanie N elementów do Ciemni | Pasek po „Wyślij do Ciemni”, gdy Paczka wychodzi od razu (D-442) |
| Komunikat po wysłaniu do Ciemni | Ciemnia w Ustawieniach, przełącznik paska po wysyłce (D-442) |
| Pokaż źródła | Menu ⋮ Zrzutów ekranu, z przełącznikiem (D-444) |
| Adres ręczny · Zapomnij Ciemnię | Ciemnia w Ustawieniach (T2) |
| Wyślij brakujące | Menu albumu archiwizowanego |
| Archiwizuj album | Menu albumu |
| Pokaż w siatce | Statystyki, Sprzątacz |
| Pokaż wszystkie (N) · Zwiń | Rozdzielczości filmów w Statystykach, gdy jest ich więcej niż 10 (D-434) |
| Uprzątnij album | Menu albumu (H2) |
| Zaznacz sugerowane | Widok kategorii Sprzątacza (H2) |
| Zostaw | Plakietka egzemplarza do zachowania (H2) |
| Ignoruj · Ignoruj grupę | Widok kategorii Sprzątacza (H2) |
| Wyczyść listę ignorowanych | Ustawienia Sprzątacza (H2) |
| Kopiuj dziennik | Centrum Ciemni |
| O programie Ciemnia | Menu zasobnika i tytuł okna informacji Ciemni |
| Powiększ · Oddal | Akcje czytnika ekranu na zdjęciu w Przeglądarce |
| Odtwórz zdjęcie ruchome | Akcja przytrzymania dostępna w czytniku ekranu w Przeglądarce |
| Opcje | Trzy pionowe kropki w prawym górnym rogu Przeglądarki; arkusz nie ma tytułu (D-392, D-431) |
| Szczegóły | Dolny pasek Przeglądarki, ostatnia ikona po prawej (D-431) |
| Ulubione | Dolny pasek Przeglądarki i pasek akcji zaznaczania |
| Ustaw jako tapetę | Opcje Przeglądarki dla zdjęcia |
| Kopiuj | Opcje Przeglądarki dla zdjęcia poza Prywatnymi i przytrzymanie zdjęcia przez 1,5 s: zdjęcie trafia do schowka (D-386, D-392) |
| Edytuj | Dolny pasek Przeglądarki, pierwsza ikona po lewej; do czasu edytora komunikat o kolejnej wersji, osobny dla zdjęć i filmów (D-392, D-431) |
| Udostępnij | Opcje Przeglądarki |
| Otwórz za pomocą | Opcje Przeglądarki |
| Znak wodny | Opcje Przeglądarki i pasek akcji zaznaczania (D6) |
| Zapisz jako preset | Edytor Znaku wodnego (D6) |
