# Zakładka Albumy i arkusz Dodaj do albumu

| Wymaganie | Sprawdzenie |
|---|---|
| KL-ALBUMY-1, DS-EKRANY-5 | Otwórz Albumy. Kolejność kolekcji to Ulubione, Filmy, Zrzuty ekranu, Kosz i Prywatne. Przewiń rząd w bok. Sprawdź sekcje Aparat, Moje albumy i Pozostałe, okładki, liczniki oraz samą kłódkę w Prywatnych. Sugestia ukrycia dochodzi w E4. |
| KL-ALBUMY-2 | W menu Albumów oraz w Ustawieniach → Wygląd sprawdź układ dwóch lub trzech kolumn i listę. Przełącz sortowanie według ostatniego elementu, nazwy i liczby elementów. Zakończ i otwórz aplikację ponownie, aby sprawdzić zapis. Testy sprawdzają zapis preferencji, wybór zapisanej okładki i zastąpienie jej po utracie widoczności. |
| KL-ALBUMY-3, D-060 | Testy sprawdzają trzy ścieżki zrzutów i nagrań, filtr źródła, zakres Ulubionych i Filmów oraz pomijanie prywatnych elementów. Kosz i Prywatne prowadzą do stanów pustych do F2 i E5. |
| KL-ALBUMY-4 | Testy sprawdzają osobne sortowanie albumu i zakres stron Przeglądarki. W albumie ustaw sortowanie według daty i przełącz gęstość 4/8/12. Sprawdź nagłówki, Wstecz do siatki, a następnie do tej samej pozycji katalogu. W albumie klasy Nieznany sprawdź oznaczenie i cofnięcie. |
| DS-DOSTEP-1 do DS-DOSTEP-4, DS-RUCH-3 | Powtórz przejścia w obu motywach, z tekstem 200%, czytnikiem ekranu i wyłączonymi animacjami. Sprawdź odczyt nazwy i liczby elementów, podpisy kolekcji, stan filtra źródła i cele dotyku. |

## Dodaj do albumu — E2 · część 1/3

| Wymaganie | Sprawdzenie |
|---|---|
| KL-DODAJ-1, DS-EKRANY-7 | Otwórz „Dodaj do albumu” z Opcji Przeglądarki i z zaznaczenia co najmniej czterech elementów. Sprawdź stos do trzech miniatur, plakietkę liczby i łączny rozmiar. Przytrzymaj długą nazwę folderu, żeby odczytać ją w całości. |
| KL-DODAJ-1, KL-DODAJ-2 | Sprawdź Kolekcje, Moje albumy i Pozostałe foldery. „Pokaż wszystkie foldery” odsłania klasę Aplikacji. Wspólny folder zaznaczenia ma dopisek „bieżący”, także z Przeglądarki otwartej ze Zdjęć. Sprawdź wyszukiwanie po nazwie przy ponad 20 albumach i kłódkę Prywatnych. |
| KL-DODAJ-3 | Zaznacz element z Ulubionych oraz drugi bez znacznika. Wybierz Ulubione w arkuszu. Pasek podaje liczbę nowych znaczników. „Cofnij” usuwa znacznik drugiego elementu i zostawia pierwszy. Po ponownym otwarciu arkusza Ulubione pojawiają się w „Ostatnio używane”. |
| DS-DOSTEP-1 do DS-DOSTEP-4, DS-RUCH-3 | Obejrzyj arkusz w obu motywach, z tekstem 200%, czytnikiem ekranu i wyłączonymi animacjami. Sprawdź widoczność liczby, odczyt nazwy i dopisku „bieżący”, wyszukiwanie oraz dostępność akcji „Cofnij”. |

Zapis do Prywatnych dochodzi w E5.

## Przenoszenie i kopiowanie — E2 · część 2/3

Do prób użyj zdjęć i filmów z `tools/demo-media` w dwóch osobnych folderach testowych. Na karcie SD użyj osobnego folderu.

