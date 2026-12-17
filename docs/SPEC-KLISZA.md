# Specyfikacja Kliszy

Klisza to galeria zdjęć i filmów na Androida, dopasowana do jednego właściciela i jednego urządzenia (D-019). Ma wyglądać i działać jak aplikacja z 2026 roku.

- Komunikację z Ciemnią opisuje `docs/PROTOCOL.md`, wygląd `docs/DESIGN.md`, pojęcia `docs/SLOWNIK.md`, a uzasadnienia `docs/DECISIONS.md`.
- Wymagania mają identyfikatory `KL-<OBSZAR>-<n>`.
- Teksty interfejsu w cudzysłowach są obowiązujące. Etykiety ze słownika („Stałe etykiety UI”) muszą brzmieć dokładnie tak.

## 1. Zakres

**W zakresie pętli 1:**
- wstęga zdjęć i albumy;
- przeglądarka zdjęć i filmów;
- organizacja: albumy, przenoszenie, kopiowanie, zmiana nazw, ukrywanie;
- album Prywatne;
- kosz z własną retencją;
- Statystyki;
- Sprzątacz;
- znak wodny na zdjęciach;
- pełna współpraca z Ciemnią: parowanie, kolejka, Centrum Ciemni, archiwizacja albumów.

**Poza zakresem pętli 1:** pozycje z sekcji 13 w `docs/DECISIONS.md`, w szczególności selekcja, edycja zdjęć, przycinanie filmów, albumy wirtualne, wyszukiwanie i mapa.

## 2. Platforma i budowanie

- **KL-PLATFORMA-1** Identyfikator aplikacji `pl.nightbosman.klisza`, nazwa „Klisza”. `minSdk 33`, `targetSdk` i `compileSdk 37` (D-002, D-019).
- **KL-PLATFORMA-2** Stos: Kotlin, Jetpack Compose, Material 3 z M3 Expressive, Coil 3, Media3 ExoPlayer, Telephoto, Room, DataStore, WorkManager, coroutines i Flow (D-018, D-020).
- **KL-PLATFORMA-3** Jedna aktywność, nawigacja w Compose. Architektura z jednokierunkowym przepływem danych: ViewModel wystawia niezmienny stan jako `StateFlow`, a interfejs wysyła zdarzenia. Wybór biblioteki do wstrzykiwania zależności należy do agenta i trafia do dziennika decyzji.
- **KL-PLATFORMA-4** Teksty interfejsu leżą w zasobach `strings.xml`, z polskim jako jedynym językiem. Nigdy nie są wpisane w kod. Daty i liczby formatuje się w lokalizacji `pl-PL`.
- **KL-PLATFORMA-5** Build release ma R8 w trybie pełnym, Baseline Profiles i podpis kluczem z D-002. Build debug ma inny identyfikator (`.debug`), żeby oba mogły być zainstalowane jednocześnie.
- **KL-PLATFORMA-6** Interfejs jest edge-to-edge. Klisza prosi o odświeżanie 120 Hz przez API okna (D-022, D-024).
- **KL-PLATFORMA-7** Funkcje z API wyższego niż 33 są wywoływane warunkowo: lokalne uprawnienie sieciowe (D-021) i animacje predictive back.

## 3. Indeks i dane

### 3.1 Źródło prawdy i synchronizacja

- **KL-INDEKS-1** MediaStore jest jedynym źródłem prawdy o plikach (D-025). Room przechowuje:
  - **kopię roboczą elementów:** identyfikator MediaStore, ścieżkę, typ, rozmiar, wymiary, czas trwania, daty ze wszystkich źródeł, `takenAt`, `detectedFormat`, `sourceApp`, `thumbHash`;
  - **własne metadane:**
    - ulubione;
    - albumy (`albumId`, ścieżka, klasa folderu, okładka, sortowanie, ukrycie, archiwizacja, `NewItemsPolicy`);
    - reguły ukrywania;
    - kosz;
    - kolejka i paczki;
    - potwierdzenia odbioru;
    - liczniki otwarć;
    - ignorowane przez Sprzątacz;
    - presety znaku wodnego;
    - pamięć podręczna aplikacji źródłowych (nazwa i ikona);
    - dziennik zdarzeń.

  Ustawienia leżą w DataStore.
- **KL-INDEKS-2** Pierwsze indeksowanie przechodzi przez całe MediaStore z widocznym postępem. Siatka pokazuje elementy w miarę ich napływu i nie czeka na koniec.
- **KL-INDEKS-3** Kolejne synchronizacje są przyrostowe:
  - zapamiętana generacja MediaStore (`getGeneration`), z pobieraniem tylko zmian;
  - obserwator zmian MediaStore z odczekaniem 300 ms przed reakcją, żeby seria zmian wywołała jedną synchronizację;
  - przy starcie siatka rysuje się z Room, a synchronizacja biegnie w tle (D-033).
  - Pełny skan jest dozwolony tylko po zmianie wersji MediaStore albo braku zapamiętanej generacji.
- **KL-INDEKS-4** Liczniki, okładki i siatki aktualizują się na żywo, także przy otwartych arkuszach (D-025).
- **KL-INDEKS-5** Wzbogacanie w tle, kolejno według priorytetu:
  1. elementy widoczne na ekranie;
  2. najnowsze;
  3. pozostałe.

  Wzbogacanie obejmuje:
  - daty z EXIF i z nazwy pliku;
  - uzupełnienie wymiarów 0×0 z nagłówka pliku (D-027);
  - rzeczywisty format (D-028);
  - ThumbHash;
  - źródło (D-030);
  - na potrzeby Sprzątacza: hash percepcyjny, średnią jasność, wariancję laplasjanu.

  Skrót SHA-256 jest liczony tylko wtedy, gdy jest potrzebny: dla duplikatów (D-067) i do transferu.
- **KL-INDEKS-6** Wzbogacanie działa przy otwartej aplikacji z niskim priorytetem, a w tle przez WorkManager z warunkiem „ładowanie albo bateria nie jest niska”. Jest wznawialne i nadrabiane przy otwarciu (D-022).

### 3.2 Daty, wymiary, formaty, źródło

- **KL-DANE-1** Polityka dat według D-026. Rozpoznawane wzorce nazw plików:
  - `Screenshot_RRRR-MM-DD-GG-MM-SS-mmm_<pakiet>.<roz>` (zrzut MIUI);
  - `IMG_RRRRMMDD_GGMMSS*` i `VID_RRRRMMDD_GGMMSS*` (aparat);
  - `IMG-RRRRMMDD-WAnnnn*` i `VID-RRRRMMDD-WAnnnn*` (WhatsApp; z nazwy bierze się tylko data, godzina nieznana);
  - `Screenrecorder-RRRR-MM-DD-GG-MM-SS-mmm*` (nagranie ekranu MIUI; wzorzec do potwierdzenia na prawdziwej nazwie od właściciela).

  Data bez godziny daje `takenAt` w południe czasu lokalnego. Dzięki temu nie przeskakuje na sąsiedni dzień przy przeliczaniu stref.

  Plik zapisany przez aplikację ma datę pobrania, czyli wcześniejszą z `DATE_ADDED` i daty modyfikacji. Ma ona pierwszeństwo przed EXIF i `DATE_TAKEN`, więc świeżo pobrany film trafia na oś czasu w chwili pobrania. Dotyczy to plików, których właściciel w MediaStore nie jest aparatem ani Kliszą, leżących poza `DCIM/` i `Pictures/Screenshots/`, z nazwą bez wzorca aparatu, zrzutu, nagrania ekranu ani WhatsAppa (D-433).
