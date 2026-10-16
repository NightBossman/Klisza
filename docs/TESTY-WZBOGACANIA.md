# Kolejka wzbogacania — B6, część 3/3

## Zakres i trwałość

MediaContentReader pobiera oryginalną datę EXIF z przesunięciem i ułamkiem sekundy. MediaEnrichmentStore stosuje DatePolicy oraz zapisuje pełny wynik ze znacznikiem enrichmentVersion = 1 w jednej transakcji, po ponownej kontroli tożsamości i wersji pliku. Błąd I/O, brak odpowiedzi dostawcy i anulowanie pozostawiają element do ponowienia. Nieobsługiwany dekoder może pozostawić format bez podglądu; brak EXIF jest poprawnym wynikiem. Schemat Room nadal ma wersję 3.

Kolejka wybiera widoczne ID, następnie najnowsze daty, potem pozostałe. Dane pobiera porcjami po 64 z kursorem. Widoczność jest sprawdzana przed każdym plikiem, więc przewinięcie wyprzedza następną pozycję bez przerywania rozpoczętego I/O. Wybór folderów przekazuje faktycznie rozłożone okładki; siatka C3 użyje tego samego wejścia. Błąd pojedynczego pliku nie zatrzymuje starszych pozycji i ma najwyżej jedną próbę na przebieg. Po przerwaniu nowy przebieg korzysta z Room, bez ponownego czytania ukończonych plików. Zmiana generacji MediaStore zeruje wersję wzbogacenia.

## Pokrycie automatyczne

| Wymaganie | Dowód |
|---|---|
| KL-DANE-1, KL-DANE-2, KL-DANE-5, KL-TEST-1 | Istniejące DatePolicyTest, FileNameParserTest i ExifDateParserTest obejmują podejrzane daty, prawdziwą nazwę zrzutu, datę bez godziny i zmianę czasu; docs/TESTY-DAT.md. Nowe testy telefonu czytają DateTimeOriginal/OffsetTimeOriginal/SubSecTimeOriginal z fizycznego JPEG, odrzucają nieprawidłowy dzień i zachowują resztę metadanych. MediaEnrichmentTest sprawdza atomowy zapis EXIF, pierwszeństwo daty, odrzucenie podejrzanej wartości na rzecz daty WhatsAppa bez godziny oraz unieważnienie po nowej generacji. |
| KL-DANE-3, KL-DANE-4, KL-DANE-5, podstawowe metadane KL-INDEKS-5 | Regresja czytnika, formatu, ThumbHash i trwałej pamięci źródeł z części 2/3; docs/TESTY-METADANYCH.md. Spóźniony zapis nie może nadpisać zmienionego, przeniesionego, brakującego, prywatnego ani przeniesionego do Kosza elementu. |
| KL-INDEKS-5: priorytety | MediaEnrichmentQueueTest obejmuje 140 pozycji i granice porcji, widoczne ID przed najnowszymi, przejęcie priorytetu w trakcie przebiegu, błędny najnowszy plik bez blokowania 69 starszych oraz wykluczenie brakujących/Prywatnych/Kosza/odłączonych ID/ukończonych. OnboardingScreenTest weryfikuje rzeczywiste widoczne okładki po przewinięciu i wyczyszczenie ID przy zamknięciu ekranu. |
| KL-INDEKS-6, D-022: wznowienie | MediaEnrichmentQueueTest anuluje odczyt między zatwierdzonymi elementami i uruchamia nową kolejkę, sprawdza jeden czytnik przy równoległym pierwszym planie/tle oraz sygnał otwarcia i synchronizację podczas aktywnego przebiegu. EnrichmentWorkTest tworzy workera przez tę samą fabrykę co aplikacja, sprawdza ponowienie I/O, brak fałszywego ukończenia, odzyskanie, propagację anulowania i zatrzymanie po utracie dostępu. |
| KL-INDEKS-6: warunki i priorytet | EnrichmentWorkTest sprawdza rzeczywiste WorkSpec obu zgłoszeń: ładowanie OR bateria nie jest niska, bez warunku sieci i bezczynności, wykładnicze ponowienie od 30 s. Osobny test odczytuje androidowy priorytet wątku. Fabryka i inicjalizacja na żądanie pozostają w aplikacji po odtworzeniu procesu. |

