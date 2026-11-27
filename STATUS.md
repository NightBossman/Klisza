# STATUS — Klisza / Ciemnia

Wersja: 0.8.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: G1 — Liczby i rekordy

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ✅ · E ✅ · F ✅ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- F4 (2026-11-27): Usuwanie albumu pokazuje podsumowanie i postęp, pozwala przerwać i wznawia zatwierdzony zestaw po zamknięciu przez system. Kosz trwale usuwa zaznaczenie lub opróżnia bieżący widok po potwierdzeniu (D-313–314). Zaliczone buildy i testy obu aplikacji, 119 JVM, 47 prób zakresu i 238 regresji na POCO, lint, granice modułów, zasoby i repo-guard. W każdej serii POCO pominięto jedną próbę SD. CI 6/6, Release 8/8. Wydanie wstępne v0.8.0 opublikowane, oba pliki pobrane i sprawdzone.
- F3 (2026-11-26): Retencja Kosza ma wybór dni, opcję Nigdy i potwierdzenie skrócenia. Baner i powiadomienie ostrzegają przed automatycznym wygasaniem. Wstrzymane elementy pozostają w Koszu. Doba debug trwa 4 minuty (D-310–312). Zaliczone 119 JVM, 44 próby zakresu i 235 prób regresji na POCO, podpis, lint, granice modułów, zasoby, repo-guard i Lucide. Próbę SD pominięto w obu seriach.
- F2 (2026-11-26): Kosz pokazuje terminy i stan Ciemni oraz przywraca do oryginalnego folderu. Prywatne są za blokadą. Manifest odtwarza wpisy w pustym indeksie (D-308–309). Zaliczone 116 JVM, 30 prób zakresu i 232 próby regresji na POCO, buildy, podpis, lint, granice modułów, kontrola zasobów, repo-guard i Lucide. Próbę SD pominięto.
- F1 (2026-11-26): Przeglądarka i zaznaczenie przenoszą elementy do kosza przez Koordynator usuwania. Cofnij odtwarza plik i zachowuje jego tożsamość. Okładki, puste foldery, dziennik i Prywatne sprawdzone (D-306–307). Przeszło 116 JVM, 28 prób zakresu i 230 prób regresji na POCO. Próbę SD pominięto. Buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide zaliczone.
- E5 (2026-11-26): Prywatne mają systemowe odblokowanie, siatkę z miniaturami w RAM, Przeglądarkę i przenoszenie w obie strony (D-303–305). Przeszło 115 JVM, 20 prób zakresu i 228 regresji na POCO, w tym izolacja i przywrócenie pliku. Próbę SD pominięto. Buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide zaliczone. CI 6/6 i Release 8/8. Wydanie wstępne v0.7.0 opublikowane, oba pliki pobrane i sprawdzone.
- E4 (2026-11-25): Ukrywanie folderu w Kliszy i w całym telefonie, reguły właścicieli, przywracanie, sugestie pamięci podręcznej i filtr Wstęgi (D-299–302). Przeszło 115 testów JVM, 49 prób zakresu i 226 regresji na POCO, podpis, lint, granice modułów, repo-guard i Lucide. Próbę SD pominięto.
- E3 (2026-11-25): Menu albumu pozwala zmienić nazwę własnego folderu i wybrać okładkę. Przeglądarka zmienia nazwę pliku i ustawia okładkę. Klisza sprząta puste własne foldery, a Cofnij przywraca je z ustawieniami (D-297–298). Przeszło 112 JVM, 30 prób zakresu i 222 próby regresji na POCO, buildy, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6. Próbę SD pominięto.
- E2 · część 3/3 (2026-11-25): Przenoszenie i kopiowanie mają Cofnij i Przejdź, zapamiętaną domyślną akcję oraz Nowy album z zaznaczenia albo siatki (D-294–296). Przeszło 111 JVM, 51 prób zakresu i 218 prób regresji na POCO. Próbę SD pominięto. Buildy Androida, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6 przeszły.

## Następne
- G1: Liczby i rekordy Statystyk oraz akcja „Pokaż w siatce”.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- G1: liczby, rekordy i nawigacja gotowe. Oba APK, lint i 7 sprawdzeń SQL zaliczone. POCO przyjął oba APK, zakres 50/51 z czterema próbami Statystyk. Starsza próba Kosza pominięta z powodu uprawnienia do plików.
- Zostały pełna regresja Androida i POCO, build podpisany oraz sprzątanie i push. Dalsze próby uruchamiaj na zainstalowanych APK. Do regresji nadaj dostęp do wszystkich plików wyłącznie Kliszy debug.

## Zadania właściciela (najwyżej 5)
- Lista F (0.8.0): przywróć element na jego miejsce i sprawdź datę, skrócenie retencji i ostrzeżenia w debug, działanie albumów systemowych i klasy Aplikacji, przerwanie, opróżnianie Kosza i blokadę Prywatnych. Szczegóły i dostępność w docs/plans/LOOP-1.md, próba karty SD nadal do wykonania.
- Lista E (0.7.0): sprawdź sekcje Albumów z Galerii MIUI, przenoszenie, kopiowanie, Cofnij i ostatnie cele w Dodaj do albumu, Nowy album, zmianę nazwy i okładkę oraz sugestię ukrycia grafik gry. Odbierz Prywatne odciskiem palca i PIN-em, blokadę po powrocie oraz izolację. Szczegóły w docs/TESTY-ZAKLADKI-ALBUMY.md i docs/TESTY-PRYWATNYCH.md, w tym próba SD, oba motywy, tekst 200%, czytnik i skala animacji 0.
- Lista D (0.6.0): sprawdź na podpisanym APK kolejność i powrót do kafelka, tryb immersyjny, czarne tło, skalę animacji 0, zdjęcie ≥50 MP, GIF/WebP i zdjęcie ruchome. Sprawdź Pasek klatek z pamięcią i haptyką, dźwięk, prędkość, pętlę i pozycję filmu, nagłówek zrzutu, Opcje i Szczegóły, Ulubione, Znak wodny oraz otwieranie z menedżera plików. Powtórz wskazane próby w obu motywach, z czytnikiem i tekstem 200%. Pełna lista D w docs/plans/LOOP-1.md. Na POCO zainstalowano podpisaną Kliszę 0.5.0 z Przeglądarką D1–D6.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+. Listy R i A są w docs/plans/LOOP-1.md. Odbiór EXE v0.3.3 według docs/TESTY-ZASOBNIKA.md, odbiór repozytorium, CI i wydania v0.2.0 oraz zabezpieczenie keystore i haseł pozostają do wykonania.

