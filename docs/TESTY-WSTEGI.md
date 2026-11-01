# Testy wstęgi Zdjęcia · C4

## Zakres części 1/2

Nagłówki dni przy 4 kolumnach, miesięcy przy 8/12 i grupa „Bez daty” korzystają z dat wykonania zapisanych w indeksie. Wstęga nie otwiera plików dla ustalenia grup. Każdy nagłówek zajmuje cały rząd; kolejna grupa zaczyna od lewej, a poprzedni rząd może zostać niepełny. D-234 opisuje mapowanie pozycji i wyprzedzenie miniatur.

Daty są lokalne według aktualnej strefy telefonu. Dziś/Wczoraj aktualizują się po powrocie do aktywnej zakładki oraz po systemowej zmianie dnia, czasu lub strefy, bez własnego timera. W bieżącym roku nagłówek dnia pomija rok, w pozostałych go podaje. Miesiąc zawsze ma rok. Etykiety i wzorce pochodzą z strings.xml; polski język dat nie zależy od języka urządzenia.

Przy szczypaniu grupowanej wstęgi pozostaje ten sam element i pionowe miejsce dotknięcia w kafelku. Kolumna może się zmienić: początek grupy od lewej i chronologiczna kolejność wyznaczają ją jednoznacznie. To jawne odstępstwo poziome D-235 od D-037/KL-SIATKA-1, z pierwszeństwem późniejszego D-105 i KL-ZDJECIA-4. Płaska siatka zachowuje punkt w obu osiach według C3.

Szybkie przewijanie i stany puste opisuje część 2/2 poniżej. Wybór sortowania i płaska siatka dla kluczy innych niż data dołączą w C6. Kliknięcie nagłówka do zaznaczania grupy powstaje w C5. Wersja pozostaje 0.4.0, schemat Room 3 i protokół bez zmian.

## Zakres części 2/2

Po rozpoczęciu przewijania prawa krawędź pokazuje pigułkę 40×48 dp z celem dotyku 48×48 dp. Przeciąganie odsłania dymek miesiąca i roku albo „Bez daty”; te same skoki są dostępne przez regulację postępu czytnikiem. Uchwyt znika po 1,5 s bezczynności, z uwzględnieniem systemowego czasu dostępności. W spoczynku nie ma odpytywania. Podczas przeciągania odczyty miniatur są anulowane; po puszczeniu wraca bieżąca kolejka widocznych i wyprzedzających miniatur.

PhotosScroll uwzględnia rzędy mediów, nagłówki, niepełne rzędy i odstępy. Wysokość zawiniętego nagłówka jest poprawiana po pomiarze; nieodwiedzone nagłówki korzystają z wysokości pojedynczej linii. Skok do krańca zawsze odsłania pierwszy lub ostatni element. Przy 12 kolumnach tor zawiera lata w pozycji początku roku, z pominięciem kolidujących etykiet przy małym odstępie. Bez daty nie otrzymuje wymyślonego roku. D-236 opisuje wybory geometrii i terminu ukrycia.

Pusta galeria, brak dostępu i błąd indeksu mają ikonę Lucide 48 dp w okręgu 96 dp, zdanie bodyLarge i działającą akcję, gdy jest potrzebna. Brak dostępu ma pierwszeństwo przed zapisanymi elementami i błędem. Po ukończeniu pierwszego uruchomienia „Nadaj dostęp” przywraca dostęp bez powtarzania jego kroków; po odmowie kolejna próba otwiera szczegóły aplikacji. Jawne sprawdzanie uprawnień i pierwszy start zachowują istniejący przebieg (D-237).

Synchronizacja pokazuje cienki pasek pod górnym paskiem, również podczas późniejszego uzgadniania zmian. Bez znanej liczby wskaźnik jest nieoznaczony, a przy wyłączonych animacjach nieruchomy. Room napełnia siatkę porcjami przed Ready; puste oczekiwanie na pierwszy rekord pokazuje indeksowanie zamiast komunikatu pustej galerii. Nie dochodzi drugi skaner ani migracja.

