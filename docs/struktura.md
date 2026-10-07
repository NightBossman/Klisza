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
├── rust-toolchain.toml          przypięta wersja stabilna, cel x86_64-pc-windows-msvc
├── .github/workflows/
│   ├── ci.yml                   każdy push: buildy, testy, repo-guard, kontrole generatorów
│   └── release.yml              tag v*: podpisany APK, ciemnia.exe, GitHub Release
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
│   ├── icon-gen/                SVG → .ico i PNG (DS-GRAFIKA-1)
│   ├── lucide-gen/              SVG Lucide → ImageVector w Kotlinie (D-046)
│   ├── demo-media/              zestaw demonstracyjny do testów i zrzutów README (KL-TEST-4)
│   └── measure-ciemnia.ps1      pomiar zasobów Ciemni (CI-ZASOBY-5)
├── assets/                      wzorce graficzne (paczka 4), tylko do odczytu poza generatorami
│   ├── icons/                   ikony Kliszy, Ciemni, zasobnika, znak UI, podgląd
│   ├── lucide/                  przypięta wersja SVG Lucide i jej LICENSE (tworzy A6)
│   ├── social/                  obraz podglądu repozytorium
│   └── design-makieta.png
└── docs/
    ├── SLOWNIK.md  DECISIONS.md  PROTOCOL.md  SPEC-KLISZA.md  SPEC-CIEMNIA.md  DESIGN.md  struktura.md
    ├── plans/LOOP-1.md          plan pętli 1; kolejne pętle: LOOP-2.md itd.
    ├── plans/LOOP-1-RAPORT.md   raport zgodności na koniec pętli (W4)
    ├── backlog/                 notatki właściciela, nigdy do realizacji (D-015)
    └── img/                     zrzuty ekranu do README (z emulatora, D-104)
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
  - `benchmark` (release podpisany kluczem debug, z syntetycznym źródłem danych, KL-WYDAJNOSC-2).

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
- ikony Lucide w Kotlinie z `lucide-gen`;
- zrzuty w `docs/img/` z emulatora.

Pliki generowane mają w pierwszej linii komentarz „wygenerowane przez …, nie edytować”, który mieści się w limicie 3 linii (D-011).

## Poza repozytorium (nigdy w Gicie)

- **Keystore i hasła:** w `%USERPROFILE%\.klisza\` na komputerze właściciela i w GitHub Secrets (D-002).
- **Plik `keystore.properties`** z lokalnymi ścieżkami i hasłami.
- **`local.properties`, dzienniki, wyniki benchmarków z prawdziwej galerii, zrzuty z prawdziwego telefonu** (D-103).

## Środowisko pracy

- **Komputer właściciela:** Windows. Agent pracuje na nim z JDK zgodnym z wymaganiami Android Gradle Plugin, Android SDK z API 37, Rust w wersji stabilnej (MSVC) oraz `adb` i `gh` (GitHub CLI).
- **Telefon referencyjny** podłączony kablem USB, z opcjami debugowania MIUI (D-022), do instalacji, benchmarków i testów end-to-end.
- **CI:** `ubuntu-latest` (Android, `ciemnia-core`, narzędzia) i `windows-latest` (`ciemnia`, rozmiar pliku wykonywalnego).
