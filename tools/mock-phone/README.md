# mock-phone

Narzędzie CLI udające Kliszę zgodnie z PR-TEST-1. Łączy się przez HTTP/1.1 i TLS 1.3; sprawdza przypięty SHA-256 certyfikatu DER oraz podpis negocjacji. Każde nowe połączenie zaczyna od hello i sprawdzenia wersji. Nie sprawdza nazwy hosta ani publicznego łańcucha zaufania, zgodnie z PR-TLS-2.

## Uruchomienie

Z katalogu głównego repozytorium:

```powershell
cargo build -q --locked --release -p mock-phone
cargo run -q --locked -p mock-phone -- --help
cargo run -q --locked -p mock-phone -- pair "<URI z kodu QR>"
cargo run -q --locked -p mock-phone -- hello
cargo run -q --locked -p mock-phone -- send "<plik>" "<drugi plik>" --album "Test"
cargo run -q --locked -p mock-phone -- query "<SHA-256>"
cargo run -q --locked -p mock-phone -- rename-album "<UUID albumu>" "Nowa nazwa"
cargo run -q --locked -p mock-phone -- throughput
```

Adresy z URI parowania są próbowane w podanej kolejności. Odrzucenie certyfikatu albo wersji przerywa próby. Błędny kod parowania daje E-S4. Wynik polecenia to JSON, a błędy trafiają na stderr. Polecenie pair nie wypisuje tokenów.

Wynik send zawiera batchId i potwierdzenia odbioru; każde potwierdzenie podlega kontroli identyfikatora, skrótu i ścieżki względnej. Identyfikator albumu można znaleźć w lokalnym manifeście paczki. Wysyłka jest sekwencyjna, z kawałkami najwyżej 8 MiB lub mniejszym limitem zwróconym przez serwer. Skrót pliku powstaje strumieniowo z buforem 64 KiB. MIME wynika z rozszerzenia; narzędzie przekazuje również typy niedozwolone i pliki z błędną sygnaturą, żeby testować strażnika Ciemni. Data testowa pochodzi z modyfikacji pliku w UTC, bez polityki EXIF Kliszy.

## Przerwanie i wznowienie

```powershell
cargo run -q --locked -p mock-phone -- send "<plik>" --drop-after 65536
cargo run -q --locked -p mock-phone -- send --resume
```

drop-after liczy bajty zawartości wysłane w bieżącym uruchomieniu, łącznie dla plików paczki. Musi pozostawić co najmniej jeden niewysłany bajt. Narzędzie wysyła prefiks nieukończonego żądania PUT, opróżnia TLS i zamyka socket; nie zatwierdza przerwanego pliku ani paczki. Po przerwaniu ilość rzeczywiście zapisana przez serwer może być mniejsza od wysłanego prefiksu. Wznowienie deklaruje ten sam fileId i używa offset zwróconego przez magazyn, także po restarcie serwera. Obsługuje również HTTP 409 z poprawionym offset.

send --resume odczytuje zapisany manifest; nie przyjmuje nowych plików ani nowej nazwy albumu. Przed wznowieniem ponownie sprawdza rozmiary i skróty źródeł. Nowa wysyłka nie nadpisuje nieukończonej paczki. Powtórzenie send po ukończeniu paczki tworzy nowe fileId i batchId, zachowując albumId dla tej samej nazwy, co pozwala sprawdzać deduplikację. Błąd kończy polecenie z zachowaniem manifestu; narzędzie nie stosuje harmonogramu automatycznych ponowień Kliszy.

## Stan lokalny i zmiana adresu

Domyślnie stan znajduje się w local/mock-phone/state.json, a manifest w local/mock-phone/state.batch.json. Katalog local/ jest ignorowany przez Git. Stan zawiera jawny token testowego urządzenia i przypięty certyfikat; manifest zawiera lokalne ścieżki źródeł. Korzystaj wyłącznie z instancji testowej Ciemni i danych z tools/demo-media. Nie dodawaj tych plików do repozytorium i nie udostępniaj ich. Narzędzie nie odczytuje danych parowania aplikacji właściciela.

Opcja --state wybiera inną lokalizację; powinna też znajdować się poza śledzonymi plikami. Stan i manifest są ograniczone do 1 MiB i zapisywane przez plik tymczasowy, sync_all i rename. Uszkodzony stan powoduje błąd, bez tworzenia nowej tożsamości. Udane ponowne parowanie zastępuje urządzenie i usuwa manifest starej paczki.

Opcje globalne muszą poprzedzać polecenie:

```powershell
cargo run -q --locked -p mock-phone -- --state "<lokalny plik stanu>" hello
cargo run -q --locked -p mock-phone -- --address "<IPv4:port>" --fingerprint "<base64url SHA-256>" send --resume
cargo run -q --locked -p mock-phone -- --address "<IPv4:port>" --fingerprint "<base64url SHA-256>" hello
```

Port jest jawny, nigdy zgadywany. Zmiana adresu istniejącego parowania wymaga tego samego przypiętego certyfikatu. hello z obiema opcjami działa także bez zapisanego parowania. Opcje nie wykonują wykrywania mDNS.

Kody wyjścia: 0 — powodzenie, 1 — błąd operacji, 2 — błędne argumenty, 3 — celowe przerwanie.

## Weryfikacja

```powershell
cargo test -q --locked -p mock-phone
```

Testy CLI uruchamiają rzeczywistą binarkę przeciw serwerowi ciemnia-core na losowym porcie pętli zwrotnej, z sekretami w pamięci i testowym Storage. Sprawdzają wszystkie polecenia, paczkę przekraczającą rozmiar kawałka, Unicode, przerwanie procesu i wznowienie, restart serwera, konflikt offset, deduplikację, błędny certyfikat i tokeny, błędy magazynu oraz nieprawidłowe potwierdzenie. Syntetyczne bajty pochodzą z tools/demo-media/fixtures/protocol_payload.rs; to ładunek testu transportu z sygnaturą JPEG, a nie obraz do wizualnego odbioru.

Pełny zapis na dysk, rozpoznawanie typów oraz trwały magazyn Ciemni należą do R1–R3. Wspólny zestaw z mock-ciemnia jest gotowy; mapę PR-TEST-3 i warunki odbioru R3 opisuje [TESTY-PROTOKOLU.md](../../docs/TESTY-PROTOKOLU.md). CI obejmuje testy obu narzędzi na Windows i Linuksie.