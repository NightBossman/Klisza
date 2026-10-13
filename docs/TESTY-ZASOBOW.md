# Zasoby Ciemni

Mapa wymagań R8–R10 po podziałach zatwierdzonych przez właściciela (D-181, D-187). R8 obejmuje zasoby i narzędzia, R9 diagnostykę szybkości, a R10 sesję zapisu, zaliczenie szybkości i zamknięcie kategorii. Pomiary wykonujemy na komputerze właściciela w profilu release, w dziesiętnych MB i MB/s. Dane są demonstracyjne; stan klienta, adresy, ścieżki i surowe wyniki pozostają w ignorowanym `local/`.

| Wymaganie | Dowód |
|---|---|
| CI-ZASOBY-1 | `measure-ciemnia.ps1 -Mode Idle -DurationSeconds 600`: maksymalny zaobserwowany zestaw roboczy ≤15 000 000 bajtów; przyrost czasu CPU / rzeczywisty czas pomiaru <0,1% jednego rdzenia. Krótszy pomiar nigdy nie zalicza wymagania. Od D-190 tylko natywnie na pulpicie właściciela z obecną ikoną, przy drugim uruchomieniu sondy i bez bibliotek spoza Microsoftu (warunki w „Powtórzeniu pomiaru”). |
| CI-ZASOBY-2 | Pętla Win32 przez GetMessage, sieć przez zdarzenia Tokio, mDNS z wyłączonym IP polling. Test `composed_process_persists_menu_choices_and_returns_to_idle_without_self_wakeups` i przegląd miejsc timerów: tylko aktywne parowanie, pojedynczy klik oraz terminy aktywnych połączeń (D-123, D-134, D-144, D-151). |
| CI-ZASOBY-3 | `check-ciemnia-size.ps1`, granice w `test-release.ps1`, obowiązkowe Windows CI oraz artefakt właściwego `ciemnia.exe`. |
| CI-ZASOBY-4 — pamięć (R8) | `measure-ciemnia.ps1 -Mode Transfer` kontroluje szczyt zestawu roboczego od startu procesu, bez przeoczenia krótkich skoków; limit 50 000 000 bajtów. |
| CI-ZASOBY-4 — szybkość (R10) | `resource_transfer`: świeży UPLOAD 1 GiB przez klienta `mock-phone`, pętlę zwrotną, TLS 1.3 i rzeczywisty WindowsDisk. Każda z trzech kolejnych prób musi osiągnąć co najmniej 200 MB/s dla wszystkich PUT z przygotowanego bufora; osobno raportujemy otwarcie paczki, commit/finish i szybkość całej operacji z trwałym odbiorem (D-171/D-179/D-180). Odbiornik liczy SHA-256 przy zapisie, a klient po pomiarze niezależnie sprawdza cały odebrany plik. Próbę rozpoczynamy po spełnieniu warunków wstępnych D-187. |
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

**Warunki ważności pomiaru zasobów (D-190).** Dotyczą CI-ZASOBY-1 i pamięci Transfer; pomiar, który ich nie spełnia, nie zalicza wymagania i nie jest porównywalny z innymi:

1. Sonda działa poza piaskownicą Codexa, jako konto właściciela na jego pulpicie, a ikona w zasobniku jest obecna. Proces bez ikony (piaskownica, inny pulpit) nie ładuje bibliotek powłoki, więc zaniża wynik o około 1,16 MB. Obecność ikony potwierdź w raporcie, np. stanem zapisanym przez sondę albo modułem `windows.storage.dll` na liście modułów.
2. Mierzysz drugie uruchomienie skopiowanej sondy. Pierwsze, z argumentem `100000`, tylko tworzy historię; po pliku `ready` usuń go i zatrzymaj sondę przez `--stop`. Drugie uruchomienie tej samej kopii, na tych samych danych i bez trzeciego argumentu, jest mierzone. Pierwsze uruchomienie świeżo zapisanego EXE trzyma w zestawie roboczym cały obraz (około +0,75 MB).
3. Mierzoną sondę uruchamiasz z polityką procesu `PROCESS_CREATION_MITIGATION_POLICY_BLOCK_NON_MICROSOFT_BINARIES_ALWAYS_ON` (atrybut `PROC_THREAD_ATTRIBUTE_MITIGATION_POLICY`). Wzór uruchomienia jest w ignorowanym `local/ws-diag/tools/startprobe-msonly.ps1`. Listę modułów zapisujesz w raporcie; moduł spoza Microsoftu inny niż sama sonda unieważnia pomiar. Biblioteki wstrzykiwane przez inne aplikacje nie są pamięcią Ciemni. Aplikacji właściciela nie zamykasz, a wydawana Ciemnia tej polityki nie dostaje.
4. Po zapisaniu wyników zatrzymujesz sondę przez `--stop` i usuwasz z jej katalogu duże dane: dziennik 100 000 odbiorów (około 70 MB), kopię EXE i `Pictures/`. Zostają tylko małe raporty JSON i logi (AGENTS.md, reguła 19).

Tryb `resource_transfer.exe $probeRoot diagnose` osobno mierzy TLS bez magazynu, SHA-256 bez dysku oraz dwa zapisy z SHA-256 porcjami 1 MiB: na jednym uchwycie i z otwarciem co 8 MiB, także z sync_all i niezależną kontrolą długości/skrótu. Wyniki diagnostyczne nie zaliczają CI-ZASOBY-4. Od R10 zapis ma najwyżej dwie sesje zapisu z ograniczonymi kolejkami, bez timerów. Bariera przed HTTP 200 potwierdza zapis wszystkich bajtów PUT do systemu i ich SHA-256. Zamknięcie sesji opróżnia kolejkę, kończy pracownika i przyjmuje jego kontekst; sync_all nadal należy do commit (D-187/D-188).

## Wyniki

### R10 · część 1/3 — potwierdzenie przed wdrożeniem (2026-10-12)

Rozszerzono `resource_transfer diagnose` o dwa zapisy 1 GiB z SHA-256 porcjami 1 MiB: jeden uchwyt oraz zamknięcie i otwarcie co 8 MiB. Release klienta i sondy przeszedł. Jedno uruchomienie w `local/r10-diagnostics/`, przy średnim CPU 7,5% z 10 odczytów CIM i 9,852 GB wolnego RAM, bez buildów/testów, dało 348,522 MB/s (3,081 s) oraz 243,246 MB/s (4,414 s). Z sync_all: 180,551 i 156,583 MB/s. Oba pliki miały zgodną długość i niezależny SHA-256; zostały usunięte po weryfikacji. TLS bez magazynu: 1045,804 MB/s; SHA-256 bez zapisu: 414,094 MB/s.

Różnica 1,333 s potwierdza przesłankę D-187. Same wywołania open zajęły 0,015 s; wynik obejmuje również skutki zamykania uchwytu i kolejnych zapisów, więc nie przypisujemy całej różnicy samemu open. To diagnostyka, bez zaliczenia CI-ZASOBY-4; wdrożenie sesji i regresja pozostają w tej części.

R8 ukończono w podzielonym zakresie zasobów i narzędzi (D-181); próg szybkości 200 MB/s nie został stabilnie zaliczony i pozostaje warunkiem R9. Spoczynek po transferach z historią 100 000 odbiorów: 600,01 s, maksymalnie 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki. Według diagnozy D-190 ten spoczynek zmierzono z sondą działającą w piaskownicy Codexa, bez ikony w zasobniku i bez obcych bibliotek, więc nie jest reprezentatywny dla CI-ZASOBY-1. Pomiar transferu przez 90,01 s: maksymalnie 19,743 MB, szczyt procesu 19,837 MB. EXE ma 2761216 bajtów. Release, 341 testów Rust bez pominięć, fmt/clippy, repo-guard, generatory, PE i skrypty przeszły.

Wcześniejsze trzy próby: 205,350 / 154,759 / 202,840 MB/s; trwała operacja: 124,415 / 126,612 / 118,510 MB/s. Ostatnie trzy próby poza ograniczonym środowiskiem narzędzi: 93,014 / 92,845 / 114,934 MB/s; trwała operacja: 68,957 / 74,244 / 84,253 MB/s. Każdy plik przeszedł niezależny SHA-256. Podczas ostatniej diagnostyki dostępne było około 0,4 GB RAM, a inny proces zajmował około 6,5 GB. Te warunki ograniczają porównywalność prób, ale nie zaliczają wymagania ani nie uzasadniają przekroczenia budżetu sesji. Logi pozostają w ignorowanych local/r8-source-generator/ oraz local/r8-native-host/.

Pierwszy pomiar wykrył 20,370 MB/s i szczyt 12,313 MB. D-169 usunęła otwieranie pliku/sprawdzanie ścieżki dla każdej ramki TLS przez uchwyt na czas PUT. Ówczesne testy zwalniania po PUT od R10 sprawdzają utrzymanie uchwytu i zwolnienie przy zamknięciu sesji; ich aktualne nazwy i zakres są w wyniku części 1/3 poniżej.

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