- **KL-DANE-2** Wartość jest podejrzana, gdy wypada przed 1990-01-02 albo później niż teraz plus 1 dzień. Taka wartość jest odrzucana i bierze się następne źródło. Gdy wszystkie źródła są podejrzane, element trafia do grupy „Bez daty” (D-026).
- **KL-DANE-3** Wymiary według D-027. Wyświetlane wymiary uwzględniają obrót z EXIF i rotację wideo, a pole w pikselach od obrotu nie zależy.
- **KL-DANE-4** Rzeczywisty format pochodzi z sygnatury zawartości, według tabeli z PROTOCOL sekcja 8. Rozbieżność z rozszerzeniem jest widoczna w Szczegółach, np. „WebP (rozszerzenie .jpg)” (D-028).
- **KL-DANE-5** Źródło według D-030. Przypadek testowy z urządzenia: `Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg` daje źródło „Instagram”, datę 2026-10-03 03:50:09.785 i typ „Zrzut ekranu”.

### 3.3 Albumy i klasy folderów

- **KL-ALBUM-1** Album ma stały `albumId` (D-031). Gdy Klisza sama przenosi albo zmienia nazwę, aktualizuje ścieżkę w tym samym wpisie. Folder, który zniknął z zewnątrz, zostawia wpis z ustawieniami na 90 dni. Pojawienie się folderu pod tą samą ścieżką w tym czasie przywraca ustawienia.
- **KL-ALBUM-2** Klasy folderów według D-032. Lista `SYSTEM` na urządzeniu referencyjnym:
  - `DCIM/Camera`,
  - `DCIM/Screenshots`,
  - `DCIM/ScreenRecorder`,
  - `Pictures/Screenshots`,
  - `Movies`,
  - `Download`,
  - `Pictures` (sam katalog główny),
  - `DCIM` (sam katalog główny).

  Lista jest konfigurowalna w kodzie i rozszerzalna wpisem do dziennika decyzji.
- **KL-ALBUM-3** Klasa `APP` obejmuje:
  - wszystko pod `Android/media/<pakiet>/`;
  - foldery, w których większość plików według MediaStore utworzyła jedna aplikacja inna niż Klisza, galerie i menedżery plików;
  - foldery ze znanej listy (np. `Pictures/Instagram`, `Pictures/Messenger`, `Pictures/Twitter`).
- **KL-ALBUM-4** „Oznacz jako mój folder” i krok „Które foldery są twoje?” (D-107) przenoszą foldery z `UNKNOWN` do `OWN`. Cofnięcie oznaczenia jest dostępne w menu albumu.

## 4. Uprawnienia i pierwsze uruchomienie

- **KL-START-1** Ekran pierwszego uruchomienia prowadzi przez kroki, a każdy pokazuje jedno zdanie wyjaśnienia „po co”:
  1. **Powitanie:** ikona Kliszy i jedno zdanie o aplikacji.
  2. **Zdjęcia i filmy:** `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`. Bez nich Klisza nie działa, więc tego kroku nie da się pominąć.
  3. **Dostęp do wszystkich plików:** `MANAGE_EXTERNAL_STORAGE`, przez systemowy ekran ustawień. Potrzebny do kosza, Prywatnych, ukrywania i zmiany nazw folderów.
  4. **Zarządzanie multimediami:** `MANAGE_MEDIA`, przez systemowy ekran ustawień. Usuwa systemowe okienka potwierdzeń.
  5. **Lokalizacja w zdjęciach:** `ACCESS_MEDIA_LOCATION`. Opcjonalne.
  6. **Ustawienia MIUI** (tylko na MIUI):
     - Autostart;
     - bateria „Bez ograniczeń”;
     - powiadomienia wyskakujące.

     Każdy przycisk prowadzi bezpośrednio do właściwego ekranu.
  7. **„Które foldery są twoje?”** (D-107). Opcjonalny.
  8. **Gotowe:** postęp pierwszego indeksowania i przejście do Zdjęć.
- **KL-START-2** Kroki 3–6 można pominąć, ale funkcje, które ich wymagają, pokazują wtedy w miejscu użycia baner z przyciskiem „Nadaj dostęp”, zamiast cicho nie działać.
- **KL-START-3** Bezpośrednie przejścia do ekranów MIUI (Autostart, oszczędzanie baterii) zmieniają się między wersjami systemu. Każde ma zapasowe przejście do ekranu szczegółów aplikacji w ustawieniach systemu.
- **KL-START-4** O `POST_NOTIFICATIONS` Klisza prosi przy pierwszej wysyłce do Ciemni albo przy pierwszym usunięciu do kosza, a o `CAMERA` przy pierwszym skanowaniu kodu parowania (D-023). Nigdy przy pierwszym uruchomieniu.
- **KL-START-5** W Ustawieniach pozycja „Sprawdź uprawnienia i ustawienia MIUI” otwiera ten sam przepływ ponownie. Kroki już spełnione są oznaczone ✓.

## 5. Nawigacja

- **KL-NAWIGACJA-1** Układ zgodny z D-036:
  - **Górny pasek:** zakładki „Zdjęcia” (lewa, startowa) i „Albumy”. Po prawej wskaźnik Ciemni, a za nim menu z pozycjami „Sprzątacz”, „Statystyki”, „Ustawienia”.
  - **Przełączanie zakładek:** tapnięciem albo przesunięciem palca w bok.
  - **Ukrywanie paska:** pasek chowa się przy przewijaniu w dół i wraca przy przewijaniu w górę.
- **KL-NAWIGACJA-2** Gest wstecz:
  - w trybie zaznaczania kończy zaznaczanie;
  - w albumie wraca do Albumów;
  - w zakładce Albumy przechodzi do Zdjęć;
  - w Zdjęciach zamyka aplikację.
- **KL-NAWIGACJA-3** Klisza obsługuje dwa wejścia z zewnątrz:
  - **Intencje `ACTION_VIEW`** dla `image/*` i `video/*` (D-024). Otwierają przeglądarkę z tym elementem. Jeśli element jest w indeksie, przesuwanie działa w obrębie jego albumu. Jeśli go nie ma (np. plik spoza MediaStore), przeglądarka pokazuje tylko ten jeden element.
  - **Adresy `ciemnia://pair`:** otwierają parowanie (PR-PAROWANIE-7).
- **KL-NAWIGACJA-4** Każda pozycja „Pokaż w siatce” (Statystyki, Sprzątacz, Centrum Ciemni) otwiera album elementu przewinięty do niego, z krótkim podświetleniem kafelka.

## 6. Zakładka Zdjęcia

- **KL-ZDJECIA-1** Zawartość według D-105: wszystkie elementy poza ukrytymi, Prywatnymi, koszem i elementami odfiltrowanymi filtrem małych obrazków.
- **KL-ZDJECIA-2** Nagłówki przy sortowaniu po dacie:
  - **4 kolumny: nagłówki dni**
    - „Dziś” i „Wczoraj”;
    - w bieżącym roku np. „Sobota, 3 października”;
    - w latach poprzednich „Sobota, 3 października 2025”.
  - **8 i 12 kolumn: nagłówki miesięcy**, np. „Październik 2026”.
  - Grupa „Bez daty” jest na końcu.
- **KL-ZDJECIA-3** Pułapka językowa, którą trzeba obsłużyć: polskie nazwy miesięcy mają dwie formy.
  - **Dopełniacz** („3 października”) daje wzorzec `MMMM`.
  - **Mianownik** („październik 2026”) daje wzorzec samodzielny `LLLL`.

  Nagłówek miesiąca używa `LLLL` i wielkiej litery na początku. Inaczej powstaje błędne „Października 2026”. Test jednostkowy sprawdza wszystkie 12 miesięcy w obu formach.
- **KL-ZDJECIA-4** Nagłówek rozpoczyna nowy rząd. Każdy dzień i każdy miesiąc zaczyna się od lewej krawędzi, a niepełny rząd poprzedniej grupy zostaje niepełny.
- **KL-ZDJECIA-5** Szybkie przewijanie:
  - uchwyt przy prawej krawędzi pojawia się po rozpoczęciu przewijania;
  - dymek pokazuje miesiąc i rok (przy sortowaniu po dacie) albo klucz sortowania (D-039);
  - przy 12 kolumnach na torze uchwytu są znaczniki lat.
