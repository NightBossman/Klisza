# Pułapki Kliszy i Ciemni

Przy nowym wpisie podaj objaw, przyczynę albo warunki wystąpienia i sprawdzony sposób postępowania. Gdy sposób się zmienia, popraw istniejący wpis.

## Przed buildem i wysłaniem

### Windows odrzuca zbyt długie polecenie przed uruchomieniem procesu

Przy zmianie strony projektu przekazanie całego `docs/DESIGN.md` w argumencie PowerShella skończyło się błędem `CreateProcessAsUserW failed: 206`. Długość przekroczył wiersz poleceń, choć ścieżka do pliku była krótka. Zadziałało odczytanie pliku wewnątrz PowerShella i przekazanie tylko treści zmienianej sekcji. Zakres zmian sprawdź przez `git diff --stat`.

### GitHub może działać w profilu właściciela mimo błędu w piaskownicy

W E2 `gh` w piaskownicy zgłaszał nieważny token lub HTTP 404 dla prywatnego repozytorium. Git zgłaszał błąd Schannel `SEC_E_NO_CREDENTIALS`. Już przy pierwszym takim błędzie użyj zatwierdzonego wykonania w profilu właściciela i sprawdź dostęp poleceniem `pwsh -NoProfile -File tools/ci-times.ps1`. Na tym komputerze Windows PowerShell 5.1 może zablokować skrypt zasadą wykonywania. W E2 zadziałał `pwsh`.

Jeśli trzeba sprawdzić możliwość wysłania zmian, w tym samym profilu zadziałał `git -c credential.interactive=false -c http.sslBackend=openssl push --dry-run origin main`. Przy komunikacie o braku zapisu `.git/index.lock` użyj zatwierdzonego wykonania poleceń zapisujących indeks i commit. Commit nadal przechodzi przez `tools/run-local.ps1 git commit` i hook repo-guard.

### Bez `pwsh` skrypty działają przez Windows PowerShell z pełną ścieżką

W poprawce U z 2026-12-16 `pwsh` nie istniał ani w PATH, ani w `C:\Program Files\PowerShell`. `powershell -NoProfile -File tools/run-local.ps1 …` przechodzi, ale narzędzie PowerShell agenta potrafi zmienić katalog bieżący na `android/`, a wtedy względna ścieżka skryptu kończy się błędem „-File parameter does not exist”. Podawaj pełną ścieżkę skryptu. `tools/release-metadata.ps1` pod PowerShell 5.1 wymaga jawnego `-Repository <katalog repozytorium>`, bo domyślna wartość liczona z `$PSScriptRoot` w bloku `param` jest pusta.

### Podpis release zależy od profilu uruchomienia Gradle

W E2 build zatrzymał się dopiero na `:app:packageRelease` z błędem `SigningConfig "release" is missing required property "storeFile"`. Gradle czyta `.klisza/keystore.properties` pod swoim `user.home`. Sprawdzenie ścieżki pod `$env:USERPROFILE` w PowerShell nie potwierdza dostępu JVM do tej konfiguracji.

Przed pierwszym buildem podpisanego release uruchom `pwsh -NoProfile -File tools/run-local.ps1 gradle -q --console=plain :app:signingReport` w tym samym profilu, w którym będzie build. Przechwyć wynik i sprawdź, czy blok `Variant: release` zawiera wiersz `SHA-256:` bez wiersza `Error:`. Zapisz tylko wynik sprawdzenia. Jeśli konfiguracja jest niedostępna w piaskownicy, sprawdź i buduj w zatwierdzonym profilu właściciela. Gotowy APK nadal sprawdzasz przez `apksigner`.

W T4 stwierdzenie obecności `SHA-256:` za napisem `Variant: release` dało fałszywie dodatni wynik. Raport zawierał kolejne warianty podpisywane kluczem debug. Podziel raport na bloki przy każdym wierszu `Variant:` i sprawdzaj wyłącznie dokładny blok `release`.

W G2 `apksigner verify --print-certs` z SDK 37.0.0 zwracał skrót jako `V2 Signer: certificate SHA-256 digest:`. Przy porównaniu podpisu lokalnego i opublikowanego APK sprawdź najpierw kod wyjścia, potem odczytuj 64 cyfry szesnastkowe po `certificate SHA-256 digest:`. Etykieta podpisującego zależy od formatu wyjścia narzędzia.

### Gradle może nie otworzyć istniejącego pliku klas w piaskownicy

W F1 `:app:compileDebugJavaWithJavac` zgłosił `AccessDeniedException` na `core/media/build/intermediates/.../classes.jar`. Ten sam test przez `tools/run-local.ps1` w zatwierdzonym profilu właściciela przeszedł bez czyszczenia katalogów builda.

