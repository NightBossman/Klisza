# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R8 — zasoby i wydajność (w toku)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R7 część 2/2 i etap R7 (2026-10-11): zamykanie menu/systemowe, wznowienie HTTPS po restarcie, --uninstall z zachowaniem odbiorów, --version i pełny dziennik z rotacją. 333 testy Rust, 0 pominiętych (D-164–D-167; docs/TESTY-CYKLU-ZYCIA.md).
- R7 część 1/2 (2026-10-11): instalacja, autostart, jedna instancja i aktualizacja z zachowaniem danych; natywne procesy, odmowa i timeout, rollback oraz DPAPI. 319 testów Rust, 0 pominiętych (D-162/D-163; docs/TESTY-CYKLU-ZYCIA.md).
- R6 poprawka CI (2026-10-11): odmowa S2 opróżnia ograniczony JSON przed zamknięciem TLS, bez parsowania i Storage; C1 przerywa od razu. 299 testów Rust, 0 pominiętych (D-160/D-161; docs/TESTY-PROTOKOLU.md).
- R6 część 2/2 i etap R6 (2026-10-11): natywne powiadomienia, tryby, wyniki paczek, kliknięcia, powitanie raz i błędy krytyczne; 296 testów Rust, 0 pominiętych (D-154–D-159; docs/TESTY-POWIADOMIEN.md).
- R6 część 1/2 i poprawka CI (2026-10-11): okno Win32 z QR, DPI, Mica, odliczaniem i klawiaturą; stałe odstępy cyfr niezależne od metryk fontu, 15 testów parowania i 280 testów Rust (D-150–D-153; docs/TESTY-PAROWANIA.md).
- CI poza etapem (2026-10-10): Windows dzieli się na równoległe release `-p ciemnia` i testy, z actions/cache oraz pamięcią Gradle; ciemnia.exe z CI nie zawiera już test-faults. Najdłuższe zadanie 7:26 bez cache i 4:24 z cache, wcześniej 11:27 (D-149).
- R5 poprawka CI (2026-10-10): test folderu uwzględnia aliasy 8.3; wstrzyknięty E-S4 odczytuje JSON przed zamknięciem TLS, z regresją 10053 w CI obu systemów (D-148).
- R5 część 3/3 i etap R5 (2026-10-10): natywne menu i kliknięcia, folder/autostart, trwałe ustawienia oraz złożony odbiornik; 264 testy Rust i 4097 odbiorów po restarcie (D-144–D-147); test folderu porównuje lokalizację po rozwinięciu aliasów 8.3 w Windows CI.

## Następne
- R8: pomiary zasobów procesu release przez measure-ciemnia.ps1, sprawdzenie limitów i ukończenie kategorii R z wersją 0.3.0.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R8: indeks 16 B/wpis, UI 10 Hz, TCP i sondy release; ograniczeni pracownicy zapisu/SHA i zachowanie pierwotnych błędów dysku (D-168–D-180).
- 341 testów Rust, 0 pominiętych; release, fmt/clippy, guard, generatory, PE i skrypty przeszły. Spoczynek 600,01 s: 14,410 MB i CPU 0%; szczyt transferu 19,837 MB.
- R8 nieukończony: ostatnie transfery 93,014 / 92,845 / 114,934 MB/s; próg 200 MB/s niezaliczony. Logi w local/r8-source-generator/ i local/r8-native-host/; mało wolnego RAM wpływało na warunki pomiaru.
- Sesję zakończono po przekroczeniu budżetu czasu. Kolejna sesja ma ograniczyć zakres i czas diagnostyki; nie rozpoczynać następnego etapu ani wydania 0.3.0.

## Zadania właściciela (najwyżej 5)
- Odbierz cykl życia: instalację, autostart, aktualizację, Zakończ/wylogowanie, oba warianty --uninstall, --version i otwieranie logs; lista w docs/TESTY-CYKLU-ZYCIA.md. Nowszy EXE do odbioru aktualizacji przyniesie 0.3.0 po R8.
- Odbierz parowanie i powiadomienia: motywy, DPI, QR, odliczanie, tryby, kliknięcia folder/menu i Nie przeszkadzać; listy w docs/TESTY-PAROWANIA.md oraz docs/TESTY-POWIADOMIEN.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R8: Idle po transferach, 600,01 s, WS maks. 14,410 MB, CPU 0,0000% jednego rdzenia, 594 próbki; OK. Historia 100 000 odbiorów.
- R8: Transfer, 90,01 s, WS maks. 19,743 MB, szczyt 19,837 MB; pamięć OK. 341 testów Rust, 0 pominiętych, EXE 2761216 bajtów; szybkość niezaliczona; docs/TESTY-ZASOBOW.md.
- R5: 14 nowych testów zasobnika, 60 natywnie załadowanych wariantów DPI i 67 ramek zgodnych z generatorem w PE; 1000 aktualizacji → 1 komunikat UI, test sprzecznych motywów systemu/aplikacji i odtwarzania ikony.
- R5 część 1/3: konfiguracja, sekrety i foldery Windows mają 22 nowe kontrole; 6 granic publikacji tożsamości, rzeczywiste DPAPI i restart, OneDrive dla różnych zapisów ścieżki; mapa docs/TESTY-DANYCH.md.
- R3/R8: indeks 100 000 odbiorów zajmuje 1 600 000 bajtów; dokładne SHA-256 weryfikuje kandydatów i kolizje; docs/TESTY-ODBIOROW.md.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-171/D-179: osobne wyniki strumienia z przygotowanego źródła i całej operacji; sync_all pozostaje wymagane. Transfer wymaga stabilnego 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica przez publiczne DWM od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
