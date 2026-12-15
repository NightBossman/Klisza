# Struktura repozytorium

Monorepo (D-003). Ten plik opisuje, gdzie co leży i jakie zależności są dozwolone. Nowy katalog najwyższego poziomu albo nowy moduł wymaga wpisu w dzienniku decyzji i aktualizacji tego pliku.

## Drzewo

```
/
├── AGENTS.md                    punkt wejścia agenta
├── README.md                    A: wersja początkowa, W: pełna (D-016, D-104)
├── STATUS.md                    stan prac, najwyżej 60 linii (D-010)
├── CHANGELOG.md                 zmiany widoczne dla użytkownika (D-009)
├── LICENSE                      W (D-104)
├── THIRD_PARTY_NOTICES.md       licencje zależności, aktualizowane przy każdej nowej (D-104)
├── .gitignore                   gotowy, w pierwszym commicie (D-013)
├── .githooks/pre-commit         uruchamia repo-guard (D-012)
├── Cargo.toml                   workspace Rust: desktop/* i tools/*
├── .cargo/config.toml          statyczne CRT dla celu Windows MSVC x86_64
├── rust-toolchain.toml          przypięta wersja stabilna, cel x86_64-pc-windows-msvc
├── .github/workflows/
│   ├── ci.yml                   push poza samą dokumentacją: buildy, testy, repo-guard, kontrole generatorów
│   ├── release.yml              tag v*: podpisany APK, ciemnia.exe, GitHub Release
│   └── pages.yml                zmiana site/**: strona projektu na GitHub Pages (DS-STRONA-1)
├── android/                     Klisza (Gradle)
│   ├── settings.gradle.kts
│   ├── build.gradle.kts
│   ├── gradle/libs.versions.toml   katalog wersji, jedyne miejsce z numerami wersji bibliotek
│   ├── app/                     aplikacja: Activity, nawigacja, ekrany, ViewModele
│   ├── core/model/              modele domenowe, czysty Kotlin
│   ├── core/data/               Room, DataStore, repozytoria, IndexSync
│   ├── core/media/              MediaStore, miniatury, ThumbHash, EXIF, sygnatury, parsery nazw
│   ├── core/files/              DeleteCoordinator, kosz, Prywatne, przenoszenie, kopiowanie, nazwy
│   ├── core/transfer/           klient protokołu, wykrywanie, kolejka, WorkManager, diagnostyka
│   ├── core/designsystem/       motywy, kolory, typografia, kształty, ikony, komponenty wspólne
│   └── benchmark/               Macrobenchmark i generowanie Baseline Profile
├── desktop/                     Ciemnia (Rust)
│   ├── ciemnia-core/            protokół, serwer, strażnik, zapis, odbiory, albumy, mDNS, konfiguracja
│   └── ciemnia/                 plik wykonywalny Windows: zasobnik, okna, powiadomienia, instalacja
│       └── resources/           .ico, manifest aplikacji, zasoby wersji (generowane, D-047)
├── tools/
│   ├── repo-guard/              strażnik repozytorium (D-012)
│   ├── mock-phone/              CLI udające Kliszę (PR-TEST-1)
│   ├── mock-ciemnia/            rdzeń Ciemni z wstrzykiwaniem błędów (PR-TEST-2)
│   ├── icon-gen/                SVG → .ico, PNG i VectorDrawable (DS-GRAFIKA-1)
│   ├── lucide-gen/              SVG Lucide → ImageVector w Kotlinie (D-046)
│   ├── demo-media/              zestaw demonstracyjny do testów i zrzutów README (KL-TEST-4)
│   ├── verify-rust.ps1          kontrola workspace oraz gotowego pliku PE (A3)
│   ├── ci-times.ps1             czasy zadań z ostatnich przebiegów CI (D-273)
│   └── measure-ciemnia.ps1      pomiar zasobów Ciemni (CI-ZASOBY-5)
├── assets/                      wzorce graficzne (paczka 4), tylko do odczytu poza generatorami
│   ├── icons/                   ikony Kliszy, Ciemni, zasobnika, znak UI, podgląd
│   ├── lucide/                  przypięta wersja SVG Lucide i jej LICENSE (tworzy A6)
│   ├── readme/                  źródła banera README (jasny i ciemny)
│   ├── social/                  obraz podglądu repozytorium
│   └── design-makieta.png
├── site/                        strona projektu: HTML, CSS, font i kopie grafik (DS-STRONA-2)
└── docs/
    ├── SLOWNIK.md  DECISIONS.md  PROTOCOL.md  SPEC-KLISZA.md  SPEC-CIEMNIA.md  DESIGN.md  struktura.md
    ├── plans/LOOP-1.md          plan pętli 1; kolejne pętle: LOOP-2.md itd.
    ├── plans/LOOP-1-RAPORT.md   raport zgodności na koniec pętli (W4)
    ├── backlog/                 notatki właściciela, nigdy do realizacji (D-015)
    └── img/                     banery, ikony i zrzuty ekranu do README (D-104, D-424–426)
```

## Android: moduły i zależności

- Przestrzeń nazw: `pl.nightbosman.klisza` dla modułu `app` oraz `pl.nightbosman.klisza.<moduł>` dla modułów rdzenia, np. `pl.nightbosman.klisza.core.files`.
- Dozwolone zależności (strzałka oznacza „może zależeć od”):

```
app ──► core:designsystem, core:data, core:media, core:files, core:transfer, core:model
core:transfer ──► core:data, core:model
core:files ──► core:data, core:media, core:model
core:media ──► core:model
core:data ──► core:model
core:designsystem ──► core:model
core:model ──► (nic)
benchmark ──► app (tylko testowo)
```

- **`core:designsystem`** nie zna bazy, plików ani sieci.
- **`core:model`** nie zależy od Androida.
- **Operacje na plikach.** Tylko `core:files` usuwa pliki i wpisy MediaStore, a test architektoniczny to wymusza (KL-USUWANIE-1).
- **Zasoby:**
  - `app/src/main/res/` zawiera `mipmap-anydpi-v26/ic_launcher.xml`, `drawable/ic_launcher_*.xml` i `drawable/ic_stat_klisza.xml`, skopiowane z `assets/icons/klisza/android/`, oraz `values/strings.xml`;
  - `core/designsystem/src/main/res/font/instrument_sans.ttf` zawiera font (D-109);
  - wygenerowane ikony Lucide są w `core/designsystem/src/main/kotlin/…/icons/`.
- **Warianty buildu:**
  - `debug` z sufiksem `.debug` (KL-PLATFORMA-5) i przyspieszonym zegarem do testów kosza (sekcja F w LOOP-1);
  - `release`;
  - `benchmarkRelease` (wariant benchmark: release podpisany kluczem debug) i `nonMinifiedRelease` (zbieranie Baseline Profile); oba z sufiksem `.benchmark`. Od B1 przygotowują 10 000 prywatnych elementów przez BenchmarkMediaSetup, od B4 zasilających ten sam indeks przez SyntheticIndexSource; podłączenie siatki należy do C3 (KL-WYDAJNOSC-2).

`core/media/src/syntheticCatalog/` zawiera czysty katalog danych testowych, kompilowany także w testach JVM core:model. `core/media/src/synthetic/` zawiera generator prywatnych plików, dostępny tylko w debug i obu wariantach benchmark. Variant API podpina źródła Kotlin i zadanie pakujące wyłącznie dwa filmy z tools/demo-media; zwykły release ich nie zawiera. D-201 i tools/demo-media/README.md opisują izolację, liczbę plików i testy.

Od B2 `core:data` zawiera Room MediaIndex (schemat 1, 14 tabel, eksport w `schemas/`) i SettingsRepository z DataStore Preferences. Typy i niezmienne AppSettings leżą w czystym `core:model`. KliszaApplication tworzy wspólne instancje leniwie, zgodnie z ręcznym wstrzykiwaniem D-113. KSP i wtyczka Room generują kod oraz schematy; JSON nie edytuje się ręcznie. `docs/TESTY-INDEKSU.md` opisuje migracje od 1, granice modelu i testy urządzeniowe. B2 nie uruchamia skanowania MediaStore. Od B5 schemat 2 i migracja 1→2 dodają ownerPackageName z jednorazowym uzupełnieniem; AlbumRepository obsługuje klasy folderów, retencję i transakcje oznaczania/zmiany ścieżki, a FolderPolicy pozostaje w czystym core:model. Mapa testów i granice E/F są w `docs/TESTY-ALBUMOW.md`.