### Testy natywne Ciemni potrzebują dostępu do testowych kluczy rejestru

W F4 testy autostartu, instalacji, odinstalowania i motywu Windows dostały kod 5 przy dostępie do izolowanych kluczy w HKCU. Po sprawdzeniu, że odmowa dotyczy testowego klucza, uruchom istniejący zestaw przez `tools/run-local.ps1` w zatwierdzonym profilu właściciela.

Przy `RUST_TEST_THREADS=1` libtest może wypisać nazwę testu i jego komunikat w tym samym wierszu. W teście usunięcia działającego EXE odczytuj `cleanup_pid=` jako token, a nie początek wiersza.

W lokalnej regresji po W1 `0xc0000409` przerwał proces testów bez nazwy testu w trybie cichym. `-- --format pretty` wskazało `actual_executable_installs_relaunches_and_updates_with_scoped_autostart`. Z `--nocapture` przeszły próba tego testu i powtórzenie całego zestawu. Po przerwaniu sprawdź, czy nie pozostały katalogi tej próby `ciemnia-install-*` w katalogu tymczasowym.

W W3 test aktualizacji po raz pierwszy przekroczył limit oczekiwania na gotowość procesu. Przeszedł po uruchomieniu osobno. Próba dysku w katalogu tymczasowym Windows raz zgłosiła kod 5 z `MoveFileExW` przy zastępowaniu pliku. Obie próby dysku i pozostałe zestawy poza repo-guard przeszły z `TEMP` i `TMP` wskazującymi izolowany katalog pod `local/`. Po błędzie sprawdź także ukryte katalogi `ciemnia-native-disk-*`.

Testy `repo-guard` uruchamiaj z katalogiem tymczasowym poza drzewem repozytorium. Katalog pod `local/` dziedziczy wykrywanie nadrzędnego repozytorium Git i workspace Cargo, co zmienia wynik dwóch prób CLI.

### Przebieg CI po pushu może pojawić się z dużym opóźnieniem

Po pushu `0d44d8c` (00:57 UTC 2026-12-04) przez 15 minut nie było przebiegu CI, a `gh api "repos/NightBossman/Klisza/actions/runs?head_sha=…"` zwracało 0. Ręczne `gh workflow run CI` o 01:12 UTC utworzyło przebieg. 12 s później pojawił się spóźniony przebieg z pushu, więc ten sam commit przeszedł CI dwa razy. Ręczne uruchomienie uzgodnij z właścicielem i uprzedź o możliwym duplikacie. Potem sprawdź `gh run list` i anuluj zbędny przebieg przez `gh run cancel`.

### Toast z dymka Ciemni może mieć nagłówek z surowym identyfikatorem

Objaw: nagłówek `Microsoft.Explorer.Notification.{GUID}` zamiast „Ciemnia”. Występuje, gdy ikona zniknęła przed wyświetleniem toastu, a dla tego identyfikatora brakuje wpisu w `HKCU\Software\Classes\AppUserModelId` (D-366). Każda ścieżka EXE bez `NIF_GUID` jest osobnym nadawcą w `HKCU\Software\Microsoft\Windows\CurrentVersion\Notifications\Settings`. Klucz z najnowszym `LastNotificationAddedTime` wskazuje nadawcę ostatniego dymka. Tak można to sprawdzić bez patrzenia na ekran. Ten sam GUID z innej ścieżki daje `NIM_ADD` = 0, a po zabitym procesie GUID trzyma ikona-duch.

Toastów nie da się obejrzeć z poziomu agenta. W nocy zaplanowane „Wspomaganie koncentracji” albo blokada ekranu wyciszają toasty. Win32 i UI Automation z procesów agenta nie widzą okien toastów ani Centrum akcji. Nie proś o sterowanie pulpitem, żeby je zobaczyć: wygląd toastu sprawdza właściciel.

### Natychmiastowe ponowne parowanie może odczytać poprzednie zamknięcie

W CI po W1 test `cancel_reopen_and_debug_logging_follow_the_window_lifetime` zatrzymał się na oczekiwaniu na otwarcie okna. Wątek UI może odebrać odpowiedź na anulowanie po ostatnim odczycie skrzynki zdarzeń. Wymuś zdarzenie zamknięcia w skrzynce przed ponownym parowaniem, a potem poczekaj na odpowiedź serwera przed odświeżeniem UI. Regresja odtwarza błąd bez wydłużania limitu oczekiwania (D-363).

### Build debug przepuszcza błędy linta Compose

