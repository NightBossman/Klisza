# STATUS — Klisza / Ciemnia

Wersja: 0.3.2 (sprawdzona lokalnie, przed publikacją) · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: R12 · Weryfikacja wydania 0.3.2

## Kategorie
A ✅ · P ✅ · R ✅ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R12 (2026-10-14): PPM i mapa albumów poprawione; 367 testów Rust + 4 instrumentowane, Android debug/release/test/lint, release, fmt/clippy, guard, generatory i PE/67 ramek przeszły. EXE 2801152 B; D-195–197, docs/TESTY-UKLADOW.md. Publikacja 0.3.2 przed zamknięciem.
- R11 poprawka CI (2026-10-13): odtworzono i usunięto Windows 10053 przy ponownym PUT odrzuconego pliku. Regresja F3/C2/C3/C4/C6 i pauzy/parowania, 356 testów Rust, release, fmt/clippy, guard, generatory i 9 kontroli PE przeszły lokalnie. D-194, docs/TESTY-PROTOKOLU.md; istniejące v0.3.1 bez ponownej publikacji.
- R11 (2026-10-13): menu działa z LPM/PPM, dwuklik otwiera folder; „O programie Ciemnia” ma tytuł, ikony, czytelne licencje i odnośniki. 355 testów Rust, Android i kontrole release przeszły; v0.3.1 wydana, CI i workflow 38410769952 zakończone sukcesem. D-192/D-193, docs/TESTY-ZASOBNIKA.md.
- R10 część 3/3 (2026-10-13): indeks 800 000 B, Transfer 17,469 MB, pełny Idle 14,246 MB / CPU 0,000000% zaliczone według D-190/D-191. 352 testy Rust + 4 instrumentowane, Android, narzędzia i CI 5f113f3 przeszły. R10/R zamknięte; wydanie v0.3.0 i jego CI przeszły; docs/TESTY-ZASOBOW.md.
- R10 diagnoza (2026-10-13): przekroczenie spoczynku wynikało z warunków pomiaru; R8 w tych samych warunkach miało tyle samo. D-190 wskazała konto/pulpit właściciela z ikoną, drugie uruchomienie i blokadę obcych bibliotek.
- R10 część 2/3 (2026-10-13): jedyna seria UPLOAD 1 GiB 318,464 / 313,278 / 302,470 MB/s, długości i niezależne SHA-256 zgodne; szybkość zaliczona, bez poprawki zapasowej.
- R10 część 1/3 (2026-10-12): sesja zapisu między PUT, bariera zapisu/SHA-256, wszystkie zamknięcia i limit dwóch sesji; Windows/HTTPS, restart i prefiks zgodne (D-187/D-188).
- R9 (2026-10-12): zamknięty w zakresie diagnostyki; ponowne otwieranie co 8 MiB obniżało zapis/SHA-256 z 288,7–346,9 do 202,1–203,6 MB/s. Szybkość i zamknięcie R przekazano do R10 (D-187).

## Następne
- R12: obsługa rzeczywistego PPM, poprawki mapy albumów i ścieżek potwierdzone w review; potem B1.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- PPM naprawiony i zapisany; 15 natywnych testów zasobnika przeszło poza piaskownicą.
- Mapa albumów: zapis tylko po zmianie, cofanie jednego wpisu, folder przed mapą, limit nazw i walidacja duplikatów.
- Daty są już walidowane jako ASCII; usunięto indeksowanie napisu i zbędną alokację.
- Nazwy urządzeń z cyframi ¹/²/³ i nazwa folderu danych zabezpieczone; ścieżki kanoniczne już działały poprawnie.
- Odmowę rename na folder danych E-C5 zachowano; pełna regresja zaliczona: 367 testów Rust bez pominięć.
- Wszystkie kontrole lokalne zaliczone, EXE 2801152 B. Pozostało push/tag, wynik workflow, sprzątanie target i zamknięcie.

## Zadania właściciela (najwyżej 5)
- Po publikacji uruchom EXE v0.3.2 i sprawdź PPM (menu od razu), LPM (menu po terminie dwukliku) i dwuklik (folder); docs/TESTY-UKLADOW.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R11: wydane EXE 2793984 B, APK 1277569 B; poprawka CI: build EXE 2794496 B, target 5351902367 B wyczyszczono. Wcześniejsze target 11100677908 B i duże BMP również usunięte; zostały małe PNG i raporty.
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
