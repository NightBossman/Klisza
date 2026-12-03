# Testy zgodności protokołu

Wymaganie PR-TEST-3, etapy P5 i R3; kontrakt pozostaje w [PROTOCOL.md](PROTOCOL.md), wersja protokołu 1. Zestaw używa parsera i operacji mock-phone oraz serwera mock-ciemnia z rzeczywistym DiskStorage, przez HTTP/1.1 i TLS 1.3. Testy działają na losowych portach pętli zwrotnej i w osobnych katalogach tymczasowych; nie korzystają z telefonu ani instalacji właściciela. Testy procesów CLI pozostają w zestawach e2e obu narzędzi.

## Uruchomienie

Z katalogu głównego:

```powershell
cargo test -q --locked -p mock-ciemnia --test conformance
```

Osobny krok „Protocol conformance and mock server” w CI wykonuje wszystkie testy mock-ciemnia, w tym ten zestaw, na Windows i Linuksie. Pozostałe testy workspace nie powtarzają tego pakietu. Test scenario_inventory_matches_protocol porównuje tę tabelę z listą PR-TEST-3 bezpośrednio w PROTOCOL.md i sprawdza istnienie każdego testu.

## Pokrycie PR-TEST-3

| Scenariusz | Test | Stan |
|---|---|---|
| pełna wysyłka paczki | full_batch_upload | Przechodzi |
| wznowienie po przerwaniu | resume_after_interruption | Przechodzi |
| wznowienie po restarcie Ciemni | resume_after_ciemnia_restart | Przechodzi (DiskStorage R3) |
| niezgodny skrót | mismatched_hash | Przechodzi |
| odrzucony typ (także `.exe` przemianowany na `.jpg`) | rejected_type_including_renamed_executable | Przechodzi (strażnik R1) |
| plik za duży | oversized_file | Przechodzi |
| brak miejsca | insufficient_space | Przechodzi |
| deduplikacja w tym samym folderze | deduplication_in_same_folder | Przechodzi |
| kopia lokalna z innego folderu | local_copy_from_another_folder | Przechodzi |
| zmiana nazwy folderu albumu i jej konflikt | album_folder_rename_and_conflict | Przechodzi |
| niezgodna wersja protokołu | incompatible_protocol_version | Przechodzi |
| niezgodny certyfikat | mismatched_certificate | Przechodzi |
| wygasły kod parowania | expired_pairing_code | Przechodzi |
| wyłączenie odbierania w trakcie transferu | receiving_disabled_during_transfer | Przechodzi |

Pełna paczka przekracza rozmiar jednego kawałka i zawiera nazwy Unicode. Przerwanie jest sprawdzane zarówno po stronie klienta, jak i serwera, wraz z dokładnym przesunięciem i zachowaniem identyfikatorów paczki i pliku. Błędy mają kontrolę kodu HTTP, kodu protokołu, klasy oraz braku potwierdzenia odbioru. Zapas miejsca ma test obu stron granicy 1 GiB. Test niezgodnego skrótu wysyła rzeczywiście inne bajty niż zadeklarowany skrót; nie polega wyłącznie na --wrong-hash.

Regresja 409 z poprawki R5 (D-143) jest w desktop/ciemnia-core/tests/server.rs: offset_conflict_drains_a_delayed_body_and_reuses_tls_without_writing_it wysyła nagłówki i treść osobno, czekając na sygnał begin_chunk z magazynu. Sprawdza odrzucenie 128 KiB bez zapisu, odpowiedź z faktycznym przesunięciem, poprawne ponowienie i ping na tym samym połączeniu TLS, zarówno z Content-Length, jak i chunked. draining_a_rejected_upload_stops_on_pause_or_device_revocation sprawdza C1/S2 podczas oczekiwania na odrzuconą treść przy 409 oraz F3. Pierwszy test przed poprawką odtwarzał błąd 10053 z CI f7a3e00; test mock-phone nadal sprawdza cały przepływ wznowienia i deduplikacji, bez dodatkowych prób maskujących błąd.

Regresja poprawki CI R11 (D-194), rejected_upload_drains_delayed_content_before_delivering_the_storage_error, odtwarzała Windows 10053 z przebiegu 38410774028 dla 095048a. Nagłówki i 128 KiB treści wysyła osobno, czekając na sygnał begin_chunk; sprawdza F3, C2, C3, C4 i C6 przy Content-Length/chunked, kod HTTP, klasę błędu, brak zapisów i nowe poprawne połączenie. incomplete_signature_has_no_receipt_and_failure_is_permanent zachowuje kontrolę rzeczywistego DiskStorage: dwa bajty niepełnej sygnatury, trwałe F3 po commit i ponownym PUT, brak odbioru oraz błąd w podsumowaniu paczki. Wszystkie 22 testy zgodności przeszły lokalnie po poprawce. Istniejące limity treści, równoległych odbiorów i przerwania pozostają aktywne; nie dodano ponowień ani wyłączeń testów.