## R9 · kontynuacja D-183 — pełna ścieżka (2026-10-12)

Wykonano dokładnie jeden świeży UPLOAD bazowy i jeden z licznikami, bez ponawiania prób i bez wdrażania poprawki produkcyjnej. Bazową sondę release zachowano ze stanu `ca9488a`; sondę z licznikami zbudowano ze stanu `407c43e`, przez niedomyślną funkcję Cargo `resource-profile` (D-184). Obie korzystają z tej samej implementacji trzech buforów, ustawień release, Runtime, WindowsDisk, TLS 1.3, historii 100 000 odbiorów i metody D-171/D-179/D-180. Nie zmieniono rozmiaru PUT, kryptografii, trwałości ani protokołu. Podczas prób nie uruchamiano buildów/testów ani nie zatrzymywano aplikacji właściciela.

### Warunki i wynik dwóch prób

System widział 17,103 GB RAM oraz ten sam wolumin NTFS 499,499 GB. Stan nośników SSD/HDD: Healthy/OK. Migawki CIM bezpośrednio przed klientami, czas lokalny CEST:

| Próba | Czas | CPU wszystkich rdzeni | Wolny RAM | Wolne miejsce | Kolejka dysku | Odczyt / zapis dysku | Pages Input/sec |
|---|---|---|---|---|---|---|---|
| Bazowa | 11:50:32 | 38% | 5,651 GB | 22,535 GB | 0 | 0 / 0 MB/s | 0 |
| Z licznikami | 11:50:57 | 22% | 5,411 GB | 22,460 GB | 0 | 0 / 0 MB/s | 3 |

To chwilowe odczyty, nie profil całego transferu. Po bazie CPU wynosiło 50% i Pages Input/sec 30, po licznikach 32% i 0. Bez ETW nie przypisujemy zatrzymań aplikacji, sterownikowi, pamięci podręcznej ani fizycznemu SSD.

| Próba | Otwarcie/deklaracja i bufor | Strumień | Commit/finish | Cała operacja | Strumień MB/s | Trwały odbiór MB/s | Długość / SHA-256 |
|---|---|---|---|---|---|---|---|
| Bazowa | 0,487 s | 7,316 s | 3,322 s | 11,125 s | 146,763 | 96,514 | zgodne |
| Z licznikami | 0,484 s | 7,330 s | 2,391 s | 10,206 s | 146,477 | 105,212 | zgodne |

Każda próba zapisała rzeczywiste 1 073 741 824 bajty i otrzymała trwały odbiór `via=UPLOAD`. Klient niezależnie odczytał i zweryfikował cały plik, usunął wyłącznie własne demonstracyjne pliki, a następnie zwrócił kod 1 z powodu progu szybkości. Sondy zamknięto zwykłym `--stop`; sprawdzono brak pozostałych `.jpg` i `.part`. Szczyt zestawu roboczego od startu: baza 20,107 MB, liczniki 20,673 MB. CPU sondy 6,031 / 5,891 s, klienta 7,297 / 7,188 s; przedział obejmuje także przygotowanie i niezależną weryfikację, nie tylko strumień. To diagnostyczne odczyty pamięci; nie zastępują końcowych zasobów po poprawce.

### Liczniki i nakładanie pracy

Raport potwierdza 128 PUT po 8 MiB, łącznie dokładnie 1 GiB, i 32 667 ramek danych. Bufory pracownika obejmują 1028 porcji, wraz z pierwszym natychmiastowym prefiksem i resztami. Zapis z SHA-256 nadal kończy się przed każdą odpowiedzią HTTP 200.

| Wątek / przedział | Czas łączny | Interpretacja |
|---|---|---|
| Sieć: `begin_put` | 0,510 s | Walidacja ścieżki, otwarcie append, trzy bufory i uruchomienie pracownika |
| Sieć: `body_await` | 1,241 s | Oczekiwanie na kolejną ramkę wraz z przetwarzaniem TLS/HTTP; nie jest samym kosztem sieci |
| Sieć: `storage_write` | 3,517 s | Całe ManagedStorage, w tym DiskStorage, sygnatura, kopiowanie, kolejki i postęp |
| Sieć: `end_put` | 2,022 s | Opróżnienie, zakończenie pracownika i przyjęcie SHA-256 |
| Sieć: suma granic i powyższych przedziałów | 7,290 s | Rozłączne przedziały na wątku sieciowym; suma czasu wewnątrz PUT wynosi 7,300 s, reszta 0,011 s |
| Poza obsługą PUT | 0,030 s | Przerwy klienta, nagłówki/odpowiedzi i granice między 128 żądaniami; razem od pierwszego do końca ostatniego PUT 7,330 s |
| TLS: aktywne `poll_read` / zapis | 1,127 / 0,002 s | Praca wywołań TLS, zagnieżdżona w obsłudze połączenia; obejmuje też czas systemowych wywołań gniazda |
| HTTP/TLS: aktywne poll połączenia | 7,263 s | Zawiera synchroniczne Storage, blokujące kanały i koniec PUT; nie dodawać do poprzednich czasów |
| W Storage: kopiowanie / sygnatura / postęp | 0,150 / 0,002 / 0,022 s | Mały koszt względem kolejek; sumy są zagnieżdżone w `storage_write` |
| W Storage: wysłanie do kolejki / odbiór bufora | 3,319 / 0,001 s | Blokujący kanał danych jest miejscem przeniesienia opóźnienia pracownika na sieć |
| W końcu PUT: `join` | 1,976 s | Zagnieżdżone w `end_put`; nie jest dodatkowym niezależnym kosztem |
| Pracownik: zapis / SHA-256 | 2,573 / 3,018 s | Te dwie fazy są szeregowe na pracowniku, równoległe względem sieci |
| Pracownik: oczekiwanie na porcję / oddanie bufora | 0,065 / 0,001 s | Mała bezczynność pracownika; nie wskazuje niedostarczania danych przez TLS |

Pierwszy natychmiastowy flush czekał 0,002 s; końcowe flush pracownika łącznie poniżej 0,001 s. Trwały `sync_all` należy do osobnego commit i pozostaje wymagany. Czasy pracy i oczekiwania są ścienne, zawierają wywłaszczenie przez system. Zbiorczy poll połączenia obejmuje końcowy poll PUT; różnic per-PUT tego licznika nie używamy jako rozłącznej miary, bo zapis czasu poll następuje po zakończeniu obsługi żądania. Nagłówki przed rozpoczęciem handlera i zapis odpowiedzi po jego końcu należą do 0,030 s poza PUT.

### Dominujący koszt i ograniczenie wniosku

**Potwierdzony problem leży na ścieżce blokującego zapisu i opróżniania pracownika.** Kolejka danych blokowała wątek sieciowy przez 3,319 s, a zakończenie pracownika przez 1,976 s. Pracownik niemal nie czekał na dane. SHA-256 zajęło 3,018 s, natomiast duża część zmienności wyniku powstała w operacjach plikowych i granicach PUT, nie w sygnaturze, postępie lub kopiowaniu.

| PUT (liczony od 1) | Czas całego PUT | Begin | Zapis pracownika | SHA-256 | Czekanie na kolejkę | End |
|---|---|---|---|---|---|---|
| 35 | 0,139 s | 0,001 s | 0,004 s | 0,022 s | 0,013 s | 0,115 s |
| 70 | 0,125 s | 0,001 s | 0,004 s | 0,023 s | 0,012 s | 0,102 s |
| 71 | 1,319 s | 0,219 s | 0,851 s | 0,023 s | 0,649 s | 0,440 s |
| 105 | 0,328 s | 0,001 s | 0,212 s | 0,023 s | 0,220 s | 0,096 s |
| 106 | 1,127 s | 0,112 s | 0,854 s | 0,025 s | 0,647 s | 0,356 s |

Dwa zapisy po około 0,85 s stanowią 66,3% całego czasu `worker_write`; razem z PUT 105 stanowią 74,5%. Opóźnienia skupiają się w okolicach 280, 560 i 840 MiB. Mediana całego PUT wynosi 0,032107 s, co dla 8 MiB odpowiada 261,268 MB/s; ten przelicznik opisuje medianę, nie zalicza szybkości całego pliku. Wymagany czas całego strumienia to najwyżej 5,369 s. Z samych liczników nie da się wskazać, czy przyczyną jest wzrost pliku/NTFS, obsługa brudnych stron, wywłaszczenie w trakcie I/O lub inna warstwa Windows. Nie ogłaszamy winy fizycznego SSD ani oprogramowania ochronnego.

**Narzut:** dokładna różnica strumienia wynosi +0,014308 s (+0,196%) dla sondy z licznikami. Jedna para nie oddziela narzutu od zmienności obciążenia. Po zatrzymaniu sondy 100 000 par zegarów i dwóch zapisów atomowych kosztowało 0,011149 s; dla 302 693 wywołań przybliżenie to 0,034 s. Kalibracja pomija wpływ zmiany układu kodu/cache, współdzielenie linii atomowych i budowę 128 rekordów; nie jest dokładnym narzutem całego profilera. Bliski wynik bazowy potwierdza, że opisany spadek tempa występuje również bez liczników.