- **KL-ZDJECIA-6** Sortowanie według D-039, z globalnym ustawieniem domyślnym. Sortowanie inne niż po dacie daje płaską siatkę bez nagłówków.
- **KL-ZDJECIA-7** Stany puste:
  - brak uprawnień: wyjaśnienie i przycisk „Nadaj dostęp”;
  - brak elementów: „Tu pojawią się twoje zdjęcia i filmy”;
  - trwa pierwsze indeksowanie: siatka napełnia się na bieżąco i pokazuje cienki pasek postępu pod górnym paskiem.

## 7. Siatka: zasady wspólne

Dotyczy wszystkich siatek elementów: Zdjęć, albumów, kolekcji, kosza, Prywatnych i Sprzątacza.

- **KL-SIATKA-1** Gęstość 4, 8 albo 12 kolumn, zmieniana szczypaniem z animowanym przeskokiem. Element pod palcami pozostaje pod palcami. Domyślnie 4 (ustawienie), jeden poziom dla wszystkich siatek elementów (D-037).
- **KL-SIATKA-2** Kafelek jest kwadratowy, przycięty do środka, z odstępem 2 dp. Miniatury mają rozmiar dopasowany do gęstości: około 270, 135 i 90 px (D-033).
- **KL-SIATKA-3** Znaczki według D-038. Wymiary, ikony i gradient określa DESIGN.md.
- **KL-SIATKA-4** Ładowanie miniatur według D-033:
  - pamięć podręczna na dysku do 512 MB, z usuwaniem najdawniej używanych;
  - pamięć podręczna w RAM według rozmiaru dostępnej pamięci;
  - bitmapy sprzętowe;
  - ThumbHash jako zastępnik;
  - wstępne ładowanie kilku rzędów w kierunku przewijania;
  - anulowanie żądań poza ekranem;
  - wstrzymanie ładowania przy przewijaniu szybszym niż próg ustalony pomiarem.
- **KL-SIATKA-5** Zaznaczanie według D-040:
  - przytrzymanie rozpoczyna zaznaczanie, przeciąganie zaznacza zakres z autoprzewijaniem;
  - tapnięcie nagłówka dnia zaznacza dzień, a nagłówka miesiąca cały miesiąc;
  - licznik „Zaznaczono N · rozmiar · M na PC”;
  - pasek akcji: Wyślij do Ciemni, Usuń, Dodaj do albumu, Ulubione, Udostępnij;
  - przy zaznaczaniu dostępna jest haptyka.
- **KL-SIATKA-6** Dostępność: każdy kafelek ma opis dla czytnika ekranu, np. „Film, 0:42, 3 października 2026, ulubiony”. Znaczki mają opisy tekstowe.

## 8. Zakładka Albumy

- **KL-ALBUMY-1** Układ od góry:
  1. **Rząd kolekcji:** Ulubione, Filmy, Zrzuty ekranu, Kosz, Prywatne (z kłódką, bez okładki i licznika).
  2. **Karta sugestii ukrycia**, gdy jest co sugerować (D-058).
  3. **Siatka okładek albumów** w sekcjach:
     - Aparat;
     - „Moje albumy” (`OWN`);
     - „Pozostałe” (`SYSTEM` poza Aparatem, `UNKNOWN`, `APP`).
- **KL-ALBUMY-2** Siatka albumów ma 2 albo 3 kolumny (ustawienie) i alternatywny widok listy z miniaturami.
  - Kafelek albumu zawiera okładkę, nazwę w najwyżej 2 liniach i liczbę elementów.
  - Album archiwizowany ma pierścień postępu z licznikiem albo plakietkę „N nowych, niewysłanych” (D-101).
  - Sortowanie albumów w sekcji: ostatni element (domyślnie), nazwa albo liczba elementów.
- **KL-ALBUMY-3** Kolekcje:
  - **Ulubione:** wszystkie ulubione poza Prywatnymi (D-106);
  - **Filmy:** wszystkie filmy z wyłączeniami jak na wstędze;
  - **Zrzuty ekranu:** według D-060, z filtrami aplikacji źródłowej (ikona i nazwa) nad siatką. Menu ⋮ ma przełącznik „Pokaż źródła” (domyślnie włączony); wyłączenie chowa filtry i zdejmuje aktywny filtr (D-444);
  - **Kosz:** sekcja 13;
  - **Prywatne:** sekcja 12.
- **KL-ALBUMY-4** Wnętrze albumu to siatka z gęstością globalną, sortowaniem albumu i nagłówkami dni lub miesięcy jak na wstędze. Menu albumu, przy czym pozycje zależą od klasy folderu (D-032):
  - „Sortuj”;
  - „Ustaw okładkę”;
  - „Zmień nazwę” (`OWN`);
  - „Oznacz jako mój folder” (`UNKNOWN`) albo „Cofnij oznaczenie” (oznaczone);
  - „Ukryj”;
  - „Archiwizuj w Ciemni”, a dla albumu archiwizowanego „Ustawienia archiwizacji”;
  - „Wyślij brakujące”;
  - „Archiwizuj album”;
  - „Uprzątnij album”;
  - „Usuń album”.
- **KL-ALBUMY-5** Ustawienia archiwizacji to arkusz z flagą archiwizacji i wyborem „Zachowanie przy nowych plikach”: Brak, Przypominaj (domyślnie), Wysyłaj automatycznie (D-101).

## 9. Przeglądarka

- **KL-PRZEGLADARKA-1** Otwarcie z kafelka to przejście współdzielonego elementu: miniatura z pamięci płynnie rośnie do pełnego ekranu, a pełna rozdzielczość podmienia ją po zdekodowaniu (D-033). Przesuwanie w bok przechodzi do sąsiednich elementów w kolejności siatki źródłowej. Sąsiedzi są ładowani wstępnie.
- **KL-PRZEGLADARKA-2** Stan startowy jest ustawieniem (domyślnie z interfejsem). Tapnięcie przełącza stany, a przy odtwarzanym filmie wstrzymuje go (D-440). Tryb immersyjny chowa paski systemowe, które wysuwają się na chwilę po przeciągnięciu od krawędzi (D-041). Interfejs Kliszy chowa się i wraca razem z paskami systemu, w tym samym ruchu (D-392).
- **KL-PRZEGLADARKA-3** Nagłówek w stanie z interfejsem:
  - **linia 1:** data i godzina według polityki dat, np. „Sobota, 3 października 2026 · 03:50”. Dla elementu bez godziny (data tylko z nazwy WhatsAppa) sama data;
  - **linia 2:** źródło z ikoną aplikacji, np. „Zrzut ekranu · Instagram”, „Aparat”, „Pobrane · Chrome”. Plik zapisany przez aplikację ma zawsze postać „Pobrane · aplikacja”, niezależnie od folderu, więc zdjęcia i filmy z jednej aplikacji mają ten sam podpis (D-432). Przy nieznanym źródle linia jest pusta.
- **KL-PRZEGLADARKA-4** Dolny pasek ma zawsze pięć przycisków, od lewej: „Edytuj” (do czasu edytora komunikat o kolejnej wersji, osobny dla zdjęć i filmów), „Ulubione”, „Wyślij do Ciemni”, „Usuń” i „Szczegóły”. „Opcje” to trzy pionowe kropki w prawym górnym rogu nagłówka (D-392, D-431). Ulubione przełącza się z animacją wypełnienia serca. Usunięcie przechodzi przez koordynator usuwania (sekcja 16), po potwierdzeniu (KL-USUWANIE-3), i przechodzi do następnego elementu.
- **KL-PRZEGLADARKA-5** Arkusz „Opcje”:
  - „Dodaj do albumu”;
  - „Ustaw jako okładkę albumu”;
  - „Ustaw jako tapetę” (systemowe „Ustaw jako”, D-044);
  - „Znak wodny” (tylko zdjęcia);
  - „Udostępnij”;
  - „Otwórz za pomocą”;
  - „Zmień nazwę” (D-054).
