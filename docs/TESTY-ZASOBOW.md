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

## R9 · część 1/2 — diagnostyka (2026-10-12)

Wykonano dokładnie jedną serię trzech świeżych UPLOAD 1 GiB i jedno uruchomienie `diagnose`, bez ponawiania serii i bez zmian w kodzie produkcyjnym. Sonda oraz klient zostały zbudowane przez `cargo build -q --locked --release` na stanie `e2777c9`. Pełny Runtime miał historię 100 000 odbiorów, zamknięte parowanie i włączone odbieranie. Użyto nowego katalogu `local/r9-diagnostics/`; instalacja i aplikacje właściciela działały bez ingerencji. Podczas prób nie uruchamiano buildów ani testów.

### Warunki przed próbami

Poniższe wartości odczytano bezpośrednio przed uruchomieniem każdego klienta przez CIM. CPU oznacza chwilowy systemowy licznik dla wszystkich rdzeni, nie średnią z transferu. Wolny RAM to `FreePhysicalMemory`; jednostki GB są dziesiętne. System widział 17,103 GB RAM. Systemowy odczyt stanu nośników zwrócił Healthy/OK; folder sondy leżał na tym samym SSD co w R8, na woluminie NTFS o rozmiarze 499,499 GB.

| Próba | Czas lokalny (CEST) | CPU | Wolny RAM | Wolne miejsce SSD | Kolejka dysku | Odczyt / zapis dysku |
|---|---|---|---|---|---|---|
| UPLOAD 1 | 10:52:55 | 74% | 7,109 GB | 27,541 GB | 0 | 46,929 / 0,031 MB/s |
| UPLOAD 2 | 10:53:11 | 8% | 7,193 GB | 27,537 GB | 0 | 0 / 0 MB/s |
| UPLOAD 3 | 10:53:27 | 12% | 7,172 GB | 27,521 GB | 0 | 0 / 0 MB/s |
| Rozdzielenie faz | 10:53:45 | 77% | 7,153 GB | 27,511 GB | 0 | 0 / 0 MB/s |

Surowy licznik `% Disk Time` wynosił przed pierwszą próbą 335%, a przed pozostałymi 0%; nie traktujemy go jako rozstrzygającej miary zajętości SSD. Przed pierwszą próbą `Pages Input/sec` i `Page Reads/sec` wynosiły po 31, przed pozostałymi po 0. Odczyty po próbach także zapisano w lokalnym raporcie. Są to migawki, które nie dowodzą braku obciążenia ani stronicowania w całym przedziale. Pierwsza próba nastąpiła po przygotowaniu historii i uruchomieniu sondy. Skoki CPU przed próbami ograniczają porównywalność faz; nie przypisujemy ich konkretnej aplikacji ani nie zatrzymujemy procesów właściciela.

### Wynik jedynej serii

Zachowano metodę D-171/D-179/D-180: źródłem jest demonstracyjny blok 1 MiB z losowym znacznikiem, powtarzany do 1 GiB w buforze klienta 8 MiB. Pełnego źródła nie zapisujemy na SSD. Przed zegarem strumienia powstają deklaracja rozmiaru i SHA-256 oraz bufor; strumień obejmuje wszystkie 128 PUT, zapis, SHA-256 odbiornika i ostatnią odpowiedź HTTP 200. Cała operacja obejmuje dodatkowo otwarcie/deklarację paczki i trwały commit/finish. Odczyt odebranego pliku po tych zegarach niezależnie sprawdza pełne SHA-256 i długość 1 073 741 824 bajtów. Każdy odbiór miał `via=UPLOAD`; żadna próba nie korzystała z COPY ani DEDUP.

| Próba | Otwarcie/deklaracja i bufor | Strumień | Commit/finish | Cała operacja | Strumień MB/s | Trwały odbiór MB/s | Długość / SHA-256 | Próg 200 MB/s |
|---|---|---|---|---|---|---|---|---|
| 1 | 0,507 s | 4,922 s | 2,587 s | 8,016 s | 218,143 | 133,953 | zgodne | zaliczony |
| 2 | 0,435 s | 6,584 s | 1,491 s | 8,510 s | 163,084 | 126,179 | zgodne | niezaliczony |
| 3 | 0,478 s | 6,528 s | 2,667 s | 9,673 s | 164,471 | 111,002 | zgodne | niezaliczony |

