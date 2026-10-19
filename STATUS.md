# STATUS — Klisza / Ciemnia

Wersja: 0.4.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: C4 · część 2/2 — w toku

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- C4 · część 1/2 (2026-10-18): nagłówki dni 4 / miesięcy 8/12, polskie etykiety i Bez daty; grupy od lewej, kotwica pionowa, mapowanie widoczności/prefetch i osobne kolejki gęstości. 73 JVM, 140 telefonu i 10 powtórzonych C4; debug/release/oba benchmark, lint/granice i guard OK. Sześć podglądów 200% obejrzano, release zainstalowano. D-234/D-235 i docs/TESTY-WSTEGI.md; wersja 0.4.0.
- C3 · część 3/3 (2026-10-18): ThumbHash z indeksu, trzy rzędy wyprzedzenia, pierwszeństwo widocznych i pauza 6/6/4 rzędów/s z pomiaru release. 66 JVM, 130 telefonu, debug/release/oba benchmark, lint/granice i guard OK; dwa podglądy przy 200% obejrzano, release zainstalowano. D-232/D-233 i docs/TESTY-SIATKI.md; C3 ukończony, wersja 0.4.0.
- C3 · część 2/3 (2026-10-17): wspólne 4/8/12 w Wyglądzie i gestach, punkt zaczepienia w obu osiach, animacja na istniejących bitmapach i trwały zapis. 61 JVM, 124 telefonu (10 nowych), debug/release/oba benchmark, lint/granice i guard OK; sześć podglądów przy 200% obejrzano, release zainstalowano. D-230/D-231 i docs/TESTY-SIATKI.md; wersja 0.4.0.
- C3 · część 1/3 (2026-10-17): siatka 4 kolumn z lekkiej projekcji Room; sprzętowe miniatury 270/135/90 px, RAM/dysk LRU, anulowanie poza viewportem i RESUMED oraz widoczność dla B6. 58 JVM, 114 telefonu (15 nowych), wszystkie buildy Androida, lint/granice i guard OK; oba motywy przy 200% obejrzano, release zainstalowano. D-227–229 i docs/TESTY-SIATKI.md; wersja 0.4.0.
- C2 (2026-10-16): wspólny stan nawigacji i wstecz, pager Zdjęcia/Albumy, przewijany pasek, menu/Ustawienia i niesparowana Ciemnia; pełne etykiety przy 200%. 55 JVM, 99 telefonu (10 nowych), 374 Rust; wszystkie buildy/lint/granice, fmt/clippy, guard, generatory, podpis/profil APK, PE i 22 kontrole wydań OK. D-225/D-226, docs/TESTY-NAWIGACJI.md; release na telefonie, wersja 0.4.0.
- C1 (2026-10-16): pełne motywy/tokeny, Instrument Sans/tnum, kształty/morfowanie, haptyka i polskie formatowanie; trwały wybór motywu/tapety i paski systemowe. 55 JVM (11 nowych), 89 telefonu (9 nowych), 374 Rust; wszystkie buildy/lint/granice, fmt/clippy, guard, generatory, podpis/font/profil APK, PE i wydania OK. D-223/D-224, docs/TESTY-SYSTEMU-PROJEKTOWEGO.md; release na telefonie.
- B6 · część 3/3 (2026-10-16): EXIF z pliku, atomowe ukończenie, kolejka widoczne → najnowsze → pozostałe, dwie drogi WorkManagera OR i nadrabianie przy otwarciu. 44 JVM, 80 telefonu (18 nowych), 374 Rust; wszystkie warianty/buildy, lint, granice, fmt/clippy, guard, generatory, podpis/R8/profil APK, PE i 22 testy wydań OK. D-220–222, docs/TESTY-WZBOGACANIA.md; B ukończona, wspólna wersja 0.4.0.
- B6 · część 2/3 (2026-10-16): formaty z sygnatur, wymiary/orientacja, ThumbHash, trwałe etykiety i ikony źródeł oraz zapis dla tej samej wersji pliku bez migracji. 44 JVM (9 nowych), 62 telefonu (11 nowych), 374 Rust; wszystkie buildy/lint/granice, release Ciemni, fmt/clippy, guard, generatory i PE OK. D-217–219, docs/TESTY-METADANYCH.md; testy strażnika powtórzono po poprawieniu izolacji katalogu tymczasowego.

## Następne
- C4 · część 2/2: szybkie przewijanie z dymkiem i znacznikami lat oraz stany puste.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- C4 2/2: gotowe szybkie przewijanie, lata, stany puste, powrót dostępu i pasek indeksowania (D-236/D-237); 78 JVM, 5 testów uchwytu i 7 stanów pustych OK. Końcowy build zatrzymał lint testu: ViewModel przeniesiono poza kompozycję; trwa dokończenie buildów. Pozostała pełna regresja telefonu, release/podpis, podglądy, sprzątanie i zamknięcie dokumentów.
- D-234/D-235: grupy zawsze od lewej; szczypanie zachowuje ID/pion, kolumna może się zmienić. Sortowanie inne niż data w C6, zaznaczanie nagłówkiem w C5; bez zmian Room/protokołu i wersji.

