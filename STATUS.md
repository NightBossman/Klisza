# STATUS — Klisza / Ciemnia

Wersja: 0.4.0 (ukończona; publikacja przez v0.4.0) · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: C1 · System projektowy — tokeny gotowe, trwa podłączanie ustawień

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- B6 · część 3/3 (2026-10-16): EXIF z pliku, atomowe ukończenie, kolejka widoczne → najnowsze → pozostałe, dwie drogi WorkManagera OR i nadrabianie przy otwarciu. 44 JVM, 80 telefonu (18 nowych), 374 Rust; wszystkie warianty/buildy, lint, granice, fmt/clippy, guard, generatory, podpis/R8/profil APK, PE i 22 testy wydań OK. D-220–222, docs/TESTY-WZBOGACANIA.md; B ukończona, wspólna wersja 0.4.0.
- B6 · część 2/3 (2026-10-16): formaty z sygnatur, wymiary/orientacja, ThumbHash, trwałe etykiety i ikony źródeł oraz zapis dla tej samej wersji pliku bez migracji. 44 JVM (9 nowych), 62 telefonu (11 nowych), 374 Rust; wszystkie buildy/lint/granice, release Ciemni, fmt/clippy, guard, generatory i PE OK. D-217–219, docs/TESTY-METADANYCH.md; testy strażnika powtórzono po poprawieniu izolacji katalogu tymczasowego.
- B6 · część 1/3 (2026-10-16): DatePolicy, ścisłe parsery nazw/surowego EXIF, podejrzane daty, precyzja i zmiana czasu; synchronizacja i migracja 1→2→3 bez ponownego skanu. 35 JVM (19 nowych), 51 telefonu (4 nowe), 374 Rust; buildy/lint/granice, release Ciemni, fmt/clippy, guard i generatory OK. D-214–216, docs/TESTY-DAT.md; naprawiony stary test anulowania folderu Windows.
- B5 (2026-10-16): klasy folderów, migracja 1→2, stałe ID/retencja 90 dni i atomowe oznaczanie; opcjonalna siatka wyboru w pierwszym starcie/Ustawieniach, okładki i cofnięcie. 47 testów telefonu (14 nowych), dodatkowo 9 po poprawce błędu, 16 JVM i 374 Rust; wszystkie buildy, lint, granice, fmt, guard i generatory OK. D-211–213, docs/TESTY-ALBUMOW.md.
- B4 (2026-10-15): pierwszy odczyt porcjami, przyrostowe generacje, obserwator 300 ms, wykrywanie braków, reaktywne liczniki/okładki, rzeczywiste Gotowe i izolowany indeks benchmark. 33 testy telefonu (11 nowych), 11 JVM, 374 Rust; debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory przeszły. D-209/D-210, docs/TESTY-SYNCHRONIZACJI.md.
- B3 (2026-10-15): prowadzony start i ponowne sprawdzenie, obowiązkowe oba dostępy do mediów, opcjonalne dostępy/MIUI, zapasowe panele, trwałe potwierdzenia i ochrona po odebraniu uprawnień. 22 testy telefonu (8 nowych), 11 JVM, 374 Rust; debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory przeszły. Rzeczywiste panele i odmowa na POCO OK; D-206–208, docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md.
- B2 (2026-10-15): Room 1 z 14 tabelami, stałe ID i ścisłe konflikty, eksport schematu bez migracji destrukcyjnej; DataStore z 23 polami i wspólne zależności aplikacji. 14 testów telefonu (10 nowych), 8 JVM, 374 Rust, buildy debug/release/obu benchmark, lint, granice modułów, fmt, guard i generatory przeszły. D-203–205, docs/TESTY-INDEKSU.md.
- B1 (2026-10-14): generator 87 plików/7 formatów, EXIF, wszystkie wzorce nazw i pamięć podręczna gry; źródło 10 000 prywatnych plików/URI dla benchmark. 374 testy Rust, 8 JVM, buildy Androida, lint, fmt/clippy, guard i generatory przeszły. 4 testy instrumentacyjne przeszły po instalacji adb --no-streaming; opcje MIUI były włączone. D-200–202, tools/demo-media/README.md.

