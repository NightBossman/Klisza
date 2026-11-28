# Dane demonstracyjne

`cargo run -q --locked -p demo-media` tworzy 87 plików w ignorowanym `local/demo-media/`. Inny katalog wybiera `--output KATALOG`. Katalog docelowy nie może istnieć; generator odmawia nadpisania, także gdy jest pusty. Po błędzie może pozostać częściowy zestaw, który trzeba usunąć przed kolejnym uruchomieniem.

Zestaw zawiera autorskie, rysowane algorytmicznie krajobrazy: JPEG, PNG, WebP, BMP i trzyklatkowy GIF. Filmy MP4 (H.264/AAC, 320×180, 2 s) i WebM (VP9 bez dźwięku, 180×320, 1 s) pokazują syntetyczny wzorzec. Żaden plik nie pochodzi z galerii właściciela. Generator działa offline, bez FFmpeg.

`manifest.json` ma wersję schematu 1, stabilne identyfikatory, względne ścieżki, SHA-256, rozmiary i oczekiwane metadane. Wymiary opisują zakodowany obraz przed obrotem EXIF; `orientation` jest osobnym polem. Nazwy i EXIF reprezentują różne daty, a czas modyfikacji jest stały. Manifest nie udaje odpowiedzi MediaStore: jej generacje i właściciel aplikacji zostaną podstawione przez testy synchronizacji.

## Pokrycie

| Wymaganie / scenariusz | Dane i kontrola |
|---|---|
| KL-TEST-4: formaty, wymiary, daty, EXIF i jego brak | 7 formatów; test dekoduje każdy obraz, porównuje wymiary, EXIF, rozmiar, SHA-256 i czas modyfikacji. Filmy sprawdzane przez FFprobe/FFmpeg i dekoder Androida. |
| KL-DANE-1: wszystkie wzorce nazw | Screenshot, IMG_, VID_, IMG-…-WA, VID-…-WA, Screenrecorder; test wymaga osobnych scenariuszy w manifeście. Weryfikacja parserów należy do B6. |
| KL-TEST-4: Sprzątacz | Ciemny, rozmazany i malutki obraz; identyczna kopia, przekompresowana i pomniejszona. Progi detekcji oraz sposób pomiaru są w D-325–326. |
| KL-TEST-4 / D-058: pamięć podręczna gry | 64 PNG/WebP bez EXIF w Android/media/pl.klisza.demo.game/cache, nazwy szesnastkowe, boki 32/64/128/256 px i małe, zbliżone rozmiary. Test wymaga tych cech; kategorię GAME właściciela pliku podstawia test B5/E3. |
| Przypadki B6 | Obrót EXIF 6, daty 1970/1980/2099, noc 25.10.2026, WebP z rozszerzeniem .jpg. |
| Powtarzalność i ochrona plików | Drugi zestaw ma identyczny manifest/skróty; próba nadpisania oraz błędne opcje CLI są odrzucane. |

Nie importuj całego zestawu do galerii telefonu właściciela. Testy używają prywatnej pamięci osobnej aplikacji testowej albo emulatora. Duże wyniki generatora po weryfikacji są usuwane z `local/`. W repozytorium pozostają kod i wzorce mediów.

Po zmianie zestawu Sprzątacza wygeneruj nowy korpus i skopiuj jego katalog `Pictures/Cleaner/` do `fixtures/cleaner/`. Test generatora porównuje bajty wzorców z nowym korpusem. Android pakuje te wzorce wyłącznie do APK testów instrumentacyjnych.

## Źródło benchmarkowe Androida

`SyntheticMediaSource.create(context)` jest funkcją zawieszaną w core:media. Przygotowuje na Dispatchers.IO prywatny `filesDir/synthetic-media-v1/` i zwraca leniwy katalog 10 000 elementów. Każdy ma stałe ID, osobną ścieżkę i URI z `source.uri(item)`. 9000 obrazów PNG ma wymiary 480×320, 320×480 albo 512×512; 1000 filmów używa obu wzorców. 64 wzorce PNG ograniczają koszt rysowania, ale pliki i URI elementów pozostają osobne. Nie ma zapisu do MediaStore ani publicznych folderów. D-201 opisuje ten wybór.

Warianty benchmarkRelease i nonMinifiedRelease (pakiet `.benchmark`) przygotowują źródło przy starcie w BenchmarkMediaSetup i udostępniają `source` jako StateFlow. Pierwsze przygotowanie jest asynchroniczne; późniejsze starty używają istniejących plików. Pomiary galerii w C/D przygotują dane przed właściwymi iteracjami. Zwykły release nie zawiera kodu źródła ani filmów; debug udostępnia źródło testom instrumentacyjnym i nie uruchamia go sam. Fabryka odrzuca pakiet aplikacji właściciela. B4/C3 podłączą źródło do indeksu i siatki.

Cztery testy JVM sprawdzają pełne 10 000 rekordów, unikalne klucze/ścieżki, stabilne daty, proporcje mediów, wymiary i granice listy. `SyntheticMediaSourceTest` w app sprawdza prywatny katalog, 10 000 plików/URI, dekodowanie 66 reprezentatywnych mediów i ponowne użycie plików. JVM: `./gradlew -q --console=plain :core:model:test`. Wszystkie 4 testy instrumentacyjne przeszły na telefonie po instalacji przez adb --no-streaming i aktywowaniu ekranu testów Compose przez identyczną intencję MAIN/LAUNCHER. Powtarzalna procedura: zbuduj `:app:assembleDebug :app:assembleDebugAndroidTest`, potem z katalogu głównego uruchom `./tools/test-android-device.ps1`. Skrypt domyślnie używa zgodnych z buildem pakietów już obecnych na telefonie. Jeśli potrzebna jest instalacja, uzgodnij moment dwóch potwierdzeń z właścicielem i dopiero użyj `-InstallApks`; bez automatycznych ponowień (D-258). Właściciel potwierdził włączone opcje USB; poprzedni INSTALL_FAILED_USER_RESTRICTED nie był dowodem ich wyłączenia (D-202).

## Wzorce filmów

`generate-video.ps1` odtwarza pliki w `fixtures/` wyłącznie przypiętym FFmpeg `N-111584-ga4e616824b-20230722` (rewizja a4e616824b), zapisanym w metadata Cargo.toml. Wzorce są wygenerowanymi plikami: zmieniaj je przez ten skrypt. Parametry jednego wątku, bitexact i usunięcie metadanych środowiska zapewniają powtarzalność przy tej samej wersji kodeków. FFmpeg jest narzędziem autorowania; nie trafia do aplikacji ani binarki generatora. Testy protokołu nadal używają osobnych, celowo niepełnych buforów z `fixtures/*.rs`.

W MP4 obraz trwa 2 s, a syntetyczny ton 1,8 s. Krótszy dźwięk zachowuje odczyt 2000 ms także w MediaMetadataRetriever na referencji; ton przez pełne 2 s dawał tam 2023 ms przez dopełnienie AAC. W testach zmiana filmu wymaga wyczyszczenia wyłącznie poprzednich danych aplikacji debug albo nowej wersji katalogu syntetycznego, ponieważ źródło zachowuje gotowe pliki.

Z tego samego MP4 skrypt generuje trzy pliki w `fixtures/viewer/` dla testów Przeglądarki D1. GIF i animowany WebP mają po trzy klatki i skończone odtwarzanie w pliku. JPEG 8 000 × 6 400 px służy do sprawdzenia podpróbkowania i orientacji. Te trzy pliki są pakowane wyłącznie w APK testów instrumentacyjnych.