## Wynik części 1/2 · 2026-10-18

Przeszły 73 testy JVM (7 nowych) i pełne 140 testów telefonu (10 nowych). Po pełnym zestawie dodatkowo przeszło 10 testów C4 z zaostrzonym przypadkiem zmiany gęstości podczas nieobecności siatki. Buildy debug, podpisany release i oba warianty benchmark, lintDebug, verifyModuleBoundaries oraz repo-guard są poprawne. Kolejki miniatur są osobne dla gęstości i aktywności, więc sprzątanie poprzedniego odczytu nie czyści nowego; sześć podglądów testuje również powrót miniatur po przegrupowaniu. Sprawdzono wolne i szybkie przewijanie przez nagłówki o innej wysokości oraz powrót ładowania po zatrzymaniu. To testy zachowania; pełna ocena płynności pozostaje w C7.

Obejrzano sześć podglądów obu motywów przy 4/8/12 i tekście 200%: pełne etykiety, nagłówki bez tła/linii, grupy od lewej i czytelne miniatury. APK release 2 796 925 B ma poprawny podpis i profil startowy, nie pakuje zasobów syntetycznych; został zainstalowany i uruchomiony na POCO. W piaskownicy konfiguracja podpisu nie była dostępna dla Gradle; pełny końcowy build wykonano z istniejącą konfiguracją właściciela poza piaskownicą.

Usunięto debug/test z 99 578 KiB mediów syntetycznych, 3 084 KiB miniatur i 21 podglądami; także pięć pustych folderów testowych telefonu oraz sześć lokalnych PNG. MediaStore ma zero wpisów testowej aplikacji, na telefonie pozostaje release. Target 4 605 671 380 B jest poniżej 5 GB. local/c4-timeline/ zawiera tylko małe raporty i logi; bez worktree, kopii EXE i danych 1 GiB.

## Wynik części 2/2 · 2026-10-19

Pierwotnie zadeklarowano ukończenie części 2/2 i całego C4. Właściciel zgłosił następnie urwanie przeciągania i bardzo niską płynność; etap ponownie otwarto. Poniższe wyniki tego pierwszego przebiegu nie dowodzą ciągłości gestu ani wydajności: przeszło 78 testów JVM (5 nowych) oraz pełne 152 testy telefonu (12 nowych). Debug, podpisany release, benchmarkRelease i nonMinifiedRelease, lintDebug, verifyModuleBoundaries oraz repo-guard były poprawne. Wybór sortowania pozostaje w C6, zaznaczanie nagłówkiem w C5.

Obejrzano 14 podglądów przy tekście 200%: sześć dymków przy 4/8/12 w obu motywach, dwa układy znaczników lat i sześć stanów pustych/dostępu/błędu. Dymki mieszczą się na ekranie, lata nie nachodzą na siebie, tekst jest pełny, a błędy używają roli error. Release 2 830 113 B ma poprawny podpis i profil startowy, nie zawiera danych syntetycznych; został zainstalowany i uruchomiony na POCO.

Usunięto pakiety debug/test z 99 578 KiB mediów syntetycznych, 9 484 KiB miniatur i 35 podglądami; także pięć pustych folderów telefonu i 14 lokalnych PNG. MediaStore ma zero wpisów testowych. Target 4 605 671 380 B pozostaje poniżej 5 GB. local/c4-fast-scroll/ zawiera tylko małe raporty i logi; bez worktree, kopii EXE i danych 1 GiB. D-236/D-237 opisują wybory, wersja pozostaje 0.4.0.

## Poprawka po odbiorze · 2026-10-19

Poprzedni test przeciągania wykonywał pojedynczy ruch. Po rozszerzeniu go o aktualizację generacji indeksu i ThumbHash podczas tego samego dotyku błąd odtworzono na telefonie: drugi ruch już nie przewijał siatki. Nowa lista Room zmieniała PhotosTimeline, co restartowało pointerInput i zamykało kolejkę w trakcie gestu. D-238 wiąże ich życie ze stanem siatki i wyznacza cel na aktualnych danych. Ten sam przypadek po poprawce przechodzi bez puszczania palca, podobnie pozostałe testy uchwytu i 10 integracyjnych wstęgi/szczypania.

W izolowanym, minifikowanym release na POCO, z 10 000 elementów demo-media, dwa rzeczywiste gesty Androida po 3,5 s przemieściły uchwyt z y=175 do y=2186 i z powrotem do y=187 na ekranie wysokości 2400 px. To pomiar ciągłości, nie odbiór płynności: dumpsys gfxinfo podał 221 spóźnionych klatek na 268 (82,46%), P50 53 ms, P95 81 ms i P99 97 ms. Osobne trzy zwykłe przesunięcia siatki dały 17/283 (6,01%) i P95 31 ms; nie wykazały konkretnego wyniku 12 FPS ani spełnienia D-034.

Profil próbkowania lokalizuje koszt w wymuszonym układaniu siatki przez scrollToItem oraz formatowaniu tekstów. D-239 zleca pozycję do następnego pomiaru i pamięta przekształcony tekst dla tej samej treści; build debug/test, 67 testów modelu i 5 uchwytu przeszły. Podpisany release, izolowany benchmarkRelease, lintDebug, verifyModuleBoundaries oraz repo-guard są poprawne.

Po D-239 ten sam scenariusz dwóch gestów release po 3,5 s ponownie dociera do dołu (y=2186) i góry (y=187). Wynik gfxinfo to 18/415 spóźnionych klatek (4,34%), P50 15 ms, P95 32 ms i P99 48 ms. Osobne trzy zwykłe przesunięcia po 1600 ms dały 1/293 (0,34%), P50 6 ms, P95 10 ms i P99 14 ms. Scenariusze przed i po używały tej samej syntetycznej galerii 10000 elementów na POCO; profil próbkowania był wyłączony podczas pomiarów. Poprawa jest wyraźna, ale D-034 (<1% klatek powyżej 8,3 ms) nadal nie jest zaliczone; jank z gfxinfo nie jest tą samą metryką. Nie przeliczamy percentyli czasu renderowania na FPS. Wygląd uchwytu nie został zmieniony, C4 pozostaje otwarty.

Poprawiony podpisany release 0.4.0 (2 830 113 B) został zainstalowany i uruchomiony w zwykłej Kliszy. Podpis, profil startowy i brak danych syntetycznych w APK potwierdzono. Usunięto pakiety debug/test/benchmark; debug zawierał 99 578 KiB mediów, 6 812 KiB miniatur i 14 podglądów. Usunięto też własne zrzuty/XML/trace telefonu, surowy profil i lokalny podgląd; zostały małe raporty/logi/skrypty w local/c4-fast-scroll/. MediaStore ma zero wpisów testowych, target 4 605 671 380 B jest poniżej 5 GB; bez worktree, danych 1 GiB i kopii EXE.

## Dopracowanie po odbiorze · 2026-10-19

D-240 odracza odczyt pozycji uchwytu/dymka do układania i ogranicza aktualizację etykiety do zmiany miesiąca. Najnowszy cel trafia do siatki najwyżej raz na klatkę; obserwacja bezczynności nie aktualizuje już licznika kompozycji przy każdym przesunięciu. Pigułka 40×48 dp zachowuje cel dotyku 48×48 dp, ma delikatny obrys/cień i kolor dotyku/fokusu primary/onPrimary. Znika pełnowysokościowa linia, pozostają lata przy 12 kolumnach.

Rozszerzona regresja uchwytu sprawdza przytrzymanie przez ponad 2 s, odwrócenie kierunku bez puszczania, aktualizacje indeksu/ThumbHash i wymiary pigułki. Przeszły wszystkie 5 testów uchwytu, 78 JVM, buildy debug/podpisany release/oba benchmark, lintDebug i verifyModuleBoundaries. Porównanie wydajności korzysta z nowego PhotosScrollBenchmark według D-241; wcześniejsza próba gfxinfo tej sesji jest odrzucona z powodu możliwego nałożenia testów.

Macrobenchmark resetuje kompilację, a na referencyjnym Androidzie 13 również stan aplikacji. Setup przechodzi pierwszy start wyłącznie pakietu .benchmark, przed pomiarem, po przyznaniu mu dostępu do zdjęć/filmów. Pola MIUI dotyczą tylko testowego DataStore; nie zmieniają systemowych ustawień. Wersje przed/po używają CompilationMode.Full i po trzy powtórzenia dwóch scenariuszy: dwa ciągłe gesty uchwytu po 3,5 s z asercjami obu końców oraz trzy zwykłe przesunięcia po 1,6 s. CPU i frameOverrun są odrębnymi wynikami. Udział próbek CPU >8,3 ms nie dowodzi dotrzymania budżetu GPU; pełna bramka C7 pozostaje odrębna.

| Metryka Macrobenchmark | Baza D-239 | Po D-240 | Po D-242 |
|---|---:|---:|---:|
| Zwykłe przewijanie: P95 CPU | 22,532 ms | 24,677 ms | 14,880 ms |
| Zwykłe przewijanie: CPU >8,3 ms | 31,272% | 34,379% | 43,407% |
| Zwykłe przewijanie: przekroczony termin | 18,320% | 18,319% | 6,884% |
| Uchwyt: P95 CPU | 41,294 ms | 44,975 ms | 35,850 ms |
| Uchwyt: CPU >8,3 ms | 93,067% | 82,071% | 82,659% |
| Uchwyt: przekroczony termin | 90,599% | 81,849% | 86,609% |

Baza a5c33f1 ma 857/851 klatek (zwykłe/uchwyt), D-240 ma 797/898, D-242 ma 857/1038; po trzy pełne powtórzenia, thermalThrottleSleepSeconds = 0. Nie są to te same metryki co poprzedni gfxinfo i nie przeliczamy ich na FPS. USB przerwało pierwszą serię uchwytu po dwóch śladach; do tabeli trafiły wyłącznie trzy ukończone przebiegi osobno uruchomionego heldFastScroll. Raporty JSON oraz skrypt agregujący są w local/c4-fast-scroll/refinement-*.json i summarize-refinement.ps1. Wynik nie zalicza D-034: mniejsze P95 nie wystarcza, a udział CPU >8,3 ms przy zwykłym ruchu wzrósł. C4 pozostaje otwarty.

Po D-240 próbka głównego wątku wykazała około 0,847 s w korekcie tekstu i 0,435 s w grupowaniu dat, przy 6,449 s pracy. D-242 używa polskich zasobów kafelka bez zmiany nazw plików, pamięta geometrię według dat oraz pozycje według ID, a porównanie projekcji Room wykonuje poza głównym wątkiem. Regresja sprawdza dosłowne spacje i interpunkcję nazw. Profil z próbkowaniem jest wyłącznie diagnozą kosztu, bez zaliczenia wydajności.

Po D-242 przeszły pełne 153 testy telefonu (jeden nowy) i 78 JVM, buildy debug/podpisany release/benchmarkRelease/nonMinifiedRelease, lintDebug i verifyModuleBoundaries. Oba scenariusze Macrobenchmark przeszły po trzy powtórzenia, wraz z asercjami końców uchwytu. Podpisany release 0.4.0 (2 830 113 B), z profilem startowym i bez danych syntetycznych, został zainstalowany i uruchomiony na POCO. Osiem podglądów D-240 obu motywów przy 200% obejrzano; D-242 nie zmienia ich warstwy wizualnej.

