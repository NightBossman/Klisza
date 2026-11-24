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

Przenoszenie i kopiowanie wchodzą w części 2/3, „Nowy album” w części 3/3, a zapis do Prywatnych w E5.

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
