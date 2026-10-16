# Metadane zawartości i źródła — B6, część 2/3

## Zakres

FormatDetector rozpoznaje rodziny z PROTOCOL 8 z bajtów, niezależnie od nazwy i deklarowanego MIME. MediaContentReader odczytuje wymiary i orientację, przygotowując podgląd ThumbHash dla obrazu lub klatki filmu. SourceAppRepository utrwala nazwę i ikonę źródła, a MediaEnrichmentStore zapisuje wynik tylko dla tej samej wersji elementu. Nie zmieniają się schemat 3, daty ani własne metadane.

Automatyczne uruchamianie odczytu plików, kolejka widoczne → najnowsze → pozostałe, daty z EXIF, WorkManager i nadrabianie przy otwarciu należą do części 3/3. Prezentacja ThumbHash w siatce powstanie w C3, a formatu i źródła w Szczegółach w D3. Część 2/3 udostępnia i testuje mechanizmy pojedynczego elementu; nie uznaje całego KL-INDEKS-5/6 za ukończone.

## Pokrycie

| Wymaganie | Dowód automatyczny i granica |
|---|---|
| KL-DANE-3, D-027 | FormatDetectorTest sprawdza surowe i wyświetlane wymiary, niezmienność pola po obrocie, Long bez przepełnienia Int oraz uzupełnianie niepełnej pary. MediaContentReaderTest czyta prawdziwe JPEG/WebP/MP4/WebM, wszystkie 8 orientacji EXIF i macierz obrotu 90° filmu. MediaEnrichmentTest sprawdza zapis brakujących wymiarów i zachowanie znanej pary. |
| KL-DANE-4, D-028 | FormatDetectorTest obejmuje wszystkie rodziny PROTOCOL 8, marki główne i zgodne, ftyp 32/64-bitowe i do końca, pierwszeństwo AVIF nad mif1, ucięcia, marki poza boxem, pojedynczy DocType EBML, fałszywy DocType w innym elemencie i krótkie odczyty. Test telefonu rozpoznaje WebP zapisany jako .jpg. Widoczna rozbieżność w Szczegółach pozostaje w D3. |
| KL-DANE-5, D-030 | SourceAppPolicy rozpoznaje pakiet z prawdziwej nazwy Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg; nie zastępuje nieudanego wzorca właścicielem aplikacji wykonującej zrzut. Pozostałe pliki korzystają z OWNER_PACKAGE_NAME. Test synchronizacji sprawdza zapis źródła i cache przed publikacją porcji. Data i milisekundy są dodatkowo objęte TESTY-DAT.md. |
| D-023, D-030, KL-INDEKS-1 | AndroidSourceApps ma rzeczywisty test nazwy Kliszy, ikony PNG 64×64, innego zainstalowanego pakietu, braku pakietu i etykiet specjalnych/awaryjnych. SourceAppRepository ma test równoczesnych pobrań, odświeżenia wpisu awaryjnego i ponownego otwarcia bazy po zastąpieniu menedżera pakietów odpowiedzią „niezainstalowana”. Nazwa, ikona i czas dawnego wpisu pozostają. Żadna aplikacja właściciela nie jest odinstalowywana. |
| KL-INDEKS-5: ThumbHash, D-033 | ThumbHashCodecTest porównuje kodowanie bajtowo z oryginalną referencją Java autora, dekoduje 4 niezależne wektory JavaScript, kontroluje piksele, proporcje, kolory, alfę, rozmiar i uszkodzone wejścia. Testy telefonu dekodują hash obrazu i klatki filmu, kontrolują obrót oraz powtarzalność odczytu. Renderowanie zastępnika w siatce pozostaje w C3. |
| KL-INDEKS-5: trwałość częściowego wyniku | MediaEnrichmentTest wykonuje pełną ścieżkę plik → czytnik → Room. Synchronizacja tej samej generacji zachowuje podgląd, wymiary i obrót; zmiana generacji unieważnia wynik, zachowując mediaId. Spóźniony zapis po zmianie generacji, czasu, ścieżki albo przejściu do brakujących/Prywatnych/Kosza zostaje odrzucony. Daty, ulubione i znane wymiary pozostają. enrichmentVersion = 0 oczekuje na pełny przebieg części 3/3. |

