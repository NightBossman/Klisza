# Wydajność siatki — C7

## Zakres i kryteria

POCO X3 Pro, Android 13 / MIUI 14, wyłącznie minifikowany wariant release. Część 1/2 obejmuje izolowane 10 000 plików demo-media; część 2/2 sprawdzi rzeczywistą galerię tylko do odczytu oraz 120 Hz i zamknie kryteria D-034. Wersja podczas części 1/2: 0.4.0.

| Wymaganie | Dowód / granica |
|---|---|
| KL-WYDAJNOSC-1 | Start do ułożonej siatki: `timeToFullDisplayMs`, cel ≤400 ms. Przewijanie: mniej niż 1% klatek >8,3 ms. CPU jest tylko dolną granicą całkowitego czasu; osobno termin klatki i odświeżanie. Ostateczna ocena w części 2/2. |
| KL-WYDAJNOSC-2 | Macrobenchmark: zimny start, zwykłe i szybkie przewijanie 4/12, szczypanie. Przeglądarka w D7, album przy gotowym E1. Profile odtwarzają te same gesty. |
| KL-WYDAJNOSC-3 | JankStats w debug/benchmarkRelease/nonMinifiedRelease, bez zależności w zwykłym release. FrameWarningsTest: granica 8,3 ms, GPU, osobny termin, scalanie i końcowe opróżnienie. FrameDiagnosticsTest: celowo opóźniona rzeczywista klatka i zatrzymanie śledzenia. |
| KL-WYDAJNOSC-4 | Agent wykonuje instalacje, pomiary i sprzątanie przez ADB; moment i liczba ręcznych potwierdzeń instalacji są wcześniej uzgadniane (D-258). Wyniki z datą są poniżej i w STATUS.md. |
| KL-WYDAJNOSC-5 | Odczyty Room i dekodery zachowują wykonanie poza głównym wątkiem oraz regresje C3/B; klucze mediaId i rozmiary 270/135/90 px pozostają. Nowe ostrzeżenia nie zapisują Room i nie przechowują nazw plików. |

## Diagnostyka

`adb logcat -d -s KliszaJank:W` odczytuje ostrzeżenia z systemowego dziennika Androida. Okno co najmniej 1 s kończy kolejna klatka, także prawidłowa; pause opróżnia resztę. Pola: frames, overBudget (CPU i GPU razem >8,3 ms), missedDeadline, maxCpuNs, maxTotalNs. Zwykły release nie dołącza JankStats. Log nie zastępuje statystycznego raportu Macrobenchmark i nie zawiera danych galerii.

`ReportDrawnWhen` czeka na pierwszy ułożony viewport po otrzymaniu danych Room. Zimny start ma przygotowany wcześniej indeks i ukończone pierwsze uruchomienie. Nie obejmuje generowania plików ani przechodzenia uprawnień, nie wymaga ukończenia całego wzbogacania i wszystkich miniatur. TTID (pierwsza klatka aktywności) raportujemy osobno od TTFD (siatki).

## Sprawdzenie instrumentacji (2026-11-07)

95 testów JVM, lint bez błędów, granice modułów, repo-guard i Lucide przechodzą. Test FrameDiagnosticsTest na POCO potwierdził wykrycie rzeczywistej opóźnionej klatki i zatrzymanie śledzenia. GridJourneyTest wykonał dwukrotnie przewijanie i uchwyt 4/12 oraz szczypanie 8/12/8/4: 1 test, 91,31 s, bez błędów. To testy poprawności; debug nie służy do oceny wydajności.

D-254 zachowuje izolację instrumentacji po odrzuceniu argumentu pochodzącego z AGP i poprawia zaokrąglenie szerokości kafelka. D-255 zawęża wyszukiwanie chwilowo widocznego uchwytu i czeka na zniknięcie warstwy animacji gęstości. Samo wyświetlenie 12 kolumn nie oznaczało jeszcze przyjmowania gestów. Nie wydłużono widoczności uchwytu ani nie wyłączono asercji jego położenia. Przerwany przez USB przebieg i nieudane próby instrumentacji nie są wynikami wydajności.

