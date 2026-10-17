# STATUS — Klisza / Ciemnia

Wersja: 0.4.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: C3 · część 2/3 — w toku

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- C3 · część 1/3 (2026-10-17): siatka 4 kolumn z lekkiej projekcji Room; sprzętowe miniatury 270/135/90 px, RAM/dysk LRU, anulowanie poza viewportem i RESUMED oraz widoczność dla B6. 58 JVM, 114 telefonu (15 nowych), wszystkie buildy Androida, lint/granice i guard OK; oba motywy przy 200% obejrzano, release zainstalowano. D-227–229 i docs/TESTY-SIATKI.md; wersja 0.4.0.
- C2 (2026-10-16): wspólny stan nawigacji i wstecz, pager Zdjęcia/Albumy, przewijany pasek, menu/Ustawienia i niesparowana Ciemnia; pełne etykiety przy 200%. 55 JVM, 99 telefonu (10 nowych), 374 Rust; wszystkie buildy/lint/granice, fmt/clippy, guard, generatory, podpis/profil APK, PE i 22 kontrole wydań OK. D-225/D-226, docs/TESTY-NAWIGACJI.md; release na telefonie, wersja 0.4.0.
- C1 (2026-10-16): pełne motywy/tokeny, Instrument Sans/tnum, kształty/morfowanie, haptyka i polskie formatowanie; trwały wybór motywu/tapety i paski systemowe. 55 JVM (11 nowych), 89 telefonu (9 nowych), 374 Rust; wszystkie buildy/lint/granice, fmt/clippy, guard, generatory, podpis/font/profil APK, PE i wydania OK. D-223/D-224, docs/TESTY-SYSTEMU-PROJEKTOWEGO.md; release na telefonie.
- B6 · część 3/3 (2026-10-16): EXIF z pliku, atomowe ukończenie, kolejka widoczne → najnowsze → pozostałe, dwie drogi WorkManagera OR i nadrabianie przy otwarciu. 44 JVM, 80 telefonu (18 nowych), 374 Rust; wszystkie warianty/buildy, lint, granice, fmt/clippy, guard, generatory, podpis/R8/profil APK, PE i 22 testy wydań OK. D-220–222, docs/TESTY-WZBOGACANIA.md; B ukończona, wspólna wersja 0.4.0.
- B6 · część 2/3 (2026-10-16): formaty z sygnatur, wymiary/orientacja, ThumbHash, trwałe etykiety i ikony źródeł oraz zapis dla tej samej wersji pliku bez migracji. 44 JVM (9 nowych), 62 telefonu (11 nowych), 374 Rust; wszystkie buildy/lint/granice, release Ciemni, fmt/clippy, guard, generatory i PE OK. D-217–219, docs/TESTY-METADANYCH.md; testy strażnika powtórzono po poprawieniu izolacji katalogu tymczasowego.
- B6 · część 1/3 (2026-10-16): DatePolicy, ścisłe parsery nazw/surowego EXIF, podejrzane daty, precyzja i zmiana czasu; synchronizacja i migracja 1→2→3 bez ponownego skanu. 35 JVM (19 nowych), 51 telefonu (4 nowe), 374 Rust; buildy/lint/granice, release Ciemni, fmt/clippy, guard i generatory OK. D-214–216, docs/TESTY-DAT.md; naprawiony stary test anulowania folderu Windows.
- B5 (2026-10-16): klasy folderów, migracja 1→2, stałe ID/retencja 90 dni i atomowe oznaczanie; opcjonalna siatka wyboru w pierwszym starcie/Ustawieniach, okładki i cofnięcie. 47 testów telefonu (14 nowych), dodatkowo 9 po poprawce błędu, 16 JVM i 374 Rust; wszystkie buildy, lint, granice, fmt, guard i generatory OK. D-211–213, docs/TESTY-ALBUMOW.md.
- B4 (2026-10-15): pierwszy odczyt porcjami, przyrostowe generacje, obserwator 300 ms, wykrywanie braków, reaktywne liczniki/okładki, rzeczywiste Gotowe i izolowany indeks benchmark. 33 testy telefonu (11 nowych), 11 JVM, 374 Rust; debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory przeszły. D-209/D-210, docs/TESTY-SYNCHRONIZACJI.md.

## Następne
- C3 · część 2/3: wspólne gęstości 4/8/12, szczypanie z punktem zaczepienia, animacja przeskoku i trwałe ustawienie.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- C3 2/3: ustawienie 4/8/12 jest w commicie 9b16d9e. Bieżący krok dodaje GridZoom/GridPinch, animację i testy; D-230/D-231, docs/TESTY-SIATKI.md.
- Gesty i zapis przeszły 13 testów telefonu (8 GridPinchTest, 5 OnboardingStateTest), geometria 3 nowe JVM; build debug/test i guard OK. Poprawka czeka na nowy maxSpan przed scrollToItem. Została pełna regresja Androida, instalacja release i sprzątanie.
- ThumbHash/prefetch/próg szybkości dopiero w 3/3. Lokalne buildy: cytowany argument '-Pkotlin.compiler.execution.strategy=in-process'. Logi bieżącej części: local/c3-density/.
- D-229: pełna regresja dotyczy zmienianej platformy; nie uruchamiaj ponownie Rust przy samej siatce Androida.
- Trzy commity C3 są lokalnie; automatyczny przegląd dwukrotnie zablokował push do prywatnego NightBossman/Klisza. Potrzebna jawna zgoda właściciela na ten adres.

