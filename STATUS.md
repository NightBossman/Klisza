# STATUS — Klisza / Ciemnia

Wersja: 0.3.3 (wydana) · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: B6 · część 3/3 · Kolejka wzbogacania i WorkManager — w toku

## Kategorie
A ✅ · P ✅ · R ✅ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- B6 · część 2/3 (2026-10-16): formaty z sygnatur, wymiary/orientacja, ThumbHash, trwałe etykiety i ikony źródeł oraz zapis dla tej samej wersji pliku bez migracji. 44 JVM (9 nowych), 62 telefonu (11 nowych), 374 Rust; wszystkie buildy/lint/granice, release Ciemni, fmt/clippy, guard, generatory i PE OK. D-217–219, docs/TESTY-METADANYCH.md; testy strażnika powtórzono po poprawieniu izolacji katalogu tymczasowego.
- B6 · część 1/3 (2026-10-16): DatePolicy, ścisłe parsery nazw/surowego EXIF, podejrzane daty, precyzja i zmiana czasu; synchronizacja i migracja 1→2→3 bez ponownego skanu. 35 JVM (19 nowych), 51 telefonu (4 nowe), 374 Rust; buildy/lint/granice, release Ciemni, fmt/clippy, guard i generatory OK. D-214–216, docs/TESTY-DAT.md; naprawiony stary test anulowania folderu Windows.
- B5 (2026-10-16): klasy folderów, migracja 1→2, stałe ID/retencja 90 dni i atomowe oznaczanie; opcjonalna siatka wyboru w pierwszym starcie/Ustawieniach, okładki i cofnięcie. 47 testów telefonu (14 nowych), dodatkowo 9 po poprawce błędu, 16 JVM i 374 Rust; wszystkie buildy, lint, granice, fmt, guard i generatory OK. D-211–213, docs/TESTY-ALBUMOW.md.
- B4 (2026-10-15): pierwszy odczyt porcjami, przyrostowe generacje, obserwator 300 ms, wykrywanie braków, reaktywne liczniki/okładki, rzeczywiste Gotowe i izolowany indeks benchmark. 33 testy telefonu (11 nowych), 11 JVM, 374 Rust; debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory przeszły. D-209/D-210, docs/TESTY-SYNCHRONIZACJI.md.
- B3 (2026-10-15): prowadzony start i ponowne sprawdzenie, obowiązkowe oba dostępy do mediów, opcjonalne dostępy/MIUI, zapasowe panele, trwałe potwierdzenia i ochrona po odebraniu uprawnień. 22 testy telefonu (8 nowych), 11 JVM, 374 Rust; debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory przeszły. Rzeczywiste panele i odmowa na POCO OK; D-206–208, docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md.
- B2 (2026-10-15): Room 1 z 14 tabelami, stałe ID i ścisłe konflikty, eksport schematu bez migracji destrukcyjnej; DataStore z 23 polami i wspólne zależności aplikacji. 14 testów telefonu (10 nowych), 8 JVM, 374 Rust, buildy debug/release/obu benchmark, lint, granice modułów, fmt, guard i generatory przeszły. D-203–205, docs/TESTY-INDEKSU.md.
- B1 (2026-10-14): generator 87 plików/7 formatów, EXIF, wszystkie wzorce nazw i pamięć podręczna gry; źródło 10 000 prywatnych plików/URI dla benchmark. 374 testy Rust, 8 JVM, buildy Androida, lint, fmt/clippy, guard i generatory przeszły. 4 testy instrumentacyjne przeszły po instalacji adb --no-streaming; opcje MIUI były włączone. D-200–202, tools/demo-media/README.md.
- R13 (2026-10-14): zdarzenia ikony z Eksploratora (SendNotifyMessage) budzą pętlę GetMessageW, zamknięte menu nie wraca. 371 testów Rust, release, fmt/clippy, guard, generatory i PE przeszły. v0.3.3 wydana na polecenie właściciela; CI fc279ce i workflow 38556328446 zielone. D-199, docs/TESTY-ZASOBNIKA.md.

## Następne
- B6 · część 3/3: kolejka widoczne → najnowsze → pozostałe, odczyt dat EXIF, WorkManager i nadrabianie przy otwarciu.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- B6 3/3: odczyt oryginalnej daty EXIF, atomowa DatePolicy i enrichmentVersion = 1 po pełnym odczycie; D-220. Schemat nadal 3.
- Kolejka z kursorem po 64, dynamicznym priorytetem widocznych ID, jednym czytnikiem i izolacją błędów jest gotowa; D-221, 6 testów telefonu OK.
- WorkManager 2.12.0 ma dwie drogi OR, fabrykę i ponowienia; cykl STARTED/okładki podłączone, benchmark izolowany (D-222). 38 testów integracji telefonu OK; docs/TESTY-WZBOGACANIA.md. Pozostaje pełna regresja i zamknięcie B z wersją 0.4.0.
- Prezentacja podglądów/Szczegóły pozostają w C3/D3; obliczenia Sprzątacza w H1. Używaj aktualnych APK dopiero po zakończeniu buildu.