Od B3 `app/onboarding` zawiera ekran, ViewModel ze StateFlow/SavedStateHandle i adapter uprawnień/paneli, który przechowuje wyłącznie kontekst aplikacji. Polityka kroków, MediaAccess i InitialIndexState leżą w core:model; DataStore zachowuje trzy jawne potwierdzenia MIUI. Pierwszy start oraz ponowne sprawdzenie z Ustawień używają tego samego ekranu. Wariant debug ma testy izolowanego stanu i Compose; filtr TestClass w tools/test-android-device.ps1 pozwala najpierw uruchomić zmieniany obszar. Od B4 Gotowe otrzymuje rzeczywisty stan indeksowania; C2/C3 zastąpią przejściowy ekran Zdjęć z licznikiem. Mapa wymagań jest w docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md.

Od B4 `core:model` definiuje MediaStoreSource, rekordy i wersję/generację, `core:media` dostarcza adapter Androida i strumień ContentObserver, a `core:data` transakcyjny IndexSyncStore i reaktywne zapytania listy/liczników/okładek. `app/IndexSync` łączy je bez zmiany dozwolonych zależności. Porcje 256 elementów są widoczne przed zakończeniem pierwszego odczytu; późniejsze metadane używają granic generacji, a porównanie samych ID wykrywa usunięcia. Obserwator działa w STARTED, scala zdarzenia przez 300 ms i jest anulowany razem z utratą dostępu. D-209/D-210 i docs/TESTY-SYNCHRONIZACJI.md opisują trwałość, reset wersji oraz testy rzeczywistego MediaStore.

Od B6 1/3 `core:model` zawiera DatePolicy, FileNameParser i ExifDateParser dla surowych pól EXIF. Synchronizacja używa tej polityki bez I/O plików, zapisuje datę z nazwy oraz znacznik takenAtHasTime. Schemat 3 z migracją 2→3 przelicza zapisane daty i nie zmienia punktu synchronizacji; łańcuch 1→2→3 pozostaje obsługiwany. D-214/D-215 i docs/TESTY-DAT.md opisują precyzję, strefy, zmianę czasu i testy. Rzeczywisty odczyt dat EXIF oraz kolejka wzbogacania należą do B6 3/3.

Od B6 2/3 `core:model` udostępnia FormatDetector, MediaDimensions, SourceAppPolicy i wrapper ThumbHashCodec nad przypiętą referencją Java. `core:media` odczytuje sygnatury, nagłówki, orientację i małe podglądy przez MediaContentReader oraz nazwy/ikony pakietów przez AndroidSourceApps. `core:data` utrwala cache przez SourceAppRepository i wyniki dla tej samej wersji pliku przez MediaEnrichmentStore; `app/MediaEnrichment` łączy je bez naruszania granic modułów. Synchronizacja zachowuje częściowe wyniki tej samej generacji i zapisuje źródło z cache; nie uruchamia jeszcze masowego I/O. Schemat pozostaje 3. D-217–219 i docs/TESTY-METADANYCH.md opisują testy i granice części 3/3, C3 oraz D3.

Od B6 3/3 czytnik pobiera też oryginalną datę EXIF, a transakcja ustawia enrichmentVersion = 1 po pełnym przebiegu. `app/MediaEnrichmentQueue` wybiera widoczne ID i porcje po 64 najnowsze/pozostałe, bez tabeli pomocniczej; wspólny Mutex szereguje pierwszy plan i WorkManager. Dwa unikalne łańcuchy workera realizują ładowanie OR baterię, która nie jest niska. KliszaApplication dostarcza fabrykę przez Configuration.Provider, z inicjalizacją na żądanie; R8 zachowuje nazwę workera do odtworzenia po aktualizacji. STARTED i rzeczywista widoczność okładek budzą nadrabianie. Benchmark korzysta wyłącznie z syntetycznych URI i nie planuje pracy systemowej. Schemat nadal ma wersję 3; D-220–222 i docs/TESTY-WZBOGACANIA.md opisują testy, ponowienia i granicę przyszłych obliczeń H1/T3.

Od C1 `core:designsystem` zawiera pełne palety Papier/Ciemnia i niezmienne tokeny marki, Instrument Sans z osiami i tnum dla wszystkich ról zwykłych/emphasized, kształty, odstępy, ikony i semantyczną haptykę z odpowiednikami Androida 13. KliszaTheme wybiera MotionScheme.expressive i reaguje na systemową skalę animacji; wspólne przyciski morfują do 12 dp, a ładowanie bez animacji ma postać nieruchomego paska. `app/SettingsScreen` udostępnia trwałe ustawienia motywu i kolorów z tapety przez istniejący ViewModel/DataStore; MainActivity synchronizuje z nimi paski okna. `PolishFormats` w core:model i polishStringResource w designsystem formatują polskie teksty. D-223/D-224 i docs/TESTY-SYSTEMU-PROJEKTOWEGO.md opisują testy, odbiór i granice następnych ekranów.

Od C2 `app/navigation` zawiera NavigationViewModel ze StateFlow/SavedStateHandle i wspólną kolejnością wstecz, GalleryShell z pagerem Foundation, przewijanym paskiem, segmentami i menu oraz informacją o niesparowanej Ciemni. KliszaApp zachowuje stany stron przez SaveableStateHolder podczas otwierania Ustawień i wyboru folderów. Zawartość siatki oraz Albumów jest nadal zakresem C3/E1; Sprzątacz, Statystyki i parowanie dołączą w H2/G1/T2. D-225/D-226 i docs/TESTY-NAWIGACJI.md opisują granice, testy i odbiór.

Od C3 1/3 `app/photos` zawiera PhotosViewModel i siatkę czterech kolumn z lekkiej projekcji Room GridMediaItem. `core:media/ThumbnailLoader` dostarcza sprzętowe miniatury z RAM oraz dyskowym LRU, z anulowaniem dostawcy i wersjonowanym kluczem. Kafelek rozpoczyna I/O tylko w rzeczywistym viewportcie i RESUMED; widoczne ID trafiają też do kolejki B6. Wariant benchmark mapuje projekcję wyłącznie na prywatne URI syntetyczne. Schemat Room pozostaje 3, bez nowej zależności i modułu; D-227/D-228 oraz docs/TESTY-SIATKI.md opisują podział części i testy.

Od C5 schemat 4 dodaje isAnimated/isMotionPhoto/isHdr, a wzbogacanie wersji 2 nadrabia te cechy istniejącą kolejką B6. Projekcja siatki pobiera też MIME, format, Ulubione i Na PC; EXISTS chroni przed mnożeniem kafelków przez wiele odbiorów. TileBadges rysuje istniejące ikony Lucide i tekst bez dodatkowych węzłów układu. SelectionMode/SelectionSummary leżą w core:model, GridSelection w app/photos obsługuje ciągły gest i autoprzewijanie, a wybór nadal należy do NavigationViewModel. Migracje pozostają bezstratne od schematu 1; nie dodano zależności ani modułu. D-246/D-247 i docs/TESTY-ZNACZKOW-I-ZAZNACZANIA.md opisują pokrycie oraz granicę akcji D3/D4/E/F/T.

## Rust: crate'y

| Crate | Rodzaj | Zależy od |
|---|---|---|
| `ciemnia-core` | biblioteka | — |
| `ciemnia` | plik wykonywalny, tylko Windows | `ciemnia-core` |
| `mock-ciemnia` | plik wykonywalny | `ciemnia-core` |
| `mock-phone` | plik wykonywalny | `ciemnia-core` (tylko typy protokołu) |
| `repo-guard`, `icon-gen`, `lucide-gen`, `demo-media` | pliki wykonywalne | — |

`ciemnia-core` kompiluje się i przechodzi testy także na Linuksie (CI-ARCH-2). Kod zależny od Win32 jest wyłącznie w crate `ciemnia`.

## Pliki generowane

Generowane pliki trafiają do repo, a CI sprawdza, że ponowne wygenerowanie nie zmienia niczego (DS-GRAFIKA-1):

- `desktop/ciemnia/resources/*.ico` z `icon-gen`;
- warstwy launchera w `assets/icons/klisza/android/` i kopie ikon Kliszy w `android/app/src/main/res/` z `icon-gen`;
- ikony Lucide w Kotlinie z `lucide-gen`;
- banery README w `docs/img/` i `assets/social/social-preview.png` z `icon-gen`.

Zrzuty ekranu w `docs/img/` nie są generowane w CI. Zrzuty Kliszy pochodzą z emulatora z danymi demonstracyjnymi (D-425), a okno parowania i menu Ciemni z testów renderowania z danymi demonstracyjnymi (D-426).

Pliki generowane mają w pierwszej linii komentarz „wygenerowane przez …, nie edytować”, który mieści się w limicie 3 linii (D-011).

## Poza repozytorium (nigdy w Gicie)

- **Keystore i hasła:** w `%USERPROFILE%\.klisza\` na komputerze właściciela i w GitHub Secrets (D-002).
- **Plik `keystore.properties`** z lokalnymi ścieżkami i hasłami.
- **`local.properties`, dzienniki, wyniki benchmarków z prawdziwej galerii, zrzuty z prawdziwego telefonu** (D-103).

## Środowisko pracy

- **Komputer właściciela:** Windows. Agent pracuje na nim z JDK zgodnym z wymaganiami Android Gradle Plugin, Android SDK z API 37, Rust w wersji stabilnej (MSVC) oraz `adb` i `gh` (GitHub CLI).
- **Telefon referencyjny** podłączony kablem USB, z opcjami debugowania MIUI (D-022), do instalacji, benchmarków i testów end-to-end.
- **CI:** `ubuntu-latest` (Android, `ciemnia-core`, narzędzia) i `windows-latest` (`ciemnia`, rozmiar pliku wykonywalnego).

## Budowanie Androida od A2

- Przypięte narzędzia: JDK 21, Gradle 9.3.1, AGP 9.1.1, SDK i Build-Tools 37.0 (D-112). Wrapper weryfikuje sumę SHA-256 dystrybucji.
- `JAVA_HOME` wskazuje JDK 21; `android/local.properties` zawiera lokalne `sdk.dir`. Plik pozostaje poza Gitem.
- Z katalogu `android/`: `./gradlew -q --console=plain assembleDebug assembleRelease test verifyModuleBoundaries lintDebug`.
- Testy na telefonie: `./gradlew -q --console=plain connectedAndroidTest`. Osobny moduł: `./gradlew -q --console=plain :benchmark:connectedBenchmarkAndroidTest`.
- D-202/D-258: `./tools/test-android-device.ps1` domyślnie sprawdza zgodność zainstalowanych APK z lokalnym buildem i uruchamia testy bez instalacji, jawnie aktywując ekran oczekujących testów Compose. Dopiero `-InstallApks` instaluje debug i debugAndroidTest przez adb --no-streaming; wymaga wcześniejszego uzgodnienia z właścicielem momentu dwóch ręcznych potwierdzeń. Brak pakietu, inny build lub odrzucenie kończy skrypt bez ponowień. Logi są w ignorowanym local/android-device-tests/. Sam INSTALL_FAILED_USER_RESTRICTED nie dowodzi błędnych ustawień MIUI: brak szybkiego potwierdzenia też powoduje odrzucenie.
- D-258: na referencyjnym Androidzie 13 Macrobenchmark może reinstalować aplikację przy każdym resecie kompilacji. `tools/run-grid-benchmarks.ps1` mierzy już zainstalowany benchmarkRelease bez instalacji, z jawnym przygotowaniem ART i argumentem wyłączającym reset biblioteki. Procedura, ograniczenia porównania i kontrole są w docs/TESTY-WYDAJNOSCI-SIATKI.md. Polecenia Gradle instalujące pakiety i generator profili również wymagają wcześniejszego sprawdzenia liczby monitów oraz uzgodnienia terminu.
- Generowanie profilu startowego: `./gradlew -q --console=plain :app:generateBaselineProfile`; potem ponownie `assembleRelease`. Profil w `app/src/main/generated/baselineProfiles/` jest wynikiem generatora, bez ręcznych poprawek.
- Zwykły build korzysta z zapisanego profilu, bez podłączania telefonu. Scenariusze galerii i ocena wydajności dochodzą w odpowiednich etapach; pusty ekran A2 nie jest pomiarem płynności galerii.
- Warianty `benchmarkRelease` i `nonMinifiedRelease` mają sufiks `.benchmark`, aby generowanie profilu nie mogło wyczyścić danych aplikacji release. Wersja 0.0.0 ma wyjątkowo versionCode 1 (D-115).
- Font i jego OFL są dołączone do APK (`core/designsystem/src/main/res/font/` i `core/designsystem/src/main/assets/licenses/`). Pełna typografia i paleta powstają w C1.

### Podpisywanie

A2 jednorazowo tworzy `%USERPROFILE%\.klisza\klisza-release.jks` i sąsiadujący `keystore.properties` z kluczami `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Pliki są dostępne tylko właścicielowi i SYSTEM. Należy skopiować oba do menedżera haseł; nie wolno regenerować klucza.

Konfiguracja odczytuje właściwości spoza repozytorium. CI może je zastąpić zmiennymi `KLISZA_KEYSTORE_FILE`, `KLISZA_STORE_PASSWORD`, `KLISZA_KEY_ALIAS`, `KLISZA_KEY_PASSWORD`. Sekret `KLISZA_KEYSTORE_BASE64` służy do odtworzenia pliku w CI; ścieżkę ustawia workflow A5. Sam build nie dekoduje sekretu. Release nigdy nie przechodzi na podpis debug.

### Weryfikacja fundamentu Androida

| Wymaganie | Kontrola ustanowiona w A2 |
|---|---|
| KL-PLATFORMA-1 | Build obu APK, odczyt metadanych przez aapt2, nazwa i identyfikator debug w PlatformSmokeTest. |
| KL-PLATFORMA-2 | Kompilacja Compose/Material 3 Expressive; katalog wersji i licencje. Biblioteki mediów, bazy i transferu dochodzą przy wdrażaniu tych funkcji (D-112). |
| KL-PLATFORMA-3 | verifyModuleBoundaries sprawdza faktyczne zależności Gradle; test negatywny odrzuca designsystem → data. Pusty ekran nie ma stanu; regułę StateFlow/zdarzeń ustanawia D-113. |
| KL-PLATFORMA-4 | PolishFormatsTest sprawdza polskie daty i liczby przy angielskiej lokalizacji systemu; lint sprawdza zasoby tekstowe. |
| KL-PLATFORMA-5 | assembleRelease z R8, apksigner verify, obecność assets/dexopt/baseline.prof w APK; eksport własnego profilu przez generateBaselineProfile wymaga urządzenia. |
| KL-PLATFORMA-6 | PlatformSmokeTest sprawdza pełne wymiary okna i żądanie 120 Hz; to nie jest pomiar faktycznej częstotliwości panelu. |
| KL-PLATFORMA-7 | lintDebug sprawdza użycie API względem minSdk 33. A2 nie wywołuje jeszcze uprawnienia sieciowego z API 37 ani predictive back. |

PlatformSmokeTest zawiera trzy testy instrumentacyjne. StartupBenchmark mierzy trzy zimne starty bez uprzedniej kompilacji ART; nie ustanawia progu płynności galerii. Generator i benchmark mają dodatkową kontrolę tożsamości aplikacji przed operacjami na jej danych. Do A4 obowiązuje hook z D-111 oraz jawna kontrola limitów komentarzy.