| Wymaganie | Próba |
|---|---|
| KL-DODAJ-4 | W zaznaczeniu i w Opcjach Przeglądarki wybierz „Dodaj do albumu” i inny folder. Sprawdź nazwę celu, liczbę elementów, akcje „Przenieś”, „Kopiuj” i „Anuluj”. Anuluj i sprawdź zawartość obu folderów. |
| KL-DODAJ-4, KL-ORG-2 | W celu umieść duplikat pod inną nazwą i różny plik o nazwie wybranego elementu. Okienko ma policzyć duplikat. Kopiowanie ma pominąć duplikat, dodać pozostały element z sufiksem ` (2)` i zachować oba wcześniejsze pliki. Powtórz wybór i sprawdź ponowne wykrycie kopii. |
| KL-DODAJ-4 | Sprawdź rozmiar kopii i wolne miejsce. Na karcie SD z wolnym miejscem mniejszym niż rozmiar wybranego filmu sprawdź nieaktywne przyciski kopiowania i przenoszenia oraz komunikat o braku miejsca. |
| KL-DODAJ-6 | Dodaj testowy element do Ulubionych, przenieś go w pamięci telefonu, a potem między pamięcią telefonu i kartą SD. Sprawdź album, datę, otwarcie elementu i obecność w Ulubionych. Gdy Android wyświetli prośbę o zapis, sprawdź także odmowę. |
| DS-EKRANY-7, DS-DOSTEP-1 do DS-DOSTEP-4, DS-RUCH-3 | Obejrzyj okienko w obu motywach, z tekstem 200%, czytnikiem ekranu i wyłączonymi animacjami. Sprawdź odczyt nazwy albumu, ilości miejsca, komunikatu o duplikatach i nieaktywnej akcji. |

`AlbumTransferPlanTest` sprawdza numery nazw, duplikaty i obliczenia miejsca. `AlbumTransfersTest` zapisuje dane demonstracyjne przez MediaStore, sprawdza bajty, datę modyfikacji, identyfikator Kliszy i powiązania indeksu. Test drugiego wolumenu wymaga zamontowanej karty SD.

Na POCO zakres E2 zaliczył 26 prób, a pełna regresja 214 prób. W obu seriach pominięto przypadek przeniesienia między wolumenami, ponieważ telefon widział tylko pamięć wewnętrzną. Usunięto dwa pakiety i puste foldery testowe. MediaStore zwrócił zero wpisów testowych.

## Cofnij, Przejdź i Nowy album — E2 · część 3/3

| Wymaganie | Próba |
|---|---|
| KL-DODAJ-5, KL-DODAJ-6 | Przenieś dwa elementy demonstracyjne z różnych albumów. Sprawdź „Cofnij” i „Przejdź” na jednym pasku. Cofnij i sprawdź wcześniejsze foldery, daty i Ulubione. Powtórz między pamięcią telefonu i kartą SD. |
| KL-DODAJ-5, KL-ORG-2 | Skopiuj element do albumu z zajętą nazwą i cofnij. Sprawdź, że zniknęła tylko nowa kopia z sufiksem. Przenieś element ponownie i naciśnij „Przejdź”. Sprawdź siatkę albumu i Wstecz do Albumów. Powtórz i odczekaj osiem sekund. Pasek ma zniknąć. |
| KL-DODAJ-4, KL-USTAWIENIA-1 | W Ustawieniach → Pliki sprawdź domyślne „Pytaj” oraz oba tryby automatyczne. Zamknij i otwórz Kliszę, po czym wybierz album. Okienko wyboru ma się pokazać tylko w trybie „Pytaj”. Sprawdź odmowę systemowego dostępu do zapisu i brak miejsca w trybie automatycznym. |
| KL-DODAJ-1, KL-ORG-1, D-054 | Wybierz „Nowy album” z zaznaczenia. Sprawdź, że kafelek 72 dp poprzedza ostatnie cele i że po wpisaniu nazwy operacja używa zaznaczenia. Z Albumów utwórz drugi album i wybierz zdjęcie z siatki. Utwórz trzeci album i pomiń wybór. Kafelek „Pusty” ma przetrwać ponowne otwarcie aplikacji, a folder w `Pictures` ma się pojawić po dodaniu pierwszego elementu. |
| KL-ORG-1, D-054 | Sprawdź pustą nazwę, nazwę zajętą z inną wielkością liter, ukośnik, `NUL.txt` i nazwę z kropką na początku. Dla początkowej kropki okienko pokazuje ostrzeżenie i nazwę z podkreśleniem. |
| DS-EKRANY-7, DS-DOSTEP-1 do DS-DOSTEP-4, DS-RUCH-3 | Powtórz próbę paska, nazwy i wyboru z siatki w obu motywach, przy 200% tekstu, z czytnikiem i animacjami 0. Sprawdź zawijanie przycisków paska i dostępność obu akcji. |