Korekta D-256 z 2026-11-15 odczytuje świeże węzły dostępności z pominięciem poddrzewa kafelków. Dwukrotny GridJourneyTest przeszedł w 92,335 s. Wyszukiwanie przez UiObject2 potrafiło zająć 1,87 s, dłużej niż widoczność uchwytu; po korekcie odstęp od końca przewijania do chwytu wyniósł około 0,18–0,22 s przy 12 kolumnach.

## Wygenerowane profile (2026-11-16)

Profil gestów osiągnął stabilność po 6 przebiegach 2026-11-15, a profil startu po 9 przebiegach 2026-11-16. D-257 opisuje odzyskanie ukończonego artefaktu gestów po przerwaniu sesji; SHA-256 oryginału: `7d0ad7fb105be69f57f4a225e0152ec3d5f5d6623cb1466d8a27283165d349a2`. Scalenie wykonała wtyczka AndroidX, bez ręcznej edycji reguł. W `android/app/src/main/generated/baselineProfiles/` są `baseline-prof.txt` (22 437 reguł, 2 414 348 B) oraz `startup-prof.txt` (20 094 reguły, 2 121 379 B).

Pełne 171 testów instrumentacyjnych na POCO przeszło 2026-11-16 w 323,01 s. Podpisany release z profilem ma 3 078 203 B; apksigner potwierdza podpis v2. APK zawiera `baseline.prof` (8102 B) i `baseline.profm` (388 B), bez zasobów syntetycznych i klas biblioteki diagnostycznej. Profile tekstowe nie zawierają wykluczonych reguł źródła syntetycznego ani diagnostyki.

Lokalne raporty i logi: `local/c7-performance/`. Końcowa seria syntetyczna i zamknięcie części 1/2 są opisane poniżej.

## Przerwana seria (2026-11-16)

Finalny build debug/release/benchmarkRelease/nonMinifiedRelease i instrumentacji ukończył się poprawnie. Na POCO przy 60 Hz, ładowaniu, baterii 71%, temperaturze 29,2°C i stanie termicznym 0 ukończył się tylko pinchDensity: trzy powtórzenia, 364 klatki, P95 CPU 36,73 ms, CPU >8,3 ms w 85,16% klatek, przekroczony termin w 52,47%. To wynik wymagający dalszej pracy w części 2/2, nie zaliczenie celu płynności. APK benchmarkRelease: SHA-256 `17dd24ba8e353d9b4991ba8081af0105b037d4089f94ed7105aa722c84434027`, commit 1274d9e.

Przed następną metodą biblioteka usunęła pakiet .benchmark i rozpoczęła reinstalację, zakończoną INSTALL_FAILED_USER_RESTRICTED. Właściciel wyjaśnił, że każda instalacja wymaga szybkiego ręcznego potwierdzenia. Pozostałe sześć metod nie dostarczyło pomiarów; nie klasyfikujemy tego jako awarii ani błędnej konfiguracji MIUI. JSON ukończonego testu i podsumowanie zachowano w `local/c7-performance/interrupted-benchmarkData.json` i `interrupted-summary.jsonl`. Instrumentacja pozostała zainstalowana; do wznowienia konieczna była jedna uzgodniona instalacja celu.

## Procedura pomiarów bez reinstalacji (D-258)

Każdy przyszły monit instalacji, również aktualizacja zwykłego release po pomiarach, wymaga uzgodnienia momentu z właścicielem. Skrypt `tools/run-grid-benchmarks.ps1` nie instaluje APK i nie uruchamia Gradle. W razie braku pakietu, różnicy SHA-256 lub błędu kończy się bez ponowień. Do wznowienia wystarczyła instalacja gotowego app-benchmarkRelease.apk; instrumentacja była już na telefonie. Profile były gotowe i nie wymagały ponownego generowania.

