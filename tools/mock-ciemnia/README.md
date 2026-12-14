# mock-ciemnia

Serwer testowy PR-TEST-2: uruchamia HTTPS z ciemnia-core bez interfejsu Windows. Działa na Windows i Linuksie. Korzysta z tego samego TLS 1.3, parowania, autoryzacji, wersji i końcówek API co rdzeń. Punkty awarii są kompilowane wyłącznie przy funkcji Cargo test-faults, włączonej przez to narzędzie. Zwykły build samej Ciemni nie włącza tej funkcji.

## Uruchomienie i parowanie

Pierwszy terminal, z katalogu głównego repozytorium:

```powershell
cargo run -q --locked -p mock-ciemnia -- --port 0
```

Domyślnie serwer nasłuchuje na pętli zwrotnej i próbuje portu 50850 oraz do 19 kolejnych. --port 0 wybiera wolny port. Po starcie stdout zawiera jeden wiersz JSON z rzeczywistym adresem, odciskiem certyfikatu, wersją i stanem. URI z jednorazowym kodem parowania jest w local/mock-ciemnia/pairing.json; nie trafia na stdout. Kod jest ważny 5 minut. Serwer pozostaje aktywny, dopóki terminal przekazuje stdin; quit lub koniec stdin kończy go bez odpytywania.

Drugi terminal:

```powershell
$testPairing = Get-Content local/mock-ciemnia/pairing.json -Raw | ConvertFrom-Json
cargo run -q --locked -p mock-phone -- pair $testPairing.uri
cargo run -q --locked -p mock-phone -- hello
cargo run -q --locked -p mock-phone -- send "<plik testowy>" --album "Test"
cargo run -q --locked -p mock-phone -- query "<SHA-256>"
```

Korzystaj wyłącznie z danych testowych z tools/demo-media. Potwierdzenia są symulowane: narzędzie nie archiwizuje zdjęć na dysku. Nie łącz z nim instalacji Kliszy zawierającej dane właściciela i nie używaj go do zwalniania miejsca w telefonie.

Po parowaniu pairing.json znika. Polecenie pair w pierwszym terminalu otwiera kolejny kod i zapisuje nowy plik; udane parowanie zastępuje poprzednie urządzenie testowe. Polecenia on i off włączają i wyłączają odbieranie, forget unieważnia urządzenie, status wypisuje stan, quit kończy proces. Po off wybierz on przed ponownym pair. Błędne polecenie nie kończy serwera. Przykładowy stdin dla skryptów to status, off, on, pair, quit, każde w osobnej linii.

## Przełączniki awarii

| Opcja | Zachowanie |
|---|---|
| --fail <kod> | Zwraca istniejący błąd JSON z jego klasą i HTTP. Przyjmuje kody z mapowaniem HTTP, np. E-C2, E-C4, E-C6, E-F3, E-X1. E-S3 odrzuca również hello; E-S4 odrzuca parowanie; pozostałe działają na wszystkich żądaniach autoryzowanych. |
| --drop-after <bajty> | Liczy łącznie bajty treści PUT plików od startu procesu. Zapisuje dokładny prefiks i raz zamyka TLS bez odpowiedzi. 0 przerywa przed pierwszym bajtem. Licznik nie obejmuje JSON ani diagnostyki. Kolejne połączenie może wznowić od zwróconego offset. |
| --wrong-hash | Przy zatwierdzeniu pliku zwraca 422/E-F2 nawet dla poprawnej zawartości. Nie tworzy potwierdzenia odbioru. |
| --free-bytes <n> | Podaje symulowane wolne miejsce w status. Odmawia nowego zgłoszenia E-C2, gdy nie wystarcza na plik, pozostałe rezerwacje i zapas 1 GiB. Zapisane bajty zmniejszają wartość status. |
| --slow <ms> | Opóźnia każde żądanie, także hello i pairing, o 0–120000 ms. Oczekiwanie jest asynchroniczne i nie blokuje poleceń sterujących ani innych połączeń. |

Przełączniki można łączyć. Najpierw obowiązuje opóźnienie, potem zwykła kontrola wersji i autoryzacji, następnie wymuszony błąd. Pozostałe awarie działają w odpowiedniej fazie transferu. --fail nie pozwala ominąć autoryzacji ani wysyłać kodów wykrywanych wyłącznie przez klienta, takich jak E-N5.

Przykłady w pierwszym terminalu:

```powershell
cargo run -q --locked -p mock-ciemnia -- --drop-after 65536
cargo run -q --locked -p mock-ciemnia -- --wrong-hash
cargo run -q --locked -p mock-ciemnia -- --free-bytes 0
cargo run -q --locked -p mock-ciemnia -- --fail E-C6 --slow 100
```

Po zerwaniu przez serwer klient mock-phone zachowuje manifest paczki. W drugim terminalu send --resume wznawia tę paczkę; jednorazowa awaria drop-after nie powtarza się w tej samej instancji serwera. Parametr jest ponownie uzbrajany przy uruchomieniu nowego procesu. Wznowienie po restarcie danych magazynu będzie sprawdzane po R2; P4 zachowuje tylko tożsamość i urządzenie.

## Emulator i urządzenie w sieci

Dla emulatora Androida:

```powershell
cargo run -q --locked -p mock-ciemnia -- --bind 0.0.0.0 --advertise 10.0.2.2
```

--name ustawia nazwę komputera w kodzie parowania i w odpowiedzi na parowanie, którą Klisza pokazuje w Centrum Ciemni (domyślnie Mock Ciemnia). Przyjmuje do 64 widocznych znaków bez znaków sterujących, np. --name "Pracownia Łódź" do zrzutów ekranu z emulatora. --save-root zmienia tylko tekst folderu zapisu w odpowiedzi status (domyślnie Simulated memory storage), np. --save-root "D:\Zdjęcia\Ciemnia"; pliki nadal zostają w pamięci.

Dla urządzenia w tej samej sieci podaj w --advertise prywatny adres komputera i pozostaw --bind 0.0.0.0, albo użyj tego samego prywatnego adresu w obu opcjach. Dane z pairing.json można przekazać testowemu klientowi jako URI parowania. Nie ma nieszyfrowanego HTTP. Obowiązuje filtr prywatnych adresów IPv4 z rdzenia; narzędzie nie ogłasza mDNS, które należy do R. Zmiana portu przy restarcie wymaga jawnego --address i tego samego --fingerprint w mock-phone, jak opisano w jego README.

## Stan i granice symulacji

--state-dir <katalog> wybiera osobny katalog testowy; domyślny local/mock-ciemnia jest ignorowany przez Git. secrets.json zawiera jawny testowy klucz TLS i skrót tokenu urządzenia. Stan zapisuje się atomowo przez plik tymczasowy, sync_all i rename. Uszkodzony lub za duży stan (ponad 1 MiB) przerywa start bez regenerowania certyfikatu. URI parowania oraz lokalnych plików stanu nie dodawaj do repozytorium. Narzędzie nie odczytuje danych właściwej instalacji Ciemni i nie używa DPAPI.

Magazyn trzyma bajty oraz metadane wyłącznie w pamięci. Limit zgłoszonych danych całej instancji i pojedynczego pliku wynosi 64 MiB; deduplikacja nie rezerwuje dodatkowych bajtów. Metadane są ograniczone do 4096 plików i 256 paczek, także dla plików pustych. SHA-256 powstaje przyrostowo podczas zapisu, a potwierdzenie dopiero po zgodności długości i skrótu. Deduplikacja, kopia do innego albumu, zapytanie o obecność, anulowanie i zmiana nazwy operują na tym stanie. Ponowne zgłoszenie tego samego fileId wymaga identycznych metadanych.

Od R1 magazyn używa strażnika rdzenia: zgodność rozszerzenia/MIME, przyrostowe sygnatury, ftyp z markami zgodnymi oraz DocType EBML. Oczyszcza nazwy plików i albumów. Niezgodny typ daje E-F3 bez potwierdzenia; dalszy zapis tego fileId jest blokowany. Podwójne rozszerzenia mają osobny wpis na stderr z fileId i wynikiem, bez surowej nazwy. Deduplikacja i kopia nie mogą obejść typu zweryfikowanej zawartości. Pokrycie opisuje [TESTY-STRAZNIKA.md](../../docs/TESTY-STRAZNIKA.md).

Restart usuwa dane transferu i potwierdzenia, zachowując certyfikat oraz sparowane urządzenie. Trwałe pliki .part, rzeczywisty zapis, dzienniki i układy katalogów powstają w R2–R3. Symulacja w pamięci nie zastępuje ich.

Kody wyjścia: 0 — normalne zakończenie, 1 — błąd serwera lub lokalnego stanu, 2 — błędne argumenty. --help nie tworzy stanu ani serwera.

## Weryfikacja

```powershell
cargo test -q --locked -p mock-ciemnia
cargo build -q --locked --release -p mock-ciemnia
```

21 testów sprawdza parser, tożsamość, proces CLI i HTTPS. Obejmują wszystkie przełączniki, kody HTTP i klasy, ochronę autoryzacji, wysyłkę wielu kawałków przez mock-phone, wznowienie od dokładnego prefiksu także po przejściu między plikami, zerwanie przed pierwszym bajtem, brak potwierdzenia dla błędnego skrótu, granicę zapasu 1 GiB, sterowanie podczas opóźnienia, deduplikację, kopię, konflikt nazwy, powtarzanie zgłoszeń, granice danych i metadanych oraz restart i uszkodzenie tożsamości. Syntetyczna zawartość pochodzi z tools/demo-media/fixtures/protocol_payload.rs. Testy workspace w CI uruchamiają ten sam zestaw na Windows i Linuksie.

## Zestaw zgodności

Wspólne testy PR-TEST-3, ich pokrycie i ostatni scenariusz oczekujący na pełny Storage opisuje [TESTY-PROTOKOLU.md](../../docs/TESTY-PROTOKOLU.md). Od R1 odrzucanie typu przechodzi, również dla MZ przemianowanego na JPEG. Zestaw ma także regresje nazw, typów przez HTTPS, deduplikacji/kopii i niepełnej sygnatury. Uruchomienie: cargo test -q --locked -p mock-ciemnia --test conformance. Wygasanie kodu ma testowy czas ważności ustawiany wyłącznie przez API test-faults; zwykłe parowanie nadal trwa 5 minut.