Usunięto debug/test/benchmark/benchmark.tests wraz z prywatnymi mediami; debug zawierał 99 578 KiB mediów, 8 693 KiB cache i 35 PNG. Usunięto 106 870 KiB katalogu pomiarowego telefonu, osiem lokalnych PNG, surowy profil i cztery puste foldery testowe. MediaStore ma zero wpisów aplikacji testowej, a na telefonie pozostaje tylko zwykły release. Target 4 605 671 380 B jest poniżej 5 GB; pod local/c4-fast-scroll/ pozostały tylko małe raporty, logi i skrypty. Bez worktree, danych 1 GiB i kopii EXE. Ponowną enumerację USB odnotował Windows, ale przyczyna nie została ustalona; połączenie wróciło bez obsługi telefonu przez właściciela.

## Zamknięcie części 2/2 · 2026-10-19

Profil simpleperf izolowanego release (nonMinified, kompilacja speed, dwa gesty uchwytu po 3,5 s) pokazał, gdzie po D-242 zostawał czas głównego wątku. Kompozycja kafelka zajmowała 21%: opis przez String.format 6%, URI 3%, efekty i podgląd. Rekompozycje zajmowały 28%, bo każda gotowa miniatura i zmiana widoczności unieważniały wszystkie kafelki. W tle cztery wątki Room powtarzały zapytania 10 000 Zdjęć i folderów po każdym zapisie wzbogacania. Profil służył tylko lokalizacji kosztu; liczby zmian pochodzą z Macrobenchmark.

D-243 rysuje kafelek jednym węzłem i przekazuje obraz do slotu tego kafelka. Opis powstaje z wzorca bez String.format, a elementy rozkładają się na pule ponownego użycia dopasowane do skoku uchwytu. D-244 przyjmuje z Room najwyżej jedną listę na 500 ms, bez opóźniania pierwszej zmiany. Po zmianach kafelek zajmuje 4% głównego wątku, rekompozycje 9%, a resztę LazyGrid przy tworzeniu nowych elementów.

| Metryka Macrobenchmark (D-241) | HEAD e625cee | D-243/D-244 bez pul | Z pulami |
|---|---:|---:|---:|
| Zwykłe przewijanie: P95 CPU | 13,38 ms | 7,27 / 8,43 ms | 7,29 ms |
| Zwykłe przewijanie: CPU >8,3 ms | 27,04% | 3,40 / 5,23% | 3,83% |
| Zwykłe przewijanie: przekroczony termin | 3,45% | 0,23 / 0,00% | 0,00% |
| Uchwyt: P50 / P95 CPU | 17,60 / 31,55 ms | 11,06 / 18,94 ms; 10,76 / 19,96 ms | 9,95 / 16,85 ms |
| Uchwyt: CPU >16,7 ms | 56,10% | 7,49 / 9,55% | 5,14% |
| Uchwyt: przekroczony termin | 80,04% | 12,05 / 14,29% | 9,36% |

Wszystkie serie wykonano tego samego dnia na POCO, tą samą instrumentacją i po trzy powtórzenia scenariusza. Kolejność: HEAD, bez pul, z pulami, ponownie bez pul; thermalThrottleSleepSeconds = 0. Telefon ma ustawione przez właściciela 60 Hz, więc przekroczony termin oznacza ponad 16,7 ms. Seria z pulami nie zawiera jeszcze zwalniania obrazów przy dezaktywacji slotu. Końcowej serii na commicie nie dało się wtedy ukończyć: MIUI odrzucało ponowną instalację pakietu .benchmark, którą wykonuje Macrobenchmark (INSTALL_FAILED_USER_RESTRICTED). Raporty JSON, skrypty i zestawienie są w local/c4-close/.

### Końcowa seria · 2026-11-01

Po odblokowaniu instalacji przez USB powtórzono pomiar tą samą instrumentacją, najpierw dla bazy e625cee, a zaraz po niej dla 105bc3d (kod D-243/D-244 ze zwalnianiem obrazów). Telefon nadal pracował przy 60 Hz; thermalThrottleSleepSeconds = 0.

