# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R10 · część 2/3 — weryfikacja szybkości sesji zapisu (D-187)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R10 część 1/3 (2026-10-12): sesja zapisu między PUT, bariera po zapisie/SHA-256, zamykanie i limit dwóch sesji; natywne Windows/HTTPS, restart i prefiks zgodne. Release, 351 testów Rust bez pominięć, dodatkowe 4 instrumentowane, narzędzia i CI e5262ff przeszły; D-187/D-188, docs/TESTY-ZASOBOW.md.
- R9 (2026-10-12): zamknięty na polecenie właściciela w zakresie diagnostyki. Samodzielny pomiar: zapis z SHA-256 na jednym uchwycie 288,7–346,9 MB/s, z ponownym otwarciem pliku co 8 MiB 202,1–203,6 MB/s; szybkość i zamknięcie R przechodzą do R10 (D-187; docs/TESTY-ZASOBOW.md).
- R9 weryfikacja D-185 (2026-10-12): zapis ≤64 KiB wdrożony w 143d6f1; 130,434 / 120,794 / 125,648 MB/s, długości/SHA-256 zgodne, szczyt 20,345 MB. 346 testów Rust, 0 pominiętych; R9/R otwarte. Warianty i koszty dalszej pracy do decyzji właściciela: D-186, docs/TESTY-ZASOBOW.md.
- R9 diagnostyka D-183 (2026-10-12): baza 146,763 MB/s, liczniki 146,477 MB/s, długości/SHA-256 zgodne. Potwierdzono blokujący zapis/kolejki; dwa zapisy ~0,85 s to 66,3% czasu zapisu. Następna jedna poprawka: porcje zapisu 64 KiB (D-184/D-185; docs/TESTY-ZASOBOW.md). 343 testy Rust, 0 pominiętych; R9/R otwarte.
- R9 część 2/2 (2026-10-12): obieg trzech buforów 1 MiB wdrożony; 159,973 / 169,808 / 155,000 MB/s, długości/SHA-256 zgodne, szczyt 20,365 MB. 343 testy Rust i CI przeszły; szybkość niezaliczona, R9/R otwarte, wersja 0.2.0 (D-182; docs/TESTY-ZASOBOW.md).
- R9 część 1/2 (2026-10-12): jedna seria trzech UPLOAD 1 GiB i rozdzielenie TLS/SHA-256/zapisu; dwa wyniki poniżej 200 MB/s, wszystkie SHA-256 i długości zgodne. Przyczyna nierozstrzygnięta; następny krok to obieg buforów 1 MiB (D-182; docs/TESTY-ZASOBOW.md). 341 testów Rust, 0 pominiętych.
- R8 (2026-10-12): ukończony po podziale zakresu przez właściciela; spoczynek, pamięć transferu, rozmiar EXE i narzędzia zaliczone. 341 testów Rust, 0 pominiętych; szybkość i zamknięcie kategorii przeniesione do R9 (D-181; docs/TESTY-ZASOBOW.md).
- R7 część 2/2 i etap R7 (2026-10-11): zamykanie menu/systemowe, wznowienie HTTPS po restarcie, --uninstall z zachowaniem odbiorów, --version i pełny dziennik z rotacją. 333 testy Rust, 0 pominiętych (D-164–D-167; docs/TESTY-CYKLU-ZYCIA.md).

## Następne
- R10 część 2/3: jedna seria trzech świeżych UPLOAD 1 GiB z warunkami wstępnymi D-187; przy niepowodzeniu wyłącznie SHA-256 równolegle z zapisem i jedna nowa seria. Po ponownym niepowodzeniu raport do decyzji właściciela.
- R10 część 3/3: po zaliczeniu szybkości regresja, spoczynek 600 s, pamięć transferu, CI, zamknięcie R i wydanie 0.3.0.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R10 1/3 ukończona: commity 5b14231, 86fac8f i e5262ff; sesja, bariera, wszystkie zamknięcia i regresja gotowe. Wyniki: docs/TESTY-ZASOBOW.md, decyzja D-188.
- Następna jest część 2/3; w tej sesji nie wykonywano serii UPLOAD. Diagnose 348,522 vs 243,246 MB/s nie zalicza CI-ZASOBY-4.
- Każda próba: CPU średnio <15% z 10 odczytów CIM co 1 s, RAM ≥2 GB, bez buildów/testów; rozpoczętych prób nie powtarzać. Próg 200 MB/s i sync_all obowiązują.

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R10.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały, nigdy go nie generować ponownie).
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R10 1/3 diagnose: zapis/SHA-256 na jednym uchwycie 348,522 MB/s, otwarcie co 8 MiB 243,246 MB/s; z sync_all 180,551 / 156,583 MB/s. Długości/SHA-256 OK; CPU 7,5%, RAM 9,852 GB, EXE 2780672 bajty. Nie zalicza CI-ZASOBY-4; local/r10-diagnostics/.
- R9 D-185: strumień 130,434 / 120,794 / 125,648 MB/s; trwały odbiór 86,551 / 88,869 / 89,773 MB/s; długości/SHA-256 OK. Pamięć transferu 90,002 s, szczyt 20,345 MB; EXE 2775552 bajty. Szybkość niezaliczona, raport docs/TESTY-ZASOBOW.md.
- R9 D-183: baza 146,763 / trwały 96,514 MB/s; liczniki 146,477 / trwały 105,212 MB/s; 1 GiB i SHA-256 OK. Szczyty 20,107 / 20,673 MB. Dwa zapisy ~0,85 s to 66,3% czasu zapisu; surowe wyniki local/r9-path-{baseline,profile}/, raport docs/TESTY-ZASOBOW.md.
- R8: Idle po transferach, 600,01 s, WS maks. 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki; OK. Historia 100 000 odbiorów.
- R9 1/2: strumień 218,143 / 163,084 / 164,471 MB/s; trwały odbiór 133,953 / 126,179 / 111,002 MB/s; SHA-256 i długości OK. TLS 1073,506, SHA-256 411,534, zapis/SHA-256 290,107 MB/s; szczyt 20,267 MB, RAM >7 GB.
- R3/R8: indeks 100 000 odbiorów zajmuje 1 600 000 bajtów; dokładne SHA-256 weryfikuje kandydatów i kolizje; docs/TESTY-ODBIOROW.md.

## Znane odstępstwa od planu (najwyżej 8)
- D-187: na polecenie właściciela R9 zamknięto w zakresie diagnostyki; R10 przejmuje szybkość i zamknięcie R. Sesja zapisu zastępuje uchwyt i pracownika na czas PUT (D-169/D-178), D-185 cofnięta. Próba startuje tylko przy CPU <15% i ≥2 GB wolnego RAM, bez powtórek; próg nadal 200 MB/s.
- D-181: na polecenie właściciela R8 zamknięto w zakresie zaliczonych zasobów i narzędzi; niezaliczona szybkość i zamknięcie R są w nowym R9, w dwóch częściach z limitem czasu.
- D-171/D-179: osobne wyniki strumienia z przygotowanego źródła i całej operacji; sync_all pozostaje wymagane. Transfer wymaga stabilnego 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica przez publiczne DWM od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
