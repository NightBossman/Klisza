# Changelog

Zmiany w Kliszy i Ciemni widoczne dla użytkownika. Format według [Keep a Changelog](https://keepachangelog.com/pl/1.1.0/), wersje według [SemVer](https://semver.org/lang/pl/). Zasady prowadzenia: `docs/DECISIONS.md`, D-008 i D-009.

## [Nieopublikowane]

## [1.1.5] - 2026-12-17

### Dodano
- Pasek trybu zaznaczania ma „Udostępnij”, które przekazuje wszystkie zaznaczone elementy naraz (poza Prywatnymi).
- Przeciągnięcie elementu w górę w Przeglądarce otwiera Szczegóły.
- Szczegóły filmu pokazują czas trwania, klatkaż i przepływność, rozmiar ma też dokładną liczbę bajtów, a współrzędne GPS można skopiować.

### Zmieniono
- Po usunięciu elementu Przeglądarka przechodzi do sąsiedniego zamiast się zamykać.
- Obrót telefonu nie przerywa odtwarzania filmu, a ekran nie gaśnie podczas odtwarzania.
- Wyciszony film nie zatrzymuje muzyki z innych aplikacji, a odłączenie słuchawek wstrzymuje film.
- Pasek klatek ma ostrzejsze klatki, a menu prędkości oznacza bieżącą prędkość.
- Zdjęcie otwiera się od razu w pełnej ostrości, a niedawno oglądane wracają bez ponownego wczytywania.
- Szybki ruch w dół zamyka Przeglądarkę, powiększone zdjęcie przesuwa się z rozpędem, a dwukrotne tapnięcie bardzo wysokiego lub szerokiego zdjęcia wypełnia nim ekran.
- Przeglądarka otwarta z innej aplikacji zachowuje kolejność albumu i przenosi element do Kosza.
- Pasek trybu zaznaczania ma zaokrąglone rogi i cień, a kółko zaznaczenia zmniejsza się przy 8 i 12 kolumnach.

### Poprawiono
- Animowane GIF i WebP wracały do pierwszej klatki przy przesuwaniu do sąsiedniego elementu.
- Ikony Przeglądarki migały na szaro, a serce Ulubionych pulsowało przy przejściu do sąsiedniego elementu.

## [1.1.4] - 2026-12-17

### Dodano
- Ustawienia mają przełącznik „Komunikat po wysłaniu do Ciemni”, który wyłącza pasek po wysyłce.
- Menu ⋮ Zrzutów ekranu ma przełącznik „Pokaż źródła”, który chowa rząd aplikacji źródłowych.
- „Usuń” w Przeglądarce i w zaznaczaniu pyta przed przeniesieniem do kosza.

### Zmieniono
- Nagłówek i dolny pasek Przeglądarki mają pełne tło bez cieniowania, a dolny pasek przechodzi w pasek nawigacji telefonu.
- Tapnięcie grającego filmu go wstrzymuje, a przycisk odtwarzania pokazuje się tylko przy zatrzymanym filmie.
- Przesunięcie do sąsiedniego elementu nie zatrzymuje filmu, a jego dźwięk płynnie cichnie.
- Pasek klatek i przyciski filmu przesuwają się razem z filmem.
- Pasek po „Wyślij do Ciemni” mówi „Wysyłanie”, gdy Paczka wychodzi od razu.
- Akcje na paskach komunikatów są przyciskami.
- „Pokaż całą historię” i „Dziennik zdarzeń” przeszły do menu ⋮ Centrum Ciemni.
- Przyciski usuwania i rozłączania w okienkach są czerwone.

### Poprawiono
- Pod koniec filmu klatka kurczyła się do małego kwadratu na tle pełnej klatki.
- Zamknięcie filmu kończyło się szarpnięciem zamiast płynnego powrotu do kafelka.

## [1.1.3] - 2026-12-17

### Zmieniono
- Wysyłanie do Ciemni przyspieszyło: Klisza utrzymuje jedno połączenie przez całą Paczkę i wysyła pliki w większych kawałkach.
- Ciemnia z długą historią odbiorów przestała przeglądać cały dziennik przy każdym pliku, a zapis na dysk nie wstrzymuje już obsługi sieci.
- Ciemnia ogłasza w sieci najpierw adresy sieci lokalnej, a dopiero po nich adresy VPN i łącza lokalnego.

### Poprawiono
- Ciemnia przestawała przyjmować połączenia po chwilowym błędzie sieci.
- Większy plik odrzucony przez Ciemnię kończył się zerwaniem połączenia zamiast komunikatu „Typ odrzucony”.
- Porzucona Paczka zostawała otwarta w Ciemni bez końca, a teraz zamyka się po 15 minutach bez aktywności.
- Po ponownym podłączeniu dysku z folderem zapisu Ciemnia nie wracała sama do odbierania.
- Po wybudzeniu laptopa z nowoczesnego trybu uśpienia Ciemnia nie odświeżała swojego ogłoszenia w sieci.

## [1.1.1] - 2026-12-16

### Zmieniono
- Okno ciemni pokazuje znak Ciemni w jednej linii przed nazwą komputera.
- „Skanuj kod” i „Kolejka” przeszły do menu ⋮ Centrum Ciemni, a Kolejka otwiera osobną stronę z trybem kolejki i oczekującymi Paczkami.
- Historia w Centrum Ciemni pokazuje 4 ostatnie Paczki, a „Pokaż całą historię” otwiera pełną listę.
- Dolny pasek Przeglądarki ma pięć akcji: Edytuj, Ulubione, Wyślij do Ciemni, Usuń i Szczegóły, które zniknęły z Opcji.
- „Edytuj” dostał ikonę ołówka skrzyżowanego z pędzlem, a jego komunikat rozróżnia zdjęcia i filmy.
- Arkusz Opcji stracił zbędny nagłówek.
- Przeglądarka w jasnym motywie ma jasne tło, cieniowanie i paski systemu.
- Pliki zapisane przez aplikacje mają w nagłówku Przeglądarki jeden podpis „Pobrane · aplikacja”, ten sam dla zdjęć i filmów.
- Statystyki pokazują 10 najczęstszych rozdzielczości filmów, a resztę listy można rozwinąć i zwinąć.

### Poprawiono
- Świeżo pobrane pliki z aplikacji, np. filmy z Reddita, trafiały na oś czasu kilka dni wstecz. Mają teraz datę pobrania, widoczną w Szczegółach jako „Pobranie”, a pierwsze uruchomienie po aktualizacji jednorazowo przelicza daty.

## [1.1.0] - 2026-12-15

### Dodano
- Powstała [strona projektu](https://nightbossman.github.io/Klisza/) z opisem, zrzutami i przyciskami pobierania najnowszego wydania.
- Wydania otrzymały atestacje pochodzenia `klisza.apk` i `ciemnia.exe` do sprawdzenia poleceniem `gh attestation verify`.

### Zmieniono
- Ikona Kliszy zyskała głębię: kadr wygląda jak okno z cieniem, a słońce ma ciepłą poświatę.
- Ikona Ciemni zyskała głębię z czerwoną poświatą lampy ciemniowej, a jej najmniejsze rozmiary na pasku zadań pozostały płaskie.
- Klisza i Ciemnia stały się wolnym oprogramowaniem na licencji GPL-3.0-or-later, którą podaje okno „O programie Ciemnia”.

## [1.0.12] - 2026-12-14

### Zmieniono
- Galeria przyjmuje dotyk od razu po zamknięciu albumu, Przeglądarki i innych ekranów, bez czekania na koniec animacji.
- Uchwyt szybkiego przewijania reaguje bez opóźnienia, a przewijanie, zaznaczanie, szczypanie i przełączanie Zdjęć i Albumów działają płynniej.
- Przeglądarka szybciej chowa paski po dotknięciu, płynniej przechodzi między zdjęciami i otwiera Opcje zaraz po przesunięciu.
- Przełączniki w Ustawieniach zmieniają się od razu, a albumy, Kosz i liczniki szybciej pokazują zmiany po działaniach użytkownika.
- Pasek klatek filmu i podgląd Znaku wodnego reagują płynniej, a zapis kopii ze Znakiem wodnym przerywa się szybciej.

### Poprawiono
- Dotknięcie kafelka tuż przed zatrzymaniem przewijania mogło nie otworzyć zdjęcia.
- Dotknięcie zakładki lub kafelka w trakcie zamykania albumu albo innego ekranu mogło zostać pominięte.
- W arkuszu Dodaj do albumu klawiatura chowała się po wpisaniu pierwszej litery w wyszukiwarce albumów.

## [1.0.11] - 2026-12-13

### Zmieniono
- Statystyki i Sprzątacz otwierają się kilka razy szybciej i zajmują mniej pamięci przy dużej galerii.
- Okładki Ulubionych, Filmów i Zrzutów ekranu oraz karty albumów pojawiają się szybciej po starcie.
- Szczegóły zdjęcia, pasek klatek filmu i zdjęcia ruchome w Przeglądarce reagują szybciej.
- Wysyłka do Ciemni nie wstrzymuje małych zdjęć za dużym filmem.
- Indeks galerii dostaje nowe indeksy. Pierwsze uruchomienie po aktualizacji jednorazowo je tworzy.

### Poprawiono
- Klisza mogła się zamknąć przy wyświetlaniu miniatury w Prywatnych lub Koszu, gdy system nie przeniósł obrazu do pamięci grafiki.

## [1.0.10] - 2026-12-09

### Zmieniono
- Przyspieszono otwieranie i zamykanie Przeglądarki, przełączanie Zdjęć i Albumów oraz menu.
- Arkusze dolne otwierają się wyraźnie szybciej, a Opcje zdjęcia przechodzą w Szczegóły w tym samym oknie.
- Okna dialogowe, ekrany (Ustawienia, Kosz, Statystyki, Centrum Ciemni, Sprzątacz, album), ich podstrony i paski zaznaczania pojawiają się i znikają płynnie, z przenikaniem.
- Galeria zostaje gotowa pod każdym otwartym ekranem, więc powrót do niej nie zacina się.

### Poprawiono
- Okna, arkusze i paski zaznaczania nie ucinają się już nagle przy zamykaniu, także po wybraniu akcji.

## [1.0.9] - 2026-12-08

### Zmieniono
- Przyspieszono przełączanie między Zdjęciami i Albumami, wchodzenie do albumów i kolekcji, powrót z nich, otwieranie Przeglądarki oraz zaznaczanie: druga zakładka czeka gotowa, a powrót z albumu nie wczytuje galerii od nowa.
- Wygładzono przewijanie siatki przy 8 i 12 kolumnach i zmniejszono zużycie pamięci przy 12 kolumnach.
- Klisza trzyma w pamięci więcej miniatur, więc po powrocie w przewinięte miejsce i po zmianie liczby kolumn zdjęcia od razu są ostre.

### Poprawiono
- Wczytane miniatury nie rozmywają się już przy szybkim przewijaniu w górę i w dół, także przy 12 kolumnach.
- Okładki albumów nie znikają na chwilę przy zmianie układu Albumów.

## [1.0.8] - 2026-12-07

### Dodano
- Dodano smukły pasek przewijania w Albumach, Koszu, Sprzątaczu, Statystykach, Centrum Ciemni, Dzienniku zdarzeń, Ustawieniach, na listach folderów i w arkuszu „Dodaj do albumu”.

### Zmieniono
- Wygładzono hamowanie przewijania na wzór Galerii MIUI: delikatny ruch nie urywa się po ułamku sekundy, a mocne machnięcie nie przeskakuje o tygodnie zdjęć.
- Przebudowano uchwyt szybkiego przewijania: smuklejsza kapsuła na cienkiej szynie pojawia się od razu przy pierwszym ruchu, po chwyceniu poszerza się, pokazuje strzałki i lekko wibruje, a dymek z datą płynnie się pojawia i znika.

### Poprawiono
- Usunięto podwójną prędkość siatki przy chowaniu i pokazywaniu górnego paska, także przy zmianie kierunku przewijania.

## [1.0.7] - 2026-12-07

### Zmieniono
- Przyspieszono uruchamianie Kliszy: Zdjęcia pokazują siatkę z ostrymi miniaturami po około 0,3 s zamiast ponad sekundy, bez ekranu ładowania.
- Przesunięto synchronizację galerii i pracę w tle na moment po pokazaniu siatki, żeby nie spowalniały pierwszych klatek.

### Poprawiono
- Usunięto zbędne ponowne wczytywanie całej Wstęgi po każdym uruchomieniu, gdy w galerii nic się nie zmieniło.

## [1.0.6] - 2026-12-05

### Dodano
- Dodano kopiowanie zdjęcia do schowka przez przytrzymanie go w Przeglądarce przez 1,5 s, z błyskiem i delikatnym wciśnięciem zdjęcia.
- Dodano przycisk „Edytuj” w dolnym pasku Przeglądarki jako zapowiedź edytora zdjęć.
- Dodano w Ciemni nazwę handlową telefonu, np. „POCO X3 Pro”, zamiast kodu modelu.

### Zmieniono
- Wyłączono domyślnie powiadomienie Ciemni o rozpoczęciu odbioru, które można włączyć w menu Powiadomienia.
- Uzupełniono powiadomienie Ciemni po odbiorze o rodzaj multimediów i rozmiar z dwoma miejscami po przecinku, np. „Odebrano 7 obrazów (11,53 MB)”.
- Zmieniono linię stanu Ciemni na „Ciemnia · Online” i pozycję menu na „Autostart”.
- Ustawiono w dolnym pasku Przeglądarki stałe cztery przyciski: Wyślij do Ciemni, Ulubione, Edytuj i Kosz, a Opcje przeniesiono do prawego górnego rogu.
- Usunięto nagłówek sekcji Aparatu w Albumach i odsunięto tę sekcję od sąsiednich.
- Wyróżniono sumę w Sprzątaczu i przyciemniono karty kategorii.
- Zwężono uchwyt szybkiego przewijania i dodano jego płynne wysuwanie z prawej krawędzi.
- Obniżono nagłówek albumu, żeby zmieściło się więcej zdjęć.

### Poprawiono
- Uruchomiono kategorię „Duże i nieotwierane” w Sprzątaczu od pierwszego dnia, z miniaturami i listą elementów.
- Zsynchronizowano chowanie interfejsu Przeglądarki z paskami telefonu i usunięto miganie przycisków.
- Usunięto miganie daty i źródła w nagłówku Przeglądarki przy przesuwaniu zdjęć.
- Naprawiono ucinanie podpisu „Dodaj album”.

## [1.0.5] - 2026-12-05

### Dodano
- Dodano opcję „Kopiuj”, która kopiuje zdjęcie z Przeglądarki do schowka.
- Dodano pod okładkami albumów zieloną liczbę elementów dodanych od północy.
- Dodano menu z sortowaniem w kolekcjach Ulubione, Filmy, Zrzuty ekranu i Prywatne.

### Zmieniono
- Przeniesiono „Dodaj album” do rzędu skrótów między Prywatnymi a Koszem.
- Przyciemniono ekran przy otwartym menu i dodano ikony do wszystkich pozycji menu.
- Ułożono menu albumu alfabetycznie, z „Usuń album” na końcu.
- Przeniesiono znaczek rodzaju elementu do lewego dolnego rogu kafelka i zastąpiono przyciemniony róg delikatną poświatą.
- Usunięto ikony z okładek Filmów i Zrzutów ekranu.

### Poprawiono
- Naprawiono rozmazany wygląd czasu filmu i ikon na kafelkach.
- Wyrównano szerokość wszystkich kafelków siatki.
- Poprawiono ostrość okładek albumów.

## [1.0.4] - 2026-12-05

### Dodano
- Dodano w Centrum Ciemni przycisk „Rozłącz Kliszę”, który po potwierdzeniu usuwa sparowanie z Ciemnią.

### Zmieniono
- Zastąpiono przycisk „Wstecz” strzałką w linii nagłówka na wszystkich ekranach.
- Przeniesiono Filmy i Zrzuty ekranu do sekcji „Aparat, filmy i zrzuty” w Albumach.
- Przeniesiono „Nowy album” do górnego paska zakładki Albumy.
- Wyróżniono przycisk „Testuj połączenie” i powiększono kropkę stanu na ikonie Ciemni.
- Pogrubiono nazwy albumów i wyszarzono liczby elementów pod nimi.

### Poprawiono
- Naprawiono ucinanie liczby elementów pod okładką albumu.

## [1.0.3] - 2026-12-04

### Poprawiono
- Usunięto opóźnienie przy otwieraniu dużych albumów i kolekcji, gdy Klisza analizuje dużą galerię.

## [1.0.2] - 2026-12-04

### Poprawiono
- Usunięto zbędny prefiks `\\?\` ze ścieżki folderu zapisu w Centrum Ciemni.
- Połączono w jeden album foldery różniące się tylko wielkością liter, na przykład `pictures` i `Pictures`.
- Usunięto opóźnienie przy otwieraniu małych albumów, gdy Klisza analizuje dużą galerię.

## [1.0.1] - 2026-12-04

### Poprawiono
- Naprawiono nagłówek powiadomień Ciemni, który czasem pokazywał techniczny identyfikator zamiast nazwy „Ciemnia”.

## [1.0.0] - 2026-12-04

### Dodano
- Wydano stabilną Kliszę na Androida z Wstęgą zdjęć i filmów, Przeglądarką, Albumami, Prywatnymi i Koszem.
- Udostępniono Statystyki galerii i Sprzątacza z podglądem elementów przed przeniesieniem do Kosza.
- Udostępniono Centrum Ciemni z parowaniem kodem QR, Kolejką Paczek, Historią, diagnostyką i znacznikiem „Na PC”.
- Udostępniono archiwizację albumów, automatyczną wysyłkę nowych elementów i zwalnianie miejsca po potwierdzonym odbiorze.
- Wydano stabilną Ciemnię na Windows z obsługą w zasobniku, wyborem folderu zapisu, wznawianiem transferu i deduplikacją plików.

## [0.11.0] - 2026-12-03

### Dodano
- Dodano parowanie Kliszy z Ciemnią kodem QR, wskaźnik połączenia i adres ręczny.
- Dodano trwałą Kolejkę Paczek, wysyłkę przez Wi-Fi bez limitu danych i automatyczne wznowienie przerwanej wysyłki.
- Dodano powiadomienia o postępie, potwierdzonym odbiorze i błędach oraz znacznik „Na PC”.
- Dodano Centrum Ciemni z postępem, Historią, sprawdzaniem obecności plików na PC, diagnostyką i Dziennikiem zdarzeń.
- Dodano ostrzeżenia przed usunięciem niewysłanych elementów, wysyłkę z Kosza i uruchamianie retencji po odbiorze.
- Dodano archiwizację albumów, wysyłkę nowych elementów, odtwarzanie znaczników „Na PC” i zmianę nazwy folderu na PC.
- Dodano sekcję „Kopia zapasowa” w Statystykach.

## [0.10.0] - 2026-11-29

### Dodano
- Dodano Sprzątacza z ośmioma kategoriami, zakresem wybranego albumu, ignorowaniem sugestii i przenoszeniem do kosza po potwierdzeniu.

## [0.9.0] - 2026-11-28

### Dodano
- Dodano Statystyki galerii z rekordami, podziałami, wykresami czasu i przejściem z wybranego miesiąca do Wstęgi.

## [0.8.0] - 2026-11-27

### Dodano
- Dodano Kosz z przywracaniem do oryginalnego folderu, ustawianą retencją oraz ostrzeżeniem przed automatycznym usunięciem.
- Dodano usuwanie albumów z podsumowaniem i postępem oraz trwałe usuwanie zaznaczenia i opróżnianie Kosza po potwierdzeniu.

## [0.7.0] - 2026-11-26

### Dodano
- Dodano zakładkę Albumy z kolekcjami, okładkami i widokiem listy lub siatki.
- Umożliwiono tworzenie albumów, przenoszenie i kopiowanie plików z cofnięciem, zmianę nazw i wybór okładek.
- Dodano ukrywanie folderów, sugestie ukrywania pamięci podręcznej i filtr małych obrazków na Wstędze.
- Dodano album Prywatne otwierany odciskiem palca lub blokadą ekranu telefonu.

## [0.6.0] - 2026-11-23

### Dodano
- Dodano pełnoekranową Przeglądarkę z przejściem z kafelka i powrotem gestem w dół, powiększaniem zdjęć oraz odtwarzaniem GIF-ów, animowanego WebP i zdjęć ruchomych.
- Dodano sterowanie filmami, Pasek klatek, zapętlanie krótkich filmów i powrót do zapisanej pozycji w dłuższych.
- Dodano Szczegóły, Ulubione, Znak wodny z presetami i systemowe akcje udostępniania, otwierania w innej aplikacji oraz ustawiania tapety.
- Umożliwiono otwieranie zdjęć i filmów w Kliszy z innych aplikacji.

## [0.5.0] - 2026-11-19

### Dodano
- Dodano Wstęgę z nagłówkami dat i uchwytem, siatkę 4/8/12 kolumn zmienianą szczypaniem, motywy, znaczki, zaznaczanie przeciąganiem i sortowanie Zdjęć.

## [0.4.0] - 2026-10-16

### Dodano
- Dodano prowadzony pierwszy start, trwały indeks zdjęć i filmów, wybór własnych folderów oraz wznawialne uzupełnianie dat, wymiarów, formatów, źródeł i rozmytych podglądów w tle.

## [0.3.3] - 2026-10-14

### Poprawiono
- Naprawiono menu Ciemni, które nie otwierało się prawym przyciskiem myszy ani klawiaturą, oraz otwieranie folderu zapisu dwuklikiem ikony w zasobniku.

## [0.3.2] - 2026-10-14

### Poprawiono
- Poprawiono menu Ciemni otwierane prawym przyciskiem myszy, ograniczono zapis mapy albumów do rzeczywistych zmian i zabezpieczono tworzenie folderów, kolizje oraz zastrzeżone nazwy Windows.

## [0.3.1] - 2026-10-13

### Poprawiono
- Poprawiono otwieranie menu Ciemni lewym kliknięciem i dodano czytelne okno „O programie Ciemnia” z ikonami, nagłówkami oraz odnośnikami do licencji.

## [0.3.0] - 2026-10-13

### Dodano
- Udostępniono Ciemnię z zasobnikiem, parowaniem kodem QR, bezpiecznym odbieraniem plików, powiadomieniami i automatycznym uruchamianiem razem z Windowsem.

## [0.2.0] - 2026-10-09

### Dodano
- Dodano narzędzia do parowania, wysyłania testowych paczek i sprawdzania połączenia z Ciemnią.

## [0.1.0] - 2026-10-09

### Dodano
- Udostępniono pierwszą instalowalną Kliszę z własną ikoną i pustym ekranem startowym.
- Dodano plik Ciemni dla Windows z własną ikoną aplikacji.