## Zadania właściciela (najwyżej 5)
- B6: przy okazji podaj samą prawdziwą nazwę pliku Screenrecorder do potwierdzenia wzorca (opcjonalne). Odbierz B5 w Kliszy debug: wybór folderów po MIUI i Ustawienia → Widoczność, porównanie z Galerią MIUI, oznaczanie/cofnięcie, okładki, tekst 200% i czytnik; docs/TESTY-DAT.md i docs/TESTY-ALBUMOW.md.
- Odbierz B4 w Kliszy debug: Ustawienia → ponowne sprawdzenie dostępów → Gotowe; porównaj liczbę elementów z Galerią MIUI, sprawdź tekst 200% i czytnik; docs/TESTY-SYNCHRONIZACJI.md. Siatka i napływ kafelków w C3, otwarte arkusze w C/E.
- Pozostaje odbiór B3: wygląd, trzy panele/potwierdzenia MIUI, ponowne otwarcie z Ustawień i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md. Dialog wyboru części zdjęć na Androidzie 14+ poza referencją Android 13; banery przy wdrożeniu funkcji.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)
- B6 2/3: APK release 2383914 B (podpis i licencja ThumbHash OK); EXE 2805760 B; target 4639149858 B (<5 GB). Usunięto 99578 KiB syntetycznych mediów debug, testowe wpisy MediaStore/puste foldery i własne katalogi tymczasowe Rust poza repo i pod local/; zostały małe logi/JSON, bez kopii mediów/EXE ani worktree.
- B6 1/3: APK release 2382356 B; target 5825120539 B (>5 GB) wyczyszczono, po guardzie 25882711 B. Usunięto 99582 KiB syntetycznych plików debug, testowe wpisy MediaStore/puste foldery i wszystkie własne katalogi tymczasowe Rust; zostały małe logi, bez kopii mediów/EXE ani worktree.
- B5: APK release 2365972 B; target 4370319268 B (<5 GB). Usunięto syntetyczne pliki debug (99578 KiB), testowe wpisy MediaStore/puste foldery, podglądy i oba własne katalogi tymczasowe Rust; zostały małe logi, bez kopii mediów/EXE i worktree.
- B4: APK release 2134748 B; target 4364900966 B (<5 GB). Usunięto syntetyczne pliki debug (99578 KiB), wszystkie demonstracyjne wpisy MediaStore i puste foldery oraz własny katalog tymczasowy Rust; zostały małe logi, bez kopii mediów/EXE i worktree.
- B3: APK release 2052664 B; target 5086494765 B (>5 GB) wyczyszczono, po guardzie 25882719 B. Usunięto dane syntetyczne telefonu (99578 KiB), własny katalog tymczasowy Rust i zrzut powitania; zostały małe logi/skrypt, bez kopii mediów/EXE i worktree.
- B2: APK release 1572812 B; target 3994285183 B (<5 GB). Usunięto 10 000 syntetycznych plików telefonu (99578 KiB według du) i oba puste katalogi tymczasowe testów; zostały małe logi, bez kopii mediów/EXE ani worktree.

## Znane odstępstwa od planu (najwyżej 8)
- D-211/D-212: migracja jednorazowo uzupełnia właściciela pliku pełnym odczytem. Bez dostępu do wszystkich plików brak mediów nie potwierdza braku folderu; retencja może zacząć się później. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.
- D-209: Android 13 wymaga liniowego porównania samych ID do wykrywania usunięć po przerwie procesu. Pełne metadane są pobierane tylko przy pierwszym odczycie lub zmianie wersji; później przyrostowo. Zmiana wersji odłącza stare ID, bez zgadywania tożsamości po nazwie.
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-187: R9 zamknięty w zakresie diagnostyki; R10 przejął szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta; bramka CPU <15% i RAM ≥2 GB, bez powtórek.
- D-181: R8 zamknięty w zakresie zasobów i narzędzi; szybkość przekazano do R9, potem R10.
- D-171/D-179: osobne wyniki strumienia i trwałej operacji; sync_all pozostaje wymagane, próg strumienia 200 MB/s.
- D-151: timer tylko w otwartym parowaniu; Mica od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern i trash; API Kotlin zachowuje nazwy z DESIGN.

## Dług techniczny (najwyżej 5)
- brak