Regresje poprawki CI R6 (D-160/D-161) sprawdzają dostarczenie odmowy S2 przed zamknięciem TLS oraz natychmiastową pauzę odbioru. forgotten_device_error_waits_for_delayed_json_without_touching_storage odtwarzał 10053 przed poprawką, przy osobno wysłanych nagłówkach i treści Content-Length/chunked; po poprawce sprawdza odpowiedź 401/E-S2, brak wywołań Storage i brak urządzenia. paused_receiver_error_does_not_wait_for_json_body_or_execute_query sprawdza 503/E-C1 na wcześniej otwartym TLS bez wysyłania treści. receiving_disabled_interrupts_stalled_throughput zachowuje natychmiastowe przerwanie strumienia binarnego. oversized_unauthorized_body_is_rejected_without_waiting_for_content sprawdza zachowanie kodu S2 i natychmiastową odmowę zadeklarowanej treści ponad 1 MiB. saved_device_is_unauthorized_after_server_forgets_it nadal sprawdza prawdziwą binarkę mock-phone, E-S2 i brak tokenu w diagnostyce; nie ma ponowień maskujących błąd.

Wygasanie działa przez skrócenie czasu ważności parowania do zera, wyłącznie w API test-faults. Test utrzymuje już sparowane urządzenie po restarcie, sprawdza E-S4 przez HTTPS i klienta mock-phone, zachowanie poprzedniego tokenu i odmowę zastąpienia urządzenia. Testy pairing w ciemnia-core sprawdzają normalny czas 5 minut.

Dwie dodatkowe regresje PR-TRANSFER-6 sprawdzają, że ponowne włączenie odbierania nie przywraca starej wysyłki oraz że oczekujący throughput dostaje E-C1. Zatrzymanie nie wymaga kolejnych bajtów od klienta; port zamyka się, a odpowiedź na aktywną wysyłkę przychodzi przed upływem 2 sekund. Przebudzanie używa sygnału, bez okresowego odpytywania serwera.

Regresja wstrzykiwanego E-S4 z poprawki R5 (D-148) jest w desktop/ciemnia-core/tests/server.rs: injected_pairing_error_reads_delayed_json_before_closing_tls wysyła nagłówki parowania przed treścią JSON-a, osobno dla Content-Length i chunked. Przed poprawką odtwarzała 10053; po niej sprawdza odpowiedź E-S4 i niezmieniony stan parowania, bez ponowień maskujących błąd. Wstrzyknięcie korzysta z istniejącego odczytu JSON-a z limitem 1 MiB, wyłącznie w funkcji test-faults. Krok CI „Protocol conformance and mock server” uruchamia z test-faults cały zestaw tests/server.rs, w tym tę regresję, na obu systemach. every_injectable_error_uses_its_http_status_and_class_over_tls nadal sprawdza cały katalog błędów przez mock-phone i mock-ciemnia.

## Odbiór R3

Wszystkie 21 testów zestawu przechodzą bez pominięć, w tym wszystkie 14 scenariuszy PR-TEST-3. Wspólna Fixture otwiera DiskStorage również po restarcie, z trwałą tożsamością TLS i tokenem urządzenia. Pełna paczka sprawdza bajty opublikowanych plików; wznowienie wymaga dokładnie 73 bajtów zachowanego prefiksu. Query i rename działają na dzienniku i rzeczywistych folderach.

R1 podłączył strażnik rozszerzenia/MIME do serwera oraz przyrostowy strażnik sygnatury do MemoryStorage używanego przez Fixture. Test odrzucenia sprawdza deklarację .exe oraz pierwsze 64 bajty pliku MZ udającego JPEG; dane pochodzą z tools/demo-media/fixtures/executable_payload.rs i nie są działającym programem. Ładunki JPEG w protocol_payload.rs są syntetycznymi bajtami transportu z sygnaturą, a nie zdjęciami do wizualnego odbioru. Dodatkowe regresje sprawdzają oczyszczone ścieżki, wszystkie typy przez HTTPS i brak obejścia sygnatury przez deduplikację lub kopię.

R2 dodał DiskStorage i osobny zestaw tools/mock-ciemnia/tests/disk_transfer.rs: mock-phone wznawia przez HTTPS po restarcie od 73 bajtów, zachowuje tożsamość i metadane, następnie sprawdza rzeczywiste kopie i deduplikację. Mapa operacji na dysku jest w [TESTY-ZAPISU.md](TESTY-ZAPISU.md), a mapa indeksu, obecności i zmiany nazwy w [TESTY-ODBIOROW.md](TESTY-ODBIOROW.md).