- **KL-PRZEGLADARKA-6** Gesty:
  - przeciągnięcie w dół zamyka przeglądarkę z animacją powrotu do kafelka;
  - podwójne tapnięcie przybliża do punktu albo oddala;
  - szczypanie przybliża z sub-samplingiem, bez wyczerpania pamięci przy zdjęciach 50 MP i większych;
  - przytrzymanie zdjęcia ruchomego odtwarza jego wideo;
  - przytrzymanie zdjęcia przez 1,5 s kopiuje je do schowka, z płynnym wciśnięciem zdjęcia i błyskiem; poza filmami i Prywatnymi (D-392).
- **KL-PRZEGLADARKA-7** Tło odpowiada motywowi: czarne w ciemnym, jasne tło motywu w jasnym (D-432). Nagłówek i dolny pasek to pełne pasy tego koloru z ostrą krawędzią, bez gradientów; dolny pas przechodzi w pasek nawigacji systemu, a oba mogą zasłonić brzeg zdjęcia lub filmu (D-439). GIF i animowany WebP odtwarzają się automatycznie, w pętli.
- **KL-PRZEGLADARKA-8** Szczegóły według D-043 jako arkusz wysuwany od dołu. Daty z różnych źródeł są wymienione osobno, a rozbieżność większa niż 1 minuta jest oznaczona.

### 9.1 Wideo

- **KL-WIDEO-1** Pasek klatek według D-042:
  - **Wygląd:** około 15 klatek nad dolnym paskiem, pionowy znacznik pozycji, z lewej czas bieżący, z prawej całkowity.
  - **Generowanie:** klatki są generowane przy pierwszym otwarciu z klatek kluczowych i zapisywane w pamięci podręcznej. Przy kolejnym otwarciu pojawiają się natychmiast.
  - **Przeciąganie:**
    - główne okno pokazuje kolejne pozycje bez odtwarzania, przy użyciu trybu szybkiego przewijania Media3, jeśli jest dostępny;
    - po puszczeniu palca dociągana jest klatka dokładna;
    - lekka haptyka co pełną sekundę.
  - **Tapnięcie w pasek** przeskakuje do wskazanego miejsca.
  - **Tryb immersyjny** chowa pasek.
  - **Przy stronie:** pasek, prędkość i ikonka dźwięku przesuwają się w bok razem ze stroną filmu (D-440).
- **KL-WIDEO-2** Ikonka dźwięku w prawym dolnym rogu filmu, widoczna przed odtworzeniem. Ma trzy stany: wyciszony, włączony, brak ścieżki audio (wyszarzona i nieklikalna). Tapnięcie przełącza stan, a wybór jest zapamiętywany globalnie (domyślnie dźwięk włączony). Przy zerowej głośności multimediów włączenie dźwięku pokazuje podpowiedź „Głośność multimediów jest wyciszona”.
- **KL-WIDEO-3** Filmy do 30 s zapętlają się. Dostępna jest zmiana prędkości (0,5×, 1×, 1,5×, 2×). Pozycja odtwarzania jest pamiętana dla filmów dłuższych niż 30 s.
- **KL-WIDEO-4** Film nie startuje sam. Odtwarzanie wymaga tapnięcia przycisku odtwarzania, a pasek klatek pozwala zobaczyć zawartość bez odtwarzania. Przycisk stoi na środku tylko przy zatrzymanym filmie, także w trybie immersyjnym, a tapnięcie odtwarzanego filmu w dowolnym miejscu go wstrzymuje (D-440).
- **KL-WIDEO-5** Przesunięcie do sąsiedniego elementu nie wstrzymuje filmu: gra, dopóki strona nie zniknie, a dźwięk cichnie płynnie w pierwszej połowie przesunięcia. Zamknięcie Przeglądarki wycisza dźwięk razem z wygaszaniem, a do kafelka leci bieżąca klatka filmu. Klatka zachowuje proporcje filmu do końca odtwarzania (D-440, D-441).

## 10. Znak wodny

- **KL-ZNAK-1** „Znak wodny” otwiera edytor z podglądem na żywo, z polami:
  - tekst;
  - rozmiar w procentach krótszego boku (domyślnie 4%);
  - pozycja z siatki 3×3 i przeciąganie palcem;
  - przezroczystość (domyślnie 60%);
  - kolor: automatyczny (domyślnie), jasny albo ciemny;
  - tryb: pojedynczy albo kafelkowy ukośny.
- **KL-ZNAK-2** Kolor automatyczny mierzy jasność fragmentu zdjęcia pod napisem. Na ciemnym tle daje jasny napis z cieniem, na jasnym ciemny.
- **KL-ZNAK-3** Presety: „Zapisz jako preset” z nazwą. Lista presetów jest u góry edytora, a ostatnio użyty wczytuje się domyślnie.
- **KL-ZNAK-4** Wynik według D-045:
  - kopia `<nazwa>_wm.<roz>` obok oryginału, nigdy nadpisanie;
  - przy zajętej nazwie sufiks według D-052;
  - EXIF skopiowany, ze znacznikiem orientacji ustawionym na „normalna”;
  - format: JPEG z jakością 95 dla JPEG i HEIC, PNG dla PNG, a dla pozostałych decyzja agenta.
- **KL-ZNAK-5** Wywołany z zaznaczenia, znak wodny nakłada ten sam preset na wszystkie zaznaczone zdjęcia, z postępem i możliwością przerwania. Filmy w zaznaczeniu są pomijane z informacją.

## 11. Organizacja

### 11.1 Dodaj do albumu

- **KL-DODAJ-1** Arkusz według D-049:
  - **Nagłówek:** stos miniatur zaznaczenia z plakietką liczby, tytuł „Dodaj do albumu” i pod nim „N elementów · rozmiar”.
  - **Pasek przewijany w bok:** „Nowy album” i 5–8 ostatnio używanych celów.
  - **Sekcje:** „Kolekcje” (Ulubione, Aparat), „Moje albumy”, „Pozostałe foldery”, a na końcu przycisk „Pokaż wszystkie foldery”, który odsłania klasę `APP`.
- **KL-DODAJ-2** Ograniczenia arkusza:
  - bieżący album jest wyszarzony z dopiskiem „bieżący”;
  - ukryte albumy pojawiają się tylko przy włączonym „Pokaż ukryte”;
  - kolekcje wirtualne (Filmy, Zrzuty ekranu) nie są celem;
  - Prywatne są celem bez odblokowania (D-061);
  - wyszukiwarka nazw pojawia się dopiero przy ponad 20 albumach.
- **KL-DODAJ-3** Ulubione dodaje znacznik od razu, bez okienka, z paskiem „Dodano N do ulubionych · Cofnij”.
- **KL-DODAJ-4** Pozostałe cele według D-050:
  - okienko „Dodać N elementów do „X”?” z przyciskami „Przenieś”, „Kopiuj”, „Anuluj”;
  - linia o duplikatach, np. „2 już są w tym albumie i zostaną pominięte”;
  - przy kopiowaniu linia o miejscu. Gdy miejsca brakuje, „Kopiuj” jest nieaktywne.

  Ustawienie „Domyślna akcja” = „Zawsze przenoś” albo „Zawsze kopiuj” pomija okienko.
- **KL-DODAJ-5** Po operacji pojawia się pasek „Przeniesiono N do „X” · Cofnij · Przejdź”.
  - Cofnięcie przenosi elementy z powrotem albo usuwa kopie.
  - Pasek znika po 8 s.
  - Cofnięcie jest możliwe tylko, dopóki pasek jest widoczny.
- **KL-DODAJ-6** Przeniesienie zachowuje identyfikatory elementów, ulubione, kolejkę Ciemni i potwierdzenia odbioru.
  - W obrębie wolumenu operacja odbywa się przez aktualizację ścieżki w MediaStore albo zmianę nazwy pliku, bez kopiowania danych.
  - Między wolumenami (pamięć wewnętrzna i karta SD) plik jest kopiowany, a potem usuwany. Daty pliku są przywracane.

