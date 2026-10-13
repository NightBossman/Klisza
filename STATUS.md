# STATUS — Klisza / Ciemnia

Wersja: 0.3.0 (przygotowanie wydania) · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R10 · część 3/3 — indeks 8 B wdrożony (D-191); regresja i końcowy pomiar D-190 czekają

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R10 część 3/3 diagnoza (2026-10-13): kod R10 bez regresji pamięci (sonda R8 w tych samych warunkach ma tyle samo). R8 zaliczyło spoczynek w piaskownicy, bez ikony i nakładki RTSS; pomiary trafiały na pierwsze uruchomienie świeżej kopii EXE. Na pulpicie właściciela bez nakładki i świeżej kopii 14,987 MB. D-190, docs/TESTY-ZASOBOW.md.
- R10 część 3/3 (2026-10-13): regresja 351 testów Rust + 4 instrumentowane, Android i CI ea002c0 przeszły. Transfer 90,019 s, szczyt 19,714 MB OK; Idle 600,017 s, CPU 0%, WS maks. 16,503 MB >15 MB. Część/R otwarte; 0.3.0 przygotowana, bez wydania. Diagnoza start/restart: docs/TESTY-ZASOBOW.md.
- R10 część 2/3 (2026-10-13): jedyna seria UPLOAD 1 GiB osiągnęła 318,464 / 313,278 / 302,470 MB/s; wszystkie długości i niezależne SHA-256 zgodne, warunki D-187 spełnione. Szybkość zaliczona bez poprawki zapasowej; release, 351 testów Rust, guard i narzędzia przeszły; docs/TESTY-ZASOBOW.md.
- R10 część 1/3 (2026-10-12): sesja zapisu między PUT, bariera po zapisie/SHA-256, zamykanie i limit dwóch sesji; natywne Windows/HTTPS, restart i prefiks zgodne. Release, 351 testów Rust bez pominięć, dodatkowe 4 instrumentowane, narzędzia i CI e5262ff przeszły; D-187/D-188, docs/TESTY-ZASOBOW.md.
- R9 (2026-10-12): zamknięty na polecenie właściciela w zakresie diagnostyki. Samodzielny pomiar: zapis z SHA-256 na jednym uchwycie 288,7–346,9 MB/s, z ponownym otwarciem pliku co 8 MiB 202,1–203,6 MB/s; szybkość i zamknięcie R przechodzą do R10 (D-187; docs/TESTY-ZASOBOW.md).
- R9 weryfikacja D-185 (2026-10-12): zapis ≤64 KiB wdrożony w 143d6f1; 130,434 / 120,794 / 125,648 MB/s, długości/SHA-256 zgodne, szczyt 20,345 MB. 346 testów Rust, 0 pominiętych; R9/R otwarte. Warianty i koszty dalszej pracy do decyzji właściciela: D-186, docs/TESTY-ZASOBOW.md.
- R9 diagnostyka D-183 (2026-10-12): baza 146,763 MB/s, liczniki 146,477 MB/s, długości/SHA-256 zgodne. Potwierdzono blokujący zapis/kolejki; dwa zapisy ~0,85 s to 66,3% czasu zapisu. Następna jedna poprawka: porcje zapisu 64 KiB (D-184/D-185; docs/TESTY-ZASOBOW.md). 343 testy Rust, 0 pominiętych; R9/R otwarte.
- R9 część 2/2 (2026-10-12): obieg trzech buforów 1 MiB wdrożony; 159,973 / 169,808 / 155,000 MB/s, długości/SHA-256 zgodne, szczyt 20,365 MB. 343 testy Rust i CI przeszły; szybkość niezaliczona, R9/R otwarte, wersja 0.2.0 (D-182; docs/TESTY-ZASOBOW.md).

