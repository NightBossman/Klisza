# Decyzje projektu Klisza / Ciemnia

Rejestr decyzji projektu. Specyfikacje odwołują się do numerów `D-NNN` zamiast powtarzać uzasadnienia.
Pojęcia według `docs/SLOWNIK.md`.

## Zasady prowadzenia

- Plik jest dopisywany, nie przepisywany. Nowe decyzje trafiają na koniec sekcji „Dziennik decyzji pętli 1” z kolejnym numerem.
- Decyzji się nie usuwa. Zastąpiona dostaje dopisek `ZASTĄPIONA przez D-NNN`, a nowa wskazuje, którą zastępuje.
- Decyzje D-001 do D-110 zapadły podczas planowania (2026-10-04) i są **decyzjami właściciela**. Agent ich nie zmienia. Gdy któraś okaże się niewykonalna, agent zapisuje odstępstwo w `STATUS.md`, decyzję zastępczą w dzienniku i pracuje dalej.
- Każdy wpis agenta podaje etap, w którym zapadł, np. `(etap C3)`.

Format wpisu:

```
### D-NNN · Tytuł
- **Decyzja:** co postanowiono.
- **Dlaczego:** najważniejszy powód.
```

---

## 1. Projekt i proces

### D-001 · Nazwy i rola komponentów
- **Decyzja:** Aplikacja na Androida to **Klisza**, komponent Windows to **Ciemnia**. Ciemnia nie ma funkcji przeglądania plików ani celu bez sparowanej Kliszy. Jej jedyny interfejs to ikona w zasobniku i okno parowania.
- **Dlaczego:** Ciemnia działa w tle stale, więc dostaje wyłącznie to, co niezbędne do odbioru plików.

### D-002 · Dystrybucja poza Sklepem Play i stała tożsamość
- **Decyzja:** Klisza nie trafia do Sklepu Play. Nazwa pakietu `pl.nightbosman.klisza` i klucz podpisujący są ustalone przy pierwszym buildzie i nigdy się nie zmieniają. Keystore i hasła są poza repozytorium (menedżer haseł właściciela + GitHub Secrets).
- **Dlaczego:** Weryfikacja deweloperów Google wiąże rejestrację aplikacji z nazwą pakietu i kluczem; w Polsce obowiązek ma wejść w 2027 r. Utrata klucza oznacza brak aktualizacji bez odinstalowania i utraty danych Kliszy. Ścieżki instalacji na przyszłość: konto dla hobbystów (do 20 urządzeń), ADB, zaawansowany tryb sideloadingu.

### D-003 · Monorepo
- **Decyzja:** Jedno repozytorium z katalogami `android/` (Klisza), `desktop/` (Ciemnia), `tools/` (mock-phone, mock-server, repo-guard, konwerter ikon), `docs/`, `assets/`. Szczegóły w `docs/struktura.md`.
- **Dlaczego:** Wspólny kontrakt (`docs/PROTOCOL.md`) i wspólna wersja wymagają jednego miejsca.

### D-004 · Kategorie i etapy
- **Decyzja:** Praca dzieli się na kategorie tematyczne oznaczone literą, złożone z etapów oznaczonych numerem, np. `C3`. Kategorie pętli 1: A Fundament, P Protokół, B Indeks, C Przeglądanie, D Podgląd, E Albumy i organizacja, F Kosz, G Statystyki, H Sprzątacz, R Ciemnia, T Transfer, W Wydania. Kolejność i zależności określa `docs/plans/LOOP-1.md`.
- **Dlaczego:** Etap to mała, sprawdzalna jednostka, a kategoria grupuje etapy w całość widoczną dla użytkownika.

### D-005 · Definicja ukończenia etapu
- **Decyzja:** Etap jest ukończony, gdy: buduje się każdy komponent, którego dotyczy; testy przechodzą; strażnik repozytorium nie zgłasza naruszeń; jest commit z identyfikatorem etapu; `STATUS.md` jest zaktualizowany. Wpis w `CHANGELOG.md` powstaje przy ukończeniu całej kategorii.
- **Dlaczego:** Jednoznaczne kryterium pozwala agentowi samodzielnie stwierdzić koniec pracy.

### D-006 · Autonomia agenta
- **Decyzja:** Gdy plan jest niejasny albo niewykonalny, agent podejmuje rozsądną decyzję, zapisuje ją w dzienniku decyzji, wpisuje odstępstwo do `STATUS.md` i pracuje dalej. Nie zatrzymuje się, by pytać.
- **Dlaczego:** Właściciel nie rozwiązuje problemów agenta w trakcie pracy; przegląda wyniki.

### D-007 · Pętle
- **Decyzja:** Każda pętla ma plik `docs/plans/LOOP-N.md`. Aktywna pętla jest wskazana w `STATUS.md`. Przy sprzeczności nowszy plan wygrywa nad starszym, a agent zapisuje to w dzienniku z odwołaniem do obu. Pętla może rozszerzać istniejące kategorie (kontynuując numerację etapów) albo dodawać nowe litery. Zamknięcie pętli podnosi wersję minor.
- **Dlaczego:** Właściciel dodaje kolejne pętle po okresie używania; historia musi czytać się płynnie.

### D-008 · Wersjonowanie
- **Decyzja:** SemVer, jedna wspólna wersja dla Kliszy i Ciemni. Pętla 1 to wersje `0.x.y`: minor rośnie po każdej ukończonej kategorii, patch przy poprawkach. `1.0.0` oznacza koniec pętli 1. `versionCode` Androida = `major × 10000 + minor × 100 + patch`. Wersja protokołu to osobna liczba całkowita w `docs/PROTOCOL.md`.
- **Dlaczego:** Jedno wydanie zawiera parę komponentów, które na pewno ze sobą współpracują. Android odrzuca aktualizację z niższym `versionCode`.

### D-009 · Changelog
- **Decyzja:** `CHANGELOG.md` w formacie Keep a Changelog z sekcjami Dodano / Zmieniono / Naprawiono / Usunięto. Wpisy powstają przy ukończeniu kategorii, opisują wyłącznie zmiany widoczne dla użytkownika, po jednej linii w czasie przeszłym, najwyżej około 15 na wersję. Zakazane: refaktoryzacje, zmiany CI, opisy trudności, znane problemy, plany.
- **Dlaczego:** Changelog ma być czytelną historią produktu, a nie miejscem na skargi. Problemy mają swoje miejsce w `STATUS.md`.

### D-010 · STATUS.md
- **Decyzja:** Najwyżej 60 linii. Plik jest przepisywany, nie dopisywany. Sekcje: wersja i aktywna pętla, bieżący etap, postęp kategorii, ostatnie etapy (najwyżej 8), następne, przekazanie między sesjami (najwyżej 6 linii, czyszczone po ukończeniu etapu), zadania właściciela (najwyżej 5), pomiary (najwyżej 6 linii), znane odstępstwa (najwyżej 8), dług techniczny (najwyżej 5). Najstarsze wpisy wypadają; ich historia jest w git logu i changelogu.
- **Dlaczego:** Ma dawać obraz sytuacji w minutę. Każda sesja agenta zaczyna się bez pamięci, więc przekazanie jest jedynym mostem między sesjami w połowie etapu.

### D-011 · Komentarze w kodzie
- **Decyzja:** Najwyżej 3 linie na blok komentarza, łącznie z KDoc i rustdoc. Komentarz wyjaśnia „dlaczego”, nie „co”. Zakazane: zakomentowany kod oraz kroniki zmian w rodzaju „zmienione w etapie C3, bo…”.
- **Dlaczego:** Historia należy do Gita, a kod ma pozostać czytelny.

### D-012 · Strażnik repozytorium
- **Decyzja:** Narzędzie `tools/repo-guard` w Rust sprawdza: bloki komentarzy w plikach `.kt`, `.kts` i `.rs` (najwyżej 3 linie), długość `STATUS.md` (najwyżej 60 linii), brak plików z sekretami (`*.jks`, `*.keystore`, `keystore.properties` i podobnych). Działa w CI i jako hook przed commitem. Naruszenie oznacza czerwony build.
- **Dlaczego:** Reguły zapisane tylko w dokumentach agent z czasem pomija; czerwonego builda nie pominie.

### D-013 · Git
- **Decyzja:** Git od pierwszego commita. Pierwszy commit zawiera `.gitignore` i dokumenty, zanim powstanie kod. Commity w konwencji Conventional Commits z etapem w zakresie, np. `feat(C3): pinch zoom 4/8/12 columns`. Jedna gałąź `main`, bez pull requestów. Tagi `vX.Y.Z` przy wydaniach.
- **Dlaczego:** Plik dodany do repo przed `.gitignore` zostaje w historii na zawsze.

### D-014 · Języki
- **Decyzja:** Dokumenty po polsku. Identyfikatory w kodzie, komentarze i commity po angielsku. Interfejs po polsku. Odpowiedniki pojęć według `docs/SLOWNIK.md`.
- **Dlaczego:** Dokumenty czyta właściciel; kod i narzędzia najlepiej działają po angielsku.

### D-015 · Backlog
- **Decyzja:** Katalog `docs/backlog/` zawiera notatki właściciela. Agent może go czytać, ale nigdy nie realizuje niczego, co się w nim znajduje.
- **Dlaczego:** Pomysły na przyszłe pętle nie mogą przeniknąć do bieżącej pracy.

### D-016 · Wydania
- **Decyzja:** GitHub Actions na tagu `v*` buduje podpisany APK release i `ciemnia.exe` i dołącza oba do GitHub Release. Keystore pochodzi z Secrets (base64). Aktualizacje Kliszy na telefonie przez Obtainium. `README.md` agent pisze w kategorii W na podstawie gotowej implementacji: instalacja, ustawienia MIUI, ADB na Xiaomi, zapora Windows, SmartScreen, parowanie, migracja z Galerii MIUI. W kategorii A powstaje jego wersja początkowa (opis, status prac, struktura, dokumentacja), a pełna wersja według D-104 w kategorii W. Opis każdego wydania na GitHubie to sekcja `CHANGELOG.md` dla tej wersji. Każda ukończona kategoria pętli 1 kończy się wydaniem `0.x` oznaczonym jako pre-release, żeby właściciel mógł odbierać postępy na telefonie.
- **Dlaczego:** README ma opisywać to, co faktycznie działa, a nie plan.

### D-017 · Kody błędów a identyfikatory etapów
- **Decyzja:** Kody błędów w dokumentach i kodzie zapisuje się z prefiksem `E-` (np. `E-N4`, `E-C2`). W interfejsie wyświetlane są bez prefiksu („N4”). Identyfikatory etapów zawsze bez prefiksu (`C3`). Identyfikatory wymagań w specyfikacjach mają prefiks dokumentu i obszar: `KL-KOSZ-4` (Klisza), `CI-STRAZ-2` (Ciemnia), `PR-TRANSFER-3` (protokół).
- **Dlaczego:** Litery A, C i F występują zarówno jako kategorie, jak i prefiksy błędów, więc „C3” byłoby niejednoznaczne.

---

## 2. Android: platforma

### D-018 · Stos technologiczny
- **Decyzja:** Kotlin, Jetpack Compose, Material 3 z M3 Expressive. Dozwolone są API eksperymentalne i biblioteki w wersjach alpha. Ich użycie agent odnotowuje w dzienniku decyzji.
- **Dlaczego:** M3 Expressive pojawia się najpierw w Compose; aplikacja jest tylko dla właściciela, więc ryzyko zmian API jest akceptowalne.

### D-019 · Urządzenie referencyjne i wersje SDK
- **Decyzja:** POCO X3 Pro (Snapdragon 860), Android 13, MIUI 14, ekran IPS LCD 6,67" 1080×2400, 120 Hz, około 393 dp szerokości. `minSdk 33`, `targetSdk` i `compileSdk 37`.
- **Dlaczego:** To jedyne docelowe urządzenie. Płynność na nim jest kryterium akceptacji.

### D-020 · Biblioteki
- **Decyzja:** Coil 3 (z obsługą klatek wideo), Media3 ExoPlayer, Telephoto (zoom z sub-samplingiem), Room, DataStore, WorkManager, coroutines i Flow. Baseline Profiles i R8 w trybie pełnym. Zamiana biblioteki jest dozwolona z uzasadnieniem w dzienniku.
- **Dlaczego:** Sprawdzone rozwiązania dla wydajnej galerii w Compose.

### D-021 · Ograniczenia Androida 13
- **Decyzja:**
  - Ultra HDR wyświetlany jako zwykły obraz SDR.
  - Transfer w tle przez WorkManager z długim zadaniem w usłudze pierwszoplanowej typu `dataSync`, bo zadania transferu inicjowane przez użytkownika wymagają API 34.
  - Animacje predictive back nie są kryterium akceptacji.
  - `ACCESS_LOCAL_NETWORK` obsługiwane warunkowo, tylko na API 37 i nowszych.
  - AV1 dekodowany programowo; 4K AV1 może się przycinać.
  - Ekran jest LCD, więc czarne tło przeglądarki nie jest uzasadniane oszczędnością energii.
- **Dlaczego:** Funkcje z nowszych wersji Androida nie mogą być wymaganiem na urządzeniu referencyjnym.

### D-022 · MIUI
- **Decyzja:**
  - Każde zadanie w tle ma ścieżkę nadrabiania przy otwarciu aplikacji: kosz, kolejka, indeks.
  - Ekran pierwszego uruchomienia prowadzi do ustawień MIUI: Autostart, bateria „Bez ograniczeń”, powiadomienia wyskakujące.
  - Klisza prosi system o odświeżanie 120 Hz.
  - Domyślna paleta jest własna (bursztyn z ikony). Kolory z tapety to opcja, jeśli system je udostępnia.
  - README opisuje opcje ADB na Xiaomi: „Instaluj przez USB” oraz „Debugowanie USB (ustawienia zabezpieczeń)”. Obie wymagają konta Mi.
- **Dlaczego:** MIUI agresywnie zabija aplikacje w tle i działa inaczej niż czysty Android.

### D-023 · Uprawnienia
- **Decyzja:**
  - `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`: odczyt mediów.
  - `MANAGE_MEDIA`: operacje bez systemowych okienek potwierdzeń.
  - `MANAGE_EXTERNAL_STORAGE`: kosz, Prywatne, `.nomedia`, zmiana nazw folderów.
  - `ACCESS_MEDIA_LOCATION`: współrzędne GPS w EXIF.
  - `QUERY_ALL_PACKAGES`: nazwy i ikony aplikacji źródłowych.
  - `POST_NOTIFICATIONS`: prośba w kontekście, przy pierwszej potrzebie powiadomienia.
  - `CAMERA`: tylko do skanowania kodu QR przy parowaniu, prośba w kontekście.
  - `USE_BIOMETRIC`: album Prywatne.
  - `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`: transfer.
  - `CHANGE_WIFI_MULTICAST_STATE`: jeśli wymaga tego wybrana implementacja wykrywania.
  - `ACCESS_LOCAL_NETWORK`: tylko na API 37 i nowszych.
- **Dlaczego:** Aplikacja poza Sklepem Play może korzystać z uprawnień, które w sklepie wymagałyby uzasadnienia, a eliminują one całą klasę problemów.

### D-024 · Domyślna galeria i edge-to-edge
- **Decyzja:** Klisza obsługuje intencje `ACTION_VIEW` dla `image/*` i `video/*`. Interfejs jest edge-to-edge. Znane ograniczenie: miniatura w aplikacji aparatu MIUI może nadal otwierać Galerię MIUI.
- **Dlaczego:** Pliki otwierane z innych aplikacji mają trafiać do Kliszy.

---

## 3. Indeks i dane

### D-025 · MediaStore jako źródło prawdy
- **Decyzja:** MediaStore jest jedynym źródłem prawdy o plikach. Room przechowuje kopię roboczą i własne metadane (ulubione, ukrycia, okładki, sortowania, stany transferu, otwarcia). Synchronizacja jest przyrostowa: generacje MediaStore plus obserwator zmian, bez pełnych skanów przy starcie. Liczniki i okładki aktualizują się na żywo, także przy otwartych arkuszach.
- **Dlaczego:** Pełne skany i nieaktualny indeks to główne źródło błędów galerii.

### D-026 · Polityka dat
- **Decyzja:**
  - Źródła daty w kolejności:
    1. EXIF `DateTimeOriginal` (z przesunięciem strefy, jeśli jest),
    2. MediaStore `DATE_TAKEN`,
    3. data z nazwy pliku,
    4. data modyfikacji pliku.
  - Dla zrzutów ekranu znacznik UTC z MediaStore ma pierwszeństwo przed lokalnym czasem z nazwy, a milisekundy z nazwy rozstrzygają kolejność w obrębie sekundy.
  - Podejrzane wartości (0, 1980-01-01, data z przyszłości) są odrzucane i używane jest następne źródło. Gdy wszystkie są podejrzane, element trafia do grupy „Bez daty” na końcu osi czasu.
  - Ta sama polityka obowiązuje oś czasu, sortowanie i Statystyki.
- **Dlaczego:** WhatsApp usuwa EXIF, a zrzuty ekranu go nie mają. Czas lokalny bywa niejednoznaczny przy zmianie czasu: 25.10.2026 godzina 2:00–3:00 wystąpi dwa razy.

### D-027 · Wymiary
- **Decyzja:** Sortowanie i rekordy według pola w pikselach (szerokość × wysokość), przy remisie decyduje szerokość. Gdy MediaStore podaje 0×0, indeksator odczytuje sam nagłówek pliku i zapisuje wynik w Room. Wyświetlane wymiary uwzględniają orientację EXIF i rotację wideo.
- **Dlaczego:** Pole w pikselach nie zależy od obrotu, a MediaStore bywa niekompletny.

### D-028 · Rzeczywisty format
- **Decyzja:** Format jest rozpoznawany z zawartości pliku (sygnatury) i to on jest pokazywany w Szczegółach i na znaczkach, a nie rozszerzenie.
- **Dlaczego:** Pliki WebP zapisywane z przeglądarki jako `.jpg` są częste. Dekodery Androida i tak rozpoznają format po zawartości.

### D-029 · Obsługiwane formaty
- **Decyzja:**
  - Obrazy natywnie: JPEG, PNG, WebP (statyczny i animowany), GIF, BMP, HEIC/HEIF, AVIF.
  - Zdjęcia ruchome (format Google i warianty producentów, jeśli są rozpoznawalne): odtwarzanie po przytrzymaniu.
  - Wideo: MP4, MOV, 3GP, MKV, WebM; kodeki według możliwości sprzętu (H.264, H.265, VP9; AV1 programowo).
  - Opcjonalnie, jeśli istnieje lekki dekoder: DNG/RAW (wbudowany podgląd), TIFF, JPEG XL. Decyzję agent zapisuje w dzienniku.
- **Dlaczego:** W galerii zawsze może pojawić się nietypowy format.

### D-030 · Źródło pliku
- **Decyzja:**
  - Zrzuty MIUI parsowane według wzorca `Screenshot_RRRR-MM-DD-GG-MM-SS-mmm_<pakiet>.<rozszerzenie>`. Nazwa pakietu musi mieć co najmniej dwa segmenty, każdy zaczynający się od litery. Gdy wzorzec nie pasuje, podpis to „Zrzut ekranu” bez źródła.
  - Pozostałe pliki: `OWNER_PACKAGE_NAME` z MediaStore.
  - Etykieta i ikona aplikacji pochodzą z menedżera pakietów i są zapisywane w indeksie przy indeksowaniu, więc przetrwają odinstalowanie aplikacji.
  - Tabela awaryjna znanych pakietów, np. `com.zhiliaoapp.musically` → TikTok, `com.facebook.katana` → Facebook, `com.facebook.orca` → Messenger.
  - Pakiety specjalne: `com.miui.home` → „Ekran główny”, `com.android.systemui` → „Panel systemowy”, pakiet Kliszy → „Klisza”.
  - Prawdziwa nazwa z urządzenia `Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg` jest przypadkiem testowym. Każda kolejna nazwa od właściciela również staje się testem.
- **Dlaczego:** Źródło w nagłówku przeglądarki to funkcja znana z Galerii MIUI.

### D-031 · Album ze stałym identyfikatorem
- **Decyzja:** Album w bazie ma stały wewnętrzny `albumId`, a ścieżka folderu jest tylko atrybutem. Wszystkie metadane albumu (okładka, ukrycie, sortowanie, archiwizacja, przypisanie folderu na PC) są powiązane z `albumId`.
- **Dlaczego:** Zmiana nazwy folderu nie może gubić ustawień albumu ani rozszczepiać archiwum na PC.

### D-032 · Klasy folderów
- **Decyzja:** Każdy folder ma klasę, z której wynikają dozwolone operacje:

| Klasa | Przykłady | Zmiana nazwy | Auto-usuwanie, gdy pusty | Usunięcie albumu | Cel „Dodaj do albumu” |
|---|---|---|---|---|---|
| `SYSTEM` | `DCIM/Camera`, `DCIM/Screenshots`, `DCIM/ScreenRecorder`, `Download` | nie | nie | tylko zawartość | tak |
| `APP` | `Android/media/<pakiet>/…`, `Pictures/Instagram`, foldery gier | nie | nie | tylko zawartość, z ostrzeżeniem „Ukryj zamiast usuwać” | domyślnie ukryty |
| `OWN` | utworzone w Kliszy, oznaczone przez właściciela | tak | tak | pełne | tak |
| `UNKNOWN` | pozostałe, np. albumy z Galerii MIUI | po oznaczeniu | po oznaczeniu | pełne, z ostrzeżeniem | tak |

  - Rozpoznawanie: `SYSTEM` to lista znanych ścieżek, w tym specyficznych dla MIUI. `APP` to wszystko pod `Android/media/<pakiet>` oraz foldery, których pliki utworzyła aplikacja inna niż galeria, menedżer plików czy Klisza. `OWN` to znacznik w bazie. `UNKNOWN` to reszta.
  - „Oznacz jako mój folder” przenosi folder z `UNKNOWN` do `OWN`, po krótkim ostrzeżeniu. Oznaczenie da się cofnąć.
- **Dlaczego:** Aparat, WhatsApp czy Instagram odtwarzają swoje foldery pod zaszytymi ścieżkami. Zmiana nazwy albo usunięcie takiego folderu rozszczepia albumy i psuje odwołania w innych aplikacjach.

---

## 4. Wydajność

### D-033 · Miniatury
- **Decyzja:**
  - Dwupoziomowa pamięć podręczna miniatur: dysk i RAM.
  - Rozmiar miniatur dopasowany do gęstości siatki: około 270 px przy 4 kolumnach, 135 px przy 8, 90 px przy 12.
  - Bitmapy sprzętowe.
  - ThumbHash liczony przy indeksowaniu jako zastępnik przed załadowaniem miniatury.
  - Wstępne ładowanie kilku rzędów w kierunku przewijania i anulowanie żądań dla kafelków poza ekranem.
  - Przy bardzo szybkim przewijaniu (suwak, gwałtowne szarpnięcie) ładowanie jest wstrzymane i widać tylko ThumbHash.
  - Otwarcie przeglądarki startuje od miniatury już obecnej w pamięci; pełna rozdzielczość podmienia ją po zdekodowaniu. Sąsiednie elementy są ładowane wstępnie.
  - Start aplikacji rysuje siatkę z indeksu Room, bez czekania na MediaStore.
- **Dlaczego:** Miniatury to najczęstsze źródło widocznego laga w galeriach.

### D-034 · Kryteria wydajności
- **Decyzja:**
  - Przewijanie siatki 10 000 elementów: mniej niż 1% klatek przekracza budżet 8,3 ms (120 Hz).
  - Zimny start: pierwsza klatka siatki w czasie do 400 ms.
  - Otwarcie przeglądarki: animacja przejścia startuje w następnej klatce po tapnięciu.
  - Pomiary przez Macrobenchmark i JankStats, na urządzeniu referencyjnym podłączonym przez USB, wyłącznie na buildzie release. Agent uruchamia je sam.
  - Jeśli któryś cel jest nieosiągalny, agent zapisuje odstępstwo ze zmierzoną wartością.
- **Dlaczego:** „Płynnie” musi być mierzalne. Build debug Compose jest znacznie wolniejszy i nie nadaje się do oceny.

---

## 5. Interfejs

### D-035 · Miniatura najpierw
- **Decyzja:** Wszędzie, gdzie pojawia się element lub album, pierwszą formą prezentacji jest miniatura. Tekst jest podpisem albo widokiem alternatywnym, nigdy domyślnym. Dotyczy: albumów, arkusza „Dodaj do albumu”, Statystyk, Kosza, Sprzątacza, Centrum Ciemni, ostrzeżeń o niewysłanych elementach i sugestii ukrycia.
- **Dlaczego:** To galeria. Operuje się na obrazach, a dopiero potem na spisach.

### D-036 · Nawigacja
- **Decyzja:**
  - **Górny pasek:**
    - zakładki **Zdjęcia** (lewa, startowa) i **Albumy** (prawa), przełączane także przesunięciem palca w bok;
    - pasek chowa się przy przewijaniu w dół i wraca przy przewijaniu w górę;
    - po prawej wskaźnik Ciemni, a za nim menu z pozycjami Sprzątacz, Statystyki, Ustawienia.
  - **Zakładka Albumy** zaczyna się rzędem kolekcji: Ulubione, Filmy, Zrzuty ekranu, Kosz, Prywatne (z kłódką). Pod nim jest siatka okładek albumów w 2–3 kolumnach; widok listy, z miniaturami, jest opcją.
  - Aparat jest na początku siatki albumów, albumy własne przed pozostałymi. Pozostałą kolejność określa `docs/DESIGN.md`.
- **Dlaczego:** Dwa główne tryby właściciela to wszystkie zdjęcia i foldery. Narzędzia używane okazjonalnie nie zajmują głównego ekranu.

### D-037 · Siatka i zoom
- **Decyzja:**
  - Gęstość siatki: 4, 8 albo 12 kolumn, przełączana szczypaniem z animowanym przeskokiem.
  - Kafelek pod palcami zostaje pod palcami podczas zmiany gęstości.
  - Domyślnie 4 kolumny (ustawienie). Jeden poziom obowiązuje wszystkie siatki elementów.
  - Przy 12 kolumnach kafelek ma około 33 dp, poniżej zalecanych 48 dp dla celu dotyku. To jest świadomie akceptowane.
- **Dlaczego:** Bez stałego punktu pod palcami każda zmiana gęstości gubi miejsce, w którym był użytkownik.

### D-038 · Znaczki na kafelkach
- **Decyzja:**
  - **Prawy dolny róg: typ elementu.**
    - Rozmiar zależy od gęstości: przy 4 kolumnach ikona i czas filmu, przy 8 sama ikona, przy 12 minimalny symbol.
    - Domyślnie znaczek mają zdjęcia i filmy (wymóg właściciela).
    - Ustawienie „oszczędne znaczki” usuwa znaczek ze zwykłych zdjęć.
    - Typy specjalne (GIF i animacje, zdjęcia ruchome, HDR, RAW) mają znaczek zawsze.
  - **Pozostałe rogi:** lewy dolny to ulubione (serce), lewy górny „na PC” (tylko przy potwierdzonym odbiorze), prawy górny to pole zaznaczenia w trybie zaznaczania.
  - Pod znaczkami jest delikatny gradient dla czytelności.
- **Dlaczego:** Typ ma być widoczny bez otwierania elementu.

### D-039 · Sortowanie
- **Decyzja:**
  - **Klucze sortowania**, każdy rosnąco i malejąco:
    - Data (według D-026),
    - Nazwa: sortowanie naturalne (`IMG_2` przed `IMG_10`) z polską kolacją (`Ł` po `L`, a nie po `Z`),
    - Rozmiar,
    - Wymiary (według D-027),
    - Długość (tylko filmy; elementy bez długości na końcu).
  - Jest globalne sortowanie domyślne (Data malejąco), a każdy album może mieć własne, zapamiętane.
  - Przy sortowaniu innym niż po dacie siatka nie ma nagłówków dni, a dymek szybkiego przewijania pokazuje klucz sortowania.
- **Dlaczego:** Nagłówek dnia nad siatką posortowaną po rozmiarze nie ma sensu.

### D-040 · Zaznaczanie
- **Decyzja:** Działa wszędzie, gdzie są kafelki elementów.
  - **Wejście i zakres:** przytrzymanie wchodzi w tryb zaznaczania, przeciąganie zaznacza zakres z autoprzewijaniem przy krawędzi, tapnięcie nagłówka dnia zaznacza cały dzień.
  - **Licznik u góry:** „Zaznaczono N · rozmiar · M na PC”.
  - **Pasek akcji:** Wyślij do Ciemni, Usuń, Dodaj do albumu, Ulubione, Udostępnij.
  - **Wyjście:** gest wstecz kończy zaznaczanie.
- **Dlaczego:** Przy wysyłce i porządkowaniu zaznaczanie zakresu to podstawowy gest.

### D-041 · Przeglądarka
- **Decyzja:**
  - **Dwa stany:** z interfejsem (domyślny, ustawienie) i immersyjny. Tapnięcie przełącza stan.
  - **Nagłówek z interfejsem:**
    - linia 1: data i godzina, np. „Sobota, 12 maja 2026 · 14:30”;
    - linia 2: źródło z ikoną aplikacji, np. „Zrzut ekranu · Instagram”, „Zapisane przez WhatsApp”, „Aparat”, „Pobrane · Chrome”.
  - **Dolny pasek:** Wyślij do Ciemni, Ulubione, Usuń, Opcje.
  - **Opcje:** Dodaj do albumu, Ustaw jako okładkę albumu, Ustaw jako tapetę, Szczegóły, Znak wodny, Udostępnij, Otwórz za pomocą, Zmień nazwę. Osobne „Kopiuj / Przenieś” jest zbędne, bo robi to „Dodaj do albumu”.
  - **Tryb immersyjny:** chowa też paski systemowe.
  - **Zachowanie:**
    - tło czarne;
    - przejście współdzielonego elementu od miniatury;
    - przeciągnięcie w dół zamyka przeglądarkę;
    - zoom podwójnym tapnięciem i szczypaniem.
- **Dlaczego:** Przeglądarka ma być pełnym centrum akcji na elemencie, a przy tym dawać tryb samego zdjęcia.

### D-042 · Wideo w przeglądarce
- **Decyzja:**
  - **Pasek klatek** (stan z interfejsem):
    - leży nad dolnym paskiem, ma około 15 klatek generowanych przy pierwszym otwarciu i zapisywanych w pamięci podręcznej;
    - na nim jest znacznik pozycji, a po bokach czasy;
    - przeciąganie znacznika pokazuje w głównym oknie dokładną klatkę bez odtwarzania. Pasek używa klatek kluczowych, a podgląd po puszczeniu palca dociąga klatkę dokładną;
    - lekka haptyka przy każdej pełnej sekundzie;
    - w trybie immersyjnym pasek jest ukryty.
  - **Ikonka dźwięku** w dolnym rogu filmu, widoczna przed odtworzeniem, w trzech stanach: wyciszony, dźwięk włączony, brak ścieżki audio (wyszarzona, nieklikalna).
    - Wybór wyciszenia jest pamiętany globalnie.
    - Przy zerowej głośności multimediów pojawia się podpowiedź.
  - **Odtwarzanie:**
    - zapętlanie filmów do 30 s;
    - zmiana prędkości;
    - pamięć pozycji odtwarzania.
- **Dlaczego:** Klipy właściciela są krótkie (do 5 min), więc pasek klatek pozwala zobaczyć film bez odtwarzania, np. czarne początki.

### D-043 · Szczegóły
- **Decyzja:** Panel Szczegółów pokazuje:
  - rzeczywisty format, rozdzielczość, rozmiar, pełną ścieżkę;
  - daty z każdego źródła osobno, a różnice są widoczne;
  - aparat, obiektyw, ISO, przysłonę, czas naświetlania, ogniskową, GPS;
  - aplikację źródłową;
  - przestrzeń barw i HDR;
  - stan „na PC”.
- **Dlaczego:** Pełna informacja w jednym miejscu, bez zgadywania, skąd plik pochodzi.

### D-044 · Tapeta
- **Decyzja:** „Ustaw jako tapetę” otwiera systemowe okno „Ustaw jako” z kadrowaniem i wyborem ekranu.
- **Dlaczego:** Zero własnego kodu kadrowania, zachowanie zgodne z systemem.

### D-045 · Znak wodny
- **Decyzja:**
  - **Wynik:**
    - zawsze kopia `<nazwa>_wm.<rozszerzenie>` obok oryginału, nigdy nadpisanie;
    - EXIF kopiowany do kopii, ze znacznikiem orientacji ustawionym na „normalna”;
    - format wyjściowy: JPEG dla zdjęć stratnych, PNG dla PNG, pozostałe według decyzji agenta.
  - **Wygląd:**
    - rozmiar napisu jako procent krótszego boku zdjęcia;
    - pozycja z siatki 3×3 plus przeciąganie palcem;
    - przezroczystość;
    - kolor z automatycznym kontrastem (jasny z cieniem albo ciemny);
    - tryb kafelkowy, czyli napis powtarzany ukośnie.
  - **Obsługa:** zapisywane presety, praca na całym zaznaczeniu, podgląd na żywo.
- **Dlaczego:**
  - Bez EXIF kopia trafiłaby na górę osi czasu jako „zrobiona dziś”.
  - Bez zerowania orientacji obróciłaby się dwa razy, bo obraz jest zapisywany już obrócony.
  - Rozmiar względny daje ten sam wygląd na zrzucie 1080p i na zdjęciu 50 MP.

### D-046 · Ikony interfejsu: Lucide
- **Decyzja:**
  - **Źródło:** ikony Lucide kopiowane jako SVG z oficjalnego repozytorium w przypiętej wersji i konwertowane do `ImageVector` skryptem w `tools/`. Bez zależności od społecznościowych portów.
  - **Jedna rodzina ikon w całym interfejsie:** ikony Material są zakazane.
  - **Grubość linii** określa `docs/DESIGN.md`.
  - **Stany wybrane:** wypełnienie kształtu tam, gdzie wygląda dobrze (serce), w pozostałych miejscach kolor i tło.
  - **Licencje:** ISC (Lucide) i MIT (Feather) w ekranie „O aplikacji”.
  - **Wyjątki:**
    - mała ikona powiadomień to monochromatyczna sylwetka znaku Kliszy;
    - znak Ciemni w konwencji Lucide (`assets/icons/ui/ciemnia-glyph.svg`) jest używany we wskaźniku Ciemni i na przycisku „Wyślij do Ciemni”;
    - menu zasobnika Ciemni jest bez ikon.
- **Dlaczego:** Spójny styl, pełna kontrola nad wersją, brak ryzyka porzuconej zależności.

### D-047 · Ikony aplikacji
- **Decyzja:**
  - **Kierunek „Pozytyw / Negatyw”:** wspólna geometria, czyli zaokrąglony kadr przecięty krzywą S (horyzont i nawiązanie do yin-yang) z okrągłym „słońcem”.
    - Klisza: jasne, ciepłe tło (pomarańcz maski negatywu) i ciemny znak.
    - Ciemnia: prawie czarne tło i znak świecący czerwono-bursztynowo (lampa ciemniowa).
  - **Wzorcowe SVG** w `assets/icons/`. Agent generuje z nich:
    - adaptacyjną ikonę Androida (108 dp, strefa bezpieczna 66 dp, warstwy przód, tło i monochromatyczna);
    - `.ico` z rozmiarami 16, 20, 24, 32, 48, 64 i 256;
    - ikony zasobnika 16 px (skalowane DPI) w wariantach jasny/ciemny pasek × bezczynna, odbiera, wstrzymana, niesparowana, błąd.
- **Dlaczego:** Para ikon ma być rozpoznawalnie podobna i jednocześnie odwrócona jak pozytyw i negatyw tego samego obrazu.

### D-048 · Ustawienia Kliszy
- **Decyzja:** Ustawienia obejmują:
  - **Wygląd:**
    - motyw (D-108),
    - domyślna gęstość siatki,
    - stan startowy przeglądarki,
    - domyślne sortowanie,
    - oszczędne znaczki,
    - kolory z tapety.
  - **Widoczność:**
    - Pokaż ukryte,
    - ukryte w Statystykach,
    - filtr małych obrazków,
    - ekran „Ukryte foldery”.
  - **Operacje na plikach:**
    - retencja kosza,
    - domyślna akcja „Dodaj do albumu”,
    - poziom ostrzeżeń przed usunięciem.
  - **Sprzątacz:** progi kategorii.
  - **Ciemnia:**
    - tryb kolejki,
    - ręczny adres Ciemni.
  - **Powiadomienia:** kanały.
  - **O aplikacji:** licencje.
- **Dlaczego:** Zebranie w jednym miejscu wszystkiego, co w decyzjach oznaczono jako ustawienie.

---

## 6. Albumy i organizacja

### D-049 · Arkusz „Dodaj do albumu”
- **Decyzja:**
  - **Nagłówek:** miniatury zaznaczenia w lekko rozsuniętym stosie z plakietką liczby, pod tytułem „N elementów · rozmiar”.
  - **Pasek przewijany w bok:** „Nowy album”, a za nim ostatnio używane cele (5–8, według ostatniego użycia jako cel).
  - **Sekcje siatki okładek:**
    - **Kolekcje:** Ulubione działają jako znacznik, od razu, z paskiem „Cofnij” i bez pytania o przeniesienie. Aparat jest dostępny jako cel. Kolekcje wirtualne nie są celem.
    - **Moje albumy:** foldery klasy `OWN`.
    - **Pozostałe foldery:** klasa `UNKNOWN`. Klasa `APP` jest ukryta za przyciskiem „Pokaż wszystkie foldery”.
  - **Pozostałe zasady:**
    - bieżący album jest wyszarzony z dopiskiem „bieżący”;
    - ukryte albumy nie są celem, chyba że włączono „Pokaż ukryte”;
    - wyszukiwarka pojawia się dopiero przy ponad 20 albumach;
    - nazwy albumów mają najwyżej 2 linie z wielokropkiem, pełną nazwę widać po przytrzymaniu.
- **Dlaczego:** Struktura sprawdzona w Galerii MIUI, uzupełniona o zabezpieczenia, których tam brakuje.

### D-050 · Przenieś lub kopiuj
- **Decyzja:**
  - **Okienko po wyborze celu:** „Dodać N elementów do „X”?” z przyciskami Przenieś · Kopiuj · Anuluj.
    - Pokazuje, ile elementów już jest w celu i zostanie pominiętych.
    - Przy kopiowaniu podaje dodatkowo zajmowane miejsce i blokuje opcję, gdy miejsca brakuje.
  - **Po operacji:** pasek z akcjami „Cofnij” i „Przejdź do albumu”. Cofnięcie przeniesienia przenosi z powrotem, cofnięcie kopiowania usuwa kopie.
  - **Ustawienie domyślnej akcji:** pytaj (domyślnie) / zawsze przenoś / zawsze kopiuj.
- **Dlaczego:** Brak cofania boli dokładnie raz, za to dotkliwie.

### D-051 · Nowy album
- **Decyzja:** „Nowy album” prosi o nazwę, a potem używa bieżącego zaznaczenia albo otwiera wybór elementów. Nowe foldery powstają w `Pictures/<nazwa>` i dostają klasę `OWN`. Album bez zawartości istnieje tylko jako tymczasowy wpis w bazie, dopóki coś do niego nie trafi.
- **Dlaczego:** W modelu MediaStore pusty folder jest dla galerii niewidoczny.

### D-052 · Konflikty nazw plików
- **Decyzja:** Plik o identycznym skrócie jest pomijany. Plik o tej samej nazwie i innej zawartości dostaje sufiks ` (2)`, ` (3)` itd. Dotyczy przenoszenia, kopiowania i przywracania z kosza.
- **Dlaczego:** Żadna operacja nie nadpisuje istniejącego pliku.

### D-053 · Automatyczne usuwanie pustych folderów
- **Decyzja:**
  - **Zakres:** tylko foldery klasy `OWN`.
  - **„Pusty”** oznacza brak plików albo sam `.nomedia`. Folder zawierający jakikolwiek inny plik zostaje.
  - **Wyzwalacze:** przeniesienie ostatniego elementu do kosza, przeniesienie go do innego albumu, trwałe usunięcie.
  - **Przywrócenie z kosza** odtwarza folder, a ustawienia albumu wracają z bazy, która przechowuje je jeszcze przez pewien czas po zniknięciu folderu.
- **Dlaczego:** Klisza nie decyduje o losie plików, których nie wyświetla, ani folderów, których nie utworzyła.

### D-054 · Zmiana nazwy
- **Decyzja:**
  - **Foldery:** tylko klasa `OWN`, w tym oznaczone przez właściciela.
    - Operacja: zmiana nazwy katalogu w systemie plików, aktualizacja wpisów MediaStore, aktualizacja ścieżki w bazie.
    - Walidacja: konflikt z istniejącym folderem (komunikat, bez scalania), znaki zabronione w Windows i nazwy zarezerwowane (`CON`, `NUL`, `COM1` itd.), ostrzeżenie przy kropce na początku nazwy.
  - **Pliki:** zmiana nazwy dozwolona, z tą samą walidacją i zachowaniem rozszerzenia. Dla plików w folderach klasy `APP` z ostrzeżeniem.
- **Dlaczego:** Nazwa albumu może stać się nazwą folderu na PC (D-076). Folder z kropką na początku wiele narzędzi uznaje za ukryty.

### D-055 · Usuwanie albumu
- **Decyzja:**
  - **Ostrzeżenie** podaje konkrety: liczbę elementów, rozmiar, retencję kosza, liczbę elementów niewysłanych do Ciemni.
  - **Albumy `SYSTEM` i `APP`:** tylko przeniesienie zawartości do kosza, folder zostaje.
  - **Pliki, których Klisza nie wyświetla,** zostają w folderze, a folder nie jest usuwany.
  - **Duże albumy:** pasek postępu z możliwością przerwania. Operacja przerwana przez system dokańcza się przy następnym uruchomieniu.
- **Dlaczego:** Usunięcie folderu aparatu albo komunikatora psuje inne aplikacje.

### D-056 · Okładka albumu
- **Decyzja:** Okładką może być dowolny element albumu, ustawiany z menu albumu albo z przeglądarki („Ustaw jako okładkę albumu”). Jest zapisana po identyfikatorze elementu. Gdy element zniknie, okładką zostaje najnowszy element albumu.
- **Dlaczego:** Brak szarych prostokątów zamiast okładek.

### D-057 · Ukrywanie
- **Decyzja:**
  - **Dwa zakresy:**
    - **ukryty w Kliszy (wpis w bazie):** zalecany, przetrwa aktualizacje innych aplikacji;
    - **ukryty w systemie (`.nomedia`):** po dodaniu Klisza wymusza ponowne skanowanie folderu.
  - **Dwie reguły:** według folderu i według aplikacji (pakiet właściciela plików). Reguła według aplikacji ukrywa także nowe podfoldery tej aplikacji.
  - **Gdzie ukryte nie występują:** Zdjęcia, Albumy, Statystyki (przełącznik), Sprzątacz, cele „Dodaj do albumu”, wysyłki do Ciemni.
  - **Zarządzanie:** ekran „Ukryte foldery” (siatka okładek, sposób ukrycia, przywracanie) oraz przełącznik „Pokaż ukryte” w ustawieniach.
- **Dlaczego:** Aktualizacja aplikacji potrafi usunąć `.nomedia` razem z folderem. Bez ekranu ukryć albumy znikają „bez śladu”.

### D-058 · Wykrywanie folderów z pamięcią podręczną aplikacji
- **Decyzja:**
  - **Sygnały:**
    - położenie poza DCIM, Pictures, Movies i Download (szczególnie `Android/media/<pakiet>` albo katalog główny pamięci);
    - właściciel plików zadeklarowany jako gra (kategoria aplikacji);
    - przewaga plików PNG lub WebP bez EXIF;
    - wymiary będące potęgami dwójki;
    - nazwy plików jak skróty szesnastkowe albo kolejne numery;
    - dużo małych plików o zbliżonym rozmiarze.
  - **Sugestia:** karta w zakładce Albumy, z miniaturami, i akcjami „Ukryj wszystkie”, „Przejrzyj”, „Nie pokazuj ponownie”. Nowe podejrzane foldery wywołują baner w aplikacji, bez powiadomienia systemowego.
  - Nic nie jest ukrywane automatycznie.
  - **Testy:** sztuczny folder (PNG 512×512 i 1024×1024, nazwy szesnastkowe, bez EXIF) musi zostać wykryty, a prawdziwy folder aparatu nie.
- **Dlaczego:** Gry, prawdopodobnie m.in. Ubisoftu, zostawiały w galerii grafiki sklepu. Konkretny tytuł nie jest znany, więc heurystyka musi być ogólna.

### D-059 · Filtr małych obrazków
- **Decyzja:** Opcjonalne ustawienie, domyślnie wyłączone: „Nie pokazuj obrazków mniejszych niż N pikseli”. Odfiltrowane elementy pozostają widoczne w Sprzątaczu, w kategorii „Malutkie obrazki”.
- **Dlaczego:** Ikonki i naklejki bywają rozsiane po wielu folderach.

### D-060 · Kolekcja „Zrzuty ekranu”
- **Decyzja:** Kolekcja wirtualna łącząca `DCIM/Screenshots`, `DCIM/ScreenRecorder` i `Pictures/Screenshots`, jeśli istnieje. U góry siatki są filtry według aplikacji źródłowej, z ikonami.
- **Dlaczego:** Zrzuty i nagrania ekranu to w praktyce jedna kategoria. Tak samo działa Galeria MIUI.

### D-061 · Album Prywatne
- **Decyzja:**
  - **Pliki:** `/.Klisza/Prywatne/`, z `.nomedia` w każdym katalogu. Bez szyfrowania.
  - **Blokada:**
    - odcisk palca, z kodem PIN telefonu jako zapasem;
    - album zamyka się po wyjściu z niego, po wygaszeniu ekranu i po przejściu aplikacji w tło na dłużej niż kilkanaście sekund;
    - miniatura w podglądzie ostatnich aplikacji jest wyłączona (API 33), bez blokowania zrzutów ekranu.
  - **Izolacja od reszty aplikacji:**
    - w Albumach jest tylko kafelek z kłódką, bez okładki i licznika;
    - wyłączone ze Zdjęć, Statystyk, Sprzątacza i automatycznych wysyłek;
    - miniatury trzymane tylko w RAM i czyszczone przy zamknięciu albumu;
    - powiadomienia bez miniatur;
    - dodawanie do albumu nie wymaga odblokowania, wyjmowanie wymaga.
  - **Wysyłka do Ciemni:** ostrzeżenie z przyciskami „Pomiń prywatne” (domyślny, wyróżniony) i „Wyślij mimo to”. W kolejce i historii zamiast miniatury jest kłódka.
  - **Migracja:** README zaleca wyjęcie zawartości Prywatnego albumu MIUI przed przesiadką.
- **Dlaczego:**
  - Klucz szyfrujący powiązany z biometrią może zostać unieważniony przez dodanie nowego odcisku palca, a to oznacza nieodwracalną utratę plików.
  - Ochrona przed przypadkowym podejrzeniem jest celem i wystarcza.
  - Czytnik w przycisku zasilania bywa zawodny, stąd PIN jako zapas.

---

## 7. Kosz

### D-062 · Własny kosz
- **Decyzja:** Kosz to folder `/.Klisza/Kosz/` z `.nomedia`. Pliki dostają w nim unikalne nazwy. Oryginalna ścieżka, nazwa, data usunięcia i rozmiar są zapisane w Room oraz w `trash-manifest.json` obok plików. Przeniesienie do kosza zachowuje datę modyfikacji pliku.
- **Dlaczego:**
  - Systemowy kosz MediaStore sam wyznacza wygasanie (około 30 dni) i nie pozwala na własną retencję.
  - Folder `Android/data` znika przy odinstalowaniu Kliszy.
  - Manifest pozwala odtworzyć kosz po reinstalacji.

### D-063 · Retencja
- **Decyzja:** Do wyboru 1, 3, 7, 14, 30 (domyślnie), 60 albo 90 dni, własna liczba dni albo „Nigdy (tylko ręcznie)”. Po zmianie retencji termin każdego elementu liczy się od jego daty usunięcia. Gdy zmiana spowodowałaby natychmiastowe usunięcia, Klisza najpierw pokazuje ostrzeżenie z ich liczbą.
- **Dlaczego:** W Galerii MIUI 30 dni jest na sztywno, a właściciel chce ustawiać to sam.

### D-064 · Powiadomienie przed trwałym usunięciem
- **Decyzja:**
  - **Kiedy:** dobę przed trwałym usunięciem. Przy retencji 1 dzień w połowie tego okresu.
  - **Treść:** jedno zbiorcze powiadomienie: „Jutro zostaną trwale usunięte N elementów (rozmiar)”, z akcjami „Otwórz kosz” i „Przywróć wszystkie”. Elementy wstrzymane z powodu wysyłki są wymienione osobno (D-098).
  - **Mechanizm:** zadanie WorkManagera raz na dobę, nadrabianie przy otwarciu Kliszy i baner w aplikacji. Dokładność rzędu godzin jest akceptowalna.
- **Dlaczego:** MIUI potrafi nie uruchomić zadania w tle, więc powiadomienie nie może być jedyną drogą.

### D-065 · Widok kosza i przywracanie
- **Decyzja:**
  - **Widok:** siatka z plakietką „zostało N dni” i stanem Ciemni na kafelkach (dotarło / w kolejce / błąd). Domyślne sortowanie według najbliższego usunięcia.
  - **Akcje:** Przywróć, Usuń na zawsze, Opróżnij kosz.
  - **Przywracanie:** element wraca na oryginalną ścieżkę, a brakujący folder jest odtwarzany. Konflikty nazw według D-052. Data modyfikacji zostaje zachowana.
- **Dlaczego:** Przy przeglądaniu kosza od razu widać, co jest bezpieczne na komputerze.

---

## 8. Statystyki

### D-066 · Zawartość Statystyk
- **Decyzja:**
  - **Liczby:** wszystkie elementy, zdjęcia, filmy; zajmowane miejsce i średni rozmiar.
  - **Rekordy, osobno dla zdjęć i filmów:** najstarszy i najnowszy (bez podejrzanych dat), największy i najmniejszy, maksymalne i minimalne wymiary. Dla filmów dodatkowo najdłuższy, najkrótszy i łączny czas nagrań.
  - **Podziały:** rzeczywiste formaty, rozdzielczości i klatkaż wideo, modele aparatów (EXIF), zrzuty ekranu według aplikacji, top foldery według liczby i rozmiaru.
  - **Czas:** histogram według roku i miesiąca, najbardziej fotograficzny dzień, rozkład według dnia tygodnia i godziny.
  - **Pozostałe:**
    - liczba podejrzanych dat;
    - kosz (liczba, rozmiar, najbliższe usunięcie);
    - sekcja „Kopia zapasowa”: albumy archiwizowane, procent zawartości na PC, liczba czekających na wysyłkę, data ostatniej archiwizacji.
  - **Prezentacja:**
    - każda pozycja wskazująca element pokazuje jego miniaturę z akcjami „Otwórz” i „Pokaż w siatce”;
    - ukryte są wyłączone domyślnie (przełącznik), Prywatne zawsze;
    - liczby pochodzą z indeksu, a pozycje z EXIF uzupełniają się w tle z widocznym postępem.
- **Dlaczego:** Lista właściciela uzupełniona o pozycje, które indeks i tak zna.

---

## 9. Sprzątacz

### D-067 · Duplikaty
- **Decyzja:** Pliki są grupowane według rozmiaru, a skrót SHA-256 liczony jest tylko dla plików o identycznym rozmiarze. Duplikat to identyczny skrót.
- **Dlaczego:** Heurystyka MIUI „nazwa + rozmiar” nie wykrywa kopii o innej nazwie i daje fałszywe alarmy przy dwóch `IMG_0001.JPG` z różnych aparatów. Plik o unikalnym rozmiarze nie może mieć duplikatu, więc liczenie skrótów jest tanie.

### D-068 · Podobne
- **Decyzja:** Grupy według hashu percepcyjnego: serie zdjęć, kopie przekompresowane przez komunikatory, zrzuty tej samej treści. W każdej grupie jest proponowany egzemplarz do zachowania, wybierany według kolejnych kryteriów: najwyższa rozdzielczość, obecność EXIF, folder aparatu, najstarszy. Zawsze wymagane jest ręczne potwierdzenie.
- **Dlaczego:** Podobieństwo to ocena, a nie pewność.

### D-069 · Duże i nieotwierane
- **Decyzja:** Klisza zlicza otwarcia elementów od instalacji. Kategoria obejmuje elementy powyżej progu (domyślnie 50 MB) nieotwarte od X dni (domyślnie 60). Staje się aktywna dopiero, gdy Klisza działa co najmniej X dni; wcześniej pokazuje „zbieram dane, gotowe za N dni”.
- **Dlaczego:** Android nie zapisuje, kiedy plik był oglądany. Bez okresu zbierania na starcie wszystko wyglądałoby na nieotwierane.

### D-070 · Kategorie dodatkowe
- **Decyzja:**
  - stare zrzuty ekranu (domyślnie starsze niż 90 dni, z podziałem według aplikacji);
  - bardzo ciemne zdjęcia (zdjęcia z kieszeni);
  - rozmazane zdjęcia (wariancja laplasjanu);
  - malutkie obrazki (domyślnie poniżej 200×200 px);
  - największe filmy.
- **Dlaczego:** Tanie do policzenia przy indeksowaniu i często trafne.

### D-071 · Interfejs Sprzątacza
- **Decyzja:**
  - **Ekran główny:** karty kategorii z miniaturami i możliwym zyskiem miejsca, a na górze suma.
  - **Wewnątrz kategorii:**
    - siatki z grupami obok siebie i oznaczonym egzemplarzem do zachowania;
    - przycisk „Zaznacz sugerowane”;
    - usunięcie zawsze trafia do kosza, przez D-095;
    - „Ignoruj” jest trwałe.
  - **Zakres:** Sprzątacz może działać w obrębie jednego albumu (D-102).
  - **Obliczenia:** w tle, przyrostowo, przy indeksowaniu.
- **Dlaczego:** Sprzątacz bywa omylny, a kosz jest siatką bezpieczeństwa.

---

## 10. Ciemnia

### D-072 · Technologia i zasoby
- **Decyzja:**
  - **Architektura:** Rust, natywne Win32 z pętlą komunikatów na głównym wątku, bez WebView i Tauri. Sieć w osobnym wątku (blokujące I/O albo Tokio `current_thread`; wygrywa wariant z mniejszą liczbą zależności). TLS przez rustls.
  - **Zasoby w spoczynku:**
    - do 15 MB zestawu roboczego;
    - 0% CPU;
    - żadnych timerów ani odpytywania.
  - **Plik wykonywalny:** kilka MB, twarda granica 10 MB.
  - **Profil release:**
    - `opt-level` `"z"` lub `"s"`,
    - `lto = true`,
    - `codegen-units = 1`,
    - `strip = true`,
    - `panic = "abort"`.
  - **Jedna instancja:** pilnowana nazwanym muteksem.
- **Dlaczego:** Ciemnia działa w tle stale. WebView2 zużywa kilkadziesiąt do ponad stu MB RAM.

### D-073 · Zasobnik
- **Decyzja:**
  - **Ikona:** warianty z D-047, przełączane przy zmianie motywu przez komunikat `WM_SETTINGCHANGE`, bez odpytywania.
  - **Podpowiedź** pokazuje postęp, np. „Odbieranie 6/14”.
  - **Menu (tekstowe):**
    - linia stanu,
    - Odbieranie włączone,
    - Otwórz folder odebranych,
    - Folder zapisu…,
    - Układ podfolderów ►,
    - Powiadomienia ►,
    - Więcej ► (limit rozmiaru pliku, duplikaty z innych folderów, dziennik zdarzeń, O Ciemni),
    - Uruchamiaj razem z Windowsem,
    - Sparuj nowe urządzenie…,
    - Zapomnij urządzenie,
    - Zakończ.
- **Dlaczego:** Całe sterowanie Ciemnią mieści się w jednym menu.

### D-074 · Ustawienia Ciemni na PC
- **Decyzja:** Wszystko, co dotyczy dysku i procesu na PC, ustawia się w zasobniku. Klisza tylko wyświetla stan Ciemni i jej folder zapisu.
- **Dlaczego:** Przeglądanie folderów komputera z telefonu byłoby niewygodne. W trakcie planowania porzucono wstępny pomysł sterowania ustawieniami Ciemni z Kliszy.

### D-075 · Folder zapisu
- **Decyzja:** Wybór folderu przez natywne okno Windows. Ciemnia sprawdza prawo zapisu i wolne miejsce. Zmiana obowiązuje od następnego transferu. Dysk sieciowy jest dozwolony, z ostrzeżeniem.
- **Dlaczego:** Dysk sieciowy potrafi się rozłączyć w trakcie zapisu.

### D-076 · Układ podfolderów
- **Decyzja:**
  - **Warianty:** Brak, Rok\Miesiąc, Rok\Miesiąc\Dzień, Według albumu (domyślny). Rok i miesiąc pochodzą z daty wykonania przekazanej przez Kliszę.
  - **„Według albumu”:**
    - podfolder jest przypisywany do `albumId` przy pierwszej wysyłce i to przypisanie jest trwałe;
    - zmiana nazwy albumu w Kliszy wywołuje pytanie „Zmienić nazwę folderu także na komputerze?”. „Tak”: Ciemnia zmienia nazwę utworzonego przez siebie folderu, jeśli nie powoduje to konfliktu. „Nie”: stara nazwa zostaje, a pliki nadal trafiają do tego folderu;
    - ten sam plik w dwóch albumach archiwizowanych jest kopiowany. Twarde dowiązanie NTFS jest opcją w obrębie jednego wolumenu.
  - **Nazwy folderów** są oczyszczane według D-080.
- **Dlaczego:** Archiwum na PC ma być lustrem albumów archiwizowanych. Zmiana nazwy na telefonie nie może go rozszczepić.

### D-077 · Odbieranie włączone / wyłączone
- **Decyzja:** Wyłączenie zamyka port i wycofuje ogłoszenia mDNS, a proces zostaje w zasobniku. Stan przetrwa restart. Klisza widzi wtedy Ciemnię jako niedostępną i trzyma kolejkę.
- **Dlaczego:** Wyłączona Ciemnia nie ma żadnej powierzchni sieciowej.

### D-078 · Instalacja, autostart i dane
- **Decyzja:** Bez instalatora. Przenośny `ciemnia.exe` przy pierwszym uruchomieniu kopiuje się do `%LOCALAPPDATA%\Ciemnia\` i rejestruje autostart w `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`, bez uprawnień administratora. Konfiguracja, sparowane urządzenie, certyfikat, dziennik odbiorów i logi są w `%APPDATA%\Ciemnia\`.
- **Dlaczego:** Najprostsza instalacja, która nie wymaga podnoszenia uprawnień.

### D-079 · Powiadomienia Ciemni
- **Decyzja:**
  - **Rodzaje:**
    - start: „Odbieram N plików z Kliszy…”;
    - koniec: „Odebrano N plików (rozmiar)”. Kliknięcie otwiera folder;
    - odrzucone pliki: zbiorczo, w drugiej linii powiadomienia końcowego.
  - **Tryby:** Wszystkie / Tylko zakończenie / Wyłączone.
  - **Zawsze widoczne:** sparowanie i błędy krytyczne, przez które Ciemnia nie może odbierać, także w trybie „Wyłączone”.
  - **Mechanizm:** klasyczne powiadomienia ikony zasobnika, które Windows wyświetla jako toasty, bez rejestracji AUMID. Tryb „Nie przeszkadzać” jest respektowany.
- **Dlaczego:** Bez spamu przy dziesiątkach plików i bez dodatkowej infrastruktury WinRT.

### D-080 · Strażnik plików
- **Decyzja:**
  - **Typy:** przyjmowane są wyłącznie typy z listy dozwolonych, czyli obrazy i wideo według D-029. Sygnatura zawartości musi zgadzać się z deklarowanym typem.
  - **Oczyszczanie nazw:**
    - tylko sama nazwa, bez ścieżki;
    - zakaz znaków `<>:"/\|?*`;
    - zakaz kropek i spacji na końcu;
    - zakaz nazw zarezerwowanych (`CON`, `PRN`, `AUX`, `NUL`, `COM1`–`COM9`, `LPT1`–`LPT9`, także z rozszerzeniem);
    - usuwanie znaków sterujących kierunkiem tekstu, m.in. U+202E;
    - podwójne rozszerzenia są logowane.
  - **Limity:** maksymalny rozmiar pliku (ustawialny). Wolne miejsce jest sprawdzane przed przyjęciem transferu.
  - **Odebrane pliki:** Ciemnia nigdy ich nie otwiera ani nie uruchamia.
  - **Odrzucenie** wraca do Kliszy jako `E-F3` lub `E-F4`.
- **Dlaczego:** Odbiorca nie ufa nadawcy. Plik wykonywalny nie może trafić na dysk nawet przy błędzie Kliszy.

### D-081 · Zapis i dzienniki
- **Decyzja:**
  - **Zapis:** do pliku `.part`, potem weryfikacja SHA-256, wymuszony zapis na nośnik i atomowa zmiana nazwy. Oryginalna data modyfikacji zostaje zachowana. Konflikty nazw według D-052.
  - **Dziennik odbiorów:** skrót, ścieżka i data każdego pliku. Służy do deduplikacji i sprawdzania obecności.
  - **Dziennik zdarzeń:** plik z rotacją i limitem rozmiaru.
- **Dlaczego:** Nigdy nie zostaje ucięty plik udający kompletny. Dziennik pomaga w diagnozie przy kolejnej pętli.

---

## 11. Sieć, protokół i transfer

### D-082 · Sieć lokalna i wykrywanie
- **Decyzja:** Transfer wyłącznie w sieci lokalnej (wspólny router), bez chmury i pośredników. Wykrywanie w kolejności: mDNS, ostatni znany adres, ręczny adres w ustawieniach. Klisza wykrywa aktywny VPN (`E-N2`). README opisuje rezerwację DHCP, izolację klientów i sieci gościnne oraz oznaczenie sieci w Windows jako prywatnej.
- **Dlaczego:** Część routerów przycina multicast, a VPN potrafi przechwytywać ruch lokalny.

### D-083 · Bezpieczeństwo i parowanie
- **Decyzja:**
  - **Szyfrowanie:** TLS z certyfikatem generowanym przez Ciemnię przy pierwszym uruchomieniu.
  - **Parowanie:** kod QR zawierający adres, port, jednorazowy token i odcisk certyfikatu. Kod jest skanowany w Kliszy; preferowana jest biblioteka bez zależności od usług Google. Klisza przypina certyfikat.
  - **Liczba sparowań:** Ciemnia pamięta jedno urządzenie, a Klisza jedną Ciemnię. Nowe parowanie zastępuje poprzednie po potwierdzeniu.
- **Dlaczego:** Nikt w tej samej sieci nie może podszyć się pod komputer właściciela.

### D-084 · Kierunek transferu
- **Decyzja:** Tylko telefon → PC.
- **Dlaczego:** Taki jest cel właściciela. Drugi kierunek podwaja powierzchnię błędów.

### D-085 · „W domu”
- **Decyzja:** Klisza uznaje, że może wysyłać, gdy widzi sparowaną Ciemnię. Nie odczytuje nazwy sieci Wi-Fi.
- **Dlaczego:** Odczyt nazwy sieci wymaga uprawnień do lokalizacji, a obecność Ciemni jest i tak dokładniejszym warunkiem.

### D-086 · Kontrakt i narzędzia testowe
- **Decyzja:** `docs/PROTOCOL.md` jest jedynym źródłem prawdy o komunikacji. Wersja protokołu jest wymieniana przy połączeniu, a niezgodność oznacza odmowę (`E-S3`). Żadna strona nie zmienia protokołu jednostronnie. Narzędzia testowe: `tools/mock-phone` (CLI w Rust udające Kliszę) i mock Ciemni do testów Kliszy. Agent testuje oba komponenty bez telefonu właściciela.
- **Dlaczego:** Dwa komponenty w dwóch językach muszą mówić dokładnie tym samym protokołem.

### D-087 · Transfer i potwierdzenie odbioru
- **Decyzja:**
  - **Przesyłanie:**
    - plik idzie w kawałkach, a przerwany transfer wznawia się od przesunięcia zapisanego w `.part`;
    - SHA-256 jest liczony strumieniowo po obu stronach;
    - Klisza przekazuje `albumId`, nazwę albumu i datę wykonania.
  - **Potwierdzenie odbioru** powstaje dopiero wtedy, gdy plik jest pod ostateczną nazwą, zapisany na nośnik i ma zgodny skrót. Ciemnia odsyła ścieżkę zapisu.
  - **Pozostałe zasady:**
    - deduplikacja po skrócie („już jest na komputerze”);
    - sprawdzanie obecności na żądanie z historii;
    - równoległość wewnętrzna według decyzji agenta, z kryterium „przepustowość bez zacinania UI”.
- **Dlaczego:** „Wysłano” nie oznacza „odebrano”.

### D-088 · Paczki i kolejka
- **Decyzja:**
  - **Paczka:** każde „Wyślij do Ciemni” tworzy paczkę: z przeglądarki jeden element, z zaznaczenia N.
  - **Kolejka:**
    - trwała, w Room;
    - tryby: „Wysyłaj od razu” (domyślny) i „Zbieraj i wyślij ręcznie”;
    - odwołuje się do elementów przez stałe identyfikatory, więc przeniesienie albo zmiana nazwy jej nie psują;
    - elementy w koszu nadal mogą zostać wysłane (D-097).
  - **Akcje paczki:** wstrzymaj, wznów, anuluj, ponów nieudane.
  - **Akcje elementu:** wyślij teraz, pomiń, usuń z kolejki.
- **Dlaczego:** Właściciel wysyła czasem pojedyncze pliki, a czasem całe foldery.

### D-089 · Praca w tle
- **Decyzja:** WorkManager z długim zadaniem w usłudze pierwszoplanowej, z powiadomieniem o postępie. Gdy kolejka jest pusta, nic nie jest zaplanowane. Gdy coś w niej jest, próby wysyłki następują przy połączeniu z siecią bez limitu danych i okresowo. Przy otwarciu Kliszy zaległości są nadrabiane (D-022).
- **Dlaczego:** Pusta kolejka oznacza zero zużycia baterii.

### D-090 · Centrum Ciemni
- **Decyzja:**
  - **Wskaźnik w górnym pasku:** zielona kropka oznacza połączenie, pierścień postępu wysyłkę, szary kolor niedostępność, czerwony błąd wymagający uwagi. Tapnięcie otwiera pełny ekran.
  - **Sekcje ekranu:**
    - Stan: nazwa komputera, sieć, opóźnienie, wolne miejsce, wersja Ciemni, folder zapisu, przycisk „Testuj połączenie”;
    - W toku: postęp, prędkość, pozostały czas;
    - Kolejka z przełącznikiem trybu;
    - Błędy;
    - Historia.
  - **Dziennik zdarzeń** z przyciskiem „Kopiuj dziennik”.
  - **Miniatury** wszędzie, a dla elementów z Prywatnych kłódka.
- **Dlaczego:** Stan połączenia ma być widoczny z każdego miejsca aplikacji, a centrum ma od razu wskazywać przyczynę problemu.

### D-091 · Diagnostyka
- **Decyzja:** „Testuj połączenie” sprawdza po kolei:
  1. Wi-Fi,
  2. VPN,
  3. wykrywanie mDNS,
  4. ostatni znany adres,
  5. certyfikat,
  6. wersję protokołu,
  7. stan Ciemni: odbieranie, folder, miejsce,
  8. opcjonalnie przepustowość: 10 MB danych testowych, które Ciemnia odrzuca.

  Każdy krok kończy się wynikiem ✓ albo ✗ z podpowiedzią.
- **Dlaczego:** Pierwszy czerwony krok wskazuje rzeczywistą przyczynę; kolejne zwykle tylko z niego wynikają.

### D-092 · Katalog błędów
- **Decyzja:**
  - **Prefiksy:** `N` sieć, `S` bezpieczeństwo i parowanie, `C` Ciemnia, `F` plik, `A` telefon.
  - **Wstępna lista:**
    - N1 brak Wi-Fi, N2 VPN przechwytuje ruch lokalny, N3 nie znaleziono Ciemni, N4 komputer nieosiągalny, N5 połączenie zerwane w trakcie;
    - S1 certyfikat się nie zgadza, S2 urządzenie niesparowane, S3 niezgodna wersja protokołu;
    - C1 odbieranie wstrzymane, C2 brak miejsca na dysku, C3 folder zapisu niedostępny, C4 brak uprawnień do zapisu;
    - F1 plik zmienił się lub zniknął przed wysłaniem, F2 niezgodny skrót, F3 typ odrzucony przez strażnika, F4 plik przekracza limit;
    - A1 system wstrzymał zadanie, A2 brak dostępu do pliku.
  - **Ostateczny katalog** z podziałem na błędy przejściowe i trwałe jest w `docs/PROTOCOL.md`.
  - **Opis każdego błędu:** kod, tytuł, najczęstsza przyczyna, rada, przycisk „Ponów”.
  - **Obsługa:** błędy przejściowe są ponawiane automatycznie z rosnącymi odstępami, trwałe czekają na właściciela. Te same kody występują w Kliszy, w powiadomieniach i w dzienniku Ciemni.
- **Dlaczego:** Z samej litery widać, gdzie szukać przyczyny.

### D-093 · Powiadomienia Kliszy
- **Decyzja:**
  - **Kanały:**
    - Wysyłanie w toku: ciche, z paskiem postępu;
    - Odebrano na komputerze: wysyłane po potwierdzeniu odbioru, z akcją „Otwórz centrum”;
    - Błędy wysyłania: wysoki priorytet, z kodem błędu;
    - Ciemnia dostępna: domyślnie wyłączone; „w kolejce czeka N elementów”, z akcją „Wyślij”;
    - Kosz: według D-064.
  - **Sterowanie:** każdy kanał można włączyć w ustawieniach Kliszy i dostroić w ustawieniach systemu.
  - **Zgoda na powiadomienia:** prośba w kontekście.
  - **MIUI:** ekran pierwszego uruchomienia wskazuje, jak włączyć wyskakiwanie dla kanału błędów.
- **Dlaczego:** Właściciel chce wiedzieć, że pliki poprawnie dotarły, bez zbędnego szumu.

### D-094 · „Na PC”
- **Decyzja:** Znacznik i liczniki „na PC” opierają się wyłącznie na potwierdzeniu odbioru.
- **Dlaczego:** Element dodany do kolejki nie jest jeszcze bezpieczny.

---

## 12. Usuwanie i kopia zapasowa

### D-095 · Koordynator usuwania
- **Decyzja:** Każde usunięcie w Kliszy przechodzi przez jedną wspólną funkcję (`DeleteCoordinator`): przeglądarka, zaznaczenie we wszystkich siatkach (także w Prywatnych), usunięcie albumu, Sprzątacz, trwałe usuwanie z kosza. Alternatywne ścieżki usuwania są zakazane.
- **Dlaczego:** Zabezpieczenie z boczną furtką jest iluzoryczne.

### D-096 · Ostrzeżenie przed usunięciem niewysłanych
- **Decyzja:**
  - **Reguła podstawowa, zawsze aktywna:** ostrzeżenie dla elementów w stanie W kolejce, Wysyłanie, Weryfikacja albo Błąd, także w kolejce ręcznej.
  - **Poziomy dodatkowe:**
    - Wyłączony;
    - Tylko albumy archiwizowane (domyślny): także elementy albumów archiwizowanych bez potwierdzenia odbioru;
    - Wszystko: każdy element bez potwierdzenia odbioru.
  - **Arkusz ostrzeżenia:** miniatury zagrożonych elementów, podsumowanie stanów i kodów błędów oraz opcje:
    - „Usuń po potwierdzeniu odbioru” (domyślna, wyróżniona);
    - „Usuń tylko te, które już dotarły” (tylko gdy część zaznaczenia jest na PC);
    - „Usuń wszystko mimo to”;
    - „Anuluj”.

    Przy błędach trwałych arkusz dopisuje, że element nie dotrze bez naprawy błędu.
- **Dlaczego:** Ostrzeżenie pokazywane za często przestaje być czytane, więc pojawia się tylko przy realnym zagrożeniu.

### D-097 · Usuń po potwierdzeniu odbioru
- **Decyzja:** Elementy od razu trafiają do kosza i znikają z galerii. Kolejka wysyła je z kosza. Wygasanie jest wstrzymane (plakietka „czeka na wysyłkę”) do potwierdzenia odbioru, potem obowiązuje zwykła retencja. „Wyślij i zwolnij miejsce” (krok 4 z D-102 i akcja w Centrum Ciemni) korzysta z tego samego mechanizmu.
- **Dlaczego:** Własny kosz trzyma pliki fizycznie, więc mogą być wysłane także po usunięciu. Jeden mechanizm zamiast dwóch.

### D-098 · Kosz jako drugi punkt kontrolny
- **Decyzja:** Trwałe usunięcie elementów niewysłanych (pojedynczo albo przez „Opróżnij kosz”) wymaga potwierdzenia ostrzeżenia: „N elementów nigdy nie dotarło do Ciemni. Po usunięciu nie będzie ich nigdzie”, z opcjami tylko „Usuń na zawsze” i „Anuluj”. Automatyczne wygasanie nigdy nie usuwa elementów czekających na wysyłkę. Zostają z plakietką „wstrzymane”, a powiadomienie z D-064 wymienia je osobno.
- **Dlaczego:** Gdy Ciemnia nie działa przez miesiąc, kosz nie może po cichu usunąć niewysłanych zdjęć.

### D-099 · Usunięcie spoza Kliszy
- **Decyzja:** Gdy plik czekający w kolejce zostanie usunięty inną aplikacją, wpis w kolejce dostaje błąd `E-F1`, a właściciel dostaje powiadomienie.
- **Dlaczego:** Klisza nie przechwyci takiego usunięcia, ale może je uczciwie zgłosić.

### D-100 · Dwie ścieżki wysyłki
- **Decyzja:** Nie ma globalnego trybu pracy. Szybka wysyłka to zaznaczenie i paczka, bez późniejszych przypomnień. Archiwizacja dotyczy albumów oznaczonych do archiwizacji. Wybór następuje przez akcję, a nie przez ustawienie.
- **Dlaczego:** Sposób używania Ciemni zależy od sytuacji (praca nad czymś albo „tryb archiwisty”), więc nie ma jednej domyślnej opcji.

### D-101 · Albumy archiwizowane
- **Decyzja:**
  - **Włączanie:** flaga „Archiwizuj w Ciemni” w menu albumu.
  - **Okładka:** pierścień postępu z licznikiem, np. „412/430”.
  - **„Wyślij brakujące”:** wysyła tylko elementy bez potwierdzenia odbioru, z deduplikacją po skrócie.
  - **Zachowanie przy nowych plikach,** ustawiane dla każdego albumu:
    - Brak;
    - Przypominaj (domyślnie): okładka pokazuje „N nowych, niewysłanych”, bez powiadomień;
    - Wysyłaj automatycznie: nowe elementy trafiają do kolejki po zaindeksowaniu.
  - **Ograniczenia:** Prywatne nigdy nie podlegają automatycznej wysyłce. Albumy ukryte nie są objęte przypomnieniami.
- **Dlaczego:** Ciemnia to przede wszystkim kopia zapasowa wybranych albumów, a memy nie trafiają na komputer. Domyślne „Przypominaj” zostawia czas na sprzątanie przed wysyłką.

### D-102 · Przepływ „Archiwizuj album”
- **Decyzja:** Kroki:
  1. Sprzątacz w obrębie albumu.
  2. Selekcja: dopiero w pętli 2; w pętli 1 tego kroku nie ma.
  3. „Wyślij brakujące” z podsumowaniem: liczba, rozmiar, szacowany czas.
  4. Opcjonalne zwolnienie miejsca (D-097).

  Każdy krok można pominąć, a przepływ zapamiętuje krok po przerwaniu.
- **Dlaczego:** Odpowiada kolejności pracy właściciela: najpierw sprzątanie, potem kopia.

---

## 13. Odłożone do pętli 2

Szczegóły w `docs/backlog/PETLA-2-KANDYDACI.md`. Agent nie realizuje żadnej z tych pozycji (D-015).

- Selekcja „zostaw / do kosza” na pełnym ekranie, z gestami i cofaniem.
- Lekka edycja zdjęć: przycinanie, obrót (bezstratny przez znacznik orientacji EXIF), korekta kolorów.
- Przycinanie filmów, np. czarnych początków (Media3 Transformer, przekodowanie tylko fragmentu do klatki kluczowej).
- Znak wodny na wideo.
- Albumy wirtualne (element w wielu albumach bez kopiowania pliku).
- Przesunięcie kadru okładki albumu.
- Ostrzeżenie przy systemowym udostępnianiu elementów z Prywatnych.
- Wyszukiwanie semantyczne na urządzeniu.
- Widok mapy.
- Dekodery formatów, których nie dodano w pętli 1.
- Renderowanie Ultra HDR na przyszłym telefonie z Androidem 14 lub nowszym.

---

## 14. Kwestie otwarte

Rozstrzygane przez właściciela przed przekazaniem pakietu agentowi. Jeśli agent zastanie tu nierozstrzygniętą pozycję, przyjmuje wariant domyślny.

- **O-1 · Repozytorium publiczne czy prywatne.** ROZSTRZYGNIĘTA: prywatne, gotowe do upublicznienia (D-103).
- **O-2 · Grubość linii ikon Lucide (1,75 albo 2).** ROZSTRZYGNIĘTA: 1,75 przy 24 dp, 2,25 w znaczkach (DS-IKONY-1).
- **O-3 · Ostateczne zatwierdzenie ikon aplikacji.** ROZSTRZYGNIĘTA: właściciel zatwierdził ikony z paczki 4 (`assets/icons/podglad-ikon.png`).
- **O-4 · Potwierdzenie nazwy pakietu `pl.nightbosman.klisza`.** ROZSTRZYGNIĘTA: potwierdzona przez właściciela przy przeglądzie paczki 1.

---

## 15. Uzupełnienia planowania

### D-103 · Repozytorium prywatne, gotowe do upublicznienia
- **Decyzja:** Repozytorium na GitHubie jest prywatne, ale wszystko w nim powstaje tak, jakby mogło zostać upublicznione w dowolnym dniu:
  - żadnych sekretów;
  - żadnych prywatnych zdjęć ani zrzutów z galerii właściciela;
  - żadnych adresów IP, nazw sieci ani ścieżek z dysku właściciela, także w testach i logach dołączanych do repo.

  Prawdziwe nazwy plików z telefonu są dozwolone w testach parsera, bo nie zawierają treści zdjęć.
- **Dlaczego:** Właściciel nie wyklucza upublicznienia. Sprzątanie historii Gita po fakcie jest trudne i zawodne.

### D-104 · Profesjonalna prezentacja repozytorium
- **Decyzja:**
  - **`README.md`** powstaje w kategorii W. Zawiera, w tej kolejności:
    1. ikony Kliszy i Ciemni z jednozdaniowym opisem;
    2. odznaki (stan buildu, wersja, platformy);
    3. opis projektu;
    4. funkcje obu komponentów;
    5. zrzuty ekranu;
    6. diagram architektury w Mermaid (GitHub renderuje go natywnie);
    7. wymagania;
    8. instalację Kliszy (Release, Obtainium, ADB) i Ciemni;
    9. pierwsze uruchomienie i parowanie;
    10. ustawienia MIUI;
    11. rozwiązywanie problemów (skrót katalogu błędów z odnośnikiem do `docs/PROTOCOL.md`);
    12. budowanie ze źródeł;
    13. strukturę repozytorium;
    14. dokumentację projektu i opis pracy w pętlach;
    15. licencję i podziękowania.
  - **Zrzuty ekranu** Kliszy powstają na emulatorze z generowanym zestawem demonstracyjnym, nigdy z galerii właściciela.
  - **Pliki dodatkowe:**
    - `LICENSE` z zastrzeżeniem wszystkich praw, do czasu ewentualnej decyzji właściciela o licencji otwartej;
    - `THIRD_PARTY_NOTICES.md` z licencjami zależności (m.in. Lucide ISC i Feather MIT).
  - **Metadane repozytorium:**
    - opis i tematy;
    - obraz podglądu społecznościowego 1280×640, przygotowywany razem z ikonami.

    Opisuje je README w sekcji dla właściciela, bo ustawia się je ręcznie na GitHubie.
- **Dlaczego:** Właściciel nie akceptuje trybu minimum bez powodu. Repozytorium ma wyglądać profesjonalnie, także jako prywatne.

### D-105 · Zakładka Zdjęcia
- **Decyzja:**
  - **Zawartość:** ciągła wstęga wszystkich elementów, które właściciel powinien widzieć: zdjęcia i filmy ze wszystkich albumów, w tym zrzuty ekranu i memy.
  - **Wyłączone z wstęgi:**
    - ukryte, w obu zakresach i według reguł;
    - Prywatne;
    - kosz;
    - elementy odfiltrowane filtrem małych obrazków.
  - **Nagłówki** są lekkie, bez kart i ramek:
    - przy 4 kolumnach (domyślnie) nagłówki dni;
    - przy 8 i 12 kolumnach nagłówki miesięcy.

    Grupa „Bez daty” jest na końcu.
- **Dlaczego:** Tak opisał to właściciel, z dniami przy 4 kolumnach i miesiącami przy 12. Poziom 8 dostał miesiące, bo nagłówek dnia rozpoczyna nowy rząd, a przy 8 kolumnach dni z 1–3 zdjęciami zostawiałyby rzędy w większości puste.

### D-106 · Elementy Prywatne poza albumem Prywatne
- **Decyzja:** Album Prywatne to jedyne miejsce w interfejsie, w którym widać jego elementy.
  - **Kolekcje Ulubione i Filmy** ich nie zawierają. Ulubione elementy prywatne są widoczne tylko w albumie Prywatne.
  - **Kosz** pokazuje usunięte elementy prywatne wyłącznie jako jeden kafelek z kłódką „Prywatne · N”, otwierany odciskiem palca. Przywrócenie zwraca je do albumu Prywatne.
  - **Powiadomienia kosza** liczą je, ale nigdy nie pokazują ich nazw ani miniatur.
- **Dlaczego:** Bez tej reguły usunięty prywatny element pojawiłby się w zwykłym koszu.

### D-107 · Krok „Które foldery są twoje?”
- **Decyzja:** Ekran pierwszego uruchomienia zawiera krok z siatką okładek folderów klasy `UNKNOWN`. Właściciel zaznacza hurtem foldery, które utworzył sam, a te przechodzą do klasy `OWN`. Krok można pominąć i wywołać ponownie z ustawień.
- **Dlaczego:** Albumy założone wcześniej w Galerii MIUI są dla Kliszy nieznane. Oznaczanie ich po jednym byłoby uciążliwe.

### D-108 · Motyw
- **Decyzja:** Domyślny motyw Kliszy jest jasny. W Ustawieniach → Wygląd → Motyw dostępne są: Jasny (domyślny), Ciemny, Systemowy. Zmiana działa natychmiast. Przeglądarka pozostaje czarna w każdym motywie (D-041).
- **Dlaczego:** Wybór właściciela. Przełącznik daje swobodę bez kosztu dla projektu.

### D-109 · Typografia
- **Decyzja:** Jedna rodzina, Instrument Sans (OFL), w wersji zmiennej z osiami szerokości i wagi, dołączona do aplikacji. Skala i zasady w `docs/DESIGN.md` sekcja 4. Zapasowy font to Roboto Flex.
- **Dlaczego:** Font jest wyrazisty, ale spokojny. Lekkie zwężenie nagłówków daje głos M3 Expressive. Sprawdzono, że ma polskie znaki i cyfry tabelaryczne, a waży około 194 KB.

### D-110 · Kierunek wizualny „papier i ciemnia”
- **Decyzja:**
  - **Paleta** pochodzi z materiałów fotografii: Papier (neutralna biel), Srebro (czerń tekstu), Maska (akcent Kliszy), Lampa (znak Ciemni), Ciemnia (czerń ciemni).
  - **Jedno wyraziste miejsce:** „okno ciemni” w Centrum Ciemni, ciemne w obu motywach, z poświatą lampy, która jaśnieje podczas wysyłki.
  - **Lampa** nigdy nie oznacza błędu.
  - Szczegóły w `docs/DESIGN.md`.
- **Dlaczego:** Kierunek wynika z tematu aplikacji, a nie z mody. Interfejs galerii ma ustępować zdjęciom, więc wyrazistość jest skupiona w jednym miejscu.

---

## Dziennik decyzji pętli 1

### D-111 · Kontrola commitów przed wdrożeniem strażnika (etap A1)
- **Decyzja:** Pierwszy commit zawiera wyłącznie dokumenty i dostarczone grafiki. Hook powstaje w drugim commicie A1. Do utworzenia pakietu `repo-guard` sprawdza przygotowane zmiany, limit 60 linii `STATUS.md` oraz nazwy śledzonych plików z sekretami i konfiguracją lokalną; następnie uruchamia `cargo run -q -p repo-guard` i propaguje jego błąd.
- **Dlaczego:** Plan wprowadza szkielet Rust w A3, a pełnego strażnika w A4. A1 nie może uruchomić nieistniejącego narzędzia ani zawierać kodu w pierwszym commicie. Buildy i testy aplikacji nie dotyczą A1; kontrola przejściowa nie zastępuje strażnika z A4.

### D-112 · Narzędzia i biblioteki szkieletu Androida (etap A2)
- **Decyzja:** Gradle 9.3.1 z weryfikacją SHA-256 wrappera i dystrybucji, AGP 9.1.1, wbudowany Kotlin i kompilator Compose 2.2.10, JDK 21, SDK i Build-Tools 37.0. Przypięto Compose BOM 2026.03.00, Material 3 1.5.0-alpha15 (publiczne API Expressive, ukryte w stabilnym 1.4.0), Activity 1.12.3, Lifecycle 2.10.0, coroutines 1.10.2, Baseline Profile/Macrobenchmark 1.5.0, ProfileInstaller 1.4.1 oraz JUnit 4.13.2, AndroidX Test Runner 1.7.0, Ext JUnit 1.3.0 i UI Automator 2.3.0. Licencje są w THIRD_PARTY_NOTICES.md. Używamy eksperymentalnego MaterialExpressiveTheme; pełne tokeny DESIGN powstają w C1.
- **Dlaczego:** AGP 9.1.1 obsługuje API 37 i wymaga Gradle 9.3.1. Baseline Profile 1.5.0 obsługuje nowy DSL AGP 9; 1.4.1 odrzucał moduł aplikacji. Pozostałe biblioteki z D-020 będą dodawane w etapach używających ich funkcji.

### D-113 · Wstrzykiwanie zależności i przepływ stanu (etap A2)
- **Decyzja:** Ręczne wstrzykiwanie przez konstruktory i fabryki ViewModel, bez biblioteki DI. Jedna aktywność zawiera Compose; przyszłe ekrany otrzymują niezmienny stan StateFlow i przekazują zdarzenia ViewModelowi. Pusty ekran A2 nie wymaga sztucznego stanu ani zdarzeń. core:model pozostaje czystym Kotlinem/JVM; zależności modułów odpowiadają strukturze.
- **Dlaczego:** Przy tej liczbie modułów jawne zależności są wystarczające, bez dodatkowego generatora i refleksji. Lifecycle i coroutines są dostępne do implementacji pierwszego ekranu.

### D-114 · Font i izolacja testów uruchomienia (etap A2)
- **Decyzja:** Instrument Sans 1.000 z Google Fonts, rewizja 0b58fb370093f9a9f4ff785d94405710b79de67c, zostaje dołączony z OFL i sumą SHA-256. Warianty testowe benchmarkRelease i nonMinifiedRelease, obsługiwane przez wtyczkę, mają osobny identyfikator z sufiksem .benchmark i podpis debug. Pierwszy zachowuje R8 z release, drugi służy zbieraniu profilu. Generator i pomiar startu korzystają z argumentu targetAppId od AGP i odrzucają inny pakiet niż izolowany benchmark. Profil startowy zapisujemy w źródłach, a zwykły build nie wymaga telefonu.
- **Dlaczego:** Zweryfikowano osie wdth 75–100, wght 400–700 i funkcję tnum. Osobny identyfikator pozwala testom czyszczącym dane działać niezależnie od aplikacji właściciela. Nazwa benchmark jest prefiksem zarezerwowanym przez wtyczkę; polecenie connectedBenchmarkAndroidTest jest aliasem connectedBenchmarkReleaseAndroidTest. Syntetyczne media do benchmarków powstaną w etapach dotyczących galerii.

### D-115 · Dodatni kod wersji dla 0.0.0 (etap A2)
- **Decyzja:** Tylko szkielet 0.0.0 otrzymuje versionCode 1, zamiast 0 wynikającego ze wzoru D-008. Od wydania 0.1.0 obowiązuje wzór właściciela (kod 100).
- **Dlaczego:** AGP przerywa konfigurację z versionCode 0: Android wymaga dodatniej liczby. Wersja wspólna pozostaje 0.0.0 do ukończenia kategorii A.

### D-116 · Narzędzia i zasoby Windows szkieletu Rust (etap A3)
- **Decyzja:** Rust 1.98.1 (zainstalowana wersja stabilna), edition 2024, resolver 3 i wspólna wersja 0.0.0. Profil release używa opt-level z oraz ustawień D-072; +crt-static dotyczy wyłącznie celu MSVC x86_64. Przypięty embed-resource 3.0.11 kompiluje manifest i zasób wersji przez Windows SDK; jest zależnością czasu budowania tylko Ciemni. Rdzeń i narzędzia nie mają zewnętrznych zależności wykonawczych. Cargo.lock trafia do repo.
- **Dlaczego:** Powtarzalny build korzysta z dostępnego kompilatora i wykrywania narzędzi SDK przez bibliotekę, bez lokalnych ścieżek w repo. Manifest jest wymagany: jego nieudane osadzenie przerywa build. Ikona .ico dojdzie przez generator w A6, zgodnie z kolejnością planu; A3 nie generuje jej zastępczo. Przełączniki CLI, wątki i cechy usług systemowych powstają wraz z funkcjami w P2/R.

### D-117 · Jawne szkielety narzędzi przed ich etapami (etap A3)
- **Decyzja:** Sześć narzędzi workspace ma metadata scaffold = true; uruchomienie wypisuje komunikat o braku implementacji i zwraca kod 2. Hook zachowuje kontrole D-111 i deleguje do repo-guard dopiero po usunięciu znacznika scaffold w A4.
- **Dlaczego:** Puste narzędzie nie może zgłaszać udanej kontroli ani wygenerowania zasobów. Szkielet repo-guard wymagany w A3 nie zastępuje implementacji i testów z A4.

### D-118 · Zakres i tryby strażnika repozytorium (etap A4)
- **Decyzja:** repo-guard używa biblioteki standardowej Rust i Gita, bez nowych zależności. Domyślnie sprawdza pliki śledzone oraz nieignorowane nowe pliki; tryb --staged odczytuje wyłącznie obiekty indeksu Gita i jest przeznaczony dla hooka. Kontrola nazw obejmuje również local.properties, .env i .env.*, pliki p12/pfx/pem/key, bez odczytu ich zawartości. Dowiązania i submoduły są odrzucane jako niepoddające się tej kontroli. Naruszenie zwraca 1, błąd narzędzia 2. Skaner komentarzy rozpoznaje napisy, znaki, surowe napisy, interpolacje Kotlina i zagnieżdżone komentarze; sąsiadujące linie // tworzą jeden blok, a delimitery /* */ wliczają się do limitu.
- **Dlaczego:** Częściowo przygotowany commit musi być oceniany według treści, która trafi do historii. Ignorowane lokalne klucze i konfiguracja nie są częścią repo, ale wymuszone dodanie ich do indeksu blokuje commit. Kontrola nazw i długości jest deterministyczna; sens komentarzy i sekrety pod dowolnymi innymi nazwami nadal wymagają przeglądu zgodnie z AGENTS.md.

### D-119 · Wspólna weryfikacja CI i publikacji (etap A5)
- **Decyzja:** ci.yml uruchamia buildy Androida i Rust, testy JVM i Rust, lint, kontrolę zależności modułów, repo-guard oraz kontrolę pliku PE i rozmiaru. release.yml wywołuje ten sam workflow i publikuje dokładnie jego podpisany APK i ciemnia.exe dopiero po przejściu wszystkich zadań. Limit CI-ZASOBY-3 to 10 000 000 bajtów. Tagi zwykłych wydań muszą zgadzać się z wersjami obu aplikacji, kodem Androida oraz jedną niepustą sekcją changeloga.
- **Dlaczego:** Jedna ścieżka budowania zapobiega różnicom między sprawdzanym a wydawanym plikiem. Dziesiętne MB zachowują ścisły limit specyfikacji. Testy telefonu i pomiary pozostają lokalne na urządzeniu referencyjnym; CI nie zastępuje odbioru MIUI.
- **Wyjątek próbny:** Wyłącznie tag v0.0.1-test przy wspólnej wersji 0.0.0 korzysta z istniejącej sekcji „Nieopublikowane”, która może być pusta. Próba nie podnosi wersji i nie dopisuje zmian CI do changeloga (D-008/D-009). Po odbiorze wydanie i tag są usuwane, a wyjątek przestaje działać po zmianie wersji aplikacji.
- **Narzędzia:** Oficjalne akcje checkout 7.0.1, setup-java 6.0.1, upload-artifact 7.0.2 i download-artifact 8.0.2 przypięto do pełnych SHA w workflow oraz metadata Cargo.toml. JDK 21 i SDK 37 odpowiadają A2; skrypty używają dostępnego PowerShella, Rust korzysta z rust-toolchain.toml. Tylko zadanie publikacji ma contents:write; klucz jest odtwarzany poza checkoutem i usuwany po buildzie.

### D-120 · Powtarzalne generatory ikon (etap A6)
- **Decyzja:** Lucide 1.50.0 z rewizji 9d9418a25d3de4f6511a67848d4e7c76a897ba8e; 46 źródłowych SVG i pełna licencja ISC/Feather MIT są w assets/lucide. Nazwy fingerprint i trash-2 z DS-IKONY-3 mapują się na fingerprint-pattern i trash w tej wersji; nazwy właściwości Kotlin pozostają zgodne z tabelą DESIGN. Znak Ciemni pochodzi z dostarczonego wzorca.
- **Narzędzia:** usvg i resvg 0.48.1, bez domyślnych funkcji fontów, obrazów rastrowych i SVGZ. Parser zamienia kształty i łuki na ścieżki Compose; ikony są buforowane osobno dla linii 1,75 i 2,25 oraz wypełnień serca, odtwarzania i zaznaczenia. Wypełnione zaznaczenie ma przezroczyste wycięcie, aby zachować czytelność po tintowaniu.
- **Dlaczego:** Wspólny parser SVG zachowuje geometrię bez własnego parsera ścieżek i bez portu Lucide. ICO zawiera klatki PNG RGBA w rozmiarach DS-GRAFIKA-1; obsługują je docelowe Windows 10/11. Generatory działają offline, a --check porównuje bajty (tekst po normalizacji CRLF), nie naprawiając plików. PNG do README mają 512 px; podgląd społecznościowy z fontem pozostaje w W1 (DS-GRAFIKA-3).
### D-121 · Typy kontraktu i serializacja JSON (etap P1)
- **Decyzja:** Moduł protocol w ciemnia-core używa serde 1.0.229 z derive oraz serde_json 1.0.151, przypiętych w Cargo.toml. Typy odwzorowują pola i warianty PROTOCOL bez zmiany kontraktu; nieznane pola są ignorowane. Rozmiary i przesunięcia mają u64, mtimeMs ma i64. Identyfikatory, skróty, daty i ścieżki pozostają napisami w typach transportowych; sprawdzenie ich formatu i ograniczeń wejścia należy do serwera P2 oraz strażnika R1. Typy z tokenami nie implementują Debug.
- **Dlaczego:** Jeden moduł służy rdzeniowi i obu narzędziom testowym, bez uzależnienia od HTTP ani Windows. Testy zgodności czytają przykłady i katalog bezpośrednio z PROTOCOL.md, więc nie utrzymujemy drugiej kopii specyfikacji. Kody wykrywane tylko w Kliszy mają jawny brak mapowania HTTP; katalog zachowuje limit trzech prób dla E-C6, E-F2 i E-X1. Serwer wysyła klasę bazową, a licznik nieudanych prób należy do klienta.

### D-122 · Transport i przechowywanie tożsamości serwera (etap P2)
- **Decyzja:** rustls 0.23.45 z ring 0.17.14, wyłącznie TLS 1.3; rcgen 0.14.10 tworzy ECDSA P-256 i certyfikat na 20 lat kalendarzowych (29 lutego w roku nieprzestępnym → 28 lutego). base64 0.23.1, subtle 2.6.1 i time 0.3.55 obsługują kodowanie, porównanie skrótów i daty. Wersje są przypięte, licencje w THIRD_PARTY_NOTICES.md. SecretStore przekazuje certyfikat i klucz do adaptera platformy; rdzeń sam nie zapisuje niechronionego klucza. Uszkodzona lub niezapisywalna tożsamość przerywa start, bez cichej regeneracji.
- **Dlaczego:** D-072 wymaga rustls i niewielkiej liczby wątków. Serwer użyje Tokio current_thread i Hyper HTTP/1, ponieważ utrzymywane połączenia muszą obsługiwać dwie równoległe wysyłki bez własnego parsera HTTP i wątków na klienta. Wygasanie parowania korzysta z monotonicznego zegara. Nowy token zastępuje poprzedni dopiero po trwałym zapisie urządzenia; UI musi przekazać potwierdzenie zastąpienia (PR-PAROWANIE-1).

### D-123 · Granice serwera i integracja systemowa (etap P2)
- **Decyzja:** Tokio 1.53.2 z runtime current_thread, Hyper 1.12.0 tylko HTTP/1, hyper-util 0.1.21 (adapter Tokio), http-body-util 0.1.5 i tokio-rustls 0.26.6. Jedyny wątek sieciowy obsługuje również wywołania Storage; kawałki trafiają do niego strumieniowo. SecretStore odpowiada za trwały zapis przed sukcesem parowania; implementacja DPAPI należy do R. ChannelEvents wysyła zdarzenie przed wybudzeniem UI; adapter Win32 ma wywołać PostMessageW bez blokowania.
- **Granice:** najwyżej 16 połączeń i 2 równoległe wysyłki, bez współbieżnej modyfikacji tego samego pliku. TLS ma 10 s na negocjację, nagłówki i kolejne ramki treści 30 s bezczynności. Są to jednorazowe terminy aktywnych połączeń; nie ma cyklicznych timerów ani odpytywania. Poza połączeniami jedyny termin to wygaśnięcie otwartego parowania. Nasłuch próbuje do 20 kolejnych portów; błąd trafia kanałem do interfejsu.
- **Obsługa wejścia:** brakująca albo powtórzona wersja daje E-S3; nieprawidłowy JSON, identyfikator, data, skrót, nieznana końcówka lub zajęty limit wysyłek daje istniejący E-X1. Przekroczenie limitu treści daje E-F4. Nie dodajemy nowych kodów do kontraktu. DELETE parowania zwraca pustą odpowiedź 204. Błędy kończą połączenie, aby nie pozostawiać nieodczytanej treści; poprawne żądania używają keep-alive. Błąd składni samego HTTP jest obsługiwany przez parser Hyper, przed warstwą protokołu.
- **Dlaczego:** Stałe ograniczenia chronią zasoby odbiornika, a biblioteka HTTP obsługuje ramkowanie, w tym chunked. UnavailableStorage jawnie zwraca E-C3 do czasu podłączenia magazynu; serwer nie produkuje fikcyjnych potwierdzeń odbioru. R1–R3 odpowiadają za rozpoznawanie typu, przyrostowy skrót, zapis, odbiory i powiadomienia paczek.
- **Integracja UI:** Oprócz metod synchronicznych dla narzędzi kontroler ma try_command; po zapisaniu odpowiedzi oneshot emituje CommandCompleted i budzi UI. Pętla Win32 nie musi czekać ani odpytywać wyniku polecenia.

### D-124 · Klient i stan narzędzia mock-phone (etap P3)
- **Decyzja:** mock-phone korzysta z przypiętych wersji już używanych bibliotek: rustls 0.23.45, ring 0.17.14, base64 0.23.1, serde 1.0.229, serde_json 1.0.151, time 0.3.55 i httparse 1.10.1. Synchroniczny HTTP/1.1 na jednym połączeniu TLS 1.3 używa przypiętego skrótu DER i weryfikuje podpis negocjacji, bez sprawdzania hosta. Parser ogranicza nagłówki do 16 KiB i JSON do 1 MiB; obsługuje Content-Length i chunked.
- **Stan:** Domyślny local/mock-phone/state.json i manifest paczki są ignorowane przez Git. Są to dane wyłącznie testowego urządzenia, z jawnym tokenem lokalnym; narzędzie nie korzysta z danych Kliszy właściciela. Tokeny nie trafiają na wyjście. Stan i manifest są zapisywane przez plik tymczasowy i rename. send --resume zachowa identyfikatory; nazwa albumu mapuje się na stały UUID w stanie. Datą testowych plików jest data modyfikacji w UTC, bez odczytu EXIF; pełna polityka dat Kliszy należy do B.
- **Dlaczego:** Tryb klienta Hyper 1.12.0 wymaga want ^0.3.2, niedostępnego w rejestrze. Istniejący parser i rustls pozwalają obsłużyć protokół bez kolejnej biblioteki ani zmiany kontraktu. Przerwanie zamyka socket po wysłaniu wskazanego prefiksu nieukończonego żądania; wznowienie zawsze ufa przesunięciu magazynu, a nie licznikowi klienta. Jedna wysyłka naraz jest wystarczająca dla narzędzia zgodności.

### D-125 · Izolacja i granice narzędzia mock-ciemnia (etap P4)
- **Decyzja:** mock-ciemnia uruchamia serwer rdzenia z funkcją Cargo test-faults; zwykły build Ciemni jej nie włącza. --fail przyjmuje wyłącznie kody z mapowaniem HTTP: E-S3 dotyczy również hello, E-S4 parowania, pozostałe żądań autoryzowanych. --slow opóźnia każde żądanie asynchronicznie (0–120000 ms). --drop-after liczy łącznie bajty zawartości plików, zapisuje dokładny prefiks i raz zamyka TLS; dalsze połączenie może wznowić wysyłkę.
- **Stan:** Tożsamość TLS i skrót tokenu urządzenia są zapisane atomowo w ignorowanym local/mock-ciemnia/secrets.json; to jawne dane instancji testowej, bez DPAPI i bez dostępu do instalacji właściciela. URI parowania jest tylko w lokalnym pairing.json, usuwanym po parowaniu; stdout nie wypisuje tokenów. Start otwiera nowe parowanie, a polecenia stdin sterują parowaniem, odbieraniem i zakończeniem bez odpytywania.
- **Magazyn:** Symulowany Storage działa wyłącznie w pamięci, z limitem 64 MiB na całą instancję i stałą tożsamością przy restarcie. Potwierdzenia oznaczają odbiór testowy; restart zeruje dane transferu. --wrong-hash daje E-F2 przy zatwierdzeniu, bez potwierdzenia; --free-bytes kontroluje status i odmowę E-C2 z zapasem 1 GiB. Pełny zapis, strażnik formatów i odporność danych na restart należą do R1–R3 oraz oczekujących scenariuszy P5.
- **Dlaczego:** P4 ma dostarczyć kontrolowane awarie dla klienta, zachowując transport i uwierzytelnianie P2. Przenośne adaptery i istniejące wersje serde, serde_json, base64, ring oraz time nie dodają bibliotek ani zależności Win32. Testy używają klienta mock-phone ze źródeł oraz istniejących wersji rustls i httparse, bez nowej zależności między crate'ami narzędzi.

### D-126 · Zestaw zgodności i wygasanie w testach (etap P5)
- **Decyzja:** Zestaw w tools/mock-ciemnia/tests/conformance.rs używa parsera, klienta i operacji mock-phone oraz instancji mock-ciemnia przez rzeczywisty TLS 1.3, na losowych portach pętli zwrotnej i danych z tools/demo-media. Wznowienie po restarcie danych i odrzucenie typów są wykonywalnymi testami oznaczonymi jako oczekujące do podłączenia pełnego Storage w R1–R3; pozostałe scenariusze muszą przechodzić w CI na Windows i Linuksie.
- **Wygasanie:** TestFaults może skrócić czas ważności parowania; to API testowe pod funkcją test-faults, bez przełącznika zwykłej Ciemni. Testy rdzenia nadal sprawdzają rzeczywistą granicę 5 minut. Zerowy czas po restarcie już sparowanej instancji umożliwia prawdziwe E-S4 przez HTTPS bez oczekiwania i bez wymuszenia kodu błędu.
- **Dlaczego:** Zestaw sprawdza zachowanie dwóch narzędzi i transportu bez nowych zależności. Jawne oczekiwanie nie przedstawia magazynu w pamięci jako trwałego zapisu ani strażnika typów; testy zostaną odblokowane razem z ich implementacją.

### D-127 · Normalizacja nazw strażnika (etap R1)
- **Decyzja:** NFC zapewnia unicode-normalization 0.1.25 (MIT lub Apache-2.0), z tinyvec 1.13.3 w Cargo.lock (Zlib lub Apache-2.0 lub MIT). Lista ALLOWED_TYPES odwzorowuje 14 wierszy PROTOCOL 8; HEIC/HEIF oraz DNG/TIFF pozostają rodzinami z aliasami rozszerzeń i MIME z tych wierszy. MIME jest porównywany dokładnie, rozszerzenia bez względu na wielkość liter.
- **Nazwy:** Limit 200 dla pliku i 100 dla albumu jest liczony w jednostkach UTF-16, aby nazwa mieściła się także w Windows przy znakach spoza BMP. Końcowe kropki i spacje całej nazwy są usuwane przed podziałem rozszerzenia, a następnie także z nazwy bazowej; rozszerzenie pliku jest zachowywane. W albumie kropka jest częścią nazwy, bez wyróżniania rozszerzenia. Zarezerwowanie sprawdzamy również przed pierwszą kropką i tam dopisujemy `_`, np. CON.backup.jpg → CON_.backup.jpg; nazwa z rozszerzeniem tak długim, że nie mieści się wraz z bazą, daje E-F3.
- **Dlaczego:** Własna częściowa implementacja NFC pomijałaby znaki Unicode. [API biblioteki](https://docs.rs/unicode-normalization/0.1.25/unicode_normalization/) zapewnia pełną normalizację, a ostrożniejszy limit UTF-16 spełnia limit liczby znaków i ograniczenia komponentu ścieżki Windows. Surowe nazwy i ścieżki pozostają metadanymi żądania; Storage użyje oczyszczonych nazw dla ścieżek.

### D-128 · Przyrostowe rozpoznawanie zawartości (etap R1)
- **Decyzja:** SignatureGuard zachowuje tylko krótki prefiks (najwyżej 24 bajty), bieżącą markę albo nagłówek elementu EBML; nie ma limitu rozmiaru nagłówka ani bufora całego pliku. ftyp jest parsowany w granicach zadeklarowanego boxu, także z rozmiarem 64-bitowym lub zerowym (do końca pliku); sprawdzamy markę główną i wszystkie zgodne. Nieznany rozmiar nagłówka EBML lub niepełny nagłówek daje E-F3 przy końcu danych. Pozostałe sygnatury odpowiadają dokładnie tabeli PROTOCOL 8, bez dekodowania obrazu lub filmu.
- **MKV/WebM:** Wspólną sygnaturę EBML uzupełnia rzeczywisty element DocType: matroska albo webm, według [RFC 8794](https://www.rfc-editor.org/rfc/rfc8794.html#section-11.2.6). Nie szukamy napisu wewnątrz innych elementów. Brak, sprzeczny lub powtórzony DocType jest odrzucany; dopełnienie zerami napisu jest obsługiwane. To rozstrzyga CI-STRAZ-6 bez zmiany listy lub formatu protokołu.
- **Integracja:** Serwer sprawdza rozszerzenie/MIME przed Storage i emituje osobne zdarzenie podwójnego rozszerzenia z fileId oraz wynikiem, bez surowej nazwy. MemoryStorage używa tych samych nazw i parsera przy zapisie i przed potwierdzeniem; kopiowanie i deduplikacja nie mogą obejść typu już zweryfikowanej zawartości. E-F3 blokuje dalszy odbiór tego fileId i nie tworzy potwierdzenia. Pełny Storage użyje tego API w R2–R3; magazyn testowy pozostaje w pamięci.
- **Dlaczego:** Samo magic bytes nie rozróżnia obu kontenerów, a szukanie marki poza ftyp przyjmowałoby niezgodną zawartość. Automat pozwala wcześnie odrzucić plik MZ, obsłużyć rozcięcie sygnatury między kawałkami i zachować stałe zużycie pamięci.

### D-129 · Operacje dyskowe i trwałe przypisanie albumów (etap R2)
- **Decyzja:** Rdzeń używa cechy DiskOps; WindowsDisk w crate ciemnia wywołuje systemowe API przez mały adapter FFI bez nowej biblioteki. Testy rdzenia używają rzeczywistych plików i adaptera przenośnego, z kontrolowaną ilością wolnego miejsca. albums.json zapisujemy atomowo w katalogu danych, z relative_folder i last_name; przypisanie albumId pozostaje stałe po zmianie nazwy telefonu. Zajęta nazwa folderu, także przez istniejący folder właściciela, dostaje sufiks; porównanie mapy ignoruje wielkość liter. Zniknięty folder jest odtwarzany ze zdarzeniem zawierającym albumId.
- **Dlaczego:** CI-ARCH-1 nie pozwala uzależnić rdzenia od Win32. [MoveFileExW](https://learn.microsoft.com/en-us/windows/win32/api/winbase/nf-winbase-movefileexw) bez REPLACE_EXISTING chroni pliki użytkownika; zastępowanie jest dozwolone tylko dla własnych metadanych. [CopyFileExW](https://learn.microsoft.com/en-us/windows/win32/api/winbase/nf-winbase-copyfileexw) również odmawia nadpisania. Przypisanie nie przejmuje istniejących folderów, a ścieżki wewnętrzne odrzucają dowiązania i punkty ponownej analizy, aby nie wyprowadzać zapisu poza folder zapisu.

### D-130 · Trwały zapis i granica potwierdzenia (etap R2)
- **Decyzja:** DiskStorage zapisuje zgłoszenie i względny folder obok .part, odtwarza SHA-256 i strażnika strumieniowo buforem 64 KiB. Przed przeniesieniem zapisuje w metadanych planowane potwierdzenie; restart po przeniesieniu ponownie weryfikuje plik, ustawia daty i dopisuje odbiór. Potwierdzenie wraca dopiero po sync_all dziennika. Powtórzenie fileId jest idempotentne i wymaga niezmienionych metadanych. Zły skrót pełnego pliku zeruje prefiks do ponownej wysyłki; niepełny plik pozostaje wznawialny, zły typ jest trwale odrzucony do anulowania.
- **Stan:** Katalog danych zawiera batches.json i storage-roots.json, aby restart zachował paczki i pliki rozpoczęte przed zmianą folderu zapisu. receipts.jsonl ma wymagane pola oraz fileId, saveRoot i request potrzebne do ponowień i identyfikacji źródła kopii. R2 czyta go strumieniowo; indeks pozycji, query i rename należą do R3. Niepełna ostatnia linia po awarii jest odcinana, uszkodzona pełna linia przerywa otwarcie bez utraty historii. Trwałe dane nie trafiają do repozytorium.
- **Dlaczego:** Zapis samego .part nie rozstrzyga awarii pomiędzy przeniesieniem a odbiorem. Utrwalenie zamiaru pozwala dokończyć operację bez drugiej kopii. Zapas miejsca obejmuje także niezapisane części innych aktywnych plików w tym samym folderze zapisu. Przetwarzanie jest ograniczone do 4096 aktywnych plików i 256 otwartych paczek; finish zwalnia otwartą paczkę. Przy starcie usuwamy tylko własne części nieaktywne ponad 7 dni; zamiar zatwierdzenia nie wygasa, bo może dotyczyć już przeniesionego pliku.

### D-131 · Kopia lokalna przez ten sam mechanizm zatwierdzania (etap R2)
- **Decyzja:** Źródło znanego skrótu jest sprawdzane także strażnikiem i SHA-256 przed deduplikacją lub kopią. Zmieniony albo brakujący plik źródłowy powoduje UPLOAD; zgłoszenie znanego skrótu z niezgodnym typem lub rozmiarem daje E-F3. Kopia i twarde dowiązanie powstają pod .part, a potem przechodzą ten sam zapis dat, rozwiązywanie konfliktów i dziennik co wysyłka. CreateHardLinkW przechodzi na CopyFileExW tylko przy ERROR_NOT_SAME_DEVICE. Ponowienie błędnej kopii najpierw usuwa własne dowiązanie, nigdy nie skraca współdzielonych danych. Ustawienie dat dowiązania ustawia je również na źródle, zgodnie ze wspólnymi metadanymi NTFS.
- **Dlaczego:** Nie wolno obejść strażnika przez znany skrót ani pokazać częściowej kopii jako kompletnego zdjęcia. Potwierdzenie jest trwałe dopiero po dzienniku. Sufiksy skracają bazę nazwy, zachowując rozszerzenie i limity UTF-16 z D-127; sprawdzamy do 100 000 kandydatów, po czym zwracamy E-C6. Testy wykonują rzeczywiste kopiowanie i dowiązania na Windows oraz symulują błąd innego wolumenu, zniknięcie źródła i awarie przed/po przeniesieniu.

### D-132 · Indeks pozycji dziennika odbiorów (etap R3)
- **Decyzja:** receipts.jsonl pozostaje historią. Pamięć przechowuje uporządkowaną tablicę 32-bajtowych skrótów i 64-bitowych pozycji; 100 000 odbiorów zajmuje 4 000 000 bajtów indeksu po starcie. Query i wyszukiwanie źródeł kopii czytają tylko wpisy wskazanego skrótu. Powtórzone ścieżki są scalane, a present jest prawdziwe, jeśli choć jeden zapisany egzemplarz istnieje i ma właściwy rozmiar. Bez checkPresence wartość present odzwierciedla known, bez operacji na plikach.
- **Dlaczego:** Indeks nie trzyma nazw, ścieżek ani metadanych każdego odbioru; brakujący plik pozostaje historią. Tablica daje przewidywalny koszt pamięci i wyszukiwanie binarne, bez nowej biblioteki. Limit całego procesu z D-072 nadal podlega pomiarom R8 po integracji UI; test R3 sprawdza koszt indeksu oraz odczyt początku, środka i końca 100 000 wpisów.

### D-133 · Odporna na restart zmiana nazwy folderu (etap R3)
- **Decyzja:** Przed MoveFileExW utrwalamy album-rename.json. Po przeniesieniu folderu przepisujemy receipts.jsonl strumieniowo i atomowo, odtwarzamy indeks, poprawiamy metadane rozpoczętych plików i mapę albumów, po czym usuwamy zamiar. Restart i kolejne operacje magazynu dokańczają zapisany zamiar przed odczytem lub zapisem. Zmieniamy dokładny segment folderu w wybranym folderze zapisu; odbiory ze wcześniejszych folderów zapisu zachowują swoje ścieżki. Konflikt z mapą, własnym katalogiem technicznym lub elementem na dysku daje E-C5, bez nadpisania ani sufiksu.
- **Dlaczego:** Przepisanie zachowuje jeden wpis na odbiór i nie zwiększa indeksu kolejnymi przemianowaniami. Zamiar rozstrzyga awarię między przeniesieniem a aktualizacją ścieżek. Rozpoczęte wysyłki kończą się w nowym folderze; nie tworzą drugiego archiwum pod starą nazwą. Wybór dotyczy obecnego folderu zapisu, tak jak nowe wysyłki; nie przenosi archiwów pozostawionych przez właściciela w dawnych lokalizacjach.

### D-134 · Ogłoszenia mDNS bez okresowego sprawdzania sieci (etap R4)
- **Decyzja:** mdns-sd 0.21.5 (MIT lub Apache-2.0), tylko funkcja async, oraz if-addrs 0.15.0 (MIT lub BSD-3-Clause) z link-local. Wersje bezpośrednie są przypięte w Cargo.toml, przechodnie w Cargo.lock, licencje w THIRD_PARTY_NOTICES.md. Discovery jest adapterem rdzenia; MdnsDiscovery używa jednego wątku biblioteki, a NoDiscovery izoluje dotychczasowe testy i narzędzia. Usługa podaje nazwę komputera przekazaną w ServerConfig, rzeczywisty port, wersję protokołu i identyfikator certyfikatu; ogłasza wyłącznie aktywne prywatne IPv4, także link-local.
- **Wybudzenia:** [set_ip_check_interval(0)](https://docs.rs/mdns-sd/0.21.5/mdns_sd/struct.ServiceDaemon.html#method.set_ip_check_interval) wyłącza okresowe sprawdzanie adresów. Biblioteka wykonuje tylko wymagane przez mDNS próby ogłoszenia i odpowiedzi na pakiety; Ciemnia nie prowadzi przeglądania usług ani odpytywania. Wycofanie czeka asynchronicznie na pakiety TTL 0 i zamknięcie wątku. Zdarzenia Windows odświeżające interfejsy należą do części 2/2.
- **Dlaczego:** Biblioteka obsługuje DNS-SD, konflikty nazw oraz pakiety pożegnalne bez własnego parsera DNS. Jawny filtr interfejsów nie rozgłasza usługi w publicznych zakresach ani po IPv6; adapter pozwala sprawdzić cykl życia deterministycznie i osobno rzeczywisty multicast na pętli zwrotnej.

### D-135 · Stan błędu nasłuchu i zamykanie połączeń (etap R4)
- **Decyzja:** Zachowujemy limit 20 kolejnych portów z D-123. Brak portu lub awaria ogłoszenia zamyka nasłuch i trafia do ServerSnapshot.failure oraz kanału ListenerFailed; kontroler pozostaje dostępny także po błędzie startu sparowanej instancji. Odczyt stanu nie ponawia nieudanych prób. Otwarcie parowania lub włączenie odbierania ponawia próbę; odświeżenie sieci z części 2/2 również będzie ją ponawiać. Adapter Windows odczytuje nazwę komputera przez GetComputerNameW, bez jej utrwalania w repozytorium.
- **Zamykanie:** Port znika przed asynchronicznym wycofaniem mDNS; wycofanie ma termin 1 s, a błąd nie zatrzymuje kontrolera. Zamknięcie wątku mDNS jest zlecane również przy anulowaniu oczekiwania. Istniejące żądania dostają E-C1 po wyłączeniu odbierania, a także bezczynne połączenia są zrywane najpóźniej po 2 s (PR-TRANSFER-6); szybkie wyłączenie i włączenie nadal przerywa stare żądania. Komunikaty ikony i powiadomienia skorzystają z tych zdarzeń w R5/R6.
- **Dlaczego:** UI musi móc pokazać błąd i przyjąć kolejną akcję bez zakończenia procesu. Odczyt stanu nie powinien powodować ponowień ani powtarzać powiadomień. Natychmiastowe zerwanie wszystkich socketów odbierałoby trwającej wysyłce odpowiedź E-C1; ograniczony czas zamykania zachowuje odpowiedź i warunek zamkniętej powierzchni sieciowej.

### D-136 · Odświeżenie sieci bez przerywania HTTPS (etap R4)
- **Decyzja:** NetworkRefresh jest klonowalnym sygnałem Tokio Notify niezależnym od kolejki poleceń UI. Scala serię zgłoszeń w jedno oczekujące odświeżenie, bez blokowania i bez utraty zgłoszenia przy pełnej kolejce. Wątek sieciowy wycofuje mDNS i tworzy nowy daemon z ponownie odczytanymi aktywnymi prywatnymi IPv4. Działający port HTTPS, połączenia i kod parowania pozostają; błąd wycofania lub publikacji zamyka port i utrwala stan błędu. Następne zdarzenie ponawia również nieudany nasłuch. NetworkRefreshed budzi UI po zakończeniu próby, także przy wyłączonym odbieraniu.
- **Dlaczego:** Przebudowanie daemona usuwa stare sockety i adresy przy wyłączonym okresowym IP check. Restart HTTPS przy każdym zdarzeniu interfejsu niepotrzebnie zrywałby wysyłki; sygnał nie zależy od dostępności 16 miejsc kolejki poleceń. Pięć testów sprawdza zachowanie TLS, parowanie, warunki nasłuchu, odzyskiwanie po błędach oraz 1000 zgłoszeń podczas pełnej kolejki.

### D-137 · Natywne zdarzenia sieci i wybudzenia (etap R4)
- **Decyzja:** NetworkEvents tworzy na wątku UI ukryte okno najwyższego poziomu oraz subskrybuje NotifyIpInterfaceChange i dodatkowo NotifyUnicastIpAddressChange, obie wyłącznie dla IPv4. Procedura okna reaguje na WM_POWERBROADCAST z PBT_APMRESUMEAUTOMATIC, które obejmuje każde wybudzenie; późniejsze PBT_APMRESUMESUSPEND nie powtarza próby. Callbacki tylko zgłaszają NetworkRefresh. Adapter nie dodaje wątku ani timera; przyszła główna pętla Win32 pompuje jego komunikaty. Drop na wątku tworzącym najpierw anuluje obie subskrypcje, potem odłącza kontekst i niszczy okno. Jeśli anulowanie zawiedzie, kontekst callbacka pozostaje przy życiu do końca procesu.
- **Dlaczego:** [NotifyIpInterfaceChange](https://learn.microsoft.com/en-us/windows/win32/api/netioapi/nf-netioapi-notifyipinterfacechange) dotyczy interfejsów; osobne [NotifyUnicastIpAddressChange](https://learn.microsoft.com/en-us/windows/win32/api/netioapi/nf-netioapi-notifyunicastipaddresschange) pokrywa zmiany adresów, np. DHCP. [PBT_APMRESUMEAUTOMATIC](https://learn.microsoft.com/en-us/windows/win32/power/pbt-apmresumeautomatic) nie wymaga obecności użytkownika. Okno przeznaczone tylko do komunikatów nie odbiera rozgłoszeń systemowych. [CancelMibChangeNotify2](https://learn.microsoft.com/en-us/windows/win32/api/netioapi/nf-netioapi-cancelmibchangenotify2) musi działać poza callbackiem, bez oczekiwania callbacka na zasoby UI; zatrzymanie przed zwolnieniem kontekstu chroni jego wskaźnik. Mały adapter FFI korzysta z istniejącego SDK, bez nowej zależności.

### D-138 · Konfiguracja TOML i granice odzyskiwania (etap R5)
- **Decyzja:** toml 1.1.8 (MIT lub Apache-2.0), przypięty w Cargo.toml, obsługuje pełny TOML przez istniejące serde. Konfiguracja ma limit 64 KiB, brakujące pola otrzymują wartości domyślne, a nieznane pola, nieprawidłowe typy i wartości oznaczają uszkodzenie. Zapis synchronizuje plik `.new`, następnie używa atomowego zastąpienia adaptera DiskOps. Uszkodzony plik trafia do `config.toml.bak`, a wynik odczytu przekazuje UI informację potrzebną do powiadomienia w R6.
- **Dlaczego:** [Parser TOML](https://docs.rs/toml/1.1.8/toml/) poprawnie obsługuje Unicode i ucieczki ścieżek Windows. Literówka w ustawieniu nie powinna po cichu zmieniać zachowania. Błędy dostępu i nieudana kopia uszkodzonego pliku zatrzymują start zamiast zastępować dane; certyfikat i urządzenie nadal mają odrębną, ścisłą politykę odczytu z D-122.

### D-139 · Atomowa publikacja tożsamości i DPAPI użytkownika (etap R5)
- **Decyzja:** SecretFiles implementuje SecretStore w rdzeniu, a SecretProtection oddziela ochronę sekretu od zapisu plików. Adapter Windows używa [CryptProtectData](https://learn.microsoft.com/en-us/windows/win32/api/dpapi/nf-dpapi-cryptprotectdata) bez LOCAL_MACHINE, z UI_FORBIDDEN. Klucz jest szyfrowany przed zapisem, także do pliku tymczasowego. Certyfikat i klucz powstają w cert.pending; po synchronizacji obu plików katalog jest przenoszony do cert. Kompletny zamiar jest odzyskiwany po restarcie; niepełny lub uszkodzony blokuje start bez regeneracji tożsamości. Zapomnienie urządzenia atomowo zapisuje null w device.json; zapis parowania zawiera tylko skrót tokenu.
- **Dlaczego:** Dwa niezależne zastąpienia nie gwarantują pary klucz–certyfikat przy przerwaniu pierwszego zapisu. Katalog publikuje tę parę jednym przeniesieniem i zachowuje przyczynę błędu. Limit odczytu certyfikatu i zaszyfrowanego klucza wynosi po 64 KiB, a urządzenia 16 KiB; nazwa urządzenia do 1024 bajtów, bez sterowania. Testy rdzenia używają ochrony wyłącznie testowej, a testy Windows sprawdzają rzeczywiste DPAPI i stały odcisk po restarcie.

### D-140 · Systemowe foldery i wykrywanie OneDrive (etap R5)
- **Decyzja:** AppPaths odczytuje Obrazy, LocalAppData i RoamingAppData przez [SHGetKnownFolderPath](https://learn.microsoft.com/en-us/windows/win32/api/shlobj_core/nf-shlobj_core-shgetknownfolderpath), bez tworzenia folderów i wymogu dostępności przekierowanego dysku. OneDrive jest rozpoznawany po znanym folderze, zmiennych OneDrive/OneDriveConsumer/OneDriveCommercial oraz UserFolder kont w HKCU, także przy niestandardowej nazwie katalogu. Porównanie uwzględnia całe segmenty ścieżki i ignoruje wielkość liter przez CompareStringOrdinal. AppData przekazuje ostrzeżenie o chmurze przy utworzeniu lub odzyskaniu konfiguracji; tekst i pokazanie powiadomienia należą do R6.
- **Dlaczego:** Zgadywanie ścieżki przez USERPROFILE ignorowałoby przekierowanie Obrazów, a szukanie samej nazwy OneDrive pomijałoby własne lokalizacje kont firmowych. Konfiguracja sprawdza wybrany folder zapisu; zmiana na folder poza chmurą usuwa ostrzeżenie. Adaptery nie rozpoczynają instalacji ani serwera: złożenie procesu należy do pozostałych części R5–R7.

### D-141 · Prezentacja stanu zasobnika i teksty Windows (etap R5)
- **Decyzja:** Wyłączone odbieranie ma pierwszeństwo nad wcześniejszym błędem; przy włączonym odbieraniu błąd wygrywa z postępem, a postęp wymaga sparowanego urządzenia. Podpowiedź ma najwyżej 127 jednostek UTF-16, jest skracana wielokropkiem bez rozcinania pary surogatów i usuwa znaki sterujące. Brak SystemUsesLightTheme oznacza jasny pasek. Dziesięć wygenerowanych ICO jest osadzonych jako zasoby 101–110.
- **Teksty:** Osobny desktop/ciemnia/resources/strings.xml jest źródłem tekstów Ciemni zgodnie z regułą 18 AGENTS.md; build generuje stałe Rust wyłącznie w OUT_DIR. Zasoby używają prostych elementów string w jednej linii; nie wprowadzamy parsera XML ani biblioteki UI.
- **Dlaczego:** Nieaktywny port po wyłączeniu odbierania jest zamierzony i nie powinien wyglądać jak awaria. Pole [szTip w NOTIFYICONDATAW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/ns-shellapi-notifyicondataw) zawiera 128 WCHAR wraz z terminatorem. Ikony oraz napisy należą do adaptera Windows; podłączenie go z menu i serwerem kończy część 3/3.

### D-142 · Cykl życia ikony bez odpytywania (etap R5)
- **Decyzja:** TrayIcon tworzy ukryte okno najwyższego poziomu na wątku UI. WM_SETTINGCHANGE odczytuje SystemUsesLightTheme, a TaskbarCreated ponownie dodaje aktualną ikonę. WM_DISPLAYCHANGE i WM_DPICHANGED odświeżają rozmiar małej ikony według DPI głównego paska zadań; LoadImageW wybiera ramkę z osadzonego ICO. Po każdym dodaniu ustawiamy wersję 4 i NIF_SHOWTIP, zgodnie z [Shell_NotifyIconW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/nf-shellapi-shell_notifyiconw).
- **Odporność:** Błąd zasobnika pozostawia okno, ostatni stan i błąd dla UI; kolejny komunikat systemowy lub aktualizacja ponawia dodanie. Nieudana modyfikacja lub negocjacja wersji usuwa niepewną rejestrację. TraySender zachowuje tylko ostatni stan, scala serię aktualizacji w jeden PostMessageW i po zamknięciu zwraca BrokenPipe. Drop odłącza kontekst, usuwa ikonę i niszczy okno na wątku tworzącym; uchwyty ikon są zwalniane przez RAII.
- **Dlaczego:** TaskbarCreated i zmiany motywu nie docierają do okien przeznaczonych tylko do komunikatów. Skrzynka o jednym miejscu nie rośnie z liczbą kawałków pliku i nie blokuje UI oczekiwaniem na sieć. Test rzeczywistej powłoki sprawdza obecność, modyfikację, odtworzenie i usunięcie ikony; przy braku pulpitu w CI sprawdza jawny błąd, a testy adaptera nadal wykonują pełny cykl komunikatów na prawdziwym oknie Windows.

### D-143 · Odczyt odrzuconego kawałka przed odpowiedzią 409 (etap R5, poprawka CI)
- **Decyzja:** Po konflikcie przesunięcia serwer odczytuje i odrzuca treść żądania strumieniowo, do istniejącego limitu 8 MiB, przed zwróceniem 409. Nie zapisuje jej do Storage i zachowuje połączenie HTTP/TLS do ponowienia od faktycznego przesunięcia. Odczyt zajmuje istniejące miejsce wysyłki, respektuje autoryzację, wyłączenie odbierania i termin bezczynności; nie dodaje timerów okresowych ani bufora całego kawałka.
- **Dlaczego:** CI commita f7a3e00 ujawniło błąd 10053 w offset_conflict_recovers_and_deduplication_skips_content. Zwrócenie 409 z porzuconą, nieodczytaną treścią pozwalało zamknąć połączenie przed dostarczeniem odpowiedzi lub ponowieniem. Regresja rozdziela nagłówki i treść sygnałem z magazynu, odtwarzała ten błąd przed poprawką i sprawdza Content-Length oraz chunked, brak zapisu odrzuconych bajtów i poprawną wysyłkę na tym samym TLS. Format protokołu z sekcji 7.4 pozostaje bez zmian.

### D-144 · Natywne menu i rozróżnienie kliknięć (etap R5)
- **Decyzja:** Menu używa CreatePopupMenu i TrackPopupMenu, z natywnymi podmenu oraz radiowymi wyborami. Model ma stałe identyfikatory wszystkich 23 akcji; nazwy urządzeń i ścieżki nie tworzą skrótów klawiszowych. Ścieżki ponad 40 znaków zachowują pierwsze 19 i ostatnie 20 znaków Unicode, rozdzielone wielokropkiem.
- **Kliknięcia:** Przy wersji 4 zasobnika odczytujemy identyfikator ikony z górnego słowa lParam, a zdarzenie z dolnego. Klik myszą uruchamia jednorazowe oczekiwanie GetDoubleClickTime; dwuklik je anuluje i otwiera folder. Prawy klik oraz aktywacja klawiaturą od razu otwierają menu. Timer nie działa w spoczynku. Procedura okna tylko zapisuje akcję; modalne menu działa poza pożyczonym kontekstem okna, bo pompuje komunikaty rekurencyjnie.
- **Dlaczego:** Natychmiastowe otwarcie menu po pierwszym kliknięciu przejmowałoby drugi klik. Natywne menu zapewnia zachowanie Windows, a RAII usuwa całe drzewo uchwytów także po błędzie tworzenia.

### D-145 · Ustawienia działającego serwera i postęp (etap R5)
- **Decyzja:** ManagedStorage łączy DiskStorage z ConfigStore. Polecenie Configure wykonuje zmianę magazynu i atomowy zapis TOML na istniejącym wątku sieciowym; dopiero sukces aktualizuje stan UI oraz odbieranie i limit serwera. Nieudany zapis cofa lokalizację. Zmiana folderu lub układu dotyczy nowych deklaracji, bez przenoszenia rozpoczętych plików. Niedostępny folder pozostawia kontroler i menu działające; wybór dostępnego folderu odtwarza magazyn.
- **Postęp:** Pamięć adaptera ogranicza się do 256 paczek i 4096 identyfikatorów zadeklarowanych elementów. Odbiory liczymy jednokrotnie, włącznie z deduplikacją i kopią; szybkość to bajty faktycznie zapisane z sieci na czas od otwarcia paczki. Zamknięcie ostatniej wysyłki usuwa aktywny stan odbierania także po zerwaniu TLS; dane paczki pozostają do wznowienia. Są to wewnętrzne zdarzenia, bez zmiany protokołu.
- **Dlaczego:** Synchroniczne oczekiwanie UI na serwer zawieszałoby zasobnik podczas operacji dyskowych. PendingResponse odbiera wynik tylko po zdarzeniu CommandCompleted. Trwały stan menu i serwera musi być zgodny także po błędzie zapisu lub restarcie.

### D-146 · Złożenie procesu i akcje powłoki (etap R5)
- **Decyzja:** main uruchamia Runtime: konfigurację, DPAPI i tożsamość, trwały magazyn, HTTPS/mDNS oraz NetworkEvents. Jedna główna pętla GetMessage obsługuje okna. Skrzynka zdarzeń scala postęp i zachowuje zmiany sterowania; ikonę aktualizujemy wyłącznie po zmianie stanu, aby odebranie własnego komunikatu nie tworzyło kolejnego wybudzenia.
- **Akcje:** Folder wybiera systemowy IFileOpenDialog z PICKFOLDERS/FORCEFILESYSTEM. Autostart używa wyłącznie wpisu Ciemnia w HKCU Run, z cytowaną ścieżką bieżącej binarki; pierwsza instalacja nadal należy do R7. O Ciemni otwiera przewijane, tylko do odczytu okno z wersjami i osadzonym THIRD_PARTY_NOTICES. Akcja dziennika otwiera logs/events.log; pełne zdarzenia i rotacja należą do R7.
- **Granica R6:** Akcja parowania już rozpoczyna sesję i potwierdza wymianę urządzenia, otwierając natywne okno tekstowe z URI. Zamknięcie anuluje sesję; sukces lub wygaśnięcie zamyka okno przez kanał serwera. To most do właściwego okna QR, odliczania i stylu Windows w R6, bez dopisywania logiki QR do R5. Powiadomienia startowe pozostają w StartupNotice do R6.
- **Dlaczego:** R5 musi kończyć się działającym procesem i akcjami, zachowując przypisany osobno zakres R6/R7. Adaptery korzystają z systemowego ABI, bez nowych zależności; testy nie zmieniają rzeczywistego autostartu ani danych właściciela.

### D-147 · Postęp dużych paczek bez limitu liczby odbiorów (etap R5)
- **Decyzja:** Uzupełniamy D-145: licznik odebranych elementów należy do DiskStorage i rośnie tylko po nowym trwałym wpisie dziennika. Przy starcie odtwarzamy liczniki otwartych paczek jednym odczytem historii; ponowne deklaracje i commit nie dodają odbioru drugi raz. ManagedStorage trzyma identyfikatory wyłącznie nieukończonych wysyłek, usuwając je po odbiorze.
- **Dlaczego:** Przegląd ujawnił, że zbiór identyfikatorów wszystkich ukończonych elementów w UI ograniczałby dużą paczkę do 4096 elementów i zerował jej postęp po restarcie. Stałe liczniki do 256 otwartych paczek oraz dotychczasowy limit 4096 aktywnych plików nie ograniczają całkowitej wielkości paczki. Regresja odtwarza 4097 odbiorów z rzeczywistych metadanych demonstracyjnego JPEG i sprawdza kolejny odbiór oraz idempotentne ponowienie.

### D-148 · Wstrzykiwanie błędu parowania po odczycie JSON-a (etap R5)
- **Decyzja:** Testowy E-S4 jest wstrzykiwany po istniejącym ograniczonym odczycie i parsowaniu PairingRequest, przed zmianą stanu parowania. Dotyczy wyłącznie funkcji test-faults; normalna ścieżka parowania i kontrakt protokołu pozostają bez zmian.
- **Dlaczego:** Wstrzyknięcie przed odczytem treści zamykało TLS z nieodczytanymi bajtami, co Windows CI zgłaszał jako 10053 zamiast odpowiedzi HTTP z E-S4. Regresja z opóźnioną treścią odtwarza ten błąd przed poprawką, a po niej sprawdza odpowiedź dla Content-Length i chunked oraz brak sparowania urządzenia.

### D-149 · Krótsze CI: osobny release Ciemni i cache (poza etapem, na prośbę właściciela)
- **Decyzja:** Zadanie rust-windows dzielimy na równoległe rust-windows-release (release wyłącznie `-p ciemnia`, kontrole PE, clippy) i rust-windows-test (testy, fmt, repo-guard, generatory, reguły wydań, protokół). Zadania Rust zachowują rejestr Cargo i target w oficjalnej actions/cache 6.1.0 z kluczem z systemu, zadania, toolchainu, Cargo.lock i manifestów; Android włącza pamięć Gradle w setup-java. CI wyłącza kompilację przyrostową i informacje debugowania profilu dev.
- **Dlaczego:** Zimny build Windows trwał ponad 11 minut, bo profil release z LTO był liczony dla wszystkich ośmiu pakietów, a wszystko szło w jednym zadaniu. Build całego workspace'u łączył też funkcje i dołączał test-faults z mock-ciemnia do wydawanego ciemnia.exe, wbrew D-125. Oficjalna akcja zamiast Swatinem/rust-cache utrzymuje zasadę z D-119.

### D-150 · Kod QR bez interpolacji (etap R6)
- **Decyzja:** qrcodegen 1.8.0 (MIT), przypięty w Cargo.toml, koduje istniejący URI z korekcją co najmniej Medium. Każdy moduł zajmuje całkowitą liczbę pikseli; bok jest zaokrąglany w górę od 280 px skalowanych przez DPI. Biały margines ma 4 moduły, a zaokrąglony panel otrzyma dodatkowy odstęp poza nim. Licznik zaokrągla pozostały czas w górę i korzysta z Instant otrzymanego z serwera.
- **Dlaczego:** [qrcodegen](https://docs.rs/qrcodegen/1.8.0/qrcodegen/) nie wymaga zależności wykonawczych ani renderera bitmap. Całkowite piksele unikają rozmycia kodu przy 125% i 150%; opóźnione komunikaty UI nie wydłużają ważności kodu. Nie zmieniamy protokołu.

### D-151 · Natywne okno i granice systemu (etap R6)
- **Decyzja:** Okno ma stały rozmiar zależny od DPI, jest wyśrodkowane w obszarze roboczym monitora kursora i pozostaje na wierzchu. Jeśli wysokość się nie mieści, przewijamy treść, zachowując rozmiar QR; Tab odsłania aktywną kontrolkę. Adresy mają natywne pole tylko do odczytu z przewijaniem. AppsUseLightTheme steruje treścią i paskiem tytułu, niezależnie od motywu zasobnika.
- **Mica:** Publiczny [DWMWA_SYSTEMBACKDROP_TYPE](https://learn.microsoft.com/en-us/windows/win32/api/dwmapi/ne-dwmapi-dwmwindowattribute) działa od Windows 11 build 22621 (22H2). Odmowa DWM daje jednolite tło motywu, również w Windows 10 i Windows 11 21H2; nie stosujemy nieudokumentowanych atrybutów. Bufor malowania zachowuje przezroczyste tło i nieprzezroczysty biały panel QR z dodatkowym odstępem poza marginesem ciszy.
- **Czas:** CI-ZASOBY-2 odczytujemy razem z D-072 (brak timerów w spoczynku) i CI-PAROWANIE-1 (żywe odliczanie). WM_TIMER istnieje tylko w otwartym parowaniu, znika przy zniszczeniu okna i nie odpytuje sieci. Anuluj, Escape i zamknięcie wysyłają istniejące nieblokujące polecenie anulowania; serwer pozostaje źródłem prawdy dla sukcesu, pięciu błędów i wygaśnięcia.
- **Font:** Wybieramy Segoe UI Variable Text, sprawdzając faktycznie wybraną rodzinę GDI; gdy jej brak (Windows 10), używamy Segoe UI. Manifest aktywuje systemowe Common Controls v6. Test mierzy równe szerokości dziesięciu cyfr przy czterech DPI.

### D-152 · Niezależny odczyt QR i testy sesji (etap R6)
- **Decyzja:** Tylko testy Windows używają quircs 0.10.3 (MIT) jako niezależnego dekodera pikseli renderera GDI. Dochodzi num-derive 0.4.2 (MIT lub Apache-2.0); num-traits i thiserror są już przypięte w workspace. Testy sesji włączają istniejące źródła klienta mock-phone, tak jak zestaw zgodności P5, z tymi samymi wersjami zależności testowych, bez zależności produkcyjnego crate'a od narzędzi.
- **Dlaczego:** Porównanie macierzy generatora z nim samym nie wykrywa uszkodzenia QR przy rysowaniu. Dekoder sprawdza dokładny URI w obu motywach przy 100/125/150/200%, a rzeczywiste HTTPS potwierdza zamykanie okna, granicę pięciu prób, potwierdzenie wymiany oraz anulowanie i ponowne otwarcie. Obrazy podglądu zawierają wyłącznie demonstracyjne dane i pozostają poza historią Gita.

### D-153 · Stały odstęp cyfr niezależny od metryk fontu (poprawka R6)
- **Decyzja:** Korygujemy założenie o foncie z D-151: licznik sam nadaje znakom stały odstęp równy największej zmierzonej szerokości cyfr 0–9, przez parametr lpDx funkcji [ExtTextOutW](https://learn.microsoft.com/en-us/windows/win32/api/wingdi/nf-wingdi-exttextoutw). Natywna kontrolka STATIC zachowuje tekst dostępności, a SS_OWNERDRAW przekazuje rysowanie rodzicowi. Rodziny fontów pozostają bez zmian.
- **Dlaczego:** CI dla 785ee60 wykazało różne szerokości cyfr w foncie wybranym na runnerze Windows. Lokalna równość metryk nie była gwarancją działania na innym Windows. Regresja sprawdza rzeczywiste piksele równych komórek przy czterech DPI i trzech wyborach fontu, sztucznie nierówne szerokości oraz odrysowanie kontrolki i jej tekst po zmianie czasu; nie wymaga konkretnej wersji fontu ani nie pomija testu.

### D-154 · Podsumowanie paczki z trwałych odbiorów (etap R6)
- **Decyzja:** DiskStorage emituje wewnętrzne BatchStarted dopiero po zapisie nowej paczki oraz BatchFinished po trwałym zamknięciu. Wynik i rozmiar pochodzą z dziennika odbiorów, także po restarcie; rozmiar obejmuje UPLOAD i COPY, a DEDUP trafia do osobnego licznika. Kliknięcie wskazuje wspólny folder wszystkich potwierdzeń, również DEDUP; różne foldery albo brak odbiorów wskazują bieżący folder zapisu.
- **Dlaczego:** Ponowienie otwarcia paczki nie powinno tworzyć następnego powiadomienia. Liczenie bajtów sieci nie uwzględnia kopii i wznowienia; jedna ścieżka z historii zachowuje właściwy cel także po zmianie ustawień. Nie zmieniamy formatu protokołu.

### D-155 · Trwałe odrzucenia przed wysyłką (etap R6)
- **Decyzja:** Wewnętrzny hook Storage zapisuje F3/F4 z odrzuconych deklaracji w batch-rejections.json, po autoryzacji i walidacji identyfikatorów. Limit wynosi 4096 nieukończonych odrzuceń, zgodnie z granicą aktywnych plików; klucz fileId zapobiega liczeniu ponowień. Podsumowanie usuwa pozycje mające już odbiór oraz te uwzględnione w failed; zamknięcie paczki usuwa je z pamięci, a odtworzenie ignoruje wpisy paczek już zamkniętych.
- **Dlaczego:** Strażnik HTTP odrzuca typ i rozmiar przed utworzeniem pliku, więc dotychczasowy magazyn nie znał tych odrzuceń. Osobne liczniki w wewnętrznym zdarzeniu pozwalają pokazać pełny wynik bez zmiany odpowiedzi protokołu, przechowywania treści lub dodatkowych nazw plików.

### D-156 · Powiadomienia powłoki i przypisanie kliknięć (etap R6)
- **Decyzja:** NIF_INFO używa NIIF_USER z osadzoną ikoną aplikacji 32 px i NIIF_RESPECT_QUIET_TIME, zgodnie z [NOTIFYICONDATAW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/ns-shellapi-notifyicondataw). Wysyłamy jedno aktywne powiadomienie; NIN_BALLOONUSERCLICK pobiera jego akcję, a HIDE/TIMEOUT zwalnia je. Następne uruchamia jednorazowy komunikat okna, bez timera i odpytywania. Kliknięcia idą do Runtime poza procedurą okna; przed otwarciem sprawdzamy, czy cel nadal jest folderem.
- **Odporność:** Skrzynka zdarzeń i zasobnik mają po 256 oczekujących komunikatów. Przy przepełnieniu najpierw odrzucamy start paczki, potem najstarszy komunikat; nie rośniemy przy zablokowanym UI. Błąd powłoki zachowuje oczekujący komunikat do następnego zdarzenia. Restart Eksploratora unieważnia aktywną akcję i wznawia oczekującą kolejkę. Tytuł i treść mieszczą się w 63/255 jednostkach UTF-16 bez rozcinania surogatów; druga linia zachowuje podział wiersza. System sam wycisza komunikaty.
- **Dlaczego:** [Shell_NotifyIconW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/nf-shellapi-shell_notifyiconw) identyfikuje ikonę, bez własnego identyfikatora poszczególnych dymków. Nadpisanie aktywnego celu przez kolejne zdarzenie mogłoby otworzyć inny folder. Tryby dotyczą wyłącznie paczek; parowanie, błędy krytyczne i informacje startowe pozostają widoczne. Brak nowej zależności i AUMID.

### D-157 · Powitanie raz i grupowanie błędów (etap R6)
- **Decyzja:** Brak welcome.sent w katalogu danych oznacza oczekujące powitanie. Znacznik powstaje po przyjęciu komunikatu przez zasobnik; przetrwa naprawę lub usunięcie konfiguracji. R7 zachowa go przy instalacji i aktualizacji. Komunikaty o OneDrive i odzyskaniu konfiguracji korzystają z istniejących StartupNotice. Identyczna przyczyna błędu krytycznego jest zgłaszana raz, do ustąpienia błędu, wyłączenia odbierania albo zmiany przyczyny; C2/C3/C4 zachowują właściwy kod.
- **Dlaczego:** Samo utworzenie config.toml nie potwierdza uruchomienia pętli UI i mogłoby zgubić powitanie po przerwaniu procesu. Seria żądań lub odczytów stanu nie powinna powtarzać tego samego błędu. Podsumowanie grupuje odrzucenia według kodu, odmienia liczby po polsku i pokazuje rozmiary dziesiętne, zaokrąglane w górę do B/KB/MB.

### D-158 · Wynik błędu po anulowaniu pliku (etap R6)
- **Decyzja:** Przed usunięciem pliku roboczego przez cancel magazyn utrwala jego ostatni błąd w mechanizmie z D-155, także dla F2 i błędów zapisu. Zwykłe anulowanie bez błędu nie jest odrzuceniem. Późniejszy poprawny odbiór tego fileId usuwa błąd z końcowych liczników; ponowienie anulowania nie zwiększa wyniku.
- **Dlaczego:** Klient może anulować plik po trwałym błędzie lub po wyczerpaniu ponowień skrótu. Usunięcie samego .part i metadanych powinno zwolnić dane robocze, zachowując wynik paczki. Regresja sprawdza F3 oraz F2, dwukrotne anulowanie i restart przed zakończeniem.

### D-159 · Stabilna rezerwacja portów w regresji (etap R6)
- **Decyzja:** Istniejący test wyczerpania 20 portów szuka wolnego bloku po 20 w zakresie 10000–29999 na pętli zwrotnej. Zachowuje wszystkie uchwyty do chwili sprawdzenia błędu i zwalnia 19 z nich do testu ponowienia. Nie zmieniamy serwera ani asercji braku nasłuchu, błędu, mDNS i odzyskania.
- **Dlaczego:** Druga pełna regresja R6 nie znalazła bloku przy 20 losowaniach początku przez port 0, mimo wcześniejszego przejścia testu. Równoległe połączenia i TIME_WAIT fragmentują porty efemeryczne. Przegląd rzeczywiście wolnych bloków poza domyślnymi zakresami efemerycznymi Windows i Linuksa usuwa to źródło losowości, bez pomijania testu.

### D-160 · Dostarczenie odmowy autoryzacji przed zamknięciem TLS (poprawka CI R6)
- **Decyzja:** Po odrzuceniu nagłówków z S2 albo C1 serwer odczytuje i odrzuca treść strumieniowo, do 1 MiB oraz jednorazowego terminu 30 s, bez parsowania JSON i wywoływania Storage. Zadeklarowana większa treść jest odrzucana od razu; chunked ma ten sam limit liczony podczas odczytu. Pierwotny kod oraz Connection: close pozostają. Trzy regresje sprawdzają zapomniane urządzenie przy opóźnionej treści Content-Length/chunked, pauzę na istniejącym TLS i natychmiastową odmowę zbyt dużej treści. Test CLI zachowuje asercję E-S2 i pokazuje przy niepowodzeniu diagnostykę z zamaskowanym tokenem.
- **Dlaczego:** CI 397b778 zawiódł w saved_device_is_unauthorized_after_server_forgets_it. Nowy test odtworzył przed poprawką Windows 10053: odrzucenie żądania przed odczytem jego treści przerywało transport, zanim odpowiedź E-S2 dotarła do klienta. Limity nie pozwalają oczekiwaniu rosnąć z rozmiarem ani czasem nadsyłania treści. Jest to poprawka dostarczenia istniejącego błędu PR-PAROWANIE-8, bez zmiany kontraktu protokołu i zależności.

### D-161 · Ograniczenie odczytu odrzuconej treści do JSON z S2 (poprawka CI R6)
- **Decyzja:** Odczyt z D-160 dotyczy tylko odmowy S2 z Content-Type application/json. C1 oraz treść binarna otrzymują odpowiedź natychmiast, bez oczekiwania na resztę treści. Regresja pauzy wysyła same nagłówki JSON i oczekuje E-C1; istniejący test zgodności nadal przerywa niedokończony strumień throughput.
- **Dlaczego:** Pełna regresja oraz Linux CI dla 9525931 wykryły, że szeroki odczyt C1 blokował receiving_disabled_interrupts_stalled_throughput. Odrzucony krótki JSON zapomnianego urządzenia wymaga opróżnienia TLS, ale pauza ma przerwać odbieranie od razu. Zawężenie zachowuje tę własność oraz limity D-160.

### D-162 · Aktualizacja uzgadniana z wątkiem sieciowym (etap R7)
- **Decyzja:** Muteks Local\\Ciemnia.SingleInstance pozostaje zajęty przez całe życie odbiornika; osobny Local\\Ciemnia.Startup szereguje starty i instalacje. Ukryte okno tylko kolejkuje żądanie. PrepareUpdate na wątku sieciowym odmawia przy aktywnej wysyłce, a w bezczynności zamyka nasłuch bez zmiany zapisanej konfiguracji. Aktualizator czeka zdarzeniowo na zakończenie procesu albo sygnał odmowy, najwyżej 10 s, bez zabijania procesu i odpytywania.
- **Dlaczego:** Stan ikony może być opóźniony względem HTTPS. Sprawdzenie i zamknięcie na jednym wątku usuwa wyścig nowej wysyłki; [uchwyt procesu](https://learn.microsoft.com/en-us/windows/win32/api/synchapi/nf-synchapi-waitforsingleobject) potwierdza również zwolnienie wykonywalnego pliku. Muteksy używają rzeczywistego posiadania i odzyskiwania po awarii przez [CreateMutexW](https://learn.microsoft.com/en-us/windows/win32/api/synchapi/nf-synchapi-createmutexw), bez nowej zależności.

### D-163 · Publikacja programu i zachowanie ustawień przy aktualizacji (etap R7)
- **Decyzja:** Wersje porównujemy liczbowo z osadzonego VS_FIXEDFILEINFO przez [VerQueryValueW](https://learn.microsoft.com/en-us/windows/win32/api/winver/nf-winver-verqueryvaluew). Instalacja przygotowuje i synchronizuje ciemnia.exe.new, aktualizacja także ciemnia.exe.previous; dopiero po zakończeniu poprzedniego procesu MoveFileExW publikuje nową binarkę. Błąd uruchomienia przywraca poprzednią kopię. Autostart włączamy tylko przy pierwszej instalacji; aktualizacja zachowuje wybór właściciela. Ta sama wersja poza instalacją uruchamia istniejącą kopię albo zgłasza drugie uruchomienie, bez nadpisania.
- **Dlaczego:** Kopiowanie przed zamknięciem pozwala wykryć błędy dostępu, zachowując działający odbiornik. Dane pozostają w odrębnym katalogu, razem z welcome.sent i chronioną tożsamością; test używa rzeczywistego DPAPI i sprawdza ich zachowanie. Dodatkowa kopia poprzedniej binarki umożliwia cofnięcie błędu startu, a nieudanego cofnięcia nie sprzątamy automatycznie.

### D-164 · Zatrzymanie przed zakończeniem sesji Windows (etap R7)
- **Decyzja:** WM_QUERYENDSESSION natychmiast potwierdza zgodę; WM_ENDSESSION z TRUE zatrzymuje serwer i wycofuje mDNS oraz usuwa ikonę przed powrotem z procedury okna. FALSE zachowuje proces. Klonowalny ServerShutdown kończy istniejący wątek tylko raz; zwykłe zamknięcie nadal korzysta z Drop. Osobny komunikat Stop pozwala odinstalowaniu zakończyć odbiornik bez odmowy aktywnego transferu. --version działa przed instalacją i dołącza konsolę rodzica tylko przy braku przekierowanego stdout.
- **Dlaczego:** [WM_ENDSESSION](https://learn.microsoft.com/en-us/windows/win32/shutdown/wm-endsession) pozwala systemowi zakończyć sesję po powrocie wszystkich procedur okien. Samo zakolejkowanie sprzątania mogłoby go nie wykonać. Pliki i konfiguracja są utrwalane na bieżąco; zamknięcie przerywa sockety i pozostawia zapisany prefiks do wznowienia.

### D-165 · Odinstalowanie bez usuwania odebranych plików (etap R7)
- **Decyzja:** --uninstall szereguje się z instalacją, kończy działający odbiornik i usuwa autostart. Osobne potwierdzenie, domyślnie Nie, dotyczy tylko znanych metadanych, certyfikatu, urządzenia i dzienników. Usuwamy katalogi wyłącznie puste, nigdy rekurencyjnie; nie podążamy za punktami ponownej analizy. Zainstalowany EXE po zakończeniu sprząta ukryty systemowy Windows PowerShell z dokładną listą trzech plików programu, ponowną kontrolą ścieżek i muteksów; błąd daje okno z komunikatem.
- **Dlaczego:** Folder zapisu może wskazywać nawet katalog danych lub programu. Lista własnych plików zachowuje tam zdjęcia i nieznane pliki. Natywny test wykazał, że Windows odmawia usunięcia aktualnie wykonywanego EXE również przez FileDispositionInfoEx. Systemowy PowerShell pozwala czekać zdarzeniowo na koniec procesu bez kopiowania pomocniczej binarki ani pozostawiania skryptu na dysku; test sprawdza faktyczne usunięcie uruchomionej kopii.

### D-166 · Dziennik z jawną listą bezpiecznych pól (etap R7)
- **Decyzja:** EventLog w rdzeniu zapisuje UTF-8 z czasem UTC i milisekundami, bez bufora i nowej zależności. Limit 3 plików oznacza ciemnia.log oraz ciemnia.1.log i ciemnia.2.log, po 1 MiB; rotacja działa przed przekroczeniem limitu, a wiersz ma najwyżej 4 KiB. Nazwy są cytowane, ograniczone i pozbawione sterowania. Logger przyjmuje jawnie wybrane pola zdarzeń, bez Debug żądań, nagłówków, tożsamości lub treści. Postęp i powtarzający się stan folderu nie tworzą wpisów. Synchronizacja odbywa się przy rotacji i zamknięciu; błąd zapisu daje powiadomienie.
- **Dlaczego:** Strumień transferu nie powinien produkować dziennika dla każdego kawałka. Typowane zdarzenia deklaracji, odbioru i błędu zachowują diagnostykę UPLOAD/COPY/DEDUP i F3/F4 bez dostępu loggera do sekretów. „Otwórz dziennik zdarzeń” otwiera folder logs; jawny przełącznik debug zapisuje URI wyłącznie do oddzielnego pairing-debug.txt poza dziennikiem, ignorowanego przez Git i objętego potwierdzanym usunięciem danych. Zastępuje to przejściowe logs/events.log z D-146.

### D-167 · Odporne przekazanie sprzątania do PowerShella (etap R7)
- **Decyzja:** Skrypt sprzątania przechodzi jako [EncodedCommand w UTF-16LE](https://learn.microsoft.com/en-us/powershell/module/microsoft.powershell.core/about/about_powershell_exe?view=powershell-5.1), z istniejącym base64 0.23.1 także w zależnościach produkcyjnych Ciemni; licencje uzupełniono o ten użytek. Usunięcie dokładnego pliku programu może ponowić IOException lub UnauthorizedAccessException po 100/200/400 ms, najwyżej trzykrotnie. Test obejmuje spacje, apostrof i znak spoza BMP oraz zachowuje diagnostykę helpera tylko w katalogu tymczasowym.
- **Dlaczego:** Bez kodowania złożony tekst przechodzi dodatkową interpretację wiersza poleceń. Jedna kontrola natywna nie usunęła EXE po zakończeniu procesu, choć powtórzenie z diagnostyką przeszło; krótkie ponowienia obsługują przejściową blokadę pliku, np. skanera systemu. Nie ma odpytywania ani nowego wątku w odbiorniku, a nieudane sprzątanie pozostaje jawnym błędem.

### D-168 · Izolowane pomiary pełnego odbiornika release (etap R8)
- **Decyzja:** Sonda Cargo example korzysta z właściwego Runtime i wszystkich adapterów Windows, własnego muteksu/okna cyklu życia oraz danych pod ignorowanym local/. Pomija instalację i wpis autostartu; nie dodajemy przełączników testowych do wydawanego EXE. Sparowane urządzenie testowe powstaje przez ten sam magazyn sekretów/DPAPI. Klient używa API mock-phone i demonstracyjnego ładunku 1 GiB, wymusza UPLOAD, mierzy od otwarcia paczki do trwałego potwierdzenia/zamknięcia i niezależnie sprawdza SHA-256 odebranego pliku. Nie mierzymy diagnostycznego throughput, który nie zapisuje na dysk.
- **Dlaczego:** Pomiar nie może zmieniać instalacji ani parowania właściciela. Wspólny profil release i Runtime zachowują rzeczywistą pracę zasobnika, sieci, mDNS, powiadomień i dzienników. Skrypt używa przyrostu TotalProcessorTime względem Stopwatch; próg CPU liczymy konserwatywnie jako udział jednego rdzenia. Maksymalny zaobserwowany WorkingSet64 służy spoczynkowi, a [PeakWorkingSet64](https://learn.microsoft.com/en-us/dotnet/api/system.diagnostics.process.peakworkingset64) od startu procesu kontroluje również krótkie skoki podczas transferu. MB są dziesiętne, zgodnie z D-119; brak nowej zależności.

### D-169 · Uchwyt pliku na czas żądania wysyłki (etap R8)
- **Decyzja:** DiskStorage otwiera zweryfikowany uchwyt append przy begin_chunk, zachowuje go dla ramek jednego PUT i zwalnia przez wewnętrzny hook end_chunk w UploadGuard, również przy błędzie, zerwaniu TLS, pauzie i anulowaniu zadania. Najwyżej dwa uchwyty odpowiadają istniejącemu MAX_PARALLEL_UPLOADS; commit, cancel i rename również zwalniają uchwyty. Sprawdzenie ścieżki odbywa się przed każdym PUT; zapisywanie przez już zweryfikowany uchwyt nie otwiera ponownie zmienionej ścieżki. Bezpośrednie write_chunk bez begin_chunk zachowuje dotychczasową walidację. Nie ma buforowania danych; prefiks i przyrostowy SHA-256 nadal powstają przy każdej ramce, a synchronizacja przed potwierdzeniem pozostaje bez zmian.
- **Dlaczego:** Pierwszy pomiar pełnego release osiągnął tylko 20,370 MB/s (1 GiB / 52,711 s), przy pamięci 12,313 MB. Wąskim gardłem było otwieranie pliku i sprawdzanie rodziców/zamiaru rename dla każdej ramki TLS. Uchwyt na czas żądania usuwa te operacje bez zmiany protokołu i bez utraty prefiksu do wznowienia; testy sprawdzają limit, uwolnienie po błędzie/anulowaniu oraz rzeczywiste zwolnienie uchwytu Windows.

### D-170 · Ograniczony bufor zapisu i dokładność sondy (etap R8)
- **Decyzja:** Uchwyt PUT otrzymuje BufWriter 64 KiB; pierwsze 64 KiB pliku zapisujemy od razu, a resztę grupujemy. end_chunk zwraca błąd opróżnienia i jest wywoływany przed HTTP 200 oraz przy przerywaniu. Po błędzie zapisu/flush odrzucamy pozostały bufor i odtwarzamy offset, strażnika oraz SHA-256 z rzeczywistego pliku; jeśli odczyt jest zablokowany, następna operacja musi go ponowić przed użyciem stanu. Potwierdzenie odbioru nadal wymaga sync_all. Klient mock-phone zapisuje nagłówki jednym wywołaniem i wyłącza Nagle, bez zmiany HTTP/TLS. Skrypt zachowuje ułamkową precyzję CPU, z kontrolą na obciążonym procesie. Zastępuje to brak buforowania z D-169; łącznie oba PUT mają najwyżej 128 KiB buforów.
- **Dlaczego:** Wielokrotne małe zapisy i rekordy TLS ograniczały pomiar. Natywny LockFileEx sprawdza nieudany flush/odczyt, późniejsze wznowienie i właściwy skrót. Odczyt rozmiaru w testach prefiksu przechodzi przez uchwyt pliku, ponieważ [FindFirstFile](https://learn.microsoft.com/en-us/windows/win32/api/fileapi/nf-fileapi-findfirstfilew) może zwrócić nieaktualne dane NTFS przy otwartym zapisie; dokładne asercje prefiksu pozostają. Nie dodajemy zależności ani timerów.

### D-171 · Oddzielny pomiar strumienia i trwałego zatwierdzenia (etap R8)
- **Decyzja:** Próg 200 MB/s z CI-ZASOBY-4 kontrolujemy dla wysłania/zapisu treści z przyrostowym SHA-256, do odpowiedzi na ostatni PUT. Osobno obowiązkowo raportujemy czas commit/finish i szybkość całej operacji z trwałym odbiorem; pomiar jest ważny dopiero po poprawnym odbiorze i niezależnym odczycie SHA-256. Zastępuje to bardziej rygorystyczny zakres czasu z D-168. Do STATUS.md trafiają oba wyniki, bez ukrywania wolniejszego zatwierdzenia.
- **Dlaczego:** Odrębny zapis 1 GiB na SSD bez Ciemni/sieci dał 2088,339 MB/s dla treści i 151,462 MB/s po Flush(true), łącznie 7,089 s. Wymóg 200 MB/s dla całej trwałej operacji byłby na tym dysku niewykonalny nawet bez kosztu odbiornika. Oddzielenie faz mierzy ograniczenie programu podczas transferu, a zachowana synchronizacja gwarantuje trwałość; jest to jawne odstępstwo metodologiczne, nie zmiana potwierdzenia protokołu.

### D-172 · Mniejszy indeks z pełnym sprawdzaniem skrótu (etap R8)
- **Decyzja:** Indeks dziennika przechowuje klucz 128-bitowy, powstały przez XOR połówek SHA-256, oraz pozycję wpisu: 24 bajty zamiast 40. Klucz służy tylko znalezieniu kandydatów; odczytany wpis zawsze musi mieć dokładnie szukane pełne SHA-256. Append także sprawdza pełny skrót i fileId. Format receipts.jsonl oraz potwierdzenia nie zmieniają się. Zastępuje to reprezentację indeksu z D-132, bez nowej zależności.
- **Dlaczego:** Pełny Runtime ze 100 000 wpisów zajmował 15,970 MB, przekraczając limit 15 MB. Indeks zajmuje teraz 2 400 000 bajtów; składanie obu połówek rozróżnia także sekwencyjne skróty demonstracyjne. Test wymusza dwa różne SHA-256 o identycznym kluczu, sprawdza dokładne wyniki po restarcie i brak drugiego append tego samego odbioru.

### D-173 · Postęp najwyżej dziesięć razy na sekundę (etap R8)
- **Decyzja:** ManagedStorage raportuje dostępność folderu tylko przy zmianie. Licznik bajtów rośnie przy każdym zapisie; raport postępu bez zmiany liczby odbiorów powstaje najwyżej co 100 ms, wyłącznie podczas obsługi danych/polecenia. Pierwszy raport i zmiana received/total są natychmiastowe. Nie tworzymy timera ani odpytywania.
- **Dlaczego:** Raportowanie dla każdej ramki TLS budziło UI mimo niezmienionego folderu i licznika elementów. Test strumienia 256 KiB w 256 fragmentach sprawdza ograniczenie liczby raportów, jeden komunikat folderu oraz natychmiastowy ostatni odbiór; istniejące testy zachowują odtworzenie 4097 odbiorów i przejście błędu folderu w poprawny stan.

### D-174 · Profil release i optymalizacja kryptografii (etap R8)
- **Decyzja:** Główny profil release używa opt-level s, dopuszczonego przez D-072, z dotychczasowym LTO, strip, codegen-units 1 i panic abort. Istniejące biblioteki ring oraz rustls otrzymują osobne opt-level 3 dla pracy nad dużym strumieniem; nie zmieniamy bibliotek, algorytmów, kontraktu TLS ani zabezpieczeń. Rozmiar EXE nadal podlega granicy 10 MB, a RAM i szybkość są sprawdzane ponownie na tym samym profilu.
- **Dlaczego:** Pomiar bez równoległych buildów dał 153,571 MB/s, 5,250 s CPU odbiornika i 8,547 s CPU klienta. Rozdrabnianie zapisów oraz UI zostały ograniczone, a sprzęt obsługuje AES/PCLMUL. Oszczędzanie rozmiaru w kryptografii nie może być ważniejsze od wymaganego tempa strumienia; binarka 2,376 MB zostawia zapas do twardego limitu. Cargo pozwala oddzielnie optymalizować gorące biblioteki, zachowując mały profil aplikacji.

### D-175 · Bez opóźniania krótkich rekordów TLS (etap R8)
- **Decyzja:** Obie strony klienta mock-phone/serwera używają TCP_NODELAY. Serwer ustawia opcję przed negocjacją TLS; błąd kończy tylko przyjęte połączenie. Nie zmienia to HTTP, zestawów szyfrów, potwierdzeń ani limitów. Sonda zapisuje rzeczywisty port ze snapshot serwera, także gdy preferowany port był zajęty; preflight nadal sprawdza przypięty certyfikat.
- **Dlaczego:** Domyślny Nagle w gnieździe serwera może rozdzielić czasowo krótkie rekordy nagłówków i treści HTTP/TLS przez oczekiwanie na ACK. Przy 128 kawałkach 8 MiB takie opóźnienia ograniczają szybkość mimo wolnego SSD i poprawnego kodu kryptografii. Testy HTTPS zachowują wszystkie asercje pauzy, autoryzacji, prefiksu, limitów i konfliktów. Poprawny rzeczywisty port zapobiega błędowi certyfikatu po automatycznym przejściu na kolejny port.

### D-176 · Ograniczone bufory TCP po obu stronach (etap R8)
- **Decyzja:** Odbiornik oraz mock-phone ustawiają bufory nadawania/odbioru po 256 KiB i TCP_NODELAY, przez przypięte socket2 0.6.5. To istniejąca zależność przechodnia Tokio, teraz używana bezpośrednio przez rdzeń; licencje uzupełniono. Rdzeń pozostaje przenośny i bez bezpośredniego Win32. Limity 16 połączeń i 2 wysyłek nie zmieniają się. Sonda rozdziela także czas odczytu źródła od czasu TLS/zapisu/odpowiedzi.
- **Dlaczego:** Małe systemowe bufory mogą szeregowć szyfrowanie i zapis podczas wysyłania kolejnych rekordów TLS, ograniczając nakładanie pracy klienta i odbiornika. Bufory mają stały rozmiar, a gniazda istnieją tylko dla aktywnych połączeń; pamięć procesu nadal jest mierzona. Test odczytuje prawdziwe opcje obu gniazd i sprawdza rozmiary oraz NODELAY, bez zmiany protokołu. [SockRef](https://docs.rs/socket2/0.6.5/socket2/struct.SockRef.html) pozwala konfigurować istniejące gniazda std i Tokio bez przejmowania ich własności.

### D-177 · Zapas pamięci indeksu i stałe miejsce pomiaru (etap R8)
- **Decyzja:** Klucz indeksu ma ostatecznie 64 bity (XOR czterech części SHA-256), wpis 16 bajtów. Pełne porównanie SHA-256 po odczycie kandydata i test wymuszonej kolizji pozostają. Przy dopisywaniu rezerwujemy najwyżej 1024 dodatkowe wpisy zamiast podwajania tablicy; rezerwacja odbywa się przed zapisem dziennika. Sonda usuwa swoje dwa demonstracyjne pliki dopiero po trwałym odbiorze i niezależnym SHA-256, więc kolejne próby nie zapełniają SSD. Zastępuje to 24-bajtowy wpis z D-172.
- **Dlaczego:** 14,713 MB po samym starcie historii 100 000 wpisów zostawiało za mały zapas na rozgrzane ścieżki transferu, a pierwsze append podwajałoby tablicę. Indeks 1,6 MB i ograniczony przyrost dają zapas bez zmiany prawdy o skrócie; kolizja wymaga tylko odczytu dodatkowego wpisu, nigdy nie daje fałszywej deduplikacji. Próby ujawniły jedynie 2,76 GiB wolnego miejsca na SSD; usunięto wyłącznie własne pliki demonstracyjne z tej sesji i wprowadzono stały koszt kolejnych prób.

### D-178 · Zapis i SHA-256 równolegle z odbiorem TLS (etap R8)
- **Decyzja:** Aktywny PUT ma pracownika std::thread z blokującą kolejką jednej porcji 1 MiB. Wątek sieciowy grupuje ramki w porcję; pracownik zapisuje ją i liczy SHA-256. Pierwsze 64 KiB nadal opróżniamy natychmiast. end_chunk przekazuje resztę, zamyka kolejkę, czeka na pracownika i przyjmuje jego kontekst SHA-256 przed HTTP 200; przerwanie, błąd, anulowanie i Drop także czekają. Nie ma nowych zależności ani timerów. Najwyżej dwa PUT ograniczają bufory i stosy do około 6,625 MiB; pracownicy nie istnieją w spoczynku. Zastępuje to synchroniczny zapis D-170, zachowując odzyskiwanie rzeczywistego prefiksu i trwały commit.
- **Dlaczego:** Sam TLS osiągnął 996,619 MB/s, SHA-256 379,821 MB/s, a zapis z SHA-256 288,990 MB/s (180,611 MB/s z sync_all). W pełnym odbiorze synchroniczne zapis/haszowanie blokowały odbiór TLS. Małe porcje zbyt często budziły pracownika; 1 MiB poprawił wynik z około 134 do 178 MB/s jeszcze z odczytem źródła i otwarciem paczki. Test 1,25 MiB prefiksu sprawdza opróżnienie aktywnej kolejki przy Drop, dokładną długość po restarcie i poprawny skrót końcowego odbioru; natywne testy uchwytów i błędnego flush pozostają.

### D-179 · Kontrolowane źródło pomiaru strumienia (etap R8)
- **Decyzja:** Sonda przygotowuje demonstracyjny plik 1 GiB i jego SHA-256 przed pomiarem. Bufor klienta 8 MiB powtarza te same przygotowane bajty; nie mierzymy ponownie odczytu SSD klienta. Zegar strumienia obejmuje wszystkie PUT, od pierwszego do ostatniej odpowiedzi, z zapisem i SHA-256 odbiornika. Osobno raportujemy otwarcie/deklarację paczki, commit/finish oraz czas i MB/s całej operacji. Potwierdzenie UPLOAD i niezależny odczyt całego odebranego pliku nadal warunkują ważność pomiaru. Doprecyzowuje to zakres D-171; nie zmienia progu 200 MB/s ani trwałości protokołu.
- **Dlaczego:** Pomiar CI-ZASOBY-4 ma wykrywać ograniczenie Ciemni podczas zapisu z mock-phone, a odczyt źródła oraz trwałe operacje sterujące nie są zapisem strumienia. Odczyt źródła zajmował około 0,4 s, a otwarcie paczki około 0,5 s. Oddzielny wynik całej operacji zachowuje informację o rzeczywistym czasie odbioru. Przygotowany bufor ma stały rozmiar, pochodzi z tools/demo-media i odpowiada dokładnie plikowi, którego skrót sprawdzamy po odbiorze.

### D-180 · Źródło strumienia bez obciążania tego samego SSD (etap R8)
- **Decyzja:** Klient przygotowuje SHA-256 demonstracyjnego strumienia 1 GiB przez powtórzenie bloku 1 MiB w pamięci. Tylko mały plik wzorcowy dostarcza nazwę i datę przez prepare; rozmiar i SHA-256 deklaracji oraz totalBytes paczki opisują cały wysyłany strumień. Bufor klienta pozostaje 8 MiB. Odbiornik nadal zapisuje rzeczywisty plik 1 GiB, wykonuje sync_all i publikuje UPLOAD, a klient niezależnie odczytuje cały plik i porównuje SHA-256 oraz długość. Zastępuje to generowanie na SSD pełnego źródła z D-179.
- **Dlaczego:** Źródło i odbiornik używają tego samego SSD. Utworzenie i sync_all źródła 1 GiB bezpośrednio przed testem obciążało dysk dodatkowym dużym zapisem, niezwiązanym z Ciemnią; próbne wyniki 205,350 / 154,759 / 202,840 MB/s pokazują zmienność. Kontrolowany generator mierzy jeden zapis po stronie odbiornika, bez ukrywania czasu jego trwałego zatwierdzenia i bez zwiększania pamięci procesu Ciemni.

### D-181 · Podział zasobów i diagnostyki szybkości (etapy R8/R9)
- **Decyzja:** Na polecenie właściciela dzielimy dotychczasowy R8 w docs/plans/LOOP-1.md. R8 obejmuje zaliczone CI-ZASOBY-1 do CI-ZASOBY-3, pamięć z CI-ZASOBY-4 i narzędzia z CI-ZASOBY-5; zamykamy ten zakres na podstawie istniejących wyników i regresji. Nowy R9 przejmuje niezaliczoną szybkość, końcową kontrolę zasobów i zamknięcie kategorii R. R9 ma dwie części: raport z jednej serii diagnostycznej, następnie jeden wybrany krok i weryfikację. Sesja ma limit 40 minut albo krótszy limit właściciela, z ostatnimi 5 minutami na zapis stanu i commit/push. Próg 200 MB/s, pozostałe limity, trwałość potwierdzenia i warunki wydania 0.3.0 pozostają obowiązkowe.
- **Dlaczego:** Poprzednia sesja nadmiernie rozszerzyła optymalizacje i diagnostykę. Osobny wynik diagnostyczny oraz granica czasu pozwalają zakończyć sprawdzalną część także przy nierozstrzygniętej przyczynie; podział nie oznacza zaliczenia szybkości ani zakończenia kategorii. Obciążenie komputera opisujemy jako warunek pomiaru, a odpowiedzialność za zakres i czas pracy pozostaje po stronie agenta.

### D-182 · Ponowne używanie buforów jako jeden krok weryfikacji (etap R9)
- **Decyzja:** Część 1/2 kończymy raportem z jednej serii 218,143 / 163,084 / 164,471 MB/s i jednego rozdzielenia TLS, SHA-256 oraz zapisu w docs/TESTY-ZASOBOW.md. Dokładna przyczyna pozostaje nierozstrzygnięta. Jedyną poprawką wybraną do części 2/2 jest obieg najwyżej trzech buforów 1 MiB na aktywny PUT w ChunkOutput, zamiast alokowania i zwalniania każdej porcji. Zachowujemy kolejkę jednej porcji, najwyżej dwóch pracowników istniejących tylko w PUT, pierwszy zapis 64 KiB, pełne opróżnienie/SHA-256 przed odpowiedzią i odzyskiwanie prefiksu po błędzie. Nie łączymy tego z innymi optymalizacjami ani zmianą metody pomiaru; po zmianie wykonujemy testy modułu i jedną serię trzech świeżych transferów w budżecie D-181.
- **Dlaczego:** Oddzielnie TLS osiągnął 1073,506 MB/s, SHA-256 411,534 MB/s, zapis z SHA-256 290,107 MB/s; ponad 7 GB wolnego RAM przed próbami nie powtarza warunków ostatniego R8. Kod z D-178 tworzy nowy duży Vec przez reserve_exact/mem::take dla każdej porcji, około 1024 razy na 1 GiB. Ograniczony obieg usuwa potwierdzony koszt alokacji bez zwiększania limitu pamięci i zmiany kontraktów, ale jego wpływ na próg 200 MB/s jest hipotezą do sprawdzenia, nie ustaloną przyczyną. Wyniki 1/2 nie zaliczają szybkości ani nie zamykają kategorii R.

### D-183 · Rozstrzygający pomiar pełnej ścieżki po nieudanej poprawce buforów (etap R9)
- **Decyzja:** Na prośbę właściciela o jasny plan działania doprecyzowujemy kontynuację R9 po D-182: następna sesja mierzy pełną ścieżkę odbioru, kolejna wdraża jedną poprawkę wynikającą z tego pomiaru i wykonuje trzy świeże próby. Każda sesja zachowuje limit 40 minut i ostatnie 5 minut na zapis. Diagnostyka obejmuje jeden transfer bazowy i jeden z licznikami czasu, na tych samych ustawieniach release i metodzie D-171/D-179/D-180. Liczniki tylko sondy rozdzielają obsługę HTTP/TLS i magazynu, kontrolę sygnatury/postęp, kopiowanie danych, czekanie na obie kolejki, zapis/SHA-256 pracownika oraz granice każdego PUT. Prace równoległe pokazujemy osobno; nie sumujemy ich jako czasu całego transferu. Dostępne WPR/WPA mogą uzupełnić pomiar, ale brak uprawnień do ETW nie blokuje liczników sondy. Surowe dane zostają w local/, zwykły EXE pozostaje bez diagnostyki i nowych zależności.
- **Dlaczego:** Obieg buforów zachował poprawność, ale osiągnął tylko 155,000–169,808 MB/s. Próg 200 MB/s dla 1 GiB wymaga czasu najwyżej 5,369 s, wobec 6,323–6,927 s w ostatniej serii: trzeba ustalić koszt około 1–1,6 s na rzeczywistej ścieżce, zamiast wybierać kolejną poprawkę wyłącznie z przeglądu kodu. Wynik diagnostyki ma wskazać dominujący koszt, narzut samych liczników i jedną uzasadnioną zmianę. Jeżeli jej weryfikacja ponownie nie zaliczy progu, agent przygotuje konkretny zakres i koszt dalszej przebudowy oraz wariant zmiany wymagania do decyzji właściciela; nie rozpocznie kolejnej serii drobnych optymalizacji. Próg i warunki zamknięcia R pozostają obowiązkowe.

### D-184 · Liczniki sondy z rozdzieleniem czasu ściennego i pracy (etap R9)
- **Decyzja:** Diagnostyka D-183 korzysta z niedomyślnej funkcji Cargo resource-profile; zwykły EXE i bazowa sonda nie kompilują modułu liczników. Osobna sonda mierzy aktywne poll TLS/HTTP, oczekiwanie na ramkę, obsługę Storage, sygnaturę/postęp, kopiowanie, kanały, zapis/SHA-256 i begin/end/join PUT. Raport zawiera najwyżej 128 granic PUT i tylko liczby, zapisuje się pod local/ po normalnym zatrzymaniu sondy. Liczniki zbiorcze są atomowe, bez dziennika dla każdej ramki; nie dodajemy zależności.
- **Dlaczego:** Pomiar pojedynczych faz z R9 1/2 pomijał koszty ich złożenia. Zagnieżdżone czasy oraz pracę obu wątków trzeba pokazać osobno, a nie dodawać do czasu strumienia; czas oczekiwania na ramki nie jest samym kosztem TLS. Jedna próba bazowa i jedna z licznikami pokazują różnicę obserwowaną, lecz nie oddzielają jej dokładnie od zmienności komputera. Kalibracja zegara i atomowych zapisów po transferze przybliża narzut samych liczników. Dane dotyczą jednej kolejnej wysyłki; współbieżnych PUT nie interpretujemy jako oddzielnych profili.

### D-185 · Porcje zapisu Windows po zmierzonych zatrzymaniach I/O (etap R9)
- **Decyzja:** Diagnostyka D-183 jest ukończona: baza 146,763 MB/s, liczniki 146,477 MB/s, długość i SHA-256 zgodne. Następna sesja zmienia wyłącznie zapis pracownika: każda istniejąca porcja 1 MiB trafia do pliku przez wywołania po najwyżej 64 KiB, a SHA-256 pozostaje liczony na całej porcji po udanym zapisie. Trzy bufory, kolejka, wątki, pierwszy flush, granice odpowiedzi, odzyskiwanie prefiksu i sync_all pozostają. Test obejmuje pełne bajty/skróty, niepełną porcję i błąd drugiego zapisu; dalej jedna seria trzech świeżych UPLOAD według D-183. Bez sukcesu obowiązuje propozycja większej przebudowy lub formalnej zmiany wymagania do decyzji właściciela.
- **Dlaczego:** Pracownik prawie nie czeka na dane (0,065 s), lecz spędza 3,018 s w SHA-256 i 2,573 s w zapisie. Dwa zatrzymania zapisu po około 0,85 s stanowią 66,3% czasu zapisu, przenosząc opóźnienie na kolejkę (3,319 s) i koniec PUT (2,022 s). Przejście z systemowego zapisu 1 MiB do 64 KiB sprawdza zmierzoną ścieżkę blokującą oraz różnicę względem wcześniejszego osobnego zapisu 64 KiB (290,107 MB/s). To hipoteza poprawki, nie dowód przyczyny wewnątrz Windows ani gwarancja 200 MB/s. Prosta rezerwacja alokacji została odrzucona: natywny test wykazał jej utratę po zamknięciu uchwytu między PUT; zmiana EOF fałszowałaby odzyskiwany prefiks. Szczegóły, narzut i granice wniosku są w docs/TESTY-ZASOBOW.md.

### D-186 · Niezaliczona D-185 i zakres dalszej decyzji (etap R9)
- **Decyzja:** Jedyna poprawka D-185 została wdrożona i sprawdzona, lecz jedyna seria trzech świeżych UPLOAD 1 GiB osiągnęła 130,434 / 120,794 / 125,648 MB/s. Wszystkie niezależne SHA-256 i długości są zgodne; R9/R pozostają otwarte, wersja 0.2.0 i wymaganie 200 MB/s bez zmian. Zgodnie z D-183 kończymy sesję bez dalszej drobnej optymalizacji. W docs/TESTY-ZASOBOW.md przedstawiamy do decyzji właściciela A: sesję zapisu pomiędzy PUT, utrzymany uchwyt/rezerwację bez zwiększania EOF i asynchroniczny most kolejek, szacunkowo 6–8 sesji po najwyżej 40 minut; B: formalny próg 100 MB/s w trzech nowych próbach, z 200 MB/s jako celem i pozostałymi gwarancjami zachowanymi, szacunkowo 2–3 sesje. Żaden wariant nie jest jeszcze zatwierdzony ani realizowany.
- **Dlaczego:** Potwierdzone blokujące kolejki i zapis nie zostały usunięte przez obieg buforów ani zaliczone przez wywołania 64 KiB. Dzisiejszy strumień trwa 8,232–8,889 s wobec wymaganych najwyżej 5,369 s; dalszy zakres dotyczy cyklu życia uchwytów i kontraktu magazynu, a nie kolejnego rozmiaru porcji. Zachowujemy testy prefiksu, restartu/wznowienia, granice odpowiedzi oraz trwałość i nie obniżamy samodzielnie wymagania właściciela. Inne warunki pomiaru nie pozwalają przypisać całego spadku względem bazy zmianie 64 KiB; skuteczność większej przebudowy pozostaje hipotezą wymagającą własnego testu i serii.

### D-187 · Sesja zapisu między PUT jako zakres R10 (etapy R9/R10)
- **Decyzja:** Na polecenie właściciela wybieramy okrojony wariant A z D-186 i dzielimy dotychczasowy R9 w docs/plans/LOOP-1.md. R9 zamykamy w zakresie diagnostyki szybkości; nowy R10 przejmuje szybkość z CI-ZASOBY-4, końcową kontrolę zasobów i zamknięcie kategorii R, w trzech częściach: sesja zapisu, weryfikacja, zamknięcie. Sesja zapisu utrzymuje uchwyt, pracownika, kontekst SHA-256 i trzy bufory 1 MiB pomiędzy PUT tego samego pliku. Koniec PUT jest barierą zamiast join. Sesję zamykają commit, cancel, przerwanie, błędy, pauza, zmiana folderu, rename, koniec połączenia, zamknięcie aplikacji i trzeci plik. Cofamy wywołania ≤64 KiB z D-185. Z wariantu A odrzucamy rezerwację alokacji i asynchroniczny most kolejek; direct I/O pozostaje poza zakresem. Jedyną poprawką zapasową jest SHA-256 równolegle z zapisem w sesji. Próbę rozpoczynamy dopiero przy średnim CPU poniżej 15% z 10 s, co najmniej 2 GB wolnego RAM i bez buildów/testów; rozpoczęta próba liczy się bez powtórek. Próg 200 MB/s, limit pamięci 50 MB, sync_all przed potwierdzeniem, rzeczywisty prefiks i niezależne SHA-256 pozostają obowiązkowe. Zastępuje to uchwyt i pracownika na czas jednego PUT z D-169 i D-178.
- **Dlaczego:** Samodzielny pomiar 1 GiB na tym komputerze (ring 0.17.14, release, ten sam SSD) dał: SHA-256 394,0–396,2 MB/s; zapis z SHA-256 na jednym uchwycie 288,7–289,2 MB/s dla wywołań 64 KiB i 325,5–346,9 MB/s dla 1 MiB, bez zapisu dłuższego niż 9 ms; ten sam zapis z zamknięciem i otwarciem pliku co 8 MiB 202,1–203,6 MB/s. Samo ponowne otwieranie zajęło 1,359–1,456 s, w seriach po 70–100 ms w okolicach 224, 560–700 i 850–990 MiB, zgodnych z klastrami zatrzymań D-183. Wcześniejsze rozdzielenie faz mierzyło zapis jednym ciągiem na jednym uchwycie i nie odtwarzało granic PUT. Rezerwacja nie jest potrzebna, bo na utrzymanym uchwycie nie było zatrzymań. Zapis niebuforowany osiągnął 224,4–274,9 MB/s, czyli fizyczną szybkość SSD z 4,4% wolnego miejsca, więc nie daje zapasu. Most asynchroniczny nie leży na ścieżce bramki. SHA-256 zajmuje połowę budżetu 5,369 s na 4 rdzeniach bez instrukcji SHA, a przed wcześniejszymi próbami obciążenie innych aplikacji sięgało 74%; warunki wstępne oddzielają je od wyniku Ciemni. Pomiar samodzielny nie zalicza CI-ZASOBY-4; szczegóły w docs/TESTY-ZASOBOW.md.

### D-188 · Zwalnianie ograniczonych sesji i własność połączenia (etap R10)
- **Decyzja:** Przy trzecim pliku zwalniamy bezczynną sesję o najmniejszym fileId; sesji trwającego PUT nie wypieramy. Serwer zapamiętuje ostatnie połączenie, które rozpoczęło poprawny PUT tego pliku; zamknięcie starszego połączenia po przejęciu nie zwalnia nowszej sesji. Oddzielne wewnętrzne hooki close_session/close_sessions zamykają zapis, a end_chunk jest barierą po zapisie i SHA-256. Offset i strażnik pozostają w magazynie; kontekst SHA-256 wraca od pracownika przy zamknięciu. Bez zmiany protokołu i nowych zależności.
- **Dlaczego:** D-187 wymaga limitu dwóch sesji bez timerów oraz zakończenia tylko sesji ostatniego piszącego połączenia. Deterministyczny wybór bezczynnego fileId nie potrzebuje zegara ani historii użycia, a osobne hooki rozróżniają poprawne zakończenie PUT od przerwania i końca sesji.

### D-189 · Końcowa pamięć bez ponawiania zaliczonej serii (etap R10)
- **Decyzja:** Część 3/3 zachowuje zaliczoną serię szybkości z części 2/3. Końcowy pomiar Transfer trwa 90 s z odczytem co 100 ms i obejmuje jeden świeży UPLOAD 1 GiB, niezależne SHA-256/długość oraz trwały odbiór. Transfer zaczyna się przy warunkach D-187, bez buildów/testów. Następnie ta sama sonda release z historią 100 000 odbiorów przechodzi pełny spoczynek 600 s, sparowana, z odbieraniem i zamkniętym parowaniem; kończy się normalnym stop. Nie uruchamiamy drugiej serii trzech prób ani poprawki zapasowej.
- **Dlaczego:** Część 2/3 zaliczyła wszystkie trzy próby, ale odczytany po nich szczyt procesu nie zastępuje pomiaru Transfer. Osobny transfer dostarcza brakujący pomiar pamięci i rozgrzewa ścieżki przed spoczynkiem, bez ponawiania bramki szybkości.

### D-190 · Diagnoza spoczynku, warunki ważności pomiaru i indeks odbiorów (etap R10)
- **Decyzja:** Na polecenie właściciela (2026-10-13) zapisujemy diagnozę przekroczenia CI-ZASOBY-1 i zmieniamy dalszy przebieg części 3/3. CI-ZASOBY-1 i pamięć Transfer mierzymy poza piaskownicą Codexa, jako konto właściciela na jego pulpicie, z obecną ikoną w zasobniku. Mierzymy drugie uruchomienie skopiowanej sondy; pierwsze, z argumentem `100000`, tylko tworzy historię i kończy się `--stop`. Mierzona sonda startuje z polityką procesu blokującą biblioteki spoza Microsoftu, a lista modułów trafia do raportu; obcy moduł unieważnia pomiar. Wydawana Ciemnia tej polityki nie dostaje. Jedyna poprawka kodu to wpis indeksu odbiorów najwyżej 8 B zamiast 16 B. Kandydatów nadal weryfikuje pełne SHA-256, a dziennik ponad zakres przesunięcia ma jawne, przetestowane zachowanie. Potem regresja, Transfer 90 s i Idle 600 s według D-189 i tych warunków. Limit 15 MB, metryka WorkingSet64 i CPU <0,1% pozostają bez zmian. Nie szukamy regresji w sesji zapisu i nie rozdzielamy pamięci przygotowania sondy. Nie przycinamy zestawu roboczego, nie usuwamy ani nie opóźniamy ikony i nie zamykamy aplikacji właściciela. Gdy spoczynek nadal przekroczy 15 MB, przygotowujemy raport do decyzji właściciela, bez kolejnych optymalizacji.
- **Dlaczego:** Ta sama sonda R10 po UPLOAD 1 GiB i 600 s spoczynku zmierzona w czterech warunkach: osobny pulpit, jak piaskownica R8: 14,541 MB; pulpit właściciela z nakładką RTSS i świeżą kopią EXE: 16,175 MB; bez nakładki: 15,925 MB; bez nakładki i bez świeżej kopii: 14,987 MB. Sonda R8 w warunkach R10 ma tyle samo pamięci, więc kod nie wprowadził regresji. Zaliczone spoczynki R8 działały jako konto piaskownicy, czyli bez ikony (około 1,16 MB bibliotek powłoki ładowanych przez Shell_NotifyIconW) i bez nakładki (około 0,5 MB). Wszystkie pomiary trafiały na pierwsze uruchomienie świeżej kopii EXE (około 0,75 MB). Wynik D zostawia tylko 12 736 B zapasu, a indeks 8 B oszczędza około 0,8 MB przy 100 000 odbiorów. Szczegóły w docs/TESTY-ZASOBOW.md.

### D-191 · Osiem bajtów indeksu i strumieniowy odczyt poza zakresem (etap R10)
- **Decyzja:** Indeks ma 32-bitowy klucz składany przez XOR ośmiu części SHA-256 oraz 32-bitowe przesunięcie, razem 8 B. Kandydat zawsze przechodzi pełne porównanie SHA-256. Początek wpisu do 4 294 967 295 B włącznie pozostaje w indeksie; pierwszy późniejszy wpis wyznacza 64-bitowy początek końcowej części czytanej strumieniowo przy wyszukiwaniu skrótu. Wszystkie kolejne wpisy są w niej uwzględniane, także po restarcie i dopisaniu; ponowienie pozostaje idempotentne. Format JSONL i protokół bez zmian, bez nowych zależności.
- **Dlaczego:** D-190 wymaga oszczędzenia 800 000 B przy 100 000 odbiorów oraz jawnego zachowania poza zakresem przesunięcia. Strumieniowy odczyt rzadko spotykanego końca dużej historii zachowuje odbiory bez narzucania nowego limitu ani większego indeksu; koszt to wolniejsze wyszukiwanie w tej części. Test granicy nie tworzy pliku 4 GiB, a test kolizji wykonuje ścieżkę końcową na rzeczywistym małym dzienniku.

### D-192 · Poprawki informacji i kliknięć po odbiorze (etap R11)
- **Decyzja:** Bezpośrednią uwagę właściciela do 0.3.0 realizujemy jako R11 przed B1. Etykieta menu i tytuł okna brzmią „O programie Ciemnia”. Licencje pozostają osadzone z THIRD_PARTY_NOTICES.md, lecz systemowy Rich Edit pokazuje nagłówki, pogrubienia i odnośniki; wiersze tabel stają się osobnymi wpisami zależności. Biblioteka Msftedit.dll jest składnikiem Windows, ładowanym dopiero przy otwarciu okna; nie dodajemy zależności Cargo ani timera w spoczynku.
- **Dlaczego:** Zwykły lewy klik był pomijany, mimo CI-ZASOBNIK-3; surowy Markdown w EDIT utrudniał czytanie licencji. Natywna kontrolka zachowuje zaznaczanie, kopiowanie, przewijanie i dostępność, a osobne wpisy mieszczą się także w węższym oknie. Uwaga właściciela zastępuje dotychczasową etykietę i kolejność kolejnej sesji.

### D-193 · Wydanie poprawkowe po odbiorze Ciemni (etap R11)
- **Decyzja:** R11 zamyka poprawki kategorii R wspólną wersją 0.3.1, kod Androida 301. Tabela pętli i changelog obejmują tę korektę; wersja po B pozostaje 0.4.0. Istniejący workflow wydaje parę APK/EXE po swoich kontrolach. Wydanie 0.3.0 pozostaje historyczne, a 0.3.1 aktualizuje je zwykłym mechanizmem Ciemni, zachowując ustawienia i parowanie.
- **Dlaczego:** Uruchomienie EXE z tym samym numerem nie nadpisuje instalacji (D-163), więc samo zbudowanie poprawionego 0.3.0 nie udostępniłoby właścicielowi zmian. Korekta patch odpowiada zakresowi dwóch zgłoszonych usterek i zachowuje wspólne wersjonowanie z D-008; nie wymaga nowej kategorii ani protokołu.

### D-194 · Dostarczenie odmowy magazynu przy ponownym PUT (poprawka CI R11)
- **Decyzja:** Każdy błąd begin_chunk korzysta z istniejącego odczytu i odrzucenia treści dla konfliktu przesunięcia (D-143). Pozostają limit 8 MiB, termin bezczynności 30 s, najwyżej dwa aktywne odbiory oraz natychmiastowe przerwanie przy pauzie lub utracie parowania. Odrzucone bajty nie trafiają do Storage; odpowiedź zachowuje pierwotny kod, klasę i sposób zamknięcia połączenia. Format protokołu i zależności nie zmieniają się. Poprawka CI trafia do main, bez ponownej publikacji wydania 0.3.1.
- **Dlaczego:** CI 38410774028 dla 095048a ujawniło Windows 10053 w incomplete_signature_has_no_receipt_and_failure_is_permanent. Ponowny PUT pliku odrzuconego przy commit dawał F3 przed odczytem treści; zerwanie TLS mogło zasłonić tę odpowiedź. Regresja z sygnałem begin_chunk i opóźnioną treścią odtworzyła dokładnie 10053 przed poprawką. Sprawdza F3 oraz C2/C3/C4/C6, Content-Length i chunked, brak zapisów i poprawny kod błędu; test przerwania obejmuje zarówno 409, jak i F3. Zgłoszenie właściciela dotyczy naprawy CI, więc nie przesuwamy istniejącego tagu ani artefaktów wydania.

### D-195 · Poprawki review i rzeczywistego prawego kliknięcia (etap R12)
- **Decyzja:** Bezpośrednie zgłoszenie właściciela z 2026-10-14 realizujemy jako R12 przed B1. Review jest materiałem do sprawdzenia; jego szkice i polecenia nie zastępują specyfikacji ani zasad repozytorium. Naprawiamy potwierdzone usterki, bez nowych zależności i zmiany protokołu. Wspólna wersja 0.3.2 umożliwi aktualizację z 0.3.1 zwykłym mechanizmem; istniejące wydania pozostają historyczne.
- **Dlaczego:** Poprzednia regresja sprawdzała WM_CONTEXTMENU, lecz pomijała WM_RBUTTONUP. Testy mają odtwarzać zgłoszone zdarzenie. Numer patch jest konieczny, ponieważ ta sama wersja nie zastępuje zainstalowanego EXE (D-163).

### D-196 · Trwałość mapy i kontrola folderów po review (etap R12)
- **Decyzja:** Znany album bez zmiany nazwy nie zapisuje JSON. Zmiana cofa tylko jeden wpis przy błędzie; nowy album rezerwuje folder przez create_dir przed trwałym zapisem i usuwa wyłącznie pusty własny folder przy niepowodzeniu. Najwyżej 10 000 kandydatów, potem istniejący E-C6. Nazwy porównujemy przez jednoznakowe wielkie litery Unicode, bez rozwijania ß do SS. Zachowujemy kontrolę dowiązań/punktów ponownej analizy oraz metadanych znanego folderu; plik pod jego nazwą daje E-C3. Jeśli zapis zmienionej nazwy zawiedzie po odtworzeniu folderu, usuwamy tylko odtworzony pusty folder, aby udane ponowienie zachowało zdarzenie.
- **Dlaczego:** Największy koszt był skutkiem zbędnego trwałego zapisu. Jego usunięcie nie uzasadnia osłabienia D-129. Porównanie jest przybliżeniem NTFS; rezerwacja nowych nazw na dysku rozstrzyga rzeczywistą kolizję. Awaria między rezerwacją a utrwaleniem może pozostawić pusty osierocony folder; zachowujemy ochronę obcych folderów i nie dodajemy znaczników odbudowy mapy.

### D-197 · Zastrzeżone nazwy Windows i wynik weryfikacji ścieżek (etap R12)
- **Decyzja:** Rozszerzamy sanitizer plików i albumów o COM/LPT z cyframi ¹/²/³; album równoważny folderowi danych otrzymuje _. Jedno porównanie Unicode obsługuje sanitizer, mapę i zmianę nazwy. Mapa przy starcie odrzuca również nazwy, które nie przechodzą oczyszczania bez zmian. COM0/LPT0 zachowujemy: Microsoft i decyzja D-054/specyfikacja zastrzegają COM1–9/LPT1–9, a review błędnie rozszerzyło ten zakres. Ścieżek nie przebudowujemy: natywny test potwierdził normalizację / przez PathBuf::join z kanonicznym prefiksem Windows oraz poprawny zapis, restart, obecność i deduplikację obu układów dat.
- **Dlaczego:** Test przed poprawką wykazał nieoczyszczone COM¹; dokumentacja Microsoftu potwierdza te zastrzeżone cyfry. Przypadek LAY-10 zakładał przekazanie surowego napisu do Win32, lecz istniejący kod używa PathBuf i przechodzi test. Zachowujemy sprawdzone zachowania, zamiast wdrażać niepotwierdzoną hipotezę z review.

### D-198 · Review wątku sieciowego Ciemni (poprawka R12)
- **Decyzja:** Polecenie właściciela z 2026-10-14 (pełne review `server/runtime.rs`) realizujemy jako poprawkę R12, bez zmiany protokołu i wersji. Zgłoszona awaria nasłuchu czeka na jawne ponowienie i nie powoduje błędu poleceń, które jej nie ponawiają: anulowanie parowania kończy się sukcesem, a stan błędu pozostaje. Gdy po rozpoczęciu parowania nie ma nasłuchu, polecenie zwraca E-X1 i anuluje kod, zamiast panikować w wątku sieciowym. Warunek nasłuchu i zamykanie sesji zapisu są wspólnymi funkcjami, a polecenia osobną funkcją formatowaną przez rustfmt. Krok CI z test-faults uruchamia cały `tests/server.rs`.
- **Dlaczego:** Nowe testy odtworzyły oba przypadki przed poprawką: E-X1 przy zamykaniu okna QR po błędzie mDNS przy sparowanym urządzeniu (Ciemnia pokazywała wtedy zbędny komunikat) oraz panikę `expect("pairing listener")` przy kodzie wygasłym przed nasłuchem, możliwą tylko z test-faults. W release `panic = "abort"`, więc taka panika zamknęłaby całą Ciemnię. Hipotezy o przejściowym błędzie `accept` nie wdrażamy: próba na Windows przyjęła bez błędu połączenie zresetowane przed `accept`.

### D-199 · Budzenie pętli po zdarzeniach ikony z Eksploratora (etap R13)
- **Decyzja:** Zgłoszenie właściciela z 2026-10-14 realizujemy jako R13 przed B1. Każde zdarzenie ikony, które zapisuje akcję (prawy klik, klawiatura, dwuklik, nieudane ustawienie timera), wysyła do okna zasobnika istniejący komunikat budzenia, aby GetMessageW oddało sterowanie pętli Runtime. Po zamknięciu modalnego menu odrzucamy prośby o menu zgłoszone w jego trakcie, w tym WM_CONTEXTMENU po WM_RBUTTONUP i oczekujący termin lewego kliku; dwuklik i akcje powiadomień zostają. Obsługę WM_RBUTTONUP, WM_CONTEXTMENU i NIN_KEYSELECT oraz menu po terminie dwukliku dla LPM zachowujemy (CI-ZASOBNIK-3). Wspólna wersja 0.3.3 (D-163).
- **Dlaczego:** Sonda na Windows 10 wykazała, że Eksplorator dostarcza zdarzenia ikony przez SendNotifyMessage (InSendMessageEx = ISMEX_NOTIFY). GetMessageW obsługuje takie komunikaty wewnątrz i nie zwraca, więc Runtime nie widział PPM, klawiatury ani dwukliku do czasu niezwiązanego komunikatu; LPM działał tylko dzięki WM_TIMER. Regresje R11 i R12 wysyłały SendMessageW z tego samego wątku i czytały akcję z pominięciem pętli, dlatego przechodziły mimo błędu. Prawdziwa pętla Runtime z dostarczaniem jak w Eksploratorze: przed poprawką PPM i klawiatura bez menu, LPM po 530 ms; po poprawce menu po 6–27 ms. Bez odrzucania menu otwierało się ponownie, gdy WM_CONTEXTMENU przyszło przy otwartym menu.

### D-200 · Powtarzalny zestaw demonstracyjny (etap B1)
- **Decyzja:** demo-media tworzy 87 prawidłowych plików i manifest ze stabilnymi identyfikatorami, oczekiwanymi metadanymi, względnymi ścieżkami i SHA-256. Używa image 0.25.10 tylko z JPEG/PNG/WebP/GIF/BMP oraz istniejących serde 1.0.229, serde_json 1.0.151 i ring 0.17.14. Dwa małe wzorce MP4/WebM są odtwarzane skryptem przez zainstalowany FFmpeg N-111584-ga4e616824b-20230722; generator działa bez tego narzędzia. Folder gry ma 64 małe obrazy PNG/WebP bez EXIF, z bokami będącymi potęgami dwójki i nazwami szesnastkowymi. Test późniejszego etapu podstawia kategorię GAME aplikacji, bo sam plik nie deklaruje jej w Androidzie. Katalog docelowy musi być nowy; nie ma przełącznika nadpisania. Nie obejmujemy wszystkich formatów transferu: KL-TEST-4 wymaga różnych formatów, a sygnatury pełnej listy pozostają w testach R1.
- **Dlaczego:** Testy B/E/H potrzebują dekodowalnych plików i znanej prawdy o danych, nie samych sygnatur używanych przez protokół. Algorytmiczne obrazy i wzorce lavfi są niezależne od prywatnej galerii. Małe osadzone filmy pozwalają CI działać offline i bez instalowania FFmpeg; odmowa nadpisania chroni cudze pliki.

### D-201 · Izolowane źródło 10 000 elementów (etap B1)
- **Decyzja:** Syntetyczny katalog jest leniwą, niezmienną listą 10 000 stabilnych rekordów: 9000 zdjęć i 1000 filmów, różne wymiary i daty, osobne ścieżki i URI. Źródło w core:media tworzy prywatne pliki na Dispatchers.IO, z 64 algorytmicznych wzorców PNG i dwóch filmów demo-media. Każdy element ma własny plik, aby URI pamięci podręcznej miniatur nie sprowadziły pomiaru do 66 pozycji. Warianty benchmarkRelease i nonMinifiedRelease przygotowują źródło przy starcie i wystawiają je jako StateFlow; zwykły release nie kompiluje źródła ani nie pakuje wzorców. Debug zawiera źródło wyłącznie dla instrumentacji, bez automatycznego przygotowania. Czysty katalog kompiluje się także w testach JVM core:model, bez zależności tego modułu od Androida. Ponowne przygotowanie zachowuje gotowe pliki; atomowa publikacja i Mutex chronią przerwanie i równoległe starty. Używamy już przypiętych coroutines 1.10.2, bez nowej zależności. Podłączenie do właściwego indeksu i siatki należy do B4/C3, a pomiary do C/D.
- **Dlaczego:** KL-WYDAJNOSC-2 wymaga izolacji od galerii właściciela i 10 000 elementów. Osobne pliki mają realistyczną liczbę kluczy pamięci podręcznej przy ograniczonym koszcie generowania i dysku. B1 zapewnia dane przed modelem Room z B2; nie tworzy drugiego produkcyjnego źródła prawdy ani ekranu przed C1.

### D-202 · Potwierdzone ustawienia MIUI i kontrola telefonu (uzupełnienie B1)
- **Decyzja:** Właściciel potwierdził, że Debugowanie USB, Instaluj przez USB i Debugowanie USB (ustawienia zabezpieczeń) były już włączone. Nie utożsamiamy INSTALL_FAILED_USER_RESTRICTED z wyłączonymi opcjami: przyczyna poprzedniej odmowy Gradle nie została ustalona. Instalacja obu APK przez adb --no-streaming działa. tools/test-android-device.ps1 instaluje osobne pakiety debug/test, uruchamia cały zestaw instrumentacyjny i podczas oczekiwania PlatformSmokeTest otwiera MainActivity przez am start z dokładnym MAIN/LAUNCHER/FLAG_ACTIVITY_NEW_TASK/FLAG_ACTIVITY_CLEAR_TASK; ActivityScenario i wszystkie asercje zostają. Nie zmieniamy ustawień telefonu ani aplikacji release. Test źródła porównuje kanoniczne ścieżki po obu stronach URI, bo /data/user/0 i /data/data są aliasami. Wzorzec MP4 ma ton 1,8 s przy obrazie 2 s, aby dopełnienie AAC nie wydłużało odczytu Androida do 2023 ms; asercja długości pozostaje dokładna. Cztery testy przeszły, w tym 10 000 prywatnych plików/URI i dekodowanie 66 wzorców.
- **Dlaczego:** Sam kod odmowy instalacji nie dowodzi stanu przełączników. Ręczna instalacja usunęła blokadę bez ingerencji w ustawienia. Na referencji startActivitySync czekało na aktywność; jawne uruchomienie identycznej intencji pozwala rzeczywistym testom ekranu zakończyć się. Weryfikacja urządzeniowa wykazała zbyt ścisłe porównanie napisów ścieżek i różnicę czasu filmu względem FFprobe, dlatego poprawiamy dane i tożsamość ścieżki, zachowując kontrolę dekodowania oraz pełne asercje.

### D-203 · Schemat indeksu od wersji 1 (etap B2)
- **Decyzja:** core:data używa Room 2.8.5 z kompilatorem i eksportem schematu przez wtyczkę Room oraz KSP 2.3.10. Schemat 1 obejmuje kopię roboczą, stan generacji na wolumen i własne metadane z KL-INDEKS-1. Identyfikator Kliszy jest niezależny od pary wolumen/MediaStore; prywatne elementy i kosz mogą nie mieć identyfikatora MediaStore. Powiązania własnych metadanych mają RESTRICT, a aktualizacje używają UPSERT zamiast REPLACE. Schemat JSON trafia do Gita; kolejne wersje wymagają migracji od 1. Pierwsza baza nie ma wcześniejszej wersji do migracji ani sztucznego kroku 1→2. Nie włączamy migracji destrukcyjnej. Testy na SQLite telefonu sprawdzają schemat 1, ponowne otwarcie i zachowanie danych przy braku migracji.
- **Dlaczego:** Stała tożsamość zachowuje ulubione, kolejkę i odbiory podczas przenosin. ID MediaStore mogą się powtarzać na różnych wolumenach, a pliki z .nomedia nie są w nim widoczne. Osobne tabele metadanych chronią je przed odświeżeniem kopii roboczej. Eksport i odmowa otwarcia nieobsługiwanej wersji ustanawiają bezpieczną bazę przyszłych migracji. Wersje bibliotek i narzędzia przypięto w katalogu Gradle, licencje w THIRD_PARTY_NOTICES.md; Room korzysta z systemowego SQLite, bez nowego silnika.

### D-204 · Konflikty tożsamości i serializacja testów migracji (etap B2)
- **Decyzja:** W tabelach z unikalnym kluczem innym niż główny zapis jest transakcją UPDATE po stałym ID, a przy braku wpisu INSERT z ABORT. Pozostałe tabele używają Room Upsert. Aplikacja wyrównuje istniejący kotlinx.serialization-core do 1.8.1 przez constraint przypięty w katalogu wersji; ta sama wersja JSON jest przechodnią zależnością testów migracji. Licencje uzupełniono.
- **Dlaczego:** Telefon odtworzył ciche pominięcie konfliktu MediaStore przez Room Upsert; nie jest to udany zapis. Transakcja odrzuca konflikt i cofa całą listę. Drugi test wykrył AbstractMethodError w FieldBundle testów migracji: AGP wyrównał ich runtime do 1.7.3 z aplikacji, mimo wymagania 1.8.1 przez Room. Podniesienie istniejącej zależności w obu zestawach zachowuje prawdziwą walidację eksportu zamiast jej pomijania.

### D-205 · Ustawienia DataStore i czas życia danych (etap B2)
- **Decyzja:** DataStore Preferences 1.2.1 przechowuje niezmienne AppSettings z wartościami domyślnymi KL-USTAWIENIA-1 oraz flagą zakończenia pierwszego uruchomienia dla B3. Wartości wyliczeń zapisujemy nazwami; retencja null oznacza „Nigdy” i ma zapis 0. Brakujące, nieznane lub nieprawidłowe pojedyncze wartości dostają własny domyślny odpowiednik; błąd odczytu albo uszkodzony plik jest zgłaszany, bez automatycznego kasowania. Aktualizacja przyjmuje zmianę bieżącego stanu wewnątrz atomowego edit i zachowuje nieznane klucze. KliszaApplication posiada leniwe instancje indeksu i ustawień; delegat DataStore jest wspólny dla procesu. Bez biblioteki DI i dodatkowego serializatora. Kanały powiadomień pozostają ustawieniami Androida.
- **Dlaczego:** Ustawienia nie są metadanymi MediaStore i nie wymagają transakcji Room. Atomowa zmiana chroni równoczesne zapisy przyszłych ekranów, a odczyt pojedynczych kluczy pozwala rozszerzać preferencje bez utraty pozostałych. Zgłaszanie uszkodzenia nie maskuje problemu fałszywym pierwszym uruchomieniem. Leniwe zależności nie otwierają bazy ani nie indeksują galerii przy pustym ekranie A2; kolejne etapy otrzymają te same instancje przez konstruktory (D-113).

### D-206 · Odczyt uprawnień i potwierdzenia MIUI (etap B3)
- **Decyzja:** Odczyt zdjęć i filmów wymaga obu uprawnień, także gdy system udzieli tylko częściowego dostępu. Dostępy specjalne sprawdzamy przez Environment.isExternalStorageManager i MediaStore.canManageMedia, ponownie po powrocie do aplikacji. Obecność com.miui.securitycenter włącza krok MIUI. Autostart, bateria „Bez ograniczeń” i powiadomienia wyskakujące mają osobne, jawne potwierdzenia użytkownika w DataStore; otwarcie panelu niczego nie potwierdza. Każda niedostępna lub niedozwolona intencja ma próbę otwarcia szczegółów aplikacji. Powiadomienia i kamera są deklarowane, ale nigdy żądane przez pierwszy start. Bez nowych zależności.
- **Dlaczego:** MIUI nie udostępnia publicznego API odczytu wszystkich trzech ustawień. Potwierdzenie opisane jako ręczne nie udaje kontroli systemowej, a ponowne sprawdzenie pozwala je cofnąć. Publiczne API Androida i odmowa przejścia bez pełnego dostępu zabezpieczają również ponowny start po odebraniu uprawnienia.

### D-207 · Granica pierwszego startu przed synchronizacją i nawigacją (etap B3)
- **Decyzja:** B3 udostępnia kroki 1–6 i 8 oraz ponowne otwarcie przez Ustawienia → System. Stan i bieżący krok należą do ViewModel/StateFlow i SavedStateHandle; błąd odczytu lub zapisu ustawień pozostaje widoczny. Odebranie dostępu do zdjęć albo filmów ponownie blokuje wejście do Zdjęć. Gotowe przyjmuje InitialIndexState: nieuruchomiony, postęp bez znanej liczby, postęp z liczbą, wynik i błąd. B4 podłączy rzeczywistą synchronizację; do tego czasu ekran nie pokazuje fikcyjnego postępu ani liczby i pozwala zakończyć sprawdzanie uprawnień. Zdjęcia mają wyłącznie stan pusty i dostęp do Ustawień; siatka/nawigacja powstaną w C2/C3, a krok własnych folderów w B5. Użyte tokeny pierwszego startu powstają już teraz, pełny system projektowy nadal należy do C1.
- **Dlaczego:** Plan ustawia B3 przed pierwszą synchronizacją B4, klasyfikacją B5 i ekranami C. Testowana prezentacja wszystkich stanów pozwala następnemu etapowi dostarczyć rzeczywisty wynik, bez drugiego skanera i bez pozorowania przygotowania galerii. Przejściowy ekran Ustawień zapewnia działające wymaganie KL-START-5 bez przycisków do nieistniejących funkcji.

### D-208 · Jawne rozróżnienie wybranych zdjęć od pełnego dostępu (etap B3)
- **Decyzja:** Od API 34 żądanie zdjęć i filmów obejmuje także READ_MEDIA_VISUAL_USER_SELECTED; na API 33 pozostaje dotychczasowa para. Ten dostęp jest deklarowany w manifeście, lecz nie spełnia obowiązkowego kroku: nadal wymagane są pełne READ_MEDIA_IMAGES i READ_MEDIA_VIDEO. Test adaptera sprawdza gałęzie 33/34/37 i wykluczenie kamery/powiadomień. Weryfikacja rzeczywistego dialogu Androida 14+ pozostaje w odbiorze właściciela, bo referencja ma Androida 13.
- **Dlaczego:** Lint wskazał tryb zgodności Androida 14, w którym wybór części zdjęć tymczasowo zgłasza pełne uprawnienia podczas sesji. Jawna deklaracja i żądanie wyłączają ten tryb i pozwalają rzetelnie egzekwować KL-START-1, zgodnie z dokumentacją platformy.

### D-209 · Przyrostowe metadane i wykrywanie braków (etap B4)
- **Decyzja:** Odczytujemy metadane tylko z generacjami większymi od zatwierdzonej i nie większymi od generacji odczytanej przed przebiegiem. Pierwszy odczyt zapisuje porcje po 256 elementów, widoczne od razu przez Flow Room. Osobne lekkie zapytanie wyłącznie o ID wykrywa usunięcia, także podczas nieobecności procesu; nie czyta metadanych ani plików. Braki ustawiają isMissing, bez usuwania plików i własnych metadanych. Generacja jest zatwierdzana razem z brakami dopiero po sukcesie; -1 oznacza niezakończony pierwszy odczyt, z zapamiętaną wersją MediaStore. Zmiana wersji odłącza stare ID MediaStore i oznacza stare rekordy jako brakujące; nowe rekordy nie dziedziczą ulubionych lub odbiorów po ponownie użytym numerze. Zwykłe przeniesienie zachowuje ID Kliszy. Nie dodajemy zależności.
- **Dlaczego:** Android 13 nie udostępnia dziennika usuniętych rekordów, a same GENERATION_MODIFIED i obserwator nie odtworzą usunięć po zamknięciu procesu. Porównanie samych ID jest liniowe w liczbie elementów, lecz zachowuje zakaz ponownego pełnego odczytu metadanych z KL-INDEKS-3. [MediaStore](https://developer.android.com/reference/android/provider/MediaStore) wymaga sprawdzenia wersji przed porównaniem generacji. Zapis wersji przed pierwszą porcją chroni także reset podczas przerwanego indeksowania; nie zgadujemy tożsamości pliku po nazwie. Siatka i arkusze w C/E skorzystają z reaktywnych zapytań, zgodnie z granicą D-207.

### D-210 · Obserwacja w cyklu życia i izolowany indeks benchmark (etap B4)
- **Decyzja:** Obserwator rejestruje się przed sygnałem startowym, scala zdarzenia z odczekaniem 300 ms i działa w cyklu STARTED aktywności. Zatrzymanie lub odebranie pełnego dostępu anuluje pracę; powrót uzgadnia zmiany od trwałego punktu. Mutex szereguje przebiegi, a zdarzenie podczas przebiegu pozostaje do następnego. Odczyt zdjęć/filmów jest sprawdzany także przed porcjami i zatwierdzeniem braków. Odłączony wolumen staje się brakujący, bez kasowania danych; ponowne podłączenie odtwarza widoczność przez ID, bez pełnego odczytu metadanych. Gotowe wymaga rzeczywistego Ready i ma ponowienie błędu; przejściowe Zdjęcia pokazują licznik z Room. Benchmark ma osobny adapter 10 000 syntetycznych rekordów i nigdy nie pyta MediaStore. Pełna siatka nadal należy do C3, klasy i reguły albumów do B5, a daty i wzbogacanie do B6.
- **Dlaczego:** Rejestracja przed pierwszym odczytem nie gubi zmian w trakcie skanu. Poza widoczną aplikacją nie ma obserwatora ani okresowego odpytywania; generacje i porównanie ID nadrabiają przerwę. Reaktywne zapytania listy, liczników i okładek pozwalają przyszłym ekranom wyświetlać dane Room niezależnie od synchronizacji. Testy wykonują zmiany tylko na własnych URI utworzonych z demo-media; ich usuwanie symuluje zewnętrzną aplikację, bez produkcyjnej ścieżki usuwania i bez naruszania DeleteCoordinator.

### D-211 · Klasy folderów i bezpieczny odczyt właściciela (etap B5)
- **Decyzja:** SYSTEM jest dokładną listą ośmiu ścieżek KL-ALBUM-2; APP obejmuje całe segmenty Android/media/pakiet oraz Instagram/Messenger/Twitter z podfolderami. Poza nimi jawne OWN wygrywa z heurystyką. APP wymaga ponad połowy wszystkich bieżących elementów od jednego pakietu spoza jawnej listy Kliszy, galerii i menedżerów plików; brak właściciela liczy się do mianownika. Listy są w FolderPolicy, bez nowej zależności. Reguły operacji D-032 są wspólnym modelem dla przyszłych ekranów E/F.
- **Dlaczego:** Remis lub brak informacji nie uzasadnia ochrony folderu jako APP. [OWNER_PACKAGE_NAME](https://developer.android.com/reference/android/provider/MediaStore.MediaColumns#OWNER_PACKAGE_NAME) bywa pusty, a od Androida 14 podlega widoczności pakietów. Dlatego od API 34 właściciele są pobierani osobno dla ID bieżącej porcji: ograniczenie ich widoczności nie może usunąć elementów z głównego odczytu. Schemat 2 dodaje ownerPackageName; migracja 1→2 zachowuje dane i jednorazowo ustawia generację -1 dla uzupełnienia nowego pola, potem wraca synchronizacja przyrostowa.

### D-212 · Zniknięcie folderu i koniec retencji ustawień (etap B5)
- **Decyzja:** Brak elementów nie oznacza braku fizycznego folderu. Z pełnym dostępem do plików sprawdzamy sam katalog na właściwym wolumenie, bez skanowania zawartości; brak dostępu lub błąd daje stan nieznany i nie rozpoczyna retencji. Odłączenie wolumenu oznacza brak. Powrót tej samej ścieżki na tym samym wolumenie przed 90 dniami zachowuje ustawienia i albumId; po 90 dniach resetuje ustawienia albumu i jego reguły ukrycia. Minimalny wpis i albumId pozostają, żeby nie usuwać metadanych elementów, kosza, ulubionych ani odbiorów. Własne przeniesienie/zmiana nazwy użyje transakcyjnego relocateAlbum po udanej operacji plikowej w E; metoda aktualizuje ten sam wpis i ścieżki elementów, odrzucając konflikt.
- **Dlaczego:** Opcjonalne MANAGE_EXTERNAL_STORAGE nie pozwala rzetelnie stwierdzić braku folderu przy samej pustej odpowiedzi MediaStore. Ostrożne zachowanie może wydłużyć retencję, ale nie gubi ustawień pustego lub niedostępnego albumu. Pozostawienie minimalnej tożsamości po retencji chroni istniejące powiązania RESTRICT; nie odtwarza wygasłych ustawień ani nie usuwa plików.

### D-213 · Wybór folderów przed Gotowe i ponownie w Ustawieniach (etap B5)
- **Decyzja:** Krok CLAIM_FOLDERS jest opcjonalnym siódmym krokiem, a na urządzeniach bez MIUI szóstym. Pokazuje nieukryte UNKNOWN z bieżącymi elementami, licznikiem, ścieżką i bezpieczną okładką; zapis wielu oznaczeń wymaga jednego krótkiego ostrzeżenia. W Ustawieniach → Widoczność ten sam ekran pokazuje też OWN z menu „Cofnij oznaczenie”. Właściwy ekran Albumów i jego pozostałe akcje nadal powstają w C/E. SavedStateHandle zachowuje zaznaczenie, odświeżenie usuwa nieaktualne wybory, a transakcja ponownie sprawdza wszystkie klasy. Pomiń niczego nie zapisuje. Do zatwierdzenia czekamy na rzeczywiste Ready; błąd ma ponowienie, pominięcie pozostaje dostępne.
- **Dlaczego:** D-107 wymaga hurtowego wyboru już przed wejściem do Zdjęć. Udostępnienie cofnięcia w menu albumu na ekranie ustawień spełnia KL-ALBUM-4 przed nawigacją C2 i rozbudowanymi menu E. Okładki ładuje systemowy loadThumbnail na Dispatchers.IO z anulowaniem, tylko dla widocznego elementu spoza Prywatnych i Kosza; pełny pipeline ThumbHash/miniatur pozostaje w B6/C3. Nie dochodzi biblioteka. Doprecyzowanie D-212: przy pierwszym uzgodnieniu po 90 dniach resetujemy ustawienia także nieobecnego folderu, pozostawiając jego datę braku oraz minimalną tożsamość.

### D-214 · Precyzja dat i niejednoznaczny czas lokalny (etap B6 · część 1/3)
- **Decyzja:** DatePolicy oraz parsery nazw i surowych pól EXIF są czystym Kotlinem, z jawnym zegarem i strefą. Dolna granica KL-DANE-2 to początek 1990-01-02 w tej strefie; górna to teraz +24 godziny, obie włącznie. Brak wiarygodnej daty daje takenAt = null i isSuspiciousDate = true. Data WhatsAppa to lokalne południe i hasTime = false. EXIF z poprawnym przesunięciem respektuje je; bez przesunięcia wybieramy pierwsze wystąpienie powtórzonej godziny, a czas z luki wiosennej odrzucamy. Nieprawidłowe przesunięcie odrzuca EXIF; uszkodzony ułamek pomijamy, poprawny dopełniamy lub obcinamy do milisekund.
- **Decyzja:** Dla zrzutu zachowujemy sekundę UTC z MediaStore i uzupełniamy milisekundy z nazwy tylko wtedy, gdy MediaStore podał pełną sekundę. Własne milisekundy MediaStore pozostają. Pakiet z nazwy spełnia D-030; wadliwy pakiet nie blokuje odczytu poprawnej daty ani rozpoznania zrzutu. Wzorzec Screenrecorder pozostaje zgodny ze specyfikacją i oczekuje na prawdziwą nazwę do odbioru. Nie dodajemy zależności. Fizyczny odczyt EXIF podłączy kolejka w części 3/3.
- **Dlaczego:** Sam czas lokalny nie pozwala odzyskać drugiego wystąpienia godziny 25.10.2026; UTC z MediaStore i jawny offset EXIF to zachowują. Ciche przesunięcie nieistniejącej godziny lub nadpisanie prawdziwych milisekund wymyślałoby datę. Oddzielenie interpretacji od I/O pozwala przetestować całą politykę już w części 1/3, zanim powstanie kolejka wzbogacania.

### D-215 · Utrwalenie nieznanej godziny i przeliczenie indeksu (etap B6 · część 1/3)
- **Decyzja:** Schemat 3 dodaje takenAtHasTime. Migracja 2→3 przelicza wszystkie zapisane wiersze przez DatePolicy, korzystając tylko z obecnych pól i nazw w bazie; zachowuje generacje, ID i własne metadane, bez pełnego skanu MediaStore ani plików. Synchronizacja stosuje tę samą politykę już przed wzbogacaniem i zapisuje także surową datę z nazwy. Zmieniona generacja odrzuca stary EXIF i pozostałe wyniki wzbogacania; niezmieniona go zachowuje. takenAt = null pozostaje końcem malejącej listy dat w SQLite.
- **Dlaczego:** Znacznik nieznanej godziny musi przetrwać ponowne otwarcie bazy, aby Szczegóły nie pokazywały południa WhatsAppa jako prawdziwej godziny. Samo zastosowanie reguły do nowych zmian pozostawiłoby stare, podejrzane daty w istniejącym indeksie. Jednorazowe przeliczenie zapisanych metadanych naprawia to bez odstępstwa od synchronizacji przyrostowej.

### D-216 · Anulowanie gotowego okna w teście Windows (regresja B6 · część 1/3)
- **Decyzja:** Naprawiamy małą usterkę starego testu wyboru folderu ujawnioną przez pełną regresję: callback zachowuje timer, gdy IFileDialog.Close zwraca błąd, i usuwa go dopiero po skutecznym anulowaniu lub braku aktywnego dialogu. Test celowo wywołuje callback jeszcze przed Show, a następnie nadal wymaga rzeczywistego anulowania okna i wyniku None. Nie zmieniamy produkcyjnego okna ani jego asercji.
- **Dlaczego:** Pełny zestaw zatrzymywał się w cancelling_the_real_folder_dialog_returns_no_path: pierwsza próba zamknięcia mogła przypaść podczas inicjalizacji powłoki, a jednorazowo wyłączony timer pozostawiał otwarte okno bez następnej próby. [Kontrakt IFileDialog.Close](https://learn.microsoft.com/en-us/windows/win32/api/shobjidl_core/nf-shobjidl_core-ifiledialog-close) dopuszcza wywołanie podczas otwartego dialogu i zwraca HRESULT powodzenia albo błędu. Wymuszona wczesna próba po poprawce kończy test poprawnie w 0,65 s. Testy Windows wymagają dostępu do rejestru i własnego katalogu tymczasowego poza repozytorium; pod obciążeniem buildu Androida wystąpił także timeout instalacji, którego pojedyncze sprawdzenie po buildzie nie odtworzyło.

### D-217 · Rozpoznanie rodzin formatów i źródła bez rozszerzenia (etap B6 · część 2/3)
- **Decyzja:** FormatDetector czyta sygnatury PROTOCOL 8 strumieniowo, bez rozszerzenia ani deklarowanego MIME. DNG/TIFF zapisuje jako TIFF, HEIC/HEIF jako HEIF, bo tabela nie rozróżnia ich samą sygnaturą. W ftyp marka AVIF wygrywa z ogólną HEIF, a marki obrazów z ogólną MP4; marki zgodne są czytane tylko w zadeklarowanym boxie, także 64-bitowym lub do końca. MKV/WebM rozstrzyga pojedynczy DocType wewnątrz nagłówka EBML. Nieznana lub ucięta sygnatura pozostaje nieznana. Dla zrzutu źródłem jest wyłącznie poprawny pakiet z nazwy; nie zastępujemy go właścicielem aplikacji wykonującej zrzut.
- **Dlaczego:** Wspólna sygnatura nie uzasadnia zgadywania podtypu z rozszerzenia. AVIF może mieć główną markę mif1 i zgodną avif. Model MediaDimensions zachowuje surowe wymiary i pole Long, osobno wylicza wymiary po obrocie, a nagłówkiem uzupełnia tylko niepełną parę. Parsery pozostają czystym Kotlinem i mają testy niezależne od Androida; protokół i kod Ciemni nie zmieniają się.

### D-218 · Odczyt metadanych i referencyjny ThumbHash (etap B6 · część 2/3)
- **Decyzja:** core:media używa AndroidX ExifInterface 1.4.2 (Apache-2.0) do orientacji obrazów i systemowego MediaMetadataRetriever do wymiarów/rotacji filmów. BitmapFactory z inJustDecodeBounds pobiera wymiary bez pełnego dekodowania. Podgląd obrazu jest próbkowany do najwyżej około 200 px i skalowany do 100 px; klatka filmu powstaje przez getScaledFrameAtTime. ThumbHash to referencyjny kod Java Evana Wallace'a z rewizji a652ce6ed691242f459f468f0a8756cda3b90a82 (MIT), z krótszymi komentarzami i niezmienionym algorytmem. Wrapper kontroluje wejścia i długość hasha przed dekodowaniem. Wersje przypięto w libs.versions.toml, a licencje zapisano w THIRD_PARTY_NOTICES.md i zasobach APK.
- **Dlaczego:** [ExifInterface](https://developer.android.com/jetpack/androidx/releases/exifinterface) odczytuje orientację także w formatach nowszych niż JPEG, a [BitmapFactory.Options](https://developer.android.com/reference/android/graphics/BitmapFactory.Options) pozwala pobrać wymiary bez alokacji pełnego obrazu. Referencja [ThumbHash](https://github.com/evanw/thumbhash/tree/a652ce6ed691242f459f468f0a8756cda3b90a82) zapewnia zgodny około 25-bajtowy zapis z alfą i proporcjami. Kodowanie porównujemy bajtowo z niezmienioną referencją Java, dekodowanie także z niezależnymi wektorami i pikselami JavaScript autora; float Javy i double JavaScript dają różne kwantyzacje blisko granic. Nie dodajemy biblioteki pełnego odtwarzania ani pomiaru płynności; odczyt dat EXIF i harmonogram pozostają w części 3/3.

### D-219 · Trwałe źródła i zapis wyniku dla tej samej wersji pliku (etap B6 · część 2/3)
- **Decyzja:** AndroidSourceApps odczytuje nazwę i ikonę pakietu, zapisując PNG 64×64 w istniejącej tabeli source_apps. Włączamy QUERY_ALL_PACKAGES zgodnie z D-023, aby źródło bez aktywności uruchamianej z pulpitu również było widoczne. Nazwy specjalne i awaryjna tabela znanych pakietów pochodzą ze strings.xml. SourceAppRepository szereguje pobrania; zwykły odczyt korzysta z trwałej pamięci. Jawne odświeżenie zastępuje wpis tylko po znalezieniu zainstalowanej aplikacji, a brak aplikacji zachowuje dawną nazwę i ikonę. Bez dawnego wpisu nieznany pakiet jest etykietą awaryjną bez wymyślonej ikony. Synchronizacja zapisuje źródło i jego pamięć przed publikacją porcji.
- **Decyzja:** MediaEnrichment łączy czytnik i transakcyjny MediaEnrichmentStore. Wynik zostaje zapisany tylko przy zgodnej tożsamości, ścieżce, generacji, czasie modyfikacji, rozmiarze i właścicielu pliku. Brakujące, Prywatne i Kosz są pomijane. Zachowujemy znane wymiary, uzupełniamy niepełną parę, aktualizujemy obrót i podgląd; daty oraz własne metadane nie zmieniają się. Zwykła synchronizacja zachowuje te wyniki dla tej samej generacji. enrichmentVersion pozostaje 0 do ukończenia całego przebiegu z części 3/3; harmonogram ani masowy odczyt plików jeszcze nie startują.
- **Dlaczego:** [Widoczność pakietów Androida](https://developer.android.com/training/package-visibility/declaring#all-apps) obejmuje także getApplicationInfo. Trwały wpis spełnia D-030 po odinstalowaniu, a kontrola wersji pliku chroni przed zapisem spóźnionego I/O po zmianie MediaStore lub przeniesieniu. Wykorzystanie istniejącego schematu 3 zachowuje migracje i generacje bez nowego pełnego skanu; C3/D3 dodadzą użycie podglądów oraz prezentację formatu i źródła w interfejsie. QueryAllPackagesPermission ma wyjątek lint wyłącznie na tej deklaracji z uzasadnieniem: dowolny pakiet pochodzi z nazwy pliku lub MediaStore, a D-023 wymaga jego odczytu w aplikacji dystrybuowanej poza Play. Pozostałe reguły lint pozostają włączone.

### D-220 · Pełny wynik wzbogacania i oryginalna data EXIF (etap B6 · część 3/3)
- **Decyzja:** Czytnik pobiera DateTimeOriginal, OffsetTimeOriginal i SubSecTimeOriginal z tego samego odczytu ExifInterface co orientację; ścisły parser i DatePolicy pozostają wspólne. Dopiero transakcyjny zapis pełnego odczytu dat, formatu, wymiarów, źródła i ThumbHash ustawia enrichmentVersion = 1. Nieobsługiwany dekoder może dać kompletny odczyt bez podglądu; błąd I/O i anulowanie nie oznaczają ukończenia. Schemat pozostaje 3. Odczyt zawartości ma pojedynczy wątek z androidowym priorytetem tła.
- **Dlaczego:** Znacznik ukończenia pozwala wznowić kolejkę z Room po śmierci procesu, a zapis po ponownym sprawdzeniu wersji pliku chroni datę przed spóźnionym wynikiem. Nie kopiujemy daty modyfikacji EXIF ani daty kontenera filmu do daty wykonania. Obliczenia Sprzątacza i SHA-256 pozostają w H1/T3 zgodnie z ich etapami w planie; znacznik wersji B6 opisuje podstawowe metadane i nie zastępuje przyszłych wyników tych analiz.

### D-221 · Wznawialna kolejka priorytetów bez drugiej listy plików (etap B6 · część 3/3)
- **Decyzja:** Niewzbogacone rekordy Room są kolejką. Widoczny obszar przekazuje najwyżej 256 ID; jest sprawdzany przed każdym kolejnym odczytem. Reszta idzie malejąco po takenAt, awaryjnie modifiedAtMs, ze stałym mediaId przy remisie. Zapytania po 64 rekordy używają kursora, bez OFFSET i pełnej listy metadanych. Mutex szereguje przebiegi pierwszego planu i obu dróg tła. Błąd pliku nie blokuje starszych elementów ani nie oznacza ukończenia; ten element ma najwyżej jedną próbę na przebieg, kolejną po ponowieniu. Anulowanie propaguje się, a zatwierdzone rekordy pozostają gotowe. Brakujące, Prywatne, Kosz i odłączone ID są pomijane.
- **Dlaczego:** Trwały stan wynika już ze znacznika wersji, więc osobna tabela kolejki i migracja powielałyby tożsamość i stan pliku. Kursor zachowuje postęp mimo usuwania gotowych pozycji z zapytania, a lista ID prób w jednym przebiegu zapobiega gorącej pętli błędu. Zmiana widoczności może wyprzedzić następny element, lecz nie przerywa rozpoczętego odczytu. Zdarzenia synchronizacji i widoczności budzą pierwszy plan; własne zapisy kolejki nie tworzą pętli obserwacji Room.

### D-222 · Dwie drogi WorkManagera i nadrabianie w cyklu życia (etap B6 · część 3/3)
- **Decyzja:** Przypinamy WorkManager runtime/testing 2.12.0 (Apache-2.0), stabilne wydanie z 23.09.2026; licencja trafia do THIRD_PARTY_NOTICES.md. [Warunki WorkManagera](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work) łączą się przez AND, więc OR z KL-INDEKS-6 realizują dwa unikalne łańcuchy: wymaga ładowania oraz wymaga baterii, która nie jest niska. Wspólny Mutex i znacznik wersji zapobiegają podwójnemu I/O. Jeden worker ma do 8 minut, ponawia błędy/zaległości wykładniczo od 30 s; anulowanie przez system propaguje się. Brak uprawnień kończy zadanie, zachowując kolejkę do otwarcia po ponownym przyznaniu. Każdy worker najpierw uzgadnia generacje MediaStore.
- **Decyzja:** STARTED z pełnym dostępem planuje trwałe zadania przez KEEP i uruchamia nadrabianie po Ready oraz zmianie widoczności. Wyjście dopisuje ostatnią próbę przez APPEND_OR_REPLACE, aby nie zgubić nowej synchronizacji podczas kończenia workera; nie przerywa trwającego odczytu w tle. Widoczne okładki wyboru folderów przekazują ID z rzeczywistego layoutu; siatka C3 użyje tego samego wejścia. Wariant benchmark używa wyłącznie prywatnych syntetycznych URI i nie planuje pracy systemowej. [Fabryka workera](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration) otrzymuje wspólne zależności aplikacji; inicjalizacja jest na żądanie, bez skanowania w Application.onCreate.
- **Dlaczego:** Jeden worker z oboma warunkami wykonywałby zbyt wąskie AND. Dwa trwałe wejścia pozwalają systemowi wznowić pracę po zmianie jednego warunku, a pierwszy plan nadrabia ograniczenia MIUI zgodnie z D-022. Przerwy 10 ms między plikami oraz priorytet systemowy odczytu ograniczają konkurencję z interfejsem; nie są pomiarem wydajności. Proces nie prowadzi własnego cyklicznego odpytywania, a warunki i terminy uruchomienia pozostają w gestii Androida.

### D-223 · Pełne tokeny i cyfry tabelaryczne (etap C1)
- **Decyzja:** Referencyjne role obu palet z DESIGN 3.2 są zachowane bez zmiany. Dodatkowe role M3 (background, surfaceVariant, surfaceTint i fixed) pochodzą z tych samych kolorów. Kolory z tapety zastępują całe rodziny primary/secondary/tertiary, w tym on, fixed i inversePrimary; neutralne powierzchnie, error, surfaceTint oraz marka i tokeny specjalne pozostają własne. Każdy styl używa tnum; trzy role spoza tabeli skali są aliasami najbliższych nagłówków z tabeli.
- **Dlaczego:** Zapobiega to domyślnym fioletowym rolom biblioteki i przypadkowemu skakaniu liczników w zwykłym tekście. Publiczne MotionScheme.expressive i ButtonShapes są dostępne w przypiętej wersji. Haptyka korzysta z Compose i jego adaptera systemowego; nie dodajemy biblioteki ani własnych wibracji. Wartości osi fontu są dołączone do każdej roli.

### D-224 · Ustawienia wyglądu i zgodność haptyki (etap C1)
- **Decyzja:** Ekran Ustawień pokazuje grupy z gotowymi funkcjami: Wygląd, Widoczność i System. Pozostałe grupy z KL-USTAWIENIA-1 pojawią się wraz ze swoimi etapami, bez pustych pozycji. Motyw i kolory z tapety zapisuje istniejący ViewModel/DataStore; paleta i paski systemowe reagują na ten sam stan. Publiczne kolory dynamiczne są dostępne od API 31, więc wszystkie wspierane urządzenia (minSdk 33) mogą pokazać tę opcję. Wskaźnik ładowania przy skali animacji 0 staje się nieruchomym paskiem o semantyce nieznanego postępu.
- **Decyzja:** Na API 33 nowe typy haptyki mają odpowiedniki: częsty tick i wyłączenie → TextHandleMove, próg gestu → LongPress, włączenie → ContextClick. Od API 34 używane są dokładne typy DESIGN 9. Warianty emphasized typografii zachowują tę samą skalę, font i tnum co zwykłe role. Wspólne przyciski stosują pełne zaokrąglenie → 12 dp przez ButtonShapes.
- **Dlaczego:** [Kontrakt Androida](https://developer.android.com/reference/android/view/HapticFeedbackConstants) wprowadza SegmentFrequentTick, GestureThresholdActivate i ToggleOn/Off dopiero w API 34. Zastępniki zapewniają haptykę na referencyjnym Androidzie 13, a adapter Compose respektuje ustawienia systemowe. Użycie pełnych rodzin typografii zapobiega powrotowi fontu systemowego w komponentach Expressive. Formatowanie zasobów usuwa sieroty automatycznie; nazwy plików i folderów pozostają danymi.

### D-225 · Jeden stan nawigacji i granice gotowych ekranów (etap C2)
- **Decyzja:** Nawigacja należy do app: jeden ViewModel wystawia StateFlow, a SavedStateHandle zachowuje zakładkę, ekran, album i zaznaczenie. Wstecz zamyka ekran dodatkowy, potem zaznaczenie, album i Albumy; w Zdjęciach oddaje sterowanie systemowi. Istniejące Ustawienia i wybór folderów używają tego samego stanu. Nie dodajemy biblioteki nawigacyjnej. Kontrakty albumu i zaznaczania są gotowe dla wejść z E1/C5, bez dodawania ich interfejsów przed tymi etapami.
- **Decyzja:** Menu pokazuje gotowe Ustawienia. Sprzątacz i Statystyki dołączą w H2/G1, zgodnie z regułą „Zasad wykonywania planu” o pokazywaniu tylko zaimplementowanych akcji i analogicznie do grup Ustawień w D-224. C2 pokazuje niesparowaną Ciemnię z informacją o stanie; parowanie i właściwe Centrum Ciemni należą do T2/T4. Zdjęcia zachowują rzeczywisty licznik indeksu do C3; zawartość Albumów powstaje w E1.
- **Dlaczego:** Biblioteki już obecne w projekcie zapewniają pager, obsługę wstecz i odtworzenie małego stanu. Jedno źródło prawdy usuwa niezależne flagi ekranów i zachowuje miejsce powrotu. Brak pustych akcji jest nadrzędną regułą planu; informacja niesparowania nie udaje gotowego parowania ani transferu.

### D-226 · Dostępny pasek i ruch sterowany przewinięciem (etap C2)
- **Decyzja:** Zwykły pasek ma 64 dp, segmenty 40 dp i cele dotyku 48 dp. Powyżej skali tekstu 130% akcje zajmują osobny wiersz, a segmenty rosną z interlinią; oba podpisy pozostają pełne przy 200%. Podświetlenie przesuwa się i morfuje sprężynami MotionScheme.expressive; przy wyłączonych animacjach wybór i przejście stron są natychmiastowe. Pager pochodzi z istniejącego Compose Foundation, bez nowej zależności.
- **Decyzja:** Położenie i zajmowana wysokość paska zmieniają się bezpośrednio o pionowe przewinięcie, bez timera ani animacji po puszczeniu. Zmiana zakładki odsłania pasek. SaveableStateHolder zachowuje strony i ich przewinięcie przy otwieraniu ekranu dodatkowego; menu ma własne pierwszeństwo wstecz przed zakładką. Kropka i opis Ciemni są neutralne, bez sugerowania błędu sieci przed parowaniem.
- **Dlaczego:** Stałe 64 dp przy podwojonym tekście i dwóch celach 48 dp po prawej ucinałoby etykiety. Wyższy pasek przy dużym tekście zachowuje DS-DOSTEP-2/3 kosztem części powierzchni. Zmiana wysokości razem z położeniem nie zostawia pustej przestrzeni nad treścią, a osłona stanu stron zapobiega gubieniu miejsca po powrocie.

### D-227 · Systemowe miniatury, budżet RAM i wersjonowana pamięć dyskowa (etap C3 · część 1/3)
- **Decyzja:** W zakresie miniatur zastępujemy Coil 3 z D-020 małym adapterem systemowym, korzystając z dopuszczonej w tej decyzji zamiany: ContentResolver.loadThumbnail, a dla prywatnych URI zestawu syntetycznego ImageDecoder lub ThumbnailUtils. Cztery równoległe odczyty na Dispatchers.IO są anulowane przez CancellationSignal. Wynik jest przyciętym do środka kwadratem 270/135/90 px, zapisanym bezstratnie jako WebP i odczytywanym przez ImageDecoder z ALLOCATOR_HARDWARE. Nie dochodzi zależność. Klucz SHA-256 zawiera URI, stałe ID, generację, czas modyfikacji, rozmiar, typ i rozmiar miniatury; zmiana daty po wzbogaceniu nie unieważnia obrazu.
- **Decyzja:** Prywatny katalog cache ma limit 512 000 000 B i usuwa najdawniej używane wpisy; czas dostępu pliku zachowuje kolejność po restarcie. Publikacja używa pliku tymczasowego. RAM to 1/8 memoryClass, na urządzeniach low-RAM 1/16, z granicami 8–96 MiB. Usuwanie z RAM nie recyklinguje bitmap nadal wyświetlanych. Błąd cache lub uszkodzony wpis pozwala ponowić odczyt źródła, bez zapisywania pustego wyniku. Anulowanie nie publikuje wyniku ani nie wypełnia RAM.
- **Dlaczego:** Źródłem jest lokalny dostawca mediów, więc potrzebujemy bezpośredniego anulowania jego I/O oraz dysku przechowującego małą gotową miniaturę, bez kopii oryginałów. [loadThumbnail](https://developer.android.com/reference/android/content/ContentResolver#loadThumbnail(android.net.Uri,%20android.util.Size,%20android.os.CancellationSignal)) obsługuje zdjęcia i filmy oraz sygnał anulowania, a [ImageDecoder](https://developer.android.com/reference/android/graphics/ImageDecoder) zapewnia sprzętową, niemutowalną bitmapę. Adapter jest ograniczony do siatki; D1 nadal odpowiada za pełny podgląd, a pozostałe biblioteki D-020 pozostają wiążące. Stałe rozmiary realizują D-033 niezależnie od DPI; widok skaluje je do rozmiaru kafelka. ThumbHash, wstępne ładowanie i próg szybkości pozostają w części 3/3, gest i trwała gęstość w części 2/3.

### D-228 · Lekka projekcja Zdjęć i odczyty według rzeczywistego layoutu (etap C3 · część 1/3)
- **Decyzja:** Zdjęcia obserwują osobne zapytanie Room z polami kafelka i wersji pliku, bez hashy i pozostałych metadanych. Kolejność to takenAt malejąco, potem stałe mediaId; Bez daty pozostaje na końcu. Zapytanie wyklucza brakujące, odłączone, Prywatne, Kosz oraz zapisane ukrycia folderów/źródeł. Zapisany indeks jest dostępny bez czekania na Ready synchronizacji. StateFlow ViewModelu i distinctUntilChanged odcinają niezmienione wyniki wzbogacania. Schemat 3 pozostaje bez zmian; paginację ocenimy przy pomiarach C7.
- **Decyzja:** LazyVerticalGrid ma cztery kolumny, kwadratowe kafelki, 2 dp odstępu i stałe klucze mediaId. Pamięć przewinięcia zapewnia rememberLazyGridState z osłoną C2. Żądania uruchamia dopiero visibleItemsInfo; samo wstępne skomponowanie kafelka nie otwiera pliku. Wyjście poza viewport, zmiana strony, ekran dodatkowy lub utrata RESUMED anuluje żądania. Te same widoczne ID zasilają kolejkę B6. Kafelek opisuje typ i nazwę pliku; bogatsze opisy wraz ze znaczkami dochodzą w C5. Nie dodajemy pustej akcji otwarcia przed D1.
- **Dlaczego:** Pełne rekordy i zmiany hashy nie muszą przebudowywać listy kafelków, a opieranie odczytu na kompozycji ładowałoby niewidoczne pozycje mechanizmu prefetch Compose. Nie ma drugiej listy z MediaStore ani oczekiwania na zakończenie synchronizacji. Zachowanie miejsca i anulowanie są testowane na rzeczywistym układzie oraz przy przejściu do Ustawień i Albumów.

### D-229 · Regresja ograniczona do dotkniętej platformy (etap C3 · część 1/3)
- **Decyzja:** Po uwadze właściciela „pełny zestaw na koniec części” oznacza pełny zestaw dla zmienianej platformy i kontroli wymaganych wprost przez etap, z obowiązkowym repo-guard. Przy samej siatce Androida nie uruchamiamy testów, buildu, clippy ani kontroli PE Ciemni. Zmiany Rust, wspólnych wersji/protokołu, generatorów lub CI oraz etapy wymagające integracji poszerzają zakres odpowiednio do wpływu.
- **Dlaczego:** W C3 1/3 nie zmieniono Rust, a nadmiarowy build release, 374 testy i pozostałe kontrole tej platformy niepotrzebnie przedłużyły sesję. Wszystkie przeszły, lecz nie stanowią uzasadnienia do powtarzania ich przy kolejnych zmianach samego Androida. Wymagania etapu i kategorii pozostają wiążące.

### D-230 · Próg szczypania i punkt zaczepienia w obu osiach (etap C3 · część 2/3)
- **Decyzja:** Jeden gest przełącza o jeden poziom przy skali ≤0,8 albo ≥1,25, z haptyką dopiero po przyjęciu zmiany. Dwa palce przejmują gest przed przewijaniem i pagerem; po puszczeniu jednego palca pozostały jest pochłaniany do końca gestu. Jeden palec nadal przewija i przełącza zakładki. Gęstość pozostaje wspólnym ustawieniem DataStore, także dla wyboru w Wyglądzie. Błąd zapisu zachowuje poprzedni układ i pokazuje możliwość ponowienia.
- **Decyzja:** Punktem zaczepienia jest stabilne ID kafelka najbliższego środkowi palców. Siatka zmienia początek pierwszego wiersza o najwyżej liczbę kolumn minus jeden pustych pól, dzięki czemu ten sam element trafia do kolumny pod palcami bez zmiany kolejności zdjęć. Przesunięcie wierszy i przewinięcie są zachowane przy powrocie na ekran. Pion wyliczamy z udziału dotkniętego miejsca w wysokości kafelka; przy początku/końcu lub krótkiej liście obowiązują granice przewinięcia, aby nie chować pierwszych ani ostatnich zdjęć. Przerwa 2 dp i zaokrąglenia do pikseli pozostają.
- **Dlaczego:** Samo przewinięcie do indeksu zachowuje tylko pion: po zmianie liczby kolumn kafelek mógłby przeskoczyć na drugi koniec wiersza. Początkowe puste pola zachowują porządek oraz punkt pod palcami, kosztem niepełnego pierwszego wiersza po szczypaniu. Próg względny odcina drżenie, a jeden przeskok na gest zapobiega niezamierzonemu 4→12. [Przejście Initial](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures) pozwala rozdzielić szczypanie od gestów rodzica. Przewinięcie jest zatwierdzane dopiero po pomiarze nowej liczby kolumn; do tej chwili pozostaje widoczny stary układ, bez błędnej klatki pośredniej.

### D-231 · Animacja na istniejących miniaturach (etap C3 · część 2/3)
- **Decyzja:** Przeskok skaluje stary i nowy układ względem środka palców oraz przenika sprężynami przestrzenną i efektów MotionScheme.expressive. Stary układ to tylko położenia widocznych kafelków i referencje ich bitmap; znika po animacji lub opuszczeniu ekranu. Nie wykonuje dodatkowych odczytów, kopii zdjęć ani zrzutów do pliku. Ten sam element zachowuje poprzednią bitmapę do ukończenia żądania nowego rozmiaru; zmiana wersji pliku ją unieważnia. Przy wyłączonych animacjach zmiana jest natychmiastowa. Bez nowych zależności, zmian Room i protokołu.
- **Dlaczego:** Dwa aktywne zestawy LazyGrid dublowałyby odczyty i raporty widoczności. Krótka warstwa już narysowanych miniatur pozwala pokazać zmianę bez ponownego dekodowania starego układu i bez przetrzymywania bitmap poza przejściem. Ocena płynności pozostaje w C7 na release; testy części 2/3 sprawdzają geometrię, gest, stan i zakończenie ruchu.

### D-232 · ThumbHash w lekkiej projekcji i ograniczony cache podglądów (etap C3 · część 3/3)
- **Decyzja:** Projekcja GridMediaItem pobiera istniejący ThumbHash, bez migracji. Porównuje bajty zawartości, aby odczyt Room nie powodował pozornej zmiany listy. Dekoder pracuje na Dispatchers.Default, tylko dla widocznych kafelków; współdzielony cache sprzętowych podglądów ma limit 1 MiB. Brak lub uszkodzony hash pozostawia neutralną powierzchnię; gotowa miniatura zastępuje podgląd bez dodatkowej animacji.
- **Dlaczego:** Hash pochodzi z B6 i nie wymaga odczytu pliku w siatce. Mały cache unika ponownego dekodowania przy powrocie, a limit oraz brak recycle przy wyparciu zachowują bezpieczeństwo bitmap nadal rysowanych. Nie dodajemy zależności ani zmian protokołu.

### D-233 · Trzy rzędy wyprzedzenia i próg ze zmierzonego czasu odczytu (etap C3 · część 3/3)
- **Decyzja:** Kolejka najpierw uruchamia widoczne miniatury (istniejące cztery miejsca odczytu), a po ich ukończeniu pojedynczo ładuje najwyżej trzy rzędy w kierunku ruchu. Promocja trwającego odczytu do widocznego nie dubluje pracy; zmiana kierunku anuluje nieaktualne odczyty. Wstrzymanie, opuszczenie ekranu i utrata RESUMED anulują żądania. Gotowe obrazy pozostają w ograniczonych cache; siatka trzyma tylko bieżący zakres.
- **Pomiar:** Na POCO X3 Pro, Android 13, benchmarkRelease z R8, zmierzono 24 zimne rzędy na gęstość, na osobnych plikach SyntheticMediaSource (obrazy i filmy demo-media). Pomiar obejmuje źródło, kompresję, zapis cache i dekodowanie sprzętowe; źródło przygotowano wcześniej, bez równoległych testów. P95 czasu rzędu: 79,213 / 74,556 / 101,190 ms dla 4/8/12. Próg to floor(500 / P95_ms): 6 / 6 / 4 rzędy/s, co zostawia co najmniej połowę przepustowości z P95 jako zapas. Surowe liczby są w local/c3-loading/calibration.json, metoda i ograniczenia w docs/TESTY-SIATKI.md.
- **Decyzja:** Ruch jest mierzony na klatkach tylko podczas przewijania, oknem co najmniej 32 ms; skok o trzy rzędy reaguje wcześniej. Powyżej progu widoczne są tylko ThumbHash (bez hasha neutralna powierzchnia). Powrót odczytów następuje po zatrzymaniu albo 120 ms poniżej 65% progu. Gęstość i szczypanie resetują pomiar, bez timera w spoczynku. Po zmianie gęstości obowiązują właściwe rozmiary 270/135/90 px.
- **Dlaczego:** Wyprzedzenie jest ograniczone i nie konkuruje kolejką z widocznymi elementami. Zapas oraz histereza ograniczają zbędne dekodowanie i przełączanie na granicy. Pomiar wyznacza próg na danych syntetycznych, nie potwierdza celu <1% spóźnionych klatek ani wydajności dowolnego dostawcy MediaStore; pełna bramka płynności i ewentualne dostrojenie należą do C7. Brak nowych zależności, zmian schematu i protokołu.
- **ZASTĄPIONA w części przez D-401:** próg wstrzymania to 10 / 16 / 20 rzędów/s dla 4 / 8 / 12 kolumn. Powyżej progu wczytana miniatura zostaje ostra, a ThumbHash widać tylko w kafelkach jeszcze bez miniatury. Wstrzymanie anuluje oczekujące odczyty, ale nie zwalnia wczytanych obrazów.

### D-234 · Lokalne grupy wstęgi i indeksy nagłówków (etap C4 · część 1/2)
- **Decyzja:** Wstęga grupuje uporządkowaną projekcję Room po lokalnej dacie wykonania w aktualnej strefie telefonu: dni przy 4 kolumnach, miesiące przy 8/12, null pozostaje Bez daty na końcu kolejności z zapytania. Nagłówki i media mają osobne klucze i mapowanie indeksów; nagłówek oraz niepełny rząd wliczają się do trzech rzędów wyprzedzenia. Nagłówki nie trafiają do odczytów miniatur ani kolejki wzbogacania. Bez migracji, dodatkowego skanu, nowej zależności ani zmiany protokołu.
- **Dlaczego:** Indeks siatki po dodaniu nagłówków przestaje być indeksem listy mediów. Jawne mapowanie chroni tożsamość zdjęć i granice ładowania, a lokalna data grupuje prawidłowo zdjęcia przy północy oraz zmianie czasu. Wzorce MMMM/LLLL pozostają polskie niezależnie od języka telefonu; test obejmuje wszystkie 12 obu form. Sortowanie inne niż po dacie dołączy w C6, szybkie przewijanie i stany puste w części 2/2.

### D-235 · Początek grupy od lewej i kotwica szczypania (etap C4 · część 1/2)
- **Decyzja:** Dla grupowanej wstęgi nagłówek zajmuje cały rząd, a pierwszy element grupy zawsze zaczyna od lewej, bez pustych pól z D-230. Szczypanie utrzymuje ID i pionowe miejsce dotknięcia w kafelku, lecz jego kolumna może się zmienić. Ten sam element i jego pionowe przesunięcie zachowujemy też przy zmianie gęstości z Ustawień. Płaska siatka zachowuje kotwicę w obu osiach z C3.
- **Dlaczego:** Przy chronologicznej kolejności i początku każdej grupy od lewej kolumnę elementu wyznacza reszta jego indeksu w grupie. Nie można jednocześnie narzucić mu dowolnej kolumny pod palcami z D-037/KL-SIATKA-1 bez przesuwania początku grupy albo zmiany kolejności. Pierwszeństwo dajemy późniejszej decyzji właściciela D-105 i jednoznacznemu KL-ZDJECIA-4; odstępstwo poziome trafia do STATUS.md i odbioru. Nagłówki są dostępne jako heading i rosną z tekstem do 200%. Etykiety Dziś/Wczoraj oraz strefa odświeżają się po powrocie i systemowych zdarzeniach zmiany daty/czasu/strefy, bez własnego timera.

### D-236 · Geometria uchwytu wstęgi (etap C4 · część 2/2)
- **Decyzja:** Pozycja szybkiego przewijania wynika z wysokości rzędów mediów, nagłówków i odstępów, z odjęciem widocznej wysokości. Skraje wskazują początek i koniec treści, a Bez daty nie dostaje wymyślonego roku. Znaczniki lat mają położenie początku roku; przy zbyt małym odstępie interfejs pomija kolidujące etykiety. Uchwyt pozostaje przez 1,5 s po przewijaniu; jest dostępny także przez regulację postępu czytnikiem. Przeciąganie wstrzymuje odczyty miniatur i wyłącza szczypanie do puszczenia.
- **Dlaczego:** Proporcja liczby zdjęć pomija nagłówki i niepełne rzędy, szczególnie widoczne przy 12 kolumnach. Jawne mapowanie rzędów zapewnia przewidywalną pozycję, a pojedynczy termin ukrycia nie tworzy odpytywania w spoczynku. Sortowanie inne niż data pozostaje w C6; bez nowych zależności, schematu ani protokołu.

### D-237 · Stany Zdjęć po pierwszym uruchomieniu (etap C4 · część 2/2)
- **Decyzja:** Po ukończeniu pierwszego uruchomienia cofnięcie dostępu pokazuje w Zdjęciach stan pusty z wyjaśnieniem i „Nadaj dostęp”; nie odtwarza kroków pierwszego startu z D-207. Przed ukończeniem i podczas jawnego sprawdzania uprawnień dotychczasowe kroki pozostają. Odmowa żądania kieruje kolejną próbę do szczegółów aplikacji, a powrót odświeża dostęp. Stan braku dostępu ma pierwszeństwo nad zapisanym indeksem, ładowaniem i błędem, więc nie pokazuje starych miniatur.
- **Decyzja:** Trwająca synchronizacja pokazuje cienki pasek pod górnym paskiem; pierwsze porcje Room wypełniają siatkę bez czekania na koniec. Bez znanego postępu pasek jest nieoznaczony, przy wyłączonych animacjach nieruchomy; to doprecyzowanie ogólnego wskaźnika z DS-RUCH-2 na rzecz szczególnego KL-ZDJECIA-7. Przy zerowej liczbie rekordów podczas skanowania jest informacja o indeksowaniu, a dopiero po nim zaproszenie do pustej galerii. Stany braku elementów, dostępu i błędu stosują ikonę Lucide 48 dp w okręgu 96 dp.
- **Dlaczego:** Wymaganie C4/KL-ZDJECIA-7 precyzuje docelowy ekran po przejściowym B3. Jedna istniejąca synchronizacja i obserwacja Room zachowują postęp oraz prywatność bez drugiego skanera. Pasek pojawia się również przy późniejszym uzgadnianiu zmian; nie blokuje zapisanych elementów. Bez nowej zależności i zmian schematu/protokołu.

### D-238 · Ciągłość uchwytu mimo aktualizacji indeksu (poprawka C4 po odbiorze)
- **Decyzja:** Obsługa palca i ograniczona kolejka uchwytu żyją tyle co stan siatki, niezależnie od nowej listy Room i obiektu PhotosTimeline. Kolejka przenosi pozycję względną; odbiorca wyznacza cel na aktualnej wstędze i wysokości. Dezaktywacja opróżnia żądanie, a opuszczenie siatki zamyka kolejkę. Sam nowy wynik indeksowania lub wzbogacania nie anuluje gestu.
- **Dlaczego:** Właściciel zgłosił zatrzymanie po krótkim ruchu. Ten sam test ciągłego dotyku z aktualizacją generacji i ThumbHash przed poprawką zatrzymał się przy drugim ruchu; po niej przechodzi bez puszczenia palca. Poprzedni pojedynczy ruch i skoki semantyczne nie dowodziły ciągłości. Nie zmieniamy kryterium po odtworzeniu ani nie nazywamy tego dowodem płynności.

### D-239 · Pomiar siatki przy przeciąganiu uchwytu (poprawka C4 po odbiorze)
- **Decyzja:** Uchwyt zleca pozycję przez requestScrollToItem do następnego pomiaru siatki, zamiast wymuszać synchroniczny pomiar przez scrollToItem dla kolejnych zdarzeń palca. Kolejka nadal zachowuje najnowsze żądanie i aktualną geometrię z D-238. Polskie przekształcenia tekstu są pamiętane dla tej samej treści, a zasoby bez argumentów nie uruchamiają formatowania argumentów.
- **Dlaczego:** Dwa ciągłe gesty Androida po 3,5 s w izolowanym release na POCO potwierdziły ciągłość, ale dały 82,46% spóźnionych klatek i P95 81 ms. Próbkowanie stosów wskazało wymuszone układanie siatki z odbiorcy uchwytu oraz około 1,06 s formatowania tekstów w 6,77 s czasu głównego wątku. Wynik końcowy wymaga tego samego pomiaru release; profil z próbkowaniem służy tylko lokalizacji kosztu.

### D-240 · Odczyty stanu i spokojniejszy uchwyt (poprawka C4 po odbiorze)
- **Decyzja:** Pozycję uchwytu i dymka odczytujemy dopiero przy układaniu, a rozmiar viewportu i miesiąc dymka przez derivedStateOf. Odbiorca scala żądania do jednej pozycji na klatkę. Obserwator bezczynności nie aktualizuje licznika kompozycji przy każdym przesunięciu; utrzymuje uchwyt podczas dotyku i respektuje czas dostępności. D-238 nadal chroni gest przed nową listą indeksu.
- **Decyzja:** Pigułka pozostaje 40×48 dp w celu 48×48 dp. Usuwamy pełnowysokościową linię, zachowując znaczniki lat przy 12 kolumnach; obrys i cień oddzielają uchwyt od zdjęć, a kolor primary/onPrimary wskazuje dotyk lub fokus. Dymek pozostaje surfaceContainerHigh/titleSmall. To wybór wyglądu w granicach DS-EKRANY-2; bez nowej zależności, migracji lub zmiany protokołu.
- **Dlaczego:** layoutInfo odczytywane w kompozycji unieważniało cały uchwyt w każdej klatce, a licznik przewinięć restartował efekt ukrycia. Odroczenie odczytów jest zgodne z [zaleceniami Compose](https://developer.android.com/develop/ui/compose/performance/bestpractices#defer-reads). Pionowa linia nie jest wymagana przez specyfikację i obciążała zdjęcia. Poprawę płynności trzeba potwierdzić pomiarem release; sam build ani test gestu jej nie zalicza.

### D-241 · Powtarzalny pomiar klatek uchwytu (poprawka C4 po odbiorze)
- **Decyzja:** PhotosScrollBenchmark mierzy FrameTimingMetric w trzech powtórzeniach, z CompilationMode.Full, na izolowanym minifikowanym benchmarkRelease i 10 000 elementów demo-media. Każde powtórzenie zaczyna nowy proces i czeka na siatkę. Uchwyt wykonuje dwa gesty po 3,5 s do obu końców z asercjami pozycji; zwykłe przewijanie trzy gesty po 1,6 s. Przygotowanie i odsłonięcie uchwytu są poza pomiarem. Ta sama instrumentacja służy wersji przed i po D-240, bez równoległych testów telefonu. Istniejące zależności i ich przypięte wersje wystarczają.
- **Przygotowanie:** Reset kompilacji na referencyjnym Androidzie 13 czyści również stan izolowanej aplikacji. Setup przyznaje tylko jej uprawnienia do zdjęć/filmów i przechodzi pierwszy start, pomijając opcjonalne dostępy oraz potwierdzając pola MIUI wyłącznie w testowym DataStore. Nie zmienia systemowych ustawień baterii, autostartu ani powiadomień. Nie dotyka pakietu właściciela; targetAppId odrzuca każdy pakiet poza .benchmark.
- **Dlaczego:** gfxinfo z poprzedniej sesji nie mierzy tego samego co limit 8,3 ms z D-034. Macrobenchmark zapisuje rozkład CPU i przekroczenie terminu klatki; [FrameTimingMetric](https://developer.android.com/reference/androidx/benchmark/macro/FrameTimingMetric) rozróżnia obie metryki. Udział próbek CPU >8,3 ms jest dolną granicą przekroczeń całego budżetu, nie deklaracją spełnienia celu przez GPU. Pierwszą próbę gfxinfo z tej sesji odrzucono z powodu możliwego nałożenia regresji; nie służy porównaniu. Pełna bramka 4/12, JankStats, profile i start pozostają w C7.

### D-242 · Aktualizacja miniatur bez ponownego grupowania dat (poprawka C4 po odbiorze)
- **Decyzja:** Wstęga pamięta geometrię według samej sekwencji takenAt, gęstości i strefy, a pozycje ID według samej sekwencji mediaId. Zmiana generacji lub ThumbHash nie przelicza dat i nie kasuje zmierzonych wysokości nagłówków. Zmiana daty, kolejności, liczby elementów, strefy lub gęstości nadal przebudowuje właściwy model. Porównanie projekcji Room i tworzenie PhotosState wykonuje Dispatchers.Default.
- **Decyzja:** Opis kafelka korzysta bezpośrednio z polskich zasobów „Zdjęcie”/„Film” i wzorca strings.xml, bez korekty typograficznej nazwy pliku. Nazwa pozostaje dosłownymi danymi, zgodnie z D-224. Regresja obejmuje spacje, cudzysłowy, tysiące i trzy kropki. Pozostałe teksty zachowują pomocnik typografii.
- **Dlaczego:** D-240 nie zaliczyła płynności: P95 CPU zwykłego ruchu 22,532 → 24,677 ms, uchwytu 41,294 → 44,975 ms; pełne wyniki D-241 pozostają w raporcie. Próbkowanie głównego wątku po D-240 wskazało około 0,847 s w PolishFormats.text i 0,435 s w tworzeniu PhotosTimeline podczas 6,449 s pracy. Profil służy lokalizacji kosztu, nie ocenie płynności. Te zmiany usuwają potwierdzone zbędne operacje; ich skuteczność wymaga tego samego pomiaru release.

### D-243 · Kafelek jako jeden węzeł z własnym stanem obrazu (poprawka C4 po odbiorze)
- **Decyzja:** Kafelek siatki to jeden węzeł układu z własnym modyfikatorem: tło, środkowy wycinek obrazu i semantyka (tag, opis, rodzaj obrazu). Gotowa miniatura i ThumbHash trafiają do slotu tego kafelka, więc nie czyta on zbioru widocznych ID ani wspólnej mapy bitmap. ThumbHash dekoduje jedna kolejka dla bieżących widocznych elementów; po powrocie obraz bierzemy synchronicznie z istniejącej pamięci. Opis składamy z wzorca strings.xml bez String.format, bo Compose liczy semantykę przy dołączaniu węzła. Testy rozpoznają rodzaj obrazu przez właściwość semantyki TileImage zamiast osobnych tagów.
- **Decyzja:** Elementy mediów rozkładamy na columns²·3/7+1 typów treści. LazyLayout zatrzymuje do ponownego użycia siedem nieaktywnych elementów na typ, a skok uchwytu wymienia cały widok. Slot zwalnia obrazy przy dezaktywacji. Podczas przeciągania uchwytu nie zgłaszamy widocznych ID do kolejki wzbogacania; robimy to po puszczeniu.
- **Dlaczego:** simpleperf na izolowanym release (nonMinified, kompilacja speed) przy dwóch gestach uchwytu: kompozycja kafelka zajmowała 21% głównego wątku (opis 6%, URI 3%, efekty), rekompozycje 28%, bo każda miniatura i zmiana widoczności unieważniały wszystkie kafelki. Po zmianie kafelek zajmuje 4%, a rekompozycje 9%. Reszta to praca LazyGrid przy tworzeniu około 40 elementów na skok. Pule obniżyły P95 CPU uchwytu z 18,94/19,96 do 16,85 ms w tej samej serii pomiarów. Bez nowych zależności, migracji i zmian protokołu.

### D-244 · Ograniczenie aktualizacji indeksu podczas wzbogacania (poprawka C4 po odbiorze)
- **Decyzja:** Obserwacje Room dla Zdjęć i folderów przyjmują najwyżej jedną nową listę na 500 ms. Pierwsza zmiana po ciszy przychodzi od razu, a ostatnia zawsze dociera. PhotosState porównuje listę tożsamością, bo distinctUntilChanged poza głównym wątkiem porównał już treść.
- **Dlaczego:** Wzbogacanie zapisuje jeden element mniej więcej co 10 ms. Każdy zapis uruchamiał ponownie zapytanie 10 000 wierszy Zdjęć i podzapytania folderów, co dawało około 80% pracy czterech wątków Room podczas przewijania. Na głównym wątku powstawały porównania O(n) (GridMediaItem/PhotosState.equals, około 7%). Dwa testy JVM sprawdzają natychmiastową pierwszą zmianę i odstęp aktualizacji w serii. Schemat i protokół bez zmian.

### D-245 · Zamknięcie C4 bez zaliczenia D-034 (poprawka C4 po odbiorze)
- **Decyzja:** C4 zamykamy na kryterium z planu (KL-ZDJECIA-3), naprawionej ciągłości gestu (D-238) i zmierzonej poprawie płynności D-243/D-244. Bramka D-034 (<1% klatek powyżej 8,3 ms) pozostaje w C7 (KL-WYDAJNOSC-1/2). Wynik końcowy zapisujemy w Pomiarach i Długu technicznym, a nie jako odstępstwo C4.
- **Dlaczego:** Ta sama instrumentacja D-241 na HEAD i nowej wersji: zwykłe przewijanie P95 CPU 13,38 → 7,29 ms, spóźnione klatki 3,45 → 0,00%; uchwyt P95 CPU 31,55 → 16,85 ms, spóźnione klatki 80,04 → 9,36%. Telefon referencyjny ma ustawione przez właściciela 60 Hz, więc termin klatki to 16,7 ms. Uchwyt nadal przekracza 8,3 ms CPU w 85,35% klatek, a zwykłe przewijanie w 3,83%. Każdy skok buduje cały widok LazyGrid; dalsze skrócenie wymaga innego rysowania przy przeciąganiu albo Baseline Profiles. To zakres C7, a otwarty C4 blokowałby C5 bez nowego kryterium. Końcowa seria 2026-11-01 (baza e625cee → 105bc3d) potwierdziła kierunek: zwykłe przewijanie P95 CPU 12,38 → 6,66 ms i CPU >8,3 ms 22,55 → 0,94%; uchwyt P95 CPU 27,26 → 13,95 ms, spóźnione klatki 70,06 → 3,25%, CPU >8,3 ms 78,12 → 68,08%.


### D-246 · Dane znaczków i ponowne wzbogacenie (etap C5)
- **Decyzja:** Schemat 4 dodaje isAnimated/isMotionPhoto/isHdr z wartością domyślną false. Wersja wzbogacania 2 nadrabia istniejącą kolejką B6 bez skanu MediaStore i zachowuje wyniki wersji 1 do odczytu. Animację odczytuje nagłówek ImageDecoder, zdjęcie ruchome jawna flaga XMP Google, HDR przestrzeń HLG/PQ, metadane filmu lub XMP mapy wzmocnienia Adobe. RAW wymaga MIME RAW; sam TIFF ani nazwa nie wystarczają. Nieznanego typu nie zgadujemy. Projekcja pobiera Ulubione i Na PC przez EXISTS, więc wiele odbiorów nie mnoży kafelków.
- **Dlaczego:** Dotychczasowy indeks nie rozróżniał tych cech. Odczyt przy rysowaniu uruchamiałby I/O podczas przewijania. Systemowy nagłówek [ImageInfo](https://developer.android.com/reference/android/graphics/ImageDecoder.ImageInfo) i [kolor filmu](https://developer.android.com/reference/android/media/MediaMetadataRetriever#METADATA_KEY_COLOR_TRANSFER) są dostępne na referencji; przechowujemy wynik i unieważniamy go ze zmianą pliku. Bez nowej zależności.


### D-247 · Odwracalny zakres i granica akcji zaznaczania (etap C5)
- **Decyzja:** Przytrzymanie zapamiętuje kolejność ID i wybór sprzed gestu. Zakres dodaje albo odejmuje elementy zależnie od kotwicy; cofnięcie palca odtwarza wybór poza zakresem. Zmiana metadanych nie przerywa dotyku, a elementy opuszczające siatkę wypadają z wyboru. Strefa autoprzewijania ma 48 dp, szybkość rośnie liniowo do 800 dp/s; działa na klatkach tylko przy aktywnym przeciąganiu. Nagłówki przełączają pełny dzień/miesiąc/Bez daty, częściowy wybór dopełniają.
- **Decyzja:** Licznik i Gotowe zastępują zakładki i pozostają widoczne podczas zaznaczania; wstecz czyści wybór. Pasek akcji z DS-EKRANY-4 pojawi się wraz z pierwszą gotową akcją: udostępnianie D3, Ulubione D4, album E2, usuwanie F, wysyłka T. C5 nie przyspiesza tych etapów ani nie dodaje pustego paska, zgodnie z „Zasadami wykonywania planu” LOOP-1.
- **Dlaczego:** Zakres liczony od poprzedniego ruchu pozostawiałby przypadkowe elementy po cofnięciu palca. Wspólny stan nawigacji z C2 zachowuje wybór i kolejność wstecz; brak działających akcji nie może tworzyć zaślepek.

### D-248 · Porządek sortowania i brakujące wartości (etap C6)
- **Decyzja:** Wspólny MediaSort porządkuje lekką projekcję na Dispatchers.Default. Nazwy używają systemowej polskiej kolacji z normalizacją kanoniczną i bez rozróżniania wielkości liter; kolejne ciągi cyfr ASCII porównujemy po wartości bez konwersji do liczby o stałym zakresie. Zera wiodące nie zmieniają wartości. Remisy rozstrzyga stałe mediaId rosnąco; przy polu pikseli najpierw szerokość według D-027. Bez daty, nieznane wymiary oraz brak długości pozostają na końcu w obu kierunkach; długość dotyczy wyłącznie filmów.
- **Dlaczego:** SQLite NOCASE nie realizuje polskiej kolacji ani kolejności IMG_2/IMG_10, a Long nie mieści dowolnego ciągu cyfr w nazwie. Obliczenia poza głównym wątkiem zachowują istniejące filtrowanie Room bez drugiego skanu plików. Globalna para pozostaje w DataStore; istniejące pola albumu są kontraktem dla jego wnętrza w E1. Bez nowych zależności, migracji i zmian protokołu.

### D-249 · Wybór sortowania i płaskie przewijanie (etap C6)
- **Decyzja:** Menu Zdjęć → Sortuj i Ustawienia → Wygląd → Domyślne sortowanie zmieniają tę samą globalną parę po Zastosuj. Anuluj niczego nie zapisuje; błąd zapisu zachowuje poprzednią kolejność i wskazuje ponowienie. Zmiana pary przewija do początku i zeruje puste pola po szczypaniu, zachowując zaznaczone ID. Powrót z ekranu bez zmiany pary zachowuje przewinięcie. Menu albumu i jego osobny zapis dołączą do gotowego wnętrza w E1.
- **Decyzja:** Siatka poza datą jest płaska. Wspólna geometria uchwytu liczy jej rzędy z niepełnym początkiem i końcem, bez nagłówków i znaczników lat. Dymek podaje dosłowną nazwę pliku, rozmiar, pole pikseli albo czas filmu; brak metadanych ma jawną etykietę. Przy dacie pozostają miesiąc/rok i Bez daty, także w kolejności rosnącej.
- **Dlaczego:** Jedno trwałe ustawienie unika rozbieżności pomiędzy Zdjęciami a deklarowaną wartością domyślną. Początek nowego porządku jest przewidywalny i nie dziedziczy indeksu nagłówka z poprzedniego układu. Pole pikseli odpowiada rzeczywistemu kluczowi D-027, a dosłowna nazwa respektuje D-224/D-242. Uchwyt zachowuje kolejkę i ciągłość gestu D-238 bez nowej zależności.
- **Korekta po podglądzie:** Dymek ma promień najwyżej 28 dp i najwyżej trzy wiersze z wielokropkiem, a semantyka zachowuje pełną nazwę. Procentowe pełne zaokrąglenie wielowierszowej nazwy przy 200% wycinało jej początek i koniec; test granic prostokąta tego nie wykrywał. Obraz okna dialogowego przechwytuje UiAutomation, bo przechwycenie samego korzenia Compose dawało pusty obraz mimo widocznych kontrolek.

### D-250 · Bezpośrednia asercja pierwszej emisji (regresja C6)
- **Decyzja:** FlowThrottleTest uruchamia zbieranie z CoroutineStart.UNDISPATCHED i od razu sprawdza pierwszą wartość, przed oddaniem sterowania pętli. Zastępuje to warunek czasu ściennego <150 ms od startu współprogramu; kontrola odstępów w serii, scalenia zmian i ostatniej wartości pozostaje. Kod produkcyjny throttleLatest nie zmienia się.
- **Dlaczego:** Pełny build ujawnił przekroczenie <150 ms przez inicjalizację klas/planowanie JVM, mimo pierwszego emit bez opóźnienia. Nowa asercja wymaga emisji przed pierwszym zawieszeniem i nie przejdzie, gdy opóźnienie trafi przed emit. Nie osłabia kontraktu ani nie wymaga nowej zależności zegara testowego.

### D-251 · Dwie sprawdzalne części pomiarów siatki (etap C7)
- **Decyzja:** C7 dzielimy zgodnie z zasadami LOOP-1 na narzędzia/profile/pierwszą serię syntetyczną oraz pomiar rzeczywistej galerii/120 Hz/poprawki/zamknięcie C. Część 1/2 nie podnosi wersji, nie zamyka D-034 ani kategorii. Otwarcie przeglądarki i albumu z KL-WYDAJNOSC-2 pozostaje przy ich implementacji w D7/E1.
- **Dlaczego:** Dotychczasowy pomiar obejmował tylko cztery kolumny z pełną kompilacją i 60 Hz, a profil zbierał sam start. Brakuje też JankStats i wiarygodnego czasu pierwszej siatki. Rozdzielenie daje sprawdzalny punkt przekazania przed optymalizacjami zamiast łączenia zmiany instrumentacji z oceną poprawy.

### D-252 · Koniec startu i diagnostyka klatek (etap C7 · część 1/2)
- **Decyzja:** ReportDrawnWhen w korzeniu czeka na pierwszy ułożony viewport siatki z Room; pierwszy start, brak dostępu, błąd oraz gotowa pusta galeria mają własny koniec. Samo przygotowanie plików syntetycznych nie zgłasza gotowości. Nie czekamy na dekodowanie wszystkich miniatur ani ukończenie wzbogacania.
- **Decyzja:** Przypinamy AndroidX Metrics/JankStats 1.0.0 (Apache-2.0), wyłącznie debug i oba wewnętrzne warianty release. Zwykły release kompiluje pusty adapter, bez biblioteki i logowania. Aktywność śledzi klatki tylko pomiędzy resume/pause. Ostrzeżenia KliszaJank w systemowym dzienniku zdarzeń Androida podają wyłącznie liczbę klatek, przekroczeń całkowitego czasu 8,3 ms, spóźnień i maksymalne CPU/całość; scala je okno 1 s, opróżniane także przy pause, bez timera, nazw plików i zapisu Room przy przewijaniu.
- **Dlaczego:** Oficjalne API [ReportDrawnWhen](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics) wiąże gotowość z klatką Compose. [JankStats](https://developer.android.com/topic/performance/jankstats) dostarcza na API 31+ CPU, całość i przekroczenie terminu; czas CPU sam nie dowodzi zmieszczenia GPU w 8,3 ms. Scalone ostrzeżenia nie produkują osobnego wpisu dla każdej klatki, a wersja [1.0.0](https://developer.android.com/jetpack/androidx/releases/metrics) jest stabilna. Trwały interfejs dziennika transferu pozostaje w T4, bez zmiany schematu i protokołu.

### D-253 · Wspólne scenariusze profilu i pomiarów (etap C7 · część 1/2)
- **Decyzja:** GridJourney obsługuje pierwsze uruchomienie wyłącznie pakietu .benchmark, przygotowanie indeksu, wybór gęstości i prawdziwe gesty UI Automatora. Każda gęstość jest sprawdzana z szerokości kafelka; uchwyt musi osiągnąć oba końce toru, szczypanie kolejno 8/12/8/4. Identyfikatory semantyki Compose są dostępne jako zasoby dla UI Automatora. Nie tworzymy skrótów gestów do wewnętrznego stanu aplikacji.
- **Decyzja:** Zimny start ma osobne serie CompilationMode.None i Partial z wymaganym profilem. Przewijanie 4/12, uchwyt 4/12 oraz szczypanie mają po trzy powtórzenia Partial z BaselineProfileMode.Require, aby brak profilu był błędem. Generator zbiera start oraz osobno gesty siatki; pomija reguły klas źródła syntetycznego i diagnostyki. Wtyczka zapisuje profil do źródeł, bez ręcznej edycji. Wyniki C4 z Full nie są bezpośrednim porównaniem przed/po.
- **Dlaczego:** Pełna kompilacja nie sprawdza dystrybucji Baseline Profiles, a sam start aktywności nie ćwiczy siatki. Jedna ścieżka gestów i asercje wykluczają pomiar niezmienionej gęstości albo niedziałającego uchwytu. Część 1/2 mierzy istniejącą ścieżkę indeksowania/wzbogacania; końcowa kontrola warunków i celu pozostaje w części 2/2.

### D-254 · Izolowany cel generatora i odczyt gęstości (etap C7 · część 1/2)
- **Decyzja:** Argument targetAppId obu instrumentacji wskazuje jawnie pl.nightbosman.klisza.benchmark. Kontrola w TargetApp nadal odrzuca każdy inny pakiet i podaje odrzucony cel. Manifesty obu testowych APK zachowują sufiks .benchmark, osobny podpis i syntetyczne źródło. Nie dopuszczamy pakietu wydawanego aplikacji do resetu kompilacji i danych.
- **Dlaczego:** :app:generateBaselineProfile z argumentem pochodzącym z variant.testedApplicationId zatrzymało obie metody na kontroli izolacji. AAPT potwierdziło prawidłowy pakiet APK; po jawnym argumencie ART uruchomił zbieranie. Nie przypisujemy przyczyny konkretnemu błędowi AGP bez dowodu. Przy okazji rzeczywisty przebieg wykrył błąd instrumentacji: całkowite dzielenie szerokości zaokrąglonego kafelka 4 kolumn dawało 3. Zaokrąglenie ilorazu do najbliższej liczby oraz oczekiwanie na koniec przejścia okna wyboru zachowują sprawdzanie rzeczywistej gęstości, bez zmiany gestów aplikacji.

### D-255 · Odczyt uchwytu przed jego ukryciem (etap C7 · część 1/2)
- **Decyzja:** Tylko na czas gestu uchwytu instrumentacja wyłącza automatyczne oczekiwanie UI Automatora na ciszę dostępności i przywraca je w finally. Uchwytu szuka w warstwie będącej rodzeństwem siatki, bez przechodzenia przez wszystkie kafelki. Nadal odczytuje rzeczywiste granice przed gestem i po każdym kierunku oraz sprawdza oba końce toru. Aplikacja zachowuje ukrywanie po 1500 ms; GridJourneyTest powtarza pełną sekwencję 4/12 i szczypanie dwukrotnie.
- **Dlaczego:** Przebiegi generatora zatrzymywały się przy wyszukiwaniu uchwytu 12 kolumn po przewinięciu. Log pokazał przechodzenie przez 253 dzieci siatki, w tym nieaktualne węzły w trakcie ruchu, przed dojściem do uchwytu. [UI Automator](https://developer.android.com/reference/androidx/test/uiautomator/UiDevice.html) domyślnie dodatkowo czeka na uspokojenie ekranu. Wyszukiwanie lokalne odwzorowuje chwytanie widocznego uchwytu; nie omija interfejsu ani asercji położenia i nie wydłuża widoczności kontrolki.
- **Sprawdzenie:** Sama zmiana wyszukiwania nie wystarczyła. Krótki test i podgląd wykazały, że pierwsze przewinięcie 12 kolumn rozpoczynało się jeszcze podczas animacji zmiany gęstości, która blokuje gesty. Instrumentacja czeka teraz również na zniknięcie istniejącej warstwy grid_zoom_transition po wyborze gęstości i każdym szczypaniu. GridJourneyTest przeszedł na POCO w 91,31 s; nie zmieniono zachowania aplikacji.

### D-256 · Pominięcie kafelków przy odczycie uchwytu (etap C7 · część 1/2)
- **Decyzja:** Instrumentacja odczytuje granice uchwytu bezpośrednio z aktualnego drzewa dostępności, odświeżając węzły i omijając poddrzewo photos_content. Na pojawienie się uchwytu czeka najwyżej 1 s. Sprawdza pakiet aktywnego okna, zachowuje fizyczny gest i obie asercje położenia. Generator wykonuje gesty przed startem, aby ewentualny błąd scenariusza ujawnić przed wielominutowym zbieraniem startu.
- **Dlaczego:** Wznowiona seria 2026-11-15 wykazała 1,87 s między rozpoczęciem wyszukiwania a gestem przy 12 kolumnach, mimo zawężenia przez UiObject2.children. To przekracza 1500 ms widoczności uchwytu; poprzedni dwukrotny test nie ujawnił tego opóźnienia. Jawne pominięcie poddrzewa usuwa koszt zależny od liczby kafelków, bez zmiany czasu ukrywania, dostępu do wewnętrznego stanu aplikacji ani osłabiania kontroli gestów.
- **Sprawdzenie:** GridJourneyTest po korekcie przeszedł na POCO 2026-11-15 w 92,335 s, z dwoma pełnymi przebiegami 4/12 i szczypania.

### D-257 · Odzyskanie ukończonego profilu po przerwaniu (etap C7 · część 1/2)
- **Decyzja:** Zachowujemy niezmieniony profil gestów z 2026-11-15, który osiągnął stabilność po sześciu przebiegach. Uruchamiamy tylko brakującą metodę startup. Lokalny skrypt inicjalizacji Gradle przywraca artefakt gestów do katalogu kolektora po sprawdzeniu SHA-256; wtyczka wykonuje standardowe scalenie i zapis profili do źródeł w trybie częściowym. Nie poprawiamy ręcznie reguł profilu ani wyników testów.
- **Dlaczego:** Przerwanie sesji nastąpiło już po zapisaniu profilu gestów na telefonie, ale przed zakończeniem startu i wytworzeniem końcowego raportu UTP. Ponowne zbieranie gestów traciłoby potwierdzony wynik. Kod aplikacji i scenariusze są takie same; [kolektor AndroidX](https://github.com/androidx/androidx/blob/androidx-main/benchmark/baseline-profile-gradle-plugin/src/main/kotlin/androidx/baselineprofile/gradle/producer/tasks/CollectBaselineProfileTask.kt) zachowuje profile innych metod, gdy podano filtr class. Po scaleniu usuwamy lokalną kopię dużego profilu, pozostawiając sumę i mały skrypt odzyskania.

### D-258 · Uzgodnione instalacje i pomiary bez reinstalacji (etap C7 · część 1/2)
- **Uwaga właściciela (2026-11-16):** Każda instalacja na MIUI wymaga ręcznej zgody w krótkim czasie; powtarzanie instalacji zmusza właściciela do ciągłego pilnowania telefonu.
- **Decyzja:** Agent przygotowuje build, uzgadnia moment i liczbę monitów, a po odrzuceniu nie ponawia instalacji automatycznie. Dotyczy to także Gradle i reinstalacji wykonywanych wewnątrz narzędzi. Sam INSTALL_FAILED_USER_RESTRICTED nie jest dowodem błędnej konfiguracji MIUI. Reguła trafia do AGENTS.md; test-android-device.ps1 domyślnie sprawdza hashe już zainstalowanych APK, a instalację włącza tylko jawne -InstallApks po uzgodnieniu dwóch potwierdzeń.
- **Decyzja:** run-grid-benchmarks.ps1 nie instaluje ani nie usuwa APK. Sprawdza hashe obu pakietów, przygotowuje profil przez ProfileInstallReceiver (wymagany wynik 1), kompiluje speed-profile i kontroluje filtr ART przed/po każdej metodzie. W pomiarach przekazuje androidx.benchmark.compilation.enabled=false. Osobna późniejsza faza Verify zapisuje plik pomijania instalacji profilu (wynik 10), wymusza filtr verify i mierzy zimny start. Każda metoda zapisuje wynik osobno; błąd zatrzymuje serię bez ponowień. Przygotowano i sprawdzono procedurę na komputerze; pełny przebieg na telefonie wymaga uzgodnionej instalacji brakującego pakietu .benchmark.
- **Dlaczego:** Na referencyjnym Androidzie 13 reset Macrobenchmark 1.5.0 może usuwać i reinstalować aplikację przed kolejnym scenariuszem. Wyłączenie kompilacji biblioteki jest [obsługiwanym argumentem AndroidX](https://developer.android.com/jetpack/androidx/releases/benchmark), lecz wyłącza też jej sprawdzanie profilu; dlatego skrypt wymaga osobnych dowodów. Kody odpowiedzi są określone w [ProfileInstaller](https://developer.android.com/reference/androidx/profileinstaller/ProfileInstaller). Sprawdzono gałąź resetAndCompile w używanym lokalnym AAR, nie tylko dokumentację.
- **Granica pomiaru:** To korekta procedury D-253: stan kompilacji przygotowuje skrypt, a nazwy None/Partial w klasach testów nie opisują wykonanego resetu. Seria zachowuje dane, cache i profile ART pomiędzy metodami; Verify nie jest świeżą instalacją bez profilu. Raport musi oznaczać ręczne speed-profile/verify, kolejność i ograniczenie porównania. Nie łączymy ich z wcześniejszym wynikiem szczypania w jedną jednorodną serię ani nie ogłaszamy na tej podstawie spełnienia D-034.
- **Sprawdzenie na telefonie (2026-11-16):** Właściciel uzgodnił jedną instalację celu. Siedem scenariuszy po trzy powtórzenia przeszło na tej samej instalacji, z potwierdzonymi filtrami speed-profile/verify, bez dalszych monitów i ponowień. Po sprzątaniu, w osobno uzgodnionym momencie, zainstalowano zwykły release i sprawdzono hash oraz uruchomienie. Wyniki z ograniczeniami są w docs/TESTY-WYDAJNOSCI-SIATKI.md; D-034 pozostaje otwarte.

### D-259 · Spójny odczyt dużej siatki (etap C7 · część 2/2)
- **Decyzja:** Każda emisja projekcji Zdjęć odczytuje indeks w jednej transakcji Room. Zachowujemy to samo zapytanie, sortowanie i obserwację tabel.
- **Dlaczego:** Zwykły release na POCO wyświetlił błąd indeksu, a log Androida wskazał brak wiersza 1238 w oknie kursora. Ponowienie odsłoniło siatkę. Transakcja zapewnia tę samą migawkę również przy dopełnianiu okna podczas równoległej synchronizacji. Sam zapis dziennika nie pozwala wskazać zapisu, który wystąpił podczas odczytu. [Kontrakt Room](https://developer.android.com/reference/androidx/room/Transaction) przewiduje transakcję dla wyników przekraczających jedno okno kursora.
- **Zastąpione przez D-372:** projekcja Zdjęć czyta indeks stronami mieszczącymi się w jednym oknie kursora, bez transakcji.

### D-260 · Koszt zwykłego kafelka i wstrzymanych odczytów (etap C7 · część 2/2)
- **Decyzja:** Tworzymy animację zaznaczenia dopiero po zmianie stanu danego kafelka, animację znaczka przy zmianie Ulubionych, a osobną warstwę rysowania tylko podczas pomniejszenia. Kolejka miniatur sprawdza pauzę przed mapowaniem widocznych elementów i rzędów wyprzedzenia.
- **Dlaczego:** W 12 kolumnach zwykły release przed poprawkami miał P95 53,85 ms przy 60 Hz i 33,03 ms przy 120 Hz na rzeczywistej galerii. Każdy nowy kafelek wykonywał przygotowanie animacji zaznaczenia i znaczka oraz tworzył warstwę także podczas zwykłego przeglądania. Podczas ruchu z wstrzymanym ładowaniem kod przeliczał rzędy tylko po to, by wysłać pustą kolejkę. Zmiany zachowują sprężyny podczas rzeczywistych zmian i reguły kolejki; sam odczyt kodu nie rozdziela kosztu CPU siatki, danych i JankStats.

### D-261 · Pomiar zwykłego release na prawdziwej galerii (etap C7 · część 2/2)
- **Decyzja:** Rzeczywistą galerię mierzymy przez ADB na podpisanym wydaniu: trzy zimne starty i po trzy przewinięcia wstęgi przy 4 i 12 kolumnach. Bierzemy czas systemowego Fully drawn i ramki gfxinfo z zakończoną pracą GPU. Gęstość i pozycję weryfikujemy na drzewie dostępności, zapisujemy tylko statystyki. Wyboru 120 Hz dokonujemy z ekranu MIUI, sprawdzamy aktywny tryb SurfaceFlingera i przywracamy poprzednie ustawienie. Osobna seria Macrobenchmark pozostaje na danych demo-media.
- **Dlaczego:** Instrumentacja Macrobenchmark jest ograniczona do izolowanego pakietu zgodnie z D-254 i D-258. Pomiar systemowy pozwala użyć podpisanego wydania z uprawnieniami właściciela, bez kopii plików, resetu danych lub kompilacji i bez JankStats. Metoda korzysta z innych metryk niż Macrobenchmark. [Dokumentacja gfxinfo](https://developer.android.com/tools/dumpsys).

### D-262 · Zmierzone odstępstwo wydajności przy zamknięciu C (etap C7 · część 2/2)
- **Decyzja:** Zachowujemy D-259/D-260. C zamykamy na zmierzonym odstępstwie od D-034. Wymagania 400 ms i mniej niż 1% klatek powyżej 8,3 ms pozostają celami. Otwarcie przeglądarki i przewijanie albumu nadal należą do D7/E1.
- **Dlaczego:** Na danych demonstracyjnych przy ręcznym speed-profile mediana startu wyniosła 626,24 ms, a odsetek klatek z samym CPU powyżej 8,3 ms przy zwykłym przewijaniu wyniósł 10,98% dla 4 i 100% dla 12 kolumn. P95 CPU spadł odpowiednio do 9,68 i 26,22 ms, a przy uchwycie 12 do 85,80 ms. W śladach przewijania i uchwytu koszt wątku FrameMetrics był mały w stosunku do UI, renderowania i wykonawców indeksu. Nie ustalono wpływu wyłączenia JankStats na ogon rozkładu. Pomiar rzeczywistej galerii i powtórzona luka uchwytu 4 kolumn są zapisane w docs/TESTY-WYDAJNOSCI-SIATKI.md.

### D-263 · Strony i podgląd Przeglądarki (etap D1 · część 1/3)
- **Decyzja:** Przeglądarka używa bieżącej kolejności siatki, a nawigacja zapamiętuje identyfikator ostatniej ustalonej strony oraz bieżący stan interfejsu. Element, który wypadł z siatki, zamyka Przeglądarkę. Kafelek przekazuje gotowy obraz z RAM. Przeglądarka dekoduje obraz do rozmiaru okna dla bieżącej strony i po jednym sąsiedzie z każdej strony, z dwoma równoczesnymi odczytami. Pełna rozdzielczość do powiększeń dojdzie w D1 3/3.
- **Decyzja:** Dolny pasek w tej części daje dostępną akcję ukrycia interfejsu, dodatkowo do tapnięcia elementu. Opcje, Ulubione, Usuń i Wyślij do Ciemni pojawią się wraz z działaniami w D3, D4, F i T.
- **Dlaczego:** Zapamiętane ID pozwala wrócić do tego samego elementu po odtworzeniu aktywności. Ograniczony rozmiar dekodowania i zakres stron chronią pamięć przy dużych zdjęciach. Akcja ukrycia zapewnia cel dotykowy i opis dla czytnika ekranu.

### D-264 · Data i źródło bieżącej strony (etap D1 · część 1/3)
- **Decyzja:** Nagłówek obserwuje jeden rekord indeksu po ID wraz z zapamiętaną etykietą i ikoną źródła. Datę pokazuje w lokalnej strefie, a godzinę wyłącznie wtedy, gdy źródło daty ją określiło. Zrzut bez rozpoznanego pakietu pokazuje sam typ. Aparat rozpoznajemy po znanym pakiecie lub standardowym folderze przy braku etykiety, a pobranie po folderze Download i znanej aplikacji.
- **Dlaczego:** Ikony i etykiety nie obciążają projekcji całej siatki. Nazwa pakietu może przetrwać odinstalowanie aplikacji, ale surowy identyfikator nie jest czytelną etykietą źródła.

### D-265 · Tapnięcie i przytrzymanie kafelka (etap D1 · część 1/3)
- **Decyzja:** Kafelek otwiera element po zwolnieniu krótkiego tapnięcia. Początek dotyku pozostaje dostępny dla mechanizmu zaznaczania siatki i przewijania. Czytnik ekranu wywołuje tę samą akcję przez semantykę kafelka.
- **Dlaczego:** Test na POCO wykazał, że standardowa obsługa kliknięcia kafelka blokowała istniejące przytrzymanie, które zaczyna zaznaczanie zakresu.

### D-266 · Kafelek i zachowanie miejsca powrotu (etap D1 · część 2/3)
- **Decyzja:** Siatka pozostaje pod Przeglądarką w tym samym miejscu, z wstrzymanym ładowaniem i poza drzewem dostępności. Geometria pochodzi z widocznego kafelka o danym ID. Animacja otwarcia korzysta z obrazu dostępnego w RAM; przy jego braku podgląd otwiera się od razu. Powrót bez widocznego kafelka wygasza podgląd i zachowuje pozycję siatki.
- **Dlaczego:** Po przejściu do sąsiada jego kafelek może leżeć poza ekranem. Przewinięcie do niego zmieniłoby zapamiętane miejsce w siatce. Zachowanie źródłowego przycięcia pozwala także otworzyć kafelek częściowo widoczny przy brzegu.

### D-267 · Rozpoznanie i próg zamknięcia w dół (etap D1 · część 2/3)
- **Decyzja:** Gest przejmuje ruch jednego palca, jeśli po przekroczeniu tolerancji dotyku przeważa kierunek w dół. Zwolnienie po drodze co najmniej 20% wysokości Przeglądarki, ograniczonej do 120 dp, zamyka bieżącą stronę. Krótszy lub anulowany gest wraca sprężyną. Skala animacji 0 zachowuje reakcję na dotyk i natychmiast kończy ruch po zwolnieniu.
- **Dlaczego:** Rozpoznanie kierunku zachowuje poziome przesuwanie stron, a ograniczenie odległości pozwala zamknąć podgląd także na wysokim ekranie. Dodatkowy palec przerywa rozpoznany gest, pozostawiając miejsce na szczypanie z D1 3/3.

### D-268 · Obciążenie komputera właściciela (etap D1 · część 3/3)
- **Decyzja:** Lokalne buildy, testy i commity uruchamiamy pojedynczo w skrypcie PowerShell z priorytetem poniżej normalnego. Gradle i Cargo mają po jednym zadaniu równoległym, JVM widzi dwa procesory, a kompilator Kotlina pracuje w jednorazowym procesie Gradle. Pomiary wymagające pełnych zasobów uzgadniamy z właścicielem.
- **Dlaczego:** Właściciel korzysta z komputera równocześnie z agentem. Dotychczasowe polecenia mogły korzystać z domyślnej równoległości narzędzi i zostawiać demony po buildzie.

### D-269 · Aktualność README (etap D1 · część 3/3)
- **Decyzja:** Przy zamknięciu każdego etapu lub części sprawdzamy `README.md` i aktualizujemy opis funkcji, instalacji oraz wersji, gdy się zmieniły. Odnośniki do pobrania prowadzą do listy wydań, która uwzględnia wydania wstępne. Pełna instrukcja powstaje w W zgodnie z D-016 i D-104.
- **Dlaczego:** Między wydaniami 0.3.3 i 0.5.0 postęp trafiał do `STATUS.md` i `CHANGELOG.md`, a strona repozytorium nadal opisywała pustą galerię.

### D-270 · Powiększenie widocznego fragmentu (etap D1 · część 3/3)
- **Decyzja:** W zakresie D-020 zastępujemy Telephoto dekoderem obszarów Androida i własną geometrią. Bazowy podgląd ma rozmiar ekranu. Powiększona, ustalona strona dekoduje najwyżej jeden widoczny fragment z marginesem 15% na stronę, z próbkowaniem potęgą dwójki i limitem 4 194 304 pikseli wyniku. Odczyty pomijają przestarzałe pośrednie pozycje. Format bez dekodowania obszarowego nadal można powiększyć z podglądu.
- **Decyzja:** Podwójne tapnięcie przełącza dopasowanie do ekranu i 2,5× wokół miejsca dotyku. Szczypanie ma zakres 1–8×. Przy powiększeniu jeden palec przesuwa zdjęcie do jego granic. Przy dopasowaniu jeden palec zachowuje przesuwanie między elementami i zamknięcie w dół. Czytnik ekranu ma akcję powiększenia lub oddalenia.
- **Dlaczego:** Jeden stan geometrii pozwala pogodzić przybliżenie z istniejącym powrotem do kafelka i rozpoznaniem kierunku gestu. Próbkowanie i ograniczenie obszaru uniezależniają rozmiar bitmapy od liczby megapikseli pliku. [BitmapRegionDecoder](https://developer.android.com/reference/android/graphics/BitmapRegionDecoder)

### D-271 · Animacja na ustalonej stronie (etap D1 · część 3/3)
- **Decyzja:** GIF i animowany WebP rozpoznajemy po nagłówku dekodera. Sąsiedzi zachowują pierwszą klatkę jako podgląd. Ustalona strona na pierwszym planie odtwarza zapętloną animację w rozmiarze okna. Powiększenie skaluje bieżącą klatkę razem z jej animacją. Przesuwanie między stronami, zamknięcie i przejście do tła zatrzymują odtwarzanie.
- **Dlaczego:** Tylko jeden obraz utrzymuje aktywny dekoder animacji, a pierwsza klatka pozostaje dostępna dla przejścia z kafelka i powrotu. [AnimatedImageDrawable](https://developer.android.com/reference/android/graphics/drawable/AnimatedImageDrawable)

### D-272 · Osadzony klip zdjęcia ruchomego (etap D1 · część 3/3)
- **Decyzja:** Dla zdjęcia ruchomego oznaczonego w indeksie zakres końcowego wideo wyznacza katalog XMP Motion Photo albo starszy `MicroVideoOffset`. Przytrzymanie lub akcja czytnika ekranu odtwarza klip jeden raz bez dźwięku. Zakończenie, zmiana strony, zamknięcie i przejście do tła przywracają zdjęcie.
- **Decyzja:** Ten klip odtwarza systemowy MediaPlayer bezpośrednio z zakresu deskryptora, bez kopiowania i bez osobnego pliku. Pełny odtwarzacz filmów pozostaje w D2. Plik bez obsługiwanego zakresu lub z nieczytelnym wideo nadal otwiera się jako zdjęcie.
- **Dlaczego:** Zakres bajtów oddziela klip od zdjęcia i innych części kontenera. Tryb niemy zapewnia przewidywalny odsłuch przy przytrzymaniu. [Motion Photo 1.0](https://developer.android.com/media/platform/motion-photo-format)

### D-273 · Równoległe CI Androida, pomijanie samej dokumentacji i pilnowanie czasu (poza etapem, na prośbę właściciela)
- **Decyzja:** Zadanie android dzielimy na trzy równoległe zadania z `--parallel`: android-release (`assembleRelease` z lintVital, apksigner, artefakt), android-test (`test verifyModuleBoundaries assembleDebug`) i android-lint (`lintDebug`). Sekrety podpisu dostaje tylko android-release. Pamięć setup-java zastępuje actions/cache z osobnym kluczem dla każdej części i odtwarzaniem po prefiksie. Kontrole pozostają te same.
- **Decyzja:** Push zmieniający tylko `docs/` i pliki `*.md` nie uruchamia CI. Wyjątkami są dokumenty czytane przez build lub testy: `docs/DESIGN.md`, `docs/PROTOCOL.md`, `docs/TESTY-PROTOKOLU.md`, `docs/img/` i `THIRD_PARTY_NOTICES.md`. `STATUS.md` i `CHANGELOG.md` traktujemy jako dokumentację: limit `STATUS.md` sprawdza hook repo-guard, a `CHANGELOG.md` workflow wydania.
- **Decyzja:** Limit to 10 minut na zadanie CI, a próg interwencji 8 minut. Agent sprawdza czasy na początku sesji przez `tools/ci-times.ps1` i skraca CI na końcu pracy (AGENTS.md, reguły 20 i 21). Zastąpione przez D-330.
- **Dlaczego:** Android trwał 9:10–10:18 w jednym zadaniu bez `--parallel`. Profil Gradle pokazał R8 255 s, gdy dzielił proces z lintem, wobec 106 s osobno, oraz dwie analizy lint po sobie. Na gałęzi próbnej jedno zadanie z `--parallel` trwało 6:21, a docelowe trzy równoległe zadania najwyżej 4:52 przy ciepłym cache (release 4:52, test 2:24, lint 2:39) i 6:22 przy pustym. Pamięć setup-java nie miała odtwarzania po prefiksie, więc każda zmiana `*.gradle.kts` pobierała wszystkie zależności od nowa. Podział zwiększa łączne minuty runnera o około 1 minutę na push, ale pomijanie pushy z samą dokumentacją z nawiązką to równoważy.

### D-274 · Odtwarzacz filmu na ustalonej stronie (etap D2 · część 1/2)
- **Decyzja:** Używamy Media3 ExoPlayer 1.11.1 z D-020, bez biblioteki interfejsu. Jeden odtwarzacz należy do ustalonej strony filmu, a przy przewijaniu, zamknięciu lub przejściu aplikacji do tła jest zwalniany. Przed pierwszą klatką widać podgląd, a TextureView zachowuje proporcje filmu i pozwala przesuwać obraz z gestem. Odtwarzanie uruchamia przycisk pośrodku, a podczas odtwarzania przycisk Wstrzymaj jest u dołu. Tryb immersyjny chowa przyciski.
- **Dlaczego:** Podgląd filmu zachowuje zwykłe gesty Przeglądarki i ogranicza się do jednego aktywnego dekodera. Przycisk poza środkiem podczas odtwarzania nie zasłania środka filmu.

### D-275 · Wyciszenie globalne i pozycja wersji filmu (etap D2 · część 1/2)
- **Decyzja:** Ikonka dźwięku używa listy ścieżek Media3 przed odtworzeniem. Wyciszenie należy do ustawień DataStore. Prędkość wraca do 1× przy ponownym otwarciu filmu. Włączenie dźwięku przy zerowej głośności multimediów pokazuje komunikat w Przeglądarce.
- **Decyzja:** Pozycja filmu dłuższego niż 30 s trafia do Room przy wstrzymaniu, opuszczeniu strony, przejściu do tła lub zakończeniu. Zapis wiążemy z ID, generacją, czasem modyfikacji i rozmiarem filmu. Po naturalnym końcu film wraca do początku; po powrocie zawsze czeka na Odtwórz.
- **Decyzja:** Ikonka dźwięku ma 32 dp i cel dotyku 48 dp. Tło aktywnej ikonki ma krycie 42% (DS-EKRANY-6 podaje 40%), a w stanie bez ścieżki ma 65%. Test sprawdza kontrast 3:1 także na białej klatce (DS-DOSTEP-1).
- **Dlaczego:** DataStore zachowuje wspólny wybór, a osobna tabela pozycji pozwala wznowić dowolny długi film bez wywoływania odczytu całej siatki. Spóźniony zapis nie może nadpisać pozycji nowszej wersji pliku.

### D-276 · Klatki kluczowe i pamięć Paska klatek (etap D2 · część 2/2)
- **Decyzja:** Systemowy `MediaMetadataRetriever` próbuje 15 równo rozłożonych pozycji z `OPTION_CLOSEST_SYNC`. Zapisujemy jeden obraz WebP z kwadratami 72 px w osobnym katalogu z limitem 64 MiB i pamięcią RAM 4 MiB. Używamy klucza wersji pliku miniatury oraz istniejącego atomowego zapisu i usuwania najdawniej używanych wpisów.
- **Dlaczego:** Jeden odczyt z pamięci podręcznej wystarcza do pokazania całego paska. Dekodowanie poza wątkiem UI i sprawdzanie anulowania między klatkami ograniczają pracę po zmianie filmu. Brak dekodowalnych klatek nie zapełnia pamięci podręcznej. [MediaMetadataRetriever](https://developer.android.com/reference/android/media/MediaMetadataRetriever)

### D-277 · Przewijanie filmu na pauzie (etap D2 · część 2/2)
- **Decyzja:** Przeciąganie wstrzymuje odtwarzanie i na czas gestu włącza tryb przewijania Media3 z `CLOSEST_SYNC`. Po puszczeniu, tapnięciu albo ustawieniu pozycji przez czytnik ekranu ten sam odtwarzacz wykonuje `EXACT` i pozostaje na pauzie. Anulowanie gestu wraca do pozycji sprzed przeciągania. Haptyka daje jeden lekki sygnał, kiedy ruch przekracza granicę pełnej sekundy.
- **Dlaczego:** Pasek jest poza obszarem pagera i gestu zamykania, więc ruch znacznika nie zmienia elementu. Jedna powierzchnia wideo pokazuje podgląd i końcową klatkę bez drugiego odtwarzacza. Tryb szybkiego przewijania działa jedynie podczas przeciągania. [Media3 Scrubbing mode](https://developer.android.com/media/media3/exoplayer/scrubbing)

### D-278 · Systemowe akcje dla bieżącego elementu (etap D3)
- **Decyzja:** Tapeta jest dostępna dla zdjęć i otwiera kadrowanie przez `WallpaperManager`. Udostępnij i Otwórz za pomocą używają systemowego wyboru aplikacji oraz identyfikatora URI MediaStore z tymczasowym dostępem do odczytu. Arkusz jest związany z ustaloną stroną Przeglądarki.
- **Dlaczego:** Kadrowanie i wybór ekranu pozostają po stronie systemu. Odbiorca dostaje dostęp do wskazanego elementu po wyborze użytkownika. [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager#getCropAndSetWallpaperIntent(android.net.Uri)) i [udostępnianie w Androidzie](https://developer.android.com/training/sharing/send).

### D-279 · Szczegóły odczytywane po otwarciu arkusza (etap D3)
- **Decyzja:** Szczegóły obserwują jeden rekord indeksu i uzupełniają go odczytem nagłówków pliku poza wątkiem interfejsu. Pełna ścieżka pochodzi z MediaStore, a GPS zdjęcia wymaga przyznanego dostępu do lokalizacji mediów. Dane bez odczytu mają stan „Brak danych”.
- **Decyzja:** Porównujemy daty EXIF, MediaStore, nazwę pliku i modyfikację. Dla dwóch znanych chwil próg jest ściśle większy od minuty. Datę bez godziny porównujemy według lokalnego dnia.
- **Dlaczego:** Rozmiar indeksu i koszt otwarcia Przeglądarki nie rosną o dane aparatu, kolorów i GPS. Porównanie dnia nie traktuje technicznego południa z nazwy WhatsAppa jako czasu wykonania. [Dostęp do lokalizacji mediów](https://developer.android.com/training/data-storage/shared/media#location).

### D-280 · Przełączanie Ulubionych dla elementu i zaznaczenia (etap D4)
- **Decyzja:** Room przełącza znacznik dla ustalonej strony Przeglądarki albo zaznaczonych elementów. Przy mieszanym stanie uzupełnia brakujące znaczniki, zachowując daty istniejących. Gdy wszystkie wybrane elementy są w Ulubionych, usuwa ich znaczniki. Brakujące rekordy pomija.
- **Dlaczego:** Wybór kierunku i zapis w jednej transakcji dają spójny wynik także przy szybkich kolejnych akcjach. Zapytania w porcjach po 900 identyfikatorów mieszczą się w limicie parametrów SQLite. Ten sam stan indeksu zasila znaczki i przyciski, a haptyka odpowiada zapisanemu wynikowi.

### D-281 · Podgląd elementu przekazanego przez Androida (etap D5)
- **Decyzja:** `ACTION_VIEW` obsługuje zdjęcia i filmy przekazane jako `content://`. Przeglądarka używa oryginalnego URI przez cały czas podglądu i może się otworzyć przed pierwszym uruchomieniem galerii. Wstecz zamyka aktywność otwartą przez nadawcę. Gdy Android dostarczy kolejne żądanie do istniejącej aktywności galerii, zamknięcie przywraca jej ekran.
- **Decyzja:** Rozpoznanie elementu używa identyfikatora MediaStore i faktycznego wolumenu, także po systemowym odwzorowaniu URI dokumentu, gdy jest dostępne. Sąsiedzi pochodzą z widocznej części jego albumu w bieżącym sortowaniu. Uprawnienia do typów mediów ograniczają dostępne sąsiednie strony. Bez dopasowania podgląd otwiera jeden element bez zapisu w indeksie, zapamiętywania pozycji filmu i buforowania Paska klatek poza podglądem.
- **Dlaczego:** URI nadawcy daje dostęp do konkretnego pliku. Identyfikator bez wolumenu ani nazwa pliku nie wystarczają do znalezienia właściwego albumu. [Systemowe odwzorowanie URI dokumentu](https://developer.android.com/reference/android/provider/MediaStore#getMediaUri(android.content.Context,%20android.net.Uri)).

### D-282 · Renderowanie i publikacja kopii ze Znakiem wodnym (etap D6)
- **Decyzja:** Podgląd i kopia korzystają z tej samej geometrii napisu. Tekst startuje na środku, rozmiar to 1–15% krótszego boku, a 60% przezroczystości daje 40% krycia. Presety korzystają z tabeli indeksu i czasu ostatniego użycia. Zapis pod tą samą nazwą aktualizuje preset.
- **Decyzja:** GIF, BMP i TIFF dają PNG, pozostałe formaty spoza listy właściciela dają PNG z przezroczystością lub JPEG 95 dla obrazu nieprzezroczystego. Przy animacji lub zdjęciu ruchomym kopia zawiera klatkę nieruchomą. Przenosimy znaczniki EXIF opisujące wykonanie i autora, w tym dostępne GPS. Metadane miniatury, XMP i dane zależne od kodowania obrazu nie przechodzą do kopii.
- **Decyzja:** Kopię zapisujemy obok oryginału przez MediaStore w jego wolumenie i folderze. Publikacja następuje po zapisie pełnego obrazu i EXIF. Zgodność SHA-256 z kopią o tej samej nazwie oznacza pominięcie. Gdy URI zewnętrznego zdjęcia nie wskazuje folderu MediaStore, aplikacja zgłasza brak dostępu do miejsca zapisu.
- **Dlaczego:** Oryginał i istniejące kopie zachowują zawartość, a galeria nie widzi przerwanego zapisu. Jeden pełnowymiarowy obraz w pamięci ogranicza koszt serii. [Zapisywanie mediów w Androidzie](https://developer.android.com/training/data-storage/shared/media) i [ExifInterface](https://developer.android.com/reference/androidx/exifinterface/media/ExifInterface).

### D-283 · Data kopii bez daty EXIF (etap D6)
- **Decyzja:** Gdy brakuje oryginalnej daty EXIF, kopia otrzymuje wiarygodny czas ustalony przez Politykę dat, w UTC z milisekundami. Datę bez godziny zachowuje nazwa pliku z dopiskiem Znaku wodnego.
- **Dlaczego:** Skaner Androida może przeliczyć pole MediaStore po publikacji. Data zapisana w EXIF zachowuje miejsce zdjęcia na osi czasu po ponownym skanowaniu, a nazwa pliku z samą datą nie przypisuje zdjęciu godziny. [Skaner mediów Androida](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/refs/heads/master/src/com/android/providers/media/scan/ModernMediaScanner.java).

### D-284 · Pierwsza klatka z ruchem Przeglądarki (etap D7)
- **Decyzja:** Mierzymy osobno tapnięcie w stałe zdjęcie demonstracyjne i Wstecz, po trzy powtórzenia na minifikowanym wariancie benchmarkRelease na POCO. Filtr ART przygotowuje skrypt D-258. Ślad aplikacji oddziela pierwszy rysunek, pierwszy ruch i zakończenie przejścia; dodatkowo zapisujemy czasy CPU i spóźnienia klatek.
- **Dlaczego:** Samo pojawienie się węzła Przeglądarki albo pierwsze narysowanie miniatury nie dowodzi ruchu. Znacznik zmienionego postępu istnieje wyłącznie przy animacji z kafelkiem, a jego brak kończy próbę błędem. Przedział obsługa akcji → rysowanie mierzy reakcję aplikacji; za osobne etapy odpowiadają dostarczenie zdarzenia i prezentacja przez system.

### D-285 · Odstępstwo czasu rozpoczęcia animacji (etap D7)
- **Decyzja:** D7 i kategorię D zamykamy na wykonanym benchmarku oraz odstępstwie przewidzianym przez D-034. Zostawiamy cel ruchu w pierwszej klatce i dług dotyczący uruchomienia animacji. Pomiary podpisanej Kliszy 0.5.0 na rzeczywistej galerii ograniczamy do statystyk systemowych.
- **Dlaczego:** Na POCO pierwsza klatka z ruchem pojawiła się jako trzecia w każdej z trzech prób otwarcia. Mediana czasu od obsługi tapnięcia to 62,90 ms. Pierwszy rysunek pojawia się wcześniej (33,79 ms), więc do dalszej diagnostyki pozostają zarówno czas pierwszego rysowania, jak i uruchomienie ruchu. Oba scenariusze z KL-WYDAJNOSC-2 przeszły. Dane i warunki są w docs/TESTY-WYDAJNOSCI-PRZEGLADARKI.md.

### D-286 · Widoczność albumów i stan ich siatki (etap E1)

- **Decyzja:** Liczniki, okładki i zawartość albumów używają tej samej widoczności co Wstęga. Niepusty album wybiera zapisaną okładkę, jeśli element wciąż należy do jego widocznej siatki. Zastępuje ją najnowszym widocznym elementem, gdy ten warunek przestaje być spełniony. Puste własne albumy tworzone w bazie dojdą z E2 · część 3/3.
- **Decyzja:** Układ listy, liczba kolumn okładek i sortowanie sekcji to wspólne preferencje. Wnętrze albumu dziedziczy globalną gęstość, a brakujące pola sortowania dziedziczą globalną parę do chwili zapisania wyboru dla albumu. Kolekcje używają globalnej pary; zmiana źródła zrzutów przewija siatkę do początku, a powrót z Przeglądarki zachowuje filtr i miejsce. Źródło bez zapisanej ikony ma ikonę kolekcji, a źródło bez etykiety pokazuje identyfikator pakietu.
- **Decyzja:** W menu albumu dostępne są Sortuj i oznaczenia folderów z B5. Kosz i Prywatne otwierają stany puste do F2 i E5. Ustawianie okładki i nazwy, ukrywanie, operacje na plikach i archiwizacja dochodzą w przypisanych etapach planu.
- **Dlaczego:** Wspólne zapytania widoczności zapobiegają rozbieżnościom pomiędzy okładką, licznikiem i siatką. Osobny zapis pozwala zmienić kolejność wybranego albumu, zachowując Wstęgę. Ograniczenie menu do działających akcji stosuje zasadę z LOOP-1.

### D-287 · Wątek odtwarzacza i gotowość zakładki w pomiarze (etap E1)

- **Decyzja:** Odczyt pozycji pozostaje operacją zawieszaną. Utworzenie odtwarzacza, rejestracja cyklu życia i zwolnienie zasobów odbywają się w kontekście głównego wątku. Scenariusz Macrobenchmark odczekuje na ustalenie pagera przed wyborem okładki, poza mierzonym przewijaniem.
- **Dlaczego:** W serii na POCO odczyt Room wznowił inicjalizację filmu na wątku dyskowym i ExoPlayer odrzucił wywołanie. Osobna próba otworzyła poprawny album po ustaniu animacji, podczas gdy automat znalazł i tapnął przesuwający się kafelek przed końcem przejścia.

### D-288 · Zmierzone odstępstwo przewijania albumu (etap E1)

- **Decyzja:** E1 dokumentuje wydajność przewijania na urządzeniu referencyjnym jako odstępstwo. Kryterium D-034 dla siatki to mniej niż 1% klatek powyżej 8,3 ms.
- **Dlaczego:** Trzy próby w albumie demonstracyjnym przy 120 Hz na POCO dały P95 CPU 10,44 ms i 193 z 1737 klatek z samym CPU ponad 8,3 ms (11,11%). Warunki i odsetek klatek po terminie są w docs/TESTY-ZAKLADKI-ALBUMY.md.

### D-289 · Zadania wydania Androida w CI (etap E1)

- **Decyzja:** Zadanie Android release buduje podpisane APK poleceniem `:app:assembleRelease`. Pięć zadań `verifyReleaseResources` bibliotek pracuje równolegle w zadaniu Android lint. Zadanie release zachowuje weryfikację podpisu i publikację APK jako artefaktu.
- **Dlaczego:** Przekroczenie progu dało 8:12, w tym 7:26 na build i podpis. W grafie całego `assembleRelease` było 291 zadań. Zakres aplikacji ma 271, a pominięte przez niego kontrole zasobów przenieśliśmy do linta. Oddzielne AAR-y bibliotek nie były używane jako artefakty CI.
- **Sprawdzenie:** Na gałęzi `ci/e1-android-release-20261123` w przebiegu 45234741068 release przeszedł w 7:25, a lint z kontrolami zasobów w 4:15. Przebieg 45236319147 na `main` zaliczył 6/6 zadań, w tym release w 7:25 i lint w 3:01. W ostatnich pięciu przebiegach przed zmianą najdłuższy lint trwał 5:01. Są to czasy wykonania poszczególnych przebiegów, przy różnym stanie cache.

### D-290 · Katalog celów i bieżący album (etap E2 · część 1/3)

- **Decyzja:** Arkusz otwiera się z zaznaczenia i z Opcji Przeglądarki dla elementów w indeksie. Bieżący jest otwarty album albo wspólny folder zaznaczenia na tym samym wolumenie. Pozostałe foldery obejmują klasy Nieznany i Systemowy poza Aparatem. Wszystkie sekcje stosują polską kolejność nazw, a wyszukiwarka pokazuje wyniki z odsłoniętych sekcji, gdy katalog ma ponad 20 albumów.
- **Decyzja:** Folder może mieć pustą okładkę. Baza pomija niedostępne albumy, a ukryte udostępnia według ustawienia „Pokaż ukryte”. Okładki pomijają pliki prywatne, w koszu i ukryte regułą źródła. Cele folderowe i Prywatne są w tej części prezentowane bez akcji. Operacje na plikach dochodzą w części 2/3, „Nowy album” w 3/3, a zapis do Prywatnych w E5.
- **Dlaczego:** Folder pozostaje celem także bez indeksowanej okładki. Identyfikacja wspólnego źródła działa również dla Przeglądarki otwartej ze Zdjęć lub innej aplikacji.

### D-291 · Ostatnio używane i cofnięcie znaczników (etap E2 · część 1/3)

- **Decyzja:** DataStore przechowuje do ośmiu unikatowych identyfikatorów celów w kolejności użycia. „Ulubione” mają własny identyfikator i trafiają na początek po wybraniu. Cofnij usuwa wyłącznie znaczniki zapisane w tej operacji, jeśli wciąż mają zapisany przez nią czas dodania.
- **Dlaczego:** Zmiana nazwy albumu zachowuje jego miejsce, a zapis użycia nie zmienia się po cofnięciu. Sprawdzenie czasu znacznika chroni późniejsze zmiany Ulubionych.

### D-292 · Plan dodawania do folderu (etap E2 · część 2/3)

- **Decyzja:** Porównujemy SHA-256 przy zgodnym rozmiarze, także między zaznaczonymi elementami i pod różnymi nazwami. Porównanie zajętych nazw ignoruje wielkość liter. Plan liczy dodatkowe bajty osobno dla kopii i przeniesień między wolumenami. Przed zapisem powtarzamy sprawdzenie celu i wolnego miejsca na właściwym wolumenie.
- **Dlaczego:** Koszt sprawdzenia zależy od możliwych duplikatów, a ponowne sprawdzenie uwzględnia zmiany w albumie od otwarcia okienka.

### D-293 · Tożsamość i odzyskiwanie przeniesienia (etap E2 · część 2/3)

- **Decyzja:** W obrębie wolumenu aktualizujemy lokalizację istniejącego wpisu MediaStore. Między wolumenami zapisujemy i sprawdzamy SHA-256 kopii, ustawiamy czas modyfikacji i publikujemy kopię przed usunięciem pierwotnego wpisu przez `DeleteCoordinator`. Przed publikacją zapisujemy atomowo jedno oczekujące przeniesienie. Synchronizacja czeka na tę samą blokadę co operacje na plikach i przed odczytem rozlicza zapis. Gdy po przerwaniu istnieją obie opublikowane wersje, zachowujemy obie. Nowy wpis MediaStore po ukończonym przeniesieniu dostaje dotychczasowy identyfikator Kliszy, więc Ulubione, kolejka i potwierdzenia odbioru zachowują powiązanie.
- **Dlaczego:** Zmiana tożsamości w indeksie jest możliwa tylko po potwierdzeniu stanu obu stron i nie może być wyprzedzona przez obserwatora MediaStore.

### D-294 · Zakres cofania operacji na plikach (etap E2 · część 3/3)

- **Decyzja:** Cofnij obejmuje udane zapisy z danej operacji. Kopie usuwa koordynator usuwania po sprawdzeniu ścieżki i generacji MediaStore. Przeniesienie wraca przez ten sam mechanizm zapisu z zachowaniem identyfikatora Kliszy. Jeżeli pierwotną nazwę zajęto w międzyczasie, przywracany element dostaje kolejny numer, także gdy zawartość się zgadza.
- **Dlaczego:** Cofnięcie zachowuje oba elementy i ich tożsamości, gdy od zapisu zmieniła się zawartość folderu.

### D-295 · Pusty album i wybór elementów (etap E2 · część 3/3)

- **Decyzja:** Nazwę pustego albumu rezerwuje wpis Room. Z zakładki Albumy po zapisie nazwy otwiera się siatka wyboru. Pominięcie wyboru pozostawia kafelek „Pusty”. Pierwszy element rozpoznany przez indeks kończy stan pustego albumu i zachowuje jego identyfikator.
- **Dlaczego:** Synchronizacja umie odróżnić oczekujący album od folderu, który wcześniej istniał i zniknął.

### D-296 · Widoczna nazwa zaczynająca się od kropki (etap E2 · część 3/3)

- **Decyzja:** Gdy nazwa zaczyna się od kropki, okienko pokazuje ostrzeżenie i widoczną nazwę z prefiksem podkreślenia, np. „_.Album”. Ta nazwa obowiązuje w Kliszy i w ścieżce folderu.
- **Dlaczego:** MediaProvider dopisuje podkreślenie podczas normalizacji ścieżki. Pokazanie wyniku przed utworzeniem pozwala utrzymać zgodność indeksu z rzeczywistym folderem. [Normalizacja w MediaProvider](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/c5418e2471717b9f42760a3f7a628118c661d6dc/src/com/android/providers/media/MediaProvider.java#2846).

### D-297 · Zmiana ścieżek z zachowaniem tożsamości (etap E3)

- **Decyzja:** Z dostępem do wszystkich plików zmieniamy nazwę na tym samym wolumenie przez system plików obsługiwany przez MediaProvider. Zamiar zmiany nazwy folderu zapisujemy przed operacją, a indeks aktualizujemy w jednej transakcji także dla podfolderów. Synchronizacja rozlicza zamiar przed odczytem MediaStore. Pusty album oczekujący na pierwszy element zmienia samą rezerwację nazwy. Plik bez dostępu do wszystkich plików zmienia nazwę przez MediaStore, po systemowej zgodzie na zapis, jeśli jest potrzebna. Kropka na początku używa widocznego prefiksu z D-296 również przy zmianie nazwy.
- **Dlaczego:** Fizyczny folder może zawierać pliki spoza indeksu, a ustawienia albumu i powiązania elementów muszą zachować identyfikatory także po przerwaniu. [Obsługa zmiany nazwy w MediaProvider](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/c5418e2471717b9f42760a3f7a628118c661d6dc/src/com/android/providers/media/MediaProvider.java#2067).

### D-298 · Sprzątanie folderu po usunięciu ostatniego pliku (etap E3)

- **Decyzja:** Koordynator usuwania sprawdza rzeczywistą zawartość folderu Własnego przy pełnym dostępie do plików. Usuwa tylko pusty folder albo folder z samym plikiem `.nomedia`, bez schodzenia do podfolderów. Po usunięciu indeks zapisuje czas braku folderu i zdarzenie. Cofnij odtwarza folder i przywraca ustawienia po tym samym identyfikatorze.
- **Dlaczego:** Indeks pomija część plików i może jeszcze nie uwzględniać ostatnich zmian w MediaStore. Fizyczny odczyt chroni pliki spoza indeksu, a zachowany wpis umożliwia cofnięcie.

### D-299 · Granica filtra małych obrazków (etap E4)

- **Decyzja:** Wstęga pomija obrazy z oboma znanymi wymiarami, gdy dłuższy bok jest krótszy od ustawionego progu. Zmiana ustawienia odświeża zapytanie indeksu, którego pozostałe odczyty nadal mają dostęp do plików.
- **Dlaczego:** KL-ZDJECIA-1 przewiduje filtr na Wstędze, D-059 zachowuje obrazki dla Sprzątacza, a brak wymiaru nie potwierdza małego rozmiaru.

### D-300 · Widoczność według właściciela plików (etap E4)

- **Decyzja:** Reguła według aplikacji porównuje pakiet właściciela z MediaStore. W albumie mieszanym zostają widoczne elementy pozostałych właścicieli. „Pokaż ukryte” pokazuje zakryte albumy w Albumach i pozwala wybrać je w „Dodaj do albumu” zgodnie z KL-DODAJ-2. Wstęga i kolekcje nadal pomijają ukryte elementy.
- **Dlaczego:** Źródło z nazwy zrzutu wskazuje aplikację obecną na ekranie, więc może różnić się od właściciela. Niezależne reguły folderu i właściciela można przywracać osobno.

### D-301 · Przywracanie skanu folderu (etap E4)

- **Decyzja:** Zakres systemowy zapisuje stan folderu w indeksie, tworzy pusty plik `.nomedia` i zleca skan katalogu wraz z jego podfolderami. Przywrócenie usuwa znacznik programu i skanuje ten sam katalog. Klisza nie przejmuje zastanego znacznika. Po niepotwierdzonym skanie zachowuje wpis, żeby można było powtórzyć przywrócenie.
- **Dlaczego:** MediaProvider uzgadnia typ plików według katalogu, a zachowany wpis umożliwia pokazanie ukrycia po zniknięciu jego elementów z kolekcji Androida. [Skan folderu w MediaProvider](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/c5418e2471717b9f42760a3f7a628118c661d6dc/src/com/android/providers/media/scan/ModernMediaScanner.java#313).

### D-302 · Próba folderu i zapamiętanie odrzucenia sugestii (etap E4)

- **Decyzja:** Synchronizacja ocenia do 24 stabilnie uporządkowanych rekordów na folder. Cechy formatu, wymiarów i nazw wymagają większości w próbie. Sygnał rozmiaru wymaga co najmniej 12 plików, mediany do 256 KiB i trzech czwartych próby w zakresie od połowy do dwukrotności mediany. EXIF sprawdzamy w kontenerze PNG lub WebP, gdy wynik może zmienić decyzję. „Nie pokazuj ponownie” zapamiętuje wolumen i ścieżkę w DataStore.
- **Dlaczego:** Próba ogranicza pracę przy synchronizacji. Warunek położenia albo właściciela-gry chroni typowe foldery zdjęć, a odrzucenie pozostaje ważne po ponownym utworzeniu folderu pod tą samą ścieżką. [Kontener WebP](https://developers.google.com/speed/webp/docs/riff_container).

### D-303 · Pliki i tożsamość w Prywatnych (etap E5)

- **Decyzja:** W Prywatnych każdy identyfikator Kliszy ma osobny podkatalog z oryginalną nazwą pliku. Klisza zakłada znaczniki skanowania przed zapisem. Przenosi na pamięci telefonu przez system plików, a z karty SD przez sprawdzoną kopię z datą modyfikacji i usunięcie źródła przez koordynator. Zamiar przeniesienia jest rozliczany przed synchronizacją. W Prywatnych rekord zachowuje identyfikator i metadane, odłączając album folderowy i identyfikator MediaStore.
- **Dlaczego:** Osobne katalogi pozwalają zachować jednakowe nazwy różnych plików. Wspólna blokada zapisu i synchronizacji chroni tożsamość. Filtr ścieżki uzupełnia znacznik skanowania, gdy dostawca jeszcze zwraca poprzedni wpis.

### D-304 · Blokada i podgląd Prywatnych (etap E5)

- **Decyzja:** Systemowy monit Androida przyjmuje biometrię klasy silnej lub blokadę ekranu telefonu. Odblokowanie pozostaje w aktywności i nie przechodzi do zapisanego stanu. Miniatury mają osobną pamięć RAM na czas odblokowania. Podgląd w ostatnich aplikacjach jest wyłączony na trasie Prywatnych. Jawne udostępnienie używa tymczasowej zgody odczytu dla jednego pliku z ograniczonego dostawcy.
- **Dlaczego:** Systemowy monit obsługuje zapasowy PIN bez nowej zależności ani własnego poświadczenia. Po blokadzie siatka, Przeglądarka i ich pamięć przestają być dostępne, a źródła plików wewnątrz Kliszy nie potrzebują wystawiać ich przez MediaStore. [BiometricPrompt](https://developer.android.com/reference/android/hardware/biometrics/BiometricPrompt.Builder) · [Podgląd ostatnich aplikacji](https://developer.android.com/reference/android/app/Activity#setRecentsScreenshotEnabled(boolean)).

### D-305 · Przeniesienie z Prywatnych do folderu (etap E5)

- **Decyzja:** „Wyjmij z Prywatnych” używa arkusza „Dodaj do albumu” z celami folderowymi. Po wyborze folderu Klisza przenosi pliki, przy kolizji zachowując oba pod osobnymi nazwami. Na pamięci telefonu zwykły folder przyjmuje plik przez zmianę ścieżki i skan. Na karcie SD lub w folderze ze znacznikiem skanowania Klisza publikuje sprawdzoną kopię, a koordynator usuwa źródło. Każdy przenoszony element ma osobny zapis zamiaru.
- **Odstępstwo:** Bezpośrednie przeniesienia dotyczące Prywatnych mają komunikat wyniku. Powrót wymaga ponownego wyboru albumu docelowego, a wyjęcie także odblokowania.
- **Dlaczego:** Rekord połączony z tym samym identyfikatorem pozwala zachować Ulubione i dane Kliszy. Operację rozpoczętą przy odblokowanym albumie można dokończyć po przerwaniu procesu. Kolejne elementy można przenieść, dopóki album pozostaje odblokowany.

### D-306 · Granica operacji usuwania (etap F1)

- **Decyzja:** Test JVM przegląda produkcyjne zestawy źródeł aplikacji i modułów Androida. Operacje systemu plików oraz MediaStore, które usuwają elementy, są dostępne w pliku Koordynatora usuwania. Wyjątki w teście wskazują konkretne wywołania dotyczące dzienników, plików tymczasowych, miniatur i danych syntetycznych.
- **Dlaczego:** Kontrola obejmuje także warianty inne niż debug i ogranicza wyjątki do wskazanych operacji porządkowych.

### D-307 · Zapis przeniesienia do kosza i Cofnij (etap F1)

- **Decyzja:** Koordynator po sprawdzeniu bieżącego wpisu i pliku zmienia ścieżkę na tym samym wolumenie. Zapisuje zamiar przed ruchem, a wpis kosza i zdarzenie zatwierdza wspólnie w Room. Synchronizacja rozlicza zamiar przed odczytem danego wolumenu. Istniejące zapytania okładek sięgają po najnowszy dostępny element. Cofnij przywraca element z zachowaniem jego identyfikatora, sprawdza konflikt nazwy i wymaga aktywnego odblokowania w Prywatnych.
- **Dlaczego:** Przeniesienie zachowuje dane, datę i metadane. Indeks może dokończyć zapis po przerwaniu procesu i nie wczyta ponownie pliku trzymanego w koszu.

### D-308 · Odzyskiwanie kosza z wolumenu (etap F2)

- **Decyzja:** Koordynator zapisuje atomowo wpis manifestu przed przeniesieniem, a po przywróceniu usuwa wpis. Synchronizacja zakłada brakujące rekordy tylko dla wpisów z pasującym plikiem i uzupełnia manifest o istniejące wpisy F1. Manifest zawiera identyfikator, daty, oryginalną ścieżkę, rozmiar, znacznik Ulubione oraz klasę, sortowanie i okładkę albumu.
- **Dlaczego:** Dziennik procesu pozwala dokończyć zapis w Room, a plik na wolumenie rozstrzyga, czy wpis przetrwał reinstalację. Potwierdzenie odbioru zachowuje się przy przywracaniu w tej samej bazie. Po utracie bazy stan Ciemni pozostaje nieustalony, ponieważ manifest z pamięci współdzielonej nie jest potwierdzeniem z komputera.

### D-309 · Akcje i izolacja widoku Kosza (etap F2)

- **Decyzja:** Siatka sortuje od najbliższego terminu, a elementy wstrzymane pokazuje po pozostałych. Prywatne mają własny widok, tę samą blokadę co album i osobną pamięć miniatur w RAM. W F2 dostępna jest akcja Przywróć. Automatyczne wygasanie należy do F3, a Usuń na zawsze i Opróżnij kosz do F4.
- **Dlaczego:** Rozdzielenie widoków ogranicza widoczność Prywatnych do licznika bez odblokowania. Kolejność zachowuje priorytet najbliższego usunięcia, a zakres akcji wynika z etapów planu.

### D-310 · Izolacja Kosza debug i kolejność wygasania (etap F3)

- **Decyzja:** Wariant debug zapisuje i odzyskuje swój manifest w osobnym folderze na tym samym wolumenie. Wcześniejsze wpisy zapisane w indeksie debug pozostają dostępne do ręcznego przywrócenia. Koordynator usuwa plik, aktualizuje manifest wolumenu, potem w jednej transakcji odkłada zdarzenie i oznacza rekord jako brakujący, zachowując powiązania.
- **Dlaczego:** Przyspieszony zegar wymaga izolacji plików od wersji podpisanej. Po przerwaniu kolejna próba rozlicza brak pliku w zamontowanym Koszu, bez ponownego usuwania. Brakujący rekord zachowuje referencje odbiorów.

### D-311 · Terminy Kosza i nadrabianie pracy (etap F3)

- **Decyzja:** Obowiązują terminy wyliczone z dat przeniesienia do Kosza i bieżącego ustawienia. Przed zapisem skrócenia Klisza ponownie liczy nowo wygasające wpisy. Oprócz dobowego zadania WorkManagera planuje jednorazowe sprawdzenie najbliższego progu ostrzeżenia lub usunięcia, a na pierwszym planie odświeża stan przy osiągnięciu progu. W debug doba trwa cztery minuty.
- **Dlaczego:** Zakres 12 godzin przed wygaśnięciem przy retencji jednodniowej może wypaść między dwoma przebiegami dobowymi. Wersja testowa mieści się w kilku minutach mimo ograniczenia minimalnego okresu zadania cyklicznego do 15 minut. [Okres pracy WorkManagera](https://developer.android.com/reference/androidx/work/PeriodicWorkRequest).

### D-312 · Akcje i prywatność powiadomienia Kosza (etap F3)

- **Decyzja:** Jedno powiadomienie łączy elementy z okna ostrzegania. Przywróć wszystkie przywraca elementy z tego okna, z dodatkowym odblokowaniem dla Prywatnych. Akcje przechodzą przez nieeksportowany alias aktywności. Systemowa zgoda i kanał są dostępne w ustawieniach Kliszy, w sekcji Powiadomienia.
- **Dlaczego:** Akcja działa także przy zimnym starcie, a elementy prywatne są reprezentowane publicznie wyłącznie w liczniku i sumie rozmiaru.

### D-313 · Ręczne opróżnianie Kosza (etap F4)

- **Decyzja:** Opróżnij kosz działa na aktualnym widoku. Prywatne można opróżnić po wejściu przez kafelek z blokadą. Każda ręczna operacja potwierdza liczbę wybranych elementów i podaje liczbę bez odbioru. Potwierdzenie obejmuje konkretne wpisy Kosza, także wstrzymane, jeśli użytkownik je wybrał.
- **Dlaczego:** Blokada Prywatnych obowiązuje także przy usuwaniu. Plik przywrócony i ponownie przeniesiony do Kosza lub dodany w trakcie potwierdzania wymaga osobnej decyzji.

### D-314 · Zakres i wznowienie usuwania albumu (etap F4)

- **Decyzja:** Koordynator przed potwierdzeniem sprawdza bieżącą siatkę albumu i pliki w katalogu. Klisza zapisuje konkretny zestaw wpisów wraz z ich wersjami w prywatnym dzienniku operacji. Po przerwaniu przez system wznawia go przed synchronizacją danego wolumenu. Ręczne Przerwij kończy operację po bieżącym elemencie. Trwałe usunięcie pustego folderu klasy Nieznany jest dostępne tylko przy świadomym usunięciu albumu zgodnie z D-032.
- **Dlaczego:** Nowe lub podmienione pliki i pliki spoza siatki pozostają na miejscu. Decyzja o folderze jest sprawdzana ponownie po przeniesieniu zawartości.

### D-315 · Znane wartości i remisy w rekordach (etap G1)

- **Decyzja:** Rekordy dat pomijają elementy Bez daty i podejrzane daty. Rozmiar, wymiary i czas nagrania muszą mieć dodatnie wartości. Dla wymiarów porządek wyznaczają pole i szerokość według D-027, potem nowsza poprawna data według KL-STATY-2. Przy dalszym remisie rozstrzyga stałe ID. Liczby i suma obejmują także elementy z niepełnymi metadanymi.
- **Dlaczego:** Brak metadanych nie tworzy fałszywego rekordu. Stały porządek zapobiega zmianie zwycięzcy po ponownym odczycie tego samego indeksu.

### D-316 · Rekordy ukryte i przejście do albumu (etap G1)

- **Decyzja:** Przełącznik Statystyk obejmuje ukrycia według folderu i właściciela. Jeśli system usunął wpis z MediaStore po skanie, Klisza uwzględnia zachowany wpis indeksu, gdy ma dostęp do wszystkich plików i znajduje plik o zapisanym rozmiarze na danym wolumenie. Ukryte otwierają się w podglądzie albumu do odczytu. Powrót z Przeglądarki otwartej wprost z rekordu zachowuje miejsce w Statystykach.
- **Decyzja:** Żądanie „Pokaż w siatce” ustawia album i ID celu w nawigacji. Siatka zużywa żądanie po przewinięciu i przez 1,2 s oznacza kafelek nieruchomą, kontrastową ramką.
- **Dlaczego:** Odczyt zachowuje reguły ukrywania i aktualną dostępność pliku. Przejście do rekordu zachowuje globalną widoczność albumów, a ramka jest widoczna także przy wyłączonych animacjach.

### D-317 · Model aparatu i średni klatkaż w indeksie (etap G2)

- **Decyzja:** Schemat 7 zapisuje model EXIF oraz klatkaż jako liczbę klatek podzieloną przez czas nagrania i zaokrągloną do pełnych klatek na sekundę. Wzbogacanie w wersji 3 uzupełnia oba pola. Dla plików już wzbogaconych w wersji 2 odczytuje tylko potrzebne metadane. Zmiana generacji pliku unieważnia oba pola.
- **Dlaczego:** Przy zmiennym klatkażu wynik opisuje średnią odtwarzania. Istniejące podglądy i daty zachowują się przy uzupełnianiu. [Metadane Androida](https://developer.android.com/reference/android/media/MediaMetadataRetriever#METADATA_KEY_VIDEO_FRAME_COUNT).

### D-318 · Zakres podziałów i znana godzina (etap G2)

- **Decyzja:** Podziały korzystają z tego samego wyboru elementów co rekordy. Rozdzielczości filmów uwzględniają obrót, Zrzuty ekranu odpowiadają kolekcji i grupują według pakietu, a rankingi pokazują po pięć folderów. Czas używa lokalnej daty wykonania. Godziny obejmują tylko wpisy ze znaną godziną, a w remisie najbardziej fotograficznego dnia wygrywa nowszy dzień. Analiza aparatów i klatkażu liczy osobno pliki dostępne dla kolejki.
- **Dlaczego:** Wykres godzinowy zachowuje liczbę elementów faktycznie wykonanych o północy. Folder ukryty w systemie może nadal wnosić dane z indeksu, a wskaźnik odpowiada plikom z dostępnym wpisem MediaStore.

### D-319 · Wybór miesiąca i widoczność Wstęgi (etap G2)

- **Decyzja:** Wykres lat przełącza miesiące wybranego roku. Tapnięcie niepustego miesiąca otwiera jego pierwszy widoczny nagłówek. Przy sortowaniu według innej cechy Wstęga przechodzi na datę do wyboru sortowania lub opuszczenia zakładki, bez zapisu preferencji. Gdy filtry Wstęgi wyłączają wszystkie elementy miesiąca, Klisza pokazuje komunikat i przewija do najbliższego widocznego miesiąca, jeśli taki istnieje.
- **Dlaczego:** Przejście działa także z sortowania według nazwy i zachowuje trwałe ustawienia widoczności oraz sortowania.

### D-320 · Skróty z oryginałów i wybór egzemplarza Duplikatów (etap H1 · część 1/3)

- **Decyzja:** Po synchronizacji kolejka wzbogacania odczytuje oryginalne bajty plików tylko dla powtarzających się dodatnich rozmiarów. Rozmiar, datę modyfikacji i generację sprawdza przed i po odczycie. Zachowuje skrót w istniejącym polu indeksu po ponownym sprawdzeniu wersji rekordu. Gdy system odmawia dostępu do oryginalnych bajtów, plik czeka na następny przebieg z odpowiednim dostępem. [Odczyt oryginałów w Androidzie](https://developer.android.com/reference/android/provider/MediaStore#setRequireOriginal(android.net.Uri)).
- **Decyzja:** Sugestie zachowują widoczność galerii i ograniczenie do albumu. Spośród Duplikatów Sprzątacz proponuje zostawić najpierw egzemplarz z folderu aparatu, potem najwcześniej dodany, a przy remisie rozstrzyga stałe ID.
- **Dlaczego:** Skrót nie może zależeć od systemowego usuwania metadanych. Wybór egzemplarza jest powtarzalny, także gdy nazwa kopii różni się od nazwy oryginału.

### D-321 · Kiedy liczy się otwarcie elementu (etap H1 · część 1/3)

- **Decyzja:** Klisza liczy jedno otwarcie po pełnej sekundzie widoczności podglądu lub klatki filmu na ustalonej stronie Przeglądarki na pierwszym planie. Przewinięcie, otwarcie Opcji lub przejście w tło przerywa bieżące odmierzanie. Powrót na tę samą stronę w trwającej wizycie zachowuje już zaliczone otwarcie. Ustalenie innej strony zaczyna nową wizytę. Zapis dotyczy elementów o trwałym ID z indeksu i atomowo zwiększa licznik oraz zachowuje najpóźniejszy czas.
- **Dlaczego:** Wstępnie załadowany sąsiad, niedostępny podgląd i szybkie przewinięcie nie świadczą o obejrzeniu pliku. Atomowy zapis zachowuje wszystkie otwarcia także przy równoczesnych zapisach.

### D-322 · Hash percepcyjny i obecność EXIF w indeksie (etap H1 · część 2/3)

- **Decyzja:** Hash zdjęcia korzysta z tej samej próbki obrazu po orientacji EXIF co ThumbHash. Normalizuje ją do 32 × 32, traktuje przezroczystość jak szare tło i porównuje 63 niskoczęstotliwościowe współczynniki DCT z ich medianą. Przy wariancji luminancji poniżej 16 w skali 0–255 hash pozostaje pusty. Wskaźnik EXIF wymaga co najmniej jednego osadzonego znacznika opisu obrazu, orientacji, aparatu, ekspozycji, daty albo GPS z zakresem bajtów w pliku.
- **Decyzja:** Migracja indeksu 7 → 8 dodaje `hasExif`. Wzbogacanie w wersji 4 ponownie odczytuje próbkę zdjęcia i EXIF, zachowując pozostałe metadane. Gotowe filmy zachowują wcześniejszy wynik. Zapis sprawdza wersję pliku w tej samej transakcji.
- **Dlaczego:** Próbka pozwala porównywać kopie po zmianie rozmiaru i kompresji. Jednolite obrazy i drobny szum dają mało informacji o treści. AndroidX potrafi dopisać domyślne wartości podczas odczytu EXIF, a gotowy klatkaż nie wymaga ponownego dekodowania filmu.

### D-323 · Próg i skład grup Podobnych (etap H1 · część 2/3)

- **Decyzja:** Sprzątacz porównuje zdjęcia po odległości Hamminga najwyżej 6 bitów. Każdy element grupy mieści się w tym progu względem egzemplarza do zachowania. Jeśli pasuje do kilku, trafia do grupy z najwyżej ocenionym egzemplarzem. Wiek oznacza datę wykonania, a przy jej braku datę dodania lub modyfikacji. Remis rozstrzyga stałe ID.
- **Decyzja:** Kolejność wyboru według D-068 jest wspólna dla galerii i pojedynczego albumu. Oba zakresy stosują widoczność galerii i wykluczają elementy oznaczone „Ignoruj” dla Podobnych. Zmiana generacji, czasu modyfikacji, rozmiaru albo typu w indeksie unieważnia hash i znacznik EXIF.
- **Dlaczego:** Bezpośrednie porównanie z egzemplarzem do zachowania ogranicza grupy, w których podobieństwo pojawiałoby się wyłącznie przez kolejne pary. Próg obejmuje kopie z kompresją i zmianą rozmiaru. Stała kolejność daje taki sam wynik po ponownym otwarciu Sprzątacza.

### D-324 · Kompilator Kotlin w zadaniu wydania CI (etap H1 · część 2/3)

- **Decyzja:** Zadanie `android-release` uruchamia kompilator Kotlin w procesie Gradle, tak jak lokalny `run-local.ps1`. Zachowuje graf zadań wydania, R8, podpis, weryfikację podpisu i przekazanie APK jako artefaktu.
- **Dlaczego:** W przebiegu [46169784781](https://github.com/NightBossman/Klisza/actions/runs/46169784781) zadanie zajęło 8:14, w tym 7:40 na build i podpis przy trafieniu w cache. Próba tylko tego zadania na gałęzi `ci/…` zaliczyła 7:22, w tym 6:48 na build i podpis z włączonym profilowaniem Gradle. Najdłuższe zadanie Gradle w próbie to R8 (4:02), a kompilacja Kotlin aplikacji trwała 0:53. [Przebieg próby 46170747162](https://github.com/NightBossman/Klisza/actions/runs/46170747162).

### D-325 · Pomiary obrazu w kolejce wzbogacania (etap H1 · część 3/3)

- **Decyzja:** Jasność i ostrość pochodzą z istniejącej próbki ThumbHash po orientacji EXIF, o dłuższym boku do 100 px. Używają tych samych współczynników luminancji i szarego tła dla przezroczystości co hash percepcyjny. Jasność to średnia w skali 0–1. Ostrość to wariancja odpowiedzi czterosąsiedniego laplasjanu z pominięciem krawędzi, przy luminancji w skali 0–255. Gdy próbka ma bok poniżej 3 px, ostrość pozostaje nieznana.
- **Decyzja:** Migracja Room 8 → 9 dodaje dwa pola z dopuszczalnym brakiem wyniku. Wzbogacanie w wersji 5 uzupełnia pomiary zdjęć, zachowuje obliczony hash percepcyjny i pomija gotowe filmy. Zmiana pliku unieważnia oba pomiary.
- **Dlaczego:** Wspólna próbka ogranicza koszt dekodowania. Rozróżnienie zera od braku pomiaru pozwala zachować poprawny wynik dla jednolitego obrazu i nie tworzyć sugestii dla niedostępnej zawartości.

### D-326 · Progi sugestii jakości (etap H1 · część 3/3)

- **Decyzja:** Bardzo ciemne mają jasność poniżej 0,08, a Rozmazane wariancję laplasjanu poniżej 16 na próbce z D-325. Malutkie obrazki mają oba wymiary znane i krótsze od ustawionego progu, domyślnie 200 px, zgodnie z D-299. Każdy próg jest ścisły.
- **Decyzja:** Kategoria stosuje zakres i widoczność Sprzątacza oraz własne wpisy „Ignoruj”. To samo zdjęcie może pasować do kilku kategorii. Kolejność malejąca według rozmiaru pliku pokazuje najpierw elementy zajmujące najwięcej miejsca. Remis rozstrzyga stałe ID.
- **Sprawdzenie:** Po dekodowaniu na POCO ciemny obraz miał 0,98% jasności, a oryginał 49,21%. Wariancja rozmazanej kopii wyniosła 1,72, ostrego oryginału 70,27, a obrazka 48 × 32 px 574,81. Brak wymiarów lub pomiaru nie tworzy sugestii w zależnej od niego kategorii.

### D-327 · Dwa zadania wydania Androida (etap H1 · część 3/3)

- **Decyzja:** `android-release-inputs` kompiluje klasy wydania i zalicza `lintVitalRelease` przed `android-release`. Przekazuje wyniki zadań Gradle kluczem bieżącego commita. `android-release` uruchamia R8, zmniejszanie zasobów, podpis, `apksigner` i zapis artefaktu. Dostęp do sekretów ma zadanie podpisu. Ono też zapisuje wspólną pamięć zależności. Testy, lint debug i kontrole zasobów biegną równolegle z przygotowaniem.
- **Dlaczego:** Zadanie na `main` trwało 10:55. Sam cache dał 11:23 przy pustych wynikach i 1:04 po trafieniu. Zimny profil pokazał 6:28 na R8, 1:21 na analizę lintVital aplikacji i 1:04 na kompilację Kotlin aplikacji. W próbie podziału przygotowanie trwało 4:22, a podpis 5:00. Log potwierdził odtworzenie klas z pamięci. [Poprzedni przebieg](https://github.com/NightBossman/Klisza/actions/runs/46171548865) · [Próba bez wyników](https://github.com/NightBossman/Klisza/actions/runs/46176146895) · [Próba z trafieniem](https://github.com/NightBossman/Klisza/actions/runs/46177205173) · [Próba podziału](https://github.com/NightBossman/Klisza/actions/runs/46177332726).
- **Weryfikacja:** Próba z odtwarzaniem wspólnej pamięci zależności w zadaniu przygotowania zajęła 1:03 i 1:02, bez ostrzeżenia zapisu. Na `main` przeszło 7/7 zadań. Przygotowanie wydania trwało 5:10, minifikacja z podpisem 5:14, a najdłuższe zadanie lint 6:16. [Próba odtwarzania](https://github.com/NightBossman/Klisza/actions/runs/46178390758) · [CI na main](https://github.com/NightBossman/Klisza/actions/runs/46178641332).

### D-328 · Czas i zysk Sprzątacza (etap H2)

- **Decyzja:** Okres zbierania otwarć zaczyna się od pierwszej instalacji zapisanej przez Androida i używa pełnych dób. Wiek Zrzutów ekranu bierze poprawną datę wykonania, a w razie jej braku datę dodania lub modyfikacji. Grupowanie używa pakietu źródłowego. „Największe filmy” pokazują do 20 wyników według rozmiaru.
- **Decyzja:** Suma odzyskiwanego miejsca liczy każdy sugerowany element raz, nawet gdy należy do kilku kategorii. Zapis „Ignoruj” obejmuje kategorię i stałe ID elementu. Akcja na grupie zapisuje jej bieżący skład wspólnie.

### D-329 · Grupy i potwierdzenie w Sprzątaczu (etap H2)

- **Decyzja:** Duplikaty, Podobne i źródła starych zrzutów mają poziome rzędy. Pozostałe kategorie korzystają ze wspólnej siatki galerii. W grupach miniatura otwiera Przeglądarkę, a pole obok nazwy pozwala zmienić zaznaczenie. „Zostaw” wyłącza egzemplarz z automatycznego zaznaczenia.
- **Decyzja:** Każde przeniesienie sugestii do Kosza wymaga potwierdzenia. Koordynator usuwania porównuje wskazaną wersję elementu z indeksem i pomija element, jeżeli w międzyczasie zmienił się plik lub jego położenie.

### D-330 · Czas CI tylko na zlecenie właściciela (poza etapem, na prośbę właściciela)

- **Decyzja:** Agent nie sprawdza czasów CI na początku sesji i nie skraca CI z własnej inicjatywy. Robi to tylko na zlecenie właściciela, według sposobu z reguły 20 w AGENTS.md. Bez innego celu w zleceniu obowiązuje limit 10 minut na zadanie. Próg interwencji 8 minut z D-273 zostaje usunięty. Skrypt `tools/ci-times.ps1` zostaje do ręcznego użycia.
- **Dlaczego:** Prywatne repozytorium ma 2000 minut GitHub Actions na miesiąc. Samodzielne skracanie CI zużywało te minuty na przebiegi próbne i wydłużało etap nawet o jedną trzecią.

### D-331 · Sesja HTTP z przypiętym certyfikatem (etap T1)

- **Decyzja:** Android używa systemowego gniazda TLS 1.3. Na każdym nowym gnieździe wysyła hello, a odczyt stanu z tokenem następuje dopiero po sprawdzeniu odcisku DER, wersji i tożsamości. Warstwa HTTP obsługuje odpowiedzi z długością lub kawałkami i ogranicza nagłówki do 16 KiB. JSON używa kotlinx.serialization 1.8.1, używanej wcześniej w testach Room.
- **Dlaczego:** Własność pojedynczego gniazda pozwala wymusić kolejność hello i autoryzacji bez ukrytego ponawiania lub przekierowania, tak jak w D-124. Limit JSON pozostaje zgodny z PR-OGOLNE-9.

### D-332 · Wykrywanie na Wi-Fi i próby adresów (etap T1)

- **Decyzja:** Android NSD szuka na Wi-Fi, gdy aplikacja zgłasza pierwszy plan albo kolejka zgłasza elementy i znany jest odcisk. Na starszym Androidzie 13 system rozwiązuje po jednej usłudze. Gdy firmware tego wymaga, blokada multicastu działa przez czas nasłuchu. Odcisk odróżnia sparowaną Ciemnię, a wersję rozstrzyga hello po TLS.
- **Decyzja:** Na aktywnym VPN klient pozostawia systemowi wybór trasy. Gdy wszystkie znane adresy są nieosiągalne, aktywny VPN daje E-N2. Udane połączenie przez VPN jest dopuszczalne. Niezgodny odcisk lub wersja kończy próbę przed sprawdzaniem adresu zapasowego. Android 17 bez zgody na sieć lokalną zwraca E-A3.
- **Dlaczego:** Mechanizm systemowy uwzględnia reguły VPN i upewnia się, że zgłoszenie mDNS pochodzi z Wi-Fi. Starsze API nie pozwala zatrzymać pojedynczego rozpoczętego rozwiązywania i kończy je samo po zatrzymaniu nasłuchu. [Android NSD](https://developer.android.com/reference/android/net/nsd/NsdManager), [uprawnienie sieci lokalnej](https://developer.android.com/privacy-and-security/local-network-permission).

### D-333 · Szyfrowany zapis parowania (etap T2)

- **Decyzja:** Jeden prywatny plik poza kopiami zapasowymi zawiera całość danych parowania zaszyfrowaną AES-256-GCM kluczem Android Keystore. AtomicFile zastępuje cały rekord, a pusty zapis usuwa dane przed best-effort DELETE. Odcisk wyznacza identyfikator Ciemni. Aktualizacja ostatniego adresu sprawdza zapisany identyfikator urządzenia przed zastąpieniem rekordu.
- **Dlaczego:** Odcisk, ostatni adres i sekret muszą pochodzić z tego samego parowania także przy przerwanym zapisie. Tymczasowo wykryte adresy pozostają w pamięci do użycia podczas bieżącego połączenia.

### D-334 · Skaner i potwierdzanie odbiornika (etap T2)

- **Decyzja:** Podgląd CameraX 1.6.2 oddaje do ZXing Core 3.5.4 luminancję najnowszej klatki. Skaner i adres z aparatu systemowego pokazują nazwę komputera i przycisk „Sparuj”. Przy zastąpieniu potwierdzenie pokazuje obie nazwy. Po zapisaniu nowego rekordu Klisza w miarę dostępności odwołuje token poprzedniej Ciemni, jeśli odcisk się zmienił.
- **Dlaczego:** Dekodowanie działa na telefonie bez usług Google. Potwierdzenie chroni także przed uruchomieniem parowania przez aplikację, która otwiera publiczny adres `ciemnia://pair`.

### D-335 · Aktualizowanie wskaźnika Ciemni (etap T2)

- **Decyzja:** Wskaźnik w górnych paskach galerii i albumu odświeża stan przy otwarciu Centrum, powrocie Kliszy na pierwszy plan oraz zmianie dostępności Wi-Fi lub wykrytych adresów. Wygaśnięcie ostatniego potwierdzenia po 60 s odmierza pojedynczy zegar. Kropka „Nowe” znika po pierwszym otwarciu Centrum i Klisza zapamiętuje ten stan. W Ustawieniach adres ręczny wymaga jawnego portu i zostaje ostatnim kandydatem.
- **Dlaczego:** Zdarzenia wystarczają do odświeżania bez cyklicznego odpytywania. Wygląd stanów wysyłki i błędu ma osobne wejścia dla kolejki z T3.

### D-336 · Trwała Paczka i zgoda na Prywatne (etap T3 · część 1/3)

- **Decyzja:** Room zapisuje Paczkę i wszystkie wpisy Kolejki w jednej transakcji. Zgoda na wysłanie z albumu Prywatne dotyczy potwierdzonych identyfikatorów. Wpis bez zgody otrzymuje E-F1, jeśli element został przeniesiony do Prywatnych. Kosz podaje bieżącą ścieżkę pliku oraz nazwę i album sprzed usunięcia.
- **Dlaczego:** Potwierdzenie i ponowny odczyt po stałym identyfikatorze zapobiegają wysłaniu elementu, którego stan zmienił się w trakcie wybierania lub po dodaniu do Kolejki.

### D-337 · Wznowienie zgłoszenia na tej samej Ciemni (etap T3 · część 1/3)

- **Decyzja:** Klisza zachowuje treść pierwszego zgłoszenia pliku i zapamiętuje Ciemnię po otwarciu Paczki. Po zmianie odbiornika pozostające wpisy tej Paczki kończą się błędem, a kolejne Paczki mogą zostać wysłane. Przy ponownej próbie Klisza liczy skrót z bieżącego położenia oryginału i przyjmuje przesunięcie z odpowiedzi Ciemni. Czas modyfikacji między próbami porównuje do sekundy, bo taką dokładność zachowuje kopiowanie przez MediaStore. Paczki są obsługiwane kolejno. Jednoczesne wysyłki ogranicza serwer oraz limit czterech plików po stronie telefonu, każdy z buforem do 1 MiB. Zgłoszenie i zatwierdzenie mają limit odczytu 120 s z uwagi na możliwość kopiowania lub trwałego zapisu.
- **Dlaczego:** Ciemnia porównuje ponowione zgłoszenie z pierwotnym. Zachowanie identyfikatora i metadanych pozwala wznowić także po zmianie nazwy albo przeniesieniu oraz po utracie odpowiedzi na zatwierdzenie.

### D-338 · Wysyłka podczas otwarcia Kliszy (etap T3 · część 1/3)

- **Decyzja:** Przy otwartej Kliszy tryb natychmiastowy reaguje na Paczkę i dostępne Wi-Fi. Tryb ręczny czeka na „Wyślij” w Centrum Ciemni. Po E-N5 Klisza robi jedną szybką próbę i pozwala wznowić po zmianie dostępności albo na żądanie. Zewnętrzna Przeglądarka udostępnia wysyłkę elementom znalezionym w indeksie.
- **Dlaczego:** Trwałą Kolejkę i zachowanie wznowienia można sprawdzić przed przejęciem planowania przez WorkManagera. Wpisy Kolejki zawsze mają stałe identyfikatory.

### D-339 · Wspólny zapis odbioru i zwolnienia wstrzymania (etap T3 · część 2/3)

- **Decyzja:** Po zweryfikowaniu odbioru skoordynowany zapis uzupełnia ścieżkę, sposób i datę odbioru, kończy wpis Kolejki i zwalnia wstrzymanie w Koszu. Manifest aktualizuje się pod blokadą operacji plikowych przed zatwierdzeniem transakcji Room. Odbiór identyfikuje para identyfikatorów Ciemni i pliku. Odtworzenie brakujących odbiorów w starszym indeksie następuje przez odpytanie Ciemni w T6.
- **Dlaczego:** Przerwany lokalny zapis można powtórzyć po ponownym uzyskaniu potwierdzenia. Jeśli zapis manifestu się nie powiedzie, Room zachowuje stan umożliwiający ponowienie.

### D-340 · Planowanie wysyłki i zgoda w trybie ręcznym (etap T3 · część 2/3)

- **Decyzja:** Klisza zleca WorkManagerowi próbę po otwarciu aplikacji lub zmianie dostępności oraz co 30 minut przy gotowej Kolejce. Zadania wymagają sieci bez limitu danych. Klient dodatkowo sprawdza wybraną trasę Wi-Fi i używany VPN. Wysyłka korzysta z usługi pierwszoplanowej `dataSync` i cichego powiadomienia `transfer_progress` z procentowym postępem. Zmiana parowania przerywa trwającą próbę.
- **Decyzja:** Room 11 przechowuje wybór „Wyślij” dla aktualnych Paczek. Paczka rozpoczęta w trybie natychmiastowym może się dokończyć po zmianie na tryb ręczny. Migracja zachowuje to uprawnienie już rozpoczętym Paczkom.
- **Dlaczego:** Wznowienie po utracie sieci lub procesu zachowuje zakres wysyłki wybrany przez właściciela. Dokładny moment uruchomienia zależy od systemu. [Dokumentacja długich zadań WorkManagera](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running).

### D-341 · Trwałe terminy i zakres ponowienia (etap T3 · część 2/3)

- **Decyzja:** Kolejka zapisuje kod, liczbę kolejnych prób i najwcześniejszy czas ponowienia. Zmiana kodu rozpoczyna jego licznik od nowa. E-F2 ma osobny licznik dla każdego pliku. Błędy oczekujące czekają na zmianę sieci, wykrycie Ciemni lub sprawdzenie okresowe. Błędy trwałe czekają na „Ponów”, które zachowuje identyfikatory i wznowienie na tej samej Ciemni.
- **Dlaczego:** Zapis zachowuje odstęp i liczbę wykorzystanych prób przy otwarciu aplikacji lub restarcie procesu. Zakończone pliki zachowują odbiory przy ponowieniu Paczki.

### D-342 · Wstrzymanie Paczki z powiadomienia (etap T3 · część 3/3)

- **Decyzja:** „Wstrzymaj” zatrzymuje Paczkę wskazaną w powiadomieniu, zachowuje identyfikatory, odbiory i przesunięcia plików. Room zapisuje stan wstrzymania Paczki, a „Wyślij” w obecnym Centrum Ciemni jawnie ją wznawia. Następne Paczki zachowują swój tryb wysyłki.
- **Dlaczego:** Zmiana sieci i ponowne uruchomienie nie cofają decyzji właściciela. Osobny identyfikator akcji chroni kolejną Paczkę przed tapnięciem w opóźnione powiadomienie.

### D-343 · Powiadomienia o wyniku i dostępności (etap T3 · część 3/3)

- **Decyzja:** Wynik liczy wyłącznie pliki z zapisanym odbiorem. Częściowy sukces może dać powiadomienie o odbiorze i osobne o błędzie. Ten sam błąd Paczki nie podbija priorytetu przy każdym ponowieniu. W wynikach i na ekranie blokady Klisza chroni zawartość przez widoczność prywatną. Powiadomienia transferu nie potrzebują miniatur.
- **Decyzja:** „Ciemnia dostępna” jest domyślnie wyłączona. Po włączeniu Klisza odczytuje stan odbierania uwierzytelnionym połączeniem przez Wi-Fi bez limitu danych, reaguje na zmiany sieci i wykrywania, a w razie oczekiwania korzysta też z zadania okresowego. „Wyślij” dotyczy tej samej sparowanej Ciemni i nie wznawia jawnie wstrzymanych Paczek.
- **Dlaczego:** Zbiorcze powiadomienie jest oparte na faktycznym odbiorze, a dostępność oznacza gotowość odbiornika do przyjęcia czekających plików.

### D-344 · Ustawienia kanałów i zgoda (etap T3 · część 3/3)

- **Decyzja:** Przy pierwszym skutecznym dodaniu Paczki Klisza prosi o zgodę na powiadomienia. Ustawienia Kliszy otwierają w Androidzie właściwy kanał i zawierają przełącznik „Ciemnia dostępna”. MIUI wskazuje kanał „Błędy wysyłania” w instrukcji powiadomień wyskakujących. [Kanały Androida](https://developer.android.com/develop/ui/compose/notifications/channels) · [Zgoda systemowa](https://developer.android.com/develop/ui/compose/notifications/notification-permission).
- **Dlaczego:** Android zachowuje uprawnienie i wybory użytkownika dla kanałów. Wysyłka może działać po odmowie udostępnienia powiadomień.

### D-345 · Odświeżanie okna ciemni (etap T4 · część 1/2)

- **Decyzja:** Centrum odczytuje stan na pierwszym planie co 10 s. Mierzy czas samego żądania `GET /v1/ping` po negocjacji TLS i odczycie stanu, na tym samym połączeniu. Zamknięcie Centrum kończy cykl. Wskaźnik na pozostałych ekranach nadal reaguje na zmiany sieci i wykrywania według D-335.
- **Dlaczego:** Wynik opisuje opóźnienie żądania. Wskaźnik pozostaje aktualny bez stałego odpytywania poza Centrum.

### D-346 · Zakres i trwałość akcji Kolejki (etap T4 · część 1/2)

- **Decyzja:** Room 12 zapisuje priorytet pliku i ukrycie usuniętego wpisu Kolejki. „Wyślij teraz” w trybie ręcznym uruchamia tylko wskazane pliki, „Pomiń” pozostawia wpis zakończony, a „Usuń z kolejki” ukrywa wpis. Ciemnia dostaje pierwotną liczbę elementów przy wznowieniu tej samej Paczki. „Wyślij kolejkę” omija wstrzymane Paczki, które wznawia się osobno.
- **Decyzja:** Akcje czekają na zatrzymanie aktywnej próby tej samej Paczki. Zweryfikowany odbiór jest zapisywany także wtedy, gdy w tym samym czasie przerwano próbę. Anulowanie obowiązuje lokalnie również bez połączenia. Przy dostępnej sparowanej Ciemni Klisza prosi ją o skasowanie części pliku i zamknięcie anulowanej Paczki.
- **Dlaczego:** To zachowuje zakres wyboru po utracie procesu, chroni pliki telefonu i lokalne potwierdzenia odbioru oraz pozostawia zgodne zgłoszenie Paczki przy ponowieniu.

### D-347 · Postęp, Historia i Prywatne w Centrum (etap T4 · część 1/2)

- **Decyzja:** Prędkość to średnia od rozpoczęcia bieżącej próby, liczona z nowych potwierdzonych bajtów. Szacunek czasu obejmuje tylko aktualnie zlecone elementy. Historia pokazuje zapisany sposób odbioru, a obecność sprawdza na żądanie według skrótu na Ciemni, która potwierdziła plik.
- **Decyzja:** Wpis z albumu Prywatne ma kłódkę i etykietę „Prywatne”. Do siatki prowadzą wpisy z dostępnym publicznym elementem. Brak pliku w galerii lub przeniesienie do Kosza daje ikonę zastępczą. Rozwinięta jest jedna Paczka naraz. Miniatury i szczegóły są ładowane osobno dla widocznych Paczek.
- **Dlaczego:** Wynik po wznowieniu nie zalicza przesunięcia z poprzedniej próby do bieżącej prędkości. Rozwinięcie Paczki nie ujawnia nazwy ani zawartości elementu Prywatnego.

### D-348 · Karty błędów według Paczki i kodu (etap T4 · część 2/2)

- **Decyzja:** Karty grupują dotknięte elementy jednej Paczki według kodu i pokazują do czterech miniatur, a dla Prywatnych kłódkę. „Ponów” zwalnia zapisany czas oczekiwania albo wznawia nieudane elementy z tym kodem na przypisanej Ciemni. Ręczne ponowienie przed końcem odliczania zachowuje licznik prób.
- **Dlaczego:** Różne przyczyny w jednej Paczce mają własne rady. „Ponów” zachowuje odbiory i nie uruchamia elementów z innym błędem.

### D-349 · Pomiary w diagnostyce Centrum (etap T4 · część 2/2)

- **Decyzja:** Diagnostyka czeka na wykrycie przez mDNS najwyżej 3 sekundy i kontynuuje na adresach zapasowych. Zapisany adres sprawdza po TCP, a certyfikat, wersję i stan sprawdza przez połączenie TLS do sparowanej Ciemni. Aktywny VPN jest wskazówką. Błąd N2 pojawia się, gdy próby połączenia przez VPN się nie powiodły.
- **Decyzja:** Po udanym odczycie stanu właściciel może uruchomić test przepustowości. Klisza wysyła 10 MiB losowych bajtów w porcjach po 64 KiB do istniejącego punktu protokołu i wylicza wynik z czasu podanego przez Ciemnię. Używa własnego czasu żądania, gdy Ciemnia zwróci 0 ms.
- **Dlaczego:** Błąd wykrywania pozostaje widoczny, nawet gdy zapisany adres działa. Pomiary certyfikatu i przepustowości korzystają z tego samego uwierzytelnienia co transfer.

### D-350 · Zakres Dziennika zdarzeń Kliszy (etap T4 · część 2/2)

- **Decyzja:** Dziennik przechowuje do 500 zdarzeń transferu i diagnostyki z czasem, typem i ewentualnym kodem. Używa istniejącej tabeli Room i zachowuje wpisy innych funkcji. Kopia ma daty UTC, wersje Kliszy, Androida i protokołu, model urządzenia oraz rozpoznane zdarzenia i kody.
- **Dlaczego:** Wynik pozwala odczytać przebieg i powiązać go z katalogiem błędów. Nazwy plików, ścieżki, adresy i sekrety nie są przekazywane do dziennika.

### D-351 · Odbiór na POCO w pamięci telefonu (po etapie T4, na prośbę właściciela)

- **Decyzja:** Ręczny odbiór i domyślna regresja na referencyjnym POCO obejmują pamięć telefonu. Skrypt testów instrumentacyjnych dołącza próbę karty SD po użyciu `-IncludeRemovableStorage` na urządzeniu z kartą.
- **Dlaczego:** Właściciel potwierdził, że referencyjny POCO będzie używany bez karty SD.

### D-352 · Wstrzymanie retencji zapisane przy przeniesieniu (etap T5)

- **Decyzja:** Dziennik przeniesienia przechowuje identyfikator Paczki. Wpis Kosza i brakujący wpis Kolejki są zatwierdzane razem po przeniesieniu fizycznego pliku. Zwykła retencja korzysta z osobnej daty rozpoczęcia zapisanej w Room 13 i w manifeście, zachowując datę przeniesienia jako datę operacji. Po „Cofnij” zaplanowana wysyłka pozostaje w Kolejce i korzysta z przywróconego oryginału.
- **Dlaczego:** Ponowna próba zachowuje identyfikator rozpoczętej wysyłki, a restart po zmianie nazwy pliku pozwala dokończyć zapis Kosza i Kolejki. Retencja nie zużywa się w trakcie czekania na odbiór.

### D-353 · Zakres usuwania po ostrzeżeniu (etap T5)

- **Decyzja:** „Usuń tylko te, które już dotarły” obejmuje identyfikatory z potwierdzeniem na arkuszu. Kolizja ze zmianą zawartości albumu wymaga ponownego potwierdzenia. Częściowe usunięcie zachowuje zaznaczenie pozostałych elementów i folder albumu. Arkusz uprzedza, że wysłane elementy z Prywatnych nie będą chronione na komputerze.
- **Dlaczego:** Właściciel potwierdza zakres widoczny na arkuszu. Przy usuwaniu albumu obowiązują też osobne reguły dla folderu i plików spoza siatki.

### D-354 · Brak oryginału w Kolejce (etap T5)

- **Decyzja:** Po udanej synchronizacji Klisza sprawdza źródła oczekujących transferów na przeskanowanych wolumenach. F1 zapisuje tylko przy potwierdzonym braku pliku. Zapis błędu seryjnego omija odłączone wolumeny, współdzieli blokadę wysyłki i powiadamia także w trybie ręcznym. Gdy element jest w Koszu, źródłem jest ścieżka Kosza. Potwierdzenie odbioru elementu wstrzymanego zleca ponowne zaplanowanie terminów Kosza.
- **Dlaczego:** Brak rekordu w MediaStore może wynikać z odłączenia pamięci lub z przeniesienia elementu do Kosza. Wiadomość o braku pliku powinna być dostępna przed ręcznym uruchomieniem wysyłki.

### D-355 · Zakres wysyłki brakujących elementów (etap T6)

- **Decyzja:** „Wyślij brakujące” wybiera widoczne pliki fizycznego albumu bez odbioru i bez aktywnego wpisu w Kolejce. Wybór i dodanie pojedynczej Paczki są jedną transakcją. Korekta polityki w arkuszu wymaga „Zapisz”.
- **Dlaczego:** Stan okładki i zakres wysyłki korzystają z indeksu. Powtórne tapnięcie nie tworzy drugiej Paczki z tymi samymi plikami, a jawny zapis odróżnia włączenie archiwizacji od wejścia do arkusza.

### D-356 · Wznawianie archiwizacji albumu (etap T6)

- **Decyzja:** Prowadzony przepływ jest dostępny po włączeniu archiwizacji. Pozycja jest zapisywana dla stałego ID albumu, a powrót ze Sprzątacza prowadzi do kroku wysyłki. Szacowany czas korzysta z ostatniego ręcznego pomiaru dla sparowanej Ciemni. „Wyślij i zwolnij miejsce” po potwierdzeniu używa istniejącej ścieżki „Usuń po potwierdzeniu odbioru”. Statystyki liczą albumy mające elementy w bieżącym zakresie Statystyk.
- **Dlaczego:** Zmiana nazwy i ponowne otwarcie Kliszy zachowują bieżący krok. Czas pozostaje nieznany bez właściwego pomiaru, a zakres Statystyk i zasady retencji są wspólne z resztą Kliszy.

### D-357 · Zbiorcza wysyłka nowych elementów (etap T6)

- **Decyzja:** Room 14 zapisuje nowe pozycje po włączeniu polityki, także przy przeniesieniu do innego albumu. Pełny odczyt nowej wersji MediaStore traktuje jako stan początkowy. Klisza może otworzyć jedną wspólną automatyczną Paczkę na 10 minut. Polityka „Wysyłaj automatycznie” zleca wysyłkę także w ręcznym trybie Kolejki. Klisza sprawdza widoczność przy kompletowaniu Paczki oraz przed zgłoszeniem i zatwierdzeniem pliku. Zlecenie „Usuń po potwierdzeniu odbioru” zachowuje zgodę na wysyłkę z Kosza.
- **Dlaczego:** Zasady albumu działają po restarcie i podczas przerwy w sieci, a ponowne indeksowanie galerii nie uruchamia wysyłki starych elementów.

### D-358 · Odtwarzanie znaczników z dziennika Ciemni (etap T6)

- **Decyzja:** WorkManager po ukończonym odczycie indeksu odtwarza znaczniki dla sparowanej Ciemni. Najpierw sprawdza widoczne pliki z albumów archiwizowanych, potem pozostałe widoczne. Postęp jest zapisywany dla Ciemni po stronie telefonu, co najwyżej po 64 skrótach. Znacznik wymaga potwierdzonej obecności na PC i aktualnej wersji źródła. Odtworzony wpis nie dostaje daty odbioru ani wpisu w Historii Paczek.
- **Dlaczego:** Zapytanie 7.5 zwraca istnienie i ścieżki, bez dat odbioru i identyfikatorów Paczek. Praca porcjami wznawia się po przerwie i ogranicza ilość plików czytanych przed pojedynczym zapytaniem.

### D-359 · Zmiana nazwy folderu PC bez połączenia (etap T6)

- **Decyzja:** Pytanie po lokalnej zmianie używa ostatniego potwierdzonego układu folderów danej Ciemni. Potwierdzone polecenie WorkManager zapisuje dla tej Ciemni i albumu, wykonuje po powrocie sieci i zachowuje kolejność zmian nazwy. Dziennik pokazuje wykonanie, brak mapowania albo kod błędu bez nazw folderów.
- **Dlaczego:** Po odłączeniu nadal można zlecić zmianę w znanym układzie „Według albumu”. Przypisanie do Ciemni ogranicza wykonanie przy zmianie sparowania. Polecenie korzysta z istniejącego wywołania protokołu 7.6.

### D-360 · Sterowanie próbami zgodności na emulatorze (etap T7)

- **Decyzja:** Sterownik Cargo uruchamia klienta Kliszy przez instrumentację i osobną instancję `mock-ciemnia` z DiskStorage dla każdego scenariusza PR-TEST-3. Po restarcie magazynu druga instrumentacja wznawia ten sam plik z zapisanym parowaniem. Przy wyłączeniu odbierania instrumentacja sygnalizuje etap między przesłaniem kawałków a zatwierdzeniem pliku.
- **Dlaczego:** Próby używają rzeczywistej sieci emulatora, klienta Kliszy i magazynu Ciemni. Sterownik sprawdza odebrane bajty po stronie PC oraz może kontrolować awarie bez dodawania poleceń testowych do Kliszy i do protokołu.

### D-361 · Odbiór referencyjnej Paczki w osobnej Ciemni (etap T7)

- **Decyzja:** Podpisana Klisza 0.10.0 wysłała z POCO przez Wi-Fi trzy pliki demonstracyjne do natywnej Ciemni 0.10.0 zbudowanej jako release. Próba używała osobnych ustawień, folderu zapisu i tożsamości DPAPI. Przepustowość wynika z liczby odebranych bajtów i odstępu między początkiem a zakończeniem Paczki.
- **Dlaczego:** Próba obejmuje cały transfer z aplikacji i porównanie SHA-256. Dane oraz tożsamość zainstalowanej Ciemni właściciela są poza katalogiem próby.

### D-362 · Zrzuty wydania i obraz podglądu repozytorium (etap W1)

- **Decyzja:** README pokazuje Zdjęcia, Przeglądarkę i Albumy z APK opublikowanego w v0.11.0, na emulatorze Androida 13 z plikami z `demo-media`. Obraz podglądu 1280 × 640 i jego źródło SVG pochodzą z zestawu graficznego repozytorium.
- **Dlaczego:** Te ekrany pokazują główne widoki galerii i akcję wysyłki. Użycie opublikowanego APK pozwala właścicielowi uzyskać ten sam interfejs po instalacji z wydania.

### D-363 · Zdarzenie zamknięcia poprzedniej sesji (poprawka CI po W1)

- **Decyzja:** Przy potwierdzonym żądaniu nowego parowania Ciemnia usuwa ze skrzynki flagę zamknięcia poprzedniej sesji. Zdarzenie zamknięcia odebrane po wysłaniu żądania nadal może zamknąć nowe okno. Test wymusza zaległą flagę przed ponownym otwarciem i sprawdza istniejące zachowanie okna oraz zapis diagnostyczny (CI-PAROWANIE-3).
- **Dlaczego:** Serwer zapisuje zdarzenie zamknięcia przed odpowiedzią na anulowanie, ale UI może odczytać skrzynkę przed zdarzeniem i odebrać odpowiedź w tym samym odświeżeniu. Przy ponownym otwarciu poprzednia flaga mogła anulować już nową sesję. Regresja odtworzyła timeout z zadania `rust-windows-test`.

### D-364 · Ocena dowodów w raporcie pętli (etap W2)

- **Decyzja:** Każdy identyfikator z czterech specyfikacji ma własny wiersz z odnośnikiem do istniejącego testu lub konkretnej próby odbioru. Wskazanie próby ręcznej opisuje sposób odbioru. Pominięcie pojedynczej próby zapisujemy przy odpowiednim wierszu. Rozbieżność z literalnym wymaganiem oznaczamy jako odstępstwo także wtedy, gdy decyzja z wcześniejszego etapu opisuje warunki uznania wyniku.
- **Dlaczego:** Odbiór właściciela, regresja na urządzeniu i pomiary wydajności dostarczają różnego rodzaju dowodów. Przypisanie ich do poszczególnych wymagań pozwala odtworzyć wynik pomiaru strumienia i trwałego odbioru, zakres prób emulatora oraz zachowanie funkcji z odstępstwami.

### D-365 · Odbiór opublikowanej pary plików (etap W3)

- **Decyzja:** Tag `v1.0.0` uruchamia istniejący workflow wydania. Pętlę zamyka osobny wpis po pobraniu obu plików ze stabilnego wydania i sprawdzeniu wersji oraz ciągłości podpisu Kliszy względem `v0.11.0`.
- **Dlaczego:** Kontrola pobrania sprawdza pliki dostępne dla właściciela. Porównanie podpisów potwierdza zgodność klucza wymaganą do aktualizacji Kliszy na miejscu.

### D-366 · Nazwa nadawcy powiadomień Ciemni (poprawka po W3)

- **Decyzja:** Ikona zasobnika dostaje `NIF_GUID` wyliczany z dokładnej ścieżki pliku EXE. Kolejne ikony jednego procesu, czyli tylko w testach, dostają osobne GUID. Ciemnia zapisuje dla `Microsoft.Explorer.Notification.{GUID}` w `HKCU\Software\Classes\AppUserModelId` nazwę „Ciemnia”, ścieżkę EXE i ikonę `ciemnia.png`. Ikona to klatka PNG 64 px wycięta z zasobów EXE do folderu programu. Przy rejestracji Ciemnia usuwa swoje wpisy wskazujące nieistniejące pliki EXE. Odinstalowanie usuwa wpis zainstalowanej kopii i plik ikony. Gdy Explorer odrzuci GUID, ikona wraca do identyfikacji oknem i numerem, bez wpisu w rejestrze. Explorer odrzuca GUID trzymany przez ikonę procesu po awarii albo przypisany do innej ścieżki.
- **Dlaczego:** Windows 10 wyświetla dymek jako toast nadawcy `Microsoft.Explorer.Notification.{GUID}`. Nazwę w nagłówku podaje dostawca zasobnika tylko wtedy, gdy ikona jeszcze istnieje. Bez niej Windows pokazuje surowy identyfikator. Zdarzało się to w testach, które kończą się zaraz po dymku. Bez `NIF_GUID` Explorer wylicza GUID ze ścieżki w nieudokumentowany sposób. Jawny AppUserModelID procesu ani okna go nie zmienia. Wpis w `AppUserModelId` jest udokumentowanym źródłem nazwy i ikony nadawcy. Nowa tożsamość ikony może raz wymagać ponownego przypięcia ikony Ciemni w zasobniku.

### D-367 · Wydanie poprawkowe 1.0.1 (po W3)

- **Decyzja:** Poprawka D-366 trafia do wydania 1.0.1 według D-008: wersja patch, `versionCode` 10001 i sekcja „Poprawiono” w CHANGELOG. Tag `v1.0.1` uruchamia istniejący workflow wydania jako wydanie stabilne. Wspólna wersja rośnie także dla Kliszy, choć zmieniła się tylko Ciemnia.
- **Dlaczego:** Pętla 1 jest zamknięta, a tabela wersji w jej planie kończy się na 1.0.0. D-008 przewiduje podniesienie patch przy poprawkach, a jedno wydanie zawiera parę komponentów, które na pewno ze sobą współpracują.

### D-368 · Folder zapisu bez prefiksu ścieżki dosłownej (poprawka po W3)

- **Decyzja:** Status Ciemni podaje folder zapisu bez prefiksu `\\?\` przed literą dysku, a udział sieciowy jako `\\serwer\udział` zamiast `\\?\UNC\serwer\udział`. Inne ścieżki dosłowne, na przykład z identyfikatorem woluminu, zostają bez zmian. Zapis plików nadal używa ścieżki kanonicznej.
- **Dlaczego:** W Windows `fs::canonicalize` zwraca ścieżkę dosłowną z prefiksem `\\?\`. Prefiks zostaje w operacjach na plikach, bo znosi limit długości ścieżki. Centrum Ciemni w Kliszy pokazywało go jednak w opisie folderu zapisu. Pole `saveRootDisplay` służy tylko do wyświetlania, więc kontrakt protokołu się nie zmienia.

### D-369 · Foldery różniące się wielkością liter (poprawka po W3)

- **Decyzja:** Ścieżka albumu w indeksie Kliszy ma porównanie `COLLATE NOCASE`. Unikalny klucz (wolumin, ścieżka), wyszukiwanie folderu przy synchronizacji i podfoldery ukrytego rodzica nie rozróżniają więc wielkości liter. Migracja 14→15 scala istniejące duplikaty. Zostaje album z największą liczbą elementów, a przy remisie obecny na dysku i z pierwszym identyfikatorem. Jego ścieżka, nazwa, ukrycie i archiwizacja wygrywają. Od scalanych albumów przejmuje okładkę i sortowanie, jeśli sam ich nie ma, a także oznaczenie „Moje”, obecność na dysku i zakończony szkic. Elementy, wpisy Kosza i przybycia archiwum dostają scalony album. Reguły ukrycia scalanych albumów są usuwane. Klasyfikacja folderów systemowych i aplikacji, rozpoznanie Aparatu, przeniesienie podfolderów przy zmianie nazwy i lista plików albumu w MediaStore też ignorują wielkość liter.
- **Dlaczego:** Pamięć współdzielona Androida nie rozróżnia wielkości liter, więc `pictures/X/` i `Pictures/X/` to jeden folder. MediaStore zapisuje `relative_path` tak, jak podała go aplikacja, która dodała plik. Klisza tworzyła wtedy dwa albumy. Ustawienia większego albumu wygrywają, bo przeniesienie ukrycia z mniejszego wariantu mogłoby schować tysiące widocznych zdjęć. Włączenie archiwizacji mogłoby z kolei dodać przypomnienia dla całego folderu. `NOCASE` w SQLite składa tylko litery ASCII, więc foldery różniące się wielkością innych liter pozostają osobne.
- **Sprawdzenie na telefonie (2026-12-04):** Migracja przeszła na indeksie właściciela przy aktualizacji kompilacji release. Ekran „Które foldery są twoje?” pokazał 24 foldery bez par różniących się wielkością liter. Dwa zdublowane foldery połączyły się z liczbami elementów równymi sumie obu wariantów.

### D-370 · Odczyt małego albumu poza transakcją (poprawka po W3)

- **Decyzja:** Album z najwyżej 1000 wierszami w indeksie Klisza czyta zapytaniem bez transakcji z `LIMIT 1001`. Wynik dłuższy niż 1000 nie jest pokazywany. Licznik wierszy przełącza wtedy album na odczyt w jednej transakcji, tak jak w D-259. Okładki kolekcji Ulubione, Filmy i Zrzuty ekranu zwracają jeden wiersz, więc też są czytane bez transakcji. Odświeżają się najwyżej co 500 ms, tak jak karty albumów.
- **Dlaczego:** Ślad atrace na POCO z galerią właściciela pokazał, że zapytanie albumu z 32 elementami trwało 0,9 ms, ale czekało około 2,9 s. Galeria miała około 21 tys. elementów i trwało w niej wzbogacanie. Na Androidzie 13 każda transakcja, także sam odczyt, używa jednego głównego połączenia SQLite. Zajmowało je odświeżanie Zdjęć po każdym zapisie wzbogacania: 21 tys. wierszy w siedmiu oknach kursora, około 1,6 s na odświeżenie. Do tego dochodziły okładki kolekcji po około 320 ms każda. Wynik mieszczący się w jednym oknie kursora jest spójny bez transakcji i trafia do połączenia pomocniczego. Okno 2 MB mieściło około 3000 wierszy siatki z prawdziwej galerii, więc limit 1000 zostawia trzykrotny zapas na dłuższe ścieżki.
- **Sprawdzenie na telefonie (2026-12-04):** Nową kompilację release zainstalowano na POCO jako aktualizację, z danymi właściciela i przy trwającym wzbogacaniu. Albumy z 32, 84 i 739 elementami pokazały siatkę po około 110, 150 i 130 ms od dotknięcia. Przed poprawką w tych samych warunkach zajmowało to 2,7–3,0 s. Zapytanie siatki trwało 1,2–20 ms, a odświeżanie Zdjęć biegło równolegle w innym wątku. Album z 3168 elementami nadal czyta się w transakcji. Pierwsze otwarcie czekało około 1,5 s na trwające odświeżenie Zdjęć, a drugie trwało około 0,5 s.
- **Zastąpione w części przez D-372:** siatka albumu czyta indeks stronami bez transakcji niezależnie od liczby elementów. Okładki kolekcji pozostają bez zmian.

### D-371 · Wydanie poprawkowe 1.0.2 (po W3)

- **Decyzja:** Poprawki D-368–370 trafiają do wydania 1.0.2 według D-008. Wydanie ma wersję patch, `versionCode` 10002 i sekcję „Poprawiono” w CHANGELOG. Tag `v1.0.2` uruchamia istniejący workflow wydania jako wydanie stabilne. Wydanie zleca właściciel.
- **Dlaczego:** Poprawka folderu zapisu działa dopiero w nowym `ciemnia.exe`, a scalenie folderów i szybsze otwieranie albumów w nowym APK. Jedno wydanie zawiera parę komponentów, które na pewno ze sobą współpracują. Kompilacja testowa na POCO ma `versionCode` 10001, więc APK 1.0.2 zainstaluje się na niej jako zwykła aktualizacja.

### D-372 · Odczyt siatek stronami bez transakcji (poprawka po W3)

- **Decyzja:** Wstęga, siatka albumu oraz kolekcje Ulubione, Filmy i Zrzuty ekranu czytają indeks stronami po 1000 wierszy w porządku siatki (`takenAt DESC, mediaId`). Każda strona jest osobnym zapytaniem bez transakcji. Strona elementów z datą zaczyna się za ostatnim wierszem poprzedniej (`takenAt <= t AND (takenAt < t OR mediaId > id)`), więc SQLite przechodzi indeks `takenAt` od tego miejsca. Elementy bez daty idą na końcu, stronami według identyfikatora. Klisza łączy strony, a gdy identyfikator się powtórzy, zostawia późniejszy wiersz. Wynik odświeża się po każdym unieważnieniu tabel siatki, tak jak dotąd przepływ Room. Album nie przełącza się już między odczytem jednego okna a transakcją (D-370 w części zastąpione). Prywatne, album otwarty z menedżera plików, Statystyki, dokładne duplikaty i karty albumów nadal czytają w transakcji.
- **Dlaczego:** Na Androidzie 13 każda transakcja, także sam odczyt, czeka na jedno główne połączenie SQLite. Odświeżenie Wstęgi po każdym zapisie wzbogacania zajmowało je na około 1,6 s, bo każde z siedmiu okien kursora przechodziło wynik od początku. Strona mieści się w jednym oknie, więc jest spójna bez transakcji (D-370) i trafia do połączenia pomocniczego. Zapis między stronami może przesunąć element: powtórzony wiersz zostaje w nowym miejscu, a pominięty wraca przy kolejnym odczycie, bo ten sam zapis unieważnia tabele. Transakcja z D-259 chroniła przed dopełnianiem okna przy równoległym zapisie, którego pojedyncza strona nie wykonuje. W SQLite na komputerze, na syntetycznym indeksie 21 tys. elementów, strony dały ten sam porządek co pełne zapytanie, a łączny czas odpowiadał jednemu przejściu wyniku. Każdy odczyt siatki ma w śladzie systemowym sekcję `GridPages Photos`, `GridPages Album` albo `GridPages Collection`, bo atrace obcina SQL przed warunkami, które odróżniają te zapytania.
- **Sprawdzenie na telefonie (2026-12-04):** Atrace na POCO z galerią właściciela (około 21 tys. elementów) przy trwającym wzbogacaniu. Album z 3168 elementami otwierano dwa razy. Przed poprawką odczyt albumu zaczął się dopiero po 1745 i 692 ms od dotknięcia, za odświeżeniem Wstęgi w transakcji (osiem okien, około 1,6 s). Po aktualizacji release odczyt zaczął się po 116 i 118 ms i trwał 220 i 279 ms, a pierwsza klatka po nim przyszła po 351 i 403 ms. Odświeżanie Wstęgi biegło równolegle na połączeniach pomocniczych i trwało 0,57–0,86 s. Macrobenchmark według D-241 i D-258, na tym samym telefonie przy 60 Hz, najpierw HEAD 221b95b, potem baza 50a6930. Gotowa siatka przy zimnym starcie miała medianę 724 ms, a w bazie 761 ms. Klatki po terminie: przewijanie 15,26% wobec 16,29%, uchwyt 95,15% wobec 95,21%, album 0,80% wobec 0,68%. P95 CPU: 14,88/33,61/9,90 ms wobec 14,59/37,96/10,27 ms. Obie wersje mają gorsze wartości bezwzględne niż serie C4, więc różnica wobec dawnych serii nie wynika z D-372. Przeszło 138 prób zakresu na POCO: indeks, albumy, siatka i nawigacja.
- **ZASTĄPIONA w części przez D-406:** Prywatne, album otwarty z menedżera plików, Statystyki, dokładne duplikaty, okładki kolekcji i karty albumów też czytają bez transakcji. Statystyki czytają indeks stronami po 4000 wierszy według `rowid`. W transakcji zostaje tylko lista „Które foldery są twoje?” (`observeClaimFolders`), bo dociąga okładki przez `@Relation`.

### D-373 · Wydanie poprawkowe 1.0.3 (po W3)

- **Decyzja:** Poprawka D-372 trafia do wydania 1.0.3 według D-008: wersja patch, `versionCode` 10003 i sekcja „Poprawiono” w CHANGELOG. Tag `v1.0.3` uruchamia istniejący workflow wydania jako wydanie stabilne. Wydanie zlecił właściciel po zielonym CI commita z D-372.
- **Dlaczego:** Kompilacja testowa z D-372 na POCO miała numer 1.0.2 (`versionCode` 10002), choć opublikowane 1.0.2 nie zawiera tej poprawki. Obtainium nie zaproponowałoby wtedy aktualizacji. Wydanie 1.0.3 przywraca zgodność numeru z kodem i zainstaluje się na telefonie jako zwykła aktualizacja.

### D-374 · „Rozłącz Kliszę” i wyróżnione „Testuj połączenie” w oknie ciemni (poprawka po W3)

- **Decyzja:** Na prośbę właściciela okno ciemni ma pod tekstem rząd dwóch przycisków, 12 dp niżej niż dotąd, z lewą krawędzią na linii tekstu. „Testuj połączenie” ma obrys Lampy i tło Lampy z kryciem 16%, a nowe „Rozłącz Kliszę” zachowuje dawny obrys w `darkroom.content`. „Rozłącz Kliszę” pyta „Czy na pewno…?” i wykonuje to samo co „Zapomnij Ciemnię” w Ustawieniach: usuwa sparowanie w Kliszy i prosi Ciemnię o zapomnienie urządzenia. Etykieta jest wyjątkiem od zakazu synonimów, bo nazwę podał właściciel.
- **Dlaczego:** Klisza nie utrzymuje stałego połączenia, które dałoby się tylko przerwać. Jedynym trwałym powiązaniem z Ciemnią jest sparowanie, a pytanie o potwierdzenie pasuje do działania, które wymaga ponownego skanowania kodu. Rząd przycisków zawija się przy tekście 200%, więc oba pozostają czytelne.

### D-375 · Strzałka wstecz zamiast przycisku „Wstecz” (poprawka po W3)

- **Decyzja:** Każdy tekstowy przycisk „Wstecz” zastąpiła ikona `arrow-left` z Lucide (nowy wiersz DS-IKONY-3) z opisem „Wstecz” dla czytnika ekranu. Na ekranach z nagłówkiem strzałka stoi w jego linii, a jej rysunek, nie cel dotyku 48 dp, leży na lewej krawędzi treści. Pierwsze uruchomienie, „Które foldery są twoje?” i błąd zewnętrznej Przeglądarki mają samą strzałkę w lewym górnym rogu, bo ich nagłówki są wyśrodkowane. W okienku anulowania Paczki przycisk rezygnacji ma teraz etykietę „Nie anuluj”. Właściciel napisał „strzałka skierowana w prawo”, ale przykład „(<-) Centrum ciemni” i kierunek powrotu wskazują strzałkę w lewo.
- **Dlaczego:** Właściciel uznał tekstowy przycisk za brzydki i zlecił usunięcie go z całej aplikacji. Wspólne `BackButton` i `BackTitle` trzymają ten sam wygląd na wszystkich ekranach.

### D-376 · Sekcja „Aparat, filmy i zrzuty”, „Nowy album” w pasku i podpisy okładek (poprawka po W3)

- **Decyzja:** Filmy i Zrzuty ekranu przeszły z rzędu kolekcji do pierwszej sekcji Albumów, za albumy aparatu, jako okładki albumów z ikoną na pigułce. Sekcja nazywa się „Aparat, filmy i zrzuty”, bo wylicza wszystkie trzy grupy. Rząd kolekcji ma Ulubione, Kosz i Prywatne. „Nowy album” jest ikoną `folder-plus` w górnym pasku zakładki Albumy, na prawo od menu. Nazwa albumu ma styl titleSmall (14 sp, waga 600), a liczba `onSurfaceVariant` z kryciem 78%: kontrast 4,8:1 w motywie jasnym i około 7:1 w ciemnym. Obszar dotyku okładki ma u dołu zaokrąglenie 4 dp zamiast 16 dp.
- **Dlaczego:** Liczba pod nazwą była ucięta, bo cały kafelek był przycięty do kształtu okładki z promieniem 16 dp, a dolny lewy narożnik ścinał pierwszą cyfrę. Ikona `folder-plus` zostaje, bo tak wyglądał dotychczasowy przycisk „Nowy album”, a sam `plus` w pasku nie mówi, co tworzy.

### D-377 · Większa kropka stanu na wskaźniku Ciemni (poprawka po W3)

- **Decyzja:** Kropka stanu wskaźnika Ciemni ma 8 dp zamiast 6 dp i obwódkę 2 dp w kolorze `surface`. Jej środek leży na prawym górnym rogu znaku Ciemni, więc kropka zakrywa ten róg. Wskaźnik jest jednym komponentem używanym w górnym pasku galerii i w nagłówku albumu, więc zmiana obejmuje oba miejsca.
- **Dlaczego:** Właściciel chciał wyraźniejszej kropki, która zasłania róg ikony. Obwódka oddziela kropkę od linii znaku, które przechodzą pod nią.

### D-378 · Lokalne buildy na dwóch rdzeniach i z pamięcią do 6 GB (poprawka po W3)

- **Decyzja:** `tools/run-local.ps1` przypina siebie i procesy potomne do dwóch ostatnich rdzeni procesora (na czterech rdzeniach maska 0xC). Lokalny Gradle dostaje `-Xmx6g` z wiersza poleceń, a `gradle.properties` i CI zostają przy 4 GB. Priorytet poniżej normalnego, jeden wątek Gradle i `ActiveProcessorCount=2` zostają.
- **Dlaczego:** Właściciel zgłosił, że pełny build obciążał około 72% procesora, bo JIT, odśmiecanie, lint i R8 wychodziły poza dwa rdzenie widziane przez JVM. Pamięci ma w zapasie, więc pozwolił na 6 GB. Większa sterta zmniejsza pracę odśmiecania. Runner CI ma mniej pamięci, dlatego zmiana dotyczy tylko komputera właściciela.

### D-379 · Wydanie 1.0.4 z poprawkami wyglądu (po W3)

- **Decyzja:** Zmiany D-374–377 trafiają do wydania 1.0.4 z `versionCode` 10004, sekcjami „Dodano”, „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.4` jako wydaniem stabilnym. Numer zaproponowałem w pytaniu po 68 zaliczonych próbach zakresu na POCO, a właściciel go przyjął i zlecił wydanie. Ciemnia zmienia tylko numer wersji.
- **Dlaczego:** Według SemVer nowy przycisk „Rozłącz Kliszę” uzasadniałby wersję 1.1.0. Pętla 1 jest jednak zamknięta i nie ma tabeli wersji na kolejne zmiany, a wydania po W3 to drobne poprawki zlecane przez właściciela jako kolejne patche. Wydanie pozwala zainstalować na POCO dokładnie opublikowany APK zamiast lokalnej kompilacji.

### D-380 · Menu trzech kropek: wszędzie przy wskaźniku, z przyciemnieniem, ikonami i porządkiem (poprawka po W3)

- **Decyzja:** Trzy kropki stoją na prawo od wskaźnika Ciemni także w kolekcjach Ulubione, Filmy, Zrzuty ekranu i Prywatne oraz w albumie otwartym ze Statystyk w trybie tylko do odczytu. Mają tam jedną pozycję, „Sortuj”. Kolekcje dotąd szły za kolejnością Zdjęć, więc teraz każda zapamiętuje własną w ustawieniach, a przed pierwszym wyborem nadal idzie za Zdjęciami. Każde menu trzech kropek przyciemnia ekran warstwą z tym samym `backgroundDimAmount` motywu, którego używa okno dialogowe („Rozłącz Kliszę”), i ze sprężyną efektów M3. Warstwa leży w `KliszaTheme` pod oknami menu. Każda pozycja ma ikonę Lucide. Nowe ikony: `folder-check` (Oznacz jako mój folder), `layout-grid` (Układ i sortowanie albumów), `grid-3x3` (Pokaż w siatce), `ban` (Ignoruj). „Wyślij brakujące” ma znak Ciemni, „Archiwizuj album” ma `package`, a „Uprzątnij album” ma `sparkles`. Menu albumu jest w porządku alfabetycznym według polskiego porządku sortowania, a „Usuń album” stoi na końcu pod linią 1 dp `outlineVariant`. Menu galerii zachowuje dotychczasową kolejność.
- **Dlaczego:** Właściciel wskazał brak menu w Filmach i kazał sprawdzić inne miejsca. Porządek alfabetyczny zlecił dla menu albumu („tu”), więc menu galerii nie zmienia kolejności. Ta sama wartość przyciemnienia co w oknie dialogowym daje identyczny efekt bez osobnego okna.

### D-381 · Znacznik typu w lewym dolnym rogu z poświatą wzdłuż obrysu (poprawka po W3)

- **Decyzja:** Znacznik typu (ikona i czas filmu) przeszedł do lewego dolnego rogu, a serce Ulubionych do prawego. Zniknęły obrys tekstu 2 dp, powiększona kopia ikony i przesunięty cień, przez które znacznik wyglądał na pogrubiony i rozmazany. Zniknął też gradient z rogu kafelka. Zamiast nich każda biała ikona i tekst mają miękką poświatę `#00000099`: tekst przez cień bez przesunięcia, ikona przez rozmytą maskę własnego kształtu, liczoną raz dla ikony i rozmiaru. Promień rozmycia wynosi 3, 2 i 1,5 dp przy 4, 8 i 12 kolumnach.
- **Dlaczego:** Właściciel chciał przyciemnienia wokół krawędzi ikony i czasu zamiast przyciemnionego rogu zdjęcia. Serce zamienia się miejscem ze znacznikiem typu, bo oba stały w dolnych rogach.

### D-382 · Równe kolumny siatki (poprawka po W3)

- **Decyzja:** Siatka mediów ma własny podział kolumn: każda dostaje tę samą krawędź w całych pikselach, a reszta szerokości trafia do dwóch zewnętrznych marginesów (`spacedBy` z wyśrodkowaniem). Model powiększania i uchwyt przewijania liczą tę samą krawędź.
- **Dlaczego:** Pomiar zrzutu właściciela pokazał kafelki 222/223/222/222 px po skalowaniu. Na POCO 1062 px treści dzieli się na 266, 266, 265 i 265 px, bo domyślny podział oddaje resztę pierwszym kolumnom. Właściciel wymaga identycznej szerokości i wysokości wszystkich kafelków. Różnica nie przekraczała jednego piksela, ale teraz jest zerowa.

### D-383 · „Dodaj album” w rzędzie skrótów i okładki bez ikon (poprawka po W3)

- **Decyzja:** Rząd skrótów nad sekcjami Albumów ma kolejność Ulubione, Prywatne, „Dodaj album”, Kosz. Każdy skrót zajmuje równą część szerokości, a rząd się nie przewija. Przycisk `folder-plus` zniknął z górnego paska (zmiana D-376). Etykieta „Dodaj album” pochodzi od właściciela. Okno nazywania nadal ma tytuł „Nowy album”. Okładki Filmów i Zrzutów ekranu nie mają już ikony na pigułce.
- **Dlaczego:** Właściciel zlecił tę kolejność i równe rozmieszczenie. Etykieta czasownikowa opisuje akcję w rzędzie, w którym pozostałe kafelki otwierają kolekcje.

### D-384 · „+N” dzisiejszych dodań pod okładką albumu (poprawka po W3)

- **Decyzja:** Obok liczby elementów albumu stoi „+N”: liczba elementów, które trafiły do folderu od lokalnej północy. Nowy plik liczy się od daty dodania w MediaStore. Element przeniesiony do albumu liczy się od chwili przeniesienia. Indeks zapisuje ją w nowej kolumnie `albumAddedAtMs` (migracja 15→16). Ustawiają ją przeniesienia Kliszy, wyjęcie z Prywatnych i synchronizacja, gdy element zmienia album. Ponowne podłączenie wiersza po zmianie wersji MediaStore nie jest przeniesieniem. Filmy i Zrzuty ekranu liczą nowe pliki. Granica dnia to `LocalDate.atStartOfDay` w strefie telefonu: doba przy zmianie czasu ma 23 albo 25 godzin, a nieistniejąca północ przesuwa się na pierwszą istniejącą chwilę. Przepływ budzi się o północy i co najmniej raz na minutę, więc wykrywa ręczną zmianę zegara i strefy. O północy „+N” zanika liniowo przez 2 s, a przy wyłączonych animacjach znika od razu. Kolor to zieleń kropki Ciemni: w ciemnym motywie `#73CC94` (9,6:1), a w jasnym ten sam odcień przyciemniony do `#257A4B` (5,1:1). Sama kropka `#2E8B57` ma na tle tylko 4,1:1, za mało dla tekstu 12 sp.
- **Dlaczego:** Właściciel pytał, ile rzeczy dodano danego dnia do folderu. Usunięcia nie odejmują, bo „+N” mówi o dodaniach, a stan z północy nie jest zapisywany. Bez osobnej daty przeniesienia element przeniesiony dziś do albumu nie byłby widoczny w „+N”.

### D-385 · Miniatura okładki w rozmiarze okładki (poprawka po W3)

- **Decyzja:** Okładka większa od kafelka 4 kolumn zamawia miniaturę o krawędzi równej swojemu rozmiarowi, zaokrąglonej w górę do 90 px (okładka Albumów na POCO: 360 px). Gdy MediaStore zwraca dla zdjęcia miniaturę o krótszym boku mniejszym niż zamówiona krawędź, loader dekoduje oryginał z docelowym rozmiarem zamiast rozciągać miniaturę. Filmy nadal biorą miniaturę z MediaStore.
- **Dlaczego:** Okładki brały miniaturę 270 px, a mają około 320 px. Środek zdjęcia 4:3 był więc powiększany z około 200 px. Właściciel zauważył słabą jakość okładki Aparatu.

### D-386 · „Kopiuj” w Opcjach Przeglądarki (poprawka po W3)

- **Decyzja:** Opcje Przeglądarki mają dla zdjęcia pozycję „Kopiuj” (`copy`), przed „Udostępnij”. Do schowka trafia adres treści MediaStore z nazwą pliku i typem MIME. Schowek należy do systemu, więc zawartość zostaje po zamknięciu Kliszy. Prawo odczytu dla aplikacji, w której użytkownik wkleja, system nadaje dopiero przy wklejeniu. Pozycji nie ma dla filmów ani w Prywatnych. Klisza nie pokazuje własnego potwierdzenia, bo od Androida 13 robi to system.
- **Dlaczego:** Właściciel chce od razu wklejać zdjęcie w innej aplikacji. Wpis w schowku przeżywa blokadę Prywatnych, a wklejanie filmów obsługuje niewiele aplikacji.

### D-387 · Wydanie 1.0.5 z poprawkami po 1.0.4 (po W3)

- **Decyzja:** Zmiany D-380–386 trafiają do wydania 1.0.5 z `versionCode` 10005, sekcjami „Dodano”, „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.5` jako wydaniem stabilnym. Właściciel zlecił wydanie po 168 zaliczonych próbach zakresu na POCO. Ciemnia zmienia tylko numer wersji. Migracja indeksu 15→16 dodaje pustą kolumnę, więc aktualizacja z 1.0.4 nie przelicza istniejących danych.
- **Dlaczego:** Tak jak przy D-379 pętla 1 jest zamknięta, a poprawki zlecane przez właściciela wychodzą jako kolejne patche. Wydanie pozwala zainstalować na POCO dokładnie opublikowany APK.

### D-388 · Powiadomienia Ciemni: start wyłączony, rodzaj i rozmiar (poprawka po W3)

- **Decyzja:** Domyślny tryb powiadomień to „Tylko zakończenie”. Powiadomienie startowe włącza się w menu Powiadomienia → Wszystkie. W `config.toml` wybór „Wszystkie” ma wartość `START_AND_COMPLETION`, a dawne `ALL` wczytuje się jako „Tylko zakończenie”. Powiadomienie końcowe mówi o obrazach, filmach albo, dla mieszanki, o multimediach („Odebrano 7 obrazów (11,53 MB)”). Ciemnia liczy filmy po typie MIME odebranych plików. Rozmiar ma dwa miejsca po przecinku i jednostkę KB, MB albo GB (dziesiętne). Klisza wysyła w `POST /v1/batches` opcjonalne `videoCount`, więc także start paczki nazywa rodzaj. Pole jest opcjonalne według PR-ZMIANY-1, wersja protokołu zostaje 1. Ponowne otwarcie paczki porównuje tylko `batchId`, `itemCount` i `totalBytes`.
- **Dlaczego:** Właściciel nie chce domyślnie powiadomienia o rozpoczęciu. Dotychczasowa domyślna wartość `ALL` była zapisana w każdej konfiguracji i nie odróżniała świadomego wyboru, więc tylko nowa nazwa wartości zachowuje świadomy wybór. „4 MB” zaokrąglone w górę było zbyt ogólne. Liczba filmów może się zmienić między ponowieniami tej samej paczki, gdy plik zniknie z galerii, a porównanie całego żądania zwróciłoby wtedy E-X1.

### D-389 · Nazwa handlowa telefonu, „Online” i „Autostart” (poprawka po W3)

- **Decyzja:** Klisza przy parowaniu i przy każdej paczce wysyła nazwę handlową telefonu. Bierze ją z właściwości `ro.product.marketname` (oraz jej odpowiedników innych producentów), potem z nazwy urządzenia ustawionej przez użytkownika, jeśli nie jest kodem modelu, a na końcu z producenta i modelu. Ciemnia zastępuje zapamiętaną nazwę sparowanego urządzenia poprawną nazwą z `deviceName` w `POST /v1/batches` i zapisuje to w dzienniku jako „device renamed”. Linia stanu w podpowiedzi i menu brzmi „Ciemnia · Online · POCO X3 Pro”. Pozycja menu „Uruchamiaj razem z Windowsem” nazywa się „Autostart”.
- **Dlaczego:** Android podaje w `Build.MODEL` kod M2102J20SG, a nazwa ustawiona w systemie na POCO też jest kodem. Nazwy nie wpisujemy na stałe, bo właściciel może zmienić telefon. Aktualizacja przy paczce poprawia też istniejące parowanie bez ponownego parowania. Odczyt właściwości przez refleksję jest bezpieczny: przy błędzie Klisza przechodzi do kolejnego źródła.

### D-390 · „Duże i nieotwierane” od pierwszego dnia, kontenery Sprzątacza (poprawka po W3, zastępuje część D-069)

- **Decyzja:** Na polecenie właściciela kategoria działa od instalacji. Zanim Klisza działa X dni, „nieotwierane” oznacza „nieotwarte od instalacji”: karta ma miniatury, liczbę, rozmiar i otwiera listę, a pod opisem stoi „Otwarcia liczone od 4 grudnia”. Elementy wchodzą do sumy „Możesz odzyskać”. Komunikat „Zbieram dane, gotowe za N dni” znika. Karty kategorii i grup mają ton `surfaceContainer` zamiast `surfaceContainerLow`, a kafelki w grupach `surfaceContainerHigh`. Suma stoi na środku własnego kontenera w kolorze `primaryContainer` z rogami 28 dp i 24 dp odstępu od pierwszej karty.
- **Dlaczego:** Właściciel uznał kartę bez miniatur, której nie da się otworzyć, za niedziałającą. Data początku liczenia mówi uczciwie, że Klisza nie zna otwarć sprzed instalacji, a każde usunięcie i tak wymaga przejrzenia listy i trafia do Kosza. Dotychczasowy ton kart prawie nie odróżniał się od tła.

### D-391 · Sekcja Aparatu bez nagłówka, z odstępem (poprawka po W3)

- **Decyzja:** Albumy nie mają nagłówka „Aparat, filmy i zrzuty”. Pod skrótami każdy kafelek rezerwuje linię liczby, także gdy jej nie pokazuje, więc rząd skrótów ma stałą wysokość. Aparat, Filmy i Zrzuty stoją około 40 dp od skrótów i od „Moje albumy” zamiast 12 dp (8 dp dopełnienia pod skrótami i 16 dp odstępu pod sekcją, z odstępami siatki). Na POCO (1080 × 2400, 480 dpi, czcionka 100%) drugi rząd „Moje albumy” mieści się w całości, a trzeci zaczyna się pod paskiem nawigacji, co sprawdza test na telefonie. Kafelki skrótów mają dolne rogi 4 dp.
- **Dlaczego:** Właściciel chce, żeby odstęp wyróżniał tę trójkę bez nagłówka. Pomiar zrzutu dał przedział 31–43 dp dodatkowego odstępu. Mniej odsłania trzeci rząd, więcej ucina drugi. Bez rezerwy na liczbę pierwsze dodane Ulubione przesunęłyby wszystko o 19 dp. Podpis „Dodaj album” był ucinany przez rogi 20 dp przyciętego kafelka.

### D-392 · Przeglądarka: cztery stałe akcje, menu w rogu, kopiowanie przytrzymaniem, ruch z paskami systemu (poprawka po W3)

- **Decyzja:**
  - Dolny pasek ma zawsze cztery ikony w równych odstępach: Wyślij do Ciemni, Ulubione, Edytuj i Kosz. Niedostępna akcja jest wyszarzona na swoim miejscu. „Edytuj” (`pencil`) do czasu edytora z drugiej pętli pokazuje „Edycja zdjęć pojawi się w kolejnej wersji Kliszy.”. Przycisk ukrywania interfejsu i pigułka „Wyślij do Ciemni” znikają, a Opcje to `ellipsis-vertical` w prawym górnym rogu nagłówka.
  - Przytrzymanie zdjęcia jednym palcem przez 1,5 s bez ruchu poza próg dotyku kopiuje je tak jak „Kopiuj” (D-386). Po 0,25 s zdjęcie wciska się liniowo-łagodnie do 96%, po skopiowaniu wraca sprężyną z lekkim odbiciem, a nad obszarem zdjęcia przechodzi biały błysk 60% (90 ms w górę, 420 ms w dół). Długie przytrzymanie nie kończy się tapnięciem, więc nie chowa interfejsu. Ze skalą animacji 0 zostaje sama haptyka.
  - Gdy Przeglądarką steruje aktywność, która chowa paski systemu, postęp interfejsu Kliszy to stosunek bieżącego wcięcia paska stanu do pełnego. Nagłówek i dolny pasek przesuwają się i przenikają razem z animacją pasków. Jeśli paski nie dojdą do celu w 1 s, Klisza kończy ruch sama. Kontrolki leżą na wcięciach niezależnych od widoczności pasków. Styl pasków aktywność zmienia tylko przy zmianie stylu, a nie przy każdym tapnięciu.
  - Strony sąsiednie, które pager i tak komponuje, wczytują metadane z wyprzedzeniem. Nagłówek dostaje je od razu przy zmianie strony.
- **Dlaczego:** Właściciel chce stałych czterech akcji i menu w rogu jak w innych miejscach oraz szybkiego kopiowania gestem. Wcześniej interfejs znikał natychmiast, a paski systemu dopiero po swojej animacji. Przy powrocie interfejs pojawiał się od razu w końcowym miejscu, a wcięcia zmieniały się jeszcze w trakcie animacji pasków. Nagłówek startował z pustymi metadanymi przy każdej zmianie strony, więc godzina i źródło na chwilę znikały. Opóźnienie 0,25 s chroni tapnięcia i początek przesunięcia przed ruchem zdjęcia.
- **ZASTĄPIONA w części przez D-404:** jeśli paski systemu nie dojdą do celu w 450 ms (zamiast 1 s), Klisza kończy ruch sama. Po skopiowaniu przytrzymaniem zdjęcie wraca sprężyną z mniejszym odbiciem.

### D-393 · Węższy uchwyt przewijania i niższy nagłówek albumu (poprawka po W3)

- **Decyzja:** Uchwyt szybkiego przewijania ma 20×48 dp zamiast 40×48 dp, z tym samym celem dotyku 48 dp i 4 dp od krawędzi. Wysuwa się zza prawej krawędzi i chowa za nią sprężyną efektów M3 zamiast znikać od razu. Znaczniki lat przenikają razem z nim. Nagłówek albumu i kolekcji oraz pasek zaznaczenia w albumie mają 48 dp zamiast 64 dp.
- **Dlaczego:** Właściciel uznał uchwyt za zbyt szeroki i zbyt nagły. W albumie Kpop przy 4 kolumnach czwarty rząd z 29 czerwca kończył się 12,4 dp pod krawędzią widoku. Po zmianie zostaje 3,6 dp zapasu. Pasek zaznaczenia ma tę samą wysokość, żeby siatka nie przesuwała się przy wejściu w zaznaczanie.
- **ZASTĄPIONA w części przez D-399:** uchwyt szybkiego przewijania to kapsuła 12×44 dp na szynie 2 dp, która pojawia się bez opóźnienia i po chwyceniu poszerza się do 22×52 dp. Nagłówek albumu i pasek zaznaczenia (48 dp) bez zmian.

### D-394 · Wydanie 1.0.6 z poprawkami po 1.0.5 (po W3)

- **Decyzja:** Zmiany D-388–393 trafiają do wydania 1.0.6 z `versionCode` 10006, sekcjami „Dodano”, „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.6` jako wydaniem stabilnym. Właściciel zlecił wydanie po 122 próbach zakresu na POCO. Ciemnia 1.0.6 zmienia powiadomienia, linię stanu, menu i przyjmuje nowe opcjonalne pola paczki. Klisza 1.0.5 i Ciemnia 1.0.6 (oraz odwrotnie) nadal się porozumiewają, bo pola są opcjonalne. Bez migracji indeksu.
- **Dlaczego:** Tak jak przy D-387 poprawki zlecane przez właściciela wychodzą jako kolejne patche, a nowa Ciemnia trafia do właściciela tylko przez wydanie.

### D-395 · Natychmiastowy start Zdjęć bez utraty funkcji (poprawka po W3)

- **Decyzja:**
  - `ThumbnailDiskCache.read()` otwiera plik po walidacji klucza bez blokowania na skanie katalogu (`initialize()`), który pozostaje w ścieżce `write()` dla ewakuacji LRU. `ThumbnailLoader` sprawdza pamięć RAM przed przejściem na `Dispatchers.IO`, a `preloadCached()` dekoduje z dysku widoczny ekran bez wywoływania MediaStore.
  - `SettingsRepository` utrzymuje lustrzaną migawkę `StartupSettingsCache` w `SharedPreferences` (`peekStartupSettings()`), aktualizowaną przy każdym odczycie i zapisie DataStore; przy błędzie DataStore `OnboardingViewModel` nadal czyści ustawienia i pokazuje błąd odczytu. Zapytanie liczby widocznych elementów w `OnboardingViewModel` jest subskrybowane wyłącznie wtedy, gdy widoczny jest ekran pierwszego uruchomienia.
  - `StartupPreload` w `KliszaApplication.onCreate()` rozgrzewa font i Minikin w tle, odczytuje `peekStartupSettings()`, ładuje jedną szybką stronę startową (`MediaDao.photosInitialPage()`: 120/180/300 elementów), buduje `GridLayoutCache` (`PhotosTimeline` + mapa pozycji) poza głównym wątkiem i wczytuje z dysku pierwsze widoczne miniatury. `PhotosViewModel` publikuje najpierw stronę startową (z ponownym użyciem preloaded bez powtarzania zapytania), a pełne `observePhotos()` uruchamia po ułożeniu pierwszych dwóch klatek siatki. `MediaGrid` i `GridTile` odczytują gotową miniaturę z RAM synchronicznie (`peekThumbnail`) przed dekodowaniem ThumbHash.
  - `PhotosTimeline.create()` buforuje granice dnia i miesiąca w strefie telefonu zamiast wywoływać `Instant.atZone()` dla każdego elementu, a `MediaSort.sorted()` wykrywa w O(n) już posortowane listy bez alokacji. `IndexSyncStore.complete()` pomija transakcję zapisu i nie unieważnia `media_items`, gdy zbiór obecnych ID oraz stan synchronizacji nie zmieniły się.
  - Zależności spoza ekranu startowego (`ClaimFoldersViewModel`, `AlbumsViewModel`, `AlbumTransfers`, `CacheFolderSuggestions`, `TrashMaintenance`, `StatsRepository`, `Cleaner`, `CiemniaViewModel`) oraz zadania tła (`WorkManager`, `IndexSync`, `MediaEnrichmentQueue`, `Ciemnia.foreground`, `TrashMaintenance`) są inicjalizowane leniwie lub po narysowaniu pierwszych klatek siatki (z awaryjnym limitem 450 ms i natychmiastowym wybudzeniem przy pierwszym uruchomieniu lub intencjach głębokich). Bez zmian schematu Room (wersja 16), bez nowych zależności i bez usuwania funkcji.
- **Dlaczego:** Ślady `atrace` na POCO X3 Pro przy 21 266 elementach (w kompilacji `verify` i pełnym AOT `speed`) pokazały, że zimny start do pełnej siatki trwał 855–1023 ms (ostre miniatury po 1046–1236 ms) mimo pustej bazy UI: 568–616 ms pochłaniało czytanie wszystkich 23 stron Wstęgi przed pierwszą klatką, 120–144 ms blokada `ThumbnailDiskCache.initialize()` na 86 MB plików WebP, 273 ms równoległe zapytanie `observeClaimFolders()`, 46–105 ms grupowanie Wstęgi w głównym wątku oraz 435–440 ms zbędne ponowne odświeżenie Wstęgi wywołane przez 83 bezoperacyjne zapisy `UPDATE media_items SET isMissing = 0` w `IndexSyncStore.complete()`. Ocena zysku wymaga pomiaru release na POCO (D-034, D-258).
- **Sprawdzenie (2026-12-07):** Podpisany `app-release.apk` (7 348 838 B, zgodny certyfikat z 1.0.6) zmierzony 1:1 na POCO X3 Pro przy 21 266 elementach (5× zimny start, 3× gorący start, `atrace`): `verify` TTFD 1023 → 295 ms (TTID 274 ms już z siatką, gorący 74 ms, 3,47× szybciej), `speed-profile` TTFD 860 → 226 ms (TTID 217 ms, ostre miniatury ~233–252 ms, gorący 57 ms, 3,81× szybciej), `speed` TTFD 855 → 252 ms (TTID 238 ms, gorący 62 ms). W `atrace` (`speed-profile`): `GridPages PhotosInitial` trwało 12,8 ms, pełne `GridPages Photos` (556 ms), `WorkManager` i `IndexSync` startują dopiero po dwóch klatkach, podmiana pełnej listy trwa 14,0 ms, bez `observeClaimFolders()`, bez blokady `ThumbnailDiskCache.initialize()` i bez drugiego `GridPages Photos #2`. Zaliczone testy JVM (`test`, w tym `DeleteArchitectureTest` i `GridStartupTest`), `verifyModuleBoundaries`, `:app:lintDebug`, `verifyReleaseResources`, `repo-guard`, `lucide-gen --check` oraz 181/181 testów instrumentacyjnych na POCO w 24 klasach debug.

### D-396 · Wydanie 1.0.7 z szybszym startem (po W3)

- **Decyzja:** Zmiany D-395 trafiają do wydania 1.0.7 z `versionCode` 10007, sekcjami „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.7` jako wydaniem stabilnym. Właściciel zlecił wydanie po sprawdzeniu pracy z osobnego worktree (gałąź `optimize_klisza_startup` scalona do main bez konfliktów, fast-forward). Ciemnia 1.0.7 różni się od 1.0.6 tylko numerem wersji. Bez migracji indeksu (schemat 16) i bez zmian protokołu.
- **Dlaczego:** Tak jak przy D-394 poprawki zlecane przez właściciela wychodzą jako kolejne patche. Na POCO po pomiarach D-395 została lokalna kompilacja z numerem 1.0.6, więc telefon ma dostać opublikowany APK o nowym numerze.

### D-397 · Własny folder Gemini (po W3)

- **Decyzja:** Na polecenie właściciela Gemini dostaje ignorowany folder `gemini/` w głównym katalogu roboczym repozytorium, z dziennikiem `gemini/GEMINI.md` (krótkie raporty: co, kiedy i dlaczego). Folder należy tylko do niego. Gemini commituje wyłącznie na własnej gałęzi w worktree, nie scala do `main`, nie robi wydań i nie wypycha gałęzi bez polecenia właściciela. Zasady są w AGENTS.md, sekcja „Gemini”.
- **Dlaczego:** Worktree Gemini znikają po scaleniu, a narzędzia i raporty mają zostać w jednym miejscu poza repozytorium. Scalenie i wydanie zleca właściciel po sprawdzeniu gałęzi, tak jak przy D-396; każdy push gałęzi uruchamia CI.

### D-398 · Fizyka przewijania w stylu Galerii MIUI i usunięcie podwójnego skoku górnego paska (poprawka po W3)

- **Decyzja:**
  - `KliszaScrollPhysics` (`:core:model`) i `KliszaFlingBehavior` (`:core:designsystem`) zastępują domyślną krzywą potęgową Compose (`SplineBasedFloatDecayAnimationSpec`, gdzie dystans rośnie z `v^1,736`) czystym wykładniczym hamowaniem wiskotycznym `v(t) = v₀ · e^(-λt)` skalibrowanym bezpośrednio do pomiarów stockowej Galerii MIUI 14 (`com.miui.gallery 3.5.7.24-global`) na POCO X3 Pro: `λ = 2,05 s⁻¹`, współczynnik wejściowej prędkości `0,90` (kompensujący zawyżanie estymatora `VelocityTracker1D` Compose dla krótkich ruchów kciuka), miękki sufit prędkości `7000 dp/s` przez `cap · tanh(v / cap)` i niski próg zatrzymania `5,5 dp/s` zapewniający płynne wygasanie bezwładności. `rememberKliszaFlingBehavior()` podpinamy we wszystkich 40 przewijanych kontenerach modułu `:app` (`MediaGrid`, `AlbumsTab`, `TrashScreen`, `Cleaner`, `Stats`, `Ciemnia`, `Settings`, arkusze i okna dialogowe), zachowując obsługę skali animacji `0` (`MotionDurationScale(1f)` jak w domyślnym `DefaultFlingBehavior`).
  - `GalleryShell` przenosi `gallery_bar` i `PhotosIndexProgress` do warstwy nakładanej (`Box`) nad nieruchomym `HorizontalPager`, przekazując `LocalGalleryTopPadding`, bezrekompozycyjny odczyt `LocalGalleryVisibleTopInset` (`() -> Int`) oraz `LocalGalleryRevealTopBar`. Chowanie i odsłanianie paska przechodzi na `onPostScroll` (z dopełnieniem `available.y > 0` na górnej krawędzi), a `GridViewerAnchor`, `GridSelection` i `GridZoomState` uwzględniają `beforeContentPadding`; `MediaGrid` odfiltrowuje z raportowania widoczności i kolejki miniatur kafelki całkowicie schowane za nieprzezroczystym górnym paskiem.
- **Dlaczego:** Pomiary porównawcze 1:1 na POCO X3 Pro wykazały, że Galeria MIUI hamuje wykładniczo (`R² = 0,997–0,998`, `λ ≈ 2,05 s⁻¹`), podczas gdy w Kliszy 1.0.7 cztery nakładające się czynniki czyniły przewijanie zbyt czułym i nerwowym: (1) chowanie górnego paska 192 px w `Column` przy `onPreScroll` przesuwało kafelki z podwójną prędkością palca (`200%`) na początku każdego zjazdu i przy każdej zmianie kierunku w górę, (2) krzywa potęgowa Compose zatrzymywała delikatne gesty 3,5× za krótko i wystrzeliwała mocne gesty ponad 21 500 px (~80 rzędów), (3) `VelocityTracker1D` zawyżał prędkość typowych machnięć kciukiem o 25–48% (2,65× szybszy rozmazany ruch średni niż w MIUI), co dodatkowo (4) stale uruchamiało pauzę dekodowania miniatur powyżej 6 rzędów/s.
- **Sprawdzenie na POCO (2026-12-07):** Podpisany `app-release.apk` (7 381 606 B, `apksigner` OK, zgodny certyfikat z 1.0.7) zmierzony 1:1 tymi samymi gestami `input swipe` wobec Galerii MIUI 14: `slow_drag` 600 px/600 ms → `1002 px` (MIUI `1005 px`, błąd 0,3%), `gentle_flick` 500 px/250 ms → `1332 px / 2346 ms` (MIUI `1451 px / 2308 ms`), `medium_flick` → `2702 ms` (MIUI `2743 ms`), `brisk_flick` → `3028 ms` (MIUI `3152 ms`), `fast_flick` → `3230 ms` (MIUI `3342 ms`), `hard_flick` → `3425 ms` (MIUI `3699 ms`), `mid_thumb` 500 px/80 ms → `2894 ms` (MIUI `2810 ms`, 159 klatek), `mid_up_drag` → `-801 px` bez podwójnego skoku paska. Zaliczone lokalnie `test`, `verifyModuleBoundaries`, `:app:lintDebug`, `verifyReleaseResources`, `lucide-gen`, `repo-guard` oraz na POCO: 38/38 testów zakresu (`PhotosFastScrollTest`, `NavigationScreenTest`, `GalleryChromeTest`), 17/17 (`GridPinchTest`, `MediaGridTest`), pełna regresja 290/292 + powtórka 2 klas z niezależnymi wyścigami 29/29 OK.

### D-399 · Bezopóźnieniowy uchwyt szybkiego przewijania i zunifikowany pasek krawędziowy (poprawka po W3, zastępuje część D-393)

- **Decyzja:**
  - `PhotosFastScroll` utrzymuje zamontowany kontener toru przez cały czas przewijalności (bez niszczenia `BoxWithConstraints`), reaguje na `grid.isScrollInProgress` w zerowej klatce bez opóźnienia kolejki `snapshotFlow`, korzysta ze sprężyn M3 Expressive (`fastEffectsSpec` przy wejściu, `defaultEffectsSpec` przy wyjściu po `900 ms` bezczynności, `1500 ms` przy nawigacji dostępności `SetProgress`), a wysokość roboczą oblicza z odjęciem `beforeContentPadding + afterContentPadding` i startem poniżej `LocalGalleryVisibleTopInset`.
  - Wygląd odpowiada kierunkowi „Papier i Ciemnia”: delikatna szyna `2 dp` (`outlineVariant`), smukła kapsuła `12×44 dp` (4 dp od prawej krawędzi, cel dotyku `48×52 dp`) z neutralnym tłem motywu i pionowym rdzeniem `primary` (Maska). Chwycenie lub fokus uruchamia haptykę (`SELECTION_TICK`) i morfuje uchwyt (`fastSpatialSpec`) w asymetryczną zakładkę `22×52 dp` w kolorze `primary` z parą szewronów `onPrimary` rysowanych w `Canvas`. Dymek daty/sortowania zyskuje asymetryczny kształt wskazujący uchwyt, pasek akcentu `3 dp` i płynne pojawianie/znikanie (`220 ms` po puszczeniu palca).
  - Nowy komponent `KliszaVerticalScrollbar` (`:core:designsystem`, czyste `drawBehind` bez rekompozycji na klatkę) dodaje ten sam spójny, bezopóźnieniowy wskaźnik krawędziowy (`4 dp` `primary` z obwódką `surface` na szynie `2 dp`) do pozostałych głównych ekranów przewijanych (`AlbumsTab`, `TrashScreen`, `Cleaner`, `Stats`, `Settings`, `CiemniaHub`, `CiemniaEventLog`, `ClaimFolders`, `HiddenFolders`, `AddToAlbumSheet`).
- **Dlaczego:** Dotychczasowy uchwyt `20×48 dp` niszczył podkompozycję `BoxWithConstraints` w spoczynku (4–5 klatek zimnego opóźnienia przy każdym geście), wisiał nieruchomo przez `1500 ms` razem z nieanimowanym dymkiem i nie istniał na pozostałych ekranach przewijanych. Nowa konstrukcja zachowuje pełną dostępność (cel ≥48 dp, `SetProgress`, 200% tekstu, brak ikon Material, szacunek dla skali animacji 0) i nie dodaje rekompozycji podczas przewijania.

### D-400 · Wydanie 1.0.8 z fizyką przewijania i nowym uchwytem (po W3)

- **Decyzja:** Zmiany D-398–399 trafiają do wydania 1.0.8 z `versionCode` 10008, sekcjami „Dodano”, „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.8` jako wydaniem stabilnym. Właściciel zlecił wydanie po sprawdzeniu pracy Gemini z osobnego worktree (gałąź `miui_scroll_physics_gallery` scalona do main bez konfliktów, fast-forward). Ciemnia 1.0.8 różni się od 1.0.7 tylko numerem wersji. Bez migracji indeksu (schemat 16) i bez zmian protokołu.
- **Dlaczego:** Tak jak przy D-396 poprawki zlecane przez właściciela wychodzą jako kolejne patche. Na POCO po pomiarach D-398 został lokalnie zbudowany `app-release.apk` z numerem 1.0.7, więc telefon ma dostać opublikowany APK o nowym numerze.

### D-401 · Ostre miniatury podczas przewijania, skalowanie 4/8/12 i pamięć `HARDWARE` (poprawka po W3, zastępuje część D-233)

- **Decyzja:**
  - `GridTile` nie zastępuje już raz załadowanej miniatury podglądem ThumbHash przy `paused` (usunięto `if (paused) null`), a `GridThumbnails.pause()` anuluje oczekujące odczyty przy szybkim przewijaniu, zmianie zakładki lub otwarciu Przeglądarki bez kasowania już wczytanych bitmap; `MediaGrid` czyści `GridThumbnails`/`TileImages` dopiero w `DisposableEffect` przy opuszczeniu kompozycji. `rememberGridMotionState` zwraca `State<GridMotion>` obserwowany tylko w `snapshotFlow` (zero rekompozycji kafelków) i próbkuje maks. 36 kafelków na klatkę zamiast 324 przy 12 kolumnach.
  - `GridScroll.pauseRowsPerSecond` skaluje próg pauzowania nowych pobrań pod gęstość siatki: `10 / 16 / 20` wierszy/s dla `4 / 8 / 12` kolumn (zamiast `6 / 6 / 4`, gdzie 4 wiersze/s przy 12 kolumnach oznaczało 368 px/s i pauzowało każdy gest).
  - `ThumbnailMemory.hardwareBudgetBytes()` przydziela 96 MiB dla bitmap `HARDWARE` na urządzeniach non-low-RAM (z zachowaniem dotychczasowego `budgetBytes()` dla testów), a `ThumbnailLoader` liczy 32 KiB natywnego narzutu gralloc na wpis (dla pamięci ≥8 MiB), używa bezskrótowego `MemoryKey` w RAM, indeksu `peekBest()` między gęstościami 4/8/12 dla tej samej wersji pliku, miękkiego przycinania w `trimMemory(level)`, rozdzielonych semaforów `diskPermits(4)` i `fetchPermits(4)`, stratnego `WEBP_LOSSY` (85/80/75) z bezpośrednim `source.copy(HARDWARE, false)` oraz ograniczenia zapisu `setLastModified` w `ThumbnailDiskCache` do raz na 60 s.
  - `TileBadges` pre-renderuje w procesowej pamięci podręcznej (`SharedBadgeSprites`) pojedyncze sprite'y `ImageBitmap` dla ikon z poświatą i kropki 12 kolumn (zamiast ~300 shaderów `Brush.radialGradient` na klatkę). `GridZoomState` buduje `PhotosTimeline` dla dużych siatek na `Dispatchers.Default` i zapamiętuje układ dla kolejnej gęstości.
- **Dlaczego:** Pomiary porównawcze 1:1 na POCO X3 Pro (Klisza 1.0.8 vs Galeria MIUI 14, 21 266 elementów) i ślady `atrace` wykazały, że (1) `if (paused) null` cofało ostre miniatury do ThumbHasha przy przewijaniu góra/dół, szczególnie przy 12 kolumnach z progiem 4 wierszy/s, (2) 32 MiB mieściło tylko ~3,2 ekranu 4-kolumnowego, a `peek()` wykonywał SHA-256/`String.format` na wątku UI, (3) kropki 12 kolumn generowały `SlowDraw=123` i 30,37% klatek z zacięciem (`P95 61 ms`, `P99 121 ms`), a (4) brak narzutu gralloc powodował przy 12 kolumnach wzrost `Native Heap` o +82 MB.

### D-402 · Płynne przełączanie zakładek, albumów, kolekcji, Przeglądarki i trybu zaznaczania (poprawka po W3)

- **Decyzja:**
  - `GalleryShell` utrzymuje drugą zakładkę gotową po ustabilizowaniu startu (`beyondViewportPageCount = 1`, z ukrywaniem semantyki nieaktywnej strony przez `PagerPage` i animacją pigułki w `graphicsLayer`) oraz nakłada dolny pasek zaznaczania w `Box` z `LocalGalleryBottomPadding`, nie zmieniając rozmiaru `HorizontalPager`.
  - `KliszaApp` utrzymuje `GalleryShell` pod `AlbumScreen` (pomijając rysowanie w fazie draw przez `drawWithContent` i ukrywając semantykę), stabilizuje `onOpen`, izoluje widoczność paska snackbarów oraz nie przerywa `active` na `PhotosTab` przy otwieraniu Przeglądarki. `CoverImage` odczytuje `LocalThumbnailPeek` synchronicznie i kluczuje obraz po wersji medium zamiast `sizePx`.
  - `AlbumsViewModel.state` i `PhotosViewModel.state` używają `WhileSubscribed(30_000)` (koniec z 4× 320–560 ms ponownymi skanami SQL przy powrocie z albumu/kolekcji); `MediaDao.albumInitialPage()`/`collectionInitialPage()` i `AlbumsViewModel` emitują szybką pierwszą stronę dla `DATE DESCENDING` z wstępnie obliczonym `GridLayoutCache` poza wątkiem głównym.
  - Zaznaczanie używa O(k) `SelectionSummary.from(..., positions)`, `SelectionMode.indexed`, jednego detektora tapnięć na poziomie `LazyVerticalGrid`, stabilnego `SelectionActionBar` (bez `key(destination.selected)`, z tłumieniem fałszywego impulsu w `FavoriteIcon`) oraz `GridTileSelection` z `derivedStateOf` na kafelek (tapnięcie kolejnego kafelka rekomponuje 1 kafelek zamiast 36–324).
- **Sprawdzenie na POCO (2026-12-08, commit `efdc261`):** Zaliczone lokalnie `test`, `verifyModuleBoundaries`, `:app:lintDebug`, `verifyReleaseResources`, `repo-guard`, `lucide-gen --check`, `icon-gen --check`. Podpisany `app-release.apk` (`7 397 990 B`, `apksigner` OK, certyfikat `CN=Klisza` zgodny z 1.0.8) w trybie ART `verify` na 21 266 elementach (1:1 przed → po): przewijanie 4 kol. jank `1,54% → 1,01%` (run 1: `0,50%`, MAX `17,4 ms`, `MissedVsync=0`), 8 kol. `3,32% → 0,84%` (`P95 26 → 17 ms`, `P99 48 → 27 ms`), 12 kol. `30,37% → 7,36%` (run 1: `6,20%`, `P95 61 → 34 ms`, `P99 121 → 61 ms`, `SlowDraw 123 → 27`, `Native Heap 43,8 MB`, PSS `244 MB` vs `315 MB` MIUI), zakładki 4 kol. `P99 81 → 53 ms` (w `atrace` `79,5 → 34,5 ms` i brak 4× 440 ms skanów SQL), album `P95 61 → 42 ms` (`P99 109 → 73 ms`, `UI_P95 54,7 → 25,2 ms`, powrót w `atrace` `134,4 → 52,9 ms`), kolekcje `P95 89 → 61 ms` (`P99 101 → 61 ms`, `UI_P95 79,9 → 44,8 ms`), Przeglądarka `P99 85 → 61 ms` (`UI_P95 33,3 → 17,5 ms`), zaznaczanie `P99 250 → 150 ms`. Zimny start bez regresji wobec D-395: mediana `TTID 276 ms`, `TTFD 297 ms` (3 próby `verify`). Pełna regresja na POCO: `295/295 OK` (445,5 s, 0 błędów, 1 oczekiwane pominięcie `CiemniaConformanceTest.runScenario`).

### D-403 · Wydanie 1.0.9 z ostrymi miniaturami i płynniejszym przełączaniem (po W3)

- **Decyzja:** Zmiany D-401–402 trafiają do wydania 1.0.9 z `versionCode` 10009, sekcjami „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.9` jako wydaniem stabilnym. Właściciel zlecił wydanie po sprawdzeniu pracy Gemini z osobnego worktree (gałąź `fix_thumbnail_blur_scroll` scalona do main bez konfliktów, fast-forward). Ciemnia 1.0.9 różni się od 1.0.8 tylko numerem wersji. Bez migracji indeksu (schemat 16) i bez zmian protokołu. Klucze cache miniatur na dysku się nie zmieniły, więc dotychczasowe wpisy WebP bezstratne zostają ważne, a nowe są zapisywane stratnie.
- **Dlaczego:** Tak jak przy D-396 i D-400 poprawki zlecane przez właściciela wychodzą jako kolejne patche. Na POCO po pomiarach D-401–402 został lokalnie zbudowany `app-release.apk` z numerem 1.0.8, więc telefon ma dostać opublikowany APK o nowym numerze.

### D-404 · Optymalizacja czasów otwierania i zamykania okien, sekcji i interfejsów Kliszy (poprawka po W3)

- **Decyzja:**
  - `KliszaMotionScheme` (`:core:designsystem`) zastępuje domyślne `MotionScheme.expressive()` bardziej zwartymi sprężynami z jawnymi progami `visibilityThreshold` w `KliszaMotion` (bez długich podpikselowych ogonów wygaszania), a `MenuScrimHost` używa `fastEffectsSpec`.
  - Nowe prymitywy w `KliszaModals` (`KliszaBottomSheet`, `KliszaBottomSheetPresence`, `KliszaAlertDialog`, `KliszaDialogPresence`, `KliszaModalSlot`) obejmują wszystkie arkusze dolne (8) i wszystkie okna dialogowe (31 w 23 plikach) w `:app`. `KliszaBottomSheet` stosuje lokalny `SheetHostMotionScheme` z progiem `1 px` (eliminując ogon `0,01 px` w `AnchoredDraggableState` z Material 3 `1.5.0-alpha15`, który wydłużał otwieranie do ~860–993 ms) oraz animuje `sheetState.hide()` również przy zamykaniu programowym po akcji. `KliszaAlertDialog` zastępuje surowy `AlertDialog` pełnoekranowym `BasicAlertDialog` bez platformowej animacji okna, z płynną animacją GPU (skala, zanikanie i zsynchronizowana zasłona) w obie strony.
  - `Viewer` łączy Opcje i Szczegóły w jednym oknie `KliszaBottomSheetPresence` z płynnym przejściem `KliszaSectionTransition`, `ViewerMotion` skraca otwieranie i zamykanie bez zbędnej blokady `interactive = false` (a zamknięcie bez kafelka pomija sprężynę przestrzenną), `ViewerChrome` skraca awaryjny limit czasu pasków (`1000 → 450 ms`, przy zachowaniu D-392), a `GalleryShell`, `AlbumScreen` i `TrashScreen` płynnie animują paski zaznaczania przez `KliszaOverlayBarTransition` (w `AlbumScreen` dolny pasek nakładany w `Box` z `LocalGalleryBottomPadding`, bez zmiany rozmiaru siatki).
  - `KliszaApp` utrzymuje ciepły `GalleryShell` pod wszystkimi ekranami wtórnymi (`Album`, `Kolekcje`, `Ustawienia`, `Ciemnia`, `Kosz`, `Statystyki`, `Sprzątacz`, `Archiwizacja`, `Ukryte foldery`, `Własne foldery`) w jednym GPU `KliszaScreenOverlay` (z pomijaniem rysowania tła przy kryciu `>= 0,995`, osłoną `privateShield` dla Prywatnych, zachowaniem zawartości albumu na czas wygasania i `LocalOverlayActive` dla `BackHandler`), a podsekcje (`CiemniaHub`, `CleanerRoute`, `StatsScreen`, `ArchiveFlow`, pierwszy start) przełączają się płynnie przez `KliszaSectionTransition`. Wszystkie przejścia respektują skalę animacji `0` (DS-RUCH-3), bez usuwania funkcjonalności i bez zmian schematu Room ani protokołu.
- **Dlaczego:** Pomiar porównawczy 1:1 na POCO X3 Pro (Klisza 1.0.9 vs stockowa Galeria MIUI 14, 60 Hz, ART `verify`, 21 266 elementów) ujawnił cztery przyczyny opóźnień i nagłych ucięć: (1) otwieranie arkuszy dolnych M3 trwało 864–993 ms (50–56 kl.) przez brak progu w pikselach (`visibilityThreshold`), (2) przejście Opcje → Szczegóły trwało 1010 ms przez zamykanie i tworzenie drugiego okna `Dialog`, (3) wszystkie ekrany pełne, okna dialogowe, paski zaznaczania i programowo zamykane arkusze ucinały się w 0–1 kl., (4) zamykanie ekranów innych niż Album niszczyło `GalleryShell`, powodując zacięcia zimnej rekompozycji 65–81 ms (`Kosz` 80,7 ms, `Statystyki` 75,8 ms, `Ciemnia` 69,4 ms, `Ustawienia` 66,3 ms, `Sprzątacz` 65,0 ms).
- **Sprawdzenie na POCO (2026-12-09, gałąź `optimize_window_transitions`):** Zaliczone lokalnie `test` (w tym `KliszaMotionTest` i `DeleteArchitectureTest`), `verifyModuleBoundaries`, `:app:lintDebug`, `verifyReleaseResources`, `repo-guard`, `lucide-gen --check`, `icon-gen --check`. Podpisany `app-release.apk` (`7 447 146 B`, `apksigner` OK, certyfikat `CN=Klisza` zgodny z 1.0.9) na POCO X3 Pro (60 Hz, ART `verify`, 21 266 elementów, 1:1 przed → po): zakładki `356–357 → 257 ms` (15 kl., MIUI 555 ms), Przeglądarka otwarcie `364–378 → 242–244 ms`, zamknięcie `379–384 → 225–230 ms`, gest zamknięcia `546 → 412 ms`, menu `170 → 74 ms` otw. / `183 → 84 ms` zam. (szybciej niż MIUI 89 ms), arkusz Opcje otw. `864 → 310 ms` (17 kl.) / zam. `13 kl.`, Dodaj do albumu otw. `993 → 442 ms` (wjazd `341 ms`) / zam. `13 kl.`, Szczegóły otw. `1010 → 675 ms` (1 okno), zaznaczanie w albumie wejście `389 → 236 ms` / wyjście `242 → 212 ms`, dialogi płynne otwarcie `11–12 kl. / 191–223 ms` i zamknięcie `8–10 kl.` (0% zacięć zamiast ucięcia 0–1 kl.), zamknięcie ekranów bez ucięć i bez zacięć: Kosz max `80,7 → 15,8 ms` (0%), Statystyki `75,8 → 10,5 ms` (0%), Ciemnia `69,4 → 16,4 ms` (0%), Ustawienia `66,3 → 16,9 ms`, Sprzątacz `65,0 → 10,4 ms` (0%), Album/Kolekcje płynne wygasanie `12–13 kl. / 196–210 ms`. Brak regresji na `release`: przewijanie 4 kol. `0,00%` zacięć (`576 kl., P95 9 ms, P99 11 ms, MissedVsync 0`), 12 kol. `5,49%` (`P95 29 ms, SlowDraw 15`), pamięć bez wycieków (`PSS 115,9 → 127,5` w Ustawieniach `→ 117,5 MB` po wyjściu; `262 MB` po 12 kol.), zimny start mediana `TTID 279 / TTFD 298 ms` (wobec `276 / 297 ms` w D-402). Testy na POCO: zakres `98/98 OK`, pełna regresja `295/295 OK` (398,6 s, 0 błędów, 1 oczekiwane pominięcie `CiemniaConformanceTest.runScenario`). Pakiety testowe `debug` i `androidTest` oraz nowe katalogi testowe usunięto z telefonu.

### D-405 · Wydanie 1.0.10 z szybszymi i płynnymi przejściami (po W3)

- **Decyzja:** Zmiany D-404 trafiają do wydania 1.0.10 z `versionCode` 10010, sekcjami „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.10` jako wydaniem stabilnym. Właściciel zlecił wydanie po sprawdzeniu pracy Gemini z osobnego worktree (gałąź `optimize_window_transitions` scalona do main bez konfliktów, fast-forward). DS-RUCH-1 w DESIGN wskazuje teraz `KliszaMotionScheme` i `KliszaMotion` zamiast samego `MotionScheme.expressive()`, a D-392 dostaje dopisek o limicie 450 ms. Ciemnia 1.0.10 różni się od 1.0.9 tylko numerem wersji. Bez migracji indeksu (schemat 16) i bez zmian protokołu.
- **Dlaczego:** Tak jak przy D-396, D-400 i D-403 poprawki zlecane przez właściciela wychodzą jako kolejne patche. Na POCO po pomiarach D-404 został lokalnie zbudowany `app-release.apk` z numerem 1.0.9 (zainstalowany 2026-12-09 o 07:20), więc telefon ma dostać opublikowany APK o nowym numerze.

### D-406 · Optymalizacja wąskich gardeł przetwarzania danych i bazy SQLite (poprawka po W3)

- **Decyzja:**
  - **Indeks Room v17 (`MIGRATION_16_17`):** Dodajemy 12 ukierunkowanych indeksów: w `media_items` `albumId/takenAt/mediaId`, `takenAt/mediaId`, `mediaType/takenAt/mediaId`, `enrichmentVersion`, `sizeBytes`, `isPrivate` i `ownerPackageName`, w `albums` `volumeName/hideScope` i `path`, w `batches` `finishedAtMs/state`, w `transfer_queue` `state`, w `event_log` `type/occurredAtMs`. Usuwamy 3 nadmiarowe indeksy (`media_items.albumId`, `media_items.takenAt`, `transfer_queue.batchId`, które pokrywają indeksy złożone) i ustawiamy `PRAGMA temp_store = MEMORY` oraz `PRAGMA cache_size = -8000` (bez zmiany protokołu). Przepisujemy skorelowane podzapytania `APP_HIDDEN`/`FOLDER_VISIBLE`/`SYSTEM_HIDDEN` na nieskorelowane `IN`/`NOT IN`, rozdzielamy zapytania okładek i siatek kolekcji, zdejmujemy blokujące `@Transaction` z 8 czystych zapytań `Flow` oraz z czystych odczytów w `TrashRepository`/`TransferQueue`, wynosimy zapis manifestu Kosza przed blokadę transakcji w `TransferQueue.recordReceipt` i zbieramy aktualizacje w `AlbumRepository`.
  - **Statystyki i Sprzątacz:** `StatsRepository` czyta indeks kluczowo stronami po 4000 `rowid` (`StatsCompactRow` z maską bitową bez `thumbHash`), pobiera pełne wiersze wyłącznie dla ≤14 rekordów, buforuje odczyt ukryć systemowych (`indexedUriLookup`), agreguje jednoprzebiegowo (`StatsRecordTracker`, `StatsTimeAccumulator`, `IntCounter`) i utrzymuje wynik w pamięci przez `WhileSubscribed(30_000)`. `Cleaner` zastępuje pełny odczyt kandydatów lekkim `(mediaId, perceptualHash)` + LSH na płaskich `IntArray`, scala `DARK`/`BLURRY`/`TINY` w jedno zapytanie, używa dedykowanych indeksowanych zapytań dla dużych filmów, nieotwieranych i starych zrzutów, grupuje strumienie z `WhileSubscribed(30_000)` i zaznacza kafelki w O(k) z per-kafelkowym `derivedStateOf`.
  - **Wzbogacanie, synchronizacja, cache i dekodery:** Prekalkulujemy tablice cosinusów w `ThumbHash` (bitowo identyczne), dodajemy szybkie ścieżki bez regexów w `DetectedFormat`/`FileNameParser`/`DatePolicy`, wynosimy skanowanie i zapis plików w `ThumbnailDiskCache` poza blokadę `synchronized`, dodajemy deduplikację w locie i poprawkę recyklingu `toHardware()` w `ThumbnailLoader`, ograniczamy otwarcia FD w `MediaContentReader`, zapisujemy skróty `applyContentHashes` w wsadach po 16, omijamy zbędne zapisy w `IndexSyncStore`, nie uruchamiamy `MediaEnrichmentWorker` przy 0 zaległych elementów i utrzymujemy `SourceAppRepository` w pamięci podręcznej.
  - **Siatka, Przeglądarka, Pliki i Ciemnia:** Rozdzielamy sortowanie/budowę mapy pozycji od zmiany gęstości kolumn przy szczypaniu (`PhotosViewModel`, `AlbumsViewModel`), przyspieszamy `PhotosScroll`, `MediaSort` (prymitywne komparatory i bezalokacyjny `NaturalName`), `PhotosFastScroll` (spakowany `Long`), `TileBadges` (bezpośrednie pola sprite'ów), `ClaimFoldersViewModel` (`WhileSubscribed(5_000)`), `SourceIconCache` (dekodowanie ikon poza wątkiem głównym) i `KliszaApp` (O(k) zaznaczanie, pauzowanie siatki pod Przeglądarką, izolacja `CiemniaIndicator`). W Przeglądarce `MediaDetailsReader` otwiera jeden FD, `DetailsPanel` ma cache LRU i prefetch od otwarcia Opcji, `Viewer` zachowuje `ExoPlayer` i `MotionPhoto` podczas przeciągania (pauzując odtwarzanie), `Filmstrip` izoluje odświeżanie 10 Hz `playheadMs`, `MotionPhotoView` działa asynchronicznie, `ViewerRegions`/`ViewerZoom` otwierają jeden FD z debounce i cache `ImageBitmap`, `ExternalMedia`/`ExternalViewer` łączą zapytania i sortują w tle, a `WatermarkRenderer` buforuje siatkę luminancji 64×64. W operacjach plikowych i Ciemni `AlbumMediaStore` buforuje wolumeny (5 s), `DeleteCoordinator`/`AlbumTransfers`/`PrivateAlbum` grupują zapisy `trash-manifest.json`, listy katalogów i skróty SHA-256, `TrashMaintenance` i `CiemniaTransferWork` używają stałych nazw zadań `WorkManager` z dławieniem postępu/powiadomień, `CiemniaNetwork`/`AndroidCiemniaDiscovery`/`CiemniaClient`/`PairingStore` przenoszą IPC/NSD/TLS poza wątek główny z cache, a `CiemniaQueueSender` liczy statystyki paczki jednym zapytaniem, wysyła z puli roboczej (bez blokowania małych zdjęć za dużym filmem) i zapisuje offset co 8 MB / 3 s. Bez usuwania funkcjonalności i bez zmian protokołu ani wersji.
- **Dlaczego:** Audyt statyczny wszystkich modułów Androida oraz profilowanie `atrace`/`dumpsys meminfo` na POCO X3 Pro (Klisza 1.0.10, 21 266 prawdziwych elementów) wykazały, że największe wąskie gardła leżały w nieindeksowanych pełnych skanach SQLite, kwadratowych ponownych odczytach 2 MB okien `CursorWindow` w Statystykach (`4,37 s`) i Sprzątaczu (`6,70 s`), skorelowanych podzapytaniach okładek kolekcji przy starcie (`1,87 s`), wielokrotnych otwarciach FD, pracy synchronicznej na wątku głównym (ikony, `ExoPlayer.release`, `MotionPhotoView`, NSD/TLS Ciemni, 30–50 Hz rekompozycje przy transferze) oraz zapisach manifestu/offsetu na każdy plik lub blok 1 MB.
- **Sprawdzenie na POCO (2026-12-13, gałąź `performance_bottlenecks_audit`):** Zaliczone lokalnie `test` (wszystkie moduły JVM, w tym `DeleteArchitectureTest`), `verifyModuleBoundaries`, `:app:lintDebug`, `verifyReleaseResources`, `repo-guard`, `lucide-gen --check`, `icon-gen --check`, `:app:signingReport` i `apksigner` (`app-release.apk` 7 529 058 B, certyfikat zgodny z 1.0.10). Testy instrumentalne na POCO: zakres `97/97 OK` (0 pominięć), pierwsza pełna seria wykryła naruszenie sekwencyjnego prefetchu w `GridThumbnailsTest` (poprawione w `56b0eaa`, `GridThumbnailsTest 4/4 OK`), druga pełna seria `295/296` + powtórka `NavigationScreenTest 24/24 OK` (1 oczekiwane pominięcie `CiemniaConformanceTest.runScenario`). Pomiar 1:1 na podpisanym `release` (POCO X3 Pro, 21 266 elementów, ART `verify`, przed 1.0.10 → po): Statystyki CPU SQLite `4371,7 → 136,8–177,3 ms` (wall-clock `~4,47 s → ~0,28 s`), Sprzątacz CPU SQLite `6698,4 → 290,0–299,0 ms` (wall-clock `3,67 s → 0,34 s`, podobieństwa `2902 → 59,7–74,0 ms`, Java Heap `63,3 → 40,8 MB`, PSS `206,6 → 179,0 MB`), 3× okładka kolekcji przy starcie `1867,4 → 198,0–208,5 ms`, karty albumów `418,9 → 195,6–229,2 ms`, sugestie cache `320,7 → 47,6–79,2 ms`, cele albumów `48,7 → 1,9 ms`, kolekcja Filmy `331,0 → 58,2 ms`, Zrzuty ekranu `309,0 → 70,6 ms`, otwarcie albumu `10,8 → 5,9 ms`, suma SQLite przy starcie `3439,6 → 1820,3–2185,8 ms`, zimny start `250–259 ms` (jednorazowa migracja `16→17`: `362 ms`), łączny CPU ciężkich zapytań `SELECT m.mediaId...` w całej sesji `13 325 → 1 351–1 449 ms` (~10× mniej). Pakiety testowe odinstalowane, nowe katalogi testowe i ślady usunięte.

### D-407 · Wydanie 1.0.11 z szybszym indeksem, Statystykami i Sprzątaczem (po W3)

- **Decyzja:** Zmiany D-406 trafiają do wydania 1.0.11 z `versionCode` 10011, sekcjami „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.11` jako wydaniem stabilnym. Właściciel zlecił wydanie po sprawdzeniu pracy Gemini z osobnego worktree (gałąź `performance_bottlenecks_audit` scalona do main bez konfliktów, fast-forward). Indeks przechodzi migrację 16→17 (schemat 17, tylko indeksy, bez zmian danych), protokół się nie zmienia. D-372 dostaje dopisek o odczytach bez transakcji. Ciemnia 1.0.11 różni się od 1.0.10 tylko numerem wersji.
- **Dlaczego:** Tak jak przy D-396, D-400, D-403 i D-405 poprawki zlecane przez właściciela wychodzą jako kolejne patche. Przegląd diffu nie znalazł błędów blokujących. Uwagi bez wpływu na wydanie: zadania WorkManager `ciemnia-transfer-retry` i `trash-deadline` mają stałe nazwy z `REPLACE`, więc uruchomione z tej nazwy anulują same siebie przy planowaniu kolejnego terminu (po zakończonej pracy). Zbiorcze przenoszenie do Kosza zapisuje `trash-manifest.json` raz na końcu zamiast przed każdym plikiem, a brakujące wpisy po przerwaniu procesu odtwarza `recoverManifests` z indeksu przy kolejnym starcie. `PRAGMA temp_store` i `cache_size` działają tylko na połączeniu otwartym w `onOpen`, nie na wszystkich połączeniach pomocniczych Room.

## Dziennik decyzji pętli 2

### D-408 · Pętla 2 przyrostowa i kategoria O · Otwarcie (planowanie pętli 2)
- **Decyzja:** Właściciel otwiera pętlę 2 bez pełnego planu. Kategorie i etapy dopisuje przyrostowo w `docs/plans/LOOP-2.md`.
  - Pierwsza kategoria to O · Otwarcie, zamykana wydaniem 1.1.0:
    - O1 · Przegląd przed upublicznieniem;
    - O2 · Upublicznienie i ustawienia repozytorium;
    - O3 · Ikona Kliszy z głębią, w dwóch częściach;
    - O4 · Ikona Ciemni według tego samego wzoru;
    - O5 · README i grafiki;
    - O6 · Strona na GitHub Pages.
  - Litera O, bo P zajmuje Protokół z pętli 1.
  - Dziennik pętli 2 jest osobną sekcją z numeracją od D-408.
  - Gdy kategorie w tabeli się skończą, agent zatrzymuje się i pisze to właścicielowi, zamiast zamykać pętlę.
  - Poprawki zlecone poza etapami należą do pętli 2 jako stała kategoria U · Uwagi: zakres commitów `U`, decyzje z dopiskiem „(poprawka U)”, wydania jako kolejne patche. W pętli 1 takie poprawki były przypisywane do W3.
- **Dlaczego:** Planowanie całej pętli naraz zajęłoby właścicielowi zbyt dużo czasu. Upublicznienie idzie przed ikonami, bo publiczne repozytorium ma minuty Actions bez limitu na standardowych runnerach. README i strona idą po ikonach, bo je pokazują.

### D-409 · Publiczne repozytorium, licencja GPL-3.0 i zgłoszenia (planowanie pętli 2)
- **Decyzja:**
  - Repozytorium staje się publiczne w O2. To decyzja właściciela, która kończy stan „prywatne” z O-1 i D-103. Reguły prywatności z D-103 i reguły 10 AGENTS.md obowiązują dalej.
  - Licencja GPL-3.0-or-later zastępuje „Wszelkie prawa zastrzeżone”, jeśli licencje zależności na to pozwalają. Sprawdzenie odbywa się w O1.
  - Issues są włączone, z polskimi formularzami „Błąd” i „Propozycja”. PR-y z zewnątrz nie są przyjmowane. Luki zgłasza się tylko prywatnie, według `SECURITY.md`.
  - Historii Gita się nie przepisuje. Nazwa albumu, liczby z galerii i model telefonu w dokumentach zostają.
  - Strona projektu jest tylko po polsku, jak aplikacja.
- **Dlaczego:** Licencja copyleft pozwala na publikację w IzzyOnDroid i F-Droid, a nikt nie zrobi z kodu zamkniętej kopii. Przepisanie historii zmieniłoby skróty commitów, a z nimi tagi i wydania, a znalezione dane nie są sekretami. Projekt prowadzi jedna osoba, więc przegląd obcego kodu byłby dla niej zbyt kosztowny.

### D-410 · Ikony Kliszy i Ciemni z głębią (planowanie pętli 2)
- **Decyzja:**
  - Obie ikony zachowują kształt, układ i kolory bazowe, a zyskują głębię: gradienty, odblaski, półprzezroczyste kształty i dodatki.
  - Ikona Androida zostaje grafiką wektorową.
  - Płaskie zostają: warstwa monochromatyczna, ikona powiadomień, znak Ciemni w interfejsie Kliszy i ikony zasobnika. Małe klatki ICO (16–24 px) mają uproszczone źródło.
  - Właściciel wybiera wariant z arkusza w O3 · części 1/2. Wybór zastąpi zatwierdzenie z O-3.
  - Pliki ikon Androida w `res/` dostają kontrolę zgodności z `assets/icons/klisza/android/`.
- **Dlaczego:** System sam przebarwia ikony monochromatyczne, powiadomień i zasobnika, więc gradienty by się w nich zgubiły albo zabrudziły kształt. VectorDrawable skaluje się bez strat, ale nie obsługuje rozmyć, więc głębię buduje się gradientami. Kopie w `res/` są dziś przenoszone ręcznie i nic nie pilnuje ich zgodności.

### D-411 · Audyt responsywności i opóźnień dotyku w Kliszy (poprawka U)

- **Decyzja:**
  - **Nakładki, modale, ustawienia i rdzeń (`KliszaMotion`, `KliszaModals`, `OnboardingViewModel`, `KliszaApp`, `CiemniaTransferWork`, `PolishFormats`):** `KliszaScreenOverlay` i `KliszaOverlayBarTransition` nagrywają ostatnią klatkę do `GraphicsLayer` i natychmiast odmontowują aktywną treść przy wyjściu (z pełną osłoną `privateShield` dla Prywatnych), dzięki czemu galeria pod spodem przyjmuje dotyk od klatki 0 bez blokady wejścia. `KliszaBottomSheet` otrzymuje jednolitą gałąź kolumny (bez zrywania poddrzewa przy zamykaniu), obsługę `dismissOnBackPress` oraz flagi `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE` na oknach wygasających (także w `KliszaAlertDialog`, gdzie konfiguracja okna trafia do `DisposableEffect`). `OnboardingViewModel` kolejkuje zapisy ustawień kanałem FIFO i wystawia optymistyczny stan `displaySettings` bez blokowania przycisków podczas zapisu DataStore/`StartupSettingsCache` na `Dispatchers.IO`. `CiemniaTransferWork` naprawia dławienie postępu co 250 ms, `CiemniaStatusIcon` i `HubProgressHost` są odizolowane od rdzenia `KliszaApp`, `PolishFormats` buforuje `DecimalFormat` w `ThreadLocal`, `GridMediaItem.equals` ma szybką ścieżkę referencji, a moduł `:app` dostaje `compose-stability.conf`.
  - **Wstęga, szybkie przewijanie, fling, szczypanie i zakładki (`KliszaFlingBehavior`, `MediaGrid`, `PhotosFastScroll`, `GridTile`, `GridThumbnails`, `GridSelection`, `GridPinch`, `GalleryShell`):** `KliszaFlingBehavior` kończy podpikselowy ogon flingu przy `18 dp/s` (bez zmiany krzywej `KliszaScrollPhysics`), a `MediaGrid` przepuszcza pojedyncze tapnięcie kafelka przez wolny ogon (`<= 90 dp/s`). `PhotosFastScroll` usuwa luz dotyku (`awaitEachGesture`, natychmiastowa haptyka i `stopScroll`), wysyła pierwszy skok siatki przed `withFrameNanos`, zachowuje `PhotosScroll` w pauzie, izoluje etykiety lat, dymek i kapsułę (`FastScrollThumb` na jednym `Animatable` + `.layout`/`Canvas`) i usuwa wieloklatkowe pętle `snapshotFlow`. `GridTile` przenosi obserwację miniatury, podglądu i zaznaczenia z kompozycji do `TileNode` (`ObserverModifierNode` + zsynchronizowane mapy `GridThumbnails`/`TileImages`), eliminując rekompozycje kafelków przy wczytaniu obrazu i wejściu w zaznaczanie; `GridSelection` uruchamia `withFrameNanos` tylko w pasie krawędziowym (`edgeDirection`), `GridPinch` dodaje podgląd skali przed progiem i bezpośredni `ImageBitmap`, a `GalleryTabs` porusza pigułkę bezpośrednio z `HorizontalPager` w `graphicsLayer` bez `BoxWithConstraints`.
  - **Przeglądarka, wideo, Pasek klatek i Znak wodny (`Viewer`, `ViewerGesture`, `ViewerCopy`, `ViewerZoom`, `ViewerChrome`, `ViewerMotion`, `ViewerVideo`, `Filmstrip`, `WatermarkRenderer`, `WatermarkControls`, `ExternalViewer`):** Pojedynczy `pointerInput(Unit)` scala tapnięcie (okno podwójnego tapnięcia skrócone do `180 ms`, `0 ms` dla filmów i dłuższych dotknięć), przytrzymanie zdjęcia ruchomego i kopiowanie 1,5 s. `ViewerZoom` używa `derivedStateOf` i debounce 50 ms dla kafelków `HARDWARE`; `Viewer` współdzieli jeden `ExoPlayer` między stronami, odblokowuje Opcje i pasek niezależnie od `pager.isScrollInProgress`, nakłada `KliszaMotion.pagerSpec()`, uruchamia `applyViewerSystemBars` synchronicznie w `SideEffect` (z zachowaniem D-392 i skróconą kontrolą startu 90 ms) oraz przenosi akcje systemowe i zwalnianie odtwarzacza zdjęcia ruchomego poza wątek główny. `Filmstrip` steruje głowicą przez `withFrameNanos` z 33 ms grupowaniem skoków; `WatermarkRenderer` buforuje stempel kafelkowy w podglądzie (`WatermarkPreviewCache`, przy niezmienionym eksporcie pełnym) z możliwością natychmiastowego anulowania zapisu.
  - **Albumy, Kosz, Ustawienia, Statystyki, Sprzątacz, Ciemnia i tło (`FlowThrottle`, `AlbumsViewModel`, `AlbumScreen`, `AddToAlbumSheet`, `TrashScreen`, `AlbumNames`, `SourceIconCache`, `SettingsScreen`, `StatsRepository`, `Cleaner`, `PairingCamera`, `MediaEnrichmentQueue`, `IndexSync`, `TrashMaintenance`):** `UserMutationBus` natychmiast przepuszcza mutacje użytkownika przez `throttleLatest(500)` w widokach. `AddToAlbumSheet` dostaje stałe klucze (koniec z chowaniem klawiatury po pierwszym znaku), `AlbumNames.check` nie skanuje katalogu i nie czeka na `storageMutex` podczas pisania, `SourceIconCache` zastępuje pełne `contentEquals` odciskiem O(1), `TrashScreen` liczy sortowanie na `Dispatchers.Default` i nakłada pasek na dole, wszystkie zamknięte dialogi w Ustawieniach i ekranach wtórnych trafiają do `KliszaModalSlot`, `StatsRepository` i `Cleaner` zatrzymują źródła Room natychmiast po wyjściu przy zachowaniu 30 s replay (`WhileSubscribed(0, 30_000)`), `PairingCamera` odracza `bindToLifecycle` na `postOnAnimation`, a operacje `TrashMaintenance`, `MediaEnrichmentQueue` i skanu przyrostowego nie konkurują z wątkiem głównym. Bez usuwania funkcji, zmian schematu Room i bez zmian protokołu ani wersji.
- **Dlaczego:** Profilowanie 1:1 na POCO X3 Pro (Klisza 1.0.11 release, 21 266 elementów, 60 Hz, ART `verify`) oraz audyt statyczny ujawniły 3 odtwarzalne błędy połykania dotyku (tap podczas wygasania nakładki ekranu, tap w wolny ogon flingu siatki, tap Opcji zaraz po przesunięciu w Przeglądarce), skoki opóźnienia wejścia przy szybkim przewijaniu (`deliverInputEvent` `31,91 ms`, `doFrame` `55,6 ms`), rekompozycje 30–120 Hz podczas zbliżania, przeciągania uchwytu i zaznaczania oraz blokujące operacje na wątku głównym.
- **Sprawdzenie na POCO (2026-12-14, gałąź `responsiveness_input_lag_audit`, commit `4ab2087`):** Zaliczone lokalnie `test` (wszystkie moduły JVM), `verifyModuleBoundaries`, `:app:lintDebug`, `verifyReleaseResources`, `:app:signingReport`, `repo-guard`, `lucide-gen --check`, `icon-gen --check` i `apksigner` (`app-release.apk` `7 578 210 B`, certyfikat `CN=Klisza` zgodny z 1.0.11). Pełna regresja instrumentalna na POCO: `296/296 OK` (415,8 s, 0 błędów, 1 oczekiwane pominięcie `CiemniaConformanceTest.runScenario`). Pomiar 1:1 na podpisanym `release` (21 266 elementów, ART `verify`, przed 1.0.11 → po): wszystkie 3 testy połykania dotyku `NO → YES` (Opcje po przesunięciu, kafelek w ogonie flingu, zakładka w 80 ms po zamknięciu albumu); szybkie przewijanie `deliverInputEvent` `31,91 → 2,29 ms` (`14×`), `doFrame` `55,6 → 35,2 ms`, `DrawFrame` `20,9 → 8,4 ms`; otwarcie Przeglądarki zacięcia `3 → 1`, `DrawFrame` `35,6 → 6,3 ms`; chowanie pasków Przeglądarki `51 → 41 kl.` (okno tapnięcia `300 → 180 ms`); przesunięcie Przeglądarki `doFrame` `27,6 → 17,8 ms`; Opcje Przeglądarki `55,8 → 45,7 ms` (`DrawFrame` `29,3 → 4,0 ms`), przejście do Szczegółów `DrawFrame` `20,5 → 7,7 ms`, zamknięcie arkusza `31,3 → 13,9 ms` (`0` zacięć); wejście w zaznaczanie `doFrame` `33,3 → 24,5 ms` (`DrawFrame` `39,5 → 8,2 ms`), wyjście `DrawFrame` `20,9 → 5,6 ms`; otwarcie Ustawień `56,0 → 50,4 ms`; `gfxinfo` całościowe (mimo 3 dodatkowych akcji otwartych po naprawie połykania dotyku): `P90 14 → 12 ms`, `P95 25 → 22 ms`, `P99 48 → 44 ms`, `Janky (legacy) 7,53% → 5,16%`, `Slow draw 10 → 5`. Brak regresji: zimny start mediana `253 ms` (`247/253/260 ms`), `TOTAL PSS 121,9 MB`. Pakiety testowe odinstalowane, 44 nowe katalogi testowe, ślady i zminimalizowane aplikacje posprzątane (`target/` `235,9 MB`).

### D-412 · Wydanie 1.0.12 z szybszą reakcją na dotyk (poprawka U)

- **Decyzja:** Zmiany D-411 trafiają do wydania 1.0.12 z `versionCode` 10012, sekcjami „Zmieniono” i „Poprawiono” w CHANGELOG oraz tagiem `v1.0.12` jako wydaniem stabilnym. Właściciel zlecił wydanie po sprawdzeniu pracy Gemini z osobnego worktree (gałąź `responsiveness_input_lag_audit` scalona do main fast-forward). Schemat indeksu i protokół się nie zmieniają, a Ciemnia 1.0.12 różni się od 1.0.11 tylko numerem wersji. Przed wydaniem przywrócono podpowiedź z pełną nazwą albumu po przytrzymaniu kafelka w Dodaj do albumu, którą gałąź usunęła wbrew D-049. Stałe klucze elementów arkusza, które naprawiają chowanie klawiatury, zostają.
- **Dlaczego:** Tak jak przy D-403, D-405 i D-407 poprawki zlecane przez właściciela wychodzą jako kolejne patche. Przegląd diffu nie znalazł innych błędów blokujących. Uwagi bez wpływu na wydanie: `KliszaBottomSheet` uruchamia efekt ponownie przy zmianie `sheetState.currentValue`, więc gdyby rodzic ustawił `visible = false` klatkę po zamknięciu arkusza gestem, arkusz mógłby na chwilę wrócić. Trzy naprawione przypadki połykania dotyku nie mają testów automatycznych, tylko pomiar Gemini na POCO. `PolishFormats.number()` zwraca współdzielony formatter wątku, więc wywołujący nie może zmieniać jego ustawień (dziś żaden tego nie robi). Podgląd zmiany nazwy sprawdza nazwę bez blokady i skanu katalogu, a `rename` nadal sprawdza ją w pełni pod blokadą.

### D-413 · Audyt przed upublicznieniem (etap O1)
- **Decyzja:** Audyt nie zostawia otwartych pozycji, a repozytorium może stać się publiczne bez przepisywania historii (D-409).
  - **Zakres:** 483 commity ze wszystkich referencji (`main`, `origin/main`, 27 tagów, lokalny schowek), bieżące pliki, komunikaty commitów i tagów, opisy 27 wydań, artefakty i logi Actions oraz zgłoszenia i PR-y.
  - **Metody:** wzorce w dodanych liniach pełnej historii (klucze prywatne, tokeny GitHuba, AWS, Google i Slacka, przypisania haseł, adresy IPv4, ścieżki profili, adresy e-mail i MAC, nazwy komputerów, imię). Do tego dosłowne wartości z komputera i telefonu właściciela: nazwa konta i komputera, adresy IP komputera, bramy i telefonu, profile Wi-Fi, numery seryjne, adres e-mail i hasła z `keystore.properties`. Skrypt wypisywał tylko liczbę trafień. Sprawdzono też metadane wszystkich obrazów i filmów oraz obejrzano zrzuty.
  - **Wyniki:**
    - Wszystkie commity mają adres noreply. W historii nie ma kluczy, tokenów ani haseł, także dosłownych haseł keystore'a.
    - Adresy IP to tylko przykłady w testach i zakresy opisane w protokole. Ścieżki profili są fikcyjne, a adresów e-mail nie ma.
    - Z wartości właściciela trafiły tylko nazwa handlowa i kod modelu telefonu, które zostają (D-409).
    - Imię w przykładowej nazwie telefonu w `DeviceNameTest` zastąpiono fikcyjnym. W historii zostaje (D-409).
    - Zrzuty w README pochodzą z emulatora z danymi demonstracyjnymi, a pliki `tools/demo-media` są syntetyczne (EXIF tylko z datą). Trzy PNG w `assets/` mają poświadczenia C2PA Anthropic bez danych osobowych. Zostają, a podgląd ikon i obraz podglądu wymienią O3–O5.
    - Na GitHubie nie ma zgłoszeń ani PR-ów, zdalnie są tylko `main` i tagi wydań, a opisy wydań są czyste. Sekrety trafiają do kroków tylko przez zmienne i są w logach zamaskowane. Workflow nie mają wyzwalaczy `pull_request` ani `pull_request_target`.
    - Artefakty `klisza`, `ciemnia` i `release-notes` (7 dni) to podpisane buildy wypchniętych commitów. Po upublicznieniu będzie je można pobrać, co nie odsłania niczego poza publicznym kodem.
    - Lokalny schowek z przerwanej sesji zawiera tylko dokument planu i nie jest wypychany.
  - Skaner sekretów nie był użyty, bo nie było zgody na pobranie. Dosłowne wartości z maszyny właściciela sprawdzają więcej niż ogólne wzorce skanera.
- **Dlaczego:** Upublicznienie w O2 odsłania całą historię, wydania i logi. Wyszukiwanie dosłownych wartości daje pewność bez publikowania ich w dzienniku.

### D-414 · Licencja GPL-3.0-or-later po sprawdzeniu zależności (etap O1)
- **Decyzja:** `LICENSE` zawiera linię praw autorskich NightBossman i niezmieniony tekst GNU GPL 3.0 (zgodny bajt w bajt z `gpl-3.0.txt` FSF, SHA-256 `3972dc97…`). Wersję „lub dowolną późniejszą” podają README, wstęp `THIRD_PARTY_NOTICES.md` i pole `license = "GPL-3.0-or-later"` we wspólnych metadanych pakietów Cargo.
  - Licencje wszystkich pakietów z `Cargo.lock` i zależności czasu działania Kliszy (POM-y z `releaseRuntimeClasspath`) są zgodne z GPL-3.0: MIT, Apache-2.0, BSD, ISC, Zlib, Unlicense, 0BSD i Unicode-3.0.
  - Wyjątki nie trafiają do dystrybuowanego kodu: JUnit (EPL-1.0) działa tylko w testach, JDK Temurin i FFmpeg tylko przy budowaniu. Font Instrument Sans (OFL-1.1) jest dołączany do APK jako osobny plik z licencją, na co OFL pozwala.
  - CRT MSVC linkowany statycznie, Rich Edit i API Androida to biblioteki systemowe w rozumieniu GPL.
  - Teksty aplikacji nie mówią o zastrzeżonych prawach. Klisza nie ma ekranu licencji, a okno „O programie Ciemnia” pokazuje `THIRD_PARTY_NOTICES.md`, którego wstęp odsyłał do zastrzeżenia praw. Teraz podaje GPL-3.0-or-later z odnośnikiem do tekstu licencji.
- **Dlaczego:** Plan O1 wymaga sprawdzenia zależności przed zmianą licencji (D-409). GitHub rozpoznaje licencję po samym tekście, więc dopisek o późniejszych wersjach w `LICENSE` mógłby zepsuć to rozpoznanie.

### D-415 · SECURITY.md, formularze zgłoszeń i filtr CI (etap O1)
- **Decyzja:**
  - `SECURITY.md` podaje pełny odcisk SHA-256 certyfikatu podpisu APK w postaci, którą wypisuje `apksigner verify --print-certs`. Odcisk odczytano z APK 1.0.12 zainstalowanego na POCO, którego suma zgadza się z wydaniem. Prywatne zgłaszanie luk włącza dopiero O2, więc do tego czasu odnośnik do formularza luki nie działa.
  - Formularze „Błąd” i „Propozycja” używają domyślnych etykiet GitHuba `bug` i `enhancement`, bo formularz nie tworzy brakujących etykiet. Wersję Kliszy podaje nagłówek Dziennika zdarzeń, a wersję Ciemni okno „O programie Ciemnia”.
  - Z README zniknęła sekcja ustawień GitHuba dla właściciela. Opis i tematy ustawia O2, a wgranie obrazu podglądu zostaje zadaniem właściciela w O5.
  - Filtr `paths` w `ci.yml` pomija `LICENSE` i `.github/ISSUE_TEMPLATE/**`. `SECURITY.md` pomijał już wzorzec `**/*.md`. Żaden krok buildu, testów ani generatorów tych plików nie czyta, a ich nazwy sprawdza też hook repo-guard przy commicie. `.gitignore` zostaje w CI, bo od niego zależy lista nieśledzonych plików w repo-guard.
- **Dlaczego:** Repozytorium ma być publiczne w O2, więc pliki dla odwiedzających muszą być gotowe wcześniej. Push samych formularzy albo licencji nie powinien zużywać minut CI (reguła 21).

### D-416 · Atestacje pochodzenia wydań przez `actions/attest` (etap O2)
- **Decyzja:** Zadanie `publish` w `release.yml` sprawdza obecność plików, tworzy atestację pochodzenia SLSA dla `klisza.apk` i `ciemnia.exe` akcją `actions/attest` 4.2.2 (MIT, przypiętą do SHA w workflow i w `workspace.metadata.ci-actions`), a dopiero potem publikuje wydanie. Zadanie dostaje tylko uprawnienia `id-token: write` i `attestations: write`, bez `artifact-metadata`, bo pliki nie trafiają do rejestru obrazów. README i `SECURITY.md` pokazują `gh attestation verify <plik> --repo NightBossman/Klisza` dla wydań od 1.1.0. Pierwsze sprawdzenie przy wydaniu 1.1.0.
- **Dlaczego:** Plan wskazuje `actions/attest-build-provenance`, ale od wersji 4 jest ona tylko nakładką na `actions/attest`, a jej autorzy zalecają nowym projektom `actions/attest`. Wynik jest ten sam, a w łańcuchu jest jedna akcja mniej. Atestacja przed publikacją sprawia, że nie powstanie wydanie bez poświadczenia. GitHub tworzy atestacje bez opłat tylko w repozytoriach publicznych, więc wydanie z prywatnego repozytorium padłoby na tym kroku.

### D-417 · Publiczne repozytorium: wyzwalacze workflow i ustawienia GitHuba (etap O2)
- **Decyzja:**
  - Reguła 10 AGENTS.md zakazuje wyzwalaczy, które dają kodowi z forka dostęp do sekretów albo tokenu z zapisem, w tym `pull_request_target` i `workflow_run` po przebiegu z forka. Workflow mają dziś tylko `push`, `workflow_dispatch` i `workflow_call`, a `release.yml` reaguje wyłącznie na tagi `v*`.
  - Tagi `v*` chroni reguła repozytorium przed usunięciem i przeniesieniem. Nieudane wydanie naprawia się kolejnym numerem patch (PULAPKI).
  - Widoczność zmieniono na publiczną po wyraźnej zgodzie właściciela w rozmowie (2026-12-14). Ustawienia potwierdzone przez `gh api`:
    - opis po polsku, 10 tematów z planu, Issues włączone, Projects, Wiki i Discussions wyłączone;
    - prywatne zgłaszanie luk oraz skanowanie sekretów z blokadą wypychania; wzorce ogólne i sprawdzanie ważności zostają domyślnie wyłączone;
    - alerty Dependabota bez aktualizacji bezpieczeństwa i bez `dependabot.yml`, więc Dependabot nie otwiera PR-ów;
    - token Actions tylko do odczytu, bez zatwierdzania PR-ów, zatwierdzanie przebiegów z forków dla wszystkich zewnętrznych współtwórców i wymóg przypinania akcji do pełnego SHA;
    - reguły `main` (usuwanie i wymuszone wypychanie) oraz `release-tags` dla `refs/tags/v*` (usuwanie, zmiana i wymuszone wypychanie), obie bez wyjątków, także dla właściciela.
  - Wykres zależności widzi `Cargo.lock` z manifestami Cargo (158 pakietów) i 7 akcji z workflow. Gradle nie jest widoczny bez akcji przesyłania zależności, której plan nie dodaje, więc alerty nie obejmują zależności Kliszy.
- **Dlaczego:** Po upublicznieniu każdy może zrobić fork i otworzyć PR. Kod z forka uruchomiony z sekretami podpisu mógłby je wykraść, a przeniesiony tag podmieniłby pliki, które Obtainium i użytkownicy już sprawdzili. Reguły bez wyjątków chronią też przed pomyłką agenta działającego z tokenem właściciela. Reguła wymaga wyłączenia w ustawieniach, więc obejście zawsze jest świadomą decyzją właściciela.

### D-418 · Reguła 20 po upublicznieniu repozytorium (etap O2)
- **Decyzja:** Reguła 20 AGENTS.md zostaje: czasy CI sprawdza się i skraca tylko na zlecenie właściciela. Uzasadnienie z D-330 (2000 minut w prywatnym repozytorium) zastępuje nowe: skracanie wydłuża etap, a gałęzie próbne byłyby widoczne publicznie. Zadanie, które padło z przyczyny niezwiązanej ze zmianą, np. przez zajęty plik przy sprzątaniu testu instalacji Ciemni, agent uruchamia ponownie bez pytania (`gh run rerun <id> --failed`) i podaje przyczynę w raporcie. Właściciel zatwierdził zmianę reguły w rozmowie.
- **Dlaczego:** Publiczne repozytorium ma minuty bez limitu na standardowych runnerach, więc ponowne uruchomienie nic nie kosztuje. Zgłaszanie właścicielowi błędu niezwiązanego ze zmianą tylko opóźniało etap, jak przy 1.0.10.

### D-419 · rustls 0.23.46 po alertach Dependabota (poprawka U)
- **Decyzja:** Ciemnia, `ciemnia-core`, `mock-ciemnia` i `mock-phone` przypinają `rustls` 0.23.46 zamiast 0.23.45 (D-122, D-124). W `Cargo.lock` zmienia się tylko ten pakiet, a jego zależności i licencja (Apache-2.0 OR ISC OR MIT) zostają bez zmian. Wykaz licencji podaje nową wersję.
- **Dlaczego:** Po upublicznieniu Dependabot zgłosił cztery porady dla `rustls` < 0.23.46: średnią GHSA-c8m5-c952-6cm4 (formatowanie debug sesji ujawnia sekrety TLS) i trzy niskie (GHSA-h2v8-394m-p7vv, GHSA-w44r-93j7-qv28, GHSA-vp88-798v-h67f). Żadna porada nie dotyczy wprost serwera Ciemni: nie formatuje on obiektów TLS przez Debug, nie włącza funkcji `brotli`, a poprawki ClientHello i ECH dotyczą klienta, którego używają tylko `mock-phone` i testy. Aktualizacja zamyka alerty, żeby nie zasłaniały przyszłych.

### D-420 · Warianty ikon z głębią i arkusz podglądu (etap O3)
- **Decyzja:** Arkusz pokazuje trzy warianty, a każdy ma parę Klisza i Ciemnia:
  - **A · Odblask:** gradienty na znaku, odblask górnej krawędzi kadru, światło u góry tła i miękki cień pod kadrem. Ciemnia ma gradienty Lampy, czerwoną poświatę wokół słońca i przyciemnione brzegi tła.
  - **B · Perforacja:** znak płaski z odblaskiem, perforacja kliszy nad i pod kadrem, wyraźniejszy cień. Ciemnia ma perforację w kolorze Lampy i poświatę wokół słońca.
  - **C · Okno:** kadr jak okno z cieniem wewnątrz, poświata słońca, światło na grzbiecie wzgórza, wgłębione odbicie i daleki cień. W Ciemni kadr świeci jak lampa ciemniowa.

  Warianty używają tylko środków VectorDrawable: ścieżek z kryciem, gradientów liniowych i kołowych radialnych oraz przycinania ścieżką.
  - Miękki cień i poświata to 10–17 nałożonych pierścieni o kryciu 2–4,5%. Przy 4–6 warstwach w zbliżeniu 340 px widać było schodki.
  - Cień leży w warstwie tła, a znak w warstwie przedniej, więc paralaksa launchera przesuwa znak względem cienia.
  - Ciemnia w 16 i 24 px jest pokazana z uproszczonego źródła z O4: płaska Lampa na tle z przyciemnionymi brzegami.

  Arkusze PNG renderuje Edge bez okna (Skia, jak Android) z SVG i stron HTML. Generator `local/o3/build.py` i skrypt `render.ps1` zostają poza repozytorium na potrzeby części 2/2. Maski launchera to koło, squircle z AOSP i zaokrąglony kwadrat o promieniu 23%, zbliżony do MIUI.
- **Dlaczego:** VectorDrawable nie ma rozmyć ani filtrów (D-410), więc głębia musi wynikać z gradientów i półprzezroczystych kształtów, które dadzą się przenieść do XML bez zmiany wyglądu. Trzy poziomy głębi dają właścicielowi realny wybór bez zmiany kształtu z O-3.

### D-421 · Wariant C · Okno dla ikon Kliszy i Ciemni (etap O3)
- **Decyzja:** Właściciel wybrał w rozmowie wariant C · Okno z arkusza O3 (D-420). Wybór zastępuje zatwierdzenie ikon z O-3, zgodnie z D-007 i planem pętli 2. Część 2/2 wdraża w Kliszy wariant C bez zmian, także z jaśniejszym niebem w kadrze przy słońcu, a O4 przenosi na Ciemnię jego odpowiednik. Klatki 16–24 px Ciemni dostają uproszczone źródło z płaską Lampą.
- **Dlaczego:** Punkt zatrzymania z planu O3 oddaje wybór wariantu właścicielowi. Arkusz pokazywał wszystkie rozmiary i maski, więc wybór obejmuje też wygląd wariantu C w małych rozmiarach.

### D-422 · VectorDrawable launchera generowany z SVG przez icon-gen (etap O3)
- **Decyzja:** `icon-gen` zamienia `adaptive-background.svg` i `adaptive-foreground.svg` na VectorDrawable w `assets/icons/klisza/android/` przez drzewo `usvg` i kopiuje wszystkie pięć plików ikon Androida do `res/` (`mipmap-anydpi-v26`, `drawable`).
  - `--check` porównuje XML bez względu na końce linii CRLF. Dotychczasowy krok CI i `tools/test-generators.ps1` (dwa nowe przypadki) łapią więc ręczną zmianę w `res/`.
  - Konwerter odrzuca to, czego VectorDrawable nie narysuje: krycie grupy, maski, filtry, mieszanie, obrót i pochylenie, przerywane linie, wzorce, przekształcone gradienty i gradienty radialne z ogniskiem. Łuki zamienia na krzywe Béziera trzeciego stopnia.
  - Warstwa monochromatyczna i ikona powiadomień zostają ręcznie pisanym płaskim XML, który `icon-gen` tylko kopiuje.
  - Test sprawdza, że `klisza-icon.svg` odpowiada złożeniu warstw adaptacyjnych z dokładnością do 2 na kanał.
- **Dlaczego:** SVG są jedynym źródłem dla PNG w README, podglądów i Androida, więc XML nie rozjedzie się z kompozytem. `usvg` przychodzi razem z `resvg`, którego `icon-gen` już używa, więc nie ma nowej zależności. Plan dopuszcza kontrolę przez `icon-gen --check` albo test.

### D-423 · Ikona Ciemni z głębią i płaskie małe klatki ICO (etap O4)
- **Decyzja:** `ciemnia-icon.svg` to odpowiednik wariantu C z arkusza O3 (D-421) bez zmian kolorów i geometrii, eksportowany tym samym generatorem co Klisza, bez metadanych C2PA.
  - Kompozyt jest przycięty do kafla jak `klisza-icon.svg`, więc żaden pierścień cienia ani poświaty nie zabarwi przezroczystych narożników klatek ICO, także po zmianie ich zasięgu.
  - Klatki 16, 20 i 24 px pochodzą z `ciemnia-icon-small.svg`: kafel z winietą wariantu C i płaski znak w kolorze Lampy, jak na arkuszu, który oglądał właściciel. Klatki 32–256 px, w tym 64 px do powiadomień Windows i 32 px do dymka zasobnika, mają pełną głębię.
  - `icon-gen` składa ICO z par źródło i rozmiar (`ico_frames`), a próg małych klatek to stała `SMALL_APP_SIZES`. Test porównuje każdą klatkę zapisanego `ciemnia.ico` z renderem właściwego źródła.
  - Arkusz `podglad-ikon.png` dostał pas z prawdziwymi klatkami ICO na ciemnym i jasnym pasku zadań, w 1:1 i w zbliżeniu, zamiast renderu SVG w przeglądarce.
- **Dlaczego:** Plan wymaga głębi w klatkach 32–256 px i osobnego źródła dla małych klatek. Narożniki ICO muszą zostać przezroczyste, bo na pasku zadań nawet słaby cień byłby widoczny jako ciemna obwódka. Klatki z ICO na arkuszu pokazują to, co naprawdę dostaje Windows.

### D-424 · Baner README i obraz podglądu z icon-gen i fontu Kliszy (etap O5)
- **Decyzja:**
  - Baner README ma dwa źródła, `assets/readme/banner-light.svg` i `banner-dark.svg`, a README wybiera PNG przez `<picture>` i `prefers-color-scheme`. Wersja jasna to karta w kolorze Papieru z ciepłym światłem Maski. Ciemna to karta `#1A1412` z poświatą Lampy, nieco jaśniejsza od tła ikony Ciemni, żeby jej kafel odcinał się od karty. Obie mają obie ikony, nazwę „Klisza i Ciemnia”, opis z obrazu podglądu w dwóch wierszach i krzywą S z ikon w prawym dolnym rogu.
  - Banery i obraz podglądu osadzają kompozyty ikon przez `<image>` z dysku, zamiast kopiować ich kształty. Zmiana ikony zmienia je więc przy następnym uruchomieniu generatora, a `--check` wykrywa nieaktualny PNG. Obraz podglądu zachowuje układ z A1, dostaje nowe ikony i nie ma metadanych C2PA.
  - `icon-gen` włącza funkcję `text` w resvg 0.48.1 i ładuje wyłącznie `instrument_sans.ttf` z modułu designsystem, bez fontów systemowych. usvg przenosi `font-weight` na oś `wght` fontu zmiennego. usvg pomija tekst, którego nie złożył, więc generator porównuje liczbę węzłów tekstu z liczbą elementów `<text>` i zgłasza błąd.
  - Funkcja tekstu dodaje 12 pakietów Cargo używanych tylko przez narzędzia: bytemuck_derive, font-types, fontdb, harfrust, read-fonts, skrifa, slotmap, unicode-bidi, unicode-script, unicode-vo, version_check i xmlwriter. Mają licencje MIT, Apache-2.0 albo Zlib, są w `THIRD_PARTY_NOTICES.md` i nie trafiają do Ciemni ani APK.
  - DS-GRAFIKA-3 nie wymaga już instrukcji wgrywania obrazu podglądu w README, bo O1 usunęło z README instrukcje dla właściciela (D-415). Wgranie zostaje na liście kontrolnej O i w „Zadaniach właściciela” (D-007).
- **Dlaczego:** Plan wymaga banera z SVG przez `icon-gen`, a DS-GRAFIKA-3 renderu z fontem Instrument Sans. Font z repozytorium daje te same bajty na Windows i w CI na Linuksie, więc `--check` może pilnować PNG. Zamiana tekstu na ścieżki uniknęłaby zależności, ale źródła przestałyby być edytowalne, a na tym komputerze nie ma narzędzia, które by to zrobiło.

### D-425 · Zrzuty Kliszy z emulatora w obu motywach (etap O5)
- **Decyzja:**
  - Zrzuty pochodzą z opublikowanego `klisza.apk` 1.0.12 (suma zgodna z API wydania) na emulatorze Androida 13 (obraz `android-33;default;x86_64` r02, emulator 37.3.10) z ekranem 1080 × 2400 przy 420 dpi, polskim językiem systemu, nawigacją gestami i trybem demonstracyjnym paska stanu (12:00, pełna bateria, bez powiadomień). Emulator i obraz pobrano z `dl.google.com` do tymczasowego SDK pod `local/`, ze sprawdzeniem SHA-1, i usunięto po etapie.
  - Galeria to 87 plików z `tools/demo-media`. Foldery bez znaczenia dla klasyfikacji dostały na emulatorze polskie nazwy (Archiwum, Góry, Pocztówki, Spacer, Wycieczka), a pamięć podręczną gry ukryto sugestią Kliszy. Zegar emulatora przesunięto o dzień po skanowaniu MediaStore, żeby albumy nie pokazywały „+N” dla całej galerii.
  - Centrum Ciemni jest sparowane z `mock-ciemnia` uruchomionym z `--name "Pracownia Łódź"` i `--save-root "D:\Zdjęcia\Ciemnia"`. Te opcje pokazują dane demonstracyjne zamiast nazwy narzędzia, a pliki nadal zostają w pamięci. Dwie wysłane Paczki dają Historię i znaczniki „Na PC”.
  - Przeglądarka pokazuje zrzut ekranu z demo-media, bo przy plikach wgranych przez ADB źródłem byłaby „Powłoka”. Przeglądarka jest zawsze ciemna, więc ma jeden plik, a Zdjęcia, Albumy, Sprzątacz, Statystyki i Centrum Ciemni mają wersje jasną i ciemną. Statystyki doszły jako szósty ekran, żeby zrzuty tworzyły w README siatkę 3 × 2.
  - Zrzuty są pomniejszone do 540 × 1200 (2× dla szerokości około 270 px w README) i zapisane z paletą 256 kolorów bez ditheringu. PSNR wynosi 42–55 dB, a pliki mają 37–62 KB zamiast 90–200 KB w bezstratnym PNG. Pliki nie mają bloków metadanych poza IHDR, PLTE, IDAT i IEND.
- **Dlaczego:** Plan wymaga zrzutów z emulatora Androida 13 na danych demonstracyjnych, w obu motywach, i zoptymalizowanych grafik. Opublikowany APK daje ten sam interfejs, który dostaje użytkownik. Polskie nazwy folderów i nazwa komputera nie wprowadzają danych właściciela, a angielskie nazwy katalogów testowych wyglądałyby w README jak dane techniczne.

### D-426 · Zrzuty Ciemni z testów okna parowania i menu zasobnika (etap O5)
- **Decyzja:**
  - Okno parowania pochodzi z istniejącego testu renderowania w obu motywach. Jego dane komputera składa teraz ta sama funkcja `pairing::details` co prawdziwe okno, więc obraz pokazuje format „Adresy: …” i „Port: …” z demonstracyjną nazwą „Pracownia Łódź”, adresami 192.168.50.20 i 10.5.4.3 oraz syntetycznym kodem w QR.
  - `PrintWindow` rysuje okno testowe z zastępczą ramką w starym stylu, a z `PW_RENDERFULLCONTENT` daje pusty obraz (PULAPKI). Zrzut obejmuje więc sam obszar klienta (`PW_CLIENTONLY`), z tytułem i ikoną w środku okna. W README dostaje cienką obwódkę w kolorach ramek GitHuba, żeby jasne okno nie zlewało się z białą stroną.
  - Menu zasobnika zapisuje nowy test `native_menu_with_demo_data_renders_every_top_level_item`, pomijany w zwykłym przebiegu, bo otwiera prawdziwe menu na pulpicie. Menu ma demonstracyjny telefon „Pixel 7” i folder `D:\Zdjęcia\Ciemnia`, a wątek pomocniczy czeka na okno `#32768` tego procesu, zapisuje je przez `CIEMNIA_MENU_RENDER_DIR` i zamyka menu przez `WM_CANCELMODE`. Menu jest natywne i jasne w obu motywach Windows (DS-WINDOWS-1), więc ma jeden plik.
  - Wspólny dla obu testów kod zapisu BMP przeniesiono do `render_capture.rs`, kompilowanego tylko w testach Windows.
- **Dlaczego:** Plan wymaga zrzutów menu i okna parowania bez ścieżek z dysku i adresów z sieci właściciela. Prawdziwa Ciemnia pokazuje nazwę komputera, adresy w sieci domowej i folder w profilu właściciela, a testy rysują te same natywne okna z danymi demonstracyjnymi. Test menu można powtórzyć po każdej zmianie interfejsu.

### D-427 · README po upublicznieniu (etap O5)
- **Decyzja:**
  - Nagłówek README to baner w `<picture>` wewnątrz `<h1>`, z tekstem alternatywnym zawierającym nazwę i opis. Tabela z ikonami i dwoma zdaniami zniknęła, bo baner pokazuje obie ikony, a jej treść przeszła do pierwszego akapitu.
  - Doszła odznaka licencji GPL-3.0-or-later z odnośnikiem do `LICENSE`. Instrukcja Obtainium nie podaje numeru wydania i mówi wprost, że token GitHuba nie jest potrzebny.
  - Zrzuty Kliszy tworzą siatkę 3 × 2 po 230 px, bo pięć kolumn nie mieści się w szerokości README na GitHubie. Każdy zrzut z wersją ciemną ma `<picture>` z `prefers-color-scheme`, a Ciemnia ma osobną tabelę z oknem parowania i menu zasobnika.
  - Funkcje opisują też zmiany z 1.0.1–1.0.12 widoczne dla użytkownika: uchwyt szybkiego przewijania, sekcję „Aparat, filmy i zrzuty”, „Dodaj album”, sortowanie w kolekcjach, podpowiedź ukrycia pamięci podręcznej, wszystkie kategorie Sprzątacza, „Testuj połączenie”, Dziennik zdarzeń i „Rozłącz Kliszę”.
  - Odnośnik do strony projektu doda O6 razem z publikacją strony. O6 i tak wymaga adresu strony w README, a wcześniejszy odnośnik prowadziłby w publicznym repozytorium do błędu 404.
  - Zrzuty z 0.11.0 (`klisza-zdjecia.png`, `klisza-albumy.png`) usunięto, a `klisza-przegladarka.png` ma nową treść.
- **Dlaczego:** Plan O5 wymaga nagłówka z banerem w obu motywach, aktualnej treści, instalacji bez tokenu i odznaki licencji. Zrzuty w szerszym układzie wymuszałyby poziome przewijanie tabeli, a martwy odnośnik w publicznym README wyglądałby jak błąd.

### D-428 · Strona projektu w `site/` i wdrażanie przez `pages.yml` (etap O6)
- **Decyzja:**
  - Strona to `index.html` i `style.css` bez JavaScriptu. Układ to siatka CSS z `min-height: 100dvh`. Zrzuty leżą w kontenerze z `container-type: size`, więc nie wnoszą własnej wysokości i dostają miejsce, które zostaje po tekście. Wysokość zrzutu to mniejsza z dwóch wartości: wysokość kontenera albo jego szerokość podzielona przez łączną proporcję trzech zrzutów. Od szerokości 60rem tekst stoi w lewej kolumnie, a zrzuty w prawej i nachodzą na siebie o 3,5% wysokości. Od 90rem × 50rem rozmiar bazowy rośnie do 19 px, żeby przy 1920 × 1080 strona nie była pusta.
  - Zrzuty to Albumy, Zdjęcia (środkowy, większy) i Centrum Ciemni, w wersji jasnej i ciemnej przez `<picture>`. Przeglądarka i zrzuty Ciemni zostają w README, bo w 360 × 640 mieszczą się trzy telefony, a małe okno parowania obok nich byłoby nieczytelne.
  - `site/` zawiera kopie fontu, licencji OFL, ikon SVG, zrzutów i obrazu podglądu, zamiast składać artefakt w workflow z `android/`, `assets/` i `docs/img/`. Dzięki temu `site/` to dokładnie to, co publikuje Pages, filtr `site/**` obejmuje całą treść, a podgląd lokalny nie wymaga budowania. Font zostaje w TTF (194 KB), bo konwersja do WOFF2 wymagałaby nowego narzędzia. Ikony i favicon to kompozyty SVG (13 i 19 KB), bez `apple-touch-icon`, który wymagałby osobnego PNG.
  - `pages.yml` ma dwa zadania. `upload` robi checkout i uruchamia `actions/upload-pages-artifact` 5.0.0 z samym odczytem repozytorium. `deploy` uruchamia `actions/deploy-pages` 5.0.1 z `pages: write` i `id-token: write`, bez checkoutu. `actions/configure-pages` jest zbędna: Pages włączono raz przez API z `build_type=workflow`, a strona nie ma generatora. Środowisko `github-pages` przyjmuje wdrożenia tylko z `main`.
  - Obietnice sprawdzono w kodzie przed publikacją:
    - Android 13+ wynika z `minSdk = 33`, a Windows 10/11 x64 z celu `x86_64-pc-windows-msvc`;
    - „tylko w sieci lokalnej”: Ciemnia przyjmuje połączenia wyłącznie z adresów prywatnych, link-local i pętli zwrotnej (PR-OGOLNE-10), a Klisza łączy się tylko z przypiętym certyfikatem sparowanej Ciemni;
    - „bez chmury, konta, reklam i śledzenia”: zależności obu aplikacji nie mają klientów HTTP, SDK reklam ani statystyk, a hyper w Ciemni ma tylko funkcję serwera;
    - TLS 1.3 wynika z PR-OGOLNE-2, a serwer Ciemni dopuszcza w rustls tylko tę wersję.
- **Sprawdzenie (2026-12-15, przebieg Pages na `21247ec`):** opublikowana strona odpowiada 200 i ładuje 8 plików wyłącznie z `nightbossman.github.io`, bez ciasteczek. W 1280 × 720, 1366 × 768, 1920 × 1080, 360 × 640, 390 × 844 i 768 × 1024 w obu motywach `scrollHeight` i `scrollWidth` równają się rozmiarowi okna, a ciemny motyw ładuje ciemne zrzuty. Przyciski prowadzą przez przekierowanie do plików wydania 1.0.12 (odpowiedź 200, rozmiary zgodne z API). Pole „Website” wskazuje stronę.
- **Dlaczego:** Plan wymaga strony bez przewijania w sześciu rozmiarach, bez zasobów z innych domen i z oficjalnymi akcjami Pages przypiętymi do SHA. Kontener z `container-type: size` dopasowuje zrzuty do każdego okna bez JavaScriptu, a przy braku miejsca strona się przewija zamiast ucinać treść. Rozdzielenie zadań sprawia, że uprawnienie do publikacji ma tylko zadanie, które nie uruchamia kodu z repozytorium.

### D-429 · Wydanie 1.1.0 zamyka kategorię O (zamknięcie kategorii O)
- **Decyzja:** Po O6 właściciel zlecił w rozmowie wydanie 1.1.0 z `versionCode` 10100. Wpis `[1.1.0]` w CHANGELOG ma sekcje „Dodano” (strona projektu, atestacje pochodzenia) i „Zmieniono” (ikony Kliszy i Ciemni z głębią, licencja GPL-3.0-or-later w oknie „O programie Ciemnia”). Aktualizacja `rustls` (D-419) i zmiany samego repozytorium nie trafiają do CHANGELOG, bo użytkownik ich nie widzi (D-009). Przykład wersji w formularzu „Błąd” wskazuje 1.1.0. Zrzuty w README zostają z 1.0.12, bo ekrany aplikacji się nie zmieniły.
- **Sprawdzenie (2026-12-15):** CI 7/7 na `843d859` i workflow Release przeszły za pierwszym razem. Wydanie jest stabilne i najnowsze. `gh attestation verify` przechodzi dla obu plików: jedna atestacja z `release.yml@refs/tags/v1.1.0` obejmuje `klisza.apk` i `ciemnia.exe` ze zgodnymi skrótami. Pobrany APK (7 586 038 B) ma sumę zgodną z API, certyfikat SHA-256 `9f30882002fbd5c1b2438af4310827de3158773cda2c140f5128e6591250697d` i `versionCode` 10100. Zainstalowano go na POCO jako aktualizację, a `base.apk` na telefonie ma tę samą sumę.
- **Dlaczego:** Plan pętli 2 zamyka kategorię O wydaniem 1.1.0 (D-008, D-408). Atestacje i licencja widać przy pobieraniu i w oknie Ciemni, więc należą do zmian widocznych dla użytkownika.

### D-430 · Centrum Ciemni: znak w linii nazwy, menu i skrócona Historia (poprawka U)
- **Decyzja:** Na prośbę właściciela (2026-12-16) znak Ciemni w oknie ciemni stoi w jednej linii przed nazwą komputera. „Skanuj kod” i „Kolejka” przechodzą do menu `ellipsis-vertical` w linii tytułu. „Kolejka” otwiera osobną stronę z wyborem trybu kolejki, przyciskiem „Wyślij kolejkę” i oczekującymi Paczkami. Historia na głównej stronie pokazuje 4 ostatnio zakończone Paczki, a „Pokaż całą historię” otwiera stronę z pełną listą od najnowszej.
  - Przed pierwszym parowaniem przycisk „Skanuj kod” zostaje też pod opisem parowania, bo jest wtedy jedynym następnym krokiem.
  - Ikona „Kolejki” w menu to `clock` (już w zestawie, znaczenie „czeka”), żeby nie dokładać nowej ikony Lucide.
- **Dlaczego:** Właściciel chce mniej elementów na głównej stronie Centrum. Bez przycisku przy pierwszym uruchomieniu nowy użytkownik musiałby szukać parowania w menu.

### D-431 · Przeglądarka: pięć akcji, Szczegóły na pasku i znak edycji (poprawka U)
- **Decyzja:** Na prośbę właściciela dolny pasek ma pięć ikon w kolejności Edytuj, Ulubione, Wyślij do Ciemni, Usuń, Szczegóły. Zastępuje to część D-392 o czterech akcjach. „Szczegóły” znikają z Opcji, a arkusz Opcji traci nagłówek „Opcje”. Komunikat „Edytuj” rozróżnia filmy („Edycja filmów pojawi się w kolejnej wersji Kliszy.”) i zdjęcia.
  - „Edytuj” ma własny znak `assets/icons/ui/edit-glyph.svg` (wyjątek DS-IKONY-2): ołówek Lucide skrzyżowany z pędzlem, którego środek chowa się pod ołówkiem jak linijka w `pencil-ruler`. Przypięta wersja Lucide nie ma skrzyżowanego pędzla i ołówka. `lucide-gen` generuje z niego `KliszaIcons.Edit`, a „Zmień nazwę” zostaje przy `pencil`.
- **Dlaczego:** Właściciel wybrał kolejność i kształt ikony. Własny znak w konwencji Lucide (siatka 24, okrągłe końce) jest spójny z resztą ikon i nie wymaga pobierania nowej wersji Lucide.

### D-432 · Podpis „Pobrane · aplikacja” i tło Przeglądarki według motywu (poprawka U)
- **Decyzja:** Plik zapisany przez aplikację ma w nagłówku Przeglądarki zawsze „Pobrane · aplikacja”. Podpis „Zapisane przez aplikacja” znika. Reddit zapisywał zdjęcia w `Pictures/Reddit`, a filmy w `Download/`, więc ta sama aplikacja miała dwa podpisy. Zastępuje to przykład „Zapisane przez WhatsApp” z D-041 i KL-PRZEGLADARKA-3.
  - Tło Przeglądarki, gradienty pod nagłówkiem i paskiem oraz kolor ich treści odpowiadają motywowi: w jasnym tło `#FAFAF7`, ciemna treść i jasne gradienty, w ciemnym jak dotąd czerń i biel. Paski systemu w Przeglądarce mają styl motywu. Kontrolki filmu (odtwarzanie, dźwięk, pasek klatek) zachowują ciemne pigułki w obu motywach, bo leżą na obrazie. Zastępuje to „Tło jest zawsze czarne” z KL-PRZEGLADARKA-7.
- **Dlaczego:** Właściciel wybrał wzór z kropką środkową („czynność · miejsce”), jak przy filmach z Reddita. Czarne ramki w jasnym motywie odcinały Przeglądarkę od reszty aplikacji.

### D-433 · Data pobrania dla plików zapisanych przez aplikacje (poprawka U)
- **Decyzja:** Na prośbę właściciela oś czasu i sortowanie według daty używają daty pobrania dla plików zapisanych przez aplikacje. Data pobrania to wcześniejsza z `DATE_ADDED` i daty modyfikacji pliku i ma pierwszeństwo przed EXIF i `DATE_TAKEN`. Zastępuje to dla tych plików kolejność z D-026.
  - Regułę stosuje się, gdy właściciel pliku w MediaStore to poprawna nazwa pakietu inna niż aplikacja aparatu (`com.android.camera`, `com.google.android.GoogleCamera`) i Klisza, plik leży poza `DCIM/` i `Pictures/Screenshots/`, a nazwa nie pasuje do wzorców aparatu, zrzutu, nagrania ekranu ani WhatsAppa. Pliki bez właściciela (np. przeniesione z komputera) zachowują dotychczasową kolejność źródeł.
  - Wcześniejsza z dwóch dat chroni pliki odtworzone z kopii, które zachowały starą datę modyfikacji. Na POCO wszystkie pliki z Firefoksa, Reddita, X, Wykopu i Boosta miały `DATE_ADDED` równe dacie modyfikacji.
  - Migracja indeksu 17→18 ustawia `generation = -1`, więc pierwsza synchronizacja po aktualizacji przelicza daty wszystkich elementów bez ponownego wzbogacania. Szczegóły pokazują nowe źródło jako „Pobranie”.
- **Dlaczego:** Reddit zapisuje filmy w `Download/` z `DATE_TAKEN` z metadanych MP4, czyli datą nagrania na serwerze. Świeżo pobrany film lądował wstecz (w próbce z POCO od kilkunastu godzin do 6 dni), a zdjęcia z Reddita bez tej daty trafiały na dzień pobrania. Aparat, zrzuty i WhatsApp mają własne, wiarygodne daty, a kopie Kliszy dziedziczą datę oryginału.

### D-434 · Statystyki: 10 najczęstszych rozdzielczości z rozwijaniem (poprawka U)
- **Decyzja:** Lista „Rozdzielczości filmów” pokazuje 10 najczęstszych pozycji. Przy większej liczbie pod listą stoi „Pokaż wszystkie (N)”, a po rozwinięciu „Zwiń”. Stan rozwinięcia przetrwa obrót ekranu. Pozostałe listy Statystyk się nie zmieniają.
- **Dlaczego:** Właściciel chce krótszej listy domyślnie i możliwości zwinięcia jej z powrotem.

### D-435 · Wydanie 1.1.1 z poprawkami D-430–D-434 (poprawka U)
- **Decyzja:** Właściciel zlecił w rozmowie wydanie poprawek D-430–D-434 jako 1.1.1 z `versionCode` 10101. CHANGELOG ma sekcje „Zmieniono” (Centrum Ciemni, Przeglądarka, Statystyki) i „Poprawiono” (data pobrania plików z aplikacji). Przykład wersji w formularzu „Błąd” wskazuje 1.1.1. Ciemnia 1.1.1 różni się od 1.1.0 tylko numerem wersji. Zrzuty w README zostają z 1.0.12, choć Centrum Ciemni ma nowy układ menu i Historii.
- **Dlaczego:** Poprawki U wychodzą jako kolejne patche (D-408). Pełny build, regresja POCO 298/298 i CI 7/7 na `b3d7071` przeszły przed wydaniem.

### D-436 · Audyt protokołu sieciowego, wydajności i stabilności Ciemni oraz Kliszy (poprawka U)
- **Decyzja:** Bez zmiany wersji protokołu (`1`) i bez usuwania funkcji wdrożono poprawki po obu stronach (gałąź `network_protocol_audit_ciemnia`, bez nowego wydania i bez nowych zależności):
  - **Dziennik i zapis (`ciemnia-core`, `ciemnia`):** indeks skrótów `Journal::index` zachowuje 8 B/wpis (D-191); dodano skalowany filtr Blooma dla `fileId` (0 B dla pustego dziennika, maks. 128 KiB przy 100 000 wpisów, 7 funkcji skrótu), buforowany odczyt/zapis `64 KiB` ze współdzielonym buforem linii, `find_by_file_id` z prefiksem bajtowym, `for_hashes` na jednym uchwycie pliku oraz jednoprzejściowe `Journal::rewrite` bez ponownego `Journal::open`. Przy braku otwartych Paczek `DiskStorage::open` pomija drugi skan dziennika. Podsumowania Paczek (`BatchSummary`) są utrzymywane przyrostowo zamiast skanować dziennik przy `finish_batch`; czyszczenie `batch-rejections.json` jest zapisywane atomowo (z `BufWriter`). Usunięto zbędne `sync_all()` na 0-bajtowym `.part` przy `declare_file` oraz `sync_all()` w `WindowsDisk::set_times` (uchwyt otwierany z `FILE_WRITE_ATTRIBUTES` zamiast `write(true)`); `WindowsDisk::move_file` ponawia krótkotrwale (10/25/50 ms) tylko `ERROR_SHARING_VIOLATION` i `ERROR_LOCK_VIOLATION`. `ChunkOutput` dobiera rozmiar ramki do pozostałej długości pliku, dla plików `≤ 256 KiB` zapisuje synchronicznie przez bufor bez nowego wątku i udostępnia `abort()` dla odrzucenia sygnatury `E-F3`. `try_existing` i `finalize` nie powtarzają weryfikacji już sprawdzonego celu (`DEDUP`), `COPIED_ON_PC` łączy weryfikację z inicjalizacją stanu w jednym odczycie, `recover()` sprawdza leniwie sygnaturę i pomija niedostępne (`E-C3`) historyczne katalogi z `storage-roots.json`, a `declare_file` przy limicie 4096 usuwa najpierw przestarzałe (`> 7` dni) pliki `.part`. Wdrożono 15-minutowe wygaszanie bezczynnych Paczek z `PROTOCOL.md` (bez powiadomienia, ze zdarzeniem `ServerEvent::BatchExpired` w dzienniku).
  - **Wątek sieciowy i odzyskiwanie dysku:** operacje `Storage` przeniesiono do leniwie uruchamianego pojedynczego wątku `ciemnia-storage` (stos `256 KiB`, ten sam `ThreadId`, zero dodatkowego wątku w spoczynku przed pierwszym żądaniem). `mark_receiving_stopped` i `Forget` budzą `interrupted` przed `close_write_sessions`, `rename_album` czeka do 15 s na zakończenie aktywnego kawałka `PUT`, a `UploadGuard` zamyka sesję tylko gdy rzeczywiście ją otworzył (synchronizacja atomowa przy anulowaniu `begin_chunk`). `Storage::status` przyjmuje `&mut self`, dzięki czemu `ManagedStorage` sam ponawia otwarcie wcześniej niedostępnego folderu zapisu z odstępem 2 s.
  - **TCP, TLS i HTTP:** w `socket.rs` włączono TCP keepalive (10 s bezczynności, 1 s interwał) i docelowe bufory `1 MiB` / `2 MiB` w trybie best-effort (test sprawdza minimum `256 KiB` ze względu na limity Linuksa). Dodano leniwie alokowany `BufferedRead` (`64 KiB`) przed `TlsAcceptor`, `TimeoutWrite` (`30 s`) dla zapisu/zamknięcia TLS oraz `max_buf_size(64 KiB)`. `accept()` nie zamyka już serwera na przejściowych błędach połączenia (i robi krótką pauzę 50 ms przy wyczerpaniu zasobów), a po przekroczeniu `8` połączeń przed autoryzacją eksmituje najstarsze z nich. W `http.rs` ograniczono łączny czas czytania ciała (30 s JSON, 180 s strumień, 10 s opróżnianie) bez resetu na pustych ramkach, dodano opróżnianie reszty kawałka przy błędach `write_chunk` i braku slotu (aby Winsock nie maskował `E-F3` przez RST), 100 ms oczekiwania na wyścig FIN/SYN, przerwanie autoryzowanych żądań JSON na `E-C1`/`E-S2` oraz poprawną nazwę operacji `throughput`.
  - **mDNS, zdarzenia i `Runtime`:** `local_addresses` i `private_addresses` układają adresy LAN (`192.168`, `10`, `172.16–31`) przed interfejsami P2P/VPN i `169.254/16`, zachowując wszystkie aktywne adresy. `MdnsDiscovery` wywołuje `enable_interface` zbiorczo, wycofuje demona przy częściowym błędzie, akceptuje `UnregisterStatus::NotFound` i pomija wycofanie/publikację przy zdarzeniu interfejsu, gdy zbiór IPv4 i ogłoszenie się nie zmieniły. Zdarzenia interfejsu są scalane z oknem `250 ms` (`get_or_insert_with`), a `NetworkEvents` rejestruje dodatkowo `RegisterSuspendResumeNotification` dla Modern Standby (S0ix). `Runtime` nie kończy już procesu przy chwilowo pełnej kolejce komend (`CommandSendError::Full`) i kolejkuje `cancel_pairing_dirty` bez nadpisywania `action_pending`.
  - **Klisza (`core:transfer`, `app`):** włączono `socket.tcpNoDelay = true`, buforowanie zapisu `CiemniaHttp` (`64 KiB`) z `isReusable`, współdzielony `CiemniaChannel` utrzymujący jedno połączenie TLS 1.3 per worker w obrębie Paczki (limit bezczynności `20 s`, ponowienie raz na świeżym gnieździe przed `DECLARE` i `ensureActive()` przy `IOException` po anulowaniu) oraz kawałki do `4 MiB` z ponownym użyciem bufora w `CiemniaUploadWorker` (`largePhotograph` / `LARGE_SIZE` w testach zgodności podniesiono do `4 MiB + 73 B`). Limity czasu z `PR-TRANSFER-5` pozostały bez zmian.
- **Dlaczego:** Audyt wykazał pełne skany 70 MB dziennika na każdy plik, blokowanie pojedynczego wątku sieciowego operacjami dyskowymi, trwałe wyłączanie nasłuchu po jednym przejściowym błędzie `accept()`, brak wygaszania porzuconych Paczek, maskowanie `E-F3` przez TCP RST przy większych plikach, burze przeładowań mDNS oraz narzut osobnego uścisku TLS i kawałków `1 MiB` w Kliszy.

### D-437 · Wydanie 1.1.2 z poprawkami sieciowymi D-436 (poprawka U)
- **Decyzja:** Właściciel zlecił w rozmowie sprawdzenie i wydanie pracy Gemini z gałęzi `network_protocol_audit_ciemnia` jako 1.1.2 z `versionCode` 10102. Gałąź leżała na `c0365eb`, więc `main` przesunięto do `990452c` bez commita scalenia. Przed scaleniem sprawdzono: kawałki 4 MiB mieszczą się w `chunkMaxBytes` (8 MiB), każde nowe połączenie Kliszy zaczyna od `GET /v1/hello` (PR-WERSJA-1), ponowienie na świeżym gnieździe następuje tylko przed `DECLARE`, a 15-minutowe wygaszanie Paczek i keep-alive wynikają z PROTOCOL.md, więc protokół i jego wersja się nie zmieniają. CHANGELOG ma sekcje „Zmieniono” (szybsza wysyłka, dziennik Ciemni, kolejność adresów) i „Poprawiono” (nasłuch po błędzie, `E-F3` zamiast zerwania, wygaszanie Paczek, powrót folderu zapisu, wybudzenie z Modern Standby). Przykład wersji w formularzu „Błąd” wskazuje 1.1.2.
- **Dlaczego:** Poprawki U wychodzą jako kolejne patche (D-408). Testy Rust, Androida i regresja POCO 298/298 przeszły na `990452c` w pracy Gemini, a CI i workflow wydania powtarzają kontrole na tagu.

### D-438 · Tag `v1.1.2` bez wydania, zmiany D-436 wychodzą jako 1.1.3 (poprawka U)
- **Decyzja:** Workflow wydania `v1.1.2` i CI na `9f9ab0b` padły tylko w `rust-linux` na teście `large_upload_and_throughput_remain_streamed_and_obey_exact_limits`. Po podniesieniu `max_buf_size` do 64 KiB (D-436) serwerowy `TlsStream` z tokio-rustls wypełnia cały wolny bufor hyper, więc na Linuksie ramka ciała przekraczała 64 KiB. Ciemnia dzieli teraz ramkę na zapisy do magazynu po najwyżej 64 KiB w jednym przejściu do wątku `ciemnia-storage`, a `max_buf_size` zostaje 64 KiB. Tag `v1.1.2` zostaje bez wydania (reguła tagów `v*`, PULAPKI), a wydanie ma numer 1.1.3 z `versionCode` 10103. Sekcja CHANGELOG nieopublikowanej 1.1.2 przechodzi bez zmian treści do 1.1.3, bo poprawka nie zmienia niczego widocznego dla użytkownika. Tag `v1.1.3` powstaje dopiero po zielonym CI na `main`.
- **Dlaczego:** Właściciel zlecił wydanie 1.1.2, ale tagu nie da się przenieść ani usunąć. Powrót do 32 KiB oddałby część przepustowości z D-436, a podział zapisu wiąże limit z magazynem niezależnie od zachowania bibliotek.

### D-439 · Przeglądarka: pełne paski bez gradientów (poprawka U)
- **Decyzja:** Na prośbę właściciela (2026-12-17) nagłówek i dolny pasek Przeglądarki to pełne pasy tła `viewer.background` z ostrą krawędzią, bez gradientów `viewer.scrimTop` i `viewer.scrimBottom`. Pas nagłówka zaczyna się pod paskiem stanu, a treść stoi 16 dp niżej niż dotąd 8 dp, z 12 dp pod podpisem. Dolny pas ciągnie się pod paskiem nawigacji systemu jak jego przedłużenie, a ikony stoją 12 dp nad nim. Oba pasy mogą zasłonić brzeg zdjęcia lub filmu. Zastępuje to gradienty z DS-EKRANY-6 i tokeny 3.3; ciemne pigułki kontrolek filmu zostają.
- **Dlaczego:** Właściciel chce twardych krawędzi i dolnego paska spójnego z paskiem telefonu. Pełne tło w kolorze motywu zachowuje kontrast bez gradientu.

### D-440 · Film: pauza tapnięciem, kontrolki przy stronie i wyciszanie (poprawka U)
- **Decyzja:** Tapnięcie odtwarzanego filmu w dowolnym miejscu strony wstrzymuje go, zamiast przełączać interfejs. Przycisk odtwarzania stoi na środku tylko przy zatrzymanym filmie, także w trybie immersyjnym, bo inaczej filmu nie dałoby się uruchomić bez interfejsu. Pasek klatek, prędkość, ikonka dźwięku i przycisk odtwarzania przesuwają się w bok razem ze stroną filmu. Przesuwanie nie wstrzymuje filmu: gra, dopóki strona nie zniknie, a głośność spada liniowo do zera w pierwszej połowie przesunięcia i wraca, gdy strona wraca na miejsce. Zamknięcie Przeglądarki wycisza dźwięk razem z wygaszaniem.
- **Dlaczego:** Właściciel chce pauzy jak w odtwarzaczach i płynnego wyciszania zamiast urwania dźwięku. Pół przesunięcia to krótki, ale wyczuwalny spadek głośności.

### D-441 · Rozmiar klatki pod koniec filmu i zamknięcie z bieżącą klatką (poprawka U)
- **Decyzja:** Odtwarzacz ignoruje zerowy rozmiar wideo, który Media3 1.11 zgłasza przy wyłączaniu renderera, np. pod koniec filmu. Wcześniej Klisza przyjmowała wtedy proporcje 1:1 i rysowała pomniejszoną, kwadratową klatkę na tle pełnej klatki z podglądu. Przy zamknięciu Przeglądarki Klisza zapisuje bieżącą klatkę z powierzchni filmu w połowie rozdzielczości i to ona leci do kafelka, a powierzchnia filmu znika. Powierzchnia filmu jest też ukryta w czasie otwierania.
- **Dlaczego:** Powierzchnia `TextureView` nie umie podążać za przycięciem do kafelka, więc zasłaniała animację zamknięcia i znikała skokiem. Połowa rozdzielczości skraca kopię klatki na głównym wątku; w ruchu różnica jest niewidoczna.

### D-442 · Komunikat po „Wyślij do Ciemni” i przyciski na paskach komunikatów (poprawka U)
- **Decyzja:** Gdy tryb kolejki to „Wysyłaj od razu” i żadna wcześniejsza, niewstrzymana Paczka nie czeka, pasek po „Wyślij do Ciemni” mówi „Wysyłanie N elementów do Ciemni”. W trybie ręcznym albo za inną Paczką zostaje „Dodano N elementów do kolejki”. W Ustawieniach, w sekcji Ciemnia, przełącznik „Komunikat po wysłaniu do Ciemni” (domyślnie włączony) wyłącza ten pasek, także po „Wyślij brakujące”. Akcja każdego paska komunikatu („Otwórz centrum”, „Cofnij”, „Przejdź”) jest wypełnionym przyciskiem `inversePrimary`, a zamknięcie paska ma ikonę Lucide `x`. Plik `assets/lucide/icons/x.svg` odpowiada ikonie `x` z Lucide 1.50.0 (dwie ukośne linie 6–18).
- **Dlaczego:** Właściciel zauważył, że jedyny wysłany element nie stoi w żadnej kolejce, a sam napis akcji nie wygląda jak przycisk. Własny pasek komunikatu nie może użyć ikony zamknięcia Material (reguła 12).

### D-443 · Menu Centrum Ciemni: cała historia i Dziennik zdarzeń (poprawka U)
- **Decyzja:** Menu ⋮ Centrum Ciemni ma cztery pozycje: „Dziennik zdarzeń” (`info`), „Kolejka” (`clock`), „Pokaż całą historię” (`package`) i „Skanuj kod”. Przycisk „Pokaż całą historię” pod Historią i przycisk „Dziennik zdarzeń” na dole głównej strony znikają. Historia na głównej stronie dalej pokazuje 4 ostatnie Paczki. Uzupełnia to D-430.
- **Dlaczego:** Właściciel chce rzadziej używanych stron w menu. Ikony pochodzą z istniejącego zestawu: historia to Paczki, a dziennik to informacje o zdarzeniach.

### D-444 · Przełącznik „Pokaż źródła” w Zrzutach ekranu (poprawka U)
- **Decyzja:** Menu ⋮ Zrzutów ekranu ma pozycję „Pokaż źródła” (`eye`) z przełącznikiem, domyślnie włączonym i zapamiętywanym w ustawieniach. Wyłączenie chowa rząd filtrów aplikacji źródłowych i zdejmuje aktywny filtr, żeby siatka nie była zawężona przez niewidoczny wybór.
- **Dlaczego:** Właściciel chce móc schować rząd filtrów. Ukryty filtr byłby mylący.

### D-445 · Pytanie przed przeniesieniem do kosza i czerwone akcje niszczące (poprawka U)
- **Decyzja:** Na prośbę właściciela „Usuń” w Przeglądarce i na pasku zaznaczenia pyta „Usunąć N element(y/ów)?” z opcjami „Anuluj” i „Usuń”. Zastępuje to „bez okienka” z KL-USUWANIE-3. Arkusz ostrzeżenia z D-096 i pytanie Sprzątacza same są potwierdzeniem, więc drugiego okienka nie ma. Cofnięcie z paska zostaje. Akcja potwierdzająca w okienkach, które usuwają albo rozłączają („Usuń”, „Usuń na zawsze”, „Usuń album”, „Anuluj Paczkę”, „Rozłącz Kliszę”, „Zapomnij Ciemnię”), jest wypełnionym przyciskiem w kolorze `error`.
- **Dlaczego:** Właściciel chce pytania przed każdym usunięciem i czerwieni przy poważnych akcjach. Wypełniony przycisk spełnia też DS-EKRANY-7: akcja domyślna jest wypełniona, a niszcząca ma kolor `error`.

### D-446 · Wydanie 1.1.4 z poprawkami D-439–D-445 (poprawka U)
- **Decyzja:** Właściciel zlecił w rozmowie wydanie poprawek D-439–D-445 jako 1.1.4 z `versionCode` 10104. CHANGELOG ma sekcje „Dodano”, „Zmieniono” i „Poprawiono”, a przykład wersji w formularzu „Błąd” wskazuje 1.1.4. Ciemnia 1.1.4 różni się od 1.1.3 tylko numerem wersji. Tag powstaje po zielonym CI na `main`, bo zmiana objęła test `lucide-gen` sprawdzany też na Linuksie.
- **Dlaczego:** Poprawki U wychodzą jako kolejne patche (D-408). Pełny build Androida i regresja POCO 298/298 przeszły na kodzie wydania, a CI i workflow wydania powtarzają kontrole na tagu.

### D-447 · Audyt i poprawki przeglądania oraz konsumpcji mediów w Kliszy (poprawka U)
- **Decyzja:** Bez usuwania funkcji, bez zmian w Ciemni, bez zmiany wersji protokołu (`1`), schematu Room (`18`) i bez nowych zależności wdrożono poprawki całej sekcji przeglądania i konsumpcji w Kliszy (gałąź `klisza_media_browser_ux`, bez wydania i scalenia do `main`), wraz z pięcioma wyborami zatwierdzonymi przez właściciela:
  - **Stan i nawigacja Przeglądarki (`55964cd`):** `MainActivity` ma `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize"`, aby obrót ekranu nie niszczył `ExoPlayera` ani stanu odtwarzania. `PhotosViewModel` i `AlbumsViewModel` oznaczają pierwszą stronę flagą `partial`, a `AlbumsViewModel` utrzymuje pamięć LRU (4 strumienie `WhileSubscribed(30_000), replay = 1`) dla albumów i kolekcji poza Prywatnymi (D-304). `KliszaApp` po usunięciu bieżącego elementu przechodzi do sąsiada (`nextViewerIndexAfterRemoval`), zamykając Przeglądarkę dopiero na pustej liście, przekazuje `followSystemBars` do `StatsRoute`/`CleanerRoute` i udostępnia metadane Prywatnych w Przeglądarce po odblokowaniu (`includePrivate`). `ExternalViewer` respektuje sortowanie albumu (`observeExternalAlbumSort`), używa `activeSettings`, poprawnego motywu pasków systemu i `LocalThumbnailPeek`, wspiera przenoszenie do kosza dla zindeksowanych elementów, utrzymuje ciągłość `ExoPlayera` i `PagerState` (`syncPageKey`) przy przejściu `fallback → indexed`, a `ExternalMedia` wczytuje także daty, czas trwania i wymiary.
  - **Wideo, dźwięk i Pasek klatek (`4bd1d24`):** `SharedViewerPlayer` pilnuje właścicielstwa z `onSuperseded()` i resetem `repeatMode`. `ExoPlayer` ustawia `USAGE_MEDIA`/`AUDIO_CONTENT_TYPE_MOVIE`, `setHandleAudioBecomingNoisy(true)` i zgłasza audio focus wyłącznie po odciszeniu (wyciszony podgląd nie pauzuje muzyki w tle). Dodano `keepScreenOn` podczas odtwarzania, opóźnione doganianie klatki przy przewijaniu suwakiem (trailing seek), odłożenie konstrukcji `ExoPlayera` do `motion.controlsReady` i utrzymanie odtwarzacza w `STARTED` zamiast `RESUMED` (krótkie `ON_PAUSE` tylko pauzuje). Menu prędkości korzysta z `KliszaDropdownMenu` z oznaczeniem aktywnej wartości (`CircleCheck`) i kompaktową etykietą prędkości zamiast ikony `Gauge` dla wartości ≠ 1×; komunikat o wyciszonej głośności trafia do wspólnego `AlbumSnackbarHost` z anulowaniem poprzedniego. Przycisk odtwarzania i kontrolki filmu zanikają płynnie, a slot Paska klatek rezerwuje wysokość przed gotowością. Zgodnie z D-277 puszczenie Paska klatek zostawia film wstrzymany. Krawędź klatki Paska klatek podniesiono z `72 px` (D-276) do `144 px` (ostre 1:1 dla `48 dp` przy `3×`) w osobnym katalogu `filmstrips-v2` (bez wywołań `delete*`, zgodnie z `DeleteArchitectureTest`), pamięć RAM zwiększono do `12 MiB` + osobne `8 MiB` tylko w RAM dla Prywatnych (czyszczone w `PrivateAlbumAccess.lock()`), zachowując brak bufora dyskowego dla niezindeksowanych filmów zewnętrznych (D-281). `FilmstripLoader` publikuje gotową kopię `HARDWARE` przez `onReady` przed kompresją WebP/zapisem i toleruje brak pojedynczych klatek; `Filmstrip` synchronizuje głowicę przed pierwszym rysowaniem i kwantyzuje semantykę do `1 Hz` tylko podczas odtwarzania (pełna precyzja w pauzie i przy przewijaniu).
  - **Obrazy RAM, przejścia i gesty (`7319fc3`):** dodano segregowany `ViewerImageCache` (`48 MiB` publiczny, `24 MiB` prywatny czyszczony w `lock()`, `peekByUri` dla ciągłości `ExternalViewer`, `trimMemory`). Zdekodowany obraz zastępuje 1:1 `openingPreview` natychmiast w trakcie otwierania; `ViewerMotion` obsługuje przesuwanie 2D i sprężysty powrót w obu osiach; `GridViewerAnchor` przycina do `visibleTopInset`; `KliszaApp` pomija rysowanie galerii pod nieprzezroczystą Przeglądarką (`opacity ≥ 0,995`). `HorizontalPager` ma odstęp `16 dp` (uwzględniony w `lockedToPage`). `ViewerGesture` dodaje `VelocityTracker` (flick-to-dismiss przy `≥ 24 dp` i `≥ 1100 dp/s`), płynny powrót po dołożeniu drugiego palca, gest przeciągnięcia w górę otwierający Szczegóły (także z trybu immersyjnego) oraz fling podczas powiększenia. Podwójne tapnięcie dla bardzo wysokich/szerokich obrazów wypełnia szerokość/wysokość ekranu w granicach `2,5–8×` (rozszerzenie D-270), a oddalanie z rogu interpoluje skalę i przesunięcie liniowo. `viewerRegionState` zbiera `snapshotFlow` na `Main.immediate`, trzyma dekoder otwarty do opuszczenia strony, zapamiętuje `openFailed` i pomija dekodowanie przy `fitsWithin(baseWidth, baseHeight)`; `ViewerRegions` zapisuje `safeSample`. `ViewerChrome` rozdziela `enabled` (klik) od `available` (wyszarzenie 38% tylko dla niedostępnych akcji), przekazuje `resetKey = favoriteItem?.mediaId` i wyłącza `followBars` po osiągnięciu `0f`. `ViewerHeader` korzysta z izolowanego `ViewerMetadataStore` z LRU (czyszczonym dla Prywatnych), `Ellipsis` i stałą wysokością drugiej linii (DS-EKRANY-6). Animowane GIF/WebP pozostają zamontowane na bieżącej klatce podczas przeciągania (pauza/wznowienie zamiast powrotu do klatki 0, D-271). `MotionPhotoView` serializuje start i `release()` na jednym executorze przy zachowaniu nieruchomej klatki pod spodem; `XmpTraits` obsługuje `MotionPhoto` przed `GainMap` z uwzględnieniem długości i `Padding`; `ViewerCopy` błyska tylko po sukcesie i wstrzymuje gest, gdy `mayBeMotionPhoto`. Usunięto nieużywany duplikat `launchViewerAction`.
  - **Siatka, zaznaczanie, Albumy i Szczegóły (`0115bb9`):** dodano zbiorcze udostępnianie `ACTION_SEND_MULTIPLE` (`selection_share`, wyłączone w Prywatnych zgodnie z D-304 i D-015) oraz `RoundedCornerShape(28.dp)` z elewacją w `SelectionActionBar`. `MediaDetailsReader` stosuje `setRequireOriginal` i bramkowanie lokalizacji również dla wideo oraz odczytuje czas trwania, klatkaż i przepływność; `DetailsPanel` pokazuje je dla filmów, dodaje czytelny rozmiar obok dokładnych bajtów dla `≥ 1000 B`, kopiowalny GPS (`SelectionContainer`), `…` podczas ładowania i czyszczenie prywatnego cache w `lock()`. `ThumbnailLoader` zwalnia `fetchPermits` przed zapisem w `diskPermits` po publikacji do RAM. Poprawiono `GridSelection` (autoscroll i trafienia względem `visibleTopInset`), `GridPinch` (`if (claimed)`), `GridZoomState` (sprężysty powrót `liveScale`, ciągłość `startScale` w przejściu, reset przy błędzie/timeout, strażniki `> 0`), bufor referencji `exposedIndices`, `PhotosFastScroll` (semantyka, znaczniki lat w `offset {}`, ignorowanie prawie niewidocznego uchwytu, utrzymanie `dragFraction` po puszczeniu), `GalleryShell` (dociąganie paska w `onPostFling` do `0%`/`100%`, `KliszaMotion.pagerSpec()` i płynna interpolacja koloru zakładek), `TileBadges` (rezerwacja miejsca na serce przy 4 kolumnach, skalowanie kółka zaznaczenia `22/18/14 dp`), `AlbumsTab` (stabilne klucze, brak mignięcia ikony pustego albumu podczas ładowania), `AlbumScreen` (`AnimatedVisibility` filtrów źródeł, `Ellipsis`, `testTag("album_menu")`) i `GridTile` (`openingPreview` w TalkBacku, zanikająca ramka podświetlenia).
- **Dlaczego:** Audyt wykazał zamykanie Przeglądarki po usunięciu jednego elementu, niszczenie odtwarzacza przy obrocie, brak obsługi audio focus/noisy audio i `keepScreenOn`, nieostre miniatury Paska klatek, brak pamięci RAM pełnoekranowych zdjęć, skoki kadrów/nagłówków/ikon podczas przejść, brak zbiorczego udostępniania, brak podstawowych metadanych wideo w Szczegółach, wyścig wątków w `MotionPhotoView` oraz zbędne rekompozycje i alokacje przy przewijaniu siatki i szybkim przewijaniu.

### D-448 · Wydanie 1.1.5 z poprawkami D-447 (poprawka U)
- **Decyzja:** Właściciel zlecił w rozmowie sprawdzenie gałęzi Gemini `klisza_media_browser_ux` i wydanie jej jako 1.1.5 z `versionCode` 10105. Gałąź wyrastała z `1628e9c`, więc `main` przesunięto do `27da602` bez commita scalenia. Przegląd nie znalazł ikon Material, tekstów poza `strings.xml`, nowych zależności ani ścieżek z dysku, a repo-guard przeszedł; zbiorcze „Udostępnij” realizuje pasek akcji zaznaczania ze SPEC-KLISZA. Stary katalog `filmstrips-v1` (do 64 MiB) zostaje w pamięci podręcznej aplikacji, którą system zwalnia sam. Ciemnia 1.1.5 różni się od 1.1.4 tylko numerem wersji. Tag powstaje po zielonym CI na `main`, bo Gemini nie budował release z R8.
- **Dlaczego:** Testy JVM 203/203, `lintDebug`, `verifyReleaseResources`, zakres POCO 107/107 i regresja 299/299 przeszły na kodzie gałęzi, a CI i workflow wydania powtarzają kontrole na tagu.

### D-449 · Interaktywna strona Kliszy i Ciemni na GitHub Pages (poprawka U)
- **Decyzja.** Na zlecenie właściciela zastąpiono statyczny układ D-428. Pełna kopia 13 plików z O6 leży w `docs/archive/site-2026-12-15/` poza publikowanym katalogiem. Wdrożenie i odnośniki do najnowszego wydania pozostają bez zmian.
- **Wygląd.** Pięć ilustracji wygenerowanych na potrzeby strony w stylu fotografii analogowej ma miniatury i duże wersje WebP ładowane na żądanie. To materiały reklamowe. Zrzuty aplikacji z O5 nadal pokazują dane demonstracyjne. Na tle kadrów tekst jest zawsze jasny, okna i zrzuty mają motyw systemu. Instrument Sans uzupełnia systemowa kursywa szeryfowa. Znaki w `site/img/icons.svg` pochodzą ze ścieżek wygenerowanych przez lucide-gen.
- **Dlaczego.** Lokalny skrypt pozwala przesunąć film palcem, włączyć pokaz i prześledzić wysyłkę wybranego kadru do Ciemni bez serwera i bez dostępu do plików odwiedzającego. To zmienia zapis o braku JavaScriptu i ruchu w DS-STRONA-1–4 zgodnie z O6. CSP dopuszcza skrypt wyłącznie z własnej domeny. Przy wyłączonym skrypcie nadal działają pobieranie i odnośniki do README.
- **Sprawdzenie (2026-12-17).** [Pages](https://github.com/NightBossman/Klisza/actions/runs/50095425706) opublikował `cb98a12` pod dotychczasowym adresem (HTTP 200). Lokalnie i na Pages w Chromium przeszły próby w 12 rozmiarach w obu motywach, w tym we wszystkich z DS-STRONA-3. Sprawdzono szerokość i wysokość dokumentu, gest, klawiaturę, pięć ekranów, pokaz slajdów, symulację, działanie bez skryptu, brak ciasteczek i brak zapytań do innych domen. Odnośniki do pobierania prowadzą do plików 1.1.5 (HTTP 200). `lucide-gen --check` i `repo-guard` przeszły.