| Metryka Macrobenchmark (D-241) | Baza e625cee | 105bc3d |
|---|---:|---:|
| Zwykłe przewijanie: P95 CPU | 12,38 ms | 6,66 ms |
| Zwykłe przewijanie: CPU >8,3 ms | 22,55% | 0,94% |
| Zwykłe przewijanie: przekroczony termin | 1,61% | 0,12% |
| Uchwyt: P50 / P95 CPU | 16,08 / 27,26 ms | 8,89 / 13,95 ms |
| Uchwyt: CPU >8,3 ms | 78,12% | 68,08% |
| Uchwyt: CPU >16,7 ms | 45,46% | 1,74% |
| Uchwyt: przekroczony termin | 70,06% | 3,25% |

Baza ma 869/1179 klatek (zwykłe/uchwyt), 105bc3d 855/1325. Pierwsza próba uchwytu na 105bc3d nie przeszła asercji benchmarku: po drugim geście UiAutomator nie znalazł uchwytu przy górnym końcu toru. Powtórzony osobno scenariusz przeszedł we wszystkich trzech powtórzeniach i do tabeli trafił tylko ten ukończony przebieg. Wcześniejsze serie bazy i nowego kodu nie miały tej usterki; to wyszukiwanie uchwytu w benchmarku, a nie przerwanie gestu.

D-034 nadal nie jest zaliczone. Uchwyt przekracza 8,3 ms CPU w 68,08% klatek, bo każdy skok tworzy cały widok LazyGrid. Zwykłe przewijanie 4 kolumn przy 60 Hz mieści się w 0,94% próbek CPU powyżej 8,3 ms. Ta metryka nie obejmuje czasu GPU, 12 kolumn ani 120 Hz, więc nie zastępuje bramki C7. Według D-245 C4 zamykamy na kryterium planu, ciągłości gestu i zmierzonej poprawie, a bramka D-034 przechodzi do C7. CI dla 105bc3d przeszło 2026-11-01 we wszystkich czterech zadaniach.

Przeszło 80 testów JVM (dwa nowe dla ograniczenia aktualizacji) i pełne 153 testy telefonu, a także 42 testy siatki, wstęgi i uchwytu po każdej zmianie kafelka. Testy rozpoznają rodzaj obrazu przez właściwość semantyki TileImage. Przeszły buildy debug, podpisany release, benchmarkRelease i nonMinifiedRelease oraz lintDebug, verifyModuleBoundaries i repo-guard. Obejrzano cztery podglądy: siatki 4 i 8 kolumn w obu motywach, dymek 12 kolumn i wstęgę. Kafelki są kwadratowe i przycięte do środka, filmy mają miniatury. Release 0.4.0 (2 830 113 B, podpis v2, profil startowy, bez danych syntetycznych) zainstalowano jako aktualizację zwykłej Kliszy i uruchomiono bez błędów.

Usunięto pakiety debug, debug.test i benchmark.tests razem z prywatnymi mediami oraz 6 123 KiB podglądów. Usunięto też profile simpleperf i pliki tymczasowe Macrobenchmark z /data/local/tmp. MediaStore nie ma wpisów aplikacji testowych. Lokalnie usunięto APK, próbki profili i podglądy; local/c4-close/ ma 780 KiB raportów, logów i skryptów. Target 4 124 143 304 B jest poniżej 5 GB.

## Pokrycie wymagań

