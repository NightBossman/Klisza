# Zapis Ciemni — pokrycie R2

DiskStorage w ciemnia-core realizuje zapis na rzeczywistym systemie plików. WindowsDisk w ciemnia zapewnia natywne operacje; adapter testowy rdzenia kontroluje wolne miejsce i awarie. Wszystkie media testowe pochodzą z tools/demo-media/fixtures. Dane i certyfikaty powstają wyłącznie w odizolowanych katalogach tymczasowych.

| Wymaganie | Kontrola automatyczna |
|---|---|
| CI-ZAPIS-1 | .ciemnia/tmp zawiera .part i metadane przed odbiorem; finalna ścieżka i dziennik pozostają puste. WindowsDisk ustawia atrybut ukryty bez usuwania pozostałych atrybutów. |
| CI-ZAPIS-2, D-076 | Wszystkie cztery układy, lokalna data, trwała tożsamość albumu i walidacja daty. |
| CI-ZAPIS-3 | Długość, SHA-256, sygnatura, sync_all, konflikt z inną zawartością, deduplikacja, wyścig przy przeniesieniu, awaria przed i po przeniesieniu, restart bez drugiej kopii. Adapter Windows sprawdza odmowę nadpisania i oba czasy z dokładnością do milisekundy. |
| CI-ZAPIS-4 | Kopia i twarde dowiązanie z trwałego dziennika po restarcie, brak źródła przed i w czasie kopiowania, zgodność bajtów i dat, brak obejścia strażnika. Test Windows sprawdza rzeczywiste współdzielenie danych dowiązania i niezależność kopii; test gałęzi ERROR_NOT_SAME_DEVICE sprawdza przejście na kopię bez maskowania odmowy dostępu. |
| CI-ZAPIS-5 | Granica rozmiar + 1 GiB dla UPLOAD i COPY, rezerwacja pozostałych aktywnych plików, uwzględnienie wznowionego prefiksu; natywny odczyt wolnego miejsca. |
| CI-ZAPIS-6 | Mapowania błędów przenośnych i Windows: brak/nośnik niedostępny, ochrona zapisu, pełny dysk, pozostałe I/O; wstrzyknięta odmowa przeniesienia i ustawienia dat nie daje odbioru. |
| CI-ZAPIS-7 | Zmiana folderu i układu pomiędzy zgłoszeniami; po restarcie oba pliki kończą się w miejscach ustalonych przy zgłoszeniu. |
| CI-ALBUMY-1 | Atomowy albums.json, kolizje nazw i wielkości liter, neutralizacja nazw zarezerwowanych, stały folder i ostatnia nazwa telefonu. |
| CI-ALBUMY-3 | Usunięcie pustego folderu z mapy i ponowne zgłoszenie odtwarza go ze zdarzeniem AlbumFolderRecreated. |
| PR-TRANSFER-3–4 | Przyrostowy skrót oraz ponowne liczenie z .part; rzeczywisty mock-phone/HTTPS po zerwaniu na 73 bajtach i ponownym uruchomieniu serwera/magazynu. |
| PR-TRANSFER-7 | Części starsze niż 7 dni są usuwane wraz z metadanymi, pliki poza katalogiem roboczym pozostają; nowe części nie wygasają. |
| CI-ARCH-1–4 | Trait DiskOps bez Win32 w rdzeniu, ograniczony bufor 64 KiB, magazyn wywoływany przez istniejący wątek serwera. Testy rdzenia także w linuksowym CI. |
| CI-STRAZ-1–4, CI-STRAZ-6 | Ponowne użycie strażnika R1 przy zapisie, wznowieniu i kopii; MZ udające JPEG odrzucane przez HTTPS, bez .part i bez odbioru. Sufiksy nie przekraczają limitów nazw; test linuksowy blokuje przekierowanie folderu przez symlink. |

Kontrole dodatkowe: anulowanie, niezmienność zgłoszenia pod fileId, błędne identyfikatory, przerwany koniec dziennika, uszkodzona pełna linia, sprzątanie po zapisanym odbiorze, odzyskanie osieroconego prefiksu, ponowienie kopii bez skrócenia źródła twardego dowiązania.

Weryfikacja końcowa 2026-10-10 na Windows: 175 testów workspace przeszło, w tym 26 nowych R2; 1 istniejący scenariusz czeka na R3. Build release workspace, fmt/clippy, repo-guard, oba generatory oraz kontrole PE, zasobów ikon i rozmiaru przeszły. Test symlink jest przeznaczony dla linuksowego CI; lokalnie wykonano zamiast niego dodatkowe mapowania błędów Windows.

Polecenia testów etapu:

```text
cargo test -q --locked -p ciemnia-core --test disk_storage --test storage_layout
cargo test -q --locked -p ciemnia
cargo test -q --locked -p mock-ciemnia --test disk_transfer
```

R3 nadal obejmuje indeks pozycji receipts.jsonl, publiczne query/presence i rename albumu oraz przeniesienie całego zestawu zgodności na DiskStorage. Te metody DiskStorage obecnie jawnie zwracają E-C3. Jeden dotychczasowy scenariusz zgodności pozostaje oczekujący, ponieważ kończy się query/presence; osobny test R2 sprawdza już trwałe wznowienie i pliki na dysku. Uruchomienie rdzenia z zasobnikiem i konfiguracją właściciela nastąpi w dalszych etapach R.
