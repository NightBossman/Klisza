# STATUS — Klisza / Ciemnia

Wersja: 0.3.0 (kontrole zaliczone; publikacja w toku) · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: R10 · część 3/3 — zasoby D-190 zaliczone; pozostało wydanie i końcowy zapis stanu

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R10 część 3/3 (2026-10-13): indeks 800 000 B, Transfer 17,469 MB, pełny Idle 14,246 MB / CPU 0,000000% zaliczone według D-190/D-191. 352 testy Rust + 4 instrumentowane, Android, narzędzia i CI 5f113f3 przeszły. Publikacja 0.3.0 w toku; docs/TESTY-ZASOBOW.md.
- R10 diagnoza (2026-10-13): przekroczenie spoczynku wynikało z warunków pomiaru; R8 w tych samych warunkach miało tyle samo. D-190 wskazała konto/pulpit właściciela z ikoną, drugie uruchomienie i blokadę obcych bibliotek.
- R10 część 2/3 (2026-10-13): jedyna seria UPLOAD 1 GiB 318,464 / 313,278 / 302,470 MB/s, długości i niezależne SHA-256 zgodne; szybkość zaliczona, bez poprawki zapasowej.
- R10 część 1/3 (2026-10-12): sesja zapisu między PUT, bariera zapisu/SHA-256, wszystkie zamknięcia i limit dwóch sesji; Windows/HTTPS, restart i prefiks zgodne (D-187/D-188).
- R9 (2026-10-12): zamknięty w zakresie diagnostyki; ponowne otwieranie co 8 MiB obniżało zapis/SHA-256 z 288,7–346,9 do 202,1–203,6 MB/s. Szybkość i zamknięcie R przekazano do R10 (D-187).

## Następne
- Dokończ publikację 0.3.0 przez tag v0.3.0; po potwierdzeniu wydania zamknij R10/R i wskaż B1 · Dane demonstracyjne.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- D-191 i pełna regresja gotowe; CI 5f113f3 zielone. Pomiary D-190 zaliczone: Transfer 17,469 MB, Idle 14,246 MB / CPU 0,000000%, rzeczywiste 600 s. Nie powtarzaj pomiarów ani szybkości.
- Sonda normalnie zatrzymana, duże dane i kopia EXE usunięte. Wyniki: docs/TESTY-ZASOBOW.md i local/ws-diag/r10-d190-final/.
- Pozostał tag/zweryfikowane wydanie 0.3.0, końcowy wynik w LOOP-1, wyczyszczenie Przekazania i push. Sprawdź target: ponad 5 GB wymaga cargo clean.

## Zadania właściciela (najwyżej 5)
- Odbierz kategorię R: 11 punktów w docs/plans/LOOP-1.md — start/powitanie i zapora, menu/foldery, motyw i restart Eksploratora, druga instancja, aktualizacja, autostart, wybudzenie/sieć i okno parowania. Szczegóły: docs/TESTY-CYKLU-ZYCIA.md, docs/TESTY-PAROWANIA.md i docs/TESTY-POWIADOMIEN.md; skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R10 D-190: Transfer 90,007 s / 785 próbek / szczyt 17,469 MB; Idle 600,004 s / 594 próbek / WS maks. 14,246 MB / CPU 0,000000%; limity zaliczone. Drugie uruchomienie z ikoną, wyłącznie biblioteki Microsoftu; docs/TESTY-ZASOBOW.md.
- R10 końcowy UPLOAD: 310,844 MB/s strumienia, 135,911 MB/s trwałego odbioru (7,900 s), 1 GiB i SHA-256 OK. CPU przed próbą 7,7%, RAM 7,551 GB; EXE 2782720 B.
- R10 2/3: 318,464 / 313,278 / 302,470 MB/s strumienia; trwały odbiór 102,596 / 107,561 / 122,910 MB/s; długości/SHA-256 OK.
- R10 D-191: indeks 100 000 odbiorów 800 000 B; pełne SHA-256, kolizje i historia poza u32::MAX sprawdzone; docs/TESTY-ODBIOROW.md.
- Sprzątanie sondy: wolne przed 25,043 GB, po 25,045 GB; różnica 2568192 B. Duże dane usunięte.

## Znane odstępstwa od planu (najwyżej 8)
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-187: R9 zamknięty w zakresie diagnostyki; R10 przejął szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta; bramka CPU <15% i RAM ≥2 GB, bez powtórek.
- D-181: R8 zamknięty w zakresie zasobów i narzędzi; szybkość przekazano do R9, potem R10.
- D-171/D-179: osobne wyniki strumienia i trwałej operacji; sync_all pozostaje wymagane, próg strumienia 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern i trash; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 ponowić po odblokowaniu instalacji w MIUI.

## Dług techniczny (najwyżej 5)
- brak