W D6 i E2 odczyt tekstu komunikatu przez `LocalContext.current` i `Context.getString()` przeszedł kompilację, a lint zgłosił `LocalContextGetResourceValueCall`. Do odczytu w kompozycji użyj `polishStringResource`. Dla komunikatu formatowanego dopiero po operacji przechwyć `LocalResources.current` w kompozycji i użyj jego `getString()` w obsłudze wyniku.

Zalicz `:app:lintDebug` na aktualnym kodzie przed umówieniem monitów MIUI. Przed pushem sprawdź lokalnie kod, który rzeczywiście wyślesz. Wynik Gradle po edycji źródła w trakcie zadania może dotyczyć poprzedniej wersji kodu.

Gradle zgłasza brak zadania dla `:app:verifyReleaseResources`. Uruchom `verifyReleaseResources` bez prefiksu modułu, tak jak w CI, żeby sprawdzić zasoby release w modułach bibliotecznych.

### Zapis pamięci zależności może trafić na zmieniający się katalog Gradle

W próbie podziału wydania po zakończeniu Gradle `tar` zgłosił `transforms: file changed as we read it` przy zapisie całego `~/.gradle/caches`. Sprawdź w logu osobne klucze `gradle-release-` i `gradle-task-outputs-release-prepared-`. Zapis klas dla zadania podpisu i ich odtworzenie przeszły. Zadanie przygotowania tylko odtwarza wspólną pamięć zależności, a zapisuje ją zadanie podpisu (D-327).

### Cargo może zapisać blokadę przed błędem odczytu metadanych

W W3 `cargo metadata --offline` po zmianie wersji zapisało `Cargo.lock`, po czym zgłosiło odmowę dostępu przy rozpakowywaniu zależności `wasi` we wspólnej pamięci Cargo. Sprawdź `git diff -- Cargo.lock` i wykonaj docelowy build z `--locked`. Do odczytu samych wersji pakietów wystarczy `cargo metadata --locked --format-version 1 --no-deps`.

### Nowa ikona Lucide zmienia liczbę ikon w teście generatora

Po dodaniu `arrow-left` (D-375) `lucide-gen --check` przeszedł lokalnie, a CI i workflow wydania 1.0.4 padły na `design_table_and_brand_are_complete`, bo test ma wpisaną liczbę wygenerowanych plików. Wydanie nie powstało, a tag trzeba było przenieść na commit z poprawką. Po każdej zmianie w tabeli DS-IKONY-3 albo w `assets/lucide` uruchom `cargo test -q --locked -p lucide-gen` i popraw liczbę w `tools/lucide-gen/tests/generator.rs`. Przed tagiem wydania uruchom wszystkie polecenia Rust z zadania `rust-windows-test`, nie tylko kontrole EXE.

### Tagu wydania nie da się przenieść ani usunąć

Od O2 reguła repozytorium dla tagów `v*` odrzuca usunięcie tagu i wypchnięcie go na inny commit, a GitHub zgłasza naruszenie reguły. Przeniesienia tagu jak przy 1.0.4 nie da się więc powtórzyć. Gdy workflow wydania padnie, nie usuwaj tagu. Popraw błąd i wydaj kolejny numer patch: podniesienie wersji, wpis w `CHANGELOG.md` i nowy tag. Nieudany tag zostaje bez wydania. Przed tagiem sprawdź, czy `tools/release-metadata.ps1` przechodzi lokalnie dla nowej wersji.

### Pracę sprawdzoną tylko na Windows tagujesz dopiero po zielonym CI na Linuksie

Przy wydaniu 1.1.2 (2026-12-17) praca Gemini przeszła lokalnie wszystkie testy Rust na Windows, a `rust-linux` w CI i w workflow wydania padł na `large_upload_and_throughput_remain_streamed_and_obey_exact_limits`: zapis kawałka do magazynu przekroczył 64 KiB. Serwerowy `TlsStream` z tokio-rustls czyta w pętli, dopóki bufor hyper ma miejsce, a pojemność `BytesMut` może przekroczyć `max_buf_size`. Linux na pętli zwrotnej z buforem gniazda 2 MiB dostarcza dane szybciej niż Windows, więc ramka ciała rosła powyżej 64 KiB. Ramkę dzieli teraz `STORAGE_WRITE_MAX_BYTES`. Tag `v1.1.2` został bez wydania. Gdy zmiana Rust nie przeszła jeszcze CI na Linuksie, wypchnij najpierw sam `main`, poczekaj na zielone CI i dopiero wtedy wypchnij tag.

### Parametr Gradle z kropką rozpada się w PowerShell 5.1

