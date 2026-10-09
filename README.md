# Klisza i Ciemnia

**Klisza** to powstająca galeria na Androida, pisana w Kotlinie i Jetpack Compose. **Ciemnia** to jej odbiornik na Windows, pisany w Rust.

## Stan prac

Aktualna wersja: **0.2.0** ([wydanie](https://github.com/NightBossman/Klisza/releases/tag/v0.2.0)). Ukończono Fundament i Protokół. Klisza ma pusty ekran Compose i podpisany APK; funkcje galerii i transferu powstaną w kolejnych kategoriach.

Rdzeń Ciemni obsługuje TLS 1.3, parowanie i API protokołu. Narzędzia `mock-phone` i `mock-ciemnia` umożliwiają testowanie transferu na symulowanym magazynie, a zestaw zgodności działa w CI na Windows i Linuksie. Pełny zapis plików i interfejs odbiornika Windows powstaną w kategorii R; następny etap to R1 — strażnik plików.

Aktualny etap, zadania właściciela i przekazanie między sesjami są w [STATUS.md](STATUS.md). Kolejność prac określa [plan pętli 1](docs/plans/LOOP-1.md).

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
