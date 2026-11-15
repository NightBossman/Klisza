# Wydajność siatki — C7

## Zakres i kryteria

POCO X3 Pro, Android 13 / MIUI 14, wyłącznie minifikowany wariant release. Część 1/2 obejmuje izolowane 10 000 plików demo-media; część 2/2 sprawdzi rzeczywistą galerię tylko do odczytu oraz 120 Hz i zamknie kryteria D-034. Wersja podczas części 1/2: 0.4.0.

| Wymaganie | Dowód / granica |
|---|---|
| KL-WYDAJNOSC-1 | Start do ułożonej siatki: `timeToFullDisplayMs`, cel ≤400 ms. Przewijanie: mniej niż 1% klatek >8,3 ms. CPU jest tylko dolną granicą całkowitego czasu; osobno termin klatki i odświeżanie. Ostateczna ocena w części 2/2. |
| KL-WYDAJNOSC-2 | Macrobenchmark: zimny start, zwykłe i szybkie przewijanie 4/12, szczypanie. Przeglądarka w D7, album przy gotowym E1. Profile odtwarzają te same gesty. |
| KL-WYDAJNOSC-3 | JankStats w debug/benchmarkRelease/nonMinifiedRelease, bez zależności w zwykłym release. FrameWarningsTest: granica 8,3 ms, GPU, osobny termin, scalanie i końcowe opróżnienie. FrameDiagnosticsTest: celowo opóźniona rzeczywista klatka i zatrzymanie śledzenia. |
| KL-WYDAJNOSC-4 | Agent wykonuje instalacje, pomiary i sprzątanie przez ADB. Wyniki z datą są poniżej i w STATUS.md. |
| KL-WYDAJNOSC-5 | Odczyty Room i dekodery zachowują wykonanie poza głównym wątkiem oraz regresje C3/B; klucze mediaId i rozmiary 270/135/90 px pozostają. Nowe ostrzeżenia nie zapisują Room i nie przechowują nazw plików. |

## Diagnostyka

`adb logcat -d -s KliszaJank:W` odczytuje ostrzeżenia z systemowego dziennika Androida. Okno co najmniej 1 s kończy kolejna klatka, także prawidłowa; pause opróżnia resztę. Pola: frames, overBudget (CPU i GPU razem >8,3 ms), missedDeadline, maxCpuNs, maxTotalNs. Zwykły release nie dołącza JankStats. Log nie zastępuje statystycznego raportu Macrobenchmark i nie zawiera danych galerii.

`ReportDrawnWhen` czeka na pierwszy ułożony viewport po otrzymaniu danych Room. Zimny start ma przygotowany wcześniej indeks i ukończone pierwsze uruchomienie. Nie obejmuje generowania plików ani przechodzenia uprawnień, nie wymaga ukończenia całego wzbogacania i wszystkich miniatur. TTID (pierwsza klatka aktywności) raportujemy osobno od TTFD (siatki).

## Sprawdzenie instrumentacji (2026-11-07)

95 testów JVM, lint bez błędów, granice modułów, repo-guard i Lucide przechodzą. Test FrameDiagnosticsTest na POCO potwierdził wykrycie rzeczywistej opóźnionej klatki i zatrzymanie śledzenia. GridJourneyTest wykonał dwukrotnie przewijanie i uchwyt 4/12 oraz szczypanie 8/12/8/4: 1 test, 91,31 s, bez błędów. To testy poprawności; debug nie służy do oceny wydajności.

D-254 zachowuje izolację instrumentacji po odrzuceniu argumentu pochodzącego z AGP i poprawia zaokrąglenie szerokości kafelka. D-255 zawęża wyszukiwanie chwilowo widocznego uchwytu i czeka na zniknięcie warstwy animacji gęstości. Samo wyświetlenie 12 kolumn nie oznaczało jeszcze przyjmowania gestów. Nie wydłużono widoczności uchwytu ani nie wyłączono asercji jego położenia. Przerwany przez USB przebieg i nieudane próby instrumentacji nie są wynikami wydajności.

Lokalne raporty i logi: `local/c7-performance/`. Profile są generowane przez wtyczkę, bez ręcznej edycji. Końcowa seria syntetyczna i pełne testy telefonu pozostają do wykonania; część 1/2 nie jest jeszcze zamknięta.