| Wymaganie | Automatyczny dowód / odbiór |
|---|---|
| KL-ZDJECIA-1, D-105 | Istniejący PhotosIndexTest sprawdza zapisany indeks, kolejność i wykluczenia ukrytych/Prywatnych/Kosza/brakujących/odłączonych. Filtr małych obrazków dołączy wraz ze swoim ustawieniem w E4. |
| KL-ZDJECIA-2 | PhotosTimelineTest: dni 4, miesiące 8/12, osobne lata, zakresy i Bez daty; lokalna północ oraz dwie powtórzone godziny zmiany czasu. PhotosTimelineScreenTest: Dziś/Wczoraj, bieżący i poprzedni rok, oba gęste układy, rzeczywiste domyślne wejście PhotosTab i zmiana dat/usunięcie elementu. Odbiór zmiany dnia/strefy poniżej. |
| KL-ZDJECIA-3 | PhotosTimelineTest porównuje dokładnie wszystkie 12 mianowników z LLLL i 12 dopełniaczy z MMMM na JVM. PhotosTimelineScreenTest powtarza je na Androidzie, korzystając z rzeczywistych wzorców strings.xml. |
| KL-ZDJECIA-4 | PhotosTimelineScreenTest: pełny rząd nagłówka, niepełna poprzednia grupa, nowa grupa od lewej przy 4/8/12. PhotosTimelineTest: jawne pozycje i rzędy nagłówków, mediów i grupy Bez daty. |
| KL-SIATKA-1, D-235 | PhotosTimelineScreenTest: cztery rzeczywiste przejścia szczypaniem z tym samym ID i pionową pozycją; zmiana ustawienia gęstości podczas nieobecności siatki i odtworzenie po powrocie, także powtórnym. PhotosTimelineTest: geometria bez pustych początkowych pól. Istniejący GridPinchTest nadal sprawdza płaską siatkę w obu osiach i animację. |
| KL-SIATKA-4, D-033 | PhotosTimelineScreenTest: żądania odpowiadają widocznym ID, nagłówki nie trafiają do miniatur ani wzbogacania, anulowanie po przewinięciu i dezaktywacji. PhotosTimelineTest: trzy rzędy z nagłówkami, końce i oba kierunki. Pomiar ruchu używa przesunięcia wspólnych widocznych elementów, by zmienna wysokość nagłówka nie udawała skoku szybkości. Progi i pomiar C3 pozostają; pełna płynność w C7. |
| DS-EKRANY-2, DS-JEZYK-1, DS-TYPO-4, DS-DOSTEP-1/3 | Nagłówek dnia labelLarge 600, miesiąca titleMedium, onSurface, bez tła, ramek i linii; semantyka heading. Testy C1 pilnują kontrastu. PhotosTimelineScreenTest tworzy sześć podglądów z rzeczywistych miniatur demo-media w obu motywach przy tekście 200%. Odbiór wyglądu i czytnika poniżej. |
| KL-ZDJECIA-5, DS-EKRANY-2, DS-DOSTEP-2/3/4 | PhotosScrollTest: skraje, odstępy, niepełne rzędy, wysokości nagłówków i lata bez Bez daty. PhotosFastScrollTest: ciągłe przeciąganie z aktualizacją generacji i ThumbHash bez puszczenia palca (D-238), anulowanie odczytów, regulacja przez semantykę, skraje, dymki, niekolidujące lata tylko przy 12 kolumnach, brak uchwytu dla krótkiej listy, bezczynność i oba motywy przy 200%. Klucze sortowania inne niż data dołączą w C6. |
| KL-ZDJECIA-7, DS-EKRANY-11, DS-JEZYK-4, DS-RUCH-3 | PhotosEmptyStateTest: ikona/okrąg, komunikat pustej galerii, działające akcje dostępu i ponowienia, pierwszeństwo braku dostępu przed zapisanymi danymi, znany i nieznany postęp pod paskiem, napływ z Room przed Ready, cofnięcie/przywrócenie dostępu w pełnej aplikacji, zachowanie pierwszego startu i oba motywy przy 200%. Odbiór rzeczywistego dialogu/ustawień oraz czytnika poniżej. |
| KL-ZDJECIA-6 | C6; do tego czasu Zdjęcia zachowują malejącą kolejność daty z zapytania C3. |

## Polecenia

Z katalogu android: `./gradlew -q --console=plain :core:model:test :app:assembleDebug :app:assembleDebugAndroidTest`. Testy modułu na telefonie z katalogu głównego: `./tools/test-android-device.ps1 -TestClass pl.nightbosman.klisza.PhotosTimelineScreenTest,pl.nightbosman.klisza.PhotosFastScrollTest,pl.nightbosman.klisza.PhotosEmptyStateTest,pl.nightbosman.klisza.MediaGridTest,pl.nightbosman.klisza.GridPinchTest -TimeoutSeconds 300`. Pełny zestaw części obejmuje Androida i repo-guard według D-229.