## Budowanie Rust od A3

Rust 1.98.1, edition 2024, resolver 3; przypięte wersje są w Cargo.toml i rust-toolchain.toml (D-116). Windows wymaga MSVC Build Tools oraz Windows SDK z rc.exe, mt.exe i dumpbin.exe. Zależność embed-resource wykrywa narzędzia kompilacji zasobów; skrypt weryfikacji korzysta z vswhere i rejestru SDK. Ścieżki lokalne nie są zapisane w repo.

Z katalogu głównego:

```powershell
cargo build -q --locked --release -p ciemnia
cargo test -q --locked --workspace
cargo fmt --all -- --check
cargo clippy -q --locked --workspace --all-targets -- -D warnings
./tools/verify-rust.ps1
```

Plik to `target/release/ciemnia.exe`. Domyślny cel pozostaje celem hosta, a +crt-static w .cargo/config.toml obejmuje tylko x86_64-pc-windows-msvc. Na Linuksie pomija się binarkę Windows: `cargo test -q --locked --workspace --exclude ciemnia`. A3 zweryfikował kompilację rdzenia i narzędzi dla x86_64-unknown-linux-gnu przez cargo check; od A5 testy rdzenia i narzędzi wykonuje także CI na Linuksie.

`verify-rust.ps1` wykonuje dziewięć kontroli workspace i artefaktu: zależności, wspólną wersję, architekturę PE, podsystem, importy DLL, osadzony manifest, zasób wersji i brak podpisu kodu. Parametr `-Executable` pozwala wskazać inny artefakt. Sprawdza faktycznie osadzone zasoby, nie tylko ich pliki źródłowe. Skrypt używa PowerShella dostępnego w Windows i nie wymaga dodatkowych modułów.

W A3 `./tools/verify-rust.ps1 -RunScaffolds` dodaje siedem kontroli uruchomienia: Ciemnia kończy się kodem 0, a sześć narzędzi odmawia pozornej pracy kodem 2. Tego przełącznika nie należy używać po wdrożeniu cyklu życia Ciemni lub narzędzi. Szkielet rdzenia jest pusty, więc cargo test nie zawiera jeszcze testów funkcji; dowodem odbioru A3 są kontrole artefaktu i architektury.

Manifest i plik .rc są źródłami zasobów; wersja .rc pochodzi z Cargo podczas buildu. Pliki .ico powstaną wyłącznie przez icon-gen w A6, wtedy zostaną osadzone w Ciemni. Do A4 hook zachowuje kontrole D-111, rozpoznając znacznik scaffold w pakiecie repo-guard (D-117). Nie przedstawiamy uruchomienia szkieletu repo-guard jako pełnej kontroli.

### Weryfikacja fundamentu Rust

| Wymaganie | Kontrola i dalszy zakres |
|---|---|
| CI-PLATFORMA-1 | Kontrola x64/PE32+ oraz deklaracji zgodności Windows w osadzonym manifeście; build i start na komputerze Windows. Odbiór działania na Windows 10 22H2 oraz Windows 11 przed wydaniem pozostaje na poniższej liście. |
| CI-PLATFORMA-2 | Importy DLL gotowego release bez vcruntime, msvcp, msvcr, concrt, ucrtbase i api-ms-win-crt; test negatywny odrzucił plik z importem msvcr120.dll. |
| CI-PLATFORMA-3 | Ekstrakcja manifestu z PE: PerMonitorV2, longPathAware, zgodność Windows, asInvoker; kontrola wersji z Cargo. Test negatywny odrzucił zmienione longPathAware. Ikona z generatora należy do A6. |
| CI-PLATFORMA-4 | Podsystem GUI w PE; test negatywny odrzucił podsystem konsolowy. AttachConsole dojdzie razem z przełącznikami CLI w kategorii R. |
| CI-PLATFORMA-5 | Build release z opt-level s, LTO, jednym codegen-unit, strip i panic abort; ring/rustls z opt-level 3 (D-072/D-174). |
| CI-PLATFORMA-6 | Brak katalogu certyfikatu w PE; opis SmartScreen w README należy do W1. |
| CI-ARCH-1 | Cargo metadata sprawdza osiem pakietów i dozwolone zależności lokalne. |
| CI-ARCH-2 | Rdzeń bez zależności platformowych; oba mocki zależą od rdzenia; kompilacja dla Linuksa. Cechy usług systemowych dojdą z ich implementacją w P2/R. |
| CI-ARCH-3, CI-ARCH-4 | Szkielet nie uruchamia wątków ani sieci. Testy kanałów, braku odpytywania i przyrostowego SHA-256 powstają w P2/R wraz z tymi funkcjami. |

Odbiór platformy przed wydaniem (CI-PLATFORMA-1):
- [ ] Ciemnia uruchamia się na Windows 10 22H2 x86_64 bez instalowania Visual C++ Redistributable.
- [ ] Ciemnia uruchamia się na Windows 11 x86_64 bez instalowania Visual C++ Redistributable.

## Strażnik repozytorium od A4

`cargo run -q --locked -p repo-guard` sprawdza pliki śledzone oraz nowe, których Git nie ignoruje. Lokalny hook `.githooks/pre-commit` uruchamia `cargo run -q --locked -p repo-guard -- --staged`: kontroluje dokładną zawartość indeksu, również przy częściowo przygotowanych zmianach. Hook jest aktywny po `git config core.hooksPath .githooks`; przed strażnikiem sprawdza też `git diff --cached --check`. Od A5 to samo polecenie działa w CI na Windows i Linuksie.

Reguły D-012:
- W `.kt`, `.kts` i `.rs` blok komentarza ma najwyżej 3 linie, wliczając delimitery. Kolejne linie `//`, `///` i `//!` tworzą jeden blok; pusta linia lub kod rozdziela bloki. KDoc, rustdoc i komentarze zagnieżdżone podlegają temu samemu limitowi. Skaner pomija napisy i znaki, a sprawdza kod interpolacji Kotlina.
- Główny `STATUS.md` ma najwyżej 60 linii. Końcowy znak nowej linii nie tworzy dodatkowej linii; obsługiwane są LF i CRLF.
- Nazwy plików, bez rozróżniania wielkości liter: zabronione są `.jks`, `.keystore`, `.p12`, `.pfx`, `.pem`, `.key`, `keystore.properties`, `local.properties`, `.env` i `.env.*`. Ignorowane pliki lokalne nie są czytane; wymuszone dodanie ich do indeksu zostaje wykryte. Komunikaty zawierają tylko ścieżkę względną, numer linii i regułę, bez zawartości pliku.

Kod wyjścia 0 oznacza brak naruszeń, 1 naruszenie, a 2 błąd wykonania, argumentów, UTF-8 lub nierozwiązany konflikt indeksu. Dowiązania i submoduły są odrzucane zamiast pomijania ich zawartości (D-118). Kontrola nazw nie jest skanerem dowolnych sekretów w treści; znaczenie komentarzy oraz pozostałe zasady prywatności wymagają przeglądu zgodnie z AGENTS.md.

`cargo test -q --locked -p repo-guard` uruchamia 13 testów reguł i 10 testów integracyjnych. Testy tworzą izolowane repozytoria z danymi syntetycznymi i sprawdzają CLI, częściowe przygotowanie zmian, wykluczenia, usuwanie z indeksu, konflikty oraz rzeczywiste próby commitów przez docelowy hook. Pięć prób negatywnych hooka obejmuje czteroliniowe komentarze w trzech typach źródeł, 61 linii STATUS.md i wymuszone dodanie pliku `.jks`.

## CI i wydania od A5

