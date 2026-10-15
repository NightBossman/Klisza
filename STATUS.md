# STATUS — Klisza / Ciemnia

Wersja: 0.3.3 (wydana) · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: B4 · Synchronizacja — w toku

## Kategorie
A ✅ · P ✅ · R ✅ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- B3 (2026-10-15): prowadzony start i ponowne sprawdzenie, obowiązkowe oba dostępy do mediów, opcjonalne dostępy/MIUI, zapasowe panele, trwałe potwierdzenia i ochrona po odebraniu uprawnień. 22 testy telefonu (8 nowych), 11 JVM, 374 Rust; debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory przeszły. Rzeczywiste panele i odmowa na POCO OK; D-206–208, docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md.
- B2 (2026-10-15): Room 1 z 14 tabelami, stałe ID i ścisłe konflikty, eksport schematu bez migracji destrukcyjnej; DataStore z 23 polami i wspólne zależności aplikacji. 14 testów telefonu (10 nowych), 8 JVM, 374 Rust, buildy debug/release/obu benchmark, lint, granice modułów, fmt, guard i generatory przeszły. D-203–205, docs/TESTY-INDEKSU.md.
- B1 (2026-10-14): generator 87 plików/7 formatów, EXIF, wszystkie wzorce nazw i pamięć podręczna gry; źródło 10 000 prywatnych plików/URI dla benchmark. 374 testy Rust, 8 JVM, buildy Androida, lint, fmt/clippy, guard i generatory przeszły. 4 testy instrumentacyjne przeszły po instalacji adb --no-streaming; opcje MIUI były włączone. D-200–202, tools/demo-media/README.md.
- R13 (2026-10-14): zdarzenia ikony z Eksploratora (SendNotifyMessage) budzą pętlę GetMessageW, zamknięte menu nie wraca. 371 testów Rust, release, fmt/clippy, guard, generatory i PE przeszły. v0.3.3 wydana na polecenie właściciela; CI fc279ce i workflow 38556328446 zielone. D-199, docs/TESTY-ZASOBNIKA.md.
- R12 poprawka review (2026-10-14): runtime.rs bez fałszywego E-X1 przy anulowaniu po awarii nasłuchu i bez paniki parowania; obsługa poleceń wydzielona, CI uruchamia cały tests/server.rs z test-faults, README opisuje 0.3.2. 369 testów Rust, release, fmt/clippy i guard przeszły. D-198.
- R12 (2026-10-14): PPM i mapa albumów poprawione; 367 testów Rust + 4 instrumentowane, Android, release, fmt/clippy, guard, generatory i PE/67 ramek przeszły. CI 2e563bd oraz workflow 38501262788 zielone; v0.3.2 wydana. D-195–197, docs/TESTY-UKLADOW.md.
- R11 poprawka CI (2026-10-13): odtworzono i usunięto Windows 10053 przy ponownym PUT odrzuconego pliku. Regresja F3/C2/C3/C4/C6 i pauzy/parowania, 356 testów Rust, release, fmt/clippy, guard, generatory i 9 kontroli PE przeszły lokalnie. D-194, docs/TESTY-PROTOKOLU.md; istniejące v0.3.1 bez ponownej publikacji.
- R11 (2026-10-13): menu działa z LPM/PPM, dwuklik otwiera folder; „O programie Ciemnia” ma tytuł, ikony, czytelne licencje i odnośniki. 355 testów Rust, Android i kontrole release przeszły; v0.3.1 wydana, CI i workflow 38410769952 zakończone sukcesem. D-192/D-193, docs/TESTY-ZASOBNIKA.md.

## Następne
- B4 · Synchronizacja (KL-INDEKS-2 do KL-INDEKS-4): przyrostowe zmiany MediaStore; podłącz rzeczywisty InitialIndexState do Gotowe (D-207). Test telefonu: dodanie, usunięcie i przeniesienie bez pełnego skanu.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- B4: rdzeń, adapter MediaStore, obserwator 300 ms, Gotowe/licznik i izolowany indeks benchmark są podłączone; D-209/D-210.
- Debug/instrumentacja i 10 testów B4 OK, w tym rzeczywiste dodanie/przeniesienie/usunięcie, kosz/pending oraz 10 000 rekordów. Poprawiono podwójne sprzątanie testu.
- Pozostała pełna regresja Android/Rust, lint, generatory, końcowe sprzątanie i zamknięcie etapu; docs/TESTY-SYNCHRONIZACJI.md.

## Zadania właściciela (najwyżej 5)
- Odbierz B3 w Kliszy debug: wygląd i tekst 200%, trzy panele/potwierdzenia MIUI, ponowne otwarcie z Ustawień, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md. Dialog wyboru części zdjęć na Androidzie 14+ wymaga późniejszej kontroli poza referencją Android 13. Indeksowanie i wynik po B4, foldery po B5, banery przy wdrożeniu odpowiednich funkcji.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)
- B3: APK release 2052664 B; target 5086494765 B (>5 GB) wyczyszczono, po guardzie 25882719 B. Usunięto dane syntetyczne telefonu (99578 KiB), własny katalog tymczasowy Rust i zrzut powitania; zostały małe logi/skrypt, bez kopii mediów/EXE i worktree.
- B2: APK release 1572812 B; target 3994285183 B (<5 GB). Usunięto 10 000 syntetycznych plików telefonu (99578 KiB według du) i oba puste katalogi tymczasowe testów; zostały małe logi, bez kopii mediów/EXE ani worktree.
- B1: 87 plików, 515518 B; wszystkie zdekodowane przez FFmpeg, wzorce filmów powtarzalne. APK release bez danych, biblioteka release bez klas syntetycznych. Target 5060730412 B wyczyszczono (>5 GB), po guardzie 25882706 B; wygenerowane zestawy i prywatne dane testowe telefonu usunięto, zostały małe raporty.
- R13: pętla Runtime z dostarczaniem jak w Eksploratorze — przed poprawką PPM/klawiatura bez menu w 2 s, LPM 530 ms; po poprawce PPM 6–27 ms, klawiatura 7 ms, LPM 502 ms. Wydane EXE 2805760 B, APK 1277569 B; lokalny EXE 2801664 B. Target 25882711 B, bez dużych danych sesji.
- R12: wydane EXE 2805248 B, APK 1277569 B; lokalny EXE 2801152 B. Target 8137353484 B wyczyszczono; demonstracyjne BMP z testów usunięto, zostały małe raporty/logi.
- R10 D-190: Transfer 90,007 s / 785 próbek / szczyt 17,469 MB; Idle 600,004 s / 594 próbek / WS maks. 14,246 MB / CPU 0,000000%; limity zaliczone. Drugie uruchomienie z ikoną, wyłącznie biblioteki Microsoftu; docs/TESTY-ZASOBOW.md.

## Znane odstępstwa od planu (najwyżej 8)
- D-207: B3 prezentuje stany pierwszego indeksowania; rzeczywisty postęp/liczbę podłączy B4. Do tego czasu Gotowe zamyka sprawdzanie uprawnień, a Zdjęcia mają stan pusty; siatka w C3, wybór folderów w B5.
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-187: R9 zamknięty w zakresie diagnostyki; R10 przejął szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta; bramka CPU <15% i RAM ≥2 GB, bez powtórek.
- D-181: R8 zamknięty w zakresie zasobów i narzędzi; szybkość przekazano do R9, potem R10.
- D-171/D-179: osobne wyniki strumienia i trwałej operacji; sync_all pozostaje wymagane, próg strumienia 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern i trash; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.

## Dług techniczny (najwyżej 5)
- brak