Seria nie zalicza CI-ZASOBY-4: dwie z trzech prób były poniżej progu. Klient zakończył je kodem 1 dopiero po trwałym odbiorze, poprawnej niezależnej weryfikacji i usunięciu swoich plików demonstracyjnych. Nie powtórzono wolniejszych prób. Szczyt zestawu roboczego sondy od startu wyniósł 20,267 MB, poniżej 50 MB; ten odczyt diagnostyczny nie zastępuje końcowych pomiarów zasobów z części 2/2.

| Próba | CPU sondy | CPU klienta | Czas całego procesu klienta |
|---|---|---|---|
| 1 | 6,281 s | 7,000 s | 14,412 s |
| 2 | 6,188 s | 6,875 s | 14,798 s |
| 3 | 6,641 s | 7,172 s | 15,828 s |

Czasy CPU odczytano z `TotalProcessorTime`. Ten przedział obejmuje również przygotowanie źródłowego skrótu i niezależną weryfikację po odbiorze, dlatego nie dzielimy go przez sam czas strumienia i nie przypisujemy kosztu pojedynczej fazie Ciemni.

### Jeden pomiar rozdzielający fazy

| Faza istniejącego `diagnose` | Wynik | Zakres |
|---|---|---|
| TLS bez magazynu | 1073,506 MB/s | 128 żądań po 8 MiB z kontrolą liczby bajtów, bez zapisu i SHA-256 odbiornika |
| SHA-256 bez dysku | 411,534 MB/s | 1 GiB z przygotowanej pamięci, liczone przez ring w kliencie |
| Zapis z SHA-256 | 290,107 MB/s | 1 GiB na tym samym woluminie, zapisy po 64 KiB i przyrostowy ring, poza DiskStorage/ManagedStorage |
| Zapis z SHA-256 i `sync_all` | 197,310 MB/s | Ta sama pojedyncza operacja dyskowa, z czasem końcowej synchronizacji |

Diagnostyka zakończyła się kodem 0. Usunęła wyłącznie własny plik `.part`; sonda została zamknięta normalnym poleceniem `--stop`. W katalogu sondy nie pozostały pliki 1 GiB ani źródła `.jpg`/`.part`. Stan, logi, migawki CIM i lokalny skrypt wykonania zachowano poza Gitem: `local/r9-diagnostics/{upload-1,upload-2,upload-3,diagnosis}.log`, odpowiednie `.json`, `report.json`, `disk-health.json` oraz `local/r9-diagnose.ps1`. Lokalny skrypt odmawia powtórzenia serii w istniejącym katalogu.

### Wniosek i jeden następny krok

**Dokładna przyczyna pozostaje nierozstrzygnięta.** Sam transport TLS, sam SHA-256 oraz odrębny zapis z SHA-256 przekroczyły 200 MB/s, podczas gdy pełny strumień nie utrzymał tej szybkości. Potwierdzono więc stratę tempa w złożonej ścieżce odbioru względem tych oddzielnych pomiarów, ale nie jej udział w alokacjach, kopiowaniu, oczekiwaniu na kolejkę czy planowaniu wątków. Pomiar SHA-256 i dysku odbywa się w kliencie i kolejno po serii; nie jest profilem gorących funkcji odbiornika. Ponad 7 GB wolnego RAM przed każdą próbą nie potwierdza powtórzenia ograniczenia 0,4 GB z końca R8. Koszt `sync_all` nadal jawnie obniża szybkość trwałej operacji i pozostaje obowiązkowy.

**Wybrany krok części 2/2 (D-182): ponowne używanie buforów 1 MiB w aktywnym PUT.** Przegląd `storage/chunk_output.rs` potwierdził, że każda pełna porcja przechodzi przez `mem::take`, a następna ponownie wykonuje `reserve_exact`; dla 1 GiB to około 1024 dużych alokacji i zwolnień. Zastąpimy je obiegiem najwyżej trzech buforów na aktywny PUT, zachowując kolejkę jednej porcji, dwóch pracowników tylko na czas PUT, natychmiastowy zapis pierwszych 64 KiB, opróżnienie i przyjęcie SHA-256 przed HTTP 200 oraz odzyskiwanie rzeczywistego prefiksu po błędzie. Jest to hipoteza poprawki oparta na kodzie, nie potwierdzone główne wąskie gardło ani obietnica zaliczenia progu.