### 11.2 Albumy: tworzenie, nazwy, okładki, usuwanie

- **KL-ORG-1** „Nowy album” według D-051:
  1. nazwa (walidacja z D-054);
  2. jeśli istnieje zaznaczenie, jego elementy;
  3. jeśli zaznaczenia nie ma, wybór elementów z siatki.

  Folder powstaje w `Pictures/<nazwa>` z klasą `OWN`. Do czasu dodania pierwszego elementu album istnieje tylko w bazie i jest widoczny w „Moich albumach” z kafelkiem „Pusty”.
- **KL-ORG-2** Konflikty nazw plików według D-052, przy przenoszeniu, kopiowaniu, przywracaniu z kosza i zapisie znaku wodnego.
- **KL-ORG-3** Automatyczne usuwanie pustych folderów według D-053. Usunięcie folderu jest odnotowane w dzienniku zdarzeń Kliszy.
- **KL-ORG-4** Zmiana nazwy folderu według D-054.
  - Okienko pokazuje bieżącą nazwę i komunikaty walidacji na bieżąco.
  - Dla albumu archiwizowanego w układzie „Według albumu” Klisza po zmianie pyta: „Zmienić nazwę folderu także na komputerze?”. Odpowiedź „Tak” wywołuje PROTOCOL 7.6, a gdy Ciemni nie ma w sieci, polecenie czeka w kolejce.
- **KL-ORG-5** Zmiana nazwy pliku według D-054: rozszerzenie jest zachowane i nieedytowalne. Dla klasy `APP` pojawia się ostrzeżenie „Aplikacja, która utworzyła ten plik, może go nie odnaleźć po zmianie nazwy”.
- **KL-ORG-6** Okładka według D-056: „Ustaw okładkę” otwiera siatkę albumu do wyboru elementu.
- **KL-ORG-7** Usuwanie albumu według D-055, przez koordynator usuwania. Ostrzeżenie:
  > Usunąć album „X”?
  > N elementów (rozmiar) trafi do kosza na R dni, a folder zostanie usunięty.

  Dodatkowe linie, gdy dotyczy:
  - „w tym M elementów niewysłanych do Ciemni”;
  - „Folder zostanie, bo zawiera inne pliki”.

  Dla `SYSTEM` i `APP` treść brzmi: „Zawartość trafi do kosza, folder zostanie”. Dla `APP` dochodzi przycisk „Ukryj zamiast usuwać”.

### 11.3 Ukrywanie i porządek

- **KL-UKRYJ-1** „Ukryj” w menu albumu otwiera arkusz z trzema opcjami:
  - **„Ukryj w Kliszy”** (zalecane);
  - **„Ukryj w całym telefonie”:** tworzy `.nomedia` i wymusza ponowne skanowanie folderu;
  - **„Ukryj wszystko od tej aplikacji”:** dostępne, gdy folder ma jednoznaczną aplikację-właściciela, a nazwa i ikona tej aplikacji są widoczne.
- **KL-UKRYJ-2** Ekran „Ukryte foldery” w Ustawieniach:
  - siatka okładek ukrytych folderów i reguł według aplikacji, z oznaczeniem sposobu ukrycia;
  - akcje „Pokaż” (przywrócenie) i „Usuń regułę”.

  Przełącznik „Pokaż ukryte” w Ustawieniach przywraca ukryte albumy do zakładki Albumy, z ikoną przekreślonego oka. Wstęga nadal ich nie zawiera.
- **KL-UKRYJ-3** Wykrywanie folderów z pamięcią podręczną aplikacji według D-058.
  - Ocena każdego nowego folderu odbywa się przy synchronizacji.
  - Sugestia jest oparta na co najmniej trzech z sześciu sygnałów, w tym obowiązkowo na sygnale położenia albo właściciela-gry.
  - Odrzucone sugestie („Nie pokazuj ponownie”) są pamiętane według ścieżki.
- **KL-UKRYJ-4** Filtr małych obrazków według D-059: próg 200 px na dłuższym boku (ustawienie), domyślnie wyłączony.

## 12. Prywatne

- **KL-PRYWATNE-1** Pliki leżą w `/.Klisza/Prywatne/` na pamięci wewnętrznej, z plikiem `.nomedia` w każdym katalogu. Elementy z karty SD są przy dodaniu kopiowane na pamięć wewnętrzną i usuwane z karty.
- **KL-PRYWATNE-2** Otwarcie albumu wymaga uwierzytelnienia. Dozwolone są odcisk palca i kod PIN telefonu (klasa silna albo poświadczenie urządzenia).
- **KL-PRYWATNE-3** Blokada zamyka się:
  - po wyjściu z albumu;
  - po wygaszeniu ekranu;
  - po 15 s w tle (margines na systemowe okno udostępniania).

  Po zamknięciu blokady Klisza czyści miniatury Prywatnych z pamięci RAM. Na dysk nigdy nie trafiają.
- **KL-PRYWATNE-4** W ekranach Prywatnych podgląd w ostatnich aplikacjach jest wyłączony (`setRecentsScreenshotEnabled(false)`, API 33). Zrzuty ekranu pozostają możliwe.
- **KL-PRYWATNE-5** Izolacja według D-061 i D-106. Elementy Prywatne nie pojawiają się w żadnym miejscu poza albumem Prywatne:
  - wstęga, kolekcje, Statystyki, Sprzątacz;
  - ostatnio używane cele;
  - automatyczne wysyłki;
  - powiadomienia z miniaturami.

  W Koszu widać tylko kafelek „Prywatne · N”.
- **KL-PRYWATNE-6** Wewnątrz albumu działają zwykła siatka, przeglądarka i zaznaczanie. „Wyjmij z Prywatnych” przenosi elementy do wybranego albumu przez arkusz „Dodaj do albumu”.
- **KL-PRYWATNE-7** „Wyślij do Ciemni” z elementami prywatnymi w zaznaczeniu pokazuje ostrzeżenie:
  > N elementów pochodzi z albumu Prywatne. Na komputerze nie będą chronione.

  Przyciski: „Pomiń prywatne” (domyślny, wyróżniony), „Wyślij mimo to”, „Anuluj”. W kolejce, historii i powiadomieniach zamiast miniatury jest kłódka.

## 13. Kosz

- **KL-KOSZ-1** Kosz według D-062. Na każdym wolumenie istnieje osobny folder `/.Klisza/Kosz/`, więc przeniesienie do kosza jest zawsze zmianą nazwy, a nie kopiowaniem.
  - Zmiana nazwy w obrębie systemu plików zachowuje datę modyfikacji.
  - Pliki w koszu mają nazwy `<identyfikator>.<roz>`.
  - Manifest `trash-manifest.json` jest aktualizowany razem z bazą, przy każdej zmianie.
- **KL-KOSZ-2** Po reinstalacji, gdy w bazie nie ma kosza, a manifest istnieje, Klisza odtwarza kosz z manifestu.
- **KL-KOSZ-3** Retencja według D-063, w ustawieniu „Kosz”: 1, 3, 7, 14, 30 (domyślnie), 60, 90 dni, „Własna…” albo „Nigdy”.
- **KL-KOSZ-4** Usuwanie przeterminowanych elementów działa na trzech drogach:
  - zadanie WorkManagera raz na dobę;
  - nadrabianie przy każdym otwarciu Kliszy;
  - baner w Koszu „Jutro zostaną usunięte N elementów” (D-064).

  Elementy z flagą wstrzymania (D-097, D-098) nigdy nie są usuwane automatycznie.
- **KL-KOSZ-5** Powiadomienie według D-064:
  > Jutro zostaną trwale usunięte N elementów (rozmiar)

  Akcje: „Otwórz kosz”, „Przywróć wszystkie”. Gdy są elementy wstrzymane, dochodzi linia „M wstrzymano, bo nie dotarły do Ciemni”. Elementy prywatne są tylko liczone.