Po błędzie kompilacji `powershell -File tools/run-local.ps1 gradle -Pkotlin.incremental=false …` wpisane bez cudzysłowu skończyło się po 29 s komunikatem `Task '.incremental=false' not found`. PowerShell 5.1 dzieli słowo `-Pkotlin.incremental=false` na `-Pkotlin` i `.incremental=false`. Podawaj takie parametry w apostrofach: `'-Pkotlin.incremental=false'`.

### Lokalna seria testów Ciemni może raz przerwać się kodem 0xC0000409

Przy wydaniu 1.0.4 pierwsza lokalna seria `cargo test --workspace` zakończyła się na `-p ciemnia --lib` kodem `STATUS_STACK_BUFFER_OVERRUN`. Przerwanie nastąpiło w trakcie `actual_executable_installs_relaunches_and_updates_with_scoped_autostart`, po świeżym buildzie z nową wersją. Ten test osobno z `--nocapture` i powtórzona cała biblioteka (98 zaliczonych, 1 pominięty, jak w CI) przeszły, a procesów testowych Ciemni nie zostało. Przed powtórką sprawdź procesy z `ciemnia` w nazwie. Pamiętaj, że Cargo po awarii nie uruchamia testów kolejnych pakietów, więc powtórz całe polecenie.

Przy wydaniu 1.0.10 ten sam test padł w CI na main (`rust-windows-test`, przebieg 48246528019), ale nie na samej próbie. Przy sprzątaniu `Fixture::drop` `remove_dir_all` dostał kod 32, bo plik był zajęty przez inny proces. Kod Ciemni był taki sam jak w 1.0.9, a ten sam job w workflow Release na tym samym commicie przeszedł. Od O2 takie zadanie uruchom ponownie bez pytania (`gh run rerun <id> --failed`, reguła 20) i podaj przyczynę w raporcie.

### Git Bash zamienia ścieżkę `gh api` na ścieżkę dysku

W O1 `gh api /licenses/gpl-3.0` w Git Bash skończyło się błędem `invalid API endpoint: "C:/Program Files/Git/licenses/gpl-3.0"`, bo MSYS przepisał argument z wiodącym ukośnikiem. Podawaj punkt końcowy bez wiodącego ukośnika (`gh api licenses/gpl-3.0`, `gh api repos/NightBossman/Klisza/...`) albo uruchom polecenie w PowerShellu. Formularzy zgłoszeń YAML nie zwraca GraphQL `issueTemplates`, więc ich poprawność sprawdza się na stronie `issues/new/choose`.

### PrintWindow rysuje okno testowe z zastępczą ramką

W O5 `PrintWindow` z flagą 0 zapisał okno parowania z ramką w starym stylu Windows, a z `PW_RENDERFULLCONTENT` (2) prawie pusty obraz z samymi kontrolkami. Okno z testu nie jest złożone przez DWM, więc obraz ramki i paska tytułu nie odpowiada temu, co widzi użytkownik. Do zrzutów okien własnych używaj `PW_CLIENTONLY` (1) i rozmiaru z `GetClientRect`, jak `render_capture::Surface::print`. Menu `#32768` można zapisać w całości, bo nie ma paska tytułu.

### Test zwalniania uchwytów w mock-ciemnia może raz przekroczyć 3 s

W O5 pełne `cargo test --workspace` przez `tools/run-local.ps1` (dwa rdzenie, obniżony priorytet) zatrzymało się na `native_write_sessions_release_handles_after_connection_and_server_teardown` z komunikatem `interrupt: handle or prefix was not released`. Test czeka 3 s, aż magazyn dyskowy zamknie plik `.part` po przerwanym połączeniu. Powtórka `cargo test -p mock-ciemnia` na tym samym kodzie przeszła. Cargo nie uruchamia pakietów po pierwszej awarii, więc po powtórce uruchom też `mock-phone` i `repo-guard`. Jeśli błąd wróci bez obciążenia komputera, sprawdź czas zamknięcia sesji zapisu w `ChunkOutput`.

## Android

### Odczyt w transakcji Room czeka na jedno główne połączenie SQLite

Objaw: mały album otwiera się z pustą siatką przez 1–3 s, gdy trwa wzbogacanie albo synchronizacja dużej galerii. Na Androidzie 13 framework wykonuje każdą transakcję na jednym głównym połączeniu, także odczyt oznaczony `@Transaction`. Długie odczyty całej biblioteki w transakcji kolejkują wtedy pozostałe zapytania `@Transaction` i zapisy. Zapytania bez transakcji idą równolegle przez połączenia pomocnicze (D-370). Wstęga, album i kolekcje czytają więc indeks stronami po 1000 wierszy bez transakcji (D-372). Nowy odczyt dużego wyniku buduj tak samo: każda strona musi mieścić się w jednym oknie kursora.

