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

Korekta D-256 z 2026-11-15 odczytuje świeże węzły dostępności z pominięciem poddrzewa kafelków. Dwukrotny GridJourneyTest przeszedł w 92,335 s. Wyszukiwanie przez UiObject2 potrafiło zająć 1,87 s, dłużej niż widoczność uchwytu; po korekcie odstęp od końca przewijania do chwytu wyniósł około 0,18–0,22 s przy 12 kolumnach.

## Wygenerowane profile (2026-11-16)

Profil gestów osiągnął stabilność po 6 przebiegach 2026-11-15, a profil startu po 9 przebiegach 2026-11-16. D-257 opisuje odzyskanie ukończonego artefaktu gestów po przerwaniu sesji; SHA-256 oryginału: `7d0ad7fb105be69f57f4a225e0152ec3d5f5d6623cb1466d8a27283165d349a2`. Scalenie wykonała wtyczka AndroidX, bez ręcznej edycji reguł. W `android/app/src/main/generated/baselineProfiles/` są `baseline-prof.txt` (22 437 reguł, 2 414 348 B) oraz `startup-prof.txt` (20 094 reguły, 2 121 379 B).

Pełne 171 testów instrumentacyjnych na POCO przeszło 2026-11-16 w 323,01 s. Podpisany release z profilem ma 3 078 203 B; apksigner potwierdza podpis v2. APK zawiera `baseline.prof` (8102 B) i `baseline.profm` (388 B), bez zasobów syntetycznych i klas biblioteki diagnostycznej. Profile tekstowe nie zawierają wykluczonych reguł źródła syntetycznego ani diagnostyki.

Lokalne raporty i logi: `local/c7-performance/`. Końcowa seria syntetyczna pozostaje do wykonania; część 1/2 nie jest jeszcze zamknięta.