## Pomiary (najwyżej 6 linii)

- F4 (2026-11-27): opublikowany APK 5 290 860 B ma ważny podpis, profil startowy i 0 zasobów demonstracyjnych. Ciemnia ma 2 805 760 B. Z POCO usunięto 2 pakiety, Kosz debug, 34 puste foldery i osierocone wpisy MediaStore. W zakresie sprzątania zostało 0 nowych folderów i wpisów katalogów. Przywrócono ustawienie ekranu. target/ zmalał z 5 200 014 395 B do 25 887 809 B po `cargo clean` i odtworzeniu strażnika. Najdłuższe zadanie CI 45929065663 trwało 7:48.
- F3 (2026-11-26): podpisany APK 5 254 364 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, osobny Kosz debug, 25 pustych folderów i 24 osierocone wpisy MediaStore. Pozostało 0 nowych wpisów i folderów. Przywrócono ustawienie ekranu. target/ 567 130 721 B.
- F2 (2026-11-26): podpisany APK 5 218 892 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, pusty manifest, 13 pustych folderów i 16 osieroconych wpisów MediaStore. Pozostało 0 nowych wpisów testowych. Przywrócono ustawienie ekranu. target/ 567 130 721 B.
- F1 (2026-11-26): podpisany APK 5 184 692 B ma profil startowy. Po testach z POCO usunięto 2 pakiety, 14 pustych folderów i 18 osieroconych wpisów MediaStore. Pozostało 0 wpisów testowych. Przywrócono ustawienie podtrzymania ekranu. target/ 567 130 721 B.
- E5 (2026-11-26): opublikowany APK ma 5 151 324 B, ważny podpis i profil startowy, Ciemnia ma 2 805 760 B. Po próbach usunięto 2 pakiety, 21 pustych katalogów i 22 osierocone wpisy testowe w MediaStore. Pozostało 0 wpisów testowych. target/ 567 130 721 B. Najdłuższe zadanie CI 45730933469 trwało 6:22.
- E4 (2026-11-25): podpisany APK 5116968 B, profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety i 27 pustych katalogów po zaliczonych próbach oraz dane pierwszej próby. MediaStore zwrócił 0 wpisów testowych. target/ 545120869 B.

## Znane odstępstwa od planu (najwyżej 8)

- D-305: odwrócenie przeniesienia dotyczącego Prywatnych wymaga ponownego wskazania albumu. Wyjęcie wymaga odblokowania.
- D-288: na POCO przy 120 Hz już sam CPU przekroczył 8,3 ms w 11,11% klatek podczas przewijania albumu. Cel D-034 to mniej niż 1%.
- D-285: Otwarcie Przeglądarki w trzech próbach zaczęło ruch w trzeciej klatce (47,99–75,08 ms od obsługi tapnięcia). Cel D-034 pozostaje bez zmian.
- D-275: tło aktywnej ikonki dźwięku ma krycie 42% przy 40% w DS-EKRANY-6. Stan bez ścieżki używa 65%. Oba stany osiągają kontrast 3:1 na białej klatce.
- D-266: bez obrazu w RAM Przeglądarka otwiera się od razu. Jeśli kafelek bieżącego zdjęcia jest poza ekranem, zamknięcie wygasza podgląd i zachowuje miejsce w siatce.
- D-262: przy 10 000 rekordów i speed-profile mediana gotowej siatki to 626,24 ms (cel ≤400 ms), a sam CPU przekraczał 8,3 ms w 10,98%/100% klatek przewijania 4/12 (cel <1%). Prawdziwa galeria przy 120 Hz osiągnęła 897 ms i 42,46%/100% pełnych klatek >8,3 ms.
- D-220: enrichmentVersion = 1 obejmuje podstawowe metadane B6; hash percepcyjny, jasność i laplasjan z KL-INDEKS-5 powstają w wyodrębnionym H1, SHA-256 w H1/T3. Prezentacja podglądów/Szczegółów w C3/D3.
- D-209/D-211/D-212: Android 13 sprawdza usunięcia przez porównanie ID. Pełne metadane są czytane przy pierwszym odczycie, zmianie wersji i migracji właściciela. Bez pełnego dostępu brak mediów nie potwierdza braku folderu. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.

## Dług techniczny (najwyżej 5)
- E1 (D-288): Rozdzielić czas głównego wątku i renderowania w śladach przewijania albumu, a następnie powtórzyć trzy próby.
- D7 (D-285): Rozdzielić koszt pierwszej kompozycji Przeglądarki i oczekiwania na pierwszy krok animacji. Powtórzyć oba pomiary na POCO po poprawce.
- C7 (D-262): uchwyt przy 4 kolumnach dwukrotnie zatrzymał Macrobenchmark na odczycie widoczności po geście. Dwa ślady ukończonych iteracji dały agregaty, a testy zachowania uchwytu przeszły. Potrzebna stabilna seria trzech prób. Pomiar przewijania albumu w E1.