Diagnoza bez instalowania APK: na zwykłym release uruchom `atrace --async_start -b 65536 -a pl.nightbosman.klisza database sched gfx view input`. Chwile działań zaznacz przez `echo probe > /sys/kernel/tracing/trace_marker`, bo powłoka ADB ma prawo zapisu. Zakończ przez `atrace --async_stop -o /data/local/tmp/plik.trace` i przeanalizuj tekst skryptem. Szukaj wycinków `executeForCursorWindow` z wątkiem `arch_disk_io_*` oraz par `BEGIN;`/`COMMIT;`. Od D-372 każdy odczyt siatki ma sekcję asynchroniczną `GridPages Photos`, `GridPages Album` albo `GridPages Collection`. Po aplikacji uruchomionej do pomiaru wróć do ekranu głównego i zamknij ją przez `am force-stop`. Atrace obcina SQL do około 230 znaków, więc zapytania siatki o wspólnym początku rozróżniaj czasem trwania i liczbą okien. Kolejne okna jednego kursora trwają coraz dłużej, na przykład 106→357 ms, bo każde przechodzi wynik od początku. Plik śladu ma około 250 MB, więc po analizie usuń go z telefonu i z komputera.

### Skrypt pomiarów siatki w Windows PowerShell 5.1 kończy się na `adb pull`

W pomiarze z 2026-12-04 `tools/run-grid-benchmarks.ps1` uruchomiony przez `powershell` zakończył się po pierwszej metodzie błędem `NativeCommandError` z tekstem `1 file pulled`. Windows PowerShell 5.1 przy `2>&1` i `$ErrorActionPreference = 'Stop'` zamienia komunikat postępu ADB na stderr w błąd, a `pwsh` nie jest w PATH. Raport ukończonej metody zostaje w katalogu sesji. Uruchamiaj skrypt w `pwsh` albo w kopii roboczej ustaw w `Invoke-Adb` lokalnie `Continue` i zamieniaj wyjście na tekst, a potem uruchom tylko brakujące metody.

### Po świeżej instalacji wzbogacanie działa tylko przy otwartej Kliszy

Na POCO MIUI odrzuca start `SystemJobService` w tle (`AutoStartManagerService: MIUILOG- Reject service`). WorkManager wznawia wtedy wzbogacanie dopiero po otwarciu aplikacji. Przy galerii z około 21 tys. elementów odświeżanie widoków trwa przez wiele godzin używania, a GC co kilka sekund zwalnia około 20 MB. Zanim ocenisz płynność na telefonie właściciela, sprawdź w logcat `Starting work for pl.nightbosman.klisza.MediaEnrichmentWorker` i datę instalacji (`dumpsys package … | grep firstInstallTime`).

### AVD potrzebuje miejsca na dane nawet bez migawek