W części 2/2 realizujemy wyłącznie tę zmianę, testy modułu i trzy świeże transfery. Nie zmieniamy równocześnie profilu release, liczby wątków, rozmiarów TCP/TLS ani trwałości potwierdzenia. Po ewentualnym zaliczeniu szybkości obowiązują pełna regresja, końcowe 600 s spoczynku, pomiar pamięci transferu i zamknięcie R; przy dalszym niepowodzeniu zapisujemy „Przekazanie” w limicie sesji. Raport kończy część 1/2, a R9 i wersja 0.3.0 pozostają otwarte.

Walidacja po diagnostyce: build release Ciemni i obu sond, `cargo test -q --locked --workspace` — 341 testów, 0 pominiętych; fmt, repo-guard bez naruszeń, generatory w trybie `--check` oraz 9 kontroli architektury/PE przeszły. Wydawany EXE nadal ma 2 761 216 bajtów i wszystkie 67 wygenerowanych ramek ikon. Pełny log testów pozostał w `local/r9-diagnostics/workspace-tests.log`.

## R9 · część 2/2 — obieg buforów i weryfikacja (2026-10-12)

Zrealizowano wyłącznie D-182, w commicie `0deccc3`: aktywny PUT tworzy trzy bufory o pojemności 1 MiB, a pracownik po zapisie i SHA-256 zwraca opróżniony bufor producentowi. Kolejka danych nadal ma jedno miejsce. Kanał zwrotu mieści wszystkie trzy bufory, więc zakończenie i Drop nie blokują pracownika podczas opróżniania. Pozostają najwyżej dwa aktywne PUT, stos pracownika 256 KiB, pierwszy natychmiastowy zapis 64 KiB, przyjęcie końcowego SHA-256 przed HTTP 200 i obowiązkowe `sync_all` przy zatwierdzeniu. Nie zmieniono profilu release, transportu, protokołu ani metody D-171/D-179/D-180.

Test `three_buffers_preserve_fragmented_bytes_flush_and_final_hash` sprawdza tożsamość dokładnie trzech alokacji w strumieniu ponad 8 MiB, stałą pojemność, natychmiastowy prefiks, pełne bajty i końcowy SHA-256. `dropping_recycled_buffers_drains_the_queue_and_partial_frame` sprawdza opróżnienie kolejki oraz ostatniej niepełnej porcji przy Drop. Wszystkie trzy testy ChunkOutput oraz 25 testów DiskStorage przeszły, w tym zachowanie oryginalnego błędu dysku, natywna blokada/flush, odzyskiwanie prefiksu po błędzie i wznowienie prawdziwego SHA-256 po restarcie. Te kontrole uzupełniają dowody CI-ZASOBY-4 i CI-TEST-1; nie zastępują pomiaru szybkości.

### Warunki i jedyna seria trzech transferów

Release Ciemni i obu sond zbudowano przed próbami. Pełny Runtime miał historię 100 000 odbiorów, zamknięte parowanie i włączone odbieranie. Pierwszy start pod ograniczeniami narzędzia nie mógł odczytać CIM i zakończył się przed pierwszym klientem transferu; sondę zamknięto normalnie. Właściwą serię wykonano poza tymi ograniczeniami, w nowym `local/r9-buffer-reuse-native/`, bez powtarzania transferów. Nie uruchamiano buildów ani testów podczas serii i nie zatrzymywano aplikacji właściciela.

System widział ten sam wolumin NTFS o rozmiarze 499,499 GB; stan SSD był Healthy/OK. Migawki CIM bezpośrednio przed klientami:

| Próba | Czas lokalny (CEST) | CPU wszystkich rdzeni | Wolny RAM | Wolne miejsce SSD | Kolejka dysku | Odczyt / zapis dysku |
|---|---|---|---|---|---|---|
| 1 | 11:17:12 | 66% | 6,718 GB | 24,993 GB | 0 | 0 / 0 MB/s |
| 2 | 11:17:30 | 28% | 6,647 GB | 24,992 GB | 0 | 0 / 4,356 MB/s |
| 3 | 11:17:48 | 12% | 6,708 GB | 24,992 GB | 0 | 0 / 0 MB/s |

Są to chwilowe odczyty, a nie profil obciążenia w całym transferze. Nie dowodzą udziału konkretnej aplikacji ani przyczyny spadku szybkości.

| Próba | Otwarcie/deklaracja i bufor | Strumień | Commit/finish | Cała operacja | Strumień MB/s | Trwały odbiór MB/s | Długość / SHA-256 | Próg 200 MB/s |
|---|---|---|---|---|---|---|---|---|
| 1 | 0,525 s | 6,712 s | 2,320 s | 9,557 s | 159,973 | 112,349 | zgodne | niezaliczony |
| 2 | 0,506 s | 6,323 s | 2,018 s | 8,847 s | 169,808 | 121,363 | zgodne | niezaliczony |
| 3 | 0,475 s | 6,927 s | 2,233 s | 9,635 s | 155,000 | 111,438 | zgodne | niezaliczony |

Każdy plik miał 1 073 741 824 bajty i trwały odbiór `via=UPLOAD`. Niezależny odczyt całego pliku potwierdził długość oraz SHA-256. Klient zwrócił kod 1 dopiero po tej weryfikacji i usunięciu własnych plików, wyłącznie z powodu szybkości. CPU sondy wyniosło kolejno 6,172 / 6,156 / 6,078 s; CPU klienta 7,109 / 7,250 / 7,266 s, przy czasie procesu klienta 16,269 / 15,564 / 16,102 s. Przedział obejmuje przygotowanie i niezależną weryfikację, więc nie przypisujemy CPU samej fazie strumienia.

Pomiar pamięci obejmujący serię: 90,005 s, 814 próbek co około 100 ms, maksymalny zaobserwowany zestaw roboczy 20,353 MB i szczyt od startu 20,365 MB; limit transferu 50 MB zaliczony. Średnie CPU w tym przedziale wyniosło 20,4502% jednego rdzenia, bez limitu CPU dla aktywnego transferu. Sonda została zamknięta zwykłym poleceniem `--stop`; sprawdzono brak pozostałych plików `.jpg` i `.part`. Surowe logi, migawki przed/po, `report.json`, `transfer-memory.json` i stan sondy pozostają wyłącznie w ignorowanym katalogu, a lokalny skrypt `local/r9-verify.ps1` odmawia ponownego użycia istniejącego katalogu.

**Szybkość nadal niezaliczona.** Obieg usuwa ponawiane alokacje w ramach PUT, ale ta seria nie potwierdziła osiągnięcia wymaganego tempa. Różne warunki obciążenia nie pozwalają wyliczyć jego wpływu na podstawie porównania z częścią 1/2; dokładna przyczyna pozostaje nierozstrzygnięta. Zgodnie z D-181/D-182 nie wykonano kolejnej optymalizacji, ponownej serii ani `diagnose`. Nie uruchomiono końcowego pomiaru spoczynku 600 s i nie zamknięto R ani wydania 0.3.0. Poprawka i jej weryfikacja są zapisane; część 2/2 oraz etap R9 pozostają otwarte z przekazaniem do następnej sesji.

Walidacja końcowa: release Ciemni i sond, 343 testy Rust bez pominięć, fmt/clippy workspace, repo-guard, oba generatory w trybie `--check`, dziewięć kontroli PE/architektury, wszystkie 67 ramek ikon i limit rozmiaru przeszły. EXE ma 2 775 552 bajty. Pierwsza pełna regresja pod ograniczeniami narzędzia nie miała uprawnień do natywnych testów rejestru; uruchomienie poza tymi ograniczeniami przeszło w całości, bez zmian w testach. Log pozostaje w `local/r9-buffer-reuse-native/workspace-tests.log`. [CI commita z poprawką](https://github.com/NightBossman/Klisza/actions/runs/38228789068) zakończyło się powodzeniem.
