# Zasoby Ciemni

Mapa wymagań R8 i R9 po podziale zatwierdzonym przez właściciela (D-181). R8 obejmuje zasoby i narzędzia; R9 diagnostykę szybkości, jej zaliczenie i zamknięcie kategorii. Pomiary wykonujemy na komputerze właściciela w profilu release, w dziesiętnych MB i MB/s. Dane są demonstracyjne; stan klienta, adresy, ścieżki i surowe wyniki pozostają w ignorowanym `local/`.

| Wymaganie | Dowód |
|---|---|
| CI-ZASOBY-1 | `measure-ciemnia.ps1 -Mode Idle -DurationSeconds 600`: maksymalny zaobserwowany zestaw roboczy ≤15 000 000 bajtów; przyrost czasu CPU / rzeczywisty czas pomiaru <0,1% jednego rdzenia. Krótszy pomiar nigdy nie zalicza wymagania. |
| CI-ZASOBY-2 | Pętla Win32 przez GetMessage, sieć przez zdarzenia Tokio, mDNS z wyłączonym IP polling. Test `composed_process_persists_menu_choices_and_returns_to_idle_without_self_wakeups` i przegląd miejsc timerów: tylko aktywne parowanie, pojedynczy klik oraz terminy aktywnych połączeń (D-123, D-134, D-144, D-151). |
| CI-ZASOBY-3 | `check-ciemnia-size.ps1`, granice w `test-release.ps1`, obowiązkowe Windows CI oraz artefakt właściwego `ciemnia.exe`. |
| CI-ZASOBY-4 — pamięć (R8) | `measure-ciemnia.ps1 -Mode Transfer` kontroluje szczyt zestawu roboczego od startu procesu, bez przeoczenia krótkich skoków; limit 50 000 000 bajtów. |
| CI-ZASOBY-4 — szybkość (R9) | `resource_transfer`: świeży UPLOAD 1 GiB przez klienta `mock-phone`, pętlę zwrotną, TLS 1.3 i rzeczywisty WindowsDisk. Każda z trzech kolejnych prób musi osiągnąć co najmniej 200 MB/s dla wszystkich PUT z przygotowanego bufora; osobno raportujemy otwarcie paczki, commit/finish i szybkość całej operacji z trwałym odbiorem (D-171/D-179/D-180). Odbiornik liczy SHA-256 przy zapisie, a klient po pomiarze niezależnie sprawdza cały odebrany plik. |
| CI-ZASOBY-5 | `test-measure-ciemnia.ps1`: 10 kontroli prawdziwych liczników procesu, pełnego czasu, argumentów i przedwczesnego zakończenia; Windows/Linux CI. Skrypt drukuje pojedynczy wiersz gotowy do STATUS.md; `-AsObject` oddaje również dokładne wartości. |
| CI-TEST-1, CI-TEST-2, CI-SERWER-1 | Pełne `cargo test --workspace`, mapy wcześniejszych etapów R i wszystkie scenariusze PR-TEST-3 w `TESTY-PROTOKOLU.md`. |
| CI-TEST-3 | Wspólny workflow CI i wydania: release Ciemni bez test-faults, testy Windows/Linux, repo-guard i limit EXE. |
| CI-TEST-4 | Lista kontrolna R w `plans/LOOP-1.md`; odbiór parowania, powiadomień i cyklu życia w ich mapach testów. |

## Powtórzenie pomiaru

Budowanie sondy i klienta nie zmienia instalacji właściciela:

```powershell
cargo build -q --locked --release -p ciemnia --example resource_receiver
cargo build -q --locked --release -p mock-phone --example resource_transfer
New-Item -ItemType Directory -Force local/r8-probe | Out-Null
$probeRoot = (Resolve-Path local/r8-probe).Path
Copy-Item target/release/examples/resource_receiver.exe "$probeRoot/probe.exe"
$probe = Start-Process "$probeRoot/probe.exe" -ArgumentList ('"' + $probeRoot + '"'),'50980','100000' -WindowStyle Hidden -PassThru
# Po utworzeniu local/r8-probe/ready sprawdź gotowość HTTPS.
target/release/examples/resource_transfer.exe $probeRoot check
tools/measure-ciemnia.ps1 -ProcessId $probe.Id -DurationSeconds 600
```

