# Klisza i Ciemnia

**Klisza** to powstająca galeria na Androida, pisana w Kotlinie i Jetpack Compose. **Ciemnia** to jej odbiornik na Windows, pisany w Rust.

## Stan prac

Aktualna wersja: **0.3.3** ([wydanie](https://github.com/NightBossman/Klisza/releases/tag/v0.3.3)). Ukończono Fundament, Protokół i Ciemnię (kategorie A, P i R); następna jest kategoria B, czyli dane Kliszy.

Ciemnia jest kompletnym odbiornikiem: instaluje się sama, działa w zasobniku, paruje telefon kodem QR, odbiera pliki przez TLS 1.3 z wznowieniem i deduplikacją, prowadzi dziennik odbiorów, ogłasza się w sieci przez mDNS i pokazuje powiadomienia. Klisza ma na razie pusty ekran Compose i podpisany APK. Galeria powstaje w kategoriach B–H, a wysyłanie do Ciemni w kategorii T. Do tego czasu transfer można sprawdzić narzędziem `mock-phone`.

Aktualny etap, zadania właściciela i przekazanie między sesjami są w [STATUS.md](STATUS.md). Kolejność prac określa [plan pętli 1](docs/plans/LOOP-1.md).

## Instalacja Ciemni

Ciemnia działa na Windows 10 22H2 i Windows 11 (x86_64) i nie wymaga instalowania Visual C++ Redistributable.

1. Pobierz `ciemnia.exe` z [wydania](https://github.com/NightBossman/Klisza/releases/tag/v0.3.3).
2. Uruchom plik z dowolnego miejsca, np. z folderu Pobrane. Ciemnia kopiuje się do `%LOCALAPPDATA%\Ciemnia\`, włącza autostart, uruchamia zainstalowaną kopię i wita się powiadomieniem.
3. Gdy Windows zapyta o zaporę, zezwól Ciemni na dostęp w sieciach prywatnych.
4. Pliki trafiają domyślnie do `Obrazy\Ciemnia`. Ustawienia, certyfikat, dziennik odbiorów i logi są w `%APPDATA%\Ciemnia\`.

Aktualizacja polega na uruchomieniu nowszego `ciemnia.exe`. Gdy trwa odbieranie, Ciemnia prosi o ponowienie aktualizacji po jego zakończeniu. Polecenie `ciemnia.exe --uninstall` usuwa autostart i program; dane w `%APPDATA%\Ciemnia\` usuwa dopiero po osobnym potwierdzeniu, a odebranych plików nie usuwa nigdy. `ciemnia.exe --version` wypisuje wersję aplikacji i protokołu.

## Ikona Ciemni w Windows

Windows 11 domyślnie ukrywa nowe ikony w obszarze przepełnienia zasobnika. Po uruchomieniu Ciemni kliknij strzałkę obok zegara i przeciągnij jej ikonę na pasek zadań. Możesz też otworzyć **Ustawienia → Personalizacja → Pasek zadań → Inne ikony zasobnika systemowego** i włączyć Ciemnię; nazwy sekcji zależą od wersji Windows. Szczegóły opisuje [pomoc Microsoft](https://support.microsoft.com/pl-pl/windows/experience/personalization/customize-the-taskbar-in-windows).

Prawy przycisk od razu otwiera menu, a lewy otwiera je po upływie czasu dwukliku. Dwuklik otwiera folder zapisu w Eksploratorze. Menu pozwala włączyć lub wstrzymać odbieranie, sparować lub zapomnieć urządzenie, wybrać folder zapisu, układ podfolderów, tryb powiadomień, limit rozmiaru pliku i obsługę duplikatów oraz przełączyć autostart. Wybór nowego folderu nie przenosi plików już odebranych ani rozpoczętych odbiorów.

„Sparuj nowe urządzenie…” otwiera okno z kodem parowania w postaci QR, ważnym przez 5 minut. „O programie Ciemnia” pokazuje wersję aplikacji, protokołu i licencje zależności, a „Otwórz dziennik zdarzeń” otwiera folder logów.

## Struktura

- `docs/` — specyfikacje, decyzje, słownik, plany i mapy testów.
- `assets/` — wzorce ikon i grafiki projektu.
- `android/` — moduły Kliszy, testy i generator Baseline Profile.
- `desktop/` — rdzeń niezależny od Win32 i plik wykonywalny Ciemni.
- `tools/` — generatory ikon, strażnik repozytorium, kontrole buildów oraz narzędzia do testowania protokołu i transferu.

Szczegóły i dozwolone zależności opisuje [struktura repozytorium](docs/struktura.md).

## Dokumentacja

- [Instrukcje pracy](AGENTS.md)
- [Słownik](docs/SLOWNIK.md)
- [Decyzje](docs/DECISIONS.md)
- [Specyfikacja Kliszy](docs/SPEC-KLISZA.md)
- [Specyfikacja Ciemni](docs/SPEC-CIEMNIA.md)
- [Protokół Klisza ↔ Ciemnia](docs/PROTOCOL.md)
- [Testy zgodności protokołu](docs/TESTY-PROTOKOLU.md)
- [Wygląd i język interfejsu](docs/DESIGN.md)
- [Historia zmian](CHANGELOG.md)

## Praca z repozytorium

Po sklonowaniu repozytorium należy włączyć kontrolę przed commitami:

```sh
git config core.hooksPath .githooks
```

Hook uruchamia repo-guard w trybie --staged: sprawdza komentarze, długość STATUS.md i zakazane pliki w indeksie Gita. Generatory Lucide i ICO mają tryb --check, wykonywany także w CI.

Pełna instrukcja instalacji obu aplikacji powstanie w kategorii W, gdy Klisza będzie wysyłać pliki do Ciemni.