`FolderNameTest` sprawdza walidację nazw. `AlbumTransfersTest` sprawdza pierwszą kopię do pustego albumu, cofanie kopiowania i przeniesienia, konflikt nazwy oraz ochronę zmienionej kopii. `AlbumRepositoryTest` sprawdza stan pustego albumu i jego identyfikator po pierwszym indeksowaniu. `MediaIndexTest` sprawdza migrację, a `SettingsScreenTest` zapis domyślnej akcji i ponowny odczyt przy tekście 200%.

Na POCO pierwsza seria wykryła stary numer schematu w końcowej walidacji testu ponownego otwarcia bazy. Po korekcie APK testowego przeszło 51 prób zakresu i 218 prób pełnej regresji. W obu seriach pominięto jeden test między wolumenami z powodu braku karty SD.

## Menu albumu i nazwy — E3

- **KL-ORG-3** Przenieś ostatni element z własnego folderu. Folder ma zniknąć także wtedy, gdy był w nim tylko plik `.nomedia`. Wybierz „Cofnij” i sprawdź powrót folderu, elementu, sortowania i okładki. Powtórz z dodatkowym plikiem, którego Klisza nie wyświetla, oraz z folderem Aplikacji lub Systemowym. W obu przypadkach folder ma zostać.
- **KL-ORG-4** Otwórz menu własnego albumu i sprawdź bieżącą nazwę. Wpisz prawidłową nazwę, nazwę zajętego folderu, `NUL`, nazwę ze znakiem `?` oraz nazwę zaczynającą się od kropki. Sprawdź komunikaty na bieżąco i zgodność zapisanej nazwy z podglądem. Po zmianie otwórz album i potwierdź jego ustawienia, okładkę oraz zawartość, w tym pliki spoza indeksu w menedżerze plików. Powtórz w pustym albumie i sprawdź dostępność akcji w menu wszystkich klas folderów.
- **KL-ORG-5** W Opcjach Przeglądarki zmień nazwę zdjęcia oraz filmu. Sprawdź nieedytowalne rozszerzenie, odrzucenie zajętej nazwy i ostrzeżenie w folderze Aplikacji. Przy ograniczonym Dostępie do wszystkich plików sprawdź również systemową zgodę na zapis pliku innej aplikacji oraz odmowę.
- **KL-ORG-6** Wybierz starszy element przez „Ustaw okładkę”, a drugi przez „Ustaw jako okładkę albumu” z Przeglądarki. Po przeniesieniu wybranej okładki do innego albumu sprawdź, czy poprzedni album pokazuje najnowszy dostępny element. Powtórz wybór w widoku listy.
- Sprawdź menu, okienko i siatkę wyboru okładki w obu motywach, z tekstem 200%, czytnikiem ekranu i wyłączonymi animacjami. Zweryfikuj odczyt błędu nazwy, oddzielnego rozszerzenia i zmienionej okładki.

## Ukrywanie — E4

- **KL-UKRYJ-1.** Użyj folderu demonstracyjnego z podfolderem. Wybierz kolejno „Ukryj w Kliszy” i po przywróceniu „Ukryj w całym telefonie”. Sprawdź Wstęgę, kolekcje, podfolder i inną galerię. Dla folderu z jednym właścicielem sprawdź nazwę i ikonę aplikacji oraz działanie reguły dla nowego folderu. Sprawdź również folder z różnymi właścicielami.
- **KL-UKRYJ-2.** Włącz „Pokaż ukryte”. Sprawdź przekreślone oko w zakładce Albumy i brak tych elementów na Wstędze. W „Ukrytych folderach” sprawdź okładki, opisy zakresów oraz osobne akcje „Pokaż” i „Usuń regułę”. Przywróć widoczność i potwierdź powrót mediów w drugiej galerii po ukryciu systemowym.
- **KL-UKRYJ-3.** Zaimportuj folder pamięci podręcznej gry i folder aparatu z `demo-media`. Sprawdź baner, miniatury i „Przejrzyj” oraz brak sugestii aparatu. Sprawdź „Nie pokazuj ponownie” po ponownym uruchomieniu i odtworzeniu folderu pod tą samą ścieżką. Dla innej ścieżki sprawdź „Ukryj wszystkie” oraz przywrócenie w Ustawieniach.
- **KL-UKRYJ-4.** W Widoczności sprawdź domyślnie wyłączony przełącznik, próg 200 px i jego zapis po ponownym otwarciu. Na Wstędze porównaj obrazki tuż poniżej progu i równe progowi oraz film o tej samej rozdzielczości.
- Sprawdź arkusz ukrycia, kartę sugestii oraz ekran przywracania w obu motywach, z tekstem 200%, czytnikiem ekranu i wyłączonymi animacjami.