Po uzgodnionej instalacji agent wykonuje z katalogu głównego:

```powershell
./tools/run-grid-benchmarks.ps1 -PreflightOnly
./tools/run-grid-benchmarks.ps1 -Compilation Profile
./tools/run-grid-benchmarks.ps1 -Compilation Verify
```

Preflight tylko odczytuje stan i sprawdza oba APK. Faza Profile wymaga udanego zapisu dostarczonego profilu oraz kompilacji speed-profile, po czym mierzy start i pięć gestów. Verify po tej fazie blokuje automatyczną instalację profilu, wymusza filtr verify i mierzy start bez AOT. Argument androidx.benchmark.compilation.enabled=false zapobiega resetowi biblioteki; skrypt sprawdza filtr ART przed i po każdej metodzie. Nie używa słabszych asercji gestów ani nie pomija sprawdzenia gotowości siatki. Każda metoda musi dać jeden raport z trzema powtórzeniami. Lokalne logi/JSON i stan serii trafiają do `local/grid-benchmarks/`; własne ślady telefonu są pod osobnym katalogiem `Android/media/pl.nightbosman.klisza.benchmark.tests/grid-…` i wymagają sprzątnięcia po analizie.

Stan kompilacji jest przygotowany ręcznie. Nazwy None/Partial pozostające w testach nie oznaczają resetu do świeżej instalacji. Zachowane cache i profile ART ograniczają interpretację różnicy czasów startu; raporty muszą podawać speed-profile/verify i kolejność, bez nazywania jej czystym efektem Baseline Profiles. Ponowne szczypanie w tej serii służy porównaniu gestów przy wspólnej procedurze; wcześniejszy wynik zachowujemy osobno.

Sprawdzenie na komputerze: dziewięć przypadków z atrapą ADB — odczyt bez zmian, brak pakietu, błędny hash, błąd profilu, niezgodny filtr ART, błąd testu, niezgodny raport oraz obie udane fazy. Potwierdzono brak instalacji i ponowień oraz zatrzymanie kolejnych metod po błędzie. Domyślny test-android-device.ps1 również zatrzymał się na atrapie brakującego pakietu bez instalacji. Odczyt rzeczywistego telefonu potwierdził brak celu i zatrzymał preflight. Po uzgodnionej instalacji preflight potwierdził zgodność obu APK; następnie wykonano poniższą serię na POCO.

## Końcowa seria syntetyczna (2026-11-16)

Siedem scenariuszy po trzy powtórzenia przeszło bez reinstalacji, bez ponowień i z kontrolą stanu ART przed/po każdej metodzie. Jedna uzgodniona instalacja celu przed pomiarami wystarczyła. Build APK pochodzi z 1274d9e, skrypt z 9ae115b; SHA-256 APK jest taki sam jak w przerwanej serii. POCO, 10 000 elementów demo-media, 60 Hz, ładowanie. Przed fazą Profile: bateria 93%, 25,7°C; przed Verify: 92%, 29,5°C; końcowy stan termiczny 0. Nie zmieniano odświeżania ani ustawień systemu. Profile wykonano najpierw: start, przewijanie 4/12, uchwyt 4/12 i szczypanie; potem Verify. To osobna seria według D-258.

| Scenariusz speed-profile | Klatki | P95 CPU [ms] | CPU >8,3 ms | Przekroczony termin |
|---|---:|---:|---:|---:|
| Przewijanie · 4 kolumny | 866 | 23,18 | 77,37% | 27,60% |
| Przewijanie · 12 kolumn | 798 | 32,16 | 100,00% | 92,98% |
| Uchwyt · 4 kolumny | 985 | 34,32 | 95,03% | 93,50% |
| Uchwyt · 12 kolumn | 255 | 131,49 | 98,82% | 89,80% |
| Szczypanie 4/8/12/8/4 | 333 | 45,60 | 91,89% | 70,27% |

