# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R9 · część 2/2 — diagnostyka D-183 ukończona, poprawka D-185 następna

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R9 diagnostyka D-183 (2026-10-12): baza 146,763 MB/s, liczniki 146,477 MB/s, długości/SHA-256 zgodne. Potwierdzono blokujący zapis/kolejki; dwa zapisy ~0,85 s to 66,3% czasu zapisu. Następna jedna poprawka: porcje zapisu 64 KiB (D-184/D-185; docs/TESTY-ZASOBOW.md). 343 testy Rust, 0 pominiętych; R9/R otwarte.
- R9 część 2/2 (2026-10-12): obieg trzech buforów 1 MiB wdrożony; 159,973 / 169,808 / 155,000 MB/s, długości/SHA-256 zgodne, szczyt 20,365 MB. 343 testy Rust i CI przeszły; szybkość niezaliczona, R9/R otwarte, wersja 0.2.0 (D-182; docs/TESTY-ZASOBOW.md).
- R9 część 1/2 (2026-10-12): jedna seria trzech UPLOAD 1 GiB i rozdzielenie TLS/SHA-256/zapisu; dwa wyniki poniżej 200 MB/s, wszystkie SHA-256 i długości zgodne. Przyczyna nierozstrzygnięta; następny krok to obieg buforów 1 MiB (D-182; docs/TESTY-ZASOBOW.md). 341 testów Rust, 0 pominiętych.
- R8 (2026-10-12): ukończony po podziale zakresu przez właściciela; spoczynek, pamięć transferu, rozmiar EXE i narzędzia zaliczone. 341 testów Rust, 0 pominiętych; szybkość i zamknięcie kategorii przeniesione do R9 (D-181; docs/TESTY-ZASOBOW.md).
- R7 część 2/2 i etap R7 (2026-10-11): zamykanie menu/systemowe, wznowienie HTTPS po restarcie, --uninstall z zachowaniem odbiorów, --version i pełny dziennik z rotacją. 333 testy Rust, 0 pominiętych (D-164–D-167; docs/TESTY-CYKLU-ZYCIA.md).
- R7 część 1/2 (2026-10-11): instalacja, autostart, jedna instancja i aktualizacja z zachowaniem danych; natywne procesy, odmowa i timeout, rollback oraz DPAPI. 319 testów Rust, 0 pominiętych (D-162/D-163; docs/TESTY-CYKLU-ZYCIA.md).
- R6 poprawka CI (2026-10-11): odmowa S2 opróżnia ograniczony JSON przed zamknięciem TLS, bez parsowania i Storage; C1 przerywa od razu. 299 testów Rust, 0 pominiętych (D-160/D-161; docs/TESTY-PROTOKOLU.md).
- R6 część 2/2 i etap R6 (2026-10-11): natywne powiadomienia, tryby, wyniki paczek, kliknięcia, powitanie raz i błędy krytyczne; 296 testów Rust, 0 pominiętych (D-154–D-159; docs/TESTY-POWIADOMIEN.md).

## Następne
- R9 według D-185: tylko zapis porcji 1 MiB przez wywołania ≤64 KiB, testy poprawności/błędów i jedna seria trzech świeżych UPLOAD 1 GiB. Każda próba ≥200 MB/s z niezależną długością/SHA-256 oraz czasem trwałego odbioru. Po sukcesie końcowe zasoby/wydanie 0.3.0; po niepowodzeniu zakres/koszt większej przebudowy i wariant zmiany wymagania do decyzji właściciela. Sesja ≤40 minut.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Liczniki sondy resource-profile w 407c43e (D-184); diagnostyka D-183 ukończona w tej sesji. Kod produkcyjny bez nowej optymalizacji.
- Jedyna para: baza 146,763 / trwały 96,514 MB/s; liczniki 146,477 / trwały 105,212 MB/s; 1 GiB i niezależne SHA-256 zgodne. Szczyty 20,107 / 20,673 MB. Progu nie zaliczono.
- Raport docs/TESTY-ZASOBOW.md; local/r9-path-baseline/ i local/r9-path-profile/profile.json. 128 PUT: SHA-256 3,018 s, zapis 2,573 s, kolejka 3,319 s, end 2,022 s; nie sumować nakładających się czasów. Sondy zamknięte, pliki demonstracyjne usunięte.
- Następna poprawka D-185: zapis ≤64 KiB na wywołanie, bez zmiany buforów 1 MiB, SHA-256, wątków, granic HTTP i sync_all. Test pełnych bajtów/skrótu oraz błędu drugiego zapisu i prefiksu, potem tylko trzy nowe próby. Nie ponawiać diagnostyki ani D-182.
- Release, 343 testy Rust bez pominięć, dodatkowe 3 testy instrumentowanego ChunkOutput, fmt/clippy/guard/generatory/PE przeszły; EXE 2775552 bajty. Po nieudanej D-185 przedstawić większą przebudowę i wariant formalnej zmiany wymagania, bez dalszej serii drobnych poprawek.

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R9.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R9 D-183: baza 146,763 / trwały 96,514 MB/s; liczniki 146,477 / trwały 105,212 MB/s; 1 GiB i SHA-256 OK. Szczyty 20,107 / 20,673 MB. Dwa zapisy ~0,85 s to 66,3% czasu zapisu; surowe wyniki local/r9-path-{baseline,profile}/, raport docs/TESTY-ZASOBOW.md.
- R9 2/2: strumień 159,973 / 169,808 / 155,000 MB/s; trwały odbiór 112,349 / 121,363 / 111,438 MB/s; SHA-256 i długości OK. Transfer 90,005 s, szczyt 20,365 MB; pamięć OK, szybkość niezaliczona.
- R8: Idle po transferach, 600,01 s, WS maks. 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki; OK. Historia 100 000 odbiorów.
- R9 1/2: strumień 218,143 / 163,084 / 164,471 MB/s; trwały odbiór 133,953 / 126,179 / 111,002 MB/s; SHA-256 i długości OK. TLS 1073,506, SHA-256 411,534, zapis/SHA-256 290,107 MB/s; szczyt 20,267 MB, RAM >7 GB.
- R5: 14 nowych testów zasobnika, 60 natywnie załadowanych wariantów DPI i 67 ramek zgodnych z generatorem w PE; 1000 aktualizacji → 1 komunikat UI, test sprzecznych motywów systemu/aplikacji i odtwarzania ikony.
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