`AlbumTransfersTest` sprawdza skan folderu i podfolderu, powrót ich identyfikatorów w MediaStore oraz zgodność bajtów zdjęcia. `CacheFolderCorpusTest` odczytuje grafiki i zdjęcie z `demo-media`. `PhotosIndexTest` sprawdza regułę właściciela dla nowego folderu, zachowanie zrzutów ekranu i próg dłuższego boku.

## Przewijanie albumu na POCO

`PhotosScrollBenchmark.albumScroll` przygotowuje izolowany indeks 10 000 elementów i gęstość czterech kolumn. W każdym z trzech powtórzeń przechodzi z Albumów do siatki folderu z zestawu demonstracyjnego. Okno pomiarowe obejmuje trzy przewinięcia i kontrolę, czy pierwszy kafelek opuścił ekran. `FrameTimingMetric` raportuje czas CPU i opóźnienie względem terminu klatki. JankStats działa w wariancie benchmarkRelease.

Po uzgodnionej instalacji dwóch APK wariantu benchmarkRelease na POCO uruchom z katalogu głównego:

```powershell
./tools/run-grid-benchmarks.ps1 -Methods albumScroll -PreflightOnly
./tools/run-grid-benchmarks.ps1 -Methods albumScroll
```

Skrypt sprawdza zgodność obu APK i potwierdza filtr ART `speed-profile`. Zapisz aktywną częstotliwość, temperaturę oraz liczbę klatek, P95 CPU, odsetek klatek z CPU powyżej 8,3 ms i klatek po terminie (KL-WYDAJNOSC-2, D-034). Po serii usuń pakiety testowe i utworzone przez nie duże pliki i ślady z telefonu.

## Wynik na POCO X3 Pro (2026-11-23)

Minifikowany benchmarkRelease, Android 13, MIUI 14, profil ART `speed-profile`. Przy domyślnym sortowaniu pierwszy album demonstracyjny to Demo-0 (500 elementów). Po zmianie ustawienia MIUI SurfaceFlinger raportował 120 Hz przed serią i po niej. Stan termiczny 0, bateria 92%, temperatura baterii 29,5°C, zasilanie przez USB. Po próbie przywrócono 60 Hz.

| Próby | Klatki | P95 CPU | CPU powyżej 8,3 ms | Klatki po terminie |
|---:|---:|---:|---:|---:|
| 3 | 1737 | 10,44 ms | 11,11% (193 klatki) | 4,03% (70 klatek) |

Wynik zapisano jako odstępstwo D-288. Już czas CPU przekracza budżet D-034 w 193 klatkach. Odsetek klatek po terminie uwzględnia termin nadany przez system. Pierwsza próba zatrzymała się jeszcze w przygotowaniu podczas tapnięcia przesuwającego się kafelka. Tabela obejmuje przebieg po D-287.

## Regresja na POCO

Pełna seria zaliczyła 206 z 207 testów, w tym wszystkie nowe testy E1 i test odtwarzacza poprawionego w D-287. Jeden test pierwszego uruchomienia próbował otworzyć menu folderu przed przewinięciem leniwej siatki do jego pozycji. Po zmianie sposobu przewijania w teście cała klasa `OnboardingScreenTest` zaliczyła 10 prób, w tym tę asercję. Po serii usunięto cztery pakiety testowe i dziewięć pustych folderów. MediaStore nie zwrócił wpisów testowych.