| Zimny start | Mediana TTID [ms] | Mediana TTFD [ms] | Trzy próbki TTFD [ms], w kolejności |
|---|---:|---:|---|
| Ręczne speed-profile | 299,62 | 627,97 | 660,47 / 603,67 / 627,97 |
| Ręczne verify, po fazie Profile | 291,20 | 659,50 | 665,75 / 641,16 / 659,50 |

Cel gotowej siatki ≤400 ms i mniej niż 1% klatek >8,3 ms nie jest spełniony w tej serii. Sam CPU przekracza limit; nie dowodzi czasu GPU. Wyników nie porównujemy bezpośrednio z C4 (Full, inna wersja) ani nie przypisujemy różnicy startu wyłącznie profilowi. Część 2/2 musi ustalić koszt ścieżki siatki, uchwytu 12 kolumn i diagnostyki, zmierzyć 120 Hz i rzeczywistą galerię oraz zamknąć D-034 poprawkami lub jawnym odstępstwem ze zmierzoną wartością. Część 1/2 nie zamyka tej bramki.

Surowe JSON i logi są w `local/grid-benchmarks/20261116-164410-721/` i `20261116-164859-632/`, zbiorczy mały raport w `local/c7-performance/manual-final-summary.json`. Nie mieszają się z wynikiem przerwanej serii. W części 2/2 należy użyć tego samego sposobu przygotowania kompilacji do porównań przed/po albo jawnie rozdzielić serie.

## Zamknięcie części 1/2

Przeszły pełne 95 testów JVM, 171 testów telefonu, lint/granice modułów, wszystkie warianty buildów, repo-guard i Lucide; późniejsza korekta skryptów nie zmieniała kodu ani APK aplikacji. Po pomiarach, w drugim uzgodnionym momencie, zainstalowano zwykły release 3 078 203 B. Hash zainstalowanego APK zgadza się z buildem, uruchomienie zakończyło się poprawnie. Po uwadze właściciela wykonano dokładnie dwie uzgodnione instalacje (cel pomiarów, potem zwykła Klisza), bez ponowień.

Usunięto cztery pakiety debug/test/benchmark, ich prywatne dane syntetyczne, 110 503 KiB śladów pomiarów i pięć pustych katalogów testowych. Debug miał 99 586 KiB plików i 15 769 KiB cache. MediaStore: zero wpisów należących do pakietów testowych; pozostał tylko zwykły release. Lokalne katalogi zawierają wyłącznie małe raporty, logi i skrypty; próbne raporty z atrapy usunięto. `target/`: 4 605 671 380 B, poniżej 5 GB. Wersja pozostaje 0.4.0; kategoria C i C7 są otwarte na część 2/2.

## Rzeczywista galeria przed poprawkami (2026-11-19)

Zwykły release 0.4.0 z części 1/2 wyświetlił „Nie można odczytać indeksu”. Android zgłosił błąd odczytu kolumny 0 w wierszu 1238, na granicy okna kursora. Ponowienie odczytu odsłoniło siatkę. D-259 obejmuje każdą emisję projekcji Zdjęć pojedynczą transakcją Room. Regresja sprawdza odczyt w kolejności dat i następną emisję zmienionej widoczności w indeksie z 10 000 demonstracyjnych rekordów.

W każdej serii wykonano trzy zimne starty, a przy każdej gęstości trzy przewinięcia ruchem palca po 560 ms. Gotowość siatki pochodzi z Fully drawn, a czasy klatek z `dumpsys gfxinfo … framestats`. Dla zwykłych klatek z dostępnym czasem zakończenia GPU liczymy `max(FrameCompleted, GpuCompleted) − IntendedVsync`. Termin pochodzi z pola `FrameDeadline`, więc jego przekroczenie to osobna miara. Gesty sprawdzono przez zmianę pierwszego widocznego kafelka, a uruchomienia przez widoczność siatki. Do `local/c7-close/` trafiły wyłącznie statystyki, bez kopii zdjęć, zrzutów ekranu i nazw plików.

