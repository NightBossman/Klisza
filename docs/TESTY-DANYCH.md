# Konfiguracja i dane Ciemni — mapa weryfikacji

R5 · część 1/3 oraz integracja części 3/3. Decyzje D-138–D-140 i D-145–D-147. Testy używają syntetycznych danych i odrębnych katalogów tymczasowych; nie zapisują niczego w instalacji właściciela. Odczyt znanych folderów i kont OneDrive jest tylko do odczytu, a ścieżki nie są wypisywane ani utrwalane w repozytorium.

Wynik (2026-10-10): 232 testy Rust przeszły bez pominięć, w tym 9 konfiguracji, 7 sekretów i 6 nowych kontroli natywnych Windows. Build release, fmt/clippy, strażnik repozytorium, generatory i kontrole gotowego PE/ikon/rozmiaru przeszły. Po rozszerzeniu porównywania ścieżek o `/`, końcowy separator i UNC powtórzono testy zmienionych modułów oraz pełny zestaw workspace z tym samym wynikiem.

| Wymaganie | Dowód | Dalszy zakres |
|---|---|---|
| CI-DANE-1 | AppPaths pobiera LocalAppData i RoamingAppData z Win32; SecretFiles zapisuje cert/certificate.der, cert/private-key.dpapi, device.json i tworzy logs. Natywny test potwierdza DPAPI, brak jawnego klucza na dysku i stałą tożsamość po restarcie. Testy sekretów sprawdzają wymianę i zapomnienie urządzenia oraz brak deviceToken w JSON. Odbiory i mapa albumów mają testy R2–R3. | Kopiowanie pliku programu do LocalAppData w R7; zapis dziennika zdarzeń w R7. |
| CI-DANE-2 | ConfigStore i SecretFiles zapisują plik .new, wykonują sync_all i używają DiskOps::move_file. Testy sprawdzają awarie przed i po zastąpieniu konfiguracji, stary plik .new, nieudaną wymianę urządzenia i sześć granic publikacji klucza/certyfikatu. WindowsDisk używa MoveFileExW z WRITE_THROUGH. Pozostałe dane mają mapy TESTY-ZAPISU.md i TESTY-ODBIOROW.md. | Dziennik zdarzeń i rotacja w R7; receipts.jsonl pozostaje dziennikiem dopisywanym z odzyskiwaniem niepełnej ostatniej linii z R2. |
| CI-DANE-3 | Dziewięć wariantów uszkodzonego TOML zachowuje dokładne bajty w config.toml.bak i przywraca wartości domyślne. Osobne kontrole obejmują nadmiarowy rozmiar, błędy odczytu i niemożność utworzenia kopii. AppData przekazuje ConfigRecovered; kolejny prawidłowy start nie powtarza zdarzenia. | Pokazanie powiadomienia w R6 · części 2/2; odbiór poniżej. |
| CI-DANE-4 | FOLDERID_Pictures jest pobierany przez SHGetKnownFolderPath i przekazywany do Config::defaults. Testy sprawdzają domyślny podfolder Ciemnia, rzeczywiste API Windows, przekazanie OneDriveSaveRoot oraz granice ścieżek i wielkość liter. Wykrywanie uwzględnia także UserFolder kont OneDrive w HKCU i zmienne środowiskowe. | Tekst ostrzeżenia w powiadomieniu powitalnym w R6 · części 2/2; odbiór poniżej. |
| CI-DANE-5 | Test first_start_persists_all_defaults_and_redirected_pictures sprawdza wszystkie sześć wartości oraz folder. Test ustawień sprawdza zapis i restart dla czterech układów, trzech trybów powiadomień, wyłączonego odbierania i twardych dowiązań. ManagedStorage i Runtime sprawdzają działający serwer, trwałość wyborów menu, cofnięcie po błędzie zapisu i lokalizację rozpoczętych plików. | Ustawienia są podłączone w R5; powiadomienia stosują wybrany tryb od R6. |
| PR-TLS-1, PR-TLS-3–5 | SecretStore nie regeneruje uszkodzonej ani niepełnej tożsamości; testy DPAPI odrzucają zmieniony szyfrogram i jawne dane. Po restarcie odcisk certyfikatu i chroniony klucz są identyczne. Zapisy urządzenia zawierają wyłącznie skrót tokenu. Runtime weryfikuje tożsamość przed odzyskiwaniem magazynu i pokazuje natywny komunikat po błędzie startu. | Pełny dziennik diagnostyczny w R7. |

Polecenia modułów:

```text
cargo test -q --locked -p ciemnia-core --test config --test secrets
cargo test -q --locked -p ciemnia
```

Pełny odbiór części: cargo test -q --locked --workspace, build release workspace, fmt, clippy, repo-guard, generatory, kontrola PE/ikon/rozmiaru. Testy rdzenia są przenośne i pozostają w istniejącym CI na Windows i Linuksie; testy natywne są warunkowe dla Windows.

Odbiór po wdrożeniu powiadomień R6:

- [ ] CI-DANE-3: po celowym uszkodzeniu konfiguracji testowej pojawia się powiadomienie o wartościach domyślnych, a config.toml.bak zachowuje uszkodzone dane.
- [ ] CI-DANE-4: przy Obrazach przekierowanych do OneDrive powiadomienie powitalne informuje o zapisie także do chmury i podpowiada zmianę folderu.

Nie należy wykonywać prób uszkodzenia na konfiguracji ani certyfikacie właściciela. Niepełne cert.pending blokuje start zgodnie z D-122/D-139; program zachowuje dane do diagnozy, zamiast zmieniać przypiętą tożsamość.