- **KL-KOSZ-6** Widok kosza według D-065:
  - siatka z plakietkami „zostało N dni” albo „czeka na wysyłkę”;
  - stan Ciemni na kafelkach;
  - domyślne sortowanie według najbliższego usunięcia;
  - kafelek „Prywatne · N” na początku, gdy dotyczy.
  - Akcje zaznaczenia: „Przywróć”, „Usuń na zawsze”.
  - Akcja ekranu: „Opróżnij kosz”.
- **KL-KOSZ-7** Przywracanie: na oryginalną ścieżkę, z odtworzeniem folderu i ustawień albumu (D-053), z konfliktami według D-052. Element wraca z dawnym identyfikatorem w bazie Kliszy, więc odzyskuje ulubione i potwierdzenia odbioru.
- **KL-KOSZ-8** Trwałe usuwanie przechodzi przez koordynator usuwania (sekcja 16).

## 14. Statystyki

- **KL-STATY-1** Zawartość według D-066, w kartach od góry:
  1. Podsumowanie;
  2. Rekordy zdjęć;
  3. Rekordy filmów;
  4. Formaty i jakość;
  5. Aparaty;
  6. Czas;
  7. Foldery;
  8. Zrzuty ekranu;
  9. Kopia zapasowa;
  10. Kosz;
  11. Jakość danych (podejrzane daty).
- **KL-STATY-2** Każdy rekord pokazuje miniaturę i wartość, np. „Największe zdjęcie · 48 MB · 8000×6000”, z akcjami „Otwórz” i „Pokaż w siatce”. Przy remisie wybierany jest element nowszy.
- **KL-STATY-3** Histogramy (lata i miesiące, dni tygodnia, godziny) to proste wykresy słupkowe w Compose, bez bibliotek wykresów. Tapnięcie słupka miesiąca otwiera wstęgę przewiniętą do tego miesiąca.
- **KL-STATY-4** Liczby pochodzą z indeksu i pojawiają się natychmiast. Pozycje zależne od EXIF i wzbogacania (aparaty, klatkaż) pokazują postęp „Analiza: 74%” i uzupełniają się na żywo.
- **KL-STATY-5** Przełącznik „Uwzględnij ukryte” jest na ekranie i w Ustawieniach (domyślnie wyłączony). Prywatne nigdy nie są uwzględniane (D-106).

## 15. Sprzątacz

- **KL-SPRZATACZ-1** Kategorie według D-067–D-070:
  - Duplikaty;
  - Podobne;
  - Duże i nieotwierane;
  - Stare zrzuty ekranu;
  - Bardzo ciemne;
  - Rozmazane;
  - Malutkie obrazki;
  - Największe filmy.

  Progi są w ustawieniach: 50 MB, 60 dni, 90 dni, 200×200 px.
- **KL-SPRZATACZ-2** Ekran główny według D-071:
  - suma „Możesz odzyskać X GB”;
  - karty kategorii z trzema miniaturami, liczbą elementów i możliwym zyskiem;
  - kategoria bez wyników jest zwinięta na dole z dopiskiem „Nic do posprzątania”;
  - „Duże i nieotwierane” przez pierwsze X dni od instalacji pokazuje elementy nieotwarte od instalacji i datę początku liczenia otwarć (D-069, D-390).
- **KL-SPRZATACZ-3** Grupy duplikatów i podobnych to rzędy miniatur obok siebie. Egzemplarz do zachowania ma plakietkę „Zostaw”, a pozostałe są proponowane do usunięcia. „Zaznacz sugerowane” zaznacza wszystkie poza egzemplarzami do zachowania. Tapnięcie miniatury otwiera przeglądarkę ograniczoną do grupy.
- **KL-SPRZATACZ-4** Usunięcie zawsze trafia do kosza, przez koordynator. „Ignoruj” na elemencie albo grupie wyklucza je z przyszłych sugestii, a listę ignorowanych można wyczyścić w Ustawieniach.
- **KL-SPRZATACZ-5** Ciemne zdjęcie to średnia jasność poniżej 8% skali. Rozmazane zdjęcie to wariancja laplasjanu poniżej progu ustalonego na zestawie testowym, z obrazami ostrymi i rozmazanymi z generatora demonstracyjnego. Oba progi trafiają do dziennika decyzji.
- **KL-SPRZATACZ-6** „Uprzątnij album” uruchamia Sprzątacz w zakresie jednego albumu. Ekran ma wtedy w nagłówku nazwę albumu (D-102).
- **KL-SPRZATACZ-7** Liczenie otwarć: element jest „otwarty”, gdy był widoczny w przeglądarce co najmniej 1 s.

## 16. Usuwanie

- **KL-USUWANIE-1** Każde usunięcie przechodzi przez `DeleteCoordinator` (D-095). Dotyczy to przeglądarki, zaznaczenia w dowolnej siatce, usunięcia albumu, Sprzątacza i trwałego usuwania z kosza. Inne ścieżki usuwania są zakazane, a test architektoniczny pilnuje, by tylko koordynator wywoływał operacje usuwania plików i wpisów MediaStore.
- **KL-USUWANIE-2** Koordynator wyznacza elementy zagrożone według D-096:
  - **zawsze:** elementy w stanie W kolejce, Wysyłanie, Weryfikacja albo Błąd;
  - **dodatkowo, według poziomu ostrzeżeń:**
    - przy poziomie „Tylko albumy archiwizowane” (domyślnym) elementy albumów archiwizowanych bez potwierdzenia odbioru;
    - przy poziomie „Wszystko” każdy element bez potwierdzenia odbioru.
- **KL-USUWANIE-3** Bez elementów zagrożonych „Usuń” w Przeglądarce i na pasku zaznaczenia pyta „Usunąć N elementów?” z opcjami „Anuluj” i „Usuń” (czerwony, wypełniony). Po potwierdzeniu przeniesienie do kosza kończy pasek „Przeniesiono do kosza · Cofnij”. Arkusz z KL-USUWANIE-4 i pytanie Sprzątacza zastępują to okienko (D-445).
- **KL-USUWANIE-4** Z elementami zagrożonymi koordynator pokazuje arkusz:
  - miniatury zagrożonych elementów;
  - podsumowanie stanów i kodów błędów;
  - opcje:
    - „Usuń po potwierdzeniu odbioru” (domyślna, wyróżniona),
    - „Usuń tylko te, które już dotarły” (tylko gdy część zaznaczenia ma potwierdzenie odbioru),
    - „Usuń wszystko mimo to”,
    - „Anuluj”.

  Przy błędach trwałych arkusz dopisuje „N z nich nie dotrze bez naprawy błędu (kod)”.
- **KL-USUWANIE-5** „Usuń po potwierdzeniu odbioru” według D-097:
  - elementy trafiają do kosza z flagą wstrzymania;
  - elementy niebędące w kolejce zostają do niej dodane w nowej paczce;
  - kolejka wysyła je z kosza;
  - po potwierdzeniu odbioru flaga znika i rusza zwykła retencja.
- **KL-USUWANIE-6** Trwałe usunięcie z kosza elementów bez potwierdzenia odbioru, które były skierowane do Ciemni, pokazuje według D-098:
  > N elementów nigdy nie dotarło do Ciemni. Po usunięciu nie będzie ich nigdzie.

  Przyciski: „Usuń na zawsze”, „Anuluj”.
- **KL-USUWANIE-7** Po każdym usunięciu koordynator aktualizuje okładki (D-056), wywołuje automatyczne usuwanie pustych folderów (D-053) i zapisuje zdarzenie w dzienniku.
- **KL-USUWANIE-8** Plik czekający w kolejce, usunięty inną aplikacją, dostaje `E-F1` i powiadomienie (D-099).

## 17. Ciemnia w Kliszy

### 17.1 Parowanie i połączenie

