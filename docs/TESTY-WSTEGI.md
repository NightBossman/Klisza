# Testy wstęgi Zdjęcia · C4

## Zakres części 1/2

Nagłówki dni przy 4 kolumnach, miesięcy przy 8/12 i grupa „Bez daty” korzystają z dat wykonania zapisanych w indeksie. Wstęga nie otwiera plików dla ustalenia grup. Każdy nagłówek zajmuje cały rząd; kolejna grupa zaczyna od lewej, a poprzedni rząd może zostać niepełny. D-234 opisuje mapowanie pozycji i wyprzedzenie miniatur.

Daty są lokalne według aktualnej strefy telefonu. Dziś/Wczoraj aktualizują się po powrocie do aktywnej zakładki oraz po systemowej zmianie dnia, czasu lub strefy, bez własnego timera. W bieżącym roku nagłówek dnia pomija rok, w pozostałych go podaje. Miesiąc zawsze ma rok. Etykiety i wzorce pochodzą z strings.xml; polski język dat nie zależy od języka urządzenia.

Przy szczypaniu grupowanej wstęgi pozostaje ten sam element i pionowe miejsce dotknięcia w kafelku. Kolumna może się zmienić: początek grupy od lewej i chronologiczna kolejność wyznaczają ją jednoznacznie. To jawne odstępstwo poziome D-235 od D-037/KL-SIATKA-1, z pierwszeństwem późniejszego D-105 i KL-ZDJECIA-4. Płaska siatka zachowuje punkt w obu osiach według C3.

Szybkie przewijanie z dymkiem i znacznikami lat oraz stany puste należą do części 2/2. Wybór sortowania i płaska siatka dla kluczy innych niż data dołączą w C6. Kliknięcie nagłówka do zaznaczania grupy powstaje w C5. Wersja pozostaje 0.4.0, schemat Room 3 i protokół bez zmian.

## Wynik części 1/2 · 2026-10-18

Przeszły 73 testy JVM (7 nowych) i pełne 140 testów telefonu (10 nowych). Po pełnym zestawie dodatkowo przeszło 10 testów C4 z zaostrzonym przypadkiem zmiany gęstości podczas nieobecności siatki. Buildy debug, podpisany release i oba warianty benchmark, lintDebug, verifyModuleBoundaries oraz repo-guard są poprawne. Kolejki miniatur są osobne dla gęstości i aktywności, więc sprzątanie poprzedniego odczytu nie czyści nowego; sześć podglądów testuje również powrót miniatur po przegrupowaniu. Sprawdzono wolne i szybkie przewijanie przez nagłówki o innej wysokości oraz powrót ładowania po zatrzymaniu. To testy zachowania; pełna ocena płynności pozostaje w C7.

Obejrzano sześć podglądów obu motywów przy 4/8/12 i tekście 200%: pełne etykiety, nagłówki bez tła/linii, grupy od lewej i czytelne miniatury. APK release 2 796 925 B ma poprawny podpis i profil startowy, nie pakuje zasobów syntetycznych; został zainstalowany i uruchomiony na POCO. W piaskownicy konfiguracja podpisu nie była dostępna dla Gradle; pełny końcowy build wykonano z istniejącą konfiguracją właściciela poza piaskownicą.

Usunięto debug/test z 99 578 KiB mediów syntetycznych, 3 084 KiB miniatur i 21 podglądami; także pięć pustych folderów testowych telefonu oraz sześć lokalnych PNG. MediaStore ma zero wpisów testowej aplikacji, na telefonie pozostaje release. Target 4 605 671 380 B jest poniżej 5 GB. local/c4-timeline/ zawiera tylko małe raporty i logi; bez worktree, kopii EXE i danych 1 GiB.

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
| KL-ZDJECIA-5/7, DS-EKRANY-11 | Część 2/2. Dotychczasowe ThumbHash, stan błędu i dostęp do ponowienia pozostają z C3. |
| KL-ZDJECIA-6 | C6; do tego czasu Zdjęcia zachowują malejącą kolejność daty z zapytania C3. |

## Polecenia

Z katalogu android: `./gradlew -q --console=plain :core:model:test :app:assembleDebug :app:assembleDebugAndroidTest`. Testy modułu na telefonie z katalogu głównego: `./tools/test-android-device.ps1 -TestClass pl.nightbosman.klisza.PhotosTimelineScreenTest,pl.nightbosman.klisza.MediaGridTest,pl.nightbosman.klisza.GridPinchTest -TimeoutSeconds 300`. Pełny zestaw części obejmuje Androida i repo-guard według D-229.

Przy niedostępnym katalogu demona Kotlin lokalny build przyjmuje `-Pkotlin.compiler.execution.strategy=in-process`. Nie zmienia to plików projektu ani wydawanego wariantu. Raporty/logi lokalne są w ignorowanym local/c4-timeline/. Podglądy syntetyczne po obejrzeniu i pakiety testowe po regresji są usuwane w tej samej sesji.

## Odbiór właściciela po części 1/2

- [ ] Przy 4 kolumnach sprawdź „Dziś”, „Wczoraj”, nazwy dni i dopełniacz miesiąca; przy starszych latach także rok.
- [ ] Przy 8 i 12 kolumnach dni łączą się w miesiące, np. „Październik 2026”, z poprawnym mianownikiem; „Bez daty” pozostaje na końcu.
- [ ] Każda grupa zaczyna od lewej. Niepełny rząd poprzedniego dnia/miesiąca pozostaje niepełny.
- [ ] Szczypanie zachowuje to samo zdjęcie w pionie, a kolumna może się zmienić (D-235). Zmiana gęstości w Ustawieniach oraz powrót z Albumów/Ustawień zachowują miejsce.
- [ ] Oba motywy, tekst 200% i czytnik: pełne etykiety, nagłówki odczytywane jako nagłówki, bez ramek i tła; miniatury nadal wracają po szybkim przewijaniu.
- [ ] Po zmianie dnia, czasu lub strefy oraz po zgaszeniu ekranu/powrocie nagłówki odpowiadają aktualnej lokalnej dacie. Odbiór można połączyć ze zwykłą zmianą dnia; test nie wymaga przestawiania zegara telefonu.
