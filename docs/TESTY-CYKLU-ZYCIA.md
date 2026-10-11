# Testy cyklu życia Ciemni

Mapa R7 · części 1/2, decyzje D-162 i D-163. Testy używają katalogów tymczasowych, własnych nazw obiektów Windows i osobnego klucza HKCU Software\CiemniaInstallTest. Nie instalują programu w katalogu właściciela i nie zmieniają jego autostartu. Odbierane media pochodzą z tools/demo-media.

Wynik (2026-10-11): R7 · część 1/2 ukończona. Wszystkie 319 testów Rust przeszło bez błędów i pominięć, w tym 19 testów lifecycle oraz regresja HTTPS. Debug/release Ciemni, fmt/clippy workspace, repo-guard, generatory, 9 kontroli PE i 67 ramek ikon przeszły; EXE ma 2349056 bajtów.

| Wymaganie | Pokrycie automatyczne | Odbiór właściciela |
|---|---|---|
| CI-ZYCIE-1 — instalacja i autostart | install/tests.rs sprawdza kopiowanie, synchronizację, publikację, włączenie autostartu i uruchamianie wyłącznie z katalogu instalacji. install/tests/native.rs uruchamia prawdziwy EXE, obserwuje zakończenie pierwszego procesu i gotowość skopiowanej instancji oraz odczytuje rzeczywisty, izolowany wpis HKCU. Błąd rejestru cofa pierwszą instalację, błąd startu usuwa także jej autostart. | Uruchom ciemnia.exe z Pobranych; sprawdź ikonę, powitanie i Uruchamiaj razem z Windowsem. Uruchom ponownie po restarcie komputera. |
| CI-ZYCIE-2 — aktualizacja | Testy sprawdzają starszą, równą i nowszą wersję, w tym porównanie 0.10 z 0.9. NativeHost odczytuje rzeczywisty VS_FIXEDFILEINFO; test przygotowuje starszą wersję tylko w kopii testowego EXE i aktualizuje uruchomiony proces. Nowa instancja zachowuje certyfikat, zaszyfrowany klucz DPAPI, welcome.sent i wyłączony autostart. Dodatkowy test zachowuje sparowane urządzenie, TOML, odbiory, mapę albumów i demonstracyjny plik. Błąd startu przywraca poprzednią binarkę. | Uruchom nowszy EXE podczas odbierania: komunikat o oczekiwaniu. Powtórz w bezczynności: nowa wersja działa, parowanie i ustawienia pozostają. Starszy EXE nie zmienia instalacji. |
| CI-ZYCIE-2 — odmowa i termin | Regresja HTTPS zatrzymuje wysyłkę po nagłówkach, oczekuje odmowy i następnie kończy ten sam transfer. Po odbiorze PrepareUpdate atomowo zamyka nasłuch. instance/tests/processes.rs sprawdza między procesami odmowę, timeout bez zakończenia odbiornika oraz oczekiwanie na zakończenie procesu nawet po wcześniejszym zwolnieniu muteksu. Test skraca sam termin; produkcyjny limit wynosi 10 s. | — |
| CI-ZYCIE-3 — jedna instancja | Natywny muteks wyklucza drugi wątek i drugi proces, przeżywa porzucenie właściciela i zwalnia się po zakończeniu procesu. Ukryte okno odbiera komunikat drugiego uruchomienia; Runtime kolejkuje powiadomienie z strings.xml. Blokada startu pozostaje zajęta do utworzenia okna, bez odpytywania. | Uruchom tę samą wersję ponownie: jeden odbiornik, dymek „Ciemnia już działa”. |
| CI-ZYCIE-4 — kolejność startu | Runtime otwiera konfigurację i tożsamość przed ManagedStorage. DiskStorage odczytuje indeks dziennika przed mapą albumów, następnie odtwarza magazyn i sprząta stare części; dopiero gotowy magazyn trafia do serwera. Istniejące testy konfiguracji, sekretów, storage i runtime obejmują uszkodzenie danych, odtwarzanie i restart. Natywny test uruchamia ten sam Runtime w osobnym procesie. | — |
| CI-ZYCIE-7 — wybudzenie i sieć | Ukończone w R4; mapa docs/TESTY-WYKRYWANIA.md. Instalacja nie dodaje wątku ani timera. | Po wybudzeniu i zmianie sieci sprawdź odbieranie; wcześniej wyłączone pozostaje wyłączone. |

Powitanie raz, przyjęcie przez powłokę i tryby powiadomień mają osobną mapę docs/TESTY-POWIADOMIEN.md. Test natywnej instalacji wymaga zwykłych uprawnień użytkownika do testowego klucza HKCU; piaskownica lokalna blokuje taki zapis przez skopiowany EXE, dlatego pełną walidację wykonuje się poza nią. Windows CI wykonuje te same testy bez pomijania. Testowe programy i klucze są sprzątane także przy niepowodzeniu.

CI-ZYCIE-5, CI-ZYCIE-6, CI-ZYCIE-8 oraz CI-DZIENNIK-1 do CI-DZIENNIK-3 należą do R7 · części 2/2. Przełącznik --version również powstaje w tej części. Wersja aplikacji i wydanie pozostają 0.2.0 do ukończenia kategorii R.

Polecenia: `cargo test -q --locked -p ciemnia lifecycle --lib`, `cargo test -q --locked -p ciemnia-core --test server update_refuses`, `cargo test -q --locked --workspace`.

Lista odbioru właściciela:

- [ ] Instalacja z Pobranych pokazuje ikonę i powitanie; kolejne uruchomienie nie powtarza powitania.
- [ ] Drugi EXE tej samej wersji pokazuje „Ciemnia już działa”.
- [ ] Po restarcie komputera włączony autostart uruchamia Ciemnię; wyłączony pozostaje wyłączony po aktualizacji.
- [ ] Aktualizacja podczas odbierania odmawia, a po zakończeniu działa; parowanie, folder zapisu i odebrane pliki pozostają.
- [ ] Starsza wersja wyświetla komunikat i pozostawia zainstalowaną nowszą wersję.