Pomiar D-241 z katalogu android: `./gradlew -q --console=plain :benchmark:connectedBenchmarkReleaseAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=pl.nightbosman.klisza.benchmark.PhotosScrollBenchmark'`. Porównanie dwóch gotowych APK używa tej samej instrumentacji przez `am instrument`, z class równym PhotosScrollBenchmark i targetAppId równym pl.nightbosman.klisza.benchmark; plik JSON każdej serii zachowujemy przed instalacją następnego APK. Po przerwaniu USB nie zaliczamy niepełnej serii; ukończony raport jest odzyskiwany z katalogu additionalTestOutputDir.

Przy niedostępnym katalogu demona Kotlin lokalny build przyjmuje `-Pkotlin.compiler.execution.strategy=in-process`. Nie zmienia to plików projektu ani wydawanego wariantu. Raporty/logi lokalne są w ignorowanym local/c4-timeline/. Logi części 2/2 są w local/c4-fast-scroll/. Podglądy syntetyczne po obejrzeniu i pakiety testowe po regresji są usuwane w tej samej sesji.

## Odbiór właściciela po części 1/2

- [ ] Przy 4 kolumnach sprawdź „Dziś”, „Wczoraj”, nazwy dni i dopełniacz miesiąca; przy starszych latach także rok.
- [ ] Przy 8 i 12 kolumnach dni łączą się w miesiące, np. „Październik 2026”, z poprawnym mianownikiem; „Bez daty” pozostaje na końcu.
- [ ] Każda grupa zaczyna od lewej. Niepełny rząd poprzedniego dnia/miesiąca pozostaje niepełny.
- [ ] Szczypanie zachowuje to samo zdjęcie w pionie, a kolumna może się zmienić (D-235). Zmiana gęstości w Ustawieniach oraz powrót z Albumów/Ustawień zachowują miejsce.
- [ ] Oba motywy, tekst 200% i czytnik: pełne etykiety, nagłówki odczytywane jako nagłówki, bez ramek i tła; miniatury nadal wracają po szybkim przewijaniu.
- [ ] Po zmianie dnia, czasu lub strefy oraz po zgaszeniu ekranu/powrocie nagłówki odpowiadają aktualnej lokalnej dacie. Odbiór można połączyć ze zwykłą zmianą dnia; test nie wymaga przestawiania zegara telefonu.

## Odbiór właściciela po części 2/2

- [ ] Po rozpoczęciu przewijania złap uchwyt przy prawej krawędzi: dymek podaje miesiąc i rok, a dla końcowych elementów Bez daty; skraje odsłaniają pierwsze i ostatnie zdjęcia.
- [ ] Przy 12 kolumnach tor pokazuje lata, bez nachodzących etykiet; przy 4/8 kolumnach lat nie ma. Uchwyt znika po bezczynności i wraca przy przewijaniu.
- [ ] Oba motywy i tekst 200%: dymek mieści się na ekranie, etykiety są pełne, stany puste mają ikonę i czytelne zdanie. Przy wyłączonych animacjach indeksowanie nadal ma nieruchomy pasek.
- [ ] Czytnik ekranu odczytuje „Szybkie przewijanie” i bieżącą datę; regulacja wartości przewija wstęgę, a czas na obsługę respektuje ustawienia dostępności.
- [ ] Po cofnięciu dostępu do zdjęć lub filmów i powrocie do Kliszy nie widać zapisanych miniatur; „Nadaj dostęp” pozwala go przywrócić, także przez ustawienia po odmowie. Wystarczy rzeczywista zmiana uprawnień; test nie wymaga usuwania danych aplikacji.
- [ ] Podczas indeksowania pasek jest pod górnym paskiem, a nowe elementy pojawiają się bez czekania na koniec. Pusta galeria po zakończeniu pokazuje „Tu pojawią się twoje zdjęcia i filmy”.
