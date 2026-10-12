# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R10 · część 1/3 — sesja zapisu między PUT (D-187)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R9 (2026-10-12): zamknięty na polecenie właściciela w zakresie diagnostyki. Samodzielny pomiar: zapis z SHA-256 na jednym uchwycie 288,7–346,9 MB/s, z ponownym otwarciem pliku co 8 MiB 202,1–203,6 MB/s; szybkość i zamknięcie R przechodzą do R10 (D-187; docs/TESTY-ZASOBOW.md).
- R9 weryfikacja D-185 (2026-10-12): zapis ≤64 KiB wdrożony w 143d6f1; 130,434 / 120,794 / 125,648 MB/s, długości/SHA-256 zgodne, szczyt 20,345 MB. 346 testów Rust, 0 pominiętych; R9/R otwarte. Warianty i koszty dalszej pracy do decyzji właściciela: D-186, docs/TESTY-ZASOBOW.md.
- R9 diagnostyka D-183 (2026-10-12): baza 146,763 MB/s, liczniki 146,477 MB/s, długości/SHA-256 zgodne. Potwierdzono blokujący zapis/kolejki; dwa zapisy ~0,85 s to 66,3% czasu zapisu. Następna jedna poprawka: porcje zapisu 64 KiB (D-184/D-185; docs/TESTY-ZASOBOW.md). 343 testy Rust, 0 pominiętych; R9/R otwarte.
- R9 część 2/2 (2026-10-12): obieg trzech buforów 1 MiB wdrożony; 159,973 / 169,808 / 155,000 MB/s, długości/SHA-256 zgodne, szczyt 20,365 MB. 343 testy Rust i CI przeszły; szybkość niezaliczona, R9/R otwarte, wersja 0.2.0 (D-182; docs/TESTY-ZASOBOW.md).
- R9 część 1/2 (2026-10-12): jedna seria trzech UPLOAD 1 GiB i rozdzielenie TLS/SHA-256/zapisu; dwa wyniki poniżej 200 MB/s, wszystkie SHA-256 i długości zgodne. Przyczyna nierozstrzygnięta; następny krok to obieg buforów 1 MiB (D-182; docs/TESTY-ZASOBOW.md). 341 testów Rust, 0 pominiętych.
- R8 (2026-10-12): ukończony po podziale zakresu przez właściciela; spoczynek, pamięć transferu, rozmiar EXE i narzędzia zaliczone. 341 testów Rust, 0 pominiętych; szybkość i zamknięcie kategorii przeniesione do R9 (D-181; docs/TESTY-ZASOBOW.md).
- R7 część 2/2 i etap R7 (2026-10-11): zamykanie menu/systemowe, wznowienie HTTPS po restarcie, --uninstall z zachowaniem odbiorów, --version i pełny dziennik z rotacją. 333 testy Rust, 0 pominiętych (D-164–D-167; docs/TESTY-CYKLU-ZYCIA.md).
- R7 część 1/2 (2026-10-11): instalacja, autostart, jedna instancja i aktualizacja z zachowaniem danych; natywne procesy, odmowa i timeout, rollback oraz DPAPI. 319 testów Rust, 0 pominiętych (D-162/D-163; docs/TESTY-CYKLU-ZYCIA.md).

## Następne
- R10 część 1/3: najpierw potwierdź w `resource_transfer diagnose` różnicę jednego uchwytu i ponownego otwarcia co 8 MiB; potem sesja zapisu (uchwyt, pracownik, SHA-256, trzy bufory 1 MiB) między PUT tego samego pliku, bariera zamiast join, zapis porcji 1 MiB i zwalnianie sesji z testami (D-187).
- R10 część 2/3: jedna seria trzech świeżych UPLOAD 1 GiB z warunkami wstępnymi; przy niepowodzeniu wyłącznie SHA-256 równolegle z zapisem i jedna nowa seria. Część 3/3: regresja, spoczynek 600 s, pamięć transferu, wydanie 0.3.0.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R10 1/3: diagnose potwierdziło różnicę 348,522 vs 243,246 MB/s (docs/TESTY-ZASOBOW.md); wdrożono sesję zapisu, barierę po SHA-256, zamykanie w magazynie/serwerze i porcje 1 MiB.
- Release, 4 testy pracownika, 28 magazynu, 45 HTTPS i test natywny przez mock-phone przeszły; zwolnienie uchwytów, błędy, przejęcie połączenia oraz restart/wznowienie sprawdzone. Pozostała pełna regresja, narzędzia, dokumentacja wyniku części i push/CI.
- Pomiar diagnostyczny nie zalicza CI-ZASOBY-4; seria UPLOAD dopiero w części 2/3. Przy błędzie pełnego zapisu Windows rzeczywisty prefiks wynosi 64 KiB (cofnięta D-185).

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R10.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały, nigdy go nie generować ponownie).
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R9 pomiar samodzielny (D-187): SHA-256 394,0–396,2 MB/s; zapis z SHA-256 na jednym uchwycie 288,7–289,2 (64 KiB) i 325,5–346,9 MB/s (1 MiB); z otwarciem co 8 MiB 202,1–203,6 MB/s; zapis niebuforowany 224,4–274,9 MB/s. Nie zalicza CI-ZASOBY-4; dane local/r9-iobench/.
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