| Odświeżanie | Kolumny | Klatki | P95 klatki [ms] | Klatki >8,3 ms | Po terminie |
|---|---:|---:|---:|---:|---:|
| 60 Hz | 4 | 140 | 12,64 | 40,00% | 1,43% |
| 60 Hz | 12 | 129 | 53,85 | 100,00% | 19,38% |
| 120 Hz | 4 | 311 | 11,95 | 40,84% | 0,96% |
| 120 Hz | 12 | 307 | 33,03 | 100,00% | 11,40% |

Mediany gotowej siatki to 1221 ms przy 60 Hz (1212 / 1221 / 1239 ms) i 1031 ms przy 120 Hz (1031 / 1008 / 1043 ms). Mediany pierwszej klatki aktywności to odpowiednio 154 i 170 ms. W trybie 120 Hz SurfaceFlinger raportował okres 8,33 ms, a większość kolejnych sygnałów vsync w próbkach była odległa o 8,3–8,4 ms. Zwykły release w tym pomiarze nie zawiera JankStats. Celem serii jest porównanie tego samego urządzenia i procedury z poprawionym wydaniem. Zmiana odświeżania, zawartości pamięci podręcznej i stanu indeksu wyklucza traktowanie różnicy między częstotliwościami jako czystego efektu odświeżania.

## Rzeczywista galeria po aktualizacji (2026-11-19)

Zainstalowano podpisany release z kodem D-259/D-260 (3 094 587 B, SHA-256 `1bc2d8cf71a4df1e14198cbb4ce3f9e281bd3a53574877a7b9ed2aa31a6f6316`). Hash pakietu na telefonie zgadzał się z buildem. Wszystkie sześć zimnych uruchomień ujawniło siatkę. W pierwszych seriach po aktualizacji nowy APK miał filtr ART `verify` z powodem `install`. Filtr zastanego wydania sprzed aktualizacji nie został ustalony, a cache i stan wzbogacania mogły się różnić. Zmiany P95 poniżej opisują surowe serie, bez przypisania różnicy kafelkom.

| Odświeżanie | Kolumny | Klatki | P95 klatki [ms] | Klatki >8,3 ms | Po terminie |
|---|---:|---:|---:|---:|---:|
| 60 Hz | 4 | 137 | 24,69 | 80,29% | 4,38% |
| 60 Hz | 12 | 129 | 65,34 | 100,00% | 13,18% |
| 120 Hz | 4 | 272 | 25,34 | 60,29% | 7,35% |
| 120 Hz | 12 | 233 | 44,49 | 100,00% | 18,88% |

Mediany czasu do siatki to 959 ms przy 60 Hz (959 / 957 / 959 ms) i 1014 ms przy 120 Hz (1014 / 1046 / 978 ms). 120 Hz potwierdzają SurfaceFlinger i rzeczywiste odstępy sygnałów vsync. Przywrócono 60 Hz i cztery kolumny, jak na początku sesji.

Osobno w tym samym APK wgrano do ART dostarczony profil przez ProfileInstaller i potwierdzono `speed-profile`. Nie reinstalowano aplikacji i nie czyszczono jej danych. Znów użyto trzech startów i trzech przewinięć każdej gęstości.

| Odświeżanie | Kolumny | Klatki | P95 klatki [ms] | Klatki >8,3 ms | Po terminie |
|---|---:|---:|---:|---:|---:|
| 60 Hz | 4 | 139 | 16,03 | 41,73% | 2,88% |
| 60 Hz | 12 | 136 | 38,39 | 100,00% | 8,09% |
| 120 Hz | 4 | 285 | 12,61 | 42,46% | 1,75% |
| 120 Hz | 12 | 269 | 28,40 | 100,00% | 10,41% |