- **KL-PAROWANIE-1** Bez sparowania Centrum Ciemni pokazuje ekran powitalny:
  - jedno zdanie o Ciemni;
  - kroki „Uruchom Ciemnię na komputerze → kliknij ikonę w zasobniku → Sparuj nowe urządzenie”;
  - przycisk „Skanuj kod”.
- **KL-PAROWANIE-2** Skaner to podgląd aparatu (CameraX) z dekoderem QR bez zależności od usług Google, na przykład ZXing. Uprawnienie aparatu Klisza prosi w tym momencie. Rozpoznany kod `ciemnia://pair` uruchamia parowanie według PROTOCOL sekcja 4, z widocznym postępem: „Łączenie…” → „Weryfikacja certyfikatu…” → „Sparowano z NIGHT-PC”.
- **KL-PAROWANIE-3** Dane parowania leżą w prywatnej pamięci aplikacji: `deviceId`, `deviceToken`, `ciemniaId`, odcisk certyfikatu, nazwa i znane adresy. Token jest dodatkowo zaszyfrowany kluczem z Android Keystore.
- **KL-PAROWANIE-4** „Zapomnij Ciemnię” w Ustawieniach usuwa dane parowania po potwierdzeniu i wysyła `DELETE /v1/pairing` (PR-PAROWANIE-8). Kolejka zostaje i czeka na nowe parowanie.
- **KL-POLACZENIE-1** Wykrywanie według PROTOCOL sekcja 3:
  - wykrywanie mDNS działa, gdy Klisza jest na pierwszym planie albo kolejka nie jest pusta;
  - klient HTTPS przypina certyfikat (PR-TLS-2);
  - Klisza wykrywa aktywny VPN i brak Wi-Fi.
- **KL-POLACZENIE-2** Wskaźnik Ciemni w górnym pasku (D-090) ma stany:
  - **połączono:** zielona kropka. Ciemnia jest widoczna w mDNS albo udane żądanie było w ciągu ostatnich 60 s;
  - **wysyłka:** pierścień postępu całej kolejki;
  - **niedostępna:** szara ikona;
  - **błąd:** czerwona kropka, gdy w kolejce jest błąd trwały.

  Bez sparowania wskaźnik jest szary, z kropką „nowe”, do pierwszego otwarcia Centrum.

### 17.2 Centrum Ciemni

- **KL-CENTRUM-1** Pełny ekran z sekcjami (D-090):
  - **Stan:**
    - nazwa komputera, typ sieci, opóźnienie z `GET /v1/ping`, wolne miejsce, wersja Ciemni, folder zapisu;
    - przycisk „Testuj połączenie”.
  - **W toku:** paczka z miniaturami, postęp „9/14”, prędkość, pozostały czas, przyciski „Wstrzymaj” i „Anuluj”.
  - **Kolejka:** paczki z miniaturami i przełącznik trybu „Wysyłaj od razu” / „Zbieraj i wyślij ręcznie”. W trybie ręcznym widoczny jest przycisk „Wyślij kolejkę”.
  - **Błędy:** karty błędów (KL-CENTRUM-4).
  - **Historia:** paczki zakończone, z datą, liczbą i rozmiarem, rozwijane do miniatur z plakietkami `via` (wysłane, pominięte jako duplikat, skopiowane na PC). Na elemencie są akcje „Sprawdź obecność na PC” i „Pokaż w siatce”. Główna strona pokazuje 4 ostatnie Paczki (D-430).
  - **Menu ⋮:** „Dziennik zdarzeń”, „Kolejka”, „Pokaż całą historię” i „Skanuj kod” (D-430, D-443).
- **KL-CENTRUM-2** Gdy Centrum jest otwarte, odświeża stan co 10 s. Po zamknięciu nie odpytuje Ciemni.
- **KL-CENTRUM-3** Akcje według D-088:
  - **na paczce:** „Wstrzymaj”, „Wznów”, „Anuluj”, „Ponów nieudane”;
  - **na elemencie paczki:** „Wyślij teraz”, „Pomiń”, „Usuń z kolejki”.
- **KL-CENTRUM-4** Karta błędu zawiera:
  - kod (bez prefiksu) i tytuł z katalogu PROTOCOL sekcja 9;
  - najczęstszą przyczynę i radę;
  - miniatury dotkniętych elementów;
  - przycisk „Ponów”.

  Błędy przejściowe pokazują odliczanie do następnej próby, a oczekujące warunek, na który czekają, np. „Czekam na Wi-Fi”.
- **KL-CENTRUM-5** „Testuj połączenie” wykonuje łańcuch z D-091. Każdy krok pojawia się na żywo z wynikiem ✓ lub ✗ i podpowiedzią. Pierwszy krok z ✗ jest wyróżniony jako prawdopodobna przyczyna. Test przepustowości jest ostatnim, opcjonalnym krokiem z przyciskiem.
- **KL-CENTRUM-6** Dziennik zdarzeń ma ostatnie 500 zdarzeń i przycisk „Kopiuj dziennik”, który kopiuje do schowka:
  - wersję Kliszy, model urządzenia i wersję Androida;
  - wersję protokołu;
  - zdarzenia z kodami błędów.

  Dziennik nie zawiera tokenów, adresów ani nazw plików prywatnych.

### 17.3 Kolejka i wysyłka

- **KL-KOLEJKA-1** „Wyślij do Ciemni” tworzy paczkę: z przeglądarki z jednym elementem, z zaznaczenia z N elementami (D-088). Ostrzeżenie o prywatnych pojawia się przed utworzeniem paczki (KL-PRYWATNE-7). Po utworzeniu pasek „Wysyłanie N elementów do Ciemni · Otwórz centrum”, gdy Paczka wychodzi od razu, a w trybie ręcznym albo za inną niewstrzymaną Paczką „Dodano N elementów do kolejki · Otwórz centrum”. Akcja paska jest wypełnionym przyciskiem. Przełącznik „Komunikat po wysłaniu do Ciemni” w Ustawieniach wyłącza ten pasek (D-442).
- **KL-KOLEJKA-2** Kolejka jest trwała, w Room, i odwołuje się do elementów stałymi identyfikatorami Kliszy. Przeniesienie albo zmiana nazwy elementu jej nie psuje. Element w koszu jest wysyłany z kosza.
- **KL-KOLEJKA-3** Wysyłka według PROTOCOL sekcja 10:
  - paczki są obsługiwane po kolei;
  - w obrębie paczki najwyżej `maxParallelUploads` plików naraz;
  - skrót jest liczony przed zgłoszeniem;
  - kontrola `E-F1` odbywa się przed zgłoszeniem i przed zatwierdzeniem;
  - przerwany transfer wznawia się od przesunięcia.
- **KL-KOLEJKA-4** Praca w tle według D-089:
  - wysyłkę wykonuje długie zadanie WorkManagera w usłudze pierwszoplanowej typu `dataSync`, z powiadomieniem o postępie;
  - przy pustej kolejce nic nie jest zaplanowane;
  - przy niepustej Klisza próbuje przy połączeniu z siecią bez limitu danych i co 30 min;
  - przy otwarciu Kliszy zaległości są nadrabiane.
- **KL-KOLEJKA-5** Po potwierdzeniu odbioru Klisza zapisuje odbiór (ścieżka, `via`, data), oznacza element „na PC” (D-094) i zdejmuje flagę wstrzymania w koszu (D-097).
- **KL-KOLEJKA-6** Po reinstalacji albo przy pierwszym połączeniu z nową Ciemnią Klisza odpytuje `POST /v1/receipts/query` o skróty swoich elementów, partiami w tle. Odtwarza w ten sposób znaczniki „na PC”. Skróty są liczone stopniowo, najpierw dla albumów archiwizowanych.

### 17.4 Albumy archiwizowane

- **KL-ARCHIWUM-1** Flaga „Archiwizuj w Ciemni”, pierścień postępu, „Wyślij brakujące” i zachowanie przy nowych plikach według D-101.
  - „Wyślij brakujące” tworzy jedną paczkę z elementów bez potwierdzenia odbioru.
  - Przy polityce „Wysyłaj automatycznie” nowe elementy po zaindeksowaniu trafiają do paczki zbiorczej, otwieranej najwyżej raz na 10 minut.
  - Prywatne i ukryte nigdy nie są wysyłane automatycznie.