### Jedna poprawka następnej sesji (D-185)

**Pracownik zapisuje zawartość każdej porcji 1 MiB przez kolejne wywołania po najwyżej 64 KiB.** Zachowuje trzy istniejące bufory 1 MiB, kolejkę jednej porcji i SHA-256 liczone raz na tej samej porcji po udanym zapisie. Pierwszy prefiks, flush, odbiór kontekstu przed HTTP 200, odzyskiwanie realnego prefiksu po błędzie oraz `sync_all` nie zmieniają się. Nie zmieniamy transportu, wielkości PUT, liczby wątków, trwałości ani profilu release.

Uzasadnienie jest hipotezą skierowaną w zmierzone miejsce: BufWriter 64 KiB omija bufor dla przekazywanych mu obecnie porcji 1 MiB, a pracownik blokuje się właśnie podczas tych zapisów. Samodzielny wcześniejszy pomiar na tym woluminie korzystał z zapisów po 64 KiB i przekroczył 200 MB/s z SHA-256 (R9 1/2: 290,107 MB/s); był innym wykonaniem i nie dowodzi sukcesu w Runtime. Zmniejszenie pojedynczego wywołania systemowego pozwala sprawdzić tę konkretną różnicę bez przebudowy potoku i zwiększania pamięci. Nadal możliwe jest, że Windows zachowa te same zatrzymania niezależnie od wielkości wywołania. Nie wdrożono tej poprawki w sesji diagnostycznej.

Test poprawności kolejnej sesji: zapis demonstracyjnego strumienia >1 MiB z fragmentami i ostatnią niepełną porcją, pełne bajty/SHA-256, natychmiastowy prefiks 64 KiB oraz błąd drugiego zapisu z zachowaniem realnego prefiksu i oryginalnej przyczyny. Pozostają testy trzech tożsamości buforów, Drop/drain, natywnego flush/blokady, restartu/wznowienia oraz granicy HTTP 200. Następnie dokładnie jedna seria trzech świeżych UPLOAD 1 GiB według D-183; bez ponawiania niezaliczonych prób. Po ponownym niepowodzeniu obowiązuje propozycja zakresu/kosztu większej przebudowy i wariantu zmiany wymagania do decyzji właściciela.