W T7 emulator Androida 13 przeszedł wstępne sprawdzenie miejsca, po czym odmówił utworzenia `userdata`. Sprawdź końcówkę `emulator.log` i `disk.dataPartition.size` w `config.ini` danego AVD. Emulator podnosi mniejsze ustawienie do 6 GiB i wymaga około 7,2 GiB wolnego przy pierwszym starcie. Ustaw `ANDROID_AVD_HOME` przed utworzeniem AVD na woluminie z zapasem miejsca i po odbiorze usuń katalog próbny. [Kod sprawdzania miejsca w emulatorze](https://android.googlesource.com/platform/external/qemu/+/emu-master-dev/android-qemu2-glue/main.cpp).

Emulator 37.3.10 w W1 zgłosił `Broken AVD system path` mimo poprawnej ścieżki do obrazu. W logu poprzedzało go ostrzeżenie o braku `platform-tools` w tymczasowym SDK. Skopiowanie tam plików ADB z zainstalowanego SDK usunęło błąd. Plik AVD `.ini` może wskazywać katalog danych na innym woluminie.

Zapis `adb exec-out screencap -p` przez funkcję PowerShell zmienił bajty PNG w tekst. W PowerShellu 7.4+ przekieruj wyjście bezpośrednio z wywołania natywnego `& $adb -s <emulator> exec-out screencap -p > zrzut.png` i sprawdź nagłówek PNG.

Sterownik T7 potrzebuje zakończonego startu (`sys.boot_completed=1`), działającego ADB i połączenia z `AndroidWifi`. Sam stan `device` nie wystarcza. `adb root` restartuje ADB emulatora, więc po użyciu sprawdź stan urządzenia i dopiero wtedy instaluj APK. Serwer testowy nasłuchuje na pętli zwrotnej, a w kodzie parowania Klisza otrzymuje adres hosta widziany z emulatora. Opcje CLI `--bind` i `--advertise` o różnych adresach są odrzucane dla nasłuchu na pętli zwrotnej.

Test wygasłego kodu z czasem ważności równym zero potrzebuje wcześniejszego sparowania. Bez niego Ciemnia zamyka port przed wydaniem kodu, a sterownik Rust dostaje E-X1 przy uruchamianiu instancji. Przygotuj wcześniejsze parowanie i zachowaj tożsamość w restarcie. Dopiero wtedy klient może dostać E-S4 przez HTTPS.

Po zatrzymaniu emulatora Windows może jeszcze blokować plik `snapshots/default_boot/ram.img`. Przed usunięciem tymczasowego SDK poczekaj na wyjście wszystkich procesów uruchomionych z jego katalogu. Filtruj po pełnej ścieżce programu, żeby sprzątanie objęło wyłącznie procesy tej próby.

### Brak wpisu MediaStore po przeniesieniu do Kosza

Po przeniesieniu element znika z MediaStore, a synchronizacja może oznaczyć jego oryginalny rekord jako brakujący. Jeśli Kolejka zgłasza F1 po usunięciu z opcją „Usuń po potwierdzeniu odbioru”, sprawdź wpis i plik Kosza. Dla wpisu Kosza źródłem wysyłki jest jego ścieżka w manifeście, a nie bieżąca dostępność oryginalnego wpisu MediaStore.

### Test TLS na Windows może zobaczyć reset zamiast alertu

Przy niezgodnym odcisku Androidowy klient na JVM zamyka negocjację. Gniazdo serwera testowego na Windows zgłosiło `SocketException`, choć wynik klienta był `E-S1`. Asercja sprawdza brak bajtów HTTP i `E-S1`. Po stronie serwera dopuszcza alert TLS, reset i czyste EOF.

### Windows wykrywa POCO, ale ADB traci połączenie

W H2 lista ADB była pusta albo pokazywała `offline`, choć w zatwierdzonym profilu właściciela Menedżer urządzeń widział POCO oraz jego interfejs ADB. Restart serwera i samego interfejsu nie ustabilizował sesji. Po restarcie wyłącznie kompozytowego urządzenia USB telefonu ADB na kilka sekund zgłosił `device`, po czym zapis USB zakończył się błędem Windows 31. Starszy tryb ADB (`ADB_USB_LEGACY=1` w Platform-Tools 37.0.1) też kończył się `offline`. [Informacje o wersji Platform-Tools](https://developer.android.com/tools/releases/platform-tools).

Przed instalacją sprawdź kilka kolejnych prostych poleceń `adb shell`. Jeśli zanik powtarza się po resecie USB, poproś o odpięcie i ponowne podłączenie przewodu. Zmiana portu lub kabla jest kolejną próbą, jeśli połączenie wciąż zanika. Przywróć domyślny tryb serwera po diagnostyce. Zanik przed pierwszym poleceniem instalacji nie liczy się jako odrzucenie monitu MIUI.

W H2 odpięcie i ponowne podłączenie do tego samego portu ustabilizowało ADB. Obie instalacje przeszły.

### Zrzut hierarchii uiautomator na POCO podaje ścieżkę

W T2 `uiautomator dump /dev/tty` przez ADB wypisał komunikat o ukończeniu bez XML. Zapisz hierarchię pod unikatową ścieżką w `/data/local/tmp`, odczytaj ją przez `adb shell cat` i usuń plik w bloku sprzątania. Tekst przycisku Compose może znaleźć się w węźle potomnym, a sprawdzalne granice dotyku w klikalnym rodzicu.

### Ścieżki telefonu w poleceniach ADB z Git Bash

Po testach z 2026-12-05 `adb shell content call … --arg /storage/emulated/0/…` wypisał tylko pomoc `content`, bo Git Bash zamienia argumenty zaczynające się od `/` na ścieżki Windows. Przekaż całe polecenie jako jeden napis: `adb shell "content call --uri content://media/external/file --method scan_file --arg $P"`. Skan nieistniejącej już ścieżki usuwa jej wiersz z MediaStore. W pętli `while read` każde `adb shell` czyta resztę wejścia pętli, więc wykonuje się tylko pierwsza iteracja. Dodaj `</dev/null` do `adb shell` i sprawdź wynik zapytaniem `content query`.

### ADB dla Windows może odrzucić filtr `ANDROID_LOG_TAGS`

W T3 `adb.exe` zakończył działanie na `unsupported '*:S' in ANDROID_LOG_TAGS`, a skrypt testów zgłosił brak pakietu. Usuń tę zmienną z uruchomienia i powtórz test na tych samych APK. Wynik `Success` instalatora nadal obowiązuje.

### Nowa klasa testów interfejsu może czekać na start aktywności w MIUI

W H2 `CleanerScreenTest` wypisał start próby i czekał w `ActivityScenario`. Launcher pozostał na wierzchu, a `dumpsys trust` podał `deviceLocked=0`. Flaga `showingAndNotOccluded` z polityki okien sama nie rozstrzyga, czy telefon jest zablokowany. Dodaj klasę korzystającą z `MainActivity` do listy w `tools/test-android-device.ps1`, jeśli obserwujesz ten objaw. Skrypt uruchamia właściwy intent z powłoki bez zmiany asercji.

### Tekst z jednoliterowym słowem nie pasuje do surowego `getString`

Po D-374–377 `GalleryChromeTest` nie znalazł nagłówka „Aparat, filmy i zrzuty”. `polishStringResource` przepuszcza tekst przez `PolishFormats.text`, które wstawia twardą spację po jednoliterowym słowie i między grupami cyfr. `assertIsDisplayed` dla nieistniejącego węzła zgłasza „is not displayed”, a nie brak węzła, co łatwo wziąć za problem z aktywnością. W testach porównuj z `PolishFormats.text(getString(id))`. Klasa testów z `MainActivity` musi być na liście aktywacji w `tools/test-android-device.ps1`: bez niej start aktywności zawiesił się na 120 s. Po zawieszeniu zatrzymaj `pl.nightbosman.klisza.debug.test` i `pl.nightbosman.klisza.debug` przez `am force-stop`.

### Świeża instalacja debug może pominąć próby operacji na plikach

W H1 po instalacji obu APK instrumentacja zgłosiła `All-files access is required` w próbach Albumów i Kosza. Podsumowanie JUnit nadal mogło kończyć się `OK`. Sprawdź kody `-4` w logu oraz `adb shell appops get --uid pl.nightbosman.klisza.debug MANAGE_EXTERNAL_STORAGE` przed serią. Dla pakietu debug ustaw `adb shell appops set --uid pl.nightbosman.klisza.debug MANAGE_EXTERNAL_STORAGE allow`, sprawdź stan `allow` i powtórz pominięty zakres na już zainstalowanych APK. Przy sprzątaniu przywróć stan `default`. Osobne pominięcie `Removable shared storage is required` oznacza brak karty SD.

### Próba wznowienia usuwania albumu może przejść dopiero w powtórce

W G2 pełna regresja na POCO zakończyła próbę `albumDeletionResumesTheConfirmedFilesAfterInterruptionButRespectsStop` z jednym elementem w Koszu zamiast dwóch po wznowieniu. Osobne uruchomienie całej klasy `AlbumTransfersTest` na tych samych APK zaliczyło tę próbę. Zachowaj wynik obu przebiegów. Przy kolejnym wystąpieniu porównaj generację MediaStore, wpis indeksu i zapis zamiaru bezpośrednio przed wznowieniem.

### Pierwsze otwarcie Sortowania może nie znaleźć „Menu”

W T3 `menuAppliesOrCancelsAndNaturalOrderHasNoDateHeaders` nie znalazł węzła „Menu” przy pierwszym dotknięciu po renderowaniu. Osobne uruchomienie całej klasy `SortingScreenTest` na tych samych APK zaliczyło wszystkie cztery próby. Zachowaj oba wyniki. Jeśli problem wróci, sprawdź stan aktywności i widoczność `gallery_bar` bezpośrednio po renderowaniu.

### Pasek po zmianie pliku może wyprzedzić stan siatki

W F1 test Compose zobaczył pasek „Przeniesiono do kosza”, zanim siatka odebrała wynik zapytania Room. Przy sprawdzaniu obu skutków poczekaj na pasek i zmianę widoczności kafelka. Przed następną akcją poczekaj także na zniknięcie poprzedniego paska po Cofnij.

### Nazwa delegata może pasować do testu granicy usuwania

W F4 test architektoniczny wykrył wywołanie delegata Compose o nazwie `delete`, mimo że operację plikową wykonywał Koordynator. Sprawdź wskazaną linię. Jeżeli to delegat żądania, nazwij go zgodnie z jego zakresem, np. `deleteConfirmed`. Bezpośrednie usuwanie nadal należy do Koordynatora.

### MediaProvider zapisuje ścieżkę w pliku .nomedia

W E4 na POCO skan ukrył folder i podfolder w MediaStore, ale przywracanie odrzuciło znacznik za niepustą zawartość. Porównanie na urządzeniu potwierdziło, że MediaProvider zapisał w nim pełną ścieżkę skanowanego folderu. Przywracanie znacznika utworzonego przez Kliszę może zaakceptować pusty plik albo dokładną ścieżkę tego folderu. [Stan skanowania w MediaProvider](https://android.googlesource.com/platform/packages/providers/media/+/d0e453c2306eef75044326edf3dcfac202d55b98/src/com/android/providers/media/util/FileUtils.java).

Po usunięciu pustych folderów testowych mogą zostać wpisy podfolderów w tabeli `file`. Sprawdź typ 0 i format 12289, ścieżkę testową oraz brak katalogu na dysku. Usuń wyłącznie potwierdzone identyfikatory testowych katalogów i ponów odczyt.

### Test ponownego otwarcia Room może żądać cofnięcia migracji

Po zwiększeniu wersji indeksu `MediaIndexTest` otworzył bazę w wersji 6, a końcowa walidacja testu próbowała otworzyć ją w wersji 5. Błąd „A migration from 6 to 5 was required” oznaczał w tym przypadku starą wersję podaną przez test. W teście ponownego otwarcia odczytaj wersję otwartej bazy. W testach konkretnej migracji wskaż jej wersję docelową wprost.

### MediaStore może zmienić nazwę folderu zaczynającą się od kropki

MediaProvider normalizuje segmenty `RELATIVE_PATH` i dopisuje podkreślenie przed początkową kropką. Przy tworzeniu albumu pokaż efektywną nazwę przed zapisem i użyj jej w indeksie oraz MediaStore. Zapis z rozbieżnymi ścieżkami utrudnia sprawdzenie, gdzie faktycznie znalazł się plik. [Normalizacja w MediaProvider](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/c5418e2471717b9f42760a3f7a628118c661d6dc/src/com/android/providers/media/MediaProvider.java#2846).

### Pusta okładka z `LEFT JOIN` w Room

Dla `@Embedded` o typie nullable Room uznaje obiekt za pusty, gdy wszystkie kolumny jego projekcji są `NULL`. W E2 kolumny obliczane przez `EXISTS` zwracały `0` także przy braku okładki. Owiń takie wyrażenia warunkiem `CASE WHEN m.mediaId IS NOT NULL THEN … END` i sprawdź testem album bez okładki. Wzorzec jest w `MediaDao.observeAlbumTargets`.

### Testy na MIUI mogą korzystać z już zainstalowanych APK

Po pierwszej uzgodnionej instalacji uruchamiaj kolejne serie poleceniem `tools/test-android-device.ps1` bez przełącznika `-InstallApks`. Skrypt porównuje APK z telefonem i uruchamia instrumentację. Jeśli pakiety się różnią, przygotuj oba APK i uzgodnij nowe monity zgodnie z D-258.

### Limit czasu instrumentacji może przerwać poprawną serię

W E5 limit 340 s zatrzymał serię po 204 zaliczonych próbach i jednej pominiętej przez brak karty SD. Zapisz log przed kolejnym uruchomieniem. Flaga `-e log true` AndroidJUnitRunnera wylicza klasy i metody z tego samego APK. Porównaj je z zakończonymi próbami i uruchom brakujące klasy na już zainstalowanych pakietach. Przy pełnych seriach tej wielkości daj urządzeniu zapas w limicie skryptu.

### Przeniesienie w teście zostawia pusty podfolder

Po zaliczeniu `MediaStoreSyncTest` i usunięciu pakietów `rmdir` może zwrócić „Directory not empty” dla `Movies/KliszaTest-<UUID>`. Próba przeniesienia zostawia w nim pusty katalog `Moved`. Sprawdź zawartość wyłącznie znanych folderów testowych. Usuń najpierw `Moved`, potem rodzica przez `rmdir` i potwierdź brak wpisów testowych w MediaStore.

Próby tworzenia albumów mogą też zostawić pusty `Pictures/Klisza-E2-<UUID>`. Sprawdź, czy katalog powstał w bieżącej serii, usuń go przez `rmdir`, a dopiero potem usuń jego osierocony wpis typu 0 i formatu 12289.

Próba ukrywania systemowego w `AlbumTransfersTest` zostawia podfolder `Child` w `Pictures/Klisza-E4-<UUID>`. Po porównaniu z listą katalogów sprzed testów usuń pusty `Child`, a potem rodzica. W MediaStore wpis katalogu najwyższego poziomu może mieć `relative_path = Pictures/`. Szukaj po pełnej ścieżce już usuniętego katalogu, typie 0 i formacie 12289.

Na POCO `adb shell content delete` może usunąć wpis katalogu bez wypisania liczby wierszy. Po usunięciu porównaj ponowne zapytanie z migawką sprzed testów. Brak tekstu „Deleted 1 rows” nie potwierdza problemu.
