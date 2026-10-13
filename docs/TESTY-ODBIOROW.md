# Testy dziennika odbiorów i albumów

Etapy R3 i R10, decyzje D-132, D-133, D-190 i D-191; protokół pozostaje w wersji 1. Dane są syntetyczne, z tools/demo-media. Zestawy używają własnych katalogów tymczasowych, bez instalacji i zdjęć właściciela.

## Pokrycie wymagań

| Wymaganie | Kontrola |
|---|---|
| CI-ODBIORY-1 | Testy disk_storage utrwalają i ponownie otwierają JSONL; istniejące testy sprawdzają urwaną ostatnią linię i odmowę otwarcia uszkodzonego pełnego wpisu. |
| CI-ODBIORY-2 | hundred_thousand_entries_keep_only_eight_bytes_per_entry zapisuje 100 000 pełnych odbiorów; indeks ma 800 000 bajtów i trafia do wpisów początku, środka oraz końca. Pierwszy append rezerwuje najwyżej 1024 dodatkowe pozycje. compressed_index_filters_colliding_keys_by_the_full_sha256 sprawdza kolizje, ponowienie, restart oraz strumieniowy odczyt końca dziennika bez pasującej pozycji indeksu. compact_offsets_keep_the_last_u32_and_scan_every_later_entry sprawdza granicę 4 294 967 295 B i zachowanie wszystkich późniejszych wpisów (D-191). Szczegóły, nazwy i ścieżki nie pozostają w indeksie. Cały proces z UI i 100 000 wpisów podlega pomiarowi D-072 w R10. |
| CI-ODBIORY-3, PROTOCOL 7.5 | query_keeps_history_after_deletion_and_does_not_hash_present_files: rozmiar zgodny mimo zmiany bajtów daje present=true, błędny rozmiar lub usunięcie daje false; historia i ścieżka przetrwają restart. indexed_query_returns_unique_paths_and_any_remaining_copy sprawdza deduplikację ścieżek i choć jedną zachowaną kopię. query_enforces_hash_format_and_limit_and_preserves_request_order sprawdza limit 500, format i kolejność. |
| CI-ALBUMY-2, PROTOCOL 7.6 | rename_updates_history_copies_and_resumable_files_after_restart sprawdza pliki, dziennik, ponowne potwierdzenie, kopię z przemianowanego źródła oraz wznowienie rozpoczętego pliku w nowym folderze. rename_preserves_unrelated_prefixes_and_rejects_existing_or_reserved_folders sprawdza dokładny segment, oczyszczanie, powtórzenie, mapę i konflikty bez nadpisania. rename_unmapped_or_in_another_layout_does_nothing sprawdza NOT_MAPPED. |
| CI-ALBUMY-2: awarie | interrupted_rename_recovers_every_persistence_boundary symuluje 8 awarii: przed i po przeniesieniu folderu, zastąpieniu JSONL, mapy i metadanych rozpoczętego pliku. Restart zachowuje obecność i wznawia od 73 bajtów w nowym folderze. |
| CI-ALBUMY-2: Windows | native_directory_rename_preserves_contents_and_refuses_conflicts wykonuje rzeczywiste MoveFileExW, konflikt i zmianę wielkości liter. Pozostałe testy adaptera Windows nadal sprawdzają daty, kopię i dowiązanie. |
| PR-TEST-3, CI-SERWER-1, CI-TEST-2 | Wszystkie 21 testów conformance, w tym 14 scenariuszy PR-TEST-3, przechodzą na pełnym DiskStorage z mock-phone przez TLS 1.3, bez ignore. Mapa każdego scenariusza jest w TESTY-PROTOKOLU.md. |
| PR-TRANSFER-8 | failed_hash_survives_restart_in_batch_summary_and_can_be_retried sprawdza zachowanie F2 w finish po restarcie i poprawny odbiór po ponowieniu; conformance mismatched_hash sprawdza to również przez HTTPS. |
| CI-TEST-1, CI-TEST-3 | Testy rdzenia i adaptera Windows oraz pełny zestaw workspace, release, fmt/clippy, repo-guard, generatory i kontrole PE/rozmiaru. Istniejące CI uruchamia rdzeń i conformance na Windows oraz Linuksie. |

## Uruchomienie

```text
cargo test -q --locked -p ciemnia-core --test receipt_history
cargo test -q --locked -p ciemnia-core hundred_thousand_entries
cargo test -q --locked -p ciemnia --test disk
cargo test -q --locked -p mock-ciemnia --test conformance
```

W tym etapie nie powstaje nowe UI. Lista kontrolna zasobnika, okien i powiadomień z CI-TEST-4 pozostaje przy kategorii R w LOOP-1.md. Testy R3 korzystają z aktualnego folderu zapisu; stare lokalizacje zachowują swoją historię zgodnie z D-133.
