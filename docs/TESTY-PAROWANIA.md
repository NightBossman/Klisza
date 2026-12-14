# Okno parowania — R6 · część 1/2

Okno w `desktop/ciemnia/src/pairing` korzysta z sesji serwera, bez zmiany protokołu. Powiadomienia o sukcesie i innych zdarzeniach należą do R6 · części 2/2. Decyzje: D-150–D-153.

## Kontrole automatyczne

Polecenie modułu: `cargo test -q --locked -p ciemnia pairing`. Wykonuje 15 testów, w tym rzeczywiste okna Win32, niezależny odczyt QR i HTTPS. Test rejestru tworzy wyłącznie własny tymczasowy klucz i usuwa go; nie zmienia ustawień Windows. Całość: `cargo test -q --locked --workspace`.

| Wymaganie | Dowód |
|---|---|
| CI-PAROWANIE-1 | Testy natywne sprawdzają brak zmiany rozmiaru, topmost, kontrolki, przycisk, Escape, Tab oraz przewijanie, które odsłania kontrolki na małym ekranie. Podgląd okna sprawdza instrukcję, nazwę, adresy, port i licznik. |
| CI-PAROWANIE-2 | Macierz z marginesem 4 modułów, całkowite piksele i minimalny bok 280 px skalowany przez DPI. quircs odczytuje dokładny URI z pikseli narysowanych przez GDI przy 100/125/150/200% w obu motywach. Zaokrąglenie 16 px leży poza marginesem kodu. |
| CI-PAROWANIE-3 | Izolowany rejestr sprawdza AppsUseLightTheme przy przeciwnym SystemUsesLightTheme. Rzeczywiste HTTPS zamyka okno po sukcesie i piątym błędnym kodzie. Test terminu zamyka okno bez oczekiwania pięciu minut; testy rdzenia sprawdzają rzeczywistą granicę 300 s i wycofanie mDNS. Anulowanie zamyka sesję, timer i niesparowany nasłuch, po czym można ponowić parowanie. |
| CI-PAROWANIE-4, PR-PAROWANIE-1 | Runtime pyta przed request_pairing; test HTTPS zapisuje urządzenie i potwierdza odmowę wymiany bez zgody. Test rdzenia `replacement_requires_confirmation_and_revokes_previous_token_only_on_success` sprawdza zachowanie starego tokenu aż do udanego zastąpienia. |
| PR-PAROWANIE-2–3 | Istniejący pairing_uri jest jedynym źródłem QR. Test renderera odczytuje URI z wieloma demonstracyjnymi adresami i polską nazwą komputera. Licznik używa terminu Instant z serwera, także po opóźnieniu obsługi komunikatów. |
| PR-PAROWANIE-4–6 | Testy R6 wykonują rzeczywiste żądania TLS przez kod mock-phone; sprawdzają sukces i granicę pięciu prób, okno oraz nasłuch. Pokrycie kryptografii, trwałości i jednorazowości kodu pozostaje w `ciemnia-core/tests/pairing.rs`, `server.rs` i `secrets.rs`. Powiadomienie po sukcesie pozostaje w części 2/2. |
| PR-PAROWANIE-7–8 | Obsługa URI w Kliszy pozostaje w T2. Lokalne zapomnienie i DELETE oraz utrata autoryzacji mają istniejące testy rdzenia; okno nie zmienia tego kontraktu. |
| DS-WINDOWS-1–2 | Menu zasobnika zachowuje implementację R5. Okno ma wygenerowaną ikonę, natywne teksty i kontrolki, font Segoe UI Variable Text lub systemowy Segoe UI, DWM Mica i pasek tytułu w motywie aplikacji. Odbiór rzeczywistego materiału Mica jest na liście właściciela. |
| DS-TYPO-3, DS-DOSTEP-1–4 | Renderer nadaje cyfrom stały odstęp, także gdy metryki fontu są nierówne. Test porównuje piksele z osobno pozycjonowanymi znakami dla fontu systemowego, Segoe UI i Arial przy czterech DPI; test kontrolki sprawdza zmianę obrazu oraz tekstu dostępności po odliczeniu sekundy. Tekst ma kontrast ponad 14:1 w obu motywach; przycisk ma 48 px wysokości skalowanej przez DPI. Kontrolki zachowują natywne nazwy dostępności, adresy można przewijać i kopiować, Tab/Escape działają, układ przy 200% nie traci dolnej treści. |
| CI-ARCH-1–3, CI-ZASOBY-2 | Okno i renderer pozostają w adapterze Windows; UI nie czeka na odpowiedzi serwera. Jedyny timer okna działa podczas parowania, a KillTimer i zniszczenie okna kończą jego życie (D-151). Testy spoczynku runtime z R5 pozostają aktywne. |
| Przełącznik R6 | Test sprawdza brak URI w zwykłym dzienniku oraz jawne włączenie zapisu przez `--debug-pairing-uri` tylko przy debug_assertions. Końcowa kontrola release szuka również braku tekstu przełącznika w binarce. |

## Podglądy i odbiór właściciela

Opcjonalna zmienna `CIEMNIA_PAIRING_RENDER_DIR` wskazuje ignorowany lokalny folder obrazów testu `native_pixels_decode_to_exact_uri_in_both_themes_at_four_densities`. Obrazy zawierają wyłącznie demonstracyjny kod, nazwę i adresy, w tym samym formacie danych komputera co prawdziwe okno (`pairing::details`); nie są fotografiami ani danymi instalacji właściciela. Podglądy PrintWindow obejmują sam obszar klienta, bo ramkę PrintWindow rysuje zastępczo, inaczej niż DWM. Pozwalają sprawdzić geometrię oraz jednolite tło zastępcze, lecz nie potwierdzają materiału kompozytora DWM.

Test `native_menu_with_demo_data_renders_every_top_level_item` jest pomijany w zwykłym przebiegu, bo otwiera prawdziwe menu zasobnika na pulpicie. Uruchomiony z `--ignored` pokazuje menu z danymi demonstracyjnymi (Pixel 7, `D:\Zdjęcia\Ciemnia`), przechwytuje je i zamyka przez `WM_CANCELMODE`. Ze zmienną `CIEMNIA_MENU_RENDER_DIR` zapisuje obraz menu do README (D-426).

- [ ] Otwórz „Sparuj nowe urządzenie…”. Sprawdź wyśrodkowanie, pozostawanie na wierzchu i czytelność QR, instrukcji, danych komputera oraz odliczania.
- [ ] Przy otwartym oknie zmień motyw aplikacji Windows i skalę DPI albo przenieś okno między monitorami. QR pozostaje czarny na białym; na Windows 11 22H2 lub nowszym sprawdź Mica oraz ciemny pasek tytułu. Na starszym Windows lub przy odmowie DWM tło jest jednolite (D-151).
- [ ] Sprawdź Anuluj, Escape i Tab. Jeśli okno wymaga przewijania, przejdź Tabem do dolnych kontrolek. Nazwę komputera i adresy można odczytać czytnikiem ekranu i skopiować.
- [ ] Po wdrożeniu T2 zeskanuj QR Kliszą; po sukcesie okno powinno się zamknąć. Powiadomienie o sukcesie należy do R6 · części 2/2.

`--debug-pairing-uri` jest przełącznikiem diagnostycznym: zapisuje sekret ważny do końca sesji w lokalnym dzienniku zdarzeń. Dziennika z takiego uruchomienia nie należy commitować. Pełny dziennik i rotacja pozostają w R7.