## Zadania właściciela (najwyżej 5)
- C3: zatwierdź push do https://github.com/NightBossman/Klisza (blokada automatycznego przeglądu). C3/C2/C1: odbierz siatkę 4 kolumn, zdjęcia/klatki filmów, pasek i powrót do przewinięcia po Ustawieniach/Albumach oraz oba motywy, tekst 200% i czytnik (docs/TESTY-SIATKI.md). Release jest zainstalowany. Nadal odbiór nawigacji i Wyglądu według docs/TESTY-NAWIGACJI.md i docs/TESTY-SYSTEMU-PROJEKTOWEGO.md. Podgląd po dotknięciu dochodzi w D1, szczypanie w C3 2/3.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B6: opcjonalnie podaj samą prawdziwą nazwę pliku Screenrecorder; docs/TESTY-DAT.md. Przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie aplikacji i przerwie MIUI lub zmianie zasilania; docs/TESTY-WZBOGACANIA.md.
- Odbierz B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md i TESTY-SYNCHRONIZACJI.md. Dialog części zdjęć wymaga Androida 14+.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)
- C3 1/3: APK release 2746937 B; target 4605671380 B (<5 GB). Usunięto 99578 KiB syntetycznych mediów debug, 328 KiB cache, 11 podglądów i puste foldery telefonu, dwa lokalne PNG i własny Temp Rust; MediaStore ma 0 wpisów testowych. Pod local/c3-grid/ tylko mały JSON i logi, bez mediów/EXE/worktree.
- C2: APK release 2730241 B, EXE 2805760 B; target 6368348050 B (>5 GB) wyczyszczono, po guardzie 25886787 B. Usunięto 99578 KiB syntetycznych mediów debug, dziewięć podglądów i cztery puste foldery telefonu, cztery lokalne PNG oraz własny Temp Rust; MediaStore ma 0 testowych wpisów. Pod local/c2-navigation/ tylko małe logi/JSON, bez mediów/EXE/worktree.
- C1: APK release 2664213 B, EXE 2805760 B; target 2341221884 B (<5 GB). Usunięto 99578 KiB syntetycznych plików debug, pięć podglądów telefonu, trzy puste foldery, lokalne podglądy/JAR i własny Temp Rust; MediaStore ma 0 testowych wpisów. Pod local/c1-design/ tylko małe logi/JSON, bez mediów/EXE/worktree.
- B6 3/3: APK release 2614649 B, EXE 2805760 B. Target 7361548881 B (>5 GB) wyczyszczono; po guardzie 25886785 B. Usunięto 99578 KiB syntetycznych mediów debug, dwa podglądy, puste foldery i własny katalog tymczasowy Rust; MediaStore ma 0 testowych wpisów. Pod local/b6-enrichment/ tylko małe logi/JSON, bez mediów/EXE/worktree.
- B6 2/3: APK release 2383914 B (podpis i licencja ThumbHash OK); EXE 2805760 B; target 4639149858 B (<5 GB). Usunięto 99578 KiB syntetycznych mediów debug, testowe wpisy MediaStore/puste foldery i własne katalogi tymczasowe Rust poza repo i pod local/; zostały małe logi/JSON, bez kopii mediów/EXE ani worktree.
- B6 1/3: APK release 2382356 B; target 5825120539 B (>5 GB) wyczyszczono, po guardzie 25882711 B. Usunięto 99582 KiB syntetycznych plików debug, testowe wpisy MediaStore/puste foldery i wszystkie własne katalogi tymczasowe Rust; zostały małe logi, bez kopii mediów/EXE ani worktree.

## Znane odstępstwa od planu (najwyżej 8)
- D-220: enrichmentVersion = 1 obejmuje podstawowe metadane B6; hash percepcyjny, jasność i laplasjan z KL-INDEKS-5 powstają w wyodrębnionym H1, SHA-256 w H1/T3. Prezentacja podglądów/Szczegółów w C3/D3.
- D-211/D-212: migracja jednorazowo uzupełnia właściciela pliku pełnym odczytem. Bez dostępu do wszystkich plików brak mediów nie potwierdza braku folderu; retencja może zacząć się później. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.
- D-209: Android 13 wymaga liniowego porównania samych ID do wykrywania usunięć po przerwie procesu. Pełne metadane są pobierane tylko przy pierwszym odczycie lub zmianie wersji; później przyrostowo. Zmiana wersji odłącza stare ID, bez zgadywania tożsamości po nazwie.
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-181/D-187: R8 zamknięty w zakresie zasobów i narzędzi, R9 diagnostyki; R10 przejął szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta; bramka CPU <15% i RAM ≥2 GB, bez powtórek.
- D-171/D-179: osobne wyniki strumienia i trwałej operacji; sync_all pozostaje wymagane, próg strumienia 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica od Windows 11 22H2, na starszych systemach tło jednolite.
- D-225–228: menu dodaje Sprzątacz/Statystyki w H2/G1, Albumy w E1; powyżej 130% tekstu pasek ma dwa wiersze. Miniatury używają adaptera systemowego zamiast Coil 3, zgodnie z dopuszczoną zamianą D-020 i uzasadnieniem D-227.

## Dług techniczny (najwyżej 5)
- brak