## Rozstrzygnięcia i ograniczenia

- D-217: wspólna sygnatura daje wspólną rodzinę HEIF albo TIFF; nie zgadujemy HEIC/DNG z rozszerzenia. Nierozpoznane bajty dają brak formatu. Nieobsługiwany dekoder może pozostawić rozpoznany format bez wymiarów lub podglądu.
- D-218: ExifInterface 1.4.2 i referencja ThumbHash a652ce6ed691242f459f468f0a8756cda3b90a82 mają przypięte wersje i licencje. Obraz jest próbkowany przed skalowaniem do 100 px; Bounds nie dekoduje pełnego obrazu, a film używa getScaledFrameAtTime. Kod Java i JavaScript autora różni się precyzją float/double, dlatego zgodność kodowania bajtowego odnosi się do referencji Java, a współpraca z JavaScript do dekodowania wektorów i pikseli.
- D-219: pamięć źródeł przeżywa odinstalowanie i nie jest kasowana podczas synchronizacji. Nieznany pakiet bez dawnego wpisu dostaje własny identyfikator jako etykietę i brak ikony. Odświeżenie jest jawne; brak pakietu zachowuje dawny wpis. QUERY_ALL_PACKAGES realizuje D-023.

## Uruchomienie

Najpierw `android/gradlew -q --console=plain :core:model:test :core:data:testDebugUnitTest`, potem buildy debug i debugAndroidTest. Filtr `tools/test-android-device.ps1 -TestClass 'pl.nightbosman.klisza.MediaContentReaderTest,pl.nightbosman.klisza.MediaEnrichmentTest'` uruchamia 11 nowych testów telefonu. Pełna regresja obejmuje wszystkie testy JVM i telefonu, debug/release/oba benchmark, lint, granice modułów, Rust release/testy, guard i generatory.

Testy używają wyłącznie SyntheticMediaSource oraz wzorców tools/demo-media. JPEG/WebP są przekształceniami syntetycznego PNG, a obrót filmu zmienia macierz tkhd demonstracyjnego MP4. Małe pliki testowe i testowa baza są usuwane w @After; katalog 10 000 syntetycznych elementów jest sprzątany po pełnej regresji. Nie ma pomiaru płynności ani benchmarku siatki w tej części.

Testy repo-guard wymagają katalogu tymczasowego poza repozytorium i poza nadrzędnym workspace Cargo. W przeciwnym razie test „poza repozytorium” znajduje nadrzędny Git, a syntetyczny projekt hooka dziedziczy nadrzędny workspace. Katalog jest własny i usuwany po testach, zgodnie z ograniczeniem odnotowanym już w D-216.

## Wynik (2026-10-16)

Przeszły 44 testy JVM (9 nowych) i 62 instrumentacyjne na POCO (11 nowych). Rust: 351 testów pozostałych zestawów oraz 23 testy repo-guard; po poprawieniu lokalizacji katalogu tymczasowego wszystkie 374 wymagane testy są zaliczone, bez zmian kodu testów. Zaliczone są debug/release/oba benchmark, lint (0 błędów), granice modułów, release Ciemni, fmt/clippy, guard, oba generatory, osadzone 67 ramek ikon i 9 kontroli PE. Weryfikacja podpisu APK i obecności licencji ThumbHash oraz Baseline Profile przeszła.

APK release ma 2383914 B, EXE 2805760 B, target 4639149858 B (<5 GB). Usunięto 99578 KiB syntetycznych plików debug, puste foldery demonstracyjne, lokalne kopie kodu referencyjnego i wszystkie własne katalogi tymczasowe Rust; kontrola MediaStore wykazała 0 testowych wpisów. Pod local/b6-metadata/ zostały małe logi i result.json, bez kopii mediów/EXE ani dodatkowego worktree. Ta część nie dodaje ręcznego odbioru przed ekranami C3/D3; opcjonalna prawdziwa nazwa Screenrecorder i wcześniejszy odbiór B3–B5 pozostają w STATUS.md.