Mediany TTFD wyniosły 942 ms (908 / 950 / 942 ms) przy 60 Hz oraz 897 ms (847 / 1058 / 897 ms) przy 120 Hz. Po aktywacji profilu P95 przy 12 kolumnach było niższe niż w serii przed zmianami, a przy 4 kolumnach pozostawało wyższe. Zastany filtr ART i stan danych sprzed aktualizacji ograniczają porównanie. Po serii wrócono do 60 Hz i 4 kolumn.

## Ponowna seria syntetyczna (2026-11-19)

Wariant benchmarkRelease z D-259/D-260, SHA-256 `baa3ccca922ec790e2e8b3776e5ff944e225b730d82cc10a462e1199c84e548c`. Na POCO przy 60 Hz i aktywnym ładowaniu użyto procedury D-258 oraz trzech powtórzeń każdej ukończonej metody. Pierwsze próby wykonano od około 34°C i przy stanie termicznym 0. Temperatura, stan indeksu i kolejność różnią się od pomiaru bazowego. Pomiary porównujemy jako osobne serie z tym samym sposobem przygotowania kompilacji.

| Scenariusz speed-profile | Klatki | P95 CPU przed → po [ms] | CPU >8,3 ms po | Po terminie po |
|---|---:|---:|---:|---:|
| Przewijanie · 4 kolumny | 847 | 23,18 → 9,68 | 10,98% | 2,48% |
| Przewijanie · 12 kolumn | 838 | 32,16 → 26,22 | 100,00% | 41,65% |
| Uchwyt · 12 kolumn | 361 | 131,49 → 85,80 | 97,51% | 88,92% |
| Szczypanie 4/8/12/8/4 | 307 | 45,60 → 46,69 | 75,57% | 45,60% |

Mediana TTFD speed-profile to 626,24 ms (626,24 / 627,46 / 571,64 ms), a późniejsza mediana verify to 671,35 ms (671,35 / 665,73 / 686,57 ms). Zimny start nadal przekracza 400 ms. Dla zwykłego przewijania sam CPU przekracza budżet 8,3 ms w ponad 1% klatek przy obu gęstościach. Uchwyt przy 4 kolumnach w obu seriach przerwało wyszukiwanie uchwytu po ruchu w dół. Dwie ukończone iteracje z pierwszej serii dostarczyły ślady diagnostyczne. Nie ma porównywalnego raportu z trzema próbami dla 4 kolumn. Testy instrumentacyjne uchwytu i obu kierunków przeszły w pełnym zestawie aplikacji.

### Koszt wątków ze śladów Perfetto

Z drugiej iteracji każdego wskazanego scenariusza policzono czas przydziału CPU do wątków procesu w granicach `measureBlock` (`sched`, wynik w ms). Wątki sumują się na różnych rdzeniach. To próbki pojedynczych iteracji oraz udział pracy całego wątku, więc nie mierzą narzutu JankStats w eksperymencie z jego wyłączeniem. `FrameMetricsAgg` obsługuje metryki klatek; wątki `arch_disk_io` przenoszą pracę indeksu i wykonawców biblioteki.

| Scenariusz | Okno [ms] | UI [ms] | RenderThread [ms] | arch_disk_io [ms] | Wzbogacanie [ms] | FrameMetricsAgg [ms] |
|---|---:|---:|---:|---:|---:|---:|
| Przewijanie · 4 kolumny | 4870 | 989 | 1218 | 2449 | 638 | 24,53 |
| Przewijanie · 12 kolumn | 4908 | 1887 | 2316 | 2613 | 504 | 26,34 |
| Uchwyt · 12 kolumn | 7826 | 7279 | 1632 | 2802 | 143 | 18,03 |
| Zimny start speed-profile | 660 | 213 | 153 | 277 | 0 | 1,27 |

