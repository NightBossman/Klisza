# Testy zasobnika Ciemni

Mapa wymagań R5 · części 2/3. Testy używają syntetycznych nazw i stanów; nie odczytują zdjęć ani nie zmieniają motywu właściciela. Próba rejestru tworzy odizolowany klucz HKCU Software/CiemniaTrayTest i usuwa go po teście. Restart Eksploratora jest symulowany komunikatem TaskbarCreated po usunięciu własnej ikony, bez kończenia procesu Eksploratora.

| Wymaganie | Pokrycie automatyczne | Odbiór lub dalsza integracja |
|---|---|---|
| CI-ZASOBNIK-1 — pięć stanów | Cztery testy status.rs sprawdzają stan gotowy, odbieranie, wstrzymanie, brak urządzenia, błędy folderu/portu/mDNS oraz pierwszeństwo warunków. Dziesięć identyfikatorów zasobów jest jednoznacznie przypisanych do pięciu stanów i dwóch motywów. | Podłączenie warunków serwera, magazynu i postępu do zasobnika w R5 · części 3/3. |
| CI-ZASOBNIK-1 — motyw paska | native_theme_reader_uses_system_theme_even_when_apps_theme_disagrees sprawdza rzeczywisty odczyt DWORD przy sprzecznych SystemUsesLightTheme i AppsUseLightTheme. setting_and_display_messages_reload_theme_and_dpi_without_a_timer wysyła komunikaty do prawdziwego, ukrytego okna najwyższego poziomu. | Odbiór przełączania motywu Windows z listy R po złożeniu procesu. |
| CI-ZASOBNIK-2 | Testy sprawdzają dokładne przykłady, postęp, kody C3/N4, limit 127 jednostek UTF-16, terminator, znaki spoza BMP, znaki łączące i usunięcie znaków sterujących. NIF_SHOWTIP zachowuje standardową podpowiedź przy wersji 4. | Teksty pochodzą z desktop/ciemnia/resources/strings.xml. |
| CI-ZASOBNIK-3, CI-ZASOBNIK-4 | Te akcje należą do R5 · części 3/3. | Menu, wybór folderu, kliknięcia i dwuklik pozostają do wykonania. |
| CI-ZASOBNIK-5 | explorer_restart_readds_latest_icon_and_sets_version_each_time sprawdza trzy odtworzenia z ostatnim stanem i ponownym NIM_SETVERSION. Próby braku powłoki, nieudanej modyfikacji i negocjacji wersji sprawdzają błąd oraz odzyskanie bez timera. native_shell_accepts_icon_updates_and_deletion_or_reports_missing_desktop używa Shell_NotifyIconW i Shell_NotifyIconGetRect. | Na komputerze z pulpitem test sprawdza rzeczywistą obecność, modyfikację, usunięcie i ponowne dodanie ikony. Przy braku pulpitu w CI sprawdza jawny błąd; testy komunikatów nadal są wykonywane. Rzeczywisty restart Eksploratora pozostaje pozycją listy R. |
| CI-ZASOBNIK-6 | README zawiera instrukcję przypięcia ikony z przepełnienia zasobnika Windows 11 i ścieżkę do ustawień. | Instrukcja obowiązuje po wdrożeniu działającego procesu; wydanie v0.2.0 nadal zawiera szkielet Ciemni. |
| DS-GRAFIKA-1, DS-GRAFIKA-2 | all_embedded_variants_load_at_every_generated_dpi_size ładuje wszystkie 60 wariantów rozmiaru przez LoadImageW i mierzy bitmapy. tools/verify-icons.ps1 porównuje bajty 67 ramek w PE z wynikami generatora: 7 ikony aplikacji i po 6 dla 10 ikon zasobnika. icon-gen --check chroni zgodność ze źródłowymi SVG. | Ocena wyglądu przy rzeczywistym skalowaniu i obu motywach po złożeniu procesu. |
| CI-ARCH-1–3, CI-ZASOBY-2 | Adapter jest w ciemnia, a model i napisy nie zależą od Win32. thousand_worker_updates_share_one_posted_message_and_use_the_latest_status wysyła 1000 stanów z wątku roboczego, pompuje jeden komunikat i sprawdza ostatni stan. drop_deletes_the_icon_window_and_invalidates_pending_senders sprawdza zamknięcie okna i BrokenPipe. | Zasobnik nie tworzy wątku ani timera; główna pętla komunikatów i integracja kanału serwera pozostają w R5 · części 3/3. |

Polecenia:

```text
cargo test -q --locked -p ciemnia
cargo test -q --locked --workspace
cargo build -q --locked --release
./tools/verify-icons.ps1
```

Testy natywne wymagają Windows. Model statusu pozostaje przenośny; Windows CI uruchamia testy ciemnia oraz rozszerzoną kontrolę PE w istniejącym workflow. Adapter jest w bibliotece ciemnia; main.rs pozostaje szkieletem do podłączenia menu i serwera w części 3/3. Build części 2/3 nie jest jeszcze działającym odbiornikiem dla właściciela.
