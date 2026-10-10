# Testy wykrywania i nasłuchu

Etap R4 · część 1/2, decyzje D-134 i D-135. Protokół pozostaje w wersji 1. Testy multicastu używają wyłącznie pętli zwrotnej i losowego portu UDP; testy HTTPS korzystają z syntetycznego urządzenia i sekretów w pamięci. Test nazwy Windows nie zapisuje ani nie wypisuje nazwy komputera właściciela.

## Pokrycie wymagań

| Wymaganie | Kontrola |
|---|---|
| PR-WYKRYWANIE-1 i PR-WYKRYWANIE-2 | records_match_protocol_and_include_all_private_ipv4_addresses sprawdza typ usługi, nazwę instancji, SRV, dokładnie dwa pola TXT oraz identyfikator certyfikatu. multicast_resolves_records_and_goodbye_removes_service_before_ttl_expires odczytuje te rekordy przez rzeczywisty multicast. native_computer_name_configures_ipv4_default_port_and_two_uploads sprawdza GetComputerNameW i konfigurację Windows. |
| PR-WYKRYWANIE-3, CI-SERWER-2 i CI-SERWER-4 | advertisement_follows_receiving_pairing_and_forgetting_conditions sprawdza wyłączone odbieranie, brak urządzenia, otwarcie/zamknięcie parowania, sparowanie, wyłączenie/włączenie odbierania i zapomnienie urządzenia. pairing_cancellation_by_http_and_server_shutdown_withdraw_advertisement sprawdza DELETE przez HTTPS oraz zakończenie serwera; fifth_invalid_pairing_token_withdraws_advertisement sprawdza piątą złą próbę. pairing_expiration_withdraws_advertisement_without_polling sprawdza wygaśnięcie, z krótkim terminem wyłącznie pod test-faults. |
| CI-SERWER-4: adresy i TTL 0 | Filtr obejmuje wszystkie trzy zakresy prywatne IPv4 i link-local; odrzuca publiczne, pętlę zwrotną, adres nieokreślony i rozgłoszeniowy, usuwa powtórzenia. if-addrs wybiera tylko aktywne interfejsy; daemon włącza wyłącznie ich IPv4. Rzeczywisty odbiornik wykrywa zniknięcie w ciągu 4 s, przy normalnym TTL co najmniej 120 s, co potwierdza pakiet pożegnalny. Po wycofaniu kończy się również wątek biblioteki. |
| CI-SERWER-3, PR-OGOLNE-10 | paired_restart_listens_on_ipv4_wildcard_and_publishes_actual_port sprawdza nasłuch na wszystkich IPv4. Istniejące testy server sprawdzają prywatne IPv4, loopback testowy, odrzucenie IPv6/publicznych oraz najwyżej dwie równoległe wysyłki. |
| PR-WYKRYWANIE-6 i CI-SERWER-6 | listener_skips_busy_port_and_reports_exhausted_port_range zajmuje 20 kolejnych portów: nie powstaje ogłoszenie, snapshot ma PortUnavailable i kanał dostaje pojedyncze ListenerFailed. Po zwolnieniu 19 portów kolejna próba wybiera i ogłasza rzeczywisty port. paired_startup_port_failure_keeps_controller_alive_and_state_readable sprawdza błąd startu sparowanej instancji oraz ponowienie po akcji użytkownika. |
| CI-SERWER-4 i CI-SERWER-6: awarie mDNS | advertisement_failure_closes_port_persists_error_and_allows_explicit_retry sprawdza błąd publikacji. asynchronous_daemon_failure_withdraws_and_closes_listener sprawdza błąd wątku biblioteki, withdrawal_failure_does_not_leave_tcp_port_open sprawdza błąd wycofania. Stan pozostaje dostępny, a odczyt snapshot nie otwiera portu i nie powtarza zdarzenia błędu. Ikona oraz powiadomienie podlegają odbiorowi kategorii R po R5/R6. |
| PR-TRANSFER-6 | Istniejące testy server i conformance sprawdzają E-C1, przerwanie trwającej treści i szybkie wyłączenie/włączenie. disabling_receiving_closes_idle_keep_alive_connection_within_two_seconds sprawdza również zamknięcie bezczynnego TLS po 2 s; tolerancja pomiaru testu wynosi 300 ms. |
| CI-ARCH-1 do CI-ARCH-3, D-072 | Rdzeń nie wywołuje Win32. Discovery działa w istniejącym wątku sieciowym, mDNS w jednym wątku biblioteki; jego błędy są oczekiwane asynchronicznie. Rzeczywisty test sprawdza set_ip_check_interval(0). Powiadomienia kanału nadal budzą UI przez callback, bez blokowania pętli Win32. |
| CI-SERWER-5 | Reguły zapory nie są modyfikowane. Powiadomienie powitalne powstanie w R6 · część 2/2; odbiór jest na liście R w LOOP-1.md: „Okno zapory Windows: zezwól w sieciach prywatnych”. |
| CI-ZYCIE-7 | Reakcja na WM_POWERBROADCAST i NotifyIpInterfaceChange pozostaje w R4 · część 2/2; okresowe sprawdzanie adresów jest już wyłączone. |
| PR-WYKRYWANIE-4, PR-WYKRYWANIE-5 i PR-WYKRYWANIE-7 | Zachowanie Kliszy należy do T1/T3: wybór zgodnego id, kolejność adresów i warunki wykrywania. Ciemnia dostarcza id zgodne z certyfikatem oraz rzeczywisty port, sprawdzane powyżej. |

## Uruchomienie

```text
cargo test -q --locked -p ciemnia-core --lib discovery
cargo test -q --locked -p ciemnia-core --test server --features test-faults
cargo test -q --locked -p ciemnia --test discovery
cargo test -q --locked --workspace
```

Serwer z ogłoszeniami uruchamia ServerHandle::spawn_with_discovery z MdnsDiscovery::default(); konfigurację Windows dostarcza ciemnia::discovery::server_config. Dotychczasowe ServerHandle::spawn w narzędziach używa NoDiscovery i nie rozgłasza testowych instancji w sieci właściciela. Powiązanie z konfiguracją, oknem parowania, zasobnikiem i uruchomieniem procesu zostanie złożone w R5–R7 wraz z ich adapterami; w tej części nie powstaje nowe UI.
