# Protokół Klisza ↔ Ciemnia

Jedyne źródło prawdy o komunikacji między Kliszą a Ciemnią (D-086).
Obie strony implementują dokładnie ten dokument. Żadna nie zmienia go jednostronnie.
Pojęcia według `docs/SLOWNIK.md`, decyzje według `docs/DECISIONS.md`.

**Wersja protokołu: 1**

## 1. Zasady ogólne

- **PR-OGOLNE-1** Klisza jest klientem, Ciemnia serwerem. Transfer odbywa się tylko w kierunku telefon → PC (D-084).
- **PR-OGOLNE-2** Transport to HTTP/1.1 z utrzymywaniem połączenia (keep-alive) przez TLS 1.3. Nieszyfrowany ruch nie istnieje.
- **PR-OGOLNE-3** Treści sterujące to JSON w UTF-8 z nazwami pól w `camelCase`. Treść pliku to surowe bajty (`application/octet-stream`).
- **PR-OGOLNE-4** Każde żądanie i każda odpowiedź zawiera nagłówek `Ciemnia-Protocol: 1`.
- **PR-OGOLNE-5** Każdy znacznik czasu to ISO 8601 w UTC z milisekundami, np. `2026-10-04T12:30:00.123Z`. Wyjątek: `takenLocalDate` (sekcja 7) jest lokalną datą kalendarzową `RRRR-MM-DD`.
- **PR-OGOLNE-6** Każdy skrót to SHA-256 zapisany 64 małymi znakami szesnastkowymi.
- **PR-OGOLNE-7** Identyfikatory `deviceId`, `batchId`, `fileId` i `albumId` to UUID v4 generowane przez Kliszę. `ciemniaId` generuje Ciemnia (sekcja 3).
- **PR-OGOLNE-8** Ścieżki w protokole są względne wobec folderu zapisu i używają `/` jako separatora. Ciemnia sama zamienia je na ścieżki Windows.
- **PR-OGOLNE-9** Treść JSON ma najwyżej 1 MiB. Nieznane pola są ignorowane, więc dodanie pola nie wymaga zmiany wersji (sekcja 11).
- **PR-OGOLNE-10** Ciemnia przyjmuje połączenia wyłącznie z prywatnych zakresów IPv4 (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`, `169.254.0.0/16`) oraz z pętli zwrotnej dla testów. Pozostałe zamyka bez odpowiedzi.

## 2. Bezpieczeństwo

- **PR-TLS-1** Przy pierwszym uruchomieniu Ciemnia generuje parę kluczy ECDSA P-256 i samopodpisany certyfikat ważny 20 lat. Certyfikat nie zmienia się, dopóki istnieją dane Ciemni.
- **PR-TLS-2** Klisza nie weryfikuje nazwy hosta ani łańcucha zaufania. Zamiast tego porównuje SHA-256 certyfikatu (kodowanie DER) z odciskiem przypiętym przy parowaniu. Niezgodność oznacza natychmiastowe zerwanie połączenia i błąd `E-S1`.
- **PR-TLS-3** Każde żądanie poza `GET /v1/hello` i `POST /v1/pairing` zawiera nagłówki `Authorization: Bearer <deviceToken>` oraz `Klisza-Device: <deviceId>`.
- **PR-TLS-4** `deviceToken` to 256 losowych bitów zakodowanych w base64url. Ciemnia przechowuje wyłącznie jego skrót SHA-256.
- **PR-TLS-5** Ciemnia pamięta jedno sparowane urządzenie, a Klisza jedną Ciemnię (D-083).

## 3. Wykrywanie

- **PR-WYKRYWANIE-1** Ciemnia ogłasza się przez mDNS/DNS-SD jako usługa `_ciemnia._tcp.local.`. Nazwa instancji to nazwa komputera, a port jest w rekordzie SRV.
- **PR-WYKRYWANIE-2** Rekord TXT zawiera `v=1` (wersja protokołu) oraz `id=<ciemniaId>`. `ciemniaId` to pierwsze 16 znaków szesnastkowych odcisku certyfikatu.
- **PR-WYKRYWANIE-3** Ciemnia ogłasza się tylko przy włączonym odbieraniu. Wyłączenie odbierania wycofuje ogłoszenie i zamyka port (D-077).
- **PR-WYKRYWANIE-4** Klisza uznaje za swoją wyłącznie instancję z `id` zgodnym z przypiętym certyfikatem. Inne instancje `_ciemnia._tcp` ignoruje.
- **PR-WYKRYWANIE-5** Kolejność prób połączenia:
  1. adres z mDNS,
  2. ostatni adres, przez który połączenie się udało,
  3. adresy z kodu QR,
  4. adres wpisany ręcznie w ustawieniach.
- **PR-WYKRYWANIE-6** Domyślny port to `50850`. Gdy jest zajęty, Ciemnia bierze kolejny wolny. Klisza nigdy nie zakłada portu, tylko bierze go z mDNS, z kodu QR albo z ostatniego udanego połączenia.
- **PR-WYKRYWANIE-7** Klisza prowadzi wykrywanie tylko wtedy, gdy jest na pierwszym planie albo gdy kolejka nie jest pusta (D-089).

## 4. Parowanie

- **PR-PAROWANIE-1** Właściciel wybiera w zasobniku „Sparuj nowe urządzenie…”. Jeśli urządzenie jest już sparowane, Ciemnia najpierw pyta: „Obecne urządzenie (nazwa) zostanie zapomniane. Kontynuować?”.
- **PR-PAROWANIE-2** Ciemnia tworzy `pairingToken` (128 losowych bitów, base64url). Token jest ważny 5 minut i jednorazowy. Okno parowania pokazuje kod QR i odliczanie.
- **PR-PAROWANIE-3** Treść kodu QR:
  ```
  ciemnia://pair?v=1&h=<adresy>&p=<port>&t=<pairingToken>&f=<odcisk>&n=<nazwa>
  ```
  - `h` zawiera wszystkie aktywne prywatne adresy IPv4 komputera, oddzielone przecinkami.
  - `f` to pełny SHA-256 certyfikatu w base64url.
  - `n` to nazwa komputera zakodowana procentowo.

  Klisza próbuje adresów po kolei, bo komputer z kartami wirtualnymi (Hyper-V, WSL, VPN) ma ich kilka.
- **PR-PAROWANIE-4** Klisza łączy się, sprawdza odcisk z kodu QR (PR-TLS-2) i wysyła `POST /v1/pairing`.
- **PR-PAROWANIE-5** Po sukcesie Ciemnia zamyka okno parowania, unieważnia token, zapisuje urządzenie (zastępując poprzednie) i pokazuje powiadomienie „Sparowano z (nazwa urządzenia)”.
- **PR-PAROWANIE-6** Po 5 nieudanych próbach z błędnym tokenem Ciemnia zamyka okno parowania.
- **PR-PAROWANIE-7** Klisza rejestruje obsługę adresów `ciemnia://pair`. Kod zeskanowany systemową aplikacją aparatu otwiera wtedy Kliszę.
- **PR-PAROWANIE-8** Zapomnienie po stronie Ciemni („Zapomnij urządzenie”) unieważnia `deviceToken`, a kolejne żądanie Kliszy dostaje `E-S2`. Zapomnienie po stronie Kliszy usuwa jej dane parowania i wysyła `DELETE /v1/pairing`, a niepowodzenie tego wywołania jest ignorowane.

## 5. Wersje

- **PR-WERSJA-1** Po każdym nawiązaniu połączenia Klisza zaczyna od `GET /v1/hello` i porównuje `protocolVersion` ze swoją.
- **PR-WERSJA-2** Ciemnia odrzuca żądanie z nagłówkiem `Ciemnia-Protocol` innym niż własny, zwracając HTTP 426 i `E-S3`.
- **PR-WERSJA-3** Obie strony pochodzą z tego samego wydania (D-008). README zaleca aktualizowanie obu naraz.

## 6. Odpowiedź z błędem

Każda odpowiedź z kodem HTTP 4xx lub 5xx (poza 409 z sekcji 7.4) ma treść:

```json
{
  "error": {
    "code": "E-C2",
    "message": "Brak miejsca na dysku",
    "class": "PERMANENT",
    "details": { "freeBytes": 1048576, "requiredBytes": 734003200 }
  }
}
```

`message` jest po polsku, dla dziennika. Klisza wyświetla tytuł i radę z własnego katalogu (sekcja 9), a nie `message`.

## 7. API

### 7.1 Przegląd

| Metoda i ścieżka | Autoryzacja | Cel |
|---|---|---|
| `GET /v1/hello` | brak | Tożsamość i wersje |
| `POST /v1/pairing` | `pairingToken` | Parowanie |
| `DELETE /v1/pairing` | token urządzenia | Zapomnienie urządzenia |
| `GET /v1/status` | token urządzenia | Stan Ciemni |
| `GET /v1/ping` | token urządzenia | Pomiar opóźnienia |
| `POST /v1/diagnostics/throughput` | token urządzenia | Test przepustowości |
| `POST /v1/batches` | token urządzenia | Otwarcie paczki |
| `POST /v1/batches/{batchId}/finish` | token urządzenia | Zamknięcie paczki |
| `POST /v1/files` | token urządzenia | Zgłoszenie pliku |
| `PUT /v1/files/{fileId}/content?offset=N` | token urządzenia | Wysłanie kawałka |
| `POST /v1/files/{fileId}/commit` | token urządzenia | Zatwierdzenie pliku |
| `DELETE /v1/files/{fileId}` | token urządzenia | Anulowanie pliku |
| `POST /v1/receipts/query` | token urządzenia | Odbiory i obecność plików |
| `POST /v1/albums/{albumId}/rename` | token urządzenia | Zmiana nazwy folderu albumu |

### 7.2 Tożsamość, parowanie, stan

`GET /v1/hello` → 200
```json
{ "protocolVersion": 1, "ciemniaId": "3fa85f6457174562", "name": "NIGHT-PC",
  "appVersion": "0.6.0", "pairingOpen": false }
```

`POST /v1/pairing`
```json
{ "pairingToken": "…", "deviceId": "…", "deviceName": "POCO X3 Pro", "kliszaVersion": "0.6.0" }
```
→ 200 `{ "deviceToken": "…", "ciemniaId": "…", "name": "NIGHT-PC", "appVersion": "0.6.0" }`. Zły lub wygasły token: 401 i `E-S4`.

`GET /v1/status` → 200
```json
{ "receiving": true, "saveRootDisplay": "D:\\Zdjęcia\\Z telefonu", "freeBytes": 442381631488,
  "subfolderLayout": "BY_ALBUM", "maxFileBytes": 4294967296, "maxParallelUploads": 2,
  "chunkMaxBytes": 8388608, "appVersion": "0.6.0" }
```
`subfolderLayout` przyjmuje wartości `NONE`, `YEAR_MONTH`, `YEAR_MONTH_DAY`, `BY_ALBUM` (D-076).

`GET /v1/ping` → 200 `{ "serverTime": "2026-10-04T12:30:00.123Z" }`.

`POST /v1/diagnostics/throughput`: losowe bajty, najwyżej 16 MiB. Ciemnia czyta je i odrzuca, bez zapisu na dysk → 200 `{ "bytes": 10485760, "millis": 214 }`.

### 7.3 Paczki

`POST /v1/batches` → 201
```json
{ "batchId": "…", "itemCount": 14, "totalBytes": 327155712, "videoCount": 3, "deviceName": "POCO X3 Pro" }
```
Ciemnia pokazuje powiadomienie startowe, jeśli użytkownik je włączył (D-079, D-388).
- `videoCount` i `deviceName` są opcjonalne (PR-ZMIANY-1). `videoCount` to liczba filmów w paczce. Ciemnia nazywa nim rodzaj multimediów w powiadomieniu startowym.
- `deviceName` to nazwa handlowa telefonu w chwili wysyłki. Poprawna nazwa, inna od zapamiętanej, zastępuje nazwę sparowanego urządzenia.
- Ponowne otwarcie tej samej paczki porównuje tylko `batchId`, `itemCount` i `totalBytes`.

`POST /v1/batches/{batchId}/finish` → 200
```json
{ "received": 12, "deduplicated": 1, "failed": [ { "fileName": "setup.exe", "code": "E-F3" } ] }
```
Ciemnia pokazuje powiadomienie końcowe. Paczka bez aktywności przez 15 minut zamyka się bez powiadomienia, z wpisem w dzienniku.

### 7.4 Pliki

**Zgłoszenie** `POST /v1/files`
```json
{
  "fileId": "…", "batchId": "…",
  "sha256": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
  "size": 4183920, "fileName": "IMG_20261003_141522.jpg", "mimeType": "image/jpeg",
  "mtimeMs": 1759493722000, "takenLocalDate": "2026-10-03",
  "album": { "albumId": "…", "name": "F1 memy, reakcje i ciekawostki" }
}
```
- `album` jest zawsze obecne, bo każdy element leży w jakimś folderze. Dla elementów z kosza to album pierwotny. Dla Prywatnych to album „Prywatne”.
- `takenLocalDate` to lokalna data wykonania według D-026, używana w układach z datą.

Możliwe odpowiedzi:

| Odpowiedź | Znaczenie |
|---|---|
| 200 `{ "action": "UPLOAD", "offset": 0 }` | Wysyłaj od `offset`. Wartość większa od 0 oznacza wznowienie z pliku `.part`. |
| 200 `{ "action": "ALREADY_RECEIVED", "receipt": {…} }` | Plik o tym skrócie już leży w folderze docelowym. |
| 200 `{ "action": "COPIED_ON_PC", "receipt": {…} }` | Plik o tym skrócie był na PC w innym folderze. Ciemnia skopiowała go lokalnie (albo utworzyła twarde dowiązanie), bez wysyłania danych. |
| 415 `E-F3` | Typ spoza listy dozwolonych (sekcja 8). |
| 413 `E-F4` | Plik przekracza `maxFileBytes`. |
| 507 `E-C2` | Za mało miejsca: obowiązuje zapas 1 GiB ponad rozmiar pliku. |
| 503 `E-C3` / 403 `E-C4` | Folder zapisu niedostępny / brak uprawnień do zapisu. |

**Kawałek** `PUT /v1/files/{fileId}/content?offset=N`
- **Treść:** surowe bajty, najwyżej `chunkMaxBytes`.
- **Odpowiedź:** 200 `{ "offset": <nowa długość> }`.
- **Niezgodny `offset`:** 409 `{ "offset": <faktyczna długość> }`, bez kodu błędu. Klisza wznawia od podanej wartości.
- **Kontrola typu:** po otrzymaniu pierwszych 64 bajtów Ciemnia sprawdza sygnaturę (sekcja 8). Przy niezgodności zwraca 415 `E-F3` i usuwa plik `.part`.

**Zatwierdzenie** `POST /v1/files/{fileId}/commit` → 200 `{ "receipt": {…} }`, przy niezgodnym skrócie 422 `E-F2`. Ciemnia wykonuje kolejno:
1. sprawdza długość,
2. sprawdza skrót,
3. wymusza zapis na nośnik,
4. rozwiązuje konflikt nazw (D-052),
5. przenosi plik atomowo do folderu docelowego,
6. ustawia daty pliku,
7. dopisuje wpis do dziennika odbiorów.

**Anulowanie** `DELETE /v1/files/{fileId}` → 204. Plik `.part` jest usuwany.

**Potwierdzenie odbioru:**
```json
{ "fileId": "…", "sha256": "…",
  "relativePath": "F1 memy, reakcje i ciekawostki/IMG_20261003_141522.jpg",
  "receivedAt": "2026-10-04T12:30:01.456Z", "via": "UPLOAD" }
```
Pole `via` przyjmuje wartości `UPLOAD`, `DEDUP` albo `COPY`. Klisza oznacza element jako „na PC” (D-094) tylko na podstawie potwierdzenia odbioru.

### 7.5 Odbiory i obecność

`POST /v1/receipts/query`, najwyżej 500 skrótów:
```json
{ "sha256": ["…", "…"], "checkPresence": true }
```
→ 200
```json
{ "items": [ { "sha256": "…", "known": true,
               "relativePaths": ["F1 memy, reakcje i ciekawostki/IMG_1.jpg"], "present": true } ] }
```
- `present` oznacza, że plik istnieje pod zapisaną ścieżką i ma zapisany rozmiar. Skrót nie jest liczony ponownie.
- Klisza używa tego wywołania:
  - do sprawdzania obecności z historii;
  - do odtworzenia znaczników „na PC” po reinstalacji Kliszy (na przykład dla „Wyślij brakujące”).

### 7.6 Zmiana nazwy folderu albumu

`POST /v1/albums/{albumId}/rename` z treścią `{ "newName": "F1 2026" }`. Odpowiedzi:
- 200 `{ "renamed": true, "relativeFolder": "F1 2026" }`: nazwa folderu na PC została zmieniona;
- 200 `{ "renamed": false, "reason": "NOT_MAPPED" }`: album nie ma jeszcze folderu na PC albo układ nie jest `BY_ALBUM`;
- 409 `E-C5`: folder o nowej nazwie już istnieje.

Nazwa przechodzi oczyszczanie według D-080.

## 8. Lista dozwolonych typów

Ciemnia sprawdza zgodność rozszerzenia, deklarowanego `mimeType` i sygnatury zawartości. Wszystkie trzy muszą wskazywać ten sam typ z poniższej listy.

| Typ | `mimeType` | Rozszerzenia | Sygnatura |
|---|---|---|---|
| JPEG | `image/jpeg` | jpg, jpeg | `FF D8 FF` |
| PNG | `image/png` | png | `89 50 4E 47 0D 0A 1A 0A` |
| GIF | `image/gif` | gif | `GIF87a` lub `GIF89a` |
| WebP | `image/webp` | webp | `RIFF` (0–3) i `WEBP` (8–11) |
| BMP | `image/bmp` | bmp | `BM` |
| HEIC/HEIF | `image/heic`, `image/heif` | heic, heif | `ftyp` (4–7), marka `heic`, `heix`, `mif1`, `msf1` |
| AVIF | `image/avif` | avif | `ftyp` (4–7), marka `avif`, `avis` |
| DNG/TIFF | `image/x-adobe-dng`, `image/tiff` | dng, tif, tiff | `49 49 2A 00` lub `4D 4D 00 2A` |
| JPEG XL | `image/jxl` | jxl | `FF 0A` lub `00 00 00 0C 4A 58 4C 20` |
| MP4 | `video/mp4` | mp4, m4v | `ftyp` (4–7), marka `isom`, `iso2`, `mp41`, `mp42`, `avc1`, `M4V ` |
| MOV | `video/quicktime` | mov | `ftyp` (4–7), marka `qt  ` |
| 3GP | `video/3gpp` | 3gp | `ftyp` (4–7), marka `3gp4`, `3gp5`, `3gp6` |
| MKV | `video/x-matroska` | mkv | `1A 45 DF A3` |
| WebM | `video/webm` | webm | `1A 45 DF A3` |

- **Marki `ftyp`.** Typ jest akceptowany, gdy pasuje marka główna albo którakolwiek z marek zgodnych.
- **Prawidłowy plik odrzucony przez strażnika** to błąd po stronie listy, a nie pliku. Agent dopisuje markę do tej tabeli i zapisuje decyzję w dzienniku.
- **Zdjęcia ruchome** to JPEG z dołączonym wideo, więc przechodzą jako JPEG.

## 9. Katalog błędów

Kody zapisuje się w dokumentach i kodzie jako `E-…`, a w interfejsie bez prefiksu (D-017).

**Klasy błędów:**
- `TRANSIENT` (przejściowy): ponawiany automatycznie z rosnącymi odstępami, od 5 s, za każdym razem dwukrotnie dłużej, najwyżej 15 min, z losowym rozrzutem ±20%.
- `WAIT` (oczekujący): wznawiany, gdy ustąpi warunek, czyli po zmianie sieci albo pojawieniu się Ciemni w mDNS, oraz przy okresowym sprawdzeniu (D-089).
- `PERMANENT` (trwały): czeka na właściciela i przycisk „Ponów”.

Błędy z dopiskiem „3×” są przejściowe przez 3 próby, a potem stają się trwałe.

Kolumna „Wykrywa” mówi, która strona stwierdza błąd: K to Klisza, C to Ciemnia.

| Kod | Tytuł w UI | Wykrywa | Klasa | Najczęstsza przyczyna | Rada |
|---|---|---|---|---|---|
| E-N1 | Brak Wi-Fi | K | WAIT | Telefon nie jest w sieci Wi-Fi | Połącz się z siecią domową |
| E-N2 | VPN blokuje sieć lokalną | K | WAIT | Aktywny VPN przechwytuje ruch lokalny | Wyłącz VPN albo zezwól w nim na ruch lokalny |
| E-N3 | Nie znaleziono Ciemni | K | WAIT | Komputer wyłączony lub uśpiony, odbieranie wyłączone, izolacja klientów w routerze | Sprawdź komputer i ikonę Ciemni w zasobniku |
| E-N4 | Komputer nieosiągalny | K | TRANSIENT | Adres jest znany, ale połączenie jest odrzucane: zapora Windows albo sieć oznaczona jako publiczna | Zezwól Ciemni w zaporze dla sieci prywatnych |
| E-N5 | Połączenie zerwane | K | TRANSIENT | Utrata zasięgu albo usypianie Wi-Fi w trakcie | Wysyłka wznowi się sama od miejsca przerwania |
| E-S1 | Certyfikat się nie zgadza | K | PERMANENT | Dane Ciemni zostały usunięte albo inna maszyna podszywa się pod Ciemnię | Sparuj ponownie, jeśli Ciemnia była reinstalowana |
| E-S2 | Urządzenie niesparowane | C | PERMANENT | Ciemnia zapomniała to urządzenie | Sparuj ponownie |
| E-S3 | Niezgodna wersja protokołu | K, C | PERMANENT | Klisza i Ciemnia pochodzą z różnych wydań | Zaktualizuj obie z tego samego wydania |
| E-S4 | Kod parowania wygasł | C | PERMANENT | Minęło 5 minut albo kod został już użyty | Rozpocznij parowanie od nowa |
| E-C1 | Odbieranie wstrzymane | C | WAIT | Odbieranie wyłączono w trakcie transferu | Włącz odbieranie w zasobniku |
| E-C2 | Brak miejsca na dysku | C | PERMANENT | Dysk docelowy jest pełny | Zwolnij miejsce albo zmień folder zapisu |
| E-C3 | Folder zapisu niedostępny | C | PERMANENT | Dysk odłączony albo folder usunięty | Podłącz dysk albo wybierz folder w zasobniku |
| E-C4 | Brak uprawnień do zapisu | C | PERMANENT | Folder tylko do odczytu albo chroniony | Wybierz inny folder zapisu |
| E-C5 | Konflikt nazwy folderu | C | PERMANENT | Folder o nowej nazwie albumu już istnieje na PC | Zmień nazwę albumu albo folderu na PC |
| E-C6 | Błąd zapisu na dysku | C | TRANSIENT (3×) | Błąd wejścia/wyjścia dysku | Sprawdź dysk docelowy |
| E-F1 | Plik zmienił się lub zniknął | K | PERMANENT | Plik usunięto albo zmieniono na telefonie przed wysłaniem | Wyślij aktualną wersję albo usuń z kolejki |
| E-F2 | Niezgodny skrót | C | TRANSIENT (3×) | Dane uszkodziły się w drodze | Zwykle znika przy ponownej próbie |
| E-F3 | Typ odrzucony | C | PERMANENT | Typ spoza listy dozwolonych albo zawartość niezgodna z rozszerzeniem | Ten plik nie zostanie przyjęty |
| E-F4 | Plik przekracza limit | C | PERMANENT | Rozmiar powyżej limitu Ciemni | Zwiększ limit w Ciemni |
| E-A1 | System wstrzymał zadanie | K | TRANSIENT | Oszczędzanie baterii MIUI | Ustaw baterię Kliszy na „Bez ograniczeń” |
| E-A2 | Brak dostępu do pliku | K | PERMANENT | Cofnięto uprawnienia Kliszy | Przywróć uprawnienia w ustawieniach |
| E-A3 | Brak zgody na sieć lokalną | K | PERMANENT | Android 17+ bez uprawnienia sieci lokalnej | Zezwól Kliszy na dostęp do urządzeń w pobliżu |
| E-X1 | Nieoczekiwany błąd | K, C | TRANSIENT (3×) | Błąd programu | Skopiuj dziennik i dołącz go do następnego planu |

**Rozróżnienie E-N3 i E-N4:**
- E-N3: Ciemni nie znaleziono żadną metodą wykrywania.
- E-N4: adres jest znany, z mDNS albo zapisany, ale połączenie się nie udaje. Prawie zawsze winna jest zapora Windows.

**E-C1 widać tylko w trakcie transferu.** Wyłączona Ciemnia zamyka port, więc poza transferem Klisza widzi E-N3. Podpowiedź do E-N3 wymienia wyłączone odbieranie jako jedną z przyczyn.

**Mapowanie HTTP:**

| HTTP | Błąd |
|---|---|
| 401 | E-S2, a przy parowaniu E-S4 |
| 403 | E-C4 |
| 409 | konflikt przesunięcia, a przy zmianie nazwy E-C5 |
| 413 | E-F4 |
| 415 | E-F3 |
| 422 | E-F2 |
| 426 | E-S3 |
| 500 | E-C6 albo E-X1 |
| 503 | E-C1 albo E-C3 |
| 507 | E-C2 |

## 10. Przebieg wysyłki i odporność

- **PR-TRANSFER-1** Klisza obsługuje paczki z kolejki po kolei. W obrębie paczki wysyła równolegle najwyżej `maxParallelUploads` plików.
- **PR-TRANSFER-2** Przed zgłoszeniem pliku Klisza liczy jego skrót (strumieniowo, sprzętowym SHA-256) i zapisuje rozmiar oraz datę modyfikacji. Przed zgłoszeniem i przed zatwierdzeniem sprawdza, że oba się nie zmieniły. Zmiana albo brak pliku oznacza `E-F1`.
- **PR-TRANSFER-3** Ciemnia liczy skrót przyrostowo przy zapisie kawałków. Po swoim restarcie liczy go od nowa z istniejącego pliku `.part`.
- **PR-TRANSFER-4** Metadane zgłoszenia Ciemnia zapisuje obok pliku `.part`, więc wznowienie działa także po restarcie Ciemni.
- **PR-TRANSFER-5** Limity czasu po stronie Kliszy: połączenie 5 s, odczyt 30 s, zatwierdzenie i kopiowanie lokalne (`COPIED_ON_PC`) 120 s.
- **PR-TRANSFER-6** Wyłączenie odbierania w trakcie transferu: Ciemnia odpowiada na trwające żądania `E-C1` i zamyka port najpóźniej po 2 s.
- **PR-TRANSFER-7** Ciemnia usuwa przy starcie pliki `.part` nieaktywne od ponad 7 dni.
- **PR-TRANSFER-8** Na koniec paczki Klisza zawsze wywołuje `finish`, także gdy część plików zakończyła się błędem.

## 11. Zmiany protokołu

- **PR-ZMIANY-1** Dodanie pola, końcówki API albo kodu błędu, które druga strona może zignorować, nie zmienia wersji.
- **PR-ZMIANY-2** Każda zmiana znaczenia, usunięcie pola albo zmiana zachowania podnosi wersję protokołu o 1.
- **PR-ZMIANY-3** Zmiana protokołu wymaga wpisu w dzienniku decyzji i aktualizacji tego dokumentu w tym samym commicie co kod obu stron.

## 12. Narzędzia testowe

- **PR-TEST-1** `tools/mock-phone` to CLI w Rust, które udaje Kliszę i ma polecenia:
  - `hello`;
  - `pair <uri>`;
  - `send <pliki…> [--album <nazwa>]`;
  - `send --drop-after <bajty>` (przerwanie w trakcie);
  - `query <skróty…>`;
  - `rename-album <albumId> <nazwa>`;
  - `throughput`.
- **PR-TEST-2** `tools/mock-ciemnia` uruchamia rdzeń Ciemni bez interfejsu Windows. Na żądanie wstrzykuje błędy przełącznikami, m.in.:
  - `--fail <kod>`;
  - `--drop-after <bajty>`;
  - `--wrong-hash`;
  - `--free-bytes <n>`;
  - `--slow <ms>`.

  Służy do testów Kliszy na emulatorze (adres `10.0.2.2`) i na urządzeniu w tej samej sieci.
- **PR-TEST-3** Każdy z poniższych scenariuszy ma test zgodności przechodzący na obu narzędziach:
  - pełna wysyłka paczki;
  - wznowienie po przerwaniu;
  - wznowienie po restarcie Ciemni;
  - niezgodny skrót;
  - odrzucony typ (także `.exe` przemianowany na `.jpg`);
  - plik za duży;
  - brak miejsca;
  - deduplikacja w tym samym folderze;
  - kopia lokalna z innego folderu;
  - zmiana nazwy folderu albumu i jej konflikt;
  - niezgodna wersja protokołu;
  - niezgodny certyfikat;
  - wygasły kod parowania;
  - wyłączenie odbierania w trakcie transferu.
