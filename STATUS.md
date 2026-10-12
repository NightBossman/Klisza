# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R9 · część 2/2 — ponowne używanie buforów i weryfikacja (do rozpoczęcia)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R9 część 1/2 (2026-10-12): jedna seria trzech UPLOAD 1 GiB i rozdzielenie TLS/SHA-256/zapisu; dwa wyniki poniżej 200 MB/s, wszystkie SHA-256 i długości zgodne. Przyczyna nierozstrzygnięta; następny krok to obieg buforów 1 MiB (D-182; docs/TESTY-ZASOBOW.md). 341 testów Rust, 0 pominiętych.
- R8 (2026-10-12): ukończony po podziale zakresu przez właściciela; spoczynek, pamięć transferu, rozmiar EXE i narzędzia zaliczone. 341 testów Rust, 0 pominiętych; szybkość i zamknięcie kategorii przeniesione do R9 (D-181; docs/TESTY-ZASOBOW.md).
- R7 część 2/2 i etap R7 (2026-10-11): zamykanie menu/systemowe, wznowienie HTTPS po restarcie, --uninstall z zachowaniem odbiorów, --version i pełny dziennik z rotacją. 333 testy Rust, 0 pominiętych (D-164–D-167; docs/TESTY-CYKLU-ZYCIA.md).
- R7 część 1/2 (2026-10-11): instalacja, autostart, jedna instancja i aktualizacja z zachowaniem danych; natywne procesy, odmowa i timeout, rollback oraz DPAPI. 319 testów Rust, 0 pominiętych (D-162/D-163; docs/TESTY-CYKLU-ZYCIA.md).
- R6 poprawka CI (2026-10-11): odmowa S2 opróżnia ograniczony JSON przed zamknięciem TLS, bez parsowania i Storage; C1 przerywa od razu. 299 testów Rust, 0 pominiętych (D-160/D-161; docs/TESTY-PROTOKOLU.md).
- R6 część 2/2 i etap R6 (2026-10-11): natywne powiadomienia, tryby, wyniki paczek, kliknięcia, powitanie raz i błędy krytyczne; 296 testów Rust, 0 pominiętych (D-154–D-159; docs/TESTY-POWIADOMIEN.md).
- R6 część 1/2 i poprawka CI (2026-10-11): okno Win32 z QR, DPI, Mica, odliczaniem i klawiaturą; stałe odstępy cyfr niezależne od metryk fontu, 15 testów parowania i 280 testów Rust (D-150–D-153; docs/TESTY-PAROWANIA.md).
- CI poza etapem (2026-10-10): Windows dzieli się na równoległe release `-p ciemnia` i testy, z actions/cache oraz pamięcią Gradle; ciemnia.exe z CI nie zawiera już test-faults. Najdłuższe zadanie 7:26 bez cache i 4:24 z cache, wcześniej 11:27 (D-149).

## Następne
- R9 część 2/2: wyłącznie obieg buforów 1 MiB według D-182, testy modułu i trzy świeże transfery. Po zaliczeniu szybkości końcowa regresja/zasoby i zamknięcie R z wersją 0.3.0. Sesja najwyżej 40 minut; ostatnie 5 minut na zapis stanu.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Część 1/2 ukończona: jedna seria i jedno diagnose; raport oraz warunki CPU/RAM/SSD w docs/TESTY-ZASOBOW.md, lokalne wyniki w local/r9-diagnostics/.
- Część 2/2 wdraża tylko D-182: najwyżej trzy ponownie używane bufory 1 MiB na aktywny PUT; bez innych optymalizacji ani zmiany metody D-171/D-179/D-180.
- Zachowaj kolejkę jednej porcji, dwóch pracowników tylko w PUT, pierwszy zapis 64 KiB, pełne opróżnienie/SHA-256 przed HTTP 200 i odzyskiwanie prefiksu po błędzie.
- Szybkość niezaliczona; po trzech świeżych transferach ≥200 MB/s pozostają pełna regresja, spoczynek 600 s, pamięć transferu i wydanie 0.3.0. Przy niepowodzeniu zapisz stan, bez kolejnej optymalizacji w tej sesji.

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R9.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R8: Idle po transferach, 600,01 s, WS maks. 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki; OK. Historia 100 000 odbiorów.
- R8: Transfer, 90,01 s, WS maks. 19,743 MB, szczyt 19,837 MB; pamięć OK. 341 testów Rust, 0 pominiętych, EXE 2761216 bajtów; szybkość niezaliczona; docs/TESTY-ZASOBOW.md.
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