## Ograniczenia i odbiór

- D-220–222 opisują znacznik ukończenia, kursor i harmonogram. [WorkManager 2.12.0](https://developer.android.com/jetpack/androidx/releases/work) jest przypięty wraz z licencją. Dwa systemowe zadania realizują OR, ponieważ wiele warunków pojedynczego zadania działa jako AND. Czas uruchomienia pozostaje w gestii Androida/MIUI.
- Przy STARTED i pełnym dostępie aplikacja nadrabia po Ready oraz zmianie widoczności. Trwałe zadania są planowane przy wejściu, a wyjście dopisuje ostatnią próbę. Worker najpierw uzgadnia generacje, ma do 8 minut i ponawia zaległości. Brak uprawnień kończy zadanie bez utraty kolejki; następne otwarcie po przyznaniu dostępów wznowi pracę.
- Wariant benchmark nie planuje zadań systemowych i czyta wyłącznie prywatne syntetyczne URI. Nie wykonano pomiaru płynności debug; odbiór wydajności należy do późniejszych etapów na release.
- Hash percepcyjny, jasność i wariancja laplasjanu z przekrojowego KL-INDEKS-5 należą do H1, zgodnie z częściami tego etapu w LOOP-1. SHA-256 jest liczony dopiero na potrzeby H1/T3. Znacznik wersji B6 nie oznacza wykonania tych przyszłych analiz. Prezentacja podglądów i Szczegółów pozostaje w C3/D3.
- Ręczny odbiór B: pierwszy start i panele MIUI, zgodność folderów z Galerią MIUI, zbliżona liczba elementów na Gotowe. Dodatkowo w C3/D3 należy obejrzeć uzupełnianie metadanych po zamknięciu/powrocie aplikacji, także po przerwie MIUI i zmianie warunku zasilania. Test WorkSpec potwierdza warunki zgłoszeń; nie jest dowodem terminu uruchomienia przez MIUI.

## Uruchomienie

Najpierw build debug/debugAndroidTest, potem filtr testów telefonu MediaContentReaderTest, MediaEnrichmentTest, MediaEnrichmentQueueTest, EnrichmentWorkTest i OnboardingScreenTest przez tools/test-android-device.ps1. Pełna regresja na koniec obejmuje wszystkie JVM/telefon, warianty Androida, lint, granice modułów, Rust release/testy, fmt/clippy, repo-guard i generatory. Wszystkie pliki testowe pochodzą z demo-media lub SyntheticMediaSource; prywatne zdjęcia właściciela nie trafiają do raportów.

## Wynik (2026-10-16)

Przeszły 44 testy JVM, 80 instrumentacyjnych na POCO (18 nowych w tej części) i 374 Rust, wszystkie z zerem błędów. Zaliczone są debug/release/benchmarkRelease/nonMinifiedRelease, lint i granice modułów, Rust release/fmt/clippy, repo-guard, oba generatory, 9 kontroli PE, 67 osadzonych ramek ikon i 22 testy wydań. APK ma prawidłowy podpis, Baseline Profile i licencję ThumbHash; mapping R8 zachowuje pełną nazwę workera do odtworzenia zapisanych zadań. Nowe testy były sprawdzane najpierw grupami 15/6/13, następnie 38 integracyjnych, przed pełnym zestawem 80.

Wspólna wersja po zamknięciu B to 0.4.0, versionCode 400. APK release ma 2614649 B, EXE 2805760 B. Target urósł do 7361548881 B, więc wykonano cargo clean; po ponownej kontroli strażnika ma 25886785 B. Usunięto 99578 KiB syntetycznych plików debug, dwa podglądy ekranów, puste foldery demonstracyjne i własny katalog tymczasowy Rust poza repozytorium; MediaStore zwrócił 0 testowych wpisów. Pod local/b6-enrichment/ zostały małe raporty/logi, bez kopii mediów, EXE ani worktree. Brak plików 1 GiB i pomiaru płynności w tej części. Pierwszy build w piaskownicy nie mógł połączyć się z daemonem Kotlin; końcowe buildy i testy przeszły z lokalnym SDK/cache oraz kompilacją w procesie Gradle. Wyniki dotyczą aktualnych APK z zakończonych buildów.
