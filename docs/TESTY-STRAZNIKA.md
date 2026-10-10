# Testy strażnika plików

Strażnik R1 jest w `ciemnia-core::file_guard`. FileGuard sprawdza deklarację i zwraca oczyszczoną nazwę. SignatureGuard otrzymuje kolejne bajty, a finish potwierdza kompletną sygnaturę. Typy, MIME, rozszerzenia i marki pochodzą z PROTOCOL 8; parser nie dekoduje mediów. Szczegóły wyborów: D-127 i D-128.

## Pokrycie CI-STRAZ-1 do CI-STRAZ-6

| Wymaganie | Dowód |
|---|---|
| CI-STRAZ-1 | file_guard_names: all_extensions_and_mimes_must_agree oraz allowed_types_match_protocol_table; file_guard_signature: every_signature_works_across_all_chunk_boundaries, mismatched_truncated_and_disguised_executable_signatures_are_rejected, ftyp_accepts_every_known_major_or_compatible_brand; HTTPS: all_guarded_types_are_received_over_https i dedup_and_local_copy_cannot_bypass_content_type. |
| CI-STRAZ-2 | file_guard_names: paths_reserved_empty_and_trailing_names_are_safe, unicode_nfc_polish_letters_and_direction_controls, file_and_album_limits_preserve_extensions_and_utf16_boundaries. HTTPS: receipts_use_safe_file_and_album_names sprawdza rzeczywistą ścieżkę w potwierdzeniu. |
| CI-STRAZ-3 | file_and_album_limits_preserve_extensions_and_utf16_boundaries sprawdza limit 100, Unicode, ścieżki, puste i zarezerwowane nazwy albumów. receipts_use_safe_file_and_album_names sprawdza pierwsze przypisanie i zmianę nazwy przez HTTPS. |
| CI-STRAZ-4 | all_extensions_and_mimes_must_agree oraz file_metadata_is_guarded_before_storage_and_double_extensions_have_separate_events: a.jpg.exe → E-F3, foto.exe.jpg → przyjęcie i osobne zdarzenie; mismatched_truncated_and_disguised_executable_signatures_are_rejected: dopuszczona nazwa nadal wymaga zawartości JPEG. Zdarzenie zawiera tylko fileId i wynik; mock-ciemnia zapisuje je na stderr. |
| CI-STRAZ-5 | Strażnik operuje wyłącznie na nazwach i bajtach, bez API uruchamiania plików. R1 nie wprowadza otwierania mediów. Pozycja na liście właściciela R w LOOP-1: „Otwórz folder odebranych” otwiera tylko folder w Eksploratorze. Adapter UI i ten odbiór powstaną w R5. |
| CI-STRAZ-6 | W testach nazw są wszystkie przypadki ze specyfikacji, w tym 300 znaków, CON/con, U+202E i polskie litery. executable_payload z demo-media to syntetyczne MZ, bez programu. ebml_doc_type_distinguishes_mkv_and_webm rozróżnia wspólną sygnaturę; ftyp_accepts_every_known_major_or_compatible_brand przyjmuje nieznaną markę główną ze znaną zgodną. |

## Granice i odmowa odbioru

ftyp_checks_boundaries_extended_sizes_and_does_not_scan_payload sprawdza rozmiary 32/64-bitowe, błędne długości, ucięcie i markę poza boxem. EBML sprawdza rzeczywisty DocType, brak lub powtórzenie tego elementu, nieznane długości i zerowe dopełnienie. large_headers_and_eight_byte_ebml_sizes_stream_without_a_size_limit sprawdza także nagłówek ftyp ponad 64 KiB oraz VINT długości 8 bajtów. Parser przechowuje najwyżej 24 bajty prefiksu, 4 bajty marki albo 12 bajtów nagłówka elementu, niezależnie od długości kontenera.

Odrzucona sygnatura daje E-F3 (HTTP 415, klasa PERMANENT). Test incomplete_signature_has_no_receipt_and_failure_is_permanent sprawdza także odrzucenie niepełnej sygnatury przy zatwierdzeniu, kolejne próby zapisu i zatwierdzenia, brak odbioru w query oraz błąd w podsumowaniu paczki. Scenariusz rejected_type_including_renamed_executable z P5 przechodzi od R1 i nie ma już ignore.

Dane testowe pochodzą z `tools/demo-media/fixtures`: guard_payload.rs, protocol_payload.rs i executable_payload.rs. Są to syntetyczne nagłówki i bajty transportu, nie zdjęcia właściciela ani materiały do wizualnego odbioru.

## Uruchamianie i dalszy zakres

```powershell
cargo test -q --locked -p ciemnia-core
cargo test -q --locked -p mock-ciemnia
```

Istniejące CI uruchamia te testy na Windows i Linuksie. MemoryStorage korzysta ze strażnika przy przyjmowaniu danych i przed potwierdzeniem; metadane żądania pozostają niezmienione dla wznowień. Trwały zapis .part, odtworzenie parsera przy restarcie, układy, kolizje nazw na dysku i dziennik odbiorów należą do R2–R3. Ostatni oczekujący scenariusz zgodności to restart magazynu; mapa jest w TESTY-PROTOKOLU.md.
