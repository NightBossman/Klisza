# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R9 · część 2/2 — poprawka wdrożona, szybkość niezaliczona

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R9 część 2/2 (2026-10-12): obieg trzech buforów 1 MiB wdrożony; 159,973 / 169,808 / 155,000 MB/s, długości/SHA-256 zgodne, szczyt 20,365 MB. 343 testy Rust i CI przeszły; szybkość niezaliczona, R9/R otwarte, wersja 0.2.0 (D-182; docs/TESTY-ZASOBOW.md).
- R9 część 1/2 (2026-10-12): jedna seria trzech UPLOAD 1 GiB i rozdzielenie TLS/SHA-256/zapisu; dwa wyniki poniżej 200 MB/s, wszystkie SHA-256 i długości zgodne. Przyczyna nierozstrzygnięta; następny krok to obieg buforów 1 MiB (D-182; docs/TESTY-ZASOBOW.md). 341 testów Rust, 0 pominiętych.
- R8 (2026-10-12): ukończony po podziale zakresu przez właściciela; spoczynek, pamięć transferu, rozmiar EXE i narzędzia zaliczone. 341 testów Rust, 0 pominiętych; szybkość i zamknięcie kategorii przeniesione do R9 (D-181; docs/TESTY-ZASOBOW.md).
- R7 część 2/2 i etap R7 (2026-10-11): zamykanie menu/systemowe, wznowienie HTTPS po restarcie, --uninstall z zachowaniem odbiorów, --version i pełny dziennik z rotacją. 333 testy Rust, 0 pominiętych (D-164–D-167; docs/TESTY-CYKLU-ZYCIA.md).
- R7 część 1/2 (2026-10-11): instalacja, autostart, jedna instancja i aktualizacja z zachowaniem danych; natywne procesy, odmowa i timeout, rollback oraz DPAPI. 319 testów Rust, 0 pominiętych (D-162/D-163; docs/TESTY-CYKLU-ZYCIA.md).
- R6 poprawka CI (2026-10-11): odmowa S2 opróżnia ograniczony JSON przed zamknięciem TLS, bez parsowania i Storage; C1 przerywa od razu. 299 testów Rust, 0 pominiętych (D-160/D-161; docs/TESTY-PROTOKOLU.md).
- R6 część 2/2 i etap R6 (2026-10-11): natywne powiadomienia, tryby, wyniki paczek, kliknięcia, powitanie raz i błędy krytyczne; 296 testów Rust, 0 pominiętych (D-154–D-159; docs/TESTY-POWIADOMIEN.md).
- R6 część 1/2 i poprawka CI (2026-10-11): okno Win32 z QR, DPI, Mica, odliczaniem i klawiaturą; stałe odstępy cyfr niezależne od metryk fontu, 15 testów parowania i 280 testów Rust (D-150–D-153; docs/TESTY-PAROWANIA.md).

## Następne
- R9 według D-183: następna sesja mierzy pełną ścieżkę release (jeden transfer bazowy i jeden z licznikami), wskazuje dominujący koszt i jedną poprawkę; kolejna ją wdraża i sprawdza w trzech próbach. Po sukcesie końcowe zasoby/wydanie 0.3.0; po niepowodzeniu konkretny zakres większej przebudowy lub zmiany wymagania do decyzji właściciela. Każda sesja ≤40 minut.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- D-182 wdrożona i sprawdzona w 0deccc3: trzy bufory 1 MiB, kolejka jednej porcji, pierwszy flush 64 KiB, końcowy SHA-256 i odzyskiwanie prefiksu zachowane.
- Jedyna seria części 2/2: 159,973 / 169,808 / 155,000 MB/s; trwały odbiór 112,349 / 121,363 / 111,438 MB/s, wszystkie długości i SHA-256 zgodne; próg niezaliczony.
- Transfer 90,005 s: WS maks. 20,353 MB, szczyt 20,365 MB; 343 testy Rust, 0 pominiętych, release/fmt/clippy/guard/generatory/PE przeszły; CI 0deccc3 zielone.
- Raport i warunki w docs/TESTY-ZASOBOW.md; surowe wyniki local/r9-buffer-reuse-native/, skrypt local/r9-verify.ps1. Sonda zamknięta, pliki demonstracyjne usunięte po weryfikacji.
- Następny krok D-183: liczniki tylko sondy rozdzielają TLS/HTTP, magazyn/sygnaturę/postęp, kopiowanie, czekanie na kolejki, zapis/SHA-256 i granice PUT; porównanie z bazą określa narzut. Wynik ma wskazać jedną poprawkę, nie ponawiać D-182. Próg 200 MB/s oznacza ≤5,369 s dla 1 GiB.

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R9.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R9 2/2: strumień 159,973 / 169,808 / 155,000 MB/s; trwały odbiór 112,349 / 121,363 / 111,438 MB/s; SHA-256 i długości OK. Transfer 90,005 s, WS maks. 20,353 MB, szczyt 20,365 MB; pamięć OK, szybkość niezaliczona. EXE 2775552 bajty; docs/TESTY-ZASOBOW.md.
- R8: Idle po transferach, 600,01 s, WS maks. 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki; OK. Historia 100 000 odbiorów.
- R9 1/2: strumień 218,143 / 163,084 / 164,471 MB/s; trwały odbiór 133,953 / 126,179 / 111,002 MB/s; SHA-256 i długości OK, szybkość niezaliczona. TLS 1073,506, SHA-256 411,534, zapis/SHA-256 290,107 MB/s; szczyt 20,267 MB, wolny RAM >7 GB; local/r9-diagnostics/.
- R5: 14 nowych testów zasobnika, 60 natywnie załadowanych wariantów DPI i 67 ramek zgodnych z generatorem w PE; 1000 aktualizacji → 1 komunikat UI, test sprzecznych motywów systemu/aplikacji i odtwarzania ikony.
- R5 część 1/3: konfiguracja, sekrety i foldery Windows mają 22 nowe kontrole; 6 granic publikacji tożsamości, rzeczywiste DPAPI i restart, OneDrive dla różnych zapisów ścieżki; mapa docs/TESTY-DANYCH.md.
- R3/R8: indeks 100 000 odbiorów zajmuje 1 600 000 bajtów; dokładne SHA-256 weryfikuje kandydatów i kolizje; docs/TESTY-ODBIOROW.md.

## Znane odstępstwa od planu (najwyżej 8)
- D-181: na polecenie właściciela R8 zamknięto w zakresie zaliczonych zasobów i narzędzi; niezaliczona szybkość i zamknięcie R są w nowym R9, w dwóch częściach z limitem czasu.
- D-171/D-179: osobne wyniki strumienia z przygotowanego źródła i całej operacji; sync_all pozostaje wymagane. Transfer wymaga stabilnego 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica przez publiczne DWM od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