Przy uchwycie 12 kolumn wątek UI użył czasu odpowiadającego 93% jednego rdzenia, równolegle z pracą indeksu i renderowania. W badanych scenariuszach udział wątku FrameMetrics odpowiadał 0,19–0,54% jednego rdzenia. Nie przypisujemy na tej podstawie całego czasu UI wyłącznie siatce ani nie szacujemy opóźnienia P95 po wyłączeniu diagnostyki. Źródłowe raporty JSON, zapytanie i agregaty pozostają w `local/`. [Perfetto Trace Processor](https://perfetto.dev/docs/analysis/trace-processor).

## Zamknięcie kategorii C

Przeszło 95 testów JVM, 172 testy aplikacji na POCO i 374 testy Rust. Przeszły lint, granice modułów oraz buildy aplikacji Android i Ciemni. Zwykły APK 0.5.0 ma podpis v2, profil bazowy i 3 094 583 B. Pomiary telefonu dotyczą kodu tego wydania z metadanymi 0.4.0. Aby ograniczyć monity MIUI, na telefonie pozostał sprawdzony APK z tym kodem. Zsynchronizowana wersja Kliszy i Ciemni do pobrania ma numer 0.5.0.

Usunięto cztery pakiety testowe oraz ich ślady. MediaStore po zakończeniu sprzątania zwrócił zero rekordów należących do pakietów lub znanych folderów testowych. Usunięto 40 643 981 B lokalnych plików profilowania, pozostawiając podsumowania, zapytanie i raporty. Zmierzony `target/` przekroczył 5 GB. Odstępstwo D-262 obejmuje zimny start i budżet klatek, a osobna pozycja długu obejmuje powtarzalność pomiaru uchwytu 4 kolumn.

## Odczyt siatek stronami (D-372, 2026-12-04)

Procedura D-258 bez reinstalacji, z ręcznym speed-profile, po trzy powtórzenia każdej metody. Telefon przy 60 Hz, stan termiczny 0, bateria 35,2–35,7°C podczas ładowania. Najpierw seria HEAD 221b95b, potem baza 50a6930 zainstalowana jako aktualizacja tego samego pakietu `.benchmark`. Skrypt uruchomiono z kopii roboczej z poprawką dla Windows PowerShell 5.1 (PULAPKI).

| Metryka | Baza 50a6930 | HEAD 221b95b |
|---|---:|---:|
| Zimny start: gotowa siatka [ms] | 788,84 / 760,91 / 747,17 | 711,06 / 724,21 / 752,09 |
| Zimny start: pierwsze wyświetlenie [ms] | 320,87 / 303,35 / 307,31 | 335,56 / 332,61 / 330,94 |
| Przewijanie 4 kolumny: P95 CPU / CPU >8,3 ms / po terminie | 14,59 ms / 79,07% / 16,29% | 14,88 ms / 78,73% / 15,26% |
| Uchwyt 4 kolumny: P95 CPU / CPU >8,3 ms / po terminie | 37,96 ms / 98,37% / 95,21% | 33,61 ms / 98,29% / 95,15% |
| Przewijanie albumu: P95 CPU / CPU >8,3 ms / po terminie | 10,27 ms / 26,31% / 0,68% | 9,90 ms / 17,18% / 0,80% |

Wersje nie różnią się w sposób wskazujący regresję. Obie mają znacznie gorsze wartości bezwzględne niż serie z C4 i C7, więc ta różnica wynika ze stanu telefonu lub danych, a nie z D-372. Przyczyny nie badano. Raporty JSON zostały poza repozytorium, a APK usunięto.

Atrace na galerii właściciela przy trwającym wzbogacaniu pokazał, że odczyt albumu z 3168 elementami zaczyna się 116–118 ms po dotknięciu zamiast 0,7–1,7 s. Pierwsza klatka po odczycie pojawia się po 351–403 ms. Odświeżenie Wstęgi stronami trwało 0,57–0,86 s poza głównym połączeniem, a wcześniej około 1,6 s w transakcji.