Testowy adapter DiskOps wykonuje rzeczywisty zapis, kopiowanie, przenoszenie i ustawianie dat; symuluje wyłącznie pojemność dysku, aby sprawdzić granicę zapasu 1 GiB. Adapter Windows ma osobne testy MoveFileExW, odmowy nadpisania i zmiany wielkości liter. Zwykłe CLI mock-ciemnia zachowuje symulowany magazyn P4; API start_with_storage pozwala zestawowi zgodności podłączyć pełny magazyn, bez nowego przełącznika i zmiany kontraktu. Błąd skrótu jest zapamiętany w metadanych dla podsumowania paczki, także po restarcie, i nie blokuje ponownej poprawnej wysyłki.

## Klisza na emulatorze (T7)

Zestaw KL-TEST-3 uruchamia wszystkie scenariusze z tabeli przez instrumentację `CiemniaConformanceTest`. Klisza korzysta ze swojego klienta, TLS i połączenia Wi-Fi emulatora. Osobna instancja `mock-ciemnia` z DiskStorage nasłuchuje na losowym porcie pętli zwrotnej komputera. Sterownik sprawdza odebrane bajty i katalogi obok asercji klienta. Po restarcie magazynu Klisza używa zachowanego parowania i wznawia ten sam plik od 73. bajtu. Próba wstrzymania zatrzymuje odbieranie po przesłaniu ostatniego kawałka, przed potwierdzeniem odbioru.

Na uruchomionym emulatorze z Androidem 13 lub nowszym włącz Wi-Fi bez limitu danych. Skopiuj jego identyfikator z `adb devices` do `KLISZA_T7_EMULATOR` i ustaw `KLISZA_T7_ADB`, jeśli `adb` nie ma w `PATH`. Z katalogu głównego repozytorium zbuduj i zainstaluj APK debug oraz APK instrumentacji, po czym uruchom zestaw:

```powershell
pwsh -NoProfile -File tools/run-local.ps1 gradle -q --console=plain :app:assembleDebug :app:assembleDebugAndroidTest
$adb = $env:KLISZA_T7_ADB ?? 'adb'
& $adb -s $env:KLISZA_T7_EMULATOR install -r -t android/app/build/outputs/apk/debug/app-debug.apk
& $adb -s $env:KLISZA_T7_EMULATOR install -r -t android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
pwsh -NoProfile -File tools/run-local.ps1 cargo test -q --locked -p mock-ciemnia --test conformance klisza_android_conformance -- --ignored --nocapture
```

Sterownik sprawdza, czy cel jest emulatorem, oraz czy instrumentacja zgłosiła wykonanie asercji w każdej próbie. W zwykłej regresji Androida próba wymagająca hosta kończy się pominięciem. `android_scenarios_match_protocol_inventory` porównuje listę prób emulatora z powyższą tabelą w zwykłych testach Cargo.

Aby powtórzyć jedną próbę, ustaw `KLISZA_T7_SCENARIO` na nazwę testu z tabeli. Usuń tę zmienną przed uruchomieniem całego zestawu.

Wynik T7 (2026-12-03): 13 scenariuszy zaliczono w pełnym przebiegu na emulatorze Androida 13. Pełny przebieg zatrzymał się na próbie wyłączenia odbierania bez zarejestrowanego sygnału wstrzymania. Osobne uruchomienie tej próby po rozszerzeniu diagnostyki przeszło wraz z kontrolą zawartości `.part` i braku potwierdzonego odbioru.

## Próba POCO i Ciemni na Windows (T7)

Ustaw `KLISZA_T7_RECEIVER_DIR` na nowy katalog testowy pod `local/`. Uruchom natywną Ciemnię z osobnym folderem zapisu i tożsamością DPAPI:

```powershell
pwsh -NoProfile -File tools/run-local.ps1 cargo test -q --locked --release -p ciemnia --lib receive_reference_batch -- --ignored
```

Na podpisanej Kliszy release użyj lokalnego adresu parowania z `pairing-uri.txt` w katalogu próby. Przez Wi-Fi prześlij jedną Paczkę z plikami demonstracyjnymi z `tools/demo-media/fixtures`. Sprawdź zgodność SHA-256 odebranych plików i znaczniki „Na PC”. Oblicz przepustowość Paczki z odebranych bajtów i odstępu między `batch started` a `batch finished` w dzienniku Ciemni. Utwórz plik `done` w katalogu próby, aby zakończyć odbiornik. Zapisz wynik w „Pomiarach” i usuń dane próbne, w tym testowe parowanie.

Wynik T7 (2026-12-03): Klisza i Ciemnia 0.10.0. POCO wysłał przez Wi-Fi zdjęcie JPEG i dwa filmy (MP4 i WebM). Odebrano 524 409 B w 466 ms, czyli 1,125 MB/s dla tej Paczki. Porównanie SHA-256 i znaczniki „Na PC” potwierdziły wszystkie trzy pliki. Ciemnia zapisała 3 odbiory, 0 duplikatów i 0 błędów.
