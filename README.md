# Klisza i Ciemnia

**Klisza** to powstająca galeria na Androida, pisana w Kotlinie i Jetpack Compose. **Ciemnia** to jej odbiornik na Windows, pisany w Rust.

## Stan prac

Aktualna wersja: **0.2.0** ([wydanie](https://github.com/NightBossman/Klisza/releases/tag/v0.2.0)). Ukończono Fundament i Protokół. Klisza ma pusty ekran Compose i podpisany APK; funkcje galerii i transferu powstaną w kolejnych kategoriach.

Rdzeń Ciemni obsługuje TLS 1.3, parowanie, pełny zapis plików, wznowienie, dziennik odbiorów i wykrywanie w sieci. Narzędzia `mock-phone` i `mock-ciemnia` oraz zestaw zgodności działają w CI na Windows i Linuksie. Powstaje interfejs odbiornika Windows: gotowe są konfiguracja, ochrona sekretów i adapter ikony w zasobniku; menu i połączenie tych elementów w działający proces należą do R5 · części 3/3. Wydanie v0.2.0 zawiera jeszcze szkielet odbiornika.

Aktualny etap, zadania właściciela i przekazanie między sesjami są w [STATUS.md](STATUS.md). Kolejność prac określa [plan pętli 1](docs/plans/LOOP-1.md).

## Ikona Ciemni w Windows

Windows 11 domyślnie ukrywa nowe ikony w obszarze przepełnienia zasobnika. Po uruchomieniu gotowej Ciemni kliknij strzałkę obok zegara i przeciągnij jej ikonę na pasek zadań. Możesz też otworzyć **Ustawienia → Personalizacja → Pasek zadań → Inne ikony zasobnika systemowego** i włączyć Ciemnię; nazwy sekcji zależą od wersji Windows. Szczegóły opisuje [pomoc Microsoft](https://support.microsoft.com/pl-pl/windows/experience/personalization/customize-the-taskbar-in-windows).

## Struktura

- `docs/` — specyfikacje, decyzje, słownik i plany.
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

Pełna instrukcja instalacji aplikacji powstanie w kategorii W na podstawie działającego wydania.