## Następne
- C1: motywy, kolory, typografia, kształty, haptyka, polskie formatowanie i test kontrastu zgodnie z DESIGN.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- C1: tokeny, motywy, trwałe ustawienia wyglądu, paski systemowe, polskie zasoby, kształty i haptyka gotowe; D-223/D-224.
- Testy modułów i assembleDebug OK. Na POCO 12 testów ustawień/stanu przeszło; późniejszą instalację podglądów MIUI odrzuciło dwa razy (opcje USB wcześniej potwierdzone).
- Zostały: pełna regresja/buildy/lint, ponowienie końcowych testów telefonu po odblokowaniu MIUI, kontrola podglądów, mapa wymagań, sprzątanie i zamknięcie C1.
## Zadania właściciela (najwyżej 5)
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md.
- Odbierz B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md i TESTY-SYNCHRONIZACJI.md. Dialog części zdjęć wymaga Androida 14+.
- B6: opcjonalnie podaj samą prawdziwą nazwę pliku Screenrecorder; docs/TESTY-DAT.md. Przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie aplikacji i przerwie MIUI lub zmianie zasilania; docs/TESTY-WZBOGACANIA.md.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)
- B6 3/3: APK release 2614649 B, EXE 2805760 B. Target 7361548881 B (>5 GB) wyczyszczono; po guardzie 25886785 B. Usunięto 99578 KiB syntetycznych mediów debug, dwa podglądy, puste foldery i własny katalog tymczasowy Rust; MediaStore ma 0 testowych wpisów. Pod local/b6-enrichment/ tylko małe logi/JSON, bez mediów/EXE/worktree.
- B6 2/3: APK release 2383914 B (podpis i licencja ThumbHash OK); EXE 2805760 B; target 4639149858 B (<5 GB). Usunięto 99578 KiB syntetycznych mediów debug, testowe wpisy MediaStore/puste foldery i własne katalogi tymczasowe Rust poza repo i pod local/; zostały małe logi/JSON, bez kopii mediów/EXE ani worktree.
- B6 1/3: APK release 2382356 B; target 5825120539 B (>5 GB) wyczyszczono, po guardzie 25882711 B. Usunięto 99582 KiB syntetycznych plików debug, testowe wpisy MediaStore/puste foldery i wszystkie własne katalogi tymczasowe Rust; zostały małe logi, bez kopii mediów/EXE ani worktree.
- B5: APK release 2365972 B; target 4370319268 B (<5 GB). Usunięto syntetyczne pliki debug (99578 KiB), testowe wpisy MediaStore/puste foldery, podglądy i oba własne katalogi tymczasowe Rust; zostały małe logi, bez kopii mediów/EXE i worktree.
- B4: APK release 2134748 B; target 4364900966 B (<5 GB). Usunięto syntetyczne pliki debug (99578 KiB), wszystkie demonstracyjne wpisy MediaStore i puste foldery oraz własny katalog tymczasowy Rust; zostały małe logi, bez kopii mediów/EXE i worktree.
- B3: APK release 2052664 B; target 5086494765 B (>5 GB) wyczyszczono, po guardzie 25882719 B. Usunięto dane syntetyczne telefonu (99578 KiB), własny katalog tymczasowy Rust i zrzut powitania; zostały małe logi/skrypt, bez kopii mediów/EXE i worktree.

## Znane odstępstwa od planu (najwyżej 8)
- D-220: enrichmentVersion = 1 obejmuje podstawowe metadane B6; hash percepcyjny, jasność i laplasjan z KL-INDEKS-5 powstają w wyodrębnionym H1, SHA-256 w H1/T3. Prezentacja podglądów/Szczegółów w C3/D3.
- D-211/D-212: migracja jednorazowo uzupełnia właściciela pliku pełnym odczytem. Bez dostępu do wszystkich plików brak mediów nie potwierdza braku folderu; retencja może zacząć się później. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.
- D-209: Android 13 wymaga liniowego porównania samych ID do wykrywania usunięć po przerwie procesu. Pełne metadane są pobierane tylko przy pierwszym odczycie lub zmianie wersji; później przyrostowo. Zmiana wersji odłącza stare ID, bez zgadywania tożsamości po nazwie.
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-181/D-187: R8 zamknięty w zakresie zasobów i narzędzi, R9 diagnostyki; R10 przejął szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta; bramka CPU <15% i RAM ≥2 GB, bez powtórek.
- D-171/D-179: osobne wyniki strumienia i trwałej operacji; sync_all pozostaje wymagane, próg strumienia 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern i trash; API Kotlin zachowuje nazwy z DESIGN.

## Dług techniczny (najwyżej 5)
- brak