## Następne
- R10 część 3/3 (D-190): indeks odbiorów najwyżej 8 B na wpis z testami, potem regresja oraz Transfer 90 s i Idle 600 s według warunków ważności z docs/TESTY-ZASOBOW.md. Po zaliczeniu zamknięcie R i wydanie 0.3.0; przy ponownym przekroczeniu 15 MB raport do decyzji właściciela.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Diagnoza D-190 gotowa: przekroczenie wynika z warunków pomiaru, nie z kodu R10. Różnica 0,68 MB start/restart to pierwsze uruchomienie świeżej kopii EXE; generowanie historii nie ma wpływu. Wersja 0.3.0 (ea002c0, CI zielone) jest przygotowana i nieopublikowana.
- Indeks `([u8; 4], u32)` gotowy: 800 000 B przy 100 000, pełne SHA-256 kandydatów. D-191: wpisy od pozycji ponad u32::MAX czytane strumieniowo, bez utraty historii. Trzy testy indeksu i release przeszły; TESTY-ODBIOROW zaktualizowane. Pozostała pełna regresja i jeden pomiar D-190.
- Pomiar: poza piaskownicą, na koncie i pulpicie właściciela, z obecną ikoną. Pierwsze uruchomienie (`100000`) tylko tworzy historię i kończy się `--stop`; mierzysz drugie. Sonda z polityką tylko bibliotek Microsoftu, lista modułów w raporcie; wzór w local/ws-diag/tools/.
- NIE: szukania regresji w sesji zapisu, rozdzielania pamięci przygotowania sondy, przycinania WS, podnoszenia limitu, zmiany metryki, usuwania lub opóźniania ikony, zamykania aplikacji właściciela, polityki bibliotek w wydawanej Ciemni, innych optymalizacji ani ponownej serii szybkości.
- Sprzątanie według AGENTS.md (reguła 19): po każdym pomiarze usuń dane sondy (dziennik około 70 MB, kopia EXE, Pictures) i zostaw tylko JSON i logi. Gdy `target/` przekracza 5 GB, na koniec części uruchom `cargo clean`. Zapisuj wolne miejsce na dysku przed i po.
- Szybkość (2/3) i Transfer 19,714 MB (3/3) pozostają zaliczone; po poprawce indeksu Transfer i Idle mierzysz ponownie jeden raz. Changelog, tag i wydanie czekają na zaliczenie CI-ZASOBY-1.

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R10.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały, nigdy go nie generować ponownie).
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R10 3/3: Transfer 90,019 s / 787 próbek, szczyt 19,714 MB ≤50 MB; Idle 600,017 s / 594 próbki, CPU 0%, WS maks. 16,503 MB >15 MB. Jeden UPLOAD 295,003 / trwały 107,479 MB/s, 1 GiB/SHA-256 OK; CPU przed próbą 13,0%, RAM 7,162 GB, EXE 2780672 bajty. docs/TESTY-ZASOBOW.md.
- R10 2/3: strumień 318,464 / 313,278 / 302,470 MB/s; trwały odbiór 102,596 / 107,561 / 122,910 MB/s (10,466 / 9,983 / 8,736 s); długości/SHA-256 OK. CPU przed próbami 13,9 / 11,1 / 14,7%, RAM ≥9,658 GB; szczyt od startu 19,743 MB, EXE 2780672 bajty. Szybkość zaliczona; docs/TESTY-ZASOBOW.md.
- R10 1/3 diagnose: zapis/SHA-256 na jednym uchwycie 348,522 MB/s, otwarcie co 8 MiB 243,246 MB/s; z sync_all 180,551 / 156,583 MB/s. Długości/SHA-256 OK; CPU 7,5%, RAM 9,852 GB, EXE 2780672 bajty. Nie zalicza CI-ZASOBY-4; local/r10-diagnostics/.
- D-190 diagnoza, ta sama sonda R10 po UPLOAD 1 GiB i Idle 600 s, CPU 0%: osobny pulpit 14,541 MB; pulpit właściciela z RTSS i świeżą kopią 16,175 MB; bez RTSS 15,925 MB; bez RTSS i bez świeżej kopii 14,987 MB. Sonda R8 w warunkach R10: 16,380 MB po UPLOAD. docs/TESTY-ZASOBOW.md.
- R8: Idle po transferach 14,410 MB, CPU 0%: zmierzone w piaskownicy Codexa, bez ikony i bez nakładki RTSS, więc niereprezentatywne (D-190).
- R10 D-191: indeks 100 000 odbiorów zajmuje 800 000 bajtów; dokładne SHA-256 weryfikuje kandydatów i kolizje, historia poza zakresem pozycji pozostaje dostępna; docs/TESTY-ODBIOROW.md.

## Znane odstępstwa od planu (najwyżej 8)
- D-190: CI-ZASOBY-1 i pamięć Transfer mierzone natywnie na pulpicie właściciela z ikoną, przy drugim uruchomieniu sondy i z polityką blokującą biblioteki spoza Microsoftu. Nakładki innych aplikacji nie są pamięcią Ciemni; limit 15 MB i metryka bez zmian.
- D-187: na polecenie właściciela R9 zamknięto w zakresie diagnostyki; R10 przejmuje szybkość i zamknięcie R. Sesja zapisu zastępuje uchwyt i pracownika na czas PUT (D-169/D-178), D-185 cofnięta. Próba startuje tylko przy CPU <15% i ≥2 GB wolnego RAM, bez powtórek; próg nadal 200 MB/s.
- D-181: na polecenie właściciela R8 zamknięto w zakresie zaliczonych zasobów i narzędzi; niezaliczona szybkość i zamknięcie R są w nowym R9, w dwóch częściach z limitem czasu.
- D-171/D-179: osobne wyniki strumienia z przygotowanego źródła i całej operacji; sync_all pozostaje wymagane. Transfer wymaga stabilnego 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica przez publiczne DWM od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