Sonda uruchamia ten sam `Runtime`, zasobnik, HTTPS, mDNS, DPAPI, dzienniki, powiadomienia, zdarzenia systemowe i blokującą pętlę komunikatów co Ciemnia. Ma własny muteks i okno cyklu życia. Pomija jednorazową instalację oraz autostart; używa wyłącznie katalogu pod `local/`, świeżego tokenu testowego i zamkniętego parowania. Nie wyłącza timerów ani mechanizmów procesu dla pomiaru. Osobno sprawdzamy rozmiar i zasoby PE wydawanego EXE. Opcjonalny drugi argument ustala port, trzeci `100000` tworzy dużą historię odbiorów. Preflight klienta potwierdza prawdziwe połączenie (D-168). Kopia sondy pozwala przebudowywać release bez blokowania pliku EXE.

W trakcie transferu w jednym terminalu uruchom pomiar pamięci na 90 s z odstępem 100 ms; w drugim wykonaj trzy uruchomienia `resource_transfer.exe $probeRoot`. Każde wymusza świeży UPLOAD 1 GiB i sprawdza wynik; deduplikacja/kopia unieważnia pomiar. Źródło ma demonstracyjny blok 1 MiB powtarzany z ograniczonego bufora pamięci, aby nie obciążać tego samego dysku utworzeniem źródła 1 GiB (D-180). Klient usuwa źródło i rzeczywisty odebrany plik 1 GiB dopiero po trwałym odbiorze i niezależnym SHA-256. Nie uruchamiaj buildów ani testów podczas transferu. Po zakończeniu zatrzymaj sondę przez `resource_receiver.exe --stop $probe.Id`. Dane można usunąć wyłącznie z dokładnie wskazanego katalogu sondy.

Tryb `resource_transfer.exe $probeRoot diagnose` osobno mierzy TLS bez magazynu, SHA-256 bez dysku oraz zapis z SHA-256 i sync_all. Wyniki diagnostyczne nie zaliczają CI-ZASOBY-4. Zapis Ciemni ma najwyżej dwóch pracowników aktywnych PUT z ograniczonymi kolejkami; wszystkie bufory są opróżniane przed HTTP 200. Test `dropping_an_active_request_drains_queued_bytes_and_resumes_the_real_hash` sprawdza przerwanie, restart i dokładny prefiks, a natywne testy kontrolują błędy flush i zwalnianie uchwytów (D-178).

## Wyniki

R8 ukończono w podzielonym zakresie zasobów i narzędzi (D-181); próg szybkości 200 MB/s nie został stabilnie zaliczony i pozostaje warunkiem R9. Spoczynek po transferach z historią 100 000 odbiorów: 600,01 s, maksymalnie 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki. Pomiar transferu przez 90,01 s: maksymalnie 19,743 MB, szczyt procesu 19,837 MB. EXE ma 2761216 bajtów. Release, 341 testów Rust bez pominięć, fmt/clippy, repo-guard, generatory, PE i skrypty przeszły.

Wcześniejsze trzy próby: 205,350 / 154,759 / 202,840 MB/s; trwała operacja: 124,415 / 126,612 / 118,510 MB/s. Ostatnie trzy próby poza ograniczonym środowiskiem narzędzi: 93,014 / 92,845 / 114,934 MB/s; trwała operacja: 68,957 / 74,244 / 84,253 MB/s. Każdy plik przeszedł niezależny SHA-256. Podczas ostatniej diagnostyki dostępne było około 0,4 GB RAM, a inny proces zajmował około 6,5 GB. Te warunki ograniczają porównywalność prób, ale nie zaliczają wymagania ani nie uzasadniają przekroczenia budżetu sesji. Logi pozostają w ignorowanych local/r8-source-generator/ oraz local/r8-native-host/.

Pierwszy pomiar wykrył 20,370 MB/s i szczyt 12,313 MB. D-169 usuwa otwieranie pliku/sprawdzanie ścieżki dla każdej ramki TLS przez uchwyt na czas PUT. Testy `request_handles_are_bounded_and_released_on_end_cancel_and_bad_signature` i `ending_a_request_releases_the_native_file_handle_before_the_next_request` kontrolują zasoby i wznowienie, a pełna regresja HTTPS obejmuje również przerwania i zmianę folderu.
