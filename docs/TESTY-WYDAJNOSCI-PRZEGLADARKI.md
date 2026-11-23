# Wydajność Przeglądarki — D7

Scenariusze `ViewerTransitionBenchmark` mierzą osobno otwarcie zdjęcia `demo-00000.png` z siatki 4 kolumn i powrót do tego samego kafelka przez Wstecz. Siatka ma 10 000 elementów demonstracyjnych. Każda metoda wykonuje trzy powtórzenia na minifikowanym wariancie benchmarkRelease. W próbie zamknięcia otwarcie zdjęcia odbywa się przed pomiarem. Asercje sprawdzają gotowość właściwej strony i położenie przywróconego kafelka (KL-WYDAJNOSC-2).

Znaczniki Perfetto wyłącznie w izolowanym APK wskazują obsługę akcji, pierwszy rysunek obrazu na ścieżce animacji, pierwszą zmianę położenia lub rozmiaru i zakończenie animacji. `motionFrame` liczy klatki wątku UI od obsługi akcji, wliczając trwającą klatkę, jeśli akcja przypadła w jej czasie. Wartość 1 oznacza ruch w pierwszej klatce dostępnej aplikacji. Czas liczony jest od obsługi akcji do rysowania w aplikacji. Opóźnienie dostarczenia dotyku i prezentacja obrazu na wyświetlaczu są poza tym odcinkiem. `FrameTimingMetric` dodatkowo raportuje czas CPU i przekroczenia terminów klatek. [AndroidX Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics).

Brak znacznika ruchu kończy próbę błędem. Dotyczy to m.in. otwarcia bez miniatury w RAM, wyłączonych animacji i powrotu bez widocznego kafelka. Cel D-034 oceniamy na podstawie numeru pierwszej klatki z ruchem i odstępu od akcji.

## Uruchomienie

Po uzgodnionej instalacji obu izolowanych APK na POCO (D-258) uruchom z katalogu głównego:

```powershell
./tools/run-grid-benchmarks.ps1 -Methods openViewer,closeViewer -PreflightOnly
./tools/run-grid-benchmarks.ps1 -Methods openViewer,closeViewer
```

Skrypt sprawdza zgodność APK, przygotowuje i weryfikuje `speed-profile`. AndroidX rejestruje ślady z wyłączoną automatyczną kompilacją. Logi, po trzy wartości poszczególnych metryk i agregaty klatek są zapisywane w `local/grid-benchmarks/`. Przed serią sprawdź stan termiczny, aktywną częstotliwość i animacje. Po zakończeniu usuń własne izolowane pakiety i ślady z telefonu.

## Wynik na POCO X3 Pro (2026-11-23)

Android 13, MIUI 14, trzy powtórzenia na kierunek, wersja 0.5.0 z kodem Przeglądarki po D6. APK benchmarkRelease miało znaczniki z D7. Przed serią telefon zgłaszał 60 Hz i prawidłowy stan termiczny. Bateria 76%, ładowanie przez USB, temperatura baterii 26,0°C. Filtr ART `speed-profile` potwierdzony przed i po każdej metodzie.

| Macrobenchmark | Od akcji do pierwszego rysunku | Od akcji do ruchu, trzy próby | Pierwsza klatka z ruchem | Mediana do końca | Klatki | P95 CPU | Klatki po terminie |
|---|---:|---:|---:|---:|---:|---:|---:|
| Otwarcie | 33,79 ms (mediana) | 75,08 / 47,99 / 62,90 ms | 3 / 3 / 3 | 385,21 ms | 60 | 35,28 ms | 100% |
| Zamknięcie | 11,51 ms (mediana) | 53,79 / 43,51 / 56,86 ms | 3 / 3 / 3 | 361,73 ms | 67 | 18,73 ms | 10,45% |

Cel D-034 wymaga ruchu podczas pierwszej klatki dostępnej po tapnięciu. Wynik otwarcia przekroczył ten próg we wszystkich próbach. KL-WYDAJNOSC-2 jest pokryte dwoma uruchomionymi testami. Odstępstwo i dalsza diagnostyka są zapisane w D-285 i STATUS.md.

W drugim przebiegu podpisana Klisza 0.5.0 otworzyła to samo widoczne zdjęcie z rzeczywistej galerii trzykrotnie i po Wstecz przywróciła pozycję kafelka. Przed próbami Android zgłaszał 60 Hz. `gfxinfo framestats` liczy od zamierzonego vsync do FrameCompleted. Przy otwarciu P95 wyniósł 71,48 ms, a 43,94% z 66 klatek przekroczyło 16,67 ms. Przy zamknięciu P95 wyniósł 95,15 ms, a 18,84% z 69 klatek przekroczyło 16,67 ms. To osobna metryka systemowa. Z rzeczywistej galerii zapisano wyłącznie statystyki. Usunięto oba izolowane pakiety i ich ślady.