.github/workflows/ci.yml działa przy pushu gałęzi i na żądanie; jest też wspólnym workflow wywoływanym przez release.yml dla tagów v*. Push zmieniający tylko dokumentację (`docs/`, pliki `*.md`) nie uruchamia CI; wyjątkami są dokumenty czytane przez build lub testy: `docs/DESIGN.md`, `docs/PROTOCOL.md`, `docs/TESTY-PROTOKOLU.md`, `docs/img/` i `THIRD_PARTY_NOTICES.md` (D-273). Android używa pakietu platforms;android-37.0 i build-tools;37.0.0 z repozytorium Google. Na ubuntu-latest `android-test` uruchamia testy JVM, `verifyModuleBoundaries` i build debug, a `android-lint` wykonuje `lintDebug` i `verifyReleaseResources`. Równolegle `android-release-inputs` kompiluje klasy wydania i zalicza `lintVitalRelease`. `android-release` odzyskuje wyniki po kluczu commita, uruchamia R8, podpisuje APK i weryfikuje go przez `apksigner`. Zadania wydania współdzielą pamięć zależności, a debug i lint mają osobne klucze (D-327). Rust przechodzi build, testy, fmt, clippy i repo-guard na Windows oraz Linuksie (bez binarki Windows). Na Windows równolegle działają dwa zadania: rust-windows-release buduje release wyłącznie z `-p ciemnia` (build całego workspace'u włączyłby test-faults przez mock-ciemnia), sprawdza PE przez verify-rust.ps1 i verify-icons.ps1, limit CI-ZASOBY-3 przez check-ciemnia-size.ps1 oraz clippy; rust-windows-test wykonuje testy, fmt, repo-guard, generatory, reguły wydań i testy protokołu. Zadania Rust zachowują rejestr Cargo i target w actions/cache (D-149). Czasy zadań z ostatnich przebiegów pokazuje `tools/ci-times.ps1`; czasy sprawdza się i skraca tylko na zlecenie właściciela (AGENTS.md, reguła 20, D-330). Od A6 oba systemy sprawdzają także generatory i ich reakcję na ręczne zmiany, a Windows porównuje siedem klatek ikony w zasobach PE.

Sekrety podpisujące muszą być dostępne w repozytorium (nazwy w sekcji „Podpisywanie”). Klucz powstaje wyłącznie w katalogu tymczasowym runnera i jest usuwany po buildzie, również po błędzie. Artefakty klisza i ciemnia są przechowywane przez 7 dni. Workflow nie zapisuje klucza ani haseł do artefaktów.

release-metadata.ps1 weryfikuje tag, wspólną wersję i versionCode, po czym wycina dokładnie odpowiednią sekcję CHANGELOG.md. Wersje 0.x mają pre-release; od 1.0 są zwykłymi wydaniami. Wydanie jest najpierw szkicem, żeby oba pliki i opis były gotowe przed publikacją. Jedynie publikacja otrzymuje contents:write. Wyjątek próbnego tagu A5 opisuje D-119.

tools/test-release.ps1 wykonuje 22 kontrole: opis wybranej wersji, brak treści sąsiednich wersji, pre-release, niespójne wersje/kod/tagi, brak/pusta/powtórzona sekcja, wygaśnięcie wyjątku próbnego oraz granica 10 000 000 bajtów (także 10 000 001), brak i pusty artefakt. Testy działają na Windows i Linuksie bez dodatkowych modułów PowerShell. CI nie uruchamia benchmarków ani testów na telefonie: ich wyniki zbieramy lokalnie zgodnie z D-034.


## Generatory ikon od A6

Źródła i wersja Lucide są w assets/lucide; lista ikon wynika z tabeli DS-IKONY-3. Polecenia z katalogu głównego: cargo run -q -p lucide-gen oraz cargo run -q -p icon-gen. Opcja --check niczego nie zapisuje: odrzuca zmianę, brak wyniku i nadmiarowe pliki Kotlin/ICO w katalogach generatorów. Generowanie nie pobiera danych z sieci. Po zmianie SVG należy ponownie uruchomić właściwy generator i commitować źródło razem z wynikiem.

Kotlin udostępnia KliszaIcons (linia 1,75) i KliszaBadgeIcons (2,25), z rozszerzeniami nazwanymi według ikon, np. Heart, HeartFilled, PlayFilled, CircleCheckFilled i Ciemnia. Wektory tworzą się leniwie i są buforowane. Licencja Lucide/Feather jest kopiowana do assets APK; ekran z licencjami powstanie z ustawieniami. PNG do README są w docs/img, ICO w desktop/ciemnia/resources; binarne pliki nie zawierają komentarza nagłówkowego.

| Wymaganie | Kontrola A6 |
|---|---|
| DS-IKONY-1–3 | 46 ikon z tabeli i znak Ciemni; testy parsera oraz testy JVM rozmiaru, buforowania, obrysów i wypełnień. |
| DS-GRAFIKA-1 | Odczyt wszystkich klatek ICO i ich rozmiarów/alpha; klatki `ciemnia.ico` równe renderom źródeł, 16–24 px z uproszczonego, z przezroczystymi narożnikami; deterministyczność; --check; siedem negatywnych prób CLI w test-generators.ps1, w tym zmiana i brak pliku ikony w `res/`; test konwersji SVG → VectorDrawable i odrzucania nieobsługiwanych funkcji; verify-icons.ps1 porównuje zasoby PE z ICO. |
| DS-GRAFIKA-4 | Test `icon-gen`: warstwy launchera mają gradienty liniowe i radialne oraz krycie, monochrom i ikona powiadomień mają jeden kolor bez gradientów, a `klisza-icon.svg` odpowiada złożeniu warstw (O3). `ciemnia-icon.svg` ma gradienty i krycie, a `ciemnia-icon-small.svg` jedną winietę i znak w samym kolorze Lampy; obie bez metadanych C2PA (O4). |
| DS-GRAFIKA-2 | Render każdego stanu i motywu; test pikseli Lampy, krycia 45%, pustego słońca i czerwonego błędu. Przełączanie zasobnika w czasie działania należy do R5. |

## Kontrakt protokołu od P1

Moduł desktop/ciemnia-core/src/protocol udostępnia typy treści żądań i odpowiedzi z PROTOCOL 5–9, wersję i nazwy nagłówków, limity JSON/testu przepustowości/zapytań oraz katalog 23 błędów. Nie dodaje serwera ani zależności Windows. Błędy wykrywane wyłącznie przez Kliszę mają http_status = None. Konflikt przesunięcia HTTP 409 używa OffsetResponse, a konflikt nazwy albumu używa błędu E-C5. Typy parowania nie udostępniają Debug, aby tokeny nie trafiały przypadkowo do dziennika (D-121).

Serializacja zachowuje camelCase, wartości wyliczeń z dokumentu i liczby 64-bitowe. Nieznane pola są ignorowane także w obiektach zagnieżdżonych. Dekodowanie typu transportowego nie zastępuje walidacji UUID, skrótu, daty ani ścieżki przed użyciem w serwerze. P2 odpowiada za walidację wejścia, egzekwowanie limitów i nagłówków, autoryzację oraz TLS; R1 za listę typów i sygnatury z sekcji 8; R2–R3 za rzeczywisty zapis i odbiory. Klient Kotlin powstaje w T1. Treści niewymienionych w PROTOCOL odpowiedzi nie są dopowiadane w P1.

Testy: cargo test -q --locked -p ciemnia-core. Są włączone do istniejącego cargo test --workspace na Windows i Linuksie.

| Wymaganie / zakres | Kontrola P1 i dalszy zakres |
|---|---|
| PROTOCOL 6–7, warunki odbioru P1 | protocol_contract odczytuje bezpośrednio 10 bloków JSON i 12 przykładów w wierszach; sprawdza deserializację i serializację każdego typu. Wielokropek zagnieżdżonego potwierdzenia zastępuje przykładem Receipt z tego samego dokumentu, a opisowe przesunięcia liczbami. |
| PROTOCOL 9 | Porównanie wszystkich 23 wierszy katalogu: kod, tytuł, klasa, strona wykrywająca, rada i limit prób. Osobny test porównuje 13 mapowań HTTP i brak mapowania dla błędów klienta. |
| PR-OGOLNE-3, PR-OGOLNE-9 | JSON UTF-8/camelCase i ignorowanie nieznanych pól sprawdzane dla każdego przykładu, także zagnieżdżonego; limit 1 MiB jest stałą, odrzucanie nadmiarowej treści w P2. |
| PR-OGOLNE-4, PR-WERSJA-1–2 | Wersja, nazwy nagłówków i przykład hello sprawdzane z dokumentem; wysyłanie nagłówków i odmowa HTTP 426 w P2/T1. |
| PR-OGOLNE-5–8 | Przykłady zachowują daty, skróty i ścieżki; wymagany obiekt album oraz dokładność dużych liczb mają testy. Walidacja wartości z sieci w P2/R1, generowanie UUID i metadanych w T1/T3. |
| PR-OGOLNE-1–2, PR-OGOLNE-10, PR-TLS-1–5 | Warstwa transportu i bezpieczeństwa w P2/T1; P1 obejmuje wyłącznie typy treści. |
| PR-WERSJA-3 | Wspólna wersja aplikacji pozostaje 0.1.0; opis aktualizacji obu aplikacji w README należy do W1. |

protocol_models dodatkowo sprawdza wymagane pola wariantów odpowiedzi, niepoprawne kombinacje zmiany nazwy, rozróżnienie odpowiedzi offset/error oraz przejście błędów E-C6/E-F2/E-X1 do klasy trwałej po trzech nieudanych próbach. Harmonogram ponawiania pozostaje w kliencie T3.

Od P1 verify-rust.ps1 dopuszcza przenośne biblioteki rdzenia zamiast wymagać pustego szkieletu. Nadal sprawdza brak bezpośrednich zależności Win32 (także przy aliasie pakietu), a CI wykonuje kompilację i testy rdzenia na Linuksie. Próba negatywna P1 z windows-sys pod aliasem została odrzucona.

## Serwer rdzenia od P2

`ciemnia-core::server` udostępnia ServerHandle, ServerConfig, SecretStore, Storage i EventSink (D-122/D-123). ServerHandle uruchamia jeden wątek ciemnia-network z Tokio current_thread. Nasłuch istnieje tylko przy włączonym odbieraniu i zapisanym urządzeniu lub otwartym parowaniu. Zatrzymanie zwalnia również nieukończone połączenia. Klucz certyfikatu nie ma implementacji Debug.

Adapter Win32 powinien używać try_command z ServerCommand i odbierać wynik oneshot po zdarzeniu CommandCompleted. ChannelEvents najpierw zapisuje zdarzenie w kanale, potem wywołuje przekazany callback; w Windows będzie to nieblokujące PostMessageW. Synchroniczne metody kontrolera są API narzędzi i testów, nie pętli komunikatów UI. SecretStore musi atomowo zapisać dane przed zwróceniem sukcesu; w Windows klucz będzie chroniony DPAPI. Błąd odczytu albo niekompletna tożsamość nie może być zwracana jako brak danych.

Storage jest wywoływany tylko w wątku sieciowym. write_chunk otrzymuje kolejne fragmenty, nigdy cały plik; R2 utrzyma w magazynie przyrostowy SHA-256 i długość pliku. Przerwane żądanie może zostawić zapisany prefiks, więc długość magazynu jest źródłem prawdy przy wznowieniu. Magazyn egzekwuje docelowy rozmiar, format, ścieżki, stan paczek i atomowe zatwierdzanie. W P2 UnavailableStorage zgłasza E-C3 zamiast przyjmować pliki. Testowy magazyn weryfikuje delegowanie końcówek. Serwer nie jest jeszcze uruchamiany przez binarkę Windows; cykl życia, mDNS, DPAPI i UI należą do kategorii R.

Granice P2: JSON 1 MiB, kawałek 8 MiB, diagnostyka 16 MiB, zapytanie o najwyżej 500 skrótów, dwie aktywne wysyłki i 16 połączeń. Limity treści obowiązują także przy kodowaniu chunked. Dane diagnostyczne są odrzucane bez magazynu. Nieprawidłowy format aplikacyjnego żądania dostaje istniejący E-X1; odrzucenie na poziomie składni HTTP należy do Hyper i nie jest odpowiedzią API. TLS dopuszcza wyłącznie wersję 1.3, bez endpointu HTTP i HTTP/2.

### Pokrycie wymagań P2

| Wymaganie | Dowód i dalszy zakres |
|---|---|
| PR-OGOLNE-1–4 | Testy HTTPS, TLS 1.3, odmowy plaintext/TLS 1.2, keep-alive, JSON i octet-stream; helper sprawdza nagłówek protokołu każdej odpowiedzi API. |
| PR-OGOLNE-5–7 | Ping z milisekundami UTC; walidacja daty kalendarzowej, UUID v4 i małych 64 cyfr SHA-256 przed magazynem. Metadane klienta w T1/T3. |
| PR-OGOLNE-8 | Typy i odpowiedzi zachowują ścieżki względne; egzekwowanie i konwersja na ścieżki Windows przy zapisie w R1/R2. |
| PR-OGOLNE-9 | Dokładnie 1 MiB przyjęte, nadmiar Content-Length i chunked odrzucony; nieznane pola akceptowane (także testy P1). |
| PR-OGOLNE-10 | Prywatne zakresy i granice, link-local, loopback; odrzucenie publicznych, multicast i IPv6. Filtr działa przed TLS. |
| PR-TLS-1 | Test P-256, dokładnie 20 lat kalendarzowych, stałej tożsamości po restarcie i odmowy cichej regeneracji uszkodzonych danych. DPAPI w R. |
| PR-TLS-2 | Test odrzuca inny certyfikat. Przypinanie odcisku zamiast nazwy hosta po stronie klienta w P3/T1. |
| PR-TLS-3–5 | Oba nagłówki autoryzacji, token 256 bitów, tylko skrót w SecretStore; restart, odmowa innego urządzenia i unieważnianie starego tokenu. |
| PR-WERSJA-1–2 | Hello z bieżącą wersją; błędny/brakujący/powtórzony nagłówek → 426/E-S3. Sekwencja klienta w P3/T1; README PR-WERSJA-3 w W1. |
| PR-PAROWANIE-1–3 | Potwierdzenie wymiany; kod 128 bitów, 300 s, jednorazowy; URI filtruje adresy i koduje nazwę oraz odcisk. Okno, QR i odbiór w R6. |
| PR-PAROWANIE-4–6 | Testy HTTPS sukcesu/błędnych kodów; piąta próba zamyka parowanie i port; sukces zapisuje urządzenie i wysyła zdarzenia. Wyświetlanie w R6. |
| PR-PAROWANIE-7–8 | DELETE i lokalne zapomnienie unieważniają token także w rozpoczętym żądaniu. Obsługa ciemnia:// i zapominanie w Kliszy w T2. |
| CI-ARCH-1–3 | Brak bezpośredniego Win32; wywołania magazynu w jednym osobnym wątku, kanał przed wybudzeniem i nieblokujące polecenia. PostMessageW i mDNS w R. |
| CI-ARCH-4 | Strumieniowy interfejs i test braku buforowania całego kawałka; skrót wraz z trwałym zapisem oraz wznowienia w R2/R3. |
| CI-SERWER-2–3, CI-SERWER-6 | Brak nasłuchu bez parowania, zamykanie przy wyłączeniu, restart i dwie wysyłki; trzecia i zmiana aktywnego pliku odrzucone. Test zajętego zakresu potwierdza błąd, wybór kolejnego portu i anulowanie parowania. |

Testy: cargo test -q -p ciemnia-core. Testy sieciowe używają tylko pętli zwrotnej, losowego portu, sekretów w pamięci i syntetycznych buforów; nie dotykają danych ani zdjęć właściciela.

## Narzędzie mock-phone od P3

Polecenia PR-TEST-1, opcje, kody wyjścia i zasady stanu opisuje [tools/mock-phone/README.md](../tools/mock-phone/README.md). TLS 1.3 przypina SHA-256 certyfikatu DER i sprawdza podpis negocjacji; każde połączenie zaczyna od hello. HTTP/1.1 ma keep-alive, obsługę Content-Length/chunked oraz ograniczenia nagłówków i JSON. D-124 opisuje wybór transportu i metadanych testowych.

Stan testowego urządzenia i manifest paczki są domyślnie w ignorowanym local/mock-phone/. Nie wolno ich commitować ani udostępniać: zawierają testowy token i lokalne ścieżki. send --resume zachowuje batchId/fileId/albumId, wykrywa zmianę źródła i używa offset magazynu. drop-after zamyka socket w trakcie nieukończonego PUT; plik i paczka pozostają niezatwierdzone.

Pokrycie PR-TEST-1: 22 testy, w tym rzeczywiste uruchomienia wszystkich poleceń CLI przeciw serwerowi P2, wielokawałkowy transfer, przerwanie i wznowienie po restarcie serwera, 409, deduplikacja, błędy certyfikatu/parowania/autoryzacji/magazynu, odmowa nieprawidłowego potwierdzenia i ochrona tokenów. PR-TLS-2 oraz PR-WERSJA-1 mają kontrole klienta; kontrole wersji i granic odpowiedzi są w testach parsera. Dane są syntetyczne, z tools/demo-media/fixtures. Testowy Storage nie zastępuje zapisu R1–R3 ani zestawu zgodności P5. cargo test --workspace w istniejącym CI obejmuje te testy na Windows i Linuksie.

## Narzędzie mock-ciemnia od P4

PR-TEST-2: serwer HTTPS z ciemnia-core uruchamiany bez UI Windows, z przełącznikami fail, drop-after, wrong-hash, free-bytes i slow. Instrukcje parowania, emulatora, sieci i stdin są w [tools/mock-ciemnia/README.md](../tools/mock-ciemnia/README.md); decyzja D-125 opisuje izolację funkcją Cargo test-faults oraz granice symulacji. Samodzielny build Ciemni nie włącza funkcji testowej.

Symulowany Storage przechowuje do 64 MiB danych i ograniczone metadane w pamięci, liczy SHA-256 przy zapisie, zwraca odbiory dopiero po zgodności skrótu i długości. Restart resetuje magazyn. Certyfikat i urządzenie testowe są trwałe w ignorowanym local/mock-ciemnia/secrets.json, bez DPAPI; URI jest w pairing.json i znika po parowaniu. Te dane nie są stanem instalacji właściciela.

Pokrycie PR-TEST-2: 21 testów parsera, tożsamości, HTTPS i rzeczywistej binarki. Sprawdzają wszystkie przełączniki, HTTP i klasy błędów, zachowanie autoryzacji, dokładny prefiks przed zerwaniem TLS (także między plikami i przy progu 0), wznowienie w tej samej instancji, odmowę potwierdzenia przy E-F2, status i granicę zapasu 1 GiB, asynchroniczne opóźnienie bez blokowania poleceń, błędy stanu i brak tokenów na stdout. Współpraca z kodem klienta mock-phone obejmuje wielokawałkowy transfer, query, deduplikację, kopię, rename, konflikt i throughput. Dane pochodzą z tools/demo-media/fixtures; istniejące CI uruchamia testy workspace na Windows i Linuksie.

PR-TLS-1 i PR-TLS-3–5 mają dodatkowe sprawdzenia trwałości tożsamości i urządzenia po restarcie, odmowy regeneracji uszkodzonego stanu i pierwszeństwa autoryzacji przed awarią. PR-OGOLNE-5 ma sprawdzenie znacznika UTC z dokładnie trzema cyframi milisekund. Testy rdzenia pozostają źródłem pokrycia granic transportu. Zgodność pełnego magazynu, typów i restartu danych transferu pozostaje w P5/R1–R3. Polecenie: cargo test -q --locked -p mock-ciemnia.

## Zestaw zgodności od P5

Mapa wszystkich scenariuszy PR-TEST-3, polecenie i warunki odblokowania testu restartu są w [TESTY-PROTOKOLU.md](TESTY-PROTOKOLU.md). Zestaw wykonuje rzeczywiste połączenia TLS między kodem mock-phone i mock-ciemnia; osobny krok CI na Windows i Linuksie obejmuje również dotychczasowe testy mock-ciemnia. R1 odblokował odrzucanie typu. Pełny Storage zostanie podłączony do wspólnej Fixture w R2–R3, wtedy wszystkie scenariusze muszą przechodzić bez pominięć.

## Strażnik plików od R1

`ciemnia-core::file_guard` zawiera ALLOWED_TYPES, FileGuard, SignatureGuard i oczyszczanie nazw plików/albumów. Nazwy przechodzą NFC, ograniczenie do ostatniego segmentu, usunięcie sterowania i niedozwolonych znaków oraz obsługę nazw zarezerwowanych i limitów. FileGuard sprawdza rozszerzenie/MIME przed Storage; SignatureGuard otrzymuje bajty przy zapisie i musi zakończyć się sukcesem przed potwierdzeniem. Odtworzenie po restarcie wymaga ponownego przepuszczenia istniejącego prefiksu .part przez parser w R2.

Parser nie buforuje całego nagłówka ani pliku. ftyp obsługuje marki główne i zgodne w granicach boxu, a EBML rozróżnia DocType matroska/webm. Serwer emituje osobne zdarzenie podwójnego rozszerzenia, bez surowych nazw. MemoryStorage używa tego API także dla ścieżek i nie dopuszcza obejścia typu przez deduplikację/kopię; pozostaje magazynem w pamięci. Decyzje D-127/D-128 i [mapa CI-STRAZ](TESTY-STRAZNIKA.md) opisują testy oraz dalszy zakres R2–R3.

## Zapis na dysku od R2

`ciemnia-core::storage` udostępnia DiskStorage, AlbumFolders, DiskOps i DuplicateStrategy. WindowsDisk jest w `desktop/ciemnia/src/disk.rs`; wywołuje Win32 bez dodawania zależności rdzenia. Pliki .part i metadane leżą w ukrytym .ciemnia/tmp w folderze zapisu. Katalog danych otrzymuje albums.json, batches.json, storage-roots.json i receipts.jsonl; adapter konfiguracji wskaże docelowy katalog w R5.

Deklaracja zapamiętuje folder docelowy; zmiana ustawień nie przenosi rozpoczętych plików. Po restarcie odtwarzamy skrót i strażnika z prefiksu. Zatwierdzenie zapisuje zamiar przed przeniesieniem, wymusza dane na nośniku, rozwiązuje konflikt bez nadpisywania, ustawia daty i utrwala odbiór. Kopie oraz twarde dowiązania korzystają z tej samej ścieżki. Opis kompromisów jest w D-129–D-131, a mapa testów w [TESTY-ZAPISU.md](TESTY-ZAPISU.md).

R2 udostępnia trwały magazyn i testy z mock-phone/HTTPS; zwykły mock-ciemnia nadal celowo symuluje awarie w pamięci. Uruchomienie serwera w aplikacji Windows pozostaje w kolejnych etapach R.

## Odbiory i albumy od R3

DiskStorage trzyma jedynie binarne skróty i pozycje odbiorów w uporządkowanej tablicy; szczegóły odczytuje na żądanie z receipts.jsonl. Query sprawdza istnienie i rozmiar, zachowując historię znikniętych plików. Rename zapisuje album-rename.json, przenosi folder i atomowo przepisuje dziennik, mapę albumów oraz metadane rozpoczętych plików; restart dokańcza zamiar przed obsługą magazynu.

Wspólna Fixture w tools/mock-ciemnia/tests/conformance_support podłącza DiskStorage przez MockServer::start_with_storage. Wszystkie scenariusze PR-TEST-3 działają przez rzeczywisty TLS i zapis dyskowy, także po restarcie, bez pominięć. Decyzje D-132/D-133 i [mapa odbiorów](TESTY-ODBIOROW.md) opisują pamięć, obecność oraz granice awarii. Pełny pomiar zasobów procesu należy do R8 po integracji Windows.

## Wykrywanie i nasłuch od R4

`ciemnia-core::discovery` udostępnia Discovery, MdnsDiscovery, NoDiscovery i Advertisement. Serwer używa spawn_with_discovery, a Windows dostarcza nazwę komputera przez ciemnia::discovery::server_config. Ogłoszenie zawiera port rzeczywiście otwartego gniazda; powstaje tylko przy odbieraniu i sparowanym urządzeniu lub otwartym parowaniu. Wycofanie wysyła TTL 0 i kończy wątek mDNS. Biblioteka ma wyłączone okresowe sprawdzanie adresów; zdarzenia Windows należą do R4 · części 2/2.

ServerSnapshot.failure oraz ServerEvent::ListenerFailed rozróżniają brak portu i awarię mDNS, zachowując kontroler dostępny po błędzie. Odczyt stanu nie ponawia nasłuchu. Włączenie odbierania lub otwarcie parowania ponawia próbę. Port zamyka się przed oczekiwaniem na wycofanie; istniejące sockety kończą się najpóźniej po 2 s, z zachowaniem E-C1 trwającego transferu. Ikona, powiadomienia i złożenie aplikacji Windows pozostają w R5–R7. [Mapa testów wykrywania](TESTY-WYKRYWANIA.md) opisuje także te granice.

## Konfiguracja i dane od R5

Adapter zasobnika jest w desktop/ciemnia/src/tray: model pięciu stanów i limit podpowiedzi UTF-16 są przenośne, a natywny adapter Windows używa ukrytego okna, Shell_NotifyIconW i skrzynki ostatniego stanu z PostMessageW. Dziesięć ICO jest osadzonych jako zasoby 101–110; verify-icons.ps1 porównuje 67 ramek aplikacji i zasobnika z wynikami generatora. Teksty Ciemni mają własny desktop/ciemnia/resources/strings.xml, kompilowany do stałych Rust w OUT_DIR. Menu używa natywnych podmenu; kliknięcia trafiają do Runtime poza procedurą okna. Mapa wymagań: docs/TESTY-ZASOBNIKA.md.

Moduły config i data rdzenia zawierają ConfigStore, wartości domyślne oraz atomowy zapis. Moduł secrets implementuje SecretFiles i cechę SecretProtection. Windows dostarcza Dpapi oraz app_data::AppData/AppPaths; obie biblioteki nie wymagają uruchomienia serwera ani instalacji. D-138–D-140 opisują odzyskiwanie konfiguracji, publikację tożsamości i foldery systemowe. [Mapa danych](TESTY-DANYCH.md) wskazuje testy i pozostały odbiór UI.

Certyfikat DER i klucz zaszyfrowany DPAPI leżą w cert; kompletna para jest publikowana przeniesieniem cert.pending. device.json przechowuje tylko skrót tokenu; null oznacza brak urządzenia. AppData odczytuje dane z RoamingAppData, a lokalizację programu z LocalAppData. Konfiguracja używa rzeczywistego znanego folderu Obrazy. Informacje o odzyskaniu i OneDrive są przekazywane do powiadomień R6.

main.rs uruchamia runtime::Runtime z AppData, ManagedStorage, ServerHandle, MdnsDiscovery i NetworkEvents. Główny wątek pompuje GetMessage; kanał scala zdarzenia i aktualizuje ikonę tylko po zmianie stanu. Polecenia ustawień/parowania/zapomnienia używają PendingResponse. ManagedStorage stosuje ustawienia i zapisuje TOML na wątku sieciowym; DiskStorage odtwarza liczniki otwartych paczek z trwałych odbiorów. platform zawiera selektor IFileOpenDialog, HKCU Run, otwieranie znanych folderów i przewijane okno tekstowe. Powiadomienia obsługuje R6, a instalacja, pełny dziennik i cykl życia należą do R7.

## Okno parowania od R6

`pairing::PairingWindow` jest natywnym, niemodalnym oknem na wątku UI. qrcodegen koduje istniejący URI; GDI rysuje całkowite moduły z białym marginesem. Mica i pasek tytułu korzystają z DWM, tekst z AppsUseLightTheme; DPI aktualizuje fonty, ikonę i geometrię. Mały ekran otrzymuje przewijanie, a Tab odsłania kontrolkę. Timer działa wyłącznie do zniszczenia okna i korzysta z terminu sesji serwera. Anulowanie wraca do Runtime przez komunikat, a polecenie do serwera pozostaje nieblokujące. Debug URI wymaga jawnego przełącznika i kompilacji debug. Decyzje D-150–D-152 i [mapa parowania](TESTY-PAROWANIA.md) opisują testy, ograniczenia DWM i odbiór właściciela.

## Powiadomienia od R6

notifications zawiera polskie podsumowania, tryby i akcje kliknięć; Events zachowuje komunikaty obok scalonego postępu. Zasobnik używa NIF_INFO, ikony aplikacji oraz jednej aktywnej akcji, zwalnianej przez zdarzenia powłoki. Oczekujące komunikaty mają ograniczone kolejki, bez okresowego odpytywania. BatchFinished pochodzi z trwałego dziennika; batch-rejections.json zachowuje odrzucenia deklaracji i wynik błędu po anulowaniu pliku. welcome.sent oznacza przyjęte powitanie, niezależnie od konfiguracji. Szczegóły i lista odbioru są w docs/TESTY-POWIADOMIEN.md (D-154–D-158).

## Instalacja i jedna instancja od R7

lifecycle zawiera bootstrap, porównanie osadzonej wersji PE, muteksy i ukryte okno sterowania. Instalacja publikuje zsynchronizowaną kopię w LocalAppData, rejestruje HKCU Run i uruchamia skopiowany EXE; aktualizacja zachowuje dane w RoamingAppData i dotychczasowy autostart. PrepareUpdate działa na wątku sieciowym i odmawia przy aktywnej wysyłce, a w bezczynności zamyka nasłuch. Aktualizator czeka na uchwyt procesu lub zdarzenie odmowy, bez odpytywania; Runtime odbiera wynik przez istniejącą skrzynkę. Błąd uruchomienia przywraca poprzednią binarkę. Szczegóły oraz izolacja natywnych testów są w docs/TESTY-CYKLU-ZYCIA.md (D-162–D-167).

WM_QUERYENDSESSION potwierdza zgodę, WM_ENDSESSION/TRUE synchronicznie zatrzymuje sieć i usuwa ikonę; FALSE zachowuje proces. --uninstall kończy odbiornik i usuwa autostart, znane metadane tylko po osobnym potwierdzeniu; pliki odebrane i nieznane pozostają. Uruchomiony zainstalowany EXE sprząta ukryty systemowy PowerShell po końcu procesu, z dokładną listą plików, kontrolą ścieżek/muteksów i ograniczonym ponawianiem blokady. --version wypisuje wersje przed instalacją. event_log w rdzeniu zapisuje jawne bezpieczne pola do logs/ciemnia.log i rotuje do trzech plików po 1 MiB; Events przekazuje awarię zapisu do UI. Debug URI ma oddzielny pairing-debug.txt; akcja zasobnika otwiera folder logs.

## Sesja zapisu od R10

DiskStorage zachowuje najwyżej dwie sesje zapisu między PUT tego samego pliku: uchwyt append, pracownika, przyrostowy SHA-256 oraz trzy bufory 1 MiB. end_chunk jest barierą po zapisie i SHA-256; close_session/close_sessions opróżniają zapis, kończą pracownika i zwalniają uchwyt. ManagedStorage przekazuje te wewnętrzne hooki. begin_chunk utrzymanej sesji sprawdza stan/offset bez otwierania pliku; trzeci plik wypiera bezczynną sesję o najmniejszym fileId, bez timerów (D-187/D-188).

Serwer przypisuje plik ostatniemu połączeniu rozpoczynającemu poprawny PUT. Koniec połączenia zamyka tylko nadal należące do niego sesje; przejęcie przez nowe połączenie chroni jego zapis przed zamknięciem starszego. Przerwany PUT i błędy zamykają sesję, a pauza, utrata nasłuchu i koniec serwera zamykają wszystkie. Commit zamyka sesję przed sync_all; cancel, zmiana folderu zapisu i rename także zwalniają uchwyty. Mapa testów i diagnostyka są w docs/TESTY-ZASOBOW.md; protokół nie został zmieniony.