Odrzucono prostą rezerwację pliku jako ten krok: lokalny test rzeczywistego [FileAllocationInfo](https://learn.microsoft.com/en-us/windows/win32/api/winbase/ns-winbase-file_allocation_info) przez [SetFileInformationByHandle](https://learn.microsoft.com/en-us/windows/win32/api/fileapi/nf-fileapi-setfileinformationbyhandle) zarezerwował 16 MiB bez zmiany EOF; po zapisie prefiksu 4096 bajtów i zamknięciu uchwytu ponowne otwarcie pokazało już tylko 4096 bajtów alokacji. Przy obecnym zwalnianiu uchwytu na każdej granicy PUT prosta rezerwacja nie pozostaje skuteczna. Zmiana EOF na zadeklarowany rozmiar fałszowałaby realny prefiks odzyskiwania, a utrzymywanie dodatkowych uchwytów wymaga szerszego projektu. Test API nie był dodatkowym transferem ani zmianą produkcyjną; jego plik usunięto po kontroli.

### Odtworzenie i walidacja

Zbuduj zwykłą sondę oraz klienta jak wcześniej i zachowaj kopię sondy przed budową wariantu z licznikami. Następnie:

```powershell
cargo build -q --locked --release -p ciemnia --features resource-profile --example resource_receiver
```

Uruchom kopię z własnego katalogu pod local/, z argumentami sondy opisanymi wyżej; wykonaj tylko jeden klient transferu, zatrzymaj sondę przez `--stop` i odczytaj `profile.json`. Wariant liczący nie służy do zaliczenia zasobów ani szybkości. Nie używaj go do profilowania kilku współbieżnych plików: per-PUT to różnice wspólnych liczników, nie izolowane ślady wątków. Normalne CI buduje wydawany EXE bez funkcji diagnostycznej; osobno sprawdza jej kompilację/clippy i zachowanie ChunkOutput.

Walidacja: release Ciemni i sond, 343 testy Rust, 0 pominiętych; dodatkowo trzy testy ChunkOutput z `resource-profile`, fmt, clippy workspace i sondy, repo-guard, oba generatory, dziewięć kontroli PE, wszystkie 67 ramek ikon oraz limit rozmiaru przeszły. Wydawany EXE nadal ma 2 775 552 bajty. Log pełnej regresji jest w `local/r9-path-profile/workspace-tests.log`. Szybkość nadal niezaliczona; R9/R i wersja 0.3.0 pozostają otwarte. Raport kończy diagnostyczną sesję D-183.

Surowe wyniki i migawki pozostają tylko w ignorowanych `local/r9-path-baseline/` i `local/r9-path-profile/`; ten drugi zawiera `profile.json` oraz `allocation-api-check.json`. Skrypt `local/r9-profile.ps1` odmawia użycia istniejących katalogów i nie ponawia transferów. Kopie sond są w `local/r9-profile-tools/`. Instalacja właściciela nie została zmieniona.

## R9 · weryfikacja D-185 — zapis po 64 KiB (2026-10-12)

Zrealizowano wyłącznie D-185, w commicie `143d6f1`: pracownik zapisuje każdą porcję 1 MiB przez wywołania po najwyżej 64 KiB. SHA-256 pozostaje liczony na całej porcji po udanym zapisie. Trzy bufory, kolejka jednej porcji, liczba wątków, natychmiastowy prefiks, flush, granica odpowiedzi HTTP 200, odzyskiwanie prefiksu i `sync_all` pozostają zgodne z poprzednimi decyzjami. Nie zmieniano protokołu, kryptografii ani profilu release.

### Poprawność i błędy

- Pięć testów `ChunkOutput` sprawdza limit wywołań zapisu, pełne demonstracyjne bajty i niepełną porcję końcową, SHA-256, natychmiastowy prefiks 64 KiB, trzy tożsamości buforów oraz opróżnienie przy Drop. Kontrolowany błąd drugiego zapisu zachowuje pierwsze 64 KiB i oryginalny kod systemowy, bez dopisania reszty porcji.
- Nowy natywny test `second_bounded_write_failure_resumes_the_real_prefix_and_hash` blokuje plik Windows od 128 KiB. Po pierwszym natychmiastowym prefiksie pracownik zapisuje pierwsze 64 KiB następnej porcji, a jej drugi zapis zawodzi. Dysk zachowuje dokładnie 128 KiB; po odblokowaniu i restarcie magazyn zwraca ten offset, wznawia odbiór i zatwierdza pełne bajty oraz właściwe SHA-256 pliku 2 MiB + 211 bajtów.
- Istniejący test nieudanego flush nadal sprawdza odmowę odzyskania podczas blokady, poprawny prefiks i wznowienie. Wszystkie 26 testów `DiskStorage` przeszło. Nie zmieniano asercji granic protokołu ani testów architektonicznych.

### Warunki i jedyna seria

Zbudowano zwykły release Ciemni i obu sond, bez `resource-profile`, przed pomiarem. Pełny Runtime miał historię 100 000 odbiorów, zamknięte parowanie i włączone odbieranie. W nowym `local/r9-bounded-write-native/` wykonano dokładnie trzy świeże UPLOAD 1 GiB metodą D-171/D-179/D-180, bez ponawiania transferów i bez dodatkowej diagnostyki. Buildy i testy nie działały podczas serii; instalacja i aplikacje właściciela pozostały bez ingerencji.

Wolumin NTFS miał 499,499 GB; system zgłaszał SSD Healthy/OK. Migawki CIM bezpośrednio przed klientami:

| Próba | Czas lokalny (CEST) | CPU wszystkich rdzeni | Wolny RAM | Wolne miejsce SSD | Kolejka dysku | Odczyt / zapis dysku | Odczyty stron/s |
|---|---|---|---|---|---|---|---|
| 1 | 12:18:39 | 33% | 5,747 GB | 22,008 GB | 0 | 0,818 / 2,177 MB/s | 0 |
| 2 | 12:18:59 | 18% | 5,681 GB | 22,006 GB | 0 | 0 / 4,719 MB/s | 18 |
| 3 | 12:19:20 | 22% | 5,613 GB | 22,005 GB | 0 | 3,627 / 0 MB/s | 0 |

Są to chwilowe odczyty systemu, a nie profil całego transferu. Nie ustalają wpływu aplikacji właściciela ani przyczyny opóźnień. W tej serii nie użyto liczników pełnej ścieżki, więc nie przypisujemy poszczególnych opóźnień do I/O na podstawie samej szybkości.

| Próba | Otwarcie/deklaracja i bufor | Strumień | Commit/finish | Cała operacja | Strumień MB/s | Trwały odbiór MB/s | Długość / SHA-256 | Próg 200 MB/s |
|---|---|---|---|---|---|---|---|---|
| 1 | 0,496 s | 8,232 s | 3,677 s | 12,406 s | 130,434 | 86,551 | zgodne | niezaliczony |
| 2 | 0,495 s | 8,889 s | 2,698 s | 12,082 s | 120,794 | 88,869 | zgodne | niezaliczony |
| 3 | 0,553 s | 8,546 s | 2,862 s | 11,961 s | 125,648 | 89,773 | zgodne | niezaliczony |

W każdym przypadku potwierdzenie miało `via=UPLOAD`, a niezależny odczyt sprawdził SHA-256 i długość 1 073 741 824 bajtów. Źródło i odebrany plik usunięto dopiero po tej kontroli. CPU sondy wyniosło 6,469 / 6,641 / 6,859 s, CPU klienta 7,156 / 7,266 / 7,641 s; cały proces klienta trwał 18,885 / 19,057 / 19,437 s. Te przedziały obejmują przygotowanie i niezależną weryfikację, więc nie są kosztem samego strumienia. Drobne różnice sum czasów w tabeli wynikają z zaokrąglenia wyjścia klienta do milisekund.

Pole `ClientExitCode` lokalnego skryptu Windows PowerShell 5.1 zwróciło `null` dla procesów po `WaitForExit`; nie jest dowodem kodu zakończenia. Klasyfikacja szybkości opiera się na liczbowych wynikach klienta, a jego stderr dla każdej próby zawiera wyłącznie odmowę progu 200 MB/s po poprawnej niezależnej weryfikacji. Nie ponawiano prób dla uzyskania kodów. Wynik skryptu `False` jest zgodny z trzema niezaliczonymi wynikami liczbowymi, ale samo to pole nie służy zaliczeniu bramki.

Pomiar pamięci całej serii trwał 90,002 s i zebrał 804 próbki: maksymalnie zaobserwowano 20,316 MB, a szczyt od startu wyniósł 20,345 MB; limit 50 MB zaliczony. CPU w tym przedziale wyniosło 22,1870% jednego rdzenia; aktywny transfer nie ma limitu CPU. Sondę zamknięto normalnym `--stop`; sprawdzono brak pozostawionych `.jpg` i `.part`. Surowe migawki, logi, `report.json`, `transfer-memory.json` i stan pozostają wyłącznie pod `local/r9-bounded-write-native/`, skrypt odmawiający ponowienia pod `local/r9-bounded-write.ps1`.

### Wynik i granice wniosku

**D-185 nie zaliczyła szybkości.** Nie wykazała, że mniejsze wywołania rozwiązują zatrzymania zmierzone w D-183. Dzisiejsze wyniki są niższe od poprzedniej bazy 146,763 MB/s, ale inne warunki i brak pary bazowej w tej sesji nie pozwalają przypisać całej różnicy zmianie rozmiaru zapisu. Wymagany strumień 1 GiB musi trwać najwyżej 5,369 s; dzisiaj trwał 8,232–8,889 s. Dalsza przebudowa musi usunąć około 2,86–3,52 s, a jej skuteczności nie można zagwarantować na podstawie obecnych danych.

Zgodnie z D-183 nie rozpoczęto kolejnej drobnej optymalizacji ani dodatkowej serii. R9, kategoria R i wydanie 0.3.0 pozostają otwarte, wersja wynosi 0.2.0. Końcowy pomiar spoczynku 600 s i zamknięcie kategorii czekają na spełnienie bramki albo jawną decyzję właściciela zmieniającą wymaganie; poprzedni pomiar R8 nie zastępuje końcowej kontroli po przyszłej zmianie.

Walidacja: release Ciemni i sond, pełne 346 testów Rust bez pominięć, dodatkowe pięć testów zapisu z `resource-profile`, fmt/clippy workspace i sondy, repo-guard, oba generatory, dziewięć kontroli PE, wszystkie 67 ramek ikon i limit rozmiaru przeszły. EXE ma 2 775 552 bajty. Log regresji jest w `local/r9-bounded-write-native/workspace-tests.log`. [CI poprawki 143d6f1](https://github.com/NightBossman/Klisza/actions/runs/38235690188) zakończyło się powodzeniem: rust-windows-release, rust-windows-test, rust-linux oraz android.

### Warianty dalszej pracy do decyzji właściciela (D-186)

**A · Zachować 200 MB/s i przebudować potok odbioru.** Proponowany zakres obejmuje sesję zapisu dla aktywnego pliku, utrzymującą uchwyt, SHA-256 i najwyżej trzy bufory pomiędzy PUT, zamiast ponownego otwarcia i tworzenia/join pracownika na każdym z 128 PUT. Sesji mogą być najwyżej dwie; przejęcie miejsca przez inny plik zamyka poprzednią po opróżnieniu. Pauza, błąd, utrata połączenia, anulowanie, zatwierdzenie i zamknięcie aplikacji również zwalniają sesję. Nie ma odpytywania ani nowych timerów.

Przebudowa dodaje do `DiskOps` przenośny kontrakt przygotowania wyjścia i jego rezerwacji, a Windows realizuje alokację na utrzymywanym uchwycie bez sztucznego zwiększania EOF. Obecny test D-185 wykazał utratę rezerwacji po zamknięciu uchwytu, dlatego sama rezerwacja na każdej granicy PUT jest niewystarczającą hipotezą. Windows udostępnia osobną wielkość alokacji przez [FILE_ALLOCATION_INFO](https://learn.microsoft.com/en-us/windows/win32/api/winbase/ns-winbase-file_allocation_info) i [SetFileInformationByHandle](https://learn.microsoft.com/en-us/windows/win32/api/fileapi/nf-fileapi-setfileinformationbyhandle); większa alokacja musi pozostawić EOF równy rzeczywiście zapisanemu prefiksowi. Skuteczność utrzymania rezerwacji wymaga własnego natywnego testu w nowej sesji.

Oczekiwanie sieci na miejsce w kolejce i zakończenie zapisu otrzymuje asynchroniczny most do pracownika, aby blokujący `send`/`join` nie zatrzymywał całego wątku Tokio. Zmiana obejmuje `server/storage.rs`, obsługę PUT/UploadGuard w `server/http.rs`, `storage/chunk_output.rs`, `storage/disk_storage.rs`, `storage/platform.rs`, WindowsDisk i ManagedStorage oraz adaptery magazynów testowych. Zapis pozostaje buforowany; bezpośrednie I/O jest poza tą propozycją, bo wymaga wyrównania bufora, offsetu i długości do sektorów, również dla końcowych bajtów ([wymagania Windows](https://learn.microsoft.com/en-us/windows/win32/fileio/file-buffering)). Samo przełączenie na overlapped I/O także nie gwarantuje przyspieszenia i wymaga zachowania buforów do zakończenia operacji ([dokumentacja Windows](https://learn.microsoft.com/en-us/windows/win32/fileio/synchronous-and-asynchronous-i-o)).

| Część przebudowy | Koszt szacunkowy | Dowód ukończenia |
|---|---|---|
| Cykl życia sesji i kontrakt adapterów | 1–2 sesje | Limit dwóch sesji, zmiana pliku/połączenia, zwolnienie przy pauzie, commit, cancel i shutdown; działający build po każdym kroku |
| Uchwyt Windows i rezerwacja bez zmiany prefiksu | 1 sesja | Natywna alokacja utrzymana pomiędzy PUT, rzeczywisty EOF po błędzie/restarcie, kontrolowane odmowy miejsca i dostępu |
| Asynchroniczny most kolejki i zakończenia | 1–2 sesje | Drugi klient i polecenia reagują podczas zablokowanego zapisu; ograniczona pamięć i poprawne zakończenie przy anulowaniu |
| Pełna regresja, jedna seria i zamknięcie po sukcesie | 2–3 sesje | Trzy świeże próby ≥200 MB/s, pełne bajty/SHA-256, trwały odbiór, pamięć, spoczynek 600 s, CI i wspólne wydanie |

Szacunek całego wariantu A: **6–8 sesji po najwyżej 40 minut, około 4–5 godzin 20 minut pracy**, z niepewnością wynikającą z przebudowy interfejsu magazynu i Windows. W pierwszej sesji powstaje uzgodniony kontrakt i test rezerwacji; gdy test nie potwierdzi hipotezy, kończymy tę część raportem i korygujemy zakres, zamiast wdrażać resztę bez dowodu. Warunki HTTP 200, rzeczywisty prefiks, kontrola sygnatury, pełne SHA-256 i `sync_all` przed potwierdzeniem pozostają obowiązkowe. Sukces szybkości wymaga pomiaru; ta propozycja go nie obiecuje.

**B · Formalnie zmienić wymaganie i zaakceptować obecny zakres wydajności.** Konkretny wariant do zatwierdzenia: CI-ZASOBY-4 wymaga co najmniej **100 MB/s w każdej z trzech świeżych prób UPLOAD 1 GiB** z zapisem i SHA-256; 200 MB/s pozostaje celem. Metoda D-171/D-179/D-180, niezależne długości/skróty, osobne czasy trwałego odbioru, `sync_all`, limit pamięci 50 MB, spoczynek i limit EXE pozostają. Próg 100 MB/s daje margines wobec obserwowanego minimum 120,794 MB/s, ale oznacza zgodę na limit dwukrotnie mniej wymagający niż obecny. Nie potwierdza pierwotnego założenia, że ograniczeniem zawsze będzie sieć.

Wariant B wymaga jawnej decyzji właściciela, wpisu w dzienniku, aktualizacji SPEC-CIEMNIA, planu, mapy testów i bramki sondy. Następnie agent wykonuje jedną nową serię według nowej bramki, pełną regresję, spoczynek 600 s i zamknięcie R/wydanie 0.3.0. Szacunek: **2–3 sesje, około 80–120 minut pracy**. Dzisiejszej serii nie zaliczamy wstecz pod innym progiem; SPEC-CIEMNIA nadal wymaga 200 MB/s. Jeżeli pierwotne 200 MB/s ma pozostać warunkiem wydania, wybór to A; B jest świadomą zmianą oczekiwania produktu, nie poprawką pomiaru.

## R9 · samodzielny pomiar granic PUT i decyzja D-187 (2026-10-12)

Przed wyborem wariantu wykonano samodzielny program pomiarowy poza Ciemnią i siecią: release, `ring` 0.17.14, bufor 1 MiB wyrównany do 4096 bajtów, 1 GiB na tym samym woluminie NTFS 499,499 GB z 22,055 GB wolnego miejsca (4,4%). Komputer ma 4 rdzenie i 4 wątki generacji Haswell, bez instrukcji SHA. TRIM i ochrona w czasie rzeczywistym były włączone. Przed pomiarem CIM pokazał CPU 11% i 7,93 GB wolnego RAM. Każdy tryb tworzył i usuwał własny plik 1 GiB; między trybami odczekano 5–8 s. Wynik nie zalicza CI-ZASOBY-4.

| Tryb | Strumień | sync_all | Obserwacja |
|---|---|---|---|
| Samo SHA-256 | 394,0 / 396,2 MB/s | — | 2,710–2,725 s na 1 GiB, połowa budżetu 5,369 s |
| Sam zapis buforowany, wywołania 64 KiB | 1050,2 MB/s | 3,697 s | najdłuższy zapis 25 ms |
| Sam zapis buforowany, wywołania 1 MiB | 1557,3 MB/s | 4,853 s | najdłuższy zapis 28 ms |
| Zapis niebuforowany (`FILE_FLAG_NO_BUFFERING`), 1 MiB | 274,9 / 224,4 MB/s | 0,020 / 0,019 s | fizyczna szybkość SSD przy jednym żądaniu w kolejce |
| Zapis 64 KiB i SHA-256 szeregowo, jeden uchwyt | 288,7 / 289,2 MB/s | 2,281 / 1,671 s | najdłuższy zapis 5 ms |
| To samo, zamknięcie i otwarcie append co 8 MiB | 203,6 / 202,1 MB/s | 1,681 / 0,933 s | otwieranie łącznie 1,456 / 1,359 s |
| Zapis 1 MiB i SHA-256 szeregowo, jeden uchwyt | 325,5 / 346,9 MB/s | 1,893 / 1,577 s | najdłuższy zapis 9 ms |
| Zapis 1 MiB i SHA-256 w osobnym wątku | 394,7 / 400,4 MB/s | 0,451 / 1,442 s | górna granica wyznaczona przez SHA-256 |

Ponowne otwarcie pliku co 8 MiB odtwarza wzorzec granic PUT Ciemni. Zwykle trwa krótko, ale w seriach zajmuje po 70–100 ms, w okolicach 224, 560–700 i 850–990 MiB. Odpowiada to klastrom zatrzymań D-183 w okolicach 280, 560 i 840 MiB. Na utrzymanym uchwycie, przy tym samym tempie zapisu i SHA-256, nie wystąpił żaden zapis dłuższy niż 9 ms. Pomiar nie rozróżnia, czy opóźnienie otwierania wynika z zapisu leniwego pamięci podręcznej Windows, czy ze skanowania pliku przy zamknięciu; dla poprawki nie ma to znaczenia, bo usuwa ona samo ponowne otwieranie.

Wnioski dla dalszej pracy:

- Rozdzielenie faz z części 1/2 mierzyło zapis z SHA-256 jednym ciągiem na jednym uchwycie (290,107 MB/s) i dlatego nie odtwarzało straty na granicach PUT.
- Rezerwacja alokacji z wariantu A nie jest potrzebna: utrzymany uchwyt bez rezerwacji nie miał zatrzymań.
- Zapis niebuforowany ograniczyłby strumień do fizycznej szybkości SSD przy prawie pełnym woluminie, 224,4–274,9 MB/s, bez zapasu na SHA-256 i obciążenie.
- Wywołania 64 KiB z D-185 kosztują 11–17% przepustowości pracownika względem 1 MiB.
- SHA-256 jest twardym kosztem około 2,7 s na 1 GiB, więc każda szeregowa przerwa w potoku od razu narusza próg. Zapas daje dopiero potok bez granic PUT: szacunkowo 280–320 MB/s, a z SHA-256 równolegle do zapisu do około 395 MB/s. To szacunek z pomiaru samodzielnego, nie wynik Ciemni.

Właściciel wybrał okrojony wariant A (D-187): sesję zapisu utrzymywaną między PUT tego samego pliku, powrót do zapisu porcji 1 MiB i warunki wstępne próby. Zakres, kolejność i kryteria są w opisie etapu R10 w `docs/plans/LOOP-1.md`. Program pomiarowy i surowe wyniki pozostają w ignorowanym `local/r9-iobench/`; część 1 R10 przenosi porównanie jednego uchwytu i ponownego otwarcia do `resource_transfer diagnose`.

## R10 · część 1/3 — sesja zapisu ukończona (2026-10-12)

Potwierdzenie przed wdrożeniem opisane na początku wyników dało 348,522 MB/s na jednym uchwycie i 243,246 MB/s z otwieraniem co 8 MiB, przy zgodnych niezależnych SHA-256 i długościach. Wdrożenie w `86fac8f` utrzymuje uchwyt, pracownika, kontekst SHA-256 i trzy bufory 1 MiB między PUT. Pierwsze 64 KiB pozostaje zapisywane natychmiast; pełna porcja jest zapisywana przez write_all 1 MiB, cofając D-185. Koniec PUT przekazuje nawet pustą barierę, czeka na zapis i SHA-256, a HTTP 200 zachowuje sesję. Commit zamyka sesję przed sync_all; potwierdzenie odbioru nadal powstaje po trwałej publikacji/dzienniku.

`e5262ff` uzupełnił testy zamknięć i odzyskiwania oraz zamykanie przy utracie nasłuchu. Limit dwóch sesji nie wypiera trwającego PUT; trzeci plik zamyka bezczynną sesję o najmniejszym fileId. Koniec połączenia zamyka tylko sesje, których nadal jest ostatnim właścicielem, a nowy poprawny PUT przejmuje własność (D-188). Przerwanie, błędy, cancel, pauza, zmiana folderu, rename i koniec serwera także zwalniają zasoby. Przy błędzie zapisu magazyn odtwarza offset, strażnika i SHA-256 z rzeczywistego prefiksu; nieudany odczyt wymusza ponowne odtworzenie przed wznowieniem.

| Kontrola | Dowód |
|---|---|
| Bariera, pracownik i trzy bufory | Cztery testy ChunkOutput, także pod resource-profile: powtarzane bariery zachowują identyfikator pracownika, ograniczenie buforów, zapisane bajty i końcowy SHA-256; Drop opróżnia kolejkę, a awaria zachowuje pierwotny błąd dysku. |
| Kolejne PUT bez open | `consecutive_requests_reuse_the_native_handle_until_session_close`: Windows odmawia wyłącznego otwarcia po końcu PUT; przeniesienie .part przy zachowanym uchwycie nie przerywa następnego PUT. Po close_session wyłączne otwarcie działa, a końcowy odbiór jest zgodny. |
| Limit i wszystkie zamknięcia magazynu | `sessions_evict_idle_files_without_exceeding_two_active_writers` oraz `every_session_close_drains_bytes_and_releases_the_native_handle`: dwie aktywne sesje blokują trzeci PUT; bezczynna zostaje wyparta. Natywne dowiązanie pliku sprawdza zwolnienie uchwytu po close/all, zmianie folderu, rename, Drop, commit, cancel, błędzie sygnatury, wyparciu oraz przekroczeniu rozmiaru; wznowienie zachowuje SHA-256. |
| Błędy i rzeczywisty prefiks | LockFileEx sprawdza nieudany flush, pierwszy pełny zapis 1 MiB i późniejszy zapis. W porównaniu z D-185 prefiks błędnego pierwszego pełnego wywołania wynosi 64 KiB; po udanej wcześniejszej porcji pozostaje 64 KiB + 1 MiB. Restart/wznowienie kończą się zgodnymi bajtami i SHA-256. |
| Połączenia i pauza | Trzy dodatkowe testy serwera: sukces kończy się barierą, przerwanie zamyka sesję bez sukcesu, przejęcie chroni przed końcem starego połączenia; pauza, aktualizacja, zapomnienie i shutdown zamykają sesje między PUT. |
| Natywne zakończenie HTTPS/mock-phone | `native_write_sessions_release_handles_after_connection_and_server_teardown`: rzeczywisty DiskStorage, TLS i klient sprawdzają wyłączne otwarcie po rozłączeniu, pauzie, shutdown oraz przerwaniu, a także utrzymanie uchwytu po końcu starszego połączenia. W każdym wariancie niezależne bajty/prefiks i końcowy SHA-256 po wznowieniu są zgodne, także po restarcie. |

Release Ciemni i sond przeszedł; wydawany EXE ma **2780672 bajty**. Pełny `cargo test -q --locked --workspace` na Windows przeszedł: **351 testów, 0 pominiętych**; dodatkowo cztery testy pracownika z resource-profile. Pierwszy przebieg w sandboxie odmówił dostępu do izolowanych testowych kluczy rejestru (kod 5); pełne ponowienie z dostępem do tych kluczy przeszło bez zmian testów. Fmt, clippy wszystkich celów i sondy instrumentowanej, repo-guard, oba generatory, 67 ramek ikon, 9 kontroli PE, 22 kontrole wydań, 10 kontroli skryptu pomiarowego i 9 kontroli generatorów przeszły. Poprawiono filtr CI testów instrumentowanych z nieistniejącego storage::chunk_output na storage::disk_storage::chunk_output, aby rzeczywiście uruchamiał cztery testy. [CI kodu e5262ff](https://github.com/NightBossman/Klisza/actions/runs/38248978614) jest zielone we wszystkich czterech zadaniach: Android, Linux, release Windows i testy Windows.

Nie wykonywano serii świeżych UPLOAD w tej części. Diagnostyka nie zalicza CI-ZASOBY-4; część 2/3 przeprowadzi jedną serię trzech prób przy warunkach D-187. Próg 200 MB/s, pamięć 50 MB i sync_all pozostają obowiązkowe. R i wydanie 0.3.0 czekają na części 2/3 i 3/3; wspólna wersja pozostaje 0.2.0.

## R10 · część 2/3 — szybkość zaliczona (2026-10-13)

Wykonano dokładnie jedną serię trzech świeżych UPLOAD po 1 073 741 824 bajty, na niezmienionym kodzie sesji zapisu z `e5262ff`, metodą D-171/D-179/D-180. Sonda release korzystała z pełnego Runtime, WindowsDisk, TLS 1.3 i historii 100 000 odbiorów. Każda próba obejmowała wszystkie PUT z przygotowanego bufora, rzeczywisty zapis i przyrostowy SHA-256; klient po trwałym odbiorze niezależnie odczytał cały plik, sprawdził długość/skróty i usunął własne dane demonstracyjne. Wszystkie trzy zakończyły się kodem 0; żadnej rozpoczętej próby nie powtórzono.

| Próba | CPU przed próbą, średnia 10 odczytów CIM co 1 s | Wolny RAM (GB) | Strumień (s) | Strumień (MB/s) | Otwarcie paczki i przygotowany bufor (s) | Commit/finish (s) | Cała operacja (s) | Trwały odbiór (MB/s) | Długość / SHA-256 |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 13,9% | 9,691 | 3,372 | **318,464** | 0,533 | 6,561 | 10,466 | 102,596 | zgodne |
| 2 | 11,1% | 9,658 | 3,427 | **313,278** | 0,456 | 6,099 | 9,983 | 107,561 | zgodne |
| 3 | 14,7% | 9,672 | 3,550 | **302,470** | 0,454 | 4,732 | 8,736 | 122,910 | zgodne |

Przed każdą próbą nie działały buildy ani testy, a RAM przekraczał wymagane 2 GB. Początkowe odczyty CPU 18,8–20,5% wstrzymały start pierwszej próby do uzyskania 13,9%; nie zatrzymywano aplikacji właściciela. Pierwsze uruchomienie sondy w sandboxie nie uzyskało dostępu do CIM i zakończyło się przed jakimkolwiek UPLOAD; właściwa seria została wykonana z dostępem do liczników systemowych. Dziesięć odczytów, czas startu, kod zakończenia i raport każdej próby są w ignorowanym `local/r10-speed-baseline-cim/`; pomocniczy skrypt i log regresji w `local/r10-speed/`.

**CI-ZASOBY-4 w zakresie szybkości jest zaliczone:** każda z trzech prób przekroczyła 200 MB/s. Trwały odbiór pozostaje osobnym, wolniejszym wynikiem zgodnie z D-171; `sync_all` przed potwierdzeniem nie zmieniono. Nie uruchamiano poprawki zapasowej SHA-256 równolegle z zapisem ani drugiej serii. Wynik dowodzi spełnienia progu w warunkach D-187, bez przypisywania całej poprawy względem R9 wyłącznie sesji zapisu: warunki obciążenia komputera też były inne.

Szczyt zestawu roboczego od startu, odczytany po kolejnych próbach, wyniósł 19,612 / 19,743 / 19,743 MB. Jest poniżej limitu 50 MB, ale te odczyty nie zastępują końcowego pomiaru skryptem w trybie Transfer z części 3/3. Sonda została normalnie zakończona przez polecenie stop; końcowego spoczynku 600 s w tej części nie wykonywano.

Build release Ciemni oraz obu sond przeszedł; EXE ma **2780672 bajty**. Pełna regresja Windows `cargo test -q --locked --workspace`: **351 testów, 0 pominiętych**. Fmt, repo-guard, oba generatory, 9 kontroli PE, 67 ramek ikon, limit EXE, 22 kontrole wydań i 10 kontroli skryptu pomiarowego przeszły. [CI stanu wejściowego f9e9a64](https://github.com/NightBossman/Klisza/actions/runs/38249659817) jest zielone; część 2/3 zmienia wyłącznie dokumentację wyników. Końcowa regresja/zasoby/CI, zamknięcie kategorii R i wydanie 0.3.0 należą do części 3/3. Wersja pozostaje 0.2.0.

## R10 · część 3/3 — końcowe zasoby, część otwarta (2026-10-13)

Przygotowano wspólną wersję 0.3.0 (versionCode 300) w `ea002c0`; kod sesji zapisu pozostaje z `e5262ff`, bez poprawki zapasowej. Sonda oraz klient są zbudowane w release. Sonda używa pełnego Runtime i WindowsDisk, historii 100 000 odbiorów, zamkniętego parowania i włączonego odbierania. Dane i skrypty są w ignorowanym `local/r10-final-resources/` oraz `local/r10-final-{resources,memory}.ps1`, bez zmiany instalacji właściciela.

### Pamięć transferu (D-189)

Pomiar `measure-ciemnia.ps1 -Mode Transfer -DurationSeconds 90 -SampleIntervalMilliseconds 100` objął jeden świeży UPLOAD 1 GiB oraz trwały odbiór i niezależny odczyt SHA-256. Trwał **90,019 s**, zebrał **787 próbek**, a maksymalny zestaw roboczy wyniósł **19 709 952 bajty** i szczyt od startu **19 714 048 bajtów (19,714 MB)**. Limit 50 000 000 bajtów jest zaliczony; licznik szczytu obejmuje także skoki pomiędzy próbkami. Przyrost CPU sondy wyniósł 5,625 s; ograniczenie CPU spoczynku nie dotyczy tej fazy.

Warunki D-187 tuż przed transferem: średnie CPU **13,0%** z dziesięciu odczytów CIM co 1 s, wolny RAM **7,162 GB**, liczba buildów/testów **0**. Wcześniejsze odczyty nie spełniały limitu CPU i nie rozpoczęto wtedy żadnej próby; nie zatrzymywano aplikacji właściciela. Jeden plik miał **1 073 741 824 bajty**, `via=UPLOAD` i zgodne niezależne SHA-256/długość. Otwarcie/deklaracja i bufor zajęły 0,538 s, strumień 3,640 s (**295,003 MB/s**), commit/finish 5,812 s, całość 9,990 s (**107,479 MB/s**). Klient zakończył się kodem 0 i usunął własny plik wzorcowy oraz odebrany plik po weryfikacji.

To osobny pomiar pamięci, bez ponowienia zaliczonej serii trzech prób z części 2/3. Po pełnym pomiarze Transfer rozpoczęto spoczynek 600 s na tej samej sondzie.

### Regresja przed pomiarami

Lokalnie przeszły: **351 testów Rust, 0 pominiętych**, dodatkowe **4 testy instrumentowanego ChunkOutput**, release Ciemni i obu sond, fmt/clippy workspace oraz instrumentowanej sondy, repo-guard, oba generatory, **9 kontroli PE**, **67 ramek ikon**, **9 kontroli generatorów**, **22 kontrole wydań** i **10 kontroli skryptu pomiarowego**. EXE ma **2 780 672 bajty**. Android debug/release, testy JVM, granice modułów i lint przeszły; gotowy APK ma wersję 0.3.0/kod 300, poprawny podpis release i `assets/dexopt/baseline.prof`. Pierwszy build Androida zablokowały uprawnienia piaskownicy do SDK i plików tymczasowych; ta sama kontrola poza piaskownicą przeszła, bez zmiany kodu lub narzędzi.

[CI ea002c0](https://github.com/NightBossman/Klisza/actions/runs/38379587637) zakończyło się sukcesem we wszystkich czterech zadaniach: Android, Rust/Linux, testy Windows i release Windows. Obejmuje kod wersji 0.3.0 użyty w pomiarach; dalsze zmiany dotyczą dokumentacji wyników i changeloga.

### Spoczynek — limit pamięci niezaliczony

`measure-ciemnia.ps1 -Mode Idle -DurationSeconds 600` zakończył pełny pomiar **600,017 s** i zebrał **594 próbki**. Przyrost CPU wyniósł **0,000 s (0,0000% jednego rdzenia)**, zaliczając limit CPU. Maksymalny zestaw roboczy wyniósł **16 502 784 bajty (16,503 MB)**, przekraczając limit **15 000 000 bajtów o 1 502 784 bajty**. `Passed=false`; CI-ZASOBY-1 pozostaje niezaliczone. Po około sześciu minutach pamięć nadal wynosiła 16 310 272 bajty, a proces miał trzy wątki. Sonda została normalnie zakończona poleceniem stop, kod zakończenia 0; wynik i migawka są w `local/r10-final-resources/{idle,idle-diagnostic-snapshot}.json`.

Przegląd kodu potwierdza, że commit usuwa sesję z `chunk_outputs`, `finish` kończy pracownika, a Drop zwalnia bufory i odbiornik kanału. Testy zwalniania uchwytów oraz niezależne usunięcie odebranego pliku przez klienta przeszły. Nie wskazują one jednak źródła nadmiarowego zestawu roboczego; nie przypisujemy przekroczenia samym buforom sesji.

### Krótkie porównanie bez transferu — diagnostyka

Po zakończeniu pełnego pomiaru uruchomiono osobną, świeżą sondę tego samego release z historią 100 000 odbiorów i kontrolą HTTPS, bez UPLOAD. Trzy odczyty co 2 s dały **15 867 904 bajty (15,868 MB)**, prywatną pamięć 52 457 472 bajty i osiem wątków. Następnie normalnie zamknięto sondę i uruchomiono ją ponownie na istniejących danych, bez ponownego generowania historii. Trzy odczyty co 2 s dały **15 192 064 bajty (15,192 MB)**, prywatną pamięć 52 350 976 bajtów i osiem wątków. Oba procesy zakończyły się normalnie z kodem 0; surowe wyniki są w `local/r10-idle-baseline/{baseline,restart-baseline}.json`.

To krótkie migawki po starcie, bez zaliczenia spoczynku 600 s. Różnica 675 840 bajtów pokazuje wpływ pierwszego uruchomienia i przygotowania sondy; nie rozdziela generowania historii, tworzenia tożsamości, alokatora, adapterów Windows i innych składników Runtime. Także restart bez transferu chwilowo przekracza 15 MB, więc hipoteza o samych buforach sesji jest niewystarczająca. Dokładna przyczyna pozostaje nierozstrzygnięta. Diagnoza D-190 poniżej rozstrzyga tę różnicę: jest skutkiem pierwszego uruchomienia świeżo skopiowanego EXE, a nie przygotowania sondy ani Runtime.

### Stan zamknięcia

R10 · część 3/3 i kategoria R pozostają otwarte. Wersja 0.3.0/kod 300 jest przygotowana i sprawdzona, ale **nie utworzono changeloga 0.3.0, tagu ani wydania**. Seria szybkości z części 2/3 oraz końcowy limit pamięci Transfer pozostają zaliczone; CPU spoczynku także. Następny krok to rozdzielenie pamięci przygotowania sondy i właściwego Runtime oraz ustalenie źródła przekroczenia przed jedną uzasadnioną poprawką. Nie podnosimy limitu 15 MB ani nie przycinamy zestawu roboczego dla wyniku pomiaru. Po poprawce konieczne są właściwa regresja, ponowne końcowe zasoby i dopiero zamknięcie/wydanie w budżecie D-187. Nie wdrożono kolejnej optymalizacji ani poprawki zapasowej SHA-256 w tej sesji. Opisany tu następny krok zastąpiła diagnoza D-190 poniżej.

## R10 · część 3/3 — diagnoza przekroczenia spoczynku (2026-10-13)

Diagnozę wykonano na polecenie właściciela, poza Codexem i bez zmian w kodzie. Użyto tej samej sondy release co w części 3/3 (2 719 232 bajty) z historią 100 000 odbiorów, zamkniętym parowaniem i włączonym odbieraniem. Po `check` każda konfiguracja odebrała jeden świeży UPLOAD 1 GiB ze zgodnym SHA-256 i długością. Następnie przeszła pełny pomiar `measure-ciemnia.ps1 -Mode Idle -DurationSeconds 600`. Zestaw roboczy rozbito na moduły, sterty, stosy i bloki prywatne przez QueryWorkingSet i VirtualQueryEx. Skrypty, migawki i surowe wyniki są w ignorowanym `local/ws-diag/`; dane sond usunięto po normalnym `--stop`.

### Wynik

| Konfiguracja | Odpowiada | Po starcie | Po UPLOAD | Spoczynek 600 s, maks. | CI-ZASOBY-1 |
|---|---|---|---|---|---|
| A · osobny pulpit Windows: bez ikony w zasobniku i bez obcych bibliotek; pierwsze uruchomienie świeżej kopii EXE | R8 w piaskownicy: 14,00 / 14,410 MB | 14,057 MB | 14,529 MB | **14,541 MB** | zaliczone |
| B · pulpit właściciela: ikona i nakładka RTSS; pierwsze uruchomienie świeżej kopii | R10 część 3/3: 15,868 / 16,503 MB | 15,684 MB | 16,175 MB | **16,175 MB** | niezaliczone |
| C · jak B, bez bibliotek spoza Microsoftu | — | 15,217 MB | 15,864 MB | **15,925 MB** | niezaliczone |
| D · jak C, EXE uruchamiany już wcześniej | codzienna praca bez nakładki | 14,344 MB | 14,987 MB | **14,987 MB** | zaliczone, zapas 12 736 B |

CPU spoczynku w każdej konfiguracji wynosiło 0,0000% jednego rdzenia. Sonda R8 (stan `e0d1544`) w warunkach B miała 15,831 MB po starcie i 16,380 MB po UPLOAD, wobec 15,684 / 16,175 MB dla R10. **Kod R10, w tym sesja zapisu, nie zwiększył pamięci spoczynku.** Przekroczenie wynika z warunków pomiaru.

### Składniki różnic

| Składnik | Wpływ na zestaw roboczy | Dowód |
|---|---|---|
| Ikona w zasobniku | około 1,16 MB | Udane `Shell_NotifyIconW` ładuje windows.storage.dll (578 KB), shcore.dll (135 KB), shlwapi.dll (119 KB) i Wldp.dll (61 KB) oraz dodatkowe strony shell32, kernel32 i NLS. Na osobnym pulpicie dodanie ikony się nie udaje, sonda pracuje dalej bez niej i tych modułów nie ma. Mały program testowy z `NIM_ADD` i bez niego potwierdza zależność. |
| Nakładka RivaTuner Statistics Server (MSI Afterburner) | około 0,5 MB netto oraz około 48 MB PrivateBytes | Wstrzykuje RTSSHooks64.dll, a z nią setupapi, cfgmgr32 i winmm, do każdego procesu z oknami na pulpicie właściciela. Obraz tej biblioteki ma 48 MB, stąd 52,5 MB prywatnej pamięci w migawce części 3/3; bez niej sonda ma 4,2–4,8 MB. |
| Pierwsze uruchomienie świeżo skopiowanego EXE | około 0,75 MB | Cały obraz sondy (2,74 MB, łącznie z .pdata i .reloc) pozostaje w zestawie roboczym; przy kolejnym uruchomieniu tylko używane strony (1,97–1,99 MB). To samo powtarza się dla programu 168 KB (168 / 82 KB). Wszystkie pomiary R8–R10 kopiowały sondę bezpośrednio przed startem. |
| Transfer przed spoczynkiem | +0,45–0,65 MB | Sterta i bloki prywatne po UPLOAD, jednakowo dla kodu R8 i R10. |
| Indeks odbiorów | 1,6 MB | `Vec<([u8; 8], u64)>`, 100 000 × 16 B. Największy własny blok procesu. |
| Generowanie historii w procesie sondy | brak | Restart na istniejącej historii bez generowania: 14,40 MB, wobec 14,32 MB z generowaniem (rozrzut). |

Pozostałe około 9 MB zestawu roboczego to współdzielone strony bibliotek Windows; obraz EXE zajmuje 1,97–2,74 MB.

### Wcześniejsze wyniki

- Oba zaliczone spoczynki R8 (14,00 MB w `local/r8-idle-final/` i 14,410 MB w `local/r8-coalesced-worker/`) zmierzono z sondą działającą jako konto piaskownicy Codexa. Wskazuje na to właściciel pliku `ready`, który zapisuje sama sonda. Proces nie działał na pulpicie właściciela, więc nie miał ikony ani nakładki. Te wyniki **nie są reprezentatywne** dla CI-ZASOBY-1. W `local/r8-native-host/` i w całym R10 sonda działała jako konto właściciela.
- Ta sama różnica środowiska występuje w pomiarze Transfer R8: 18,006 MB w piaskownicy wobec 19,837 MB natywnie.
- Różnica 675 840 B między świeżym startem a restartem z części 3/3 to pierwsze uruchomienie świeżej kopii EXE. „Rozdzielenie pamięci przygotowania sondy i Runtime” nie jest potrzebne.

### Następne kroki (D-190)

1. Jedyna poprawka kodu: wpis indeksu odbiorów ma najwyżej 8 B zamiast 16 B (na przykład 4-bajtowy prefiks SHA-256 i 32-bitowe przesunięcie). Daje to około 0,8 MB oszczędności przy 100 000 odbiorów. Kandydatów nadal weryfikuje pełne SHA-256 z dziennika. Dziennik większy niż zakres przesunięcia potrzebuje jawnie zapisanego i przetestowanego zachowania, bez cichej utraty wpisów. Zaktualizuj test `1_600_000` i mapę w `TESTY-ODBIOROW.md`.
2. Pełna regresja, potem Transfer 90 s i Idle 600 s według D-189 oraz warunków ważności z „Powtórzenia pomiaru”. Raport zawiera konto i pulpit, potwierdzenie ikony, numer uruchomienia, listę modułów, wolne miejsce na dysku przed pomiarem i po sprzątaniu oraz rozbicie zestawu roboczego na końcu spoczynku.
3. Po zaliczeniu: zamknięcie R, changelog, tag i wydanie 0.3.0. Jeśli spoczynek nadal przekroczy 15 MB, przygotuj raport do decyzji właściciela, bez kolejnych optymalizacji.

**Czego nie robić:** nie szukaj regresji w sesji zapisu R10 i nie zmieniaj jej buforów ani pracownika. Nie rozdzielaj pamięci przygotowania sondy i Runtime. Nie mierz w piaskownicy, na innym pulpicie ani przy pierwszym uruchomieniu świeżej kopii EXE. Nie przycinaj zestawu roboczego (EmptyWorkingSet, SetProcessWorkingSetSize, kompaktowanie sterty pod pomiar). Nie podnoś limitu i nie zmieniaj metryki bez decyzji właściciela. Nie usuwaj ani nie opóźniaj ikony w zasobniku. Nie zamykaj aplikacji właściciela i nie dodawaj polityki blokowania bibliotek do wydawanej Ciemni. Nie powtarzaj zaliczonej serii szybkości ani pomiaru Transfer bez zmiany kodu. Nie zostawiaj danych sond, plików 1 GiB ani tymczasowych buildów na dysku.

## R10 · część 3/3 — końcowe zasoby zaliczone według D-190 (2026-10-13)

Jedyna poprawka D-191 zmniejszyła wpis indeksu z 16 do 8 B; 100 000 odbiorów zajmuje 800 000 B zamiast 1 600 000 B. Pełne SHA-256 nadal rozstrzyga kolizje. Wpis zaczynający się do 4 294 967 295 B włącznie jest indeksowany; późniejszy koniec historii jest czytany strumieniowo, również dla nowych odbiorów i ponowień. Trzy testy indeksu sprawdzają pamięć, kolizje, granicę i odczyt końcowy bez dużych plików testowych (TESTY-ODBIOROW.md).

### Warunki i ważność

- Sonda release bez resource-profile/test-faults: konto i interaktywna sesja właściciela zgodne z Eksploratorem. Dziedziczy jego pulpit; bez osobnego pulpitu i bez piaskownicy. Niezmieniony Runtime tworzy ikonę, potwierdzoną modułem windows.storage.dll.
- Pierwsze uruchomienie tej samej kopii EXE utworzyło 100 000 odbiorów i zostało normalnie zatrzymane. Transfer i Idle dotyczą drugiego uruchomienia, bez ponownego kopiowania EXE i bez argumentu 100000.
- Oba uruchomienia przez STARTUPINFOEX z BLOCK_NON_MICROSOFT_BINARIES_ALWAYS_ON. Listy przed i po pomiarze nie zawierają obcej biblioteki; ta polityka nie została dodana do wydawanej Ciemni. Aplikacje właściciela pozostały otwarte; bez przycinania zestawu roboczego i innych optymalizacji.
- Warunki przed UPLOAD: średnie CPU 7,7%, wolny RAM 7,551 GB, brak buildów/testów. Pierwszy odczyt 15,1% wstrzymał start; transfer rozpoczął się dopiero przy spełnionej bramce, bez powtórzenia próby.

### Jedyny Transfer i pełny spoczynek

| Kontrola | Wynik | Ocena |
|---|---|---|
| Transfer | 90,007 s, 785 próbek, szczyt od startu 17,469 MB (17469440 B) | ≤50 MB, zaliczone |
| UPLOAD | 1 073 741 824 B, 310,844 MB/s treści, 135,911 MB/s z trwałym odbiorem (7,900 s); niezależne SHA-256 i długość zgodne | poprawny odbiór; seria szybkości z części 2/3 pozostaje zaliczona |
| Idle po transferze | 600,004 s, 594 próbek, maksymalny zaobserwowany zestaw roboczy 14,246 MB (14245888 B) | ≤15 MB, zaliczone |
| CPU Idle | 0,000000% jednego rdzenia, przyrost 0,000000 s CPU | <0,1%, zaliczone |
| Wydawany EXE | 2782720 B | ≤10 000 000 B, zaliczone |

Moduły po spoczynku (poza samą sondą wyłącznie Microsoft): probe.exe, ntdll.dll, KERNEL32.DLL, KERNELBASE.dll, ws2_32.dll, RPCRT4.dll, bcryptprimitives.dll, SHELL32.dll, msvcp_win.dll, ucrtbase.dll, USER32.dll, win32u.dll, GDI32.dll, gdi32full.dll, ole32.dll, combase.dll, ADVAPI32.dll, msvcrt.dll, sechost.dll, iphlpapi.dll, bcrypt.dll, CRYPT32.dll, dwmapi.dll, UxTheme.dll, CRYPTBASE.DLL, IMM32.DLL, DPAPI.dll, kernel.appcore.dll, MSCTF.dll, OLEAUT32.dll, IconCodecService.dll, WindowsCodecs.dll, shcore.dll, windows.storage.dll, Wldp.dll, shlwapi.dll, mswsock.dll, NSI.dll, dhcpcsvc6.DLL, dhcpcsvc.DLL, DNSAPI.dll, WINNSI.DLL. Pełne listy z metadanymi i ścieżkami oraz rozbicie QueryWorkingSet na obrazy, sterty, stosy i prywatne alokacje pozostają wyłącznie w ignorowanym local/ws-diag/r10-d190-final/.

### Regresja, sprzątanie i wydanie

352 testy Rust bez pominięć oraz 4 dodatkowe testy instrumentowane przeszły. Build release, buildy Android debug/release, testy JVM, granice modułów, lint, fmt/clippy, repo-guard, 9 kontroli generatorów, 22 reguły wydań, 10 testów pomiaru oraz PE/ikony/rozmiar przeszły. [CI zmiany 5f113f3](https://github.com/NightBossman/Klisza/actions/runs/38396794678) jest zielone na Windows, Linuksie i Androidzie.

Sonda zakończona normalnym --stop. Usunięto utworzone dane, dziennik 100 000 odbiorów, kopię EXE, Pictures i stan klienta; klient usunął rzeczywisty plik 1 GiB po niezależnej kontroli. Zostają małe raporty i skrypty. Wolne miejsce przed: 25042706432 B (25,043 GB); po sprzątaniu: 25045274624 B (25,045 GB); różnica: 2568192 B. [Wydanie pre-release v0.3.0](https://github.com/NightBossman/Klisza/releases/tag/v0.3.0) opublikowano ze zweryfikowanym APK i EXE po zielonym [workflow wydania](https://github.com/NightBossman/Klisza/actions/runs/38399024340); R10 i kategoria R są zamknięte.

Migawka QueryWorkingSet na końcu spoczynku (osobna od maksymalnego wyniku 600 s): obrazy modułów 11 206 656 B, alokacje prywatne 1 273 856 B, sterty 819 200 B, mapowania 602 112 B, stosy 122 880 B; razem 14 024 704 B, trzy wątki. Katalog target zajmuje 2 686 762 640 B (2,687 GB), poniżej progu sprzątania 5 GB; nie tworzono nowych worktree.
