# Polityka dat i parsery nazw — B6 · część 1/3

## Pokrycie wymagań

| Wymaganie | Dowód automatyczny | Granica części / odbiór |
|---|---|---|
| KL-DANE-1, D-026: kolejność EXIF → MediaStore → nazwa → modyfikacja | DatePolicyTest.sourcesFallBackInTheRequiredOrder; ExifDateParserTest sprawdza DateTimeOriginal, OffsetTimeOriginal i SubSecTimeOriginal. IndexSyncStore korzysta z tej samej polityki. | Odczyt pól EXIF z pliku i kolejka wzbogacania należą do B6 3/3. C4/D5/G wykorzystają zapisany takenAt. |
| KL-DANE-1: wszystkie wzorce nazw | FileNameParserTest: IMG/VID aparatu i WhatsAppa, Screenshot i Screenrecorder, sufiksy, lata przestępne, nieprawidłowy kalendarz, godziny, nazwy i ścieżki. | Wzorzec Screenrecorder pozostaje do potwierdzenia na prawdziwej nazwie od właściciela, zgodnie ze specyfikacją. |
| KL-DANE-1: data bez godziny | DatePolicyTest.dateOnlyUsesLocalNoonWithoutInventingAKnownHour sprawdza lokalne południe w Warszawie, na Kiritimati i w Adak. DateIndexTest sprawdza takenAtHasTime = false i ponowne otwarcie bazy. | Szczegóły w D pokażą samą datę, bez pozornej godziny 12:00. |
| KL-DANE-2: podejrzane wartości i Bez daty | DatePolicyTest: 0, 1980, przyszłość, skrajne Long, brak źródeł, obie granice ±1 ms. ExifDateParserTest sprawdza te wartości również z EXIF. DateIndexTest potwierdza NULL i pozycję na końcu malejącej listy Room. | Nagłówek Bez daty i sortowanie w obu kierunkach powstają w C4/C6. |
| KL-DANE-5, D-030: prawdziwa nazwa zrzutu | FileNameParserTest.realMiuiNamePreservesPackageAndMilliseconds: Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg daje 2026-10-03 03:50:09.785, SCREENSHOT i com.instagram.android. Osobny test wymusza reguły segmentów pakietu i brak źródła dla wadliwego pakietu. | Etykietę Instagram, ikonę i trwałą pamięć podręczną aplikacji dodaje B6 2/3. |
| KL-TEST-1, D-026: zmiana czasu 25.10.2026 | DatePolicyTest i DateIndexTest: 02:30 z dwóch znaczników UTC daje dwa różne takenAt odległe o godzinę; milisekundy z nazwy zachowują kolejność. ExifDateParserTest: +02:00 i +01:00 wskazują właściwe wystąpienia. | Bez UTC lub offsetu wybierane jest pierwsze wystąpienie; nie można odzyskać brakującej informacji. Wiosenna luka jest odrzucana. D-214. |
| KL-INDEKS-1/3: trwałość i synchronizacja przyrostowa | DateIndexTest: migracja 2→3 przelicza daty, zachowuje ulubione, ustawienia albumu i generację 42, a ponowne otwarcie zachowuje precyzję. MediaIndexTest waliduje cały łańcuch 1→2→3 i odmowę nieobsługiwanej wersji 4 bez kasowania danych. Zmiana generacji odrzuca stary EXIF, zachowując ID i ulubione. | Przeliczenie migracji używa wyłącznie danych Room; nie skanuje plików ani MediaStore. D-215. |
| KL-INDEKS-5/6, KL-DANE-3/4 | W części 1/3 gotowe są reguły dat i odczyt nazwy przy synchronizacji. | Format, nagłówki, źródło i ThumbHash: B6 2/3. Priorytety, WorkManager i nadrabianie: B6 3/3. |

## Ustalenia

Polityka otrzymuje jawny czas i strefę; testy nie zależą od daty uruchomienia ani strefy komputera. Dolna granica to początek 1990-01-02 lokalnie, górna to teraz +24 godziny. Wybrana data jest zawsze zapisana jako milisekundy UTC. Surowe daty źródeł pozostają niezależne; daty z nazwy i EXIF nie stają się poprawne tylko dlatego, że dają się sparsować.

MediaStore z milisekundami zachowuje własną precyzję. Tylko pełna sekunda zrzutu otrzymuje ułamek z nazwy; nie zastępujemy sekundy UTC lokalnym czasem z nazwy. Niezmieniona generacja zachowuje EXIF, zmieniona go unieważnia. Brak wiarygodnej daty oznacza takenAt = null, takenAtHasTime = false i isSuspiciousDate = true.

Parsery i polityka są w core:model, bez Androida i dodatkowej biblioteki. Schemat 3 jest wynikiem generatora Room. W części 1/3 nie dochodzi nowy ekran ani ocena płynności na debug.

## Uruchomienie

- JVM: z android/ `./gradlew -q --console=plain :core:model:test :core:data:testDebugUnitTest`.
- Integracja: zbuduj debug i debugAndroidTest, następnie `tools/test-android-device.ps1 -TestClass 'pl.nightbosman.klisza.DateIndexTest,pl.nightbosman.klisza.MediaIndexTest'`.
- Pełna regresja części: wszystkie testy telefonu i JVM, buildy debug/release/obu benchmarków, lint, granice modułów, Rust, release Ciemni, fmt, repo-guard i generatory. Końcowy wynik oraz sprzątanie zapisuje STATUS.md.

Testy używają wyłącznie sztucznych rekordów i osobnych baz debug. Prawdziwa nazwa pliku jest dozwolonym przypadkiem parsera; żadne zdjęcie właściciela nie trafia do testów ani repozytorium.

Regresja ujawniła małą usterkę starego testu Windows: timer próby anulowania folderu znikał także wtedy, gdy Close nie mógł jeszcze zamknąć inicjalizowanego dialogu. D-216 zachowuje timer do skutecznego anulowania, obsługuje brak dialogu i wymusza wczesną próbę w istniejącym teście. Produkcyjne zachowanie Ciemni pozostaje bez zmiany. Natywne testy wymagają dostępu do rejestru i odrębnego katalogu tymczasowego poza repozytorium; po zakończeniu jest on usuwany.

## Odbiór właściciela

- [ ] Przy okazji używania nagrania ekranu podaj samą rzeczywistą nazwę pliku Screenrecorder, aby potwierdzić wzorzec. Nie jest to warunek zamknięcia części 1/3.
- [ ] Po wdrożeniu C4/D5 porównaj daty zrzutów w nocy zmiany czasu oraz samą datę plików WhatsAppa; ta część przygotowuje ich dane, bez nowego ekranu.

Wynik (2026-10-16): 35 testów JVM, w tym 19 nowych testów parserów i polityki dat; 51 testów telefonu, w tym 4 nowe integracji dat i migracji; 374 testy Rust. Przeszły wszystkie buildy Androida (debug, release i oba benchmark), lint, granice modułów, release Ciemni, fmt/clippy, repo-guard i generatory. Przed pełną regresją testy zmienianych obszarów przeszły osobno; końcowy Rust wykonano pojedynczo, z dostępem do rejestru i poza obciążeniem buildu Androida. Z telefonu usunięto 99582 KiB syntetycznych plików debug oraz testowe wpisy MediaStore i puste foldery; wszystkie własne katalogi tymczasowe Rust zostały usunięte. Target 5825120539 B wyczyszczono; po ponownym guardzie 25882711 B. APK release ma 2382356 B; nie oceniano płynności na debug.
