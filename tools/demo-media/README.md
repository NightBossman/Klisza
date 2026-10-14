# Dane demonstracyjne

`cargo run -q --locked -p demo-media` tworzy 87 plików w ignorowanym `local/demo-media/`. Inny katalog wybiera `--output KATALOG`. Katalog docelowy nie może istnieć; generator odmawia nadpisania, także gdy jest pusty. Po błędzie może pozostać częściowy zestaw, który trzeba usunąć przed kolejnym uruchomieniem.

Zestaw zawiera autorskie, rysowane algorytmicznie krajobrazy: JPEG, PNG, WebP, BMP i trzyklatkowy GIF. Filmy MP4 (H.264/AAC, 320×180, 2 s) i WebM (VP9 bez dźwięku, 180×320, 1 s) pokazują syntetyczny wzorzec. Żaden plik nie pochodzi z galerii właściciela. Generator działa offline, bez FFmpeg.

`manifest.json` ma wersję schematu 1, stabilne identyfikatory, względne ścieżki, SHA-256, rozmiary i oczekiwane metadane. Wymiary opisują zakodowany obraz przed obrotem EXIF; `orientation` jest osobnym polem. Nazwy i EXIF reprezentują różne daty, a czas modyfikacji jest stały. Manifest nie udaje odpowiedzi MediaStore: jej generacje i właściciel aplikacji zostaną podstawione przez testy synchronizacji.

## Pokrycie

| Wymaganie / scenariusz | Dane i kontrola |
|---|---|
| KL-TEST-4: formaty, wymiary, daty, EXIF i jego brak | 7 formatów; test dekoduje każdy obraz, porównuje wymiary, EXIF, rozmiar, SHA-256 i czas modyfikacji. Filmy sprawdzane przez FFprobe/FFmpeg i dekoder Androida. |
| KL-DANE-1: wszystkie wzorce nazw | Screenshot, IMG_, VID_, IMG-…-WA, VID-…-WA, Screenrecorder; test wymaga osobnych scenariuszy w manifeście. Weryfikacja parserów należy do B6. |
| KL-TEST-4: Sprzątacz | Ciemny, rozmazany i malutki obraz; identyczna kopia, przekompresowana i pomniejszona. Progi detekcji ustali H1. |
| KL-TEST-4 / D-058: pamięć podręczna gry | 64 PNG/WebP bez EXIF w Android/media/pl.klisza.demo.game/cache, nazwy szesnastkowe, boki 32/64/128/256 px i małe, zbliżone rozmiary. Test wymaga tych cech; kategorię GAME właściciela pliku podstawia test B5/E3. |
| Przypadki B6 | Obrót EXIF 6, daty 1970/1980/2099, noc 25.10.2026, WebP z rozszerzeniem .jpg. |
| Powtarzalność i ochrona plików | Drugi zestaw ma identyczny manifest/skróty; próba nadpisania oraz błędne opcje CLI są odrzucane. |

Nie importuj całego zestawu do galerii telefonu właściciela. Testy używają prywatnej pamięci osobnej aplikacji testowej albo emulatora. Duże wyniki generatora po weryfikacji są usuwane z `local/`; w repozytorium pozostają kod i dwa małe wzorce filmów.

## Wzorce filmów

`generate-video.ps1` odtwarza pliki w `fixtures/` wyłącznie przypiętym FFmpeg `N-111584-ga4e616824b-20230722` (rewizja a4e616824b), zapisanym w metadata Cargo.toml. Wzorce są wygenerowanymi plikami: zmieniaj je przez ten skrypt. Parametry jednego wątku, bitexact i usunięcie metadanych środowiska zapewniają powtarzalność przy tej samej wersji kodeków. FFmpeg jest narzędziem autorowania; nie trafia do aplikacji ani binarki generatora. Testy protokołu nadal używają osobnych, celowo niepełnych buforów z `fixtures/*.rs`.