## Zadania właściciela (najwyżej 5)
- C4/C3: odbierz nagłówki dni 4 / miesięcy 8/12, polskie formy, Bez daty i początek grup od lewej; szczypanie zachowuje zdjęcie w pionie, kolumna może się zmienić (D-235). Sprawdź zmianę gęstości w Ustawieniach, powroty/wybudzenie i lokalną datę/strefę; oba motywy/tekst 200%/czytnik. Listy: docs/TESTY-WSTEGI.md i TESTY-SIATKI.md, nadal odbiór C1/C2. Release zainstalowany; szybki uchwyt w C4 2/2, podgląd po dotknięciu w D1.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B6: opcjonalnie podaj samą prawdziwą nazwę pliku Screenrecorder; docs/TESTY-DAT.md. Przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie aplikacji i przerwie MIUI lub zmianie zasilania; docs/TESTY-WZBOGACANIA.md.
- Odbierz B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md i TESTY-SYNCHRONIZACJI.md. Dialog części zdjęć wymaga Androida 14+.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)
- C4 1/2: APK release 2796925 B, podpis/profil startowy i brak zasobów testowych potwierdzone; target 4605671380 B (<5 GB). Usunięto debug/test z 99578 KiB mediów, 3084 KiB miniatur i 21 podglądami, pięć pustych folderów telefonu oraz sześć lokalnych PNG. MediaStore: 0 testowych wpisów. local/c4-timeline/ ma tylko małe raporty/logi; bez worktree, danych 1 GiB i kopii EXE.
- C3 3/3: release P95 rzędu 79,213/74,556/101,190 ms (4/8/12), progi 6/6/4 rzędów/s; pełna płynność w C7. APK 2780097 B; target 4605671380 B (<5 GB). Usunięto pakiety benchmark/debug/test, 99578 KiB danych debug, 3576 KiB miniatur, 15 podglądów telefonu, dwa PNG i puste foldery. MediaStore: 0 testowych wpisów. local/c3-loading/ zawiera tylko małe raporty/logi.
- C3 2/3: APK release 2763713 B; target 4605671380 B (<5 GB). Usunięto 99578 KiB syntetycznych mediów debug, 2000 KiB miniatur, 17 podglądów telefonu, siedem lokalnych PNG i puste foldery; MediaStore ma 0 wpisów testowych. Pod local/c3-density/ tylko mały JSON i logi, bez mediów/EXE/worktree.
- C3 1/3: APK release 2746937 B; target 4605671380 B (<5 GB). Usunięto 99578 KiB syntetycznych mediów debug, 328 KiB cache, 11 podglądów i puste foldery telefonu, dwa lokalne PNG i własny Temp Rust; MediaStore ma 0 wpisów testowych. Pod local/c3-grid/ tylko mały JSON i logi, bez mediów/EXE/worktree.
- C2: APK release 2730241 B, EXE 2805760 B; target 6368348050 B (>5 GB) wyczyszczono, po guardzie 25886787 B. Usunięto 99578 KiB syntetycznych mediów debug, dziewięć podglądów i cztery puste foldery telefonu, cztery lokalne PNG oraz własny Temp Rust; MediaStore ma 0 testowych wpisów. Pod local/c2-navigation/ tylko małe logi/JSON, bez mediów/EXE/worktree.
- C1: APK release 2664213 B, EXE 2805760 B; target 2341221884 B (<5 GB). Usunięto 99578 KiB syntetycznych plików debug, pięć podglądów telefonu, trzy puste foldery, lokalne podglądy/JAR i własny Temp Rust; MediaStore ma 0 testowych wpisów. Pod local/c1-design/ tylko małe logi/JSON, bez mediów/EXE/worktree.

## Znane odstępstwa od planu (najwyżej 8)
- D-220: enrichmentVersion = 1 obejmuje podstawowe metadane B6; hash percepcyjny, jasność i laplasjan z KL-INDEKS-5 powstają w wyodrębnionym H1, SHA-256 w H1/T3. Prezentacja podglądów/Szczegółów w C3/D3.
- D-211/D-212: migracja jednorazowo uzupełnia właściciela pliku pełnym odczytem. Bez dostępu do wszystkich plików brak mediów nie potwierdza braku folderu; retencja może zacząć się później. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.
- D-209: Android 13 wymaga liniowego porównania samych ID do wykrywania usunięć po przerwie procesu. Pełne metadane są pobierane tylko przy pierwszym odczycie lub zmianie wersji; później przyrostowo. Zmiana wersji odłącza stare ID, bez zgadywania tożsamości po nazwie.
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-181/D-187: R8 zamknięty w zakresie zasobów i narzędzi, R9 diagnostyki; R10 przejął szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta; bramka CPU <15% i RAM ≥2 GB, bez powtórek.
- D-171/D-179: osobne wyniki strumienia i trwałej operacji; sync_all pozostaje wymagane, próg strumienia 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica od Windows 11 22H2, na starszych systemach tło jednolite.
- D-225–228/D-230/D-235: menu dodaje Sprzątacz/Statystyki w H2/G1, Albumy w E1; powyżej 130% tekstu pasek ma dwa wiersze. Miniatury: adapter systemowy zamiast Coil 3. Wstęga C4 zaczyna grupy od lewej; szczypanie zachowuje ID/pion, kolumna może się zmienić. Płaska siatka zachowuje obie osie przez niepełny pierwszy wiersz; skraje ograniczają kotwicę.

## Dług techniczny (najwyżej 5)
- brak
