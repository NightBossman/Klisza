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
