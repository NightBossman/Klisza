# Klisza i Ciemnia

**Klisza** to powstająca galeria na Androida, pisana w Kotlinie i Jetpack Compose. **Ciemnia** to jej odbiornik na Windows, pisany w Rust.

## Stan prac

Wersja początkowa: **0.0.0**. Powstał szkielet Kliszy z pustym ekranem Compose i lokalnym podpisywaniem APK. Funkcje galerii i Ciemnia są jeszcze przed nami.

Aktualny etap, zadania właściciela i przekazanie między sesjami są w [STATUS.md](STATUS.md). Kolejność prac określa [plan pętli 1](docs/plans/LOOP-1.md).

## Struktura

- `docs/` — specyfikacje, decyzje, słownik i plany.
- `assets/` — wzorce ikon i grafiki projektu.
- `android/` — moduły Kliszy, testy i generator Baseline Profile.
- `desktop/` — planowane komponenty Ciemni, od etapu A3.
- `tools/` — planowane narzędzia projektu, od etapu A3.

Szczegóły i dozwolone zależności opisuje [struktura repozytorium](docs/struktura.md).

## Dokumentacja

- [Instrukcje pracy](AGENTS.md)
- [Słownik](docs/SLOWNIK.md)
- [Decyzje](docs/DECISIONS.md)
- [Specyfikacja Kliszy](docs/SPEC-KLISZA.md)
- [Specyfikacja Ciemni](docs/SPEC-CIEMNIA.md)
- [Protokół Klisza ↔ Ciemnia](docs/PROTOCOL.md)
- [Wygląd i język interfejsu](docs/DESIGN.md)
- [Historia zmian](CHANGELOG.md)

## Praca z repozytorium

Po sklonowaniu repozytorium należy włączyć kontrolę przed commitami:

```sh
git config core.hooksPath .githooks
```

Hook uruchamia `cargo run -q -p repo-guard`. Do wdrożenia strażnika w A4 obowiązuje przejściowa kontrola długości `STATUS.md`, nazw plików z sekretami i zmian przygotowanych do commita. Nie zastępuje ona pełnego strażnika z A4.

Pełna instrukcja instalacji aplikacji powstanie w kategorii W na podstawie działającego wydania.
