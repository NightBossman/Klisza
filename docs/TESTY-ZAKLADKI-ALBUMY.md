# Zakładka Albumy — E1

| Wymaganie | Sprawdzenie |
|---|---|
| KL-ALBUMY-1, DS-EKRANY-5 | Otwórz Albumy. Kolejność kolekcji to Ulubione, Filmy, Zrzuty ekranu, Kosz i Prywatne. Przewiń rząd w bok. Sprawdź sekcje Aparat, Moje albumy i Pozostałe, okładki, liczniki oraz samą kłódkę w Prywatnych. Sugestia ukrycia dochodzi w E4. |
| KL-ALBUMY-2 | W menu Albumów oraz w Ustawieniach → Wygląd sprawdź układ dwóch lub trzech kolumn i listę. Przełącz sortowanie według ostatniego elementu, nazwy i liczby elementów. Zakończ i otwórz aplikację ponownie, aby sprawdzić zapis. Testy sprawdzają zapis preferencji, wybór zapisanej okładki i zastąpienie jej po utracie widoczności. |
| KL-ALBUMY-3, D-060 | Testy sprawdzają trzy ścieżki zrzutów i nagrań, filtr źródła, zakres Ulubionych i Filmów oraz pomijanie prywatnych elementów. Kosz i Prywatne prowadzą do stanów pustych do F2 i E5. |
| KL-ALBUMY-4 | Testy sprawdzają osobne sortowanie albumu i zakres stron Przeglądarki. W albumie ustaw sortowanie według daty i przełącz gęstość 4/8/12. Sprawdź nagłówki, Wstecz do siatki, a następnie do tej samej pozycji katalogu. W albumie klasy Nieznany sprawdź oznaczenie i cofnięcie. |
| DS-DOSTEP-1 do DS-DOSTEP-4, DS-RUCH-3 | Powtórz przejścia w obu motywach, z tekstem 200%, czytnikiem ekranu i wyłączonymi animacjami. Sprawdź odczyt nazwy i liczby elementów, podpisy kolekcji, stan filtra źródła i cele dotyku. |

## Przewijanie albumu na POCO

`PhotosScrollBenchmark.albumScroll` przygotowuje izolowany indeks 10 000 elementów i gęstość czterech kolumn. W każdym z trzech powtórzeń przechodzi z Albumów do siatki folderu z zestawu demonstracyjnego. Okno pomiarowe obejmuje trzy przewinięcia i kontrolę, czy pierwszy kafelek opuścił ekran. `FrameTimingMetric` raportuje czas CPU i opóźnienie względem terminu klatki. JankStats działa w wariancie benchmarkRelease.

Po uzgodnionej instalacji dwóch APK wariantu benchmarkRelease na POCO uruchom z katalogu głównego:

```powershell
./tools/run-grid-benchmarks.ps1 -Methods albumScroll -PreflightOnly
./tools/run-grid-benchmarks.ps1 -Methods albumScroll
```

Skrypt sprawdza zgodność obu APK i potwierdza filtr ART `speed-profile`. Zapisz aktywną częstotliwość, temperaturę oraz liczbę klatek, P95 CPU, odsetek klatek z CPU powyżej 8,3 ms i klatek po terminie (KL-WYDAJNOSC-2, D-034). Po serii usuń pakiety testowe i utworzone przez nie duże pliki i ślady z telefonu.
