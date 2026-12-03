# Raport zgodności pętli 1

Stan wersji **0.11.0** na 3 grudnia 2026 r., po W1. Raport obejmuje **323 wymagania**. Dla 308 pozycji zebrano dowód realizacji lub wskazano konkretny scenariusz ręcznego odbioru. 15 pozycji ma opisane odstępstwo. Żadnego wymagania nie pominięto w całości. Próbę karty SD pominięto, a zakres wyników z urządzeń podano przy powiązanych wymaganiach.

- **Zrealizowane** oznacza, że istnieje wskazana kontrola lub scenariusz potwierdzający wdrożone zachowanie. Odnośnik do listy właściciela wskazuje próbę do odbioru, a numer oznacza pozycję liczoną od początku listy kategorii.
- **Odstępstwo** oznacza różnicę w zachowaniu, porównywanym środowisku albo metodzie pomiaru. Dopisek w wierszu opisuje jej zakres.
- **Pominięte** oznacza wymaganie pominięte w całości. Pominięcie pojedynczej próby jest opisane przy powiązanym wymaganiu.

[Klisza](#klisza) · [Ciemnia](#ciemnia) · [Protokół](#protokół) · [Projekt interfejsu](#projekt-interfejsu) · [Próby uzupełniające](#próby-uzupełniające) · [Pomiary](#zbiorcze-wyniki-pomiarów)

## Klisza

[Specyfikacja](../SPEC-KLISZA.md)

| Identyfikator | Stan | Test lub próba odbioru |
|---|---|---|
| `KL-PLATFORMA-1` | zrealizowane | [`PlatformSmokeTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PlatformSmokeTest.kt) · [Buildy, lint i granice Androida](../../.github/workflows/ci.yml) |
| `KL-PLATFORMA-2` | zrealizowane | [Buildy, lint i granice Androida](../../.github/workflows/ci.yml) |
| `KL-PLATFORMA-3` | zrealizowane | [`NavigationStateTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationStateTest.kt) · [Buildy, lint i granice Androida](../../.github/workflows/ci.yml) |
| `KL-PLATFORMA-4` | zrealizowane | [Kontrola Androida](#proba-tech-android) |
| `KL-PLATFORMA-5` | zrealizowane | [Buildy, lint i granice Androida](../../.github/workflows/ci.yml) · [Kontrola APK](#proba-artifact-android) |
| `KL-PLATFORMA-6` | zrealizowane | [`PlatformSmokeTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PlatformSmokeTest.kt) |
| `KL-PLATFORMA-7` | zrealizowane | [Kontrola Androida](#proba-tech-android) |
| `KL-INDEKS-1` | zrealizowane | [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) · [Model indeksu i migracje](../TESTY-INDEKSU.md) |
| `KL-INDEKS-2` | zrealizowane | [Synchronizacja indeksu](../TESTY-SYNCHRONIZACJI.md) |
| `KL-INDEKS-3` | zrealizowane | [Synchronizacja indeksu](../TESTY-SYNCHRONIZACJI.md) |
| `KL-INDEKS-4` | zrealizowane | [Synchronizacja indeksu](../TESTY-SYNCHRONIZACJI.md) |
| `KL-INDEKS-5` | zrealizowane | [Kolejka wzbogacania](../TESTY-WZBOGACANIA.md) |
| `KL-INDEKS-6` | zrealizowane | [Kolejka wzbogacania](../TESTY-WZBOGACANIA.md) |
| `KL-DANE-1` | zrealizowane | [Polityka dat i parsery](../TESTY-DAT.md) |
| `KL-DANE-2` | zrealizowane | [Polityka dat i parsery](../TESTY-DAT.md) |
| `KL-DANE-3` | zrealizowane | [Metadane plików](../TESTY-METADANYCH.md) |
| `KL-DANE-4` | zrealizowane | [Metadane plików](../TESTY-METADANYCH.md) |
| `KL-DANE-5` | zrealizowane | [Polityka dat i parsery](../TESTY-DAT.md) · [Metadane plików](../TESTY-METADANYCH.md) |
| `KL-ALBUM-1` | zrealizowane | [Albumy i klasy folderów](../TESTY-ALBUMOW.md) |
| `KL-ALBUM-2` | zrealizowane | [Albumy i klasy folderów](../TESTY-ALBUMOW.md) |
| `KL-ALBUM-3` | zrealizowane | [Albumy i klasy folderów](../TESTY-ALBUMOW.md) |
| `KL-ALBUM-4` | zrealizowane | [Albumy i klasy folderów](../TESTY-ALBUMOW.md) |
| `KL-START-1` | zrealizowane | [Pierwsze uruchomienie](../TESTY-PIERWSZEGO-URUCHOMIENIA.md) · [Lista B · 1–3](LOOP-1.md#odbior-b) |
| `KL-START-2` | zrealizowane | [Pierwsze uruchomienie](../TESTY-PIERWSZEGO-URUCHOMIENIA.md) |
| `KL-START-3` | zrealizowane | [Pierwsze uruchomienie](../TESTY-PIERWSZEGO-URUCHOMIENIA.md) · [Lista B · 1](LOOP-1.md#odbior-b) |
| `KL-START-4` | zrealizowane | [Pierwsze uruchomienie](../TESTY-PIERWSZEGO-URUCHOMIENIA.md) · [Lista T · 1,10](LOOP-1.md#odbior-t) |
| `KL-START-5` | zrealizowane | [Pierwsze uruchomienie](../TESTY-PIERWSZEGO-URUCHOMIENIA.md) |
| `KL-NAWIGACJA-1` | zrealizowane | [Nawigacja](../TESTY-NAWIGACJI.md) |
| `KL-NAWIGACJA-2` | zrealizowane | [Nawigacja](../TESTY-NAWIGACJI.md) |
| `KL-NAWIGACJA-3` | zrealizowane | [`ExternalMediaTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ExternalMediaTest.kt) · [Lista D · 15](LOOP-1.md#odbior-d) · [Lista T · 1](LOOP-1.md#odbior-t) |
| `KL-NAWIGACJA-4` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista G · 2](LOOP-1.md#odbior-g) · [Lista H · 5](LOOP-1.md#odbior-h) · [Lista T · 13](LOOP-1.md#odbior-t) |
| `KL-ZDJECIA-1` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) |
| `KL-ZDJECIA-2` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) |
| `KL-ZDJECIA-3` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) · [Lista C · 3](LOOP-1.md#odbior-c) |
| `KL-ZDJECIA-4` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) |
| `KL-ZDJECIA-5` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) · [Lista C · 1](LOOP-1.md#odbior-c) |
| `KL-ZDJECIA-6` | zrealizowane | [Sortowanie](../TESTY-SORTOWANIA.md) |
| `KL-ZDJECIA-7` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) · [`PhotosEmptyStateTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PhotosEmptyStateTest.kt) |
| `KL-SIATKA-1` | odstępstwo | [Siatka i miniatury](../TESTY-SIATKI.md) · [Testy Wstęgi](../TESTY-WSTEGI.md) · [Lista C · 2](LOOP-1.md#odbior-c)<br>Na Wstędze zostają ID i położenie pionowe. Początek grupy od lewej ma pierwszeństwo przed położeniem pod palcami w poziomie. [D-235](../DECISIONS.md#d-235--początek-grupy-od-lewej-i-kotwica-szczypania-etap-c4--część-12). |
| `KL-SIATKA-2` | zrealizowane | [Siatka i miniatury](../TESTY-SIATKI.md) |
| `KL-SIATKA-3` | zrealizowane | [Znaczki i zaznaczanie](../TESTY-ZNACZKOW-I-ZAZNACZANIA.md) · [Lista C · 5](LOOP-1.md#odbior-c) |
| `KL-SIATKA-4` | zrealizowane | [Siatka i miniatury](../TESTY-SIATKI.md) |
| `KL-SIATKA-5` | zrealizowane | [Znaczki i zaznaczanie](../TESTY-ZNACZKOW-I-ZAZNACZANIA.md) · [Lista C · 6](LOOP-1.md#odbior-c) |
| `KL-SIATKA-6` | zrealizowane | [Znaczki i zaznaczanie](../TESTY-ZNACZKOW-I-ZAZNACZANIA.md) |
| `KL-ALBUMY-1` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista E · 1](LOOP-1.md#odbior-e) |
| `KL-ALBUMY-2` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) |
| `KL-ALBUMY-3` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) |
| `KL-ALBUMY-4` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) |
| `KL-ALBUMY-5` | zrealizowane | [`AlbumRepositoryTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumRepositoryTest.kt) · [Lista T · 20](LOOP-1.md#odbior-t) |
| `KL-PRZEGLADARKA-1` | odstępstwo | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista D · 1,3](LOOP-1.md#odbior-d)<br>Bez miniatury w RAM otwarcie jest natychmiastowe. Przy kafelku poza ekranem podgląd wygasa i zachowuje pozycję siatki. [D-266](../DECISIONS.md#d-266--kafelek-i-zachowanie-miejsca-powrotu-etap-d1--część-23). |
| `KL-PRZEGLADARKA-2` | zrealizowane | [Lista D · 1](LOOP-1.md#odbior-d) · [`SettingsScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/SettingsScreenTest.kt) |
| `KL-PRZEGLADARKA-3` | zrealizowane | [`ViewerHeaderTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/ViewerHeaderTest.kt) · [Lista D · 2,9](LOOP-1.md#odbior-d) |
| `KL-PRZEGLADARKA-4` | zrealizowane | [Lista D · 12](LOOP-1.md#odbior-d) · [Lista T · 5](LOOP-1.md#odbior-t) · [Lista F · 1](LOOP-1.md#odbior-f) |
| `KL-PRZEGLADARKA-5` | zrealizowane | [`ViewerMediaTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerMediaTest.kt) · [Lista D · 10](LOOP-1.md#odbior-d) |
| `KL-PRZEGLADARKA-6` | odstępstwo | [`ViewerZoomTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/ViewerZoomTest.kt) · [`ViewerMediaTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerMediaTest.kt) · [Lista D · 3–5](LOOP-1.md#odbior-d)<br>Zamknięcie do kafelka poza ekranem ma ścieżkę zastępczą. [D-266](../DECISIONS.md#d-266--kafelek-i-zachowanie-miejsca-powrotu-etap-d1--część-23). |
| `KL-PRZEGLADARKA-7` | zrealizowane | [`ViewerMediaTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerMediaTest.kt) · [Lista D · 2,5](LOOP-1.md#odbior-d) |
| `KL-PRZEGLADARKA-8` | zrealizowane | [`ViewerMediaTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerMediaTest.kt) · [`DetailsDatesTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/DetailsDatesTest.kt) · [Lista D · 11](LOOP-1.md#odbior-d) |
| `KL-WIDEO-1` | zrealizowane | [`FilmstripLoaderTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/FilmstripLoaderTest.kt) · [`ViewerVideoPlaybackTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerVideoPlaybackTest.kt) · [Lista D · 6](LOOP-1.md#odbior-d) |
| `KL-WIDEO-2` | zrealizowane | [`ViewerVideoPlaybackTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerVideoPlaybackTest.kt) · [Lista D · 7](LOOP-1.md#odbior-d) |
| `KL-WIDEO-3` | zrealizowane | [`ViewerVideoPlaybackTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerVideoPlaybackTest.kt) · [Lista D · 8](LOOP-1.md#odbior-d) |
| `KL-WIDEO-4` | zrealizowane | [`ViewerVideoPlaybackTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ViewerVideoPlaybackTest.kt) · [Lista D · 6,8](LOOP-1.md#odbior-d) |
| `KL-ZNAK-1` | zrealizowane | [Lista D · 13](LOOP-1.md#odbior-d) |
| `KL-ZNAK-2` | zrealizowane | [`WatermarkCopyTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/WatermarkCopyTest.kt) · [Lista D · 13](LOOP-1.md#odbior-d) |
| `KL-ZNAK-3` | zrealizowane | [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) · [Lista D · 13](LOOP-1.md#odbior-d) |
| `KL-ZNAK-4` | zrealizowane | [`WatermarkCopyTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/WatermarkCopyTest.kt) · [Lista D · 14](LOOP-1.md#odbior-d) |
| `KL-ZNAK-5` | zrealizowane | [Lista D · 14](LOOP-1.md#odbior-d) |
| `KL-DODAJ-1` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista E · 2](LOOP-1.md#odbior-e) |
| `KL-DODAJ-2` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [`PhotosIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PhotosIndexTest.kt) · [Ograniczenia celów albumu](#proba-album-targets) |
| `KL-DODAJ-3` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) |
| `KL-DODAJ-4` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista E · 2](LOOP-1.md#odbior-e) |
| `KL-DODAJ-5` | odstępstwo | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista E · 2](LOOP-1.md#odbior-e)<br>Odwrócenie operacji w Prywatnych wymaga ponownego wyboru albumu, a wyjęcie również odblokowania. [D-305](../DECISIONS.md#d-305--przeniesienie-z-prywatnych-do-folderu-etap-e5). |
| `KL-DODAJ-6` | zrealizowane | [Próba karty SD](#proba-sd) · [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt)<br>Próba na innym wolumenie czeka na kartę SD. |
| `KL-ORG-1` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista E · 3](LOOP-1.md#odbior-e) |
| `KL-ORG-2` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [`WatermarkCopyTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/WatermarkCopyTest.kt) |
| `KL-ORG-3` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#menu-albumu-i-nazwy--e3) |
| `KL-ORG-4` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista E · 3](LOOP-1.md#odbior-e) · [Lista T · 22](LOOP-1.md#odbior-t) |
| `KL-ORG-5` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#menu-albumu-i-nazwy--e3) |
| `KL-ORG-6` | zrealizowane | [`AlbumRepositoryTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumRepositoryTest.kt) · [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#menu-albumu-i-nazwy--e3) |
| `KL-ORG-7` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista F · 4–5](LOOP-1.md#odbior-f) |
| `KL-UKRYJ-1` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#ukrywanie--e4) |
| `KL-UKRYJ-2` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#ukrywanie--e4) |
| `KL-UKRYJ-3` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#ukrywanie--e4) |
| `KL-UKRYJ-4` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md#ukrywanie--e4) |
| `KL-PRYWATNE-1` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Odbiór Prywatnych](../TESTY-PRYWATNYCH.md) · [Próba karty SD](#proba-sd)<br>Próba z kartą SD pominięta. Dostępny wynik dotyczy pamięci wewnętrznej. |
| `KL-PRYWATNE-2` | zrealizowane | [Odbiór Prywatnych](../TESTY-PRYWATNYCH.md) · [Lista E · 5](LOOP-1.md#odbior-e) |
| `KL-PRYWATNE-3` | zrealizowane | [Odbiór Prywatnych](../TESTY-PRYWATNYCH.md) |
| `KL-PRYWATNE-4` | zrealizowane | [Odbiór Prywatnych](../TESTY-PRYWATNYCH.md) |
| `KL-PRYWATNE-5` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Odbiór Prywatnych](../TESTY-PRYWATNYCH.md) |
| `KL-PRYWATNE-6` | zrealizowane | [Odbiór Prywatnych](../TESTY-PRYWATNYCH.md) |
| `KL-PRYWATNE-7` | zrealizowane | [Lista T · 6](LOOP-1.md#odbior-t) · [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) |
| `KL-KOSZ-1` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista F · 1](LOOP-1.md#odbior-f) · [Próba karty SD](#proba-sd)<br>Próba przeniesienia do Kosza na osobnym wolumenie czeka na kartę SD. |
| `KL-KOSZ-2` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) |
| `KL-KOSZ-3` | zrealizowane | [`TrashRetentionTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/TrashRetentionTest.kt) · [Lista F · 2–3](LOOP-1.md#odbior-f) |
| `KL-KOSZ-4` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista F · 2](LOOP-1.md#odbior-f) |
| `KL-KOSZ-5` | zrealizowane | [`TrashNotificationsTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/TrashNotificationsTest.kt) · [Lista F · 2–3](LOOP-1.md#odbior-f) |
| `KL-KOSZ-6` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista F · 6](LOOP-1.md#odbior-f) |
| `KL-KOSZ-7` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista F · 1](LOOP-1.md#odbior-f) |
| `KL-KOSZ-8` | zrealizowane | [`DeleteArchitectureTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/DeleteArchitectureTest.kt) · [Lista F · 6](LOOP-1.md#odbior-f) |
| `KL-STATY-1` | zrealizowane | [`StatsTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/stats/StatsTest.kt) · [Lista G · 1,4–5](LOOP-1.md#odbior-g) · [Lista T · 21](LOOP-1.md#odbior-t) |
| `KL-STATY-2` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista G · 1–2](LOOP-1.md#odbior-g) |
| `KL-STATY-3` | zrealizowane | [`StatsTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/stats/StatsTest.kt) · [Lista G · 5](LOOP-1.md#odbior-g) |
| `KL-STATY-4` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista G · 4](LOOP-1.md#odbior-g) |
| `KL-STATY-5` | zrealizowane | [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) · [Lista G · 3](LOOP-1.md#odbior-g) · [Lista T · 21](LOOP-1.md#odbior-t) |
| `KL-SPRZATACZ-1` | zrealizowane | [`CleanerCandidatesTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CleanerCandidatesTest.kt) · [`SimilarAnalysisDeviceTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/SimilarAnalysisDeviceTest.kt) · [`ImageQualityAnalysisTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ImageQualityAnalysisTest.kt) · [Lista H · 1–2](LOOP-1.md#odbior-h) |
| `KL-SPRZATACZ-2` | zrealizowane | [`CleanerScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CleanerScreenTest.kt) · [Lista H · 4](LOOP-1.md#odbior-h) |
| `KL-SPRZATACZ-3` | zrealizowane | [`CleanerScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CleanerScreenTest.kt) · [Lista H · 5](LOOP-1.md#odbior-h) |
| `KL-SPRZATACZ-4` | zrealizowane | [`CleanerCandidatesTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CleanerCandidatesTest.kt) · [`DeleteArchitectureTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/DeleteArchitectureTest.kt) · [Lista H · 3,6](LOOP-1.md#odbior-h) |
| `KL-SPRZATACZ-5` | zrealizowane | [`ImageQualityAnalysisTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/ImageQualityAnalysisTest.kt) · [`ImageQualityTest`](../../android/core/media/src/test/kotlin/pl/nightbosman/klisza/core/media/ImageQualityTest.kt) · [Lista H · 6](LOOP-1.md#odbior-h) |
| `KL-SPRZATACZ-6` | zrealizowane | [`CleanerCandidatesTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CleanerCandidatesTest.kt) · [Lista H · 7](LOOP-1.md#odbior-h) |
| `KL-SPRZATACZ-7` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) |
| `KL-USUWANIE-1` | zrealizowane | [`DeleteArchitectureTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/DeleteArchitectureTest.kt) |
| `KL-USUWANIE-2` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista T · 17](LOOP-1.md#odbior-t) |
| `KL-USUWANIE-3` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista F · 1](LOOP-1.md#odbior-f) |
| `KL-USUWANIE-4` | zrealizowane | [Lista T · 17](LOOP-1.md#odbior-t) |
| `KL-USUWANIE-5` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista T · 18](LOOP-1.md#odbior-t) |
| `KL-USUWANIE-6` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista T · 18](LOOP-1.md#odbior-t) |
| `KL-USUWANIE-7` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) |
| `KL-USUWANIE-8` | zrealizowane | [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Lista T · 19](LOOP-1.md#odbior-t) |
| `KL-PAROWANIE-1` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista T · 1](LOOP-1.md#odbior-t) |
| `KL-PAROWANIE-2` | zrealizowane | [`PairingCodeTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PairingCodeTest.kt) · [Lista T · 1–2](LOOP-1.md#odbior-t) |
| `KL-PAROWANIE-3` | zrealizowane | [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) · [Lista T · 2](LOOP-1.md#odbior-t) · [Kontrola Androida](#proba-tech-android) |
| `KL-PAROWANIE-4` | zrealizowane | [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) · [Lista T · 4](LOOP-1.md#odbior-t) |
| `KL-POLACZENIE-1` | odstępstwo | [`CiemniaDiscoveryTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt) · [Lista T · 3–4](LOOP-1.md#odbior-t)<br>Po zatrzymaniu nasłuchu Android 13 może dokończyć wcześniej rozpoczęte rozwiązywanie adresu. [D-332](../DECISIONS.md#d-332--wykrywanie-na-wi-fi-i-próby-adresów-etap-t1). |
| `KL-POLACZENIE-2` | zrealizowane | [`CiemniaPresentationTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/ciemnia/CiemniaPresentationTest.kt) · [Lista T · 3](LOOP-1.md#odbior-t) |
| `KL-CENTRUM-1` | odstępstwo | [Lista T · 12–14](LOOP-1.md#odbior-t)<br>Wpis z Kosza lub bez dostępnego elementu galerii ma ikonę zastępczą. [D-347](../DECISIONS.md#d-347--postęp-historia-i-prywatne-w-centrum-etap-t4--część-12). |
| `KL-CENTRUM-2` | zrealizowane | [Lista T · 12](LOOP-1.md#odbior-t) |
| `KL-CENTRUM-3` | zrealizowane | [Lista T · 13](LOOP-1.md#odbior-t) |
| `KL-CENTRUM-4` | zrealizowane | [Lista T · 14](LOOP-1.md#odbior-t) · [`CiemniaPresentationTest`](../../android/app/src/test/kotlin/pl/nightbosman/klisza/ciemnia/CiemniaPresentationTest.kt) |
| `KL-CENTRUM-5` | zrealizowane | [Lista T · 15](LOOP-1.md#odbior-t) · [`DiagnosticsTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/DiagnosticsTest.kt) |
| `KL-CENTRUM-6` | zrealizowane | [Lista T · 16](LOOP-1.md#odbior-t) · [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) |
| `KL-KOLEJKA-1` | zrealizowane | [`NavigationScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/NavigationScreenTest.kt) · [Lista T · 5–6](LOOP-1.md#odbior-t) |
| `KL-KOLEJKA-2` | zrealizowane | [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) · [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) |
| `KL-KOLEJKA-3` | zrealizowane | [`CiemniaUploadsTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaUploadsTest.kt) · [Zgodność protokołu](../TESTY-PROTOKOLU.md#klisza-na-emulatorze-t7) · [Lista T · 8](LOOP-1.md#odbior-t) |
| `KL-KOLEJKA-4` | zrealizowane | [Lista T · 9–11](LOOP-1.md#odbior-t) · [`CiemniaTransferWorkTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CiemniaTransferWorkTest.kt) |
| `KL-KOLEJKA-5` | zrealizowane | [`MediaIndexTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/MediaIndexTest.kt) · [Lista T · 9,18](LOOP-1.md#odbior-t) |
| `KL-KOLEJKA-6` | zrealizowane | [`AlbumRepositoryTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumRepositoryTest.kt) · [Lista T · 22](LOOP-1.md#odbior-t) |
| `KL-ARCHIWUM-1` | zrealizowane | [`AlbumRepositoryTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumRepositoryTest.kt) · [Lista T · 20](LOOP-1.md#odbior-t) |
| `KL-ARCHIWUM-2` | zrealizowane | [Lista T · 21](LOOP-1.md#odbior-t) |
| `KL-POWIAD-1` | zrealizowane | [`CiemniaTransferWorkTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CiemniaTransferWorkTest.kt) · [Lista T · 10–11](LOOP-1.md#odbior-t) |
| `KL-POWIAD-2` | zrealizowane | [`CiemniaTransferWorkTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/CiemniaTransferWorkTest.kt) · [`TrashNotificationsTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/TrashNotificationsTest.kt) · [Lista T · 10](LOOP-1.md#odbior-t) |
| `KL-POWIAD-3` | zrealizowane | [`PlatformSmokeTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PlatformSmokeTest.kt) · [Lista T · 10](LOOP-1.md#odbior-t) · [Lista F · 2](LOOP-1.md#odbior-f) |
| `KL-USTAWIENIA-1` | zrealizowane | [`SettingsRepositoryTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/SettingsRepositoryTest.kt) · [`SettingsScreenTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/SettingsScreenTest.kt) · [Lista T · 4,11,17](LOOP-1.md#odbior-t) |
| `KL-WYDAJNOSC-1` | odstępstwo | [Wyniki pomiarów Kliszy](#pomiary-kliszy)<br>Cele startu, budżetu klatek i pierwszej klatki ruchu nie zostały osiągnięte. [D-262](../DECISIONS.md#d-262--zmierzone-odstępstwo-wydajności-przy-zamknięciu-c-etap-c7--część-22), [D-285](../DECISIONS.md#d-285--odstępstwo-czasu-rozpoczęcia-animacji-etap-d7) i [D-288](../DECISIONS.md#d-288--zmierzone-odstępstwo-przewijania-albumu-etap-e1). |
| `KL-WYDAJNOSC-2` | zrealizowane | [Wyniki pomiarów Kliszy](#pomiary-kliszy) · [Scenariusze rzeczywistej galerii](#proba-real-gallery)<br>Dwie ukończone iteracje uchwytu przy 4 kolumnach udostępniły ślady. Porównywalna końcowa seria trzech prób czeka na powtórzenie. |
| `KL-WYDAJNOSC-3` | zrealizowane | [`FrameDiagnosticsTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/FrameDiagnosticsTest.kt) · [`FrameWarningsTest`](../../android/app/src/testDebug/kotlin/pl/nightbosman/klisza/FrameWarningsTest.kt) · [Ostrzeżenie o klatkach](#proba-frame-log)<br>Ostrzeżenia zapisują się w systemowym dzienniku Androida pod tagiem `KliszaJank`. |
| `KL-WYDAJNOSC-4` | zrealizowane | [Wyniki pomiarów Kliszy](#pomiary-kliszy) · [Historia pomiarów](#proba-measurement-history) |
| `KL-WYDAJNOSC-5` | zrealizowane | [Siatka i miniatury](../TESTY-SIATKI.md) · [Kontrola Androida](#proba-tech-android) |
| `KL-TEST-1` | odstępstwo | [Zakres testów jednostkowych Kliszy](#proba-kl-unit)<br>Przejścia trwałej Kolejki i poziomy ryzyka usuwania pokrywa instrumentacja z Room. Testy jednostkowe obejmują m.in. plan ponowień, retencję i interpretację kodów błędów. |
| `KL-TEST-2` | odstępstwo | [Synchronizacja indeksu](../TESTY-SYNCHRONIZACJI.md) · [`AlbumTransfersTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt) · [Regresja galerii na emulatorze](#proba-emulator)<br>Udokumentowaną regresję galerii wykonano na POCO w pamięci telefonu. Wymaganie wskazuje emulator. [D-351](../DECISIONS.md#d-351--odbiór-na-poco-w-pamięci-telefonu-po-etapie-t4-na-prośbę-właściciela). |
| `KL-TEST-3` | zrealizowane | [Zgodność protokołu](../TESTY-PROTOKOLU.md#klisza-na-emulatorze-t7) |
| `KL-TEST-4` | zrealizowane | [Testy danych demonstracyjnych](../../tools/demo-media/tests/corpus.rs) |
| `KL-TEST-5` | zrealizowane | [Lista A](LOOP-1.md#odbior-a) · [Lista W](LOOP-1.md#odbior-w) · [Wszystkie listy w planie pętli](../../docs/plans/LOOP-1.md) |

## Ciemnia

[Specyfikacja](../SPEC-CIEMNIA.md)

| Identyfikator | Stan | Test lub próba odbioru |
|---|---|---|
| `CI-PLATFORMA-1` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) · [Próba zgodności Windows](#proba-windows-versions)<br>Kontrola PE dotyczy architektury i deklaracji zgodności. Każda wersja Windows wymaga własnej próby uruchomienia. |
| `CI-PLATFORMA-2` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) |
| `CI-PLATFORMA-3` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) |
| `CI-PLATFORMA-4` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) · [Test konsoli Ciemni](../../desktop/ciemnia/tests/cli.rs) |
| `CI-PLATFORMA-5` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) · [Profil release Ciemni](#proba-release-profile) |
| `CI-PLATFORMA-6` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) · [Odbiór instrukcji SmartScreen](#proba-smartscreen) |
| `CI-ARCH-1` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) |
| `CI-ARCH-2` | zrealizowane | [Kontrole architektury Rust i PE](../../tools/verify-rust.ps1) · [Zadanie Rust na Linuksie](../../.github/workflows/ci.yml) |
| `CI-ARCH-3` | odstępstwo | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) · [`channel_delivers_before_waking_ui`](../../desktop/ciemnia-core/tests/server.rs#L728)<br>Podczas odbioru działają dodatkowi pracownicy zapisu. [D-178](../DECISIONS.md#d-178--zapis-i-sha-256-równolegle-z-odbiorem-tls-etap-r8) i [D-188](../DECISIONS.md#d-188--zwalnianie-ograniczonych-sesji-i-własność-połączenia-etap-r10). |
| `CI-ARCH-4` | odstępstwo | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) · [`successful_put_keeps_session_and_connection_close_respects_the_latest_writer`](../../desktop/ciemnia-core/tests/server.rs#L24)<br>SHA-256 pozostaje przyrostowe, lecz liczy je pracownik zapisu poza wątkiem sieciowym. [D-178](../DECISIONS.md#d-178--zapis-i-sha-256-równolegle-z-odbiorem-tls-etap-r8) i [D-188](../DECISIONS.md#d-188--zwalnianie-ograniczonych-sesji-i-własność-połączenia-etap-r10). |
| `CI-ZYCIE-1` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-2` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-3` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-4` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-5` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-6` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-7` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZYCIE-8` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZASOBNIK-1` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) |
| `CI-ZASOBNIK-2` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) |
| `CI-ZASOBNIK-3` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) · [Lista R · 12](LOOP-1.md#odbior-r) |
| `CI-ZASOBNIK-4` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) · [Lista R · 3](LOOP-1.md#odbior-r) |
| `CI-ZASOBNIK-5` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) · [Lista R · 6](LOOP-1.md#odbior-r) |
| `CI-ZASOBNIK-6` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) · [Odbiór instrukcji zasobnika](#proba-tray-readme) |
| `CI-PAROWANIE-1` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) · [Lista R · 11](LOOP-1.md#odbior-r) |
| `CI-PAROWANIE-2` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) |
| `CI-PAROWANIE-3` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) · [Regresja natywnego okna parowania](../../desktop/ciemnia/src/runtime/pairing_tests.rs) |
| `CI-PAROWANIE-4` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) |
| `CI-DANE-1` | zrealizowane | [Konfiguracja i dane Ciemni](../TESTY-DANYCH.md) |
| `CI-DANE-2` | zrealizowane | [Konfiguracja i dane Ciemni](../TESTY-DANYCH.md) |
| `CI-DANE-3` | zrealizowane | [Konfiguracja i dane Ciemni](../TESTY-DANYCH.md) |
| `CI-DANE-4` | zrealizowane | [Konfiguracja i dane Ciemni](../TESTY-DANYCH.md) |
| `CI-DANE-5` | zrealizowane | [Konfiguracja i dane Ciemni](../TESTY-DANYCH.md) |
| `CI-SERWER-1` | zrealizowane | [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `CI-SERWER-2` | zrealizowane | [`advertisement_follows_receiving_pairing_and_forgetting_conditions`](../../desktop/ciemnia-core/tests/server.rs#L1194) |
| `CI-SERWER-3` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) · [`two_streaming_uploads_run_together_and_third_or_same_file_is_rejected`](../../desktop/ciemnia-core/tests/server.rs#L741) |
| `CI-SERWER-4` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) |
| `CI-SERWER-5` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) · [Lista R · 2](LOOP-1.md#odbior-r) |
| `CI-SERWER-6` | zrealizowane | [`listener_skips_busy_port_and_reports_exhausted_port_range`](../../desktop/ciemnia-core/tests/server.rs#L950) · [Testy działania Ciemni](../../desktop/ciemnia/tests/runtime.rs) |
| `CI-STRAZ-1` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) |
| `CI-STRAZ-2` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) |
| `CI-STRAZ-3` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) |
| `CI-STRAZ-4` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) |
| `CI-STRAZ-5` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) · [Lista R · 4](LOOP-1.md#odbior-r) |
| `CI-STRAZ-6` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) |
| `CI-ZAPIS-1` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ZAPIS-2` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ZAPIS-3` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ZAPIS-4` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ZAPIS-5` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ZAPIS-6` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ZAPIS-7` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ODBIORY-1` | zrealizowane | [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) |
| `CI-ODBIORY-2` | zrealizowane | [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) · [Wyniki pomiarów Ciemni](#pomiary-ciemni)<br>Limit pamięci potwierdzono w pomiarze R10 z historią 100 000 wpisów. |
| `CI-ODBIORY-3` | zrealizowane | [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) |
| `CI-ALBUMY-1` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-ALBUMY-2` | zrealizowane | [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) |
| `CI-ALBUMY-3` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `CI-POWIAD-1` | zrealizowane | [Powiadomienia Ciemni](../TESTY-POWIADOMIEN.md) |
| `CI-POWIAD-2` | zrealizowane | [Powiadomienia Ciemni](../TESTY-POWIADOMIEN.md) |
| `CI-POWIAD-3` | zrealizowane | [Powiadomienia Ciemni](../TESTY-POWIADOMIEN.md) |
| `CI-DZIENNIK-1` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-DZIENNIK-2` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-DZIENNIK-3` | zrealizowane | [Cykl życia Ciemni](../TESTY-CYKLU-ZYCIA.md) |
| `CI-ZASOBY-1` | zrealizowane | [Wyniki pomiarów Ciemni](#pomiary-ciemni)<br>Pomiar R10 wykonano z ikoną w zasobniku, historią 100 000 odbiorów i według warunków [D-190](../DECISIONS.md#d-190--diagnoza-spoczynku-warunki-ważności-pomiaru-i-indeks-odbiorów-etap-r10). |
| `CI-ZASOBY-2` | odstępstwo | [`composed_process_persists_menu_choices_and_returns_to_idle_without_self_wakeups`](../../desktop/ciemnia/tests/runtime.rs#L83) · [Okno parowania](../TESTY-PAROWANIA.md) · [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md)<br>Spoczynek jest zdarzeniowy. Otwarte okno parowania odlicza czas, a pojedynczy lewy klik korzysta z terminu dwukliku. [D-151](../DECISIONS.md#d-151--natywne-okno-i-granice-systemu-etap-r6) i [D-199](../DECISIONS.md#d-199--budzenie-pętli-po-zdarzeniach-ikony-z-eksploratora-etap-r13). |
| `CI-ZASOBY-3` | zrealizowane | [Kontrola rozmiaru EXE](../../tools/check-ciemnia-size.ps1) · [Wyniki pomiarów Ciemni](#pomiary-ciemni) |
| `CI-ZASOBY-4` | odstępstwo | [Wyniki pomiarów Ciemni](#pomiary-ciemni)<br>Szybkość zapisu strumienia z SHA-256 przekroczyła 200 MB/s. Trwałe potwierdzenie zmierzono osobno według [D-171](../DECISIONS.md#d-171--oddzielny-pomiar-strumienia-i-trwałego-zatwierdzenia-etap-r8). |
| `CI-ZASOBY-5` | zrealizowane | [Testy skryptu pomiarowego](../../tools/test-measure-ciemnia.ps1) |
| `CI-TEST-1` | zrealizowane | [Strażnik plików](../TESTY-STRAZNIKA.md) · [Zapis plików w Ciemni](../TESTY-ZAPISU.md) · [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) · [Testy sesji parowania](../../desktop/ciemnia-core/tests/pairing.rs) · [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) |
| `CI-TEST-2` | zrealizowane | [Zgodność protokołu](../TESTY-PROTOKOLU.md#pokrycie-pr-test-3) |
| `CI-TEST-3` | zrealizowane | [Zadania Rust na Windows](../../.github/workflows/ci.yml) |
| `CI-TEST-4` | zrealizowane | [Lista R](LOOP-1.md#odbior-r) · [Powiadomienia Ciemni](../TESTY-POWIADOMIEN.md#odbiór-właściciela)<br>Automatyczne próby komunikatów uzupełniają ręczny odbiór wyglądu i zachowania powłoki. |

## Protokół

[Specyfikacja](../PROTOCOL.md)

| Identyfikator | Stan | Test lub próba odbioru |
|---|---|---|
| `PR-OGOLNE-1` | zrealizowane | [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-OGOLNE-2` | zrealizowane | [`tls13_keep_alive_hello_pairing_status_and_ping`](../../desktop/ciemnia-core/tests/server.rs#L203) · [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) |
| `PR-OGOLNE-3` | zrealizowane | [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) · [`malformed_payloads_wrong_media_type_and_device_header_are_rejected`](../../desktop/ciemnia-core/tests/server.rs#L901) |
| `PR-OGOLNE-4` | zrealizowane | [`version_and_authorization_apply_before_body_or_storage`](../../desktop/ciemnia-core/tests/server.rs#L284) · [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) |
| `PR-OGOLNE-5` | zrealizowane | [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) · [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `PR-OGOLNE-6` | zrealizowane | [Testy poleceń, UUID i SHA-256 klienta](../../tools/mock-phone/tests/basics.rs) · [`CiemniaUploadsTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaUploadsTest.kt) |
| `PR-OGOLNE-7` | zrealizowane | [Testy poleceń, UUID i SHA-256 klienta](../../tools/mock-phone/tests/basics.rs) · [Kontrola klienta protokołu](#proba-tech-protocol) |
| `PR-OGOLNE-8` | zrealizowane | [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-OGOLNE-9` | zrealizowane | [`json_exact_limit_is_accepted_and_chunked_overflow_is_rejected`](../../desktop/ciemnia-core/tests/server.rs#L803) · [Testy modeli protokołu](../../desktop/ciemnia-core/tests/protocol_models.rs) |
| `PR-OGOLNE-10` | zrealizowane | [`private_ipv4_filter_and_qr_encoding_match_contract`](../../desktop/ciemnia-core/tests/server.rs#L679) |
| `PR-TLS-1` | zrealizowane | [Konfiguracja i dane Ciemni](../TESTY-DANYCH.md) · [Testy sesji parowania](../../desktop/ciemnia-core/tests/pairing.rs) |
| `PR-TLS-2` | zrealizowane | [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-TLS-3` | zrealizowane | [`version_and_authorization_apply_before_body_or_storage`](../../desktop/ciemnia-core/tests/server.rs#L284) · [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) |
| `PR-TLS-4` | zrealizowane | [`pairing_is_single_use_persists_only_hash_and_survives_restart`](../../desktop/ciemnia-core/tests/pairing.rs#L64) |
| `PR-TLS-5` | zrealizowane | [`replacement_requires_confirmation_and_revokes_previous_token_only_on_success`](../../desktop/ciemnia-core/tests/pairing.rs#L120) · [Lista T · 2](LOOP-1.md#odbior-t) |
| `PR-WYKRYWANIE-1` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) |
| `PR-WYKRYWANIE-2` | zrealizowane | [`paired_restart_listens_on_ipv4_wildcard_and_publishes_actual_port`](../../desktop/ciemnia-core/tests/server.rs#L1364) · [`CiemniaDiscoveryTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt) |
| `PR-WYKRYWANIE-3` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) |
| `PR-WYKRYWANIE-4` | zrealizowane | [`CiemniaDiscoveryTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt) |
| `PR-WYKRYWANIE-5` | zrealizowane | [`CiemniaDiscoveryTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt) · [Lista T · 4](LOOP-1.md#odbior-t) |
| `PR-WYKRYWANIE-6` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) · [`CiemniaDiscoveryTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt) |
| `PR-WYKRYWANIE-7` | odstępstwo | [`CiemniaDiscoveryTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt) · [Czas życia wykrywania](#proba-discovery-lifetime)<br>Android 13 może zakończyć pojedyncze rozwiązywanie po zatrzymaniu nasłuchu. [D-332](../DECISIONS.md#d-332--wykrywanie-na-wi-fi-i-próby-adresów-etap-t1). |
| `PR-PAROWANIE-1` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) |
| `PR-PAROWANIE-2` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) · [Testy sesji parowania](../../desktop/ciemnia-core/tests/pairing.rs) |
| `PR-PAROWANIE-3` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) · [`PairingCodeTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PairingCodeTest.kt) |
| `PR-PAROWANIE-4` | zrealizowane | [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) · [Okno parowania](../TESTY-PAROWANIA.md) |
| `PR-PAROWANIE-5` | zrealizowane | [Testy sesji parowania](../../desktop/ciemnia-core/tests/pairing.rs) · [Okno parowania](../TESTY-PAROWANIA.md) · [Powiadomienia Ciemni](../TESTY-POWIADOMIEN.md) |
| `PR-PAROWANIE-6` | zrealizowane | [Testy sesji parowania](../../desktop/ciemnia-core/tests/pairing.rs) · [Okno parowania](../TESTY-PAROWANIA.md) |
| `PR-PAROWANIE-7` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) · [Lista T · 1](LOOP-1.md#odbior-t) |
| `PR-PAROWANIE-8` | zrealizowane | [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) · [`delete_pairing_and_fifth_wrong_token_close_listener`](../../desktop/ciemnia-core/tests/server.rs#L341) · [Lista T · 4](LOOP-1.md#odbior-t) |
| `PR-WERSJA-1` | zrealizowane | [`PinnedCiemniaTransportTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt) |
| `PR-WERSJA-2` | zrealizowane | [`version_and_authorization_apply_before_body_or_storage`](../../desktop/ciemnia-core/tests/server.rs#L284) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-WERSJA-3` | zrealizowane | [Testy reguł wydania](../../tools/test-release.ps1) · [Lista W · 1](LOOP-1.md#odbior-w)<br>Zgodność wersji potwierdzają reguły wydania, a zalecenie aktualizacji obu aplikacji jest pozycją odbioru W. |
| `PR-TRANSFER-1` | zrealizowane | [Lista T · 5,7,9](LOOP-1.md#odbior-t) · [`two_streaming_uploads_run_together_and_third_or_same_file_is_rejected`](../../desktop/ciemnia-core/tests/server.rs#L741) |
| `PR-TRANSFER-2` | zrealizowane | [`CiemniaUploadsTest`](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaUploadsTest.kt) · [Kontrola klienta protokołu](#proba-tech-protocol) |
| `PR-TRANSFER-3` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-TRANSFER-4` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-TRANSFER-5` | zrealizowane | [Kontrola klienta protokołu](#proba-tech-protocol) |
| `PR-TRANSFER-6` | zrealizowane | [Wykrywanie i nasłuch](../TESTY-WYKRYWANIA.md) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) |
| `PR-TRANSFER-7` | zrealizowane | [Zapis plików w Ciemni](../TESTY-ZAPISU.md) |
| `PR-TRANSFER-8` | zrealizowane | [Dziennik odbiorów i mapa albumów](../TESTY-ODBIOROW.md) · [Zgodność protokołu](../TESTY-PROTOKOLU.md) · [Kontrola klienta protokołu](#proba-tech-protocol) |
| `PR-ZMIANY-1` | zrealizowane | [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) · [Testy modeli protokołu](../../desktop/ciemnia-core/tests/protocol_models.rs) · [Kontrola zmiany protokołu](#proba-protocol-change) |
| `PR-ZMIANY-2` | zrealizowane | [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) · [Kontrola zmiany protokołu](#proba-protocol-change) |
| `PR-ZMIANY-3` | zrealizowane | [Kontrola zmiany protokołu](#proba-protocol-change) |
| `PR-TEST-1` | zrealizowane | [Testy poleceń, UUID i SHA-256 klienta](../../tools/mock-phone/tests/basics.rs) · [Testy procesów klienta](../../tools/mock-phone/tests/e2e.rs) |
| `PR-TEST-2` | zrealizowane | [Testy przełączników odbiornika](../../tools/mock-ciemnia/tests/basics.rs) · [Testy odpowiedzi odbiornika](../../tools/mock-ciemnia/tests/e2e.rs) |
| `PR-TEST-3` | zrealizowane | [Zgodność protokołu](../TESTY-PROTOKOLU.md#pokrycie-pr-test-3) |

## Projekt interfejsu

[Specyfikacja](../DESIGN.md)

| Identyfikator | Stan | Test lub próba odbioru |
|---|---|---|
| `DS-KIERUNEK-1` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Przegląd wyglądu i ruchu](#proba-design-basics) |
| `DS-KIERUNEK-2` | zrealizowane | [Lista T · 12](LOOP-1.md#odbior-t) · [Lista W · 1](LOOP-1.md#odbior-w) |
| `DS-KIERUNEK-3` | zrealizowane | [Przegląd wyglądu i ruchu](#proba-design-basics) · [Lista C · 4](LOOP-1.md#odbior-c) |
| `DS-KIERUNEK-4` | zrealizowane | [Przegląd wyglądu i ruchu](#proba-design-basics) · [Lista D · 3](LOOP-1.md#odbior-d) |
| `DS-KIERUNEK-5` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Przegląd języka interfejsu](#proba-design-language) |
| `DS-MOTYW-1` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Lista C · 4](LOOP-1.md#odbior-c) |
| `DS-MOTYW-2` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Lista D · 2](LOOP-1.md#odbior-d) |
| `DS-MOTYW-3` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) |
| `DS-MOTYW-4` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Przegląd wyglądu i ruchu](#proba-design-basics) |
| `DS-KOLOR-1` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [`KliszaColorsTest`](../../android/core/designsystem/src/test/kotlin/pl/nightbosman/klisza/core/designsystem/KliszaColorsTest.kt) |
| `DS-TYPO-1` | zrealizowane | [`PlatformSmokeTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PlatformSmokeTest.kt) · [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) |
| `DS-TYPO-2` | zrealizowane | [`KliszaDesignTest`](../../android/core/designsystem/src/test/kotlin/pl/nightbosman/klisza/core/designsystem/KliszaDesignTest.kt) · [Przegląd wyglądu i ruchu](#proba-design-basics) |
| `DS-TYPO-3` | zrealizowane | [Znaczki i zaznaczanie](../TESTY-ZNACZKOW-I-ZAZNACZANIA.md) · [Okno parowania](../TESTY-PAROWANIA.md) · [Lista T · 12](LOOP-1.md#odbior-t) |
| `DS-TYPO-4` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [`PolishTypographyTest`](../../android/core/model/src/test/kotlin/pl/nightbosman/klisza/core/model/PolishTypographyTest.kt) |
| `DS-KSZTALT-1` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Nawigacja](../TESTY-NAWIGACJI.md) |
| `DS-ODSTEP-1` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) |
| `DS-ODSTEP-2` | zrealizowane | [Przegląd wyglądu i ruchu](#proba-design-basics) · [Testy Wstęgi](../TESTY-WSTEGI.md) |
| `DS-ODSTEP-3` | zrealizowane | [Przegląd wyglądu i ruchu](#proba-design-basics) · [`PhotosEmptyStateTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PhotosEmptyStateTest.kt) |
| `DS-IKONY-1` | zrealizowane | [Testy generatora Lucide](../../tools/lucide-gen/tests/generator.rs) · [`GeneratedIconsTest`](../../android/core/designsystem/src/test/kotlin/pl/nightbosman/klisza/core/designsystem/icons/GeneratedIconsTest.kt) |
| `DS-IKONY-2` | zrealizowane | [Automatyczna zgodność grafik](../../tools/verify-icons.ps1) · [Przegląd wyglądu i ruchu](#proba-design-basics) |
| `DS-IKONY-3` | zrealizowane | [Testy generatora Lucide](../../tools/lucide-gen/tests/generator.rs) · [Przegląd wyglądu i ruchu](#proba-design-basics) |
| `DS-RUCH-1` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) |
| `DS-RUCH-2` | zrealizowane | [Lista C · 2](LOOP-1.md#odbior-c) · [Lista D · 3,12](LOOP-1.md#odbior-d) · [Lista T · 12](LOOP-1.md#odbior-t) |
| `DS-RUCH-3` | zrealizowane | [Lista D · 3–4,11–12](LOOP-1.md#odbior-d) · [Lista T · 12](LOOP-1.md#odbior-t) · [Lista H · 8](LOOP-1.md#odbior-h) |
| `DS-EKRANY-1` | zrealizowane | [Nawigacja](../TESTY-NAWIGACJI.md) · [Lista T · 3](LOOP-1.md#odbior-t) |
| `DS-EKRANY-2` | zrealizowane | [Testy Wstęgi](../TESTY-WSTEGI.md) · [Lista C · 1–3](LOOP-1.md#odbior-c) |
| `DS-EKRANY-3` | zrealizowane | [Znaczki i zaznaczanie](../TESTY-ZNACZKOW-I-ZAZNACZANIA.md) · [Lista C · 5](LOOP-1.md#odbior-c) |
| `DS-EKRANY-4` | zrealizowane | [Znaczki i zaznaczanie](../TESTY-ZNACZKOW-I-ZAZNACZANIA.md) · [Lista D · 12](LOOP-1.md#odbior-d) |
| `DS-EKRANY-5` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista E · 1](LOOP-1.md#odbior-e) |
| `DS-EKRANY-6` | odstępstwo | [Lista D · 1–8,10,12](LOOP-1.md#odbior-d)<br>Tło aktywnej ikonki dźwięku ma krycie 42% przy wymaganych 40%. Krycie 65% dotyczy stanu bez ścieżki. Test potwierdza kontrast co najmniej 3:1. [D-275](../DECISIONS.md#d-275--wyciszenie-globalne-i-pozycja-wersji-filmu-etap-d2--część-12). |
| `DS-EKRANY-7` | zrealizowane | [Testy i odbiór Albumów](../TESTY-ZAKLADKI-ALBUMY.md) · [Lista D · 11](LOOP-1.md#odbior-d) · [Lista T · 6,17](LOOP-1.md#odbior-t) |
| `DS-EKRANY-8` | zrealizowane | [Pierwsze uruchomienie](../TESTY-PIERWSZEGO-URUCHOMIENIA.md) · [Lista B · 1–3](LOOP-1.md#odbior-b) |
| `DS-EKRANY-9` | zrealizowane | [Lista T · 12–15](LOOP-1.md#odbior-t) |
| `DS-EKRANY-10` | zrealizowane | [Lista G · 3–5](LOOP-1.md#odbior-g) · [Lista H · 4–8](LOOP-1.md#odbior-h) · [Lista F · 6](LOOP-1.md#odbior-f) |
| `DS-EKRANY-11` | zrealizowane | [`PhotosEmptyStateTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PhotosEmptyStateTest.kt) · [Przegląd wyglądu i ruchu](#proba-design-basics) |
| `DS-JEZYK-1` | zrealizowane | [Przegląd języka interfejsu](#proba-design-language) |
| `DS-JEZYK-2` | zrealizowane | [Przegląd języka interfejsu](#proba-design-language) · [Lista E · 2](LOOP-1.md#odbior-e) · [Lista T · 5,10](LOOP-1.md#odbior-t) |
| `DS-JEZYK-3` | zrealizowane | [Lista T · 14–15](LOOP-1.md#odbior-t) · [Przegląd języka interfejsu](#proba-design-language) |
| `DS-JEZYK-4` | zrealizowane | [Przegląd języka interfejsu](#proba-design-language) · [`PhotosEmptyStateTest`](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PhotosEmptyStateTest.kt) |
| `DS-JEZYK-5` | zrealizowane | [Przegląd języka interfejsu](#proba-design-language) |
| `DS-JEZYK-6` | zrealizowane | [Przegląd języka interfejsu](#proba-design-language) |
| `DS-DOSTEP-1` | zrealizowane | [`KliszaColorsTest`](../../android/core/designsystem/src/test/kotlin/pl/nightbosman/klisza/core/designsystem/KliszaColorsTest.kt) · [Lista C · 5](LOOP-1.md#odbior-c) |
| `DS-DOSTEP-2` | zrealizowane | [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md) · [Nawigacja](../TESTY-NAWIGACJI.md) |
| `DS-DOSTEP-3` | zrealizowane | [Lista D · 2,6,11](LOOP-1.md#odbior-d) · [Lista T · 12,17](LOOP-1.md#odbior-t) · [Lista H · 8](LOOP-1.md#odbior-h) |
| `DS-DOSTEP-4` | zrealizowane | [Lista D · 2,4,6,11–12](LOOP-1.md#odbior-d) · [Lista T · 12,17](LOOP-1.md#odbior-t) · [Lista H · 8](LOOP-1.md#odbior-h) |
| `DS-GRAFIKA-1` | zrealizowane | [Automatyczna zgodność grafik](../../tools/verify-icons.ps1) · [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) |
| `DS-GRAFIKA-2` | zrealizowane | [Automatyczna zgodność grafik](../../tools/verify-icons.ps1) · [Lista R · 5](LOOP-1.md#odbior-r) |
| `DS-GRAFIKA-3` | zrealizowane | [Odbiór obrazu z README](../../README.md#ustawienia-githuba-dla-właściciela) · [Lista W · 3](LOOP-1.md#odbior-w) |
| `DS-WINDOWS-1` | zrealizowane | [Zasobnik Ciemni](../TESTY-ZASOBNIKA.md) · [Lista R · 3,12](LOOP-1.md#odbior-r) |
| `DS-WINDOWS-2` | zrealizowane | [Okno parowania](../TESTY-PAROWANIA.md) · [Lista R · 11](LOOP-1.md#odbior-r) |
| `DS-WINDOWS-3` | zrealizowane | [Powiadomienia Ciemni](../TESTY-POWIADOMIEN.md) |

## Próby uzupełniające

Poniższe pozycje doprecyzowują dowód dla wskazanych wierszy. Ręczne próby odbioru są zadaniami właściciela, a przeglądy techniczne i powtórzenia pomiarów należą do agenta.

### Odbiór ręczny

- <a name="proba-album-targets"></a> **Ograniczenia celów albumu.** Otwórz „Dodaj do albumu” z bieżącego albumu. Sprawdź jego blokadę, brak kolekcji wirtualnych, widoczność ukrytych zależnie od ustawienia, dostępność Prywatnych bez uwierzytelnienia i pojawienie się wyszukiwarki dopiero powyżej 20 albumów.
- <a name="proba-windows-versions"></a> **Próba zgodności Windows.** Na Windows 10 22H2 i Windows 11 x64 uruchom wydanie, otwórz menu w zasobniku i sprawdź przyjęcie pliku demonstracyjnego po parowaniu. [Lista R](LOOP-1.md#odbior-r)
- <a name="proba-smartscreen"></a> **Odbiór instrukcji SmartScreen.** W instrukcji pobierania Ciemni znajdź opis ostrzeżenia i czynności, gdy Windows pozwala uruchomić plik. [Instalacja Ciemni](../../README.md#ciemnia-z-wydania-github)
- <a name="proba-tray-readme"></a> **Odbiór instrukcji zasobnika.** Na Windows 11 rozwiń ukryte ikony, przeciągnij ikonę Ciemni obok zegara i otwórz jej menu. [Instrukcja zasobnika](../../README.md#pierwsze-uruchomienie-i-parowanie)
- <a name="proba-design-basics"></a> **Przegląd wyglądu i ruchu.** W Zdjęciach, Albumach, pierwszym uruchomieniu, pustych widokach i Centrum porównaj jasny i ciemny motyw oraz układ sekcji. Sprawdź wyrównanie i wysokości nagłówków dnia oraz miesiąca, położenie nagłówków i czytelność stanów. Obejrzyj zestaw ikon akcji, także wyjątki ze specyfikacji. Dotknij karty lub uruchom gest, a potem zostaw ekran w spoczynku i sprawdź, czy poza celowym wskaźnikiem pracy ruch ustaje. [System projektowy](../TESTY-SYSTEMU-PROJEKTOWEGO.md#polecenia-i-odbiór-właściciela)
- <a name="proba-design-language"></a> **Przegląd języka interfejsu.** Przejdź przez pierwszy start, „Dodaj do albumu”, Kosz i błąd transferu. Sprawdź jednolite nazwy akcji, czynny język, sposób zwracania się do użytkownika, rady przy błędach, teksty pustych widoków i najwyżej dwa separatory „·” w krótkiej linii stanu. [Zasady języka](../DESIGN.md#11-język-interfejsu)

### Kontrole techniczne i pominięte próby

- <a name="proba-tech-android"></a> **Kontrola Androida.** Sprawdź polską konfigurację zasobów, odczyt napisów z zasobów, formatowanie `pl-PL` i wyniki linta. Na API 33 sprawdź wejście i Wstecz, a na API 37 dodatkowo odmowę i udzielenie zgody na sieć lokalną oraz animację Wstecz. W parowaniu sprawdź, że odczyt trwałych danych odzyskuje token po restarcie i zapis zawiera zaszyfrowany token. W ścieżce kafelka prześledź wątki zapytań i dekodowania, wielkość zlecenia miniatury i stały klucz elementu. [Konfiguracja Androida](../../android/app/build.gradle.kts) · [Testy formatowania](../../android/core/model/src/test/kotlin/pl/nightbosman/klisza/core/model/PolishFormatsTest.kt) · [Weryfikacja siatki](../TESTY-SIATKI.md)
- <a name="proba-artifact-android"></a> **Kontrola APK.** Odczytaj z APK nazwę i identyfikator Kliszy oraz poziomy SDK, sprawdź obecność profilu startowego i zweryfikuj podpis. Osobny identyfikator debug sprawdza próba urządzenia. [Kontrole APK w CI](../../.github/workflows/ci.yml) · [Próby platformy](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/PlatformSmokeTest.kt)
- <a name="proba-kl-unit"></a> **Zakres testów jednostkowych Kliszy.** Porównaj zakres jednostkowy z listą w specyfikacji. Daty, nazwy, miesiące i sortowanie są w testach modelu, retencja i ponowienia w testach aplikacji, a parser kodu i mapowanie błędów w testach transferu. Trwałe przejścia Kolejki i część decyzji o usuwaniu są sprawdzane również z rzeczywistym Room i plikami w instrumentacji. [Testy modelu](../../android/core/model/src/test) · [Testy aplikacji](../../android/app/src/test) · [Testy transferu](../../android/core/transfer/src/test) · [Testy operacji na plikach](../../android/app/src/androidTest/kotlin/pl/nightbosman/klisza/AlbumTransfersTest.kt)
- <a name="proba-sd"></a> **Próba karty SD.** Referencyjny POCO nie ma karty SD. Przeniesienie między wolumenami pozostało niewykonane. Na urządzeniu z kartą można uruchomić regresję z `-IncludeRemovableStorage` i sprawdzić zachowanie bajtów, metadanych i wpisów Kosza oraz import elementów z karty do Prywatnych. [Skrypt regresji urządzenia](../../tools/test-android-device.ps1)
- <a name="proba-emulator"></a> **Regresja galerii na emulatorze.** Uruchom instrumentację z `demo-media` dla synchronizacji, kopiowania i przenoszenia z Cofnij, odtworzenia Kosza z manifestu, sprzątania pustego folderu oraz izolacji Prywatnych. W pętli udokumentowano wykonanie tych obszarów na POCO. Zestaw emulatora T7 dotyczył transferu. [Instrumentacja galerii](../../android/app/src/androidTest) · [Wynik emulatora T7](../TESTY-PROTOKOLU.md#klisza-na-emulatorze-t7)
- <a name="proba-real-gallery"></a> **Scenariusze rzeczywistej galerii.** Zestaw pomiarów tylko do odczytu obejmuje gotowość siatki, przewijanie Wstęgi i przejścia Przeglądarki. Dla szczypania i przewijania albumu raporty podają wyniki na danych demonstracyjnych. [Scenariusze i wyniki](#pomiary-kliszy)
- <a name="proba-frame-log"></a> **Ostrzeżenie o klatkach.** Po spowolnionej klatce w wariancie testowym odczytaj zagregowane ostrzeżenie z tagu `KliszaJank`. Sprawdź zatrzymanie śledzenia po przejściu do tła. [Diagnostyka klatek](../TESTY-WYDAJNOSCI-SIATKI.md#diagnostyka)
- <a name="proba-measurement-history"></a> **Historia pomiarów.** Wyniki C7 i D7 są w planie i dzienniku decyzji. Odpowiadające wpisy w STATUS.md można sprawdzić w historii przez `git log -G 'C7|D7' -- STATUS.md`. [Plan pętli](LOOP-1.md)
- <a name="proba-release-profile"></a> **Profil release Ciemni.** Porównaj opcje optymalizacji, LTO, usuwania symboli i strategię paniki z D-072 oraz odczytaj importy w zbudowanym EXE. [Profil Cargo](../../Cargo.toml) · [Kontrole PE](../../tools/verify-rust.ps1)
- <a name="proba-tech-protocol"></a> **Kontrola klienta protokołu.** W deklaracjach Paczki i pliku sprawdź źródło UUID v4, zapis SHA-256 małymi znakami, rozmiar i czas modyfikacji pliku oraz oba sprawdzenia aktualności źródła. Sprawdź 5 s na połączenie, 30 s dla zwykłego odczytu i 120 s dla zgłoszenia lub zatwierdzenia. Prześledź `finish` po wysłaniu Paczki z częścią zakończoną błędem oraz przy przerwaniu połączenia. [Klient transferu](../../android/core/transfer/src/main) · [Kolejka Kliszy](../../android/app/src/main/kotlin/pl/nightbosman/klisza/ciemnia/CiemniaQueueSender.kt)
- <a name="proba-discovery-lifetime"></a> **Czas życia wykrywania.** Na Androidzie 13 ze sparowaną Ciemnią sprawdź wykrywanie na pierwszym planie, po wyjściu z oczekującą Paczką oraz po wyjściu z pustą Kolejką. Odczytaj zatrzymanie subskrypcji i ewentualne zakończenie jednego odczytu rozpoczętego przed opuszczeniem aplikacji. [Testy wykrywania Kliszy](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/CiemniaDiscoveryTest.kt)
- <a name="proba-protocol-change"></a> **Kontrola zmiany protokołu.** Przy zmianie oceń zgodność ze starszą stroną, sprawdź wersję na obu końcach, wpis w dzienniku decyzji i wspólny commit specyfikacji z odpowiednim kodem obu stron. Potwierdź zachowanie klienta przy niezgodnej wersji. [Zasady zmian](../PROTOCOL.md#11-zmiany-protokołu) · [Testy kontraktu](../../desktop/ciemnia-core/tests/protocol_contract.rs) · [Testy klienta TLS](../../android/core/transfer/src/test/kotlin/pl/nightbosman/klisza/core/transfer/PinnedCiemniaTransportTest.kt)

## Zbiorcze wyniki pomiarów

### Pomiary Kliszy

POCO X3 Pro, Android 13 i MIUI 14. Serie syntetyczne używały wariantu release z indeksami danych demonstracyjnych. Wyniki z rzeczywistej galerii pochodzą z podpisanego wydania i operacji tylko do odczytu.

| Scenariusz | Udokumentowany wynik | Ocena i źródło |
|---|---|---|
| Gotowość siatki, 10 000 elementów, 60 Hz | Mediana 626,24 ms przy `speed-profile` i 671,35 ms przy późniejszym `verify` | Cel ≤400 ms nieosiągnięty. [C7, seria syntetyczna](../TESTY-WYDAJNOSCI-SIATKI.md#ponowna-seria-syntetyczna-2026-11-19) |
| Gotowość siatki w rzeczywistej galerii, po aktywacji profilu | Mediana 942 ms przy 60 Hz i 897 ms przy 120 Hz | Pomiar uzupełniający czasu startu. [C7, rzeczywista galeria](../TESTY-WYDAJNOSCI-SIATKI.md#rzeczywista-galeria-po-aktualizacji-2026-11-19) |
| Przewijanie Wstęgi, 10 000 elementów, 60 Hz | Sam czas CPU >8,3 ms w 10,98% klatek przy 4 kolumnach i w 100% przy 12 | Cel <1% nieosiągnięty. [C7, seria syntetyczna](../TESTY-WYDAJNOSCI-SIATKI.md#ponowna-seria-syntetyczna-2026-11-19) |
| Przewijanie Wstęgi w rzeczywistej galerii przy 120 Hz | Pełne klatki >8,3 ms w 42,46% przy 4 kolumnach i w 100% przy 12 | Cel <1% nieosiągnięty. [C7, rzeczywista galeria](../TESTY-WYDAJNOSCI-SIATKI.md#rzeczywista-galeria-po-aktualizacji-2026-11-19) |
| Szczypanie 4/8/12/8/4 i uchwyt, seria C7 po poprawkach | CPU >8,3 ms w 75,57% klatek szczypania i 97,51% klatek uchwytu 12 kolumn. Dla uchwytu 4 kolumn brak końcowej serii trzech prób. | Wyniki diagnostyczne. [C7, seria syntetyczna](../TESTY-WYDAJNOSCI-SIATKI.md#ponowna-seria-syntetyczna-2026-11-19) |
| Otwarcie i zamknięcie Przeglądarki, 60 Hz | W każdej z trzech prób ruch rozpoczął się w trzeciej klatce. Mediana od akcji do ruchu to 62,90 ms przy otwarciu i 53,79 ms przy zamknięciu. | Cel pierwszej klatki z ruchem przy otwarciu nieosiągnięty. [D7](../TESTY-WYDAJNOSCI-PRZEGLADARKI.md#wynik-na-poco-x3-pro-2026-11-23) |
| Przewijanie Albumu przy 120 Hz, 3 próby | P95 CPU 10,44 ms. Sam CPU >8,3 ms w 11,11% klatek. Po terminie systemowym 4,03% klatek. | Budżet D-034 przekroczony. [E1](../TESTY-ZAKLADKI-ALBUMY.md#wynik-na-poco-x3-pro-2026-11-23) |

Czas CPU, pełny czas klatki i odsetek klatek po terminie systemowym mierzą różne zdarzenia. Serie z różnymi filtrami ART, stanami galerii i częstotliwościami odświeżania opisują warunki każdej próby. Podsumowanie C7 zawiera też kwantyle i wyniki przed zmianami. [Pełny raport C7](../TESTY-WYDAJNOSCI-SIATKI.md)

### Pomiary Ciemni

Natywny release na komputerze właściciela w R10. Pomiar pamięci obejmuje historię 100 000 odbiorów i działającą ikonę w zasobniku, zgodnie z D-190.

| Scenariusz | Udokumentowany wynik | Ocena i źródło |
|---|---|---|
| Spoczynek przez 600,004 s po transferze | Szczyt zestawu roboczego 14 245 888 B, średnie CPU 0,000000% jednego rdzenia, 594 próbki | W progach 15 MB i <0,1%. [R10, wyniki końcowe](../TESTY-ZASOBOW.md#jedyny-transfer-i-pełny-spoczynek) |
| Pamięć podczas pomiaru transferu przez 90,007 s | Szczyt 17 469 440 B, 785 próbek | W progu 50 MB. [R10, wyniki końcowe](../TESTY-ZASOBOW.md#jedyny-transfer-i-pełny-spoczynek) |
| Trzy zapisy 1 GiB po pętli zwrotnej z TLS na SSD i obliczaniem SHA-256 | Strumień 318,464 / 313,278 / 302,470 MB/s. Cała operacja z trwałym potwierdzeniem 102,596 / 107,561 / 122,910 MB/s. Długość i niezależnie liczony skrót zgodne w każdej próbie. | Próg 200 MB/s zaliczony dla strumienia według D-171. [R10, seria szybkości](../TESTY-ZASOBOW.md#r10--część-23--szybkość-zaliczona-2026-10-13) |
| `ciemnia.exe` z R10 | 2 782 720 B | W limicie 10 000 000 B. [R10, wyniki końcowe](../TESTY-ZASOBOW.md#jedyny-transfer-i-pełny-spoczynek) |

### Zgodność transferu i próba w sieci lokalnej

| Próba | Udokumentowany wynik | Źródło |
|---|---|---|
| Klient Kliszy na emulatorze i `mock-ciemnia` | 14 z 14 scenariuszy zgodności. Wstrzymanie odbierania wykonano w osobnym przebiegu. | [T7, emulator](../TESTY-PROTOKOLU.md#klisza-na-emulatorze-t7) |
| POCO i natywna Ciemnia przez Wi-Fi, obie aplikacje 0.10.0 | 3 elementy, 524 409 B, 466 ms, 1,125 MB/s dla tej Paczki. 3 zgodne SHA-256, 3 znaczniki „Na PC”, 0 błędów. | [T7, próba referencyjna](../TESTY-PROTOKOLU.md#próba-poco-i-ciemni-na-windows-t7) |

W2 zebrał wyniki z wcześniejszych etapów w warunkach opisanych przy każdej próbie. **CI pominięte: tylko dokumentacja.**