- **KL-ARCHIWUM-2** „Archiwizuj album” (D-102) to ekran z krokami, każdy z przyciskiem „Pomiń”:
  1. **„Uprzątnij”:** Sprzątacz w zakresie albumu;
  2. **„Wyślij brakujące”:** podsumowanie „Do wysłania N elementów · rozmiar · około T”, gdzie czas wynika z ostatnio zmierzonej przepustowości;
  3. **„Zwolnij miejsce”:** opcjonalny, przez „Usuń po potwierdzeniu odbioru”.

  Ekran pamięta bieżący krok, gdy zostanie przerwany. W pętli 2 przed krokiem 2 dojdzie selekcja.

## 18. Powiadomienia

- **KL-POWIAD-1** Kanały powiadomień (D-093):

| Kanał | Identyfikator | Ważność | Domyślnie | Treść |
|---|---|---|---|---|
| Wysyłanie w toku | `transfer_progress` | niska | wł. | „Wysyłanie do Ciemni · 6/14” z paskiem postępu i akcją „Wstrzymaj” |
| Odebrano na komputerze | `transfer_done` | domyślna | wł. | „NIGHT-PC odebrał 14 elementów (312 MB)” z akcją „Otwórz centrum” |
| Błędy wysyłania | `transfer_errors` | wysoka | wł. | „Wysyłka wstrzymana: Komputer nieosiągalny (N4)” z akcją „Otwórz centrum” |
| Ciemnia dostępna | `ciemnia_available` | niska | wył. | „Ciemnia jest w sieci · w kolejce czeka N elementów” z akcją „Wyślij” |
| Kosz | `trash` | domyślna | wł. | według KL-KOSZ-5 |
| Bieżąca praca | `background_work` | minimalna | wł. | Indeksowanie i operacje na plikach w usłudze pierwszoplanowej |

- **KL-POWIAD-2** Powiadomienia z miniaturą pokazują ją tylko dla elementów spoza Prywatnych. Na ekranie blokady powiadomienia Ciemni i kosza mają widoczność „prywatną”, czyli bez treści.
- **KL-POWIAD-3** Mała ikona powiadomień to monochromatyczna sylwetka znaku Kliszy (D-046).

## 19. Ustawienia

- **KL-USTAWIENIA-1** Grupy i wartości domyślne:

| Grupa | Ustawienie | Domyślnie |
|---|---|---|
| Wygląd | Motyw | Jasny (D-108) |
| | Gęstość siatki | 4 kolumny |
| | Kolumny siatki albumów | 3 |
| | Stan startowy przeglądarki | Z interfejsem |
| | Domyślne sortowanie | Data, od najnowszych |
| | Sortowanie albumów | Ostatni element |
| | Oszczędne znaczki | wył. |
| | Kolory z tapety | wył. (pozycja ukryta, gdy system ich nie udostępnia) |
| Widoczność | Pokaż ukryte | wył. |
| | Uwzględniaj ukryte w Statystykach | wył. |
| | Filtr małych obrazków | wył., próg 200 px |
| | Ukryte foldery | ekran |
| | Które foldery są twoje? | ekran (D-107) |
| Pliki | Kosz: przechowuj przez | 30 dni |
| | Dodaj do albumu: domyślna akcja | Pytaj |
| | Ostrzeżenia przed usunięciem | Tylko albumy archiwizowane |
| Sprzątacz | Progi kategorii | 50 MB, 60 dni, 90 dni, 200 px |
| | Wyczyść ignorowane | akcja |
| Ciemnia | Tryb kolejki | Wysyłaj od razu |
| | Adres ręczny | pusty |
| | Zapomnij Ciemnię | akcja |
| Powiadomienia | Kanały z sekcji 18 | jak w tabeli |
| System | Sprawdź uprawnienia i ustawienia MIUI | ekran (KL-START-5) |
| O aplikacji | Wersja, licencje (D-104) | ekran |

## 20. Wydajność

- **KL-WYDAJNOSC-1** Kryteria z D-034 są twarde, mierzone na urządzeniu referencyjnym w buildzie release:
  - przewijanie siatki 10 000 elementów: mniej niż 1% klatek powyżej 8,3 ms;
  - zimny start do pierwszej klatki siatki: najwyżej 400 ms;
  - otwarcie przeglądarki: animacja startuje w następnej klatce.
- **KL-WYDAJNOSC-2** Moduł Macrobenchmark mierzy:
  - zimny start;
  - przewijanie wstęgi przy 4 i przy 12 kolumnach;
  - zmianę gęstości szczypaniem;
  - otwarcie i zamknięcie przeglądarki;
  - przewijanie albumu.

  Wariant testowy podstawia syntetyczne źródło 10 000 elementów, z wygenerowanymi obrazami w prywatnej pamięci aplikacji, więc nie zaśmieca galerii właściciela. Drugi przebieg działa tylko do odczytu na prawdziwej galerii.
- **KL-WYDAJNOSC-3** JankStats działa w buildzie debug i wewnętrznym wariancie release-testowym. Zacięcia są widoczne w dzienniku zdarzeń jako ostrzeżenia.
- **KL-WYDAJNOSC-4** Agent uruchamia benchmarki sam przez ADB na podłączonym urządzeniu (opcje MIUI z D-022). Wyniki z datą trafiają do `STATUS.md` przy zamknięciu kategorii C i D.
- **KL-WYDAJNOSC-5** Zakazy:
  - dekodowanie obrazów w wątku głównym;
  - dekodowanie w rozdzielczości większej niż wymagana przez kafelek;
  - zapytania do MediaStore i Room w wątku głównym;
  - niestabilne klucze elementów w listach i siatkach.

## 21. Testy

- **KL-TEST-1** Testy jednostkowe obejmują co najmniej:
  - politykę dat, w tym podejrzane daty, daty bez godziny i noc zmiany czasu 25.10.2026;
  - parsery nazw z KL-DANE-1, z prawdziwą nazwą z KL-DANE-5;
  - formy miesięcy (KL-ZDJECIA-3);
  - sortowanie naturalne z polską kolacją;
  - klasy folderów;
  - walidację nazw;
  - konflikty nazw;
  - retencję i wstrzymanie w koszu;
  - regułę zagrożonych elementów w koordynatorze usuwania (wszystkie poziomy);
  - maszynę stanów kolejki;
  - mapowanie błędów HTTP na kody;
  - parser kodu `ciemnia://pair`.
- **KL-TEST-2** Testy instrumentacyjne na emulatorze, z danymi z generatora demonstracyjnego, sprawdzają:
  - synchronizację przyrostową;
  - przenoszenie i kopiowanie z cofaniem;
  - kosz z przywracaniem i manifestem;
  - automatyczne usuwanie pustych folderów;
  - izolację Prywatnych na wszystkich ekranach z KL-PRYWATNE-5.
- **KL-TEST-3** Testy zgodności transferu z `tools/mock-ciemnia` obejmują wszystkie scenariusze z PR-TEST-3, uruchamiane z Kliszy na emulatorze.
- **KL-TEST-4** Generator `tools/demo-media` tworzy zestaw demonstracyjny:
  - zdjęcia i filmy w różnych formatach, wymiarach i datach;
  - z EXIF i bez;
  - nazwy z wzorców KL-DANE-1;
  - zdjęcia ciemne i rozmazane dla Sprzątacza;
  - folder udający pamięć podręczną gry (D-058).

  Zestaw służy do testów i do zrzutów ekranu w README (D-104). Nigdy nie zawiera zdjęć właściciela.
- **KL-TEST-5** Ręczny odbiór przez właściciela odbywa się według krótkiej listy kontrolnej przy każdej kategorii w `docs/plans/LOOP-1.md`.
