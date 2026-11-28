# STATUS — Klisza / Ciemnia

Wersja: 0.9.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: H2 — Interfejs Sprzątacza

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ✅ · E ✅ · F ✅ · G ✅ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- H1 · część 3/3 (2026-11-28): Sprzątacz wykrywa Bardzo ciemne, Rozmazane i Malutkie obrazki. Wzbogacanie zapisuje jasność i wariancję laplasjanu w indeksie po migracji 8 → 9 (D-325–326). Przeszło 129 testów JVM, trzy próby generatora, 67 prób zakresu i 252 próby regresji na POCO. W obu seriach pominięto kartę SD. Zaliczone buildy, podpis, lint, granice modułów, zasoby i repo-guard.
- H1 · część 2/3 (2026-11-28): Klisza zapisuje hash percepcyjny, grupuje Podobne i wybiera egzemplarz do zachowania według D-068 (D-322–323). Przeszło 127 testów JVM, 65 prób zakresu i 250 prób regresji na POCO. Próbę karty SD pominięto w obu seriach. Zaliczone buildy, podpis, migracja indeksu, lint, granice modułów, zasoby i repo-guard.
- H1 · część 1/3 (2026-11-28): Klisza grupuje Duplikaty według rozmiaru i SHA-256 oryginału. Zapisuje otwarcie po sekundzie widoczności w Przeglądarce (D-320–321). Zaliczone 125 testów JVM, 69 prób zakresu i 247 różnych prób regresji na POCO po powtórzeniu zakresu z dostępem do plików. Pominięto próbę karty SD. Przeszły buildy, podpis, lint, granice modułów, zasoby i repo-guard.
- G2 (2026-11-28): Statystyki pokazują rzeczywiste formaty, rozdzielczości i klatkaż filmów, aparaty, rankingi folderów i źródła zrzutów. Wykresy czasu otwierają Wstęgę po wybraniu miesiąca (D-317–319). Zaliczone 125 testów JVM, 374 Rust, 55 prób zakresu i 242 próby regresji na POCO oraz jedna po powtórce. Próbę SD pominięto. Buildy, podpis, lint, granice modułów, zasoby i repo-guard zaliczone. CI 6/6 i Release 8/8. Oba pliki wydania wstępnego v0.9.0 pobrane i zweryfikowane.
- G1 (2026-11-27): Statystyki pokazują liczby, rekordy zdjęć i filmów, Kosz i podejrzane daty. „Otwórz” pokazuje rekord w Przeglądarce, a „Pokaż w siatce” wskazuje kafelek w albumie. Wspólny przełącznik obejmuje ukrycia, z wykluczeniem Prywatnych (D-315–316). Zaliczone 122 testy JVM, 7 sprawdzeń SQL i 242 próby regresji na POCO, lint, granice modułów, zasoby, podpis i repo-guard. Próbę karty SD pominięto.
- F4 (2026-11-27): Usuwanie albumu pokazuje podsumowanie i postęp, pozwala przerwać i wznawia zatwierdzony zestaw po zamknięciu przez system. Kosz trwale usuwa zaznaczenie lub opróżnia bieżący widok po potwierdzeniu (D-313–314). Zaliczone buildy i testy obu aplikacji, 119 JVM, 47 prób zakresu i 238 regresji na POCO, lint, granice modułów, zasoby i repo-guard. W każdej serii POCO pominięto jedną próbę SD. CI 6/6, Release 8/8. Wydanie wstępne v0.8.0 opublikowane, oba pliki pobrane i sprawdzone.
- F3 (2026-11-26): Retencja Kosza ma wybór dni, opcję Nigdy i potwierdzenie skrócenia. Baner i powiadomienie ostrzegają przed automatycznym wygasaniem. Wstrzymane elementy pozostają w Koszu. Doba debug trwa 4 minuty (D-310–312). Zaliczone 119 JVM, 44 próby zakresu i 235 prób regresji na POCO, podpis, lint, granice modułów, zasoby, repo-guard i Lucide. Próbę SD pominięto w obu seriach.
- F2 (2026-11-26): Kosz pokazuje terminy i stan Ciemni oraz przywraca do oryginalnego folderu. Prywatne są za blokadą. Manifest odtwarza wpisy w pustym indeksie (D-308–309). Zaliczone 116 JVM, 30 prób zakresu i 232 próby regresji na POCO, buildy, podpis, lint, granice modułów, kontrola zasobów, repo-guard i Lucide. Próbę SD pominięto.

## Następne
- H2: Ekran Sprzątacza, karty kategorii, widok grup, „Ignoruj”, zakres albumu i usuwanie przez Koordynator usuwania.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- H2: Sprzątacz ma ekran galerii i albumu, karty ośmiu kategorii, Przeglądarkę grup, „Ignoruj”, progi w Ustawieniach i przenoszenie do Kosza.
- Stan na 2026-11-29: zbudowano APK debug, testowy i podpisany release. Zaliczone 131 testów JVM, lint, granice modułów, kontrola zasobów i repo-guard. Podpisany APK ma 5 495 100 B, profil startowy i 0 zasobów demonstracyjnych. target/ 4 515 254 505 B.
- POCO zniknął z ADB przed pierwszą instalacją. Po ponownym podłączeniu uzgodnij dwa monity, wykonaj próby zakresu i pełną regresję na obecnych APK, a potem zamknij H2 i wydaj 0.10.0. Skrypty instalacji i sprzątania są w local/h2-device.

## Zadania właściciela (najwyżej 5)
- H2: Podłącz ponownie POCO przez USB, odblokuj ekran i daj znać, kiedy możesz potwierdzić dwie instalacje.
- Lista G (0.9.0): sprawdź rekordy, przejścia „Otwórz” i „Pokaż w siatce”, wspólny przełącznik ukryć oraz izolację Prywatnych. Sprawdź podziały, aktualizację postępu i skok z miesiąca do Wstęgi. Wykresy i akcje odbierz w obu motywach, z tekstem 200%, czytnikiem ekranu i skalą animacji 0. Lista F (0.8.0): przywróć element na jego miejsce i sprawdź datę, skrócenie retencji i ostrzeżenia w debug, działanie albumów systemowych i klasy Aplikacji, przerwanie, opróżnianie Kosza i blokadę Prywatnych. Szczegóły w docs/plans/LOOP-1.md. Próba karty SD nadal do wykonania.
- Lista E (0.7.0): sprawdź sekcje Albumów z Galerii MIUI, przenoszenie, kopiowanie, Cofnij i ostatnie cele w Dodaj do albumu, Nowy album, zmianę nazwy i okładkę oraz sugestię ukrycia grafik gry. Odbierz Prywatne odciskiem palca i PIN-em, blokadę po powrocie oraz izolację. Szczegóły w docs/TESTY-ZAKLADKI-ALBUMY.md i docs/TESTY-PRYWATNYCH.md, w tym próba SD, oba motywy, tekst 200%, czytnik i skala animacji 0.
- Lista D (0.6.0): sprawdź na podpisanym APK kolejność i powrót do kafelka, tryb immersyjny, czarne tło, skalę animacji 0, zdjęcie ≥50 MP, GIF/WebP i zdjęcie ruchome. Sprawdź Pasek klatek z pamięcią i haptyką, dźwięk, prędkość, pętlę i pozycję filmu, nagłówek zrzutu, Opcje i Szczegóły, Ulubione, Znak wodny oraz otwieranie z menedżera plików. Powtórz wskazane próby w obu motywach, z czytnikiem i tekstem 200%. Pełna lista D w docs/plans/LOOP-1.md. Na POCO zainstalowano podpisaną Kliszę 0.5.0 z Przeglądarką D1–D6.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0. Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+. Listy R i A są w docs/plans/LOOP-1.md. Odbiór EXE v0.3.3 według docs/TESTY-ZASOBNIKA.md, odbiór repozytorium, CI i wydania v0.2.0 oraz zabezpieczenie keystore i haseł pozostają do wykonania.

## Pomiary (najwyżej 6 linii)

- H1 · część 3/3 (2026-11-28): Podpisany APK 5 409 984 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, Kosz debug, 43 katalogi i 41 wpisów MediaStore. Pozostało 0 nowych katalogów testowych. Przywrócono ustawienie ekranu i dostęp do plików. target/ 4 515 254 505 B. CI 46178641332 zaliczyło 7/7 zadań. Przygotowanie wydania trwało 5:10, podpis 5:14, a najdłuższe zadanie (lint) 6:16 (D-327).
- H1 · część 2/3 (2026-11-28): Podpisany APK 5 409 984 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, Kosz debug, 43 katalogi i 41 wpisów MediaStore. Pozostało 0 nowych katalogów testowych. Przywrócono ustawienie ekranu i stan dostępu do plików. target/ 4 296 457 743 B.
- H1 · część 1/3 (2026-11-28): Podpisany APK 5 393 600 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, Kosz debug, 29 katalogów i 27 wpisów MediaStore. Pozostało 0 nowych katalogów testowych. Przywrócono ustawienie ekranu i stan dostępu do plików. target/ 4 296 457 743 B.
- G2 (2026-11-28): Opublikowany APK 5 377 216 B ma zgodny podpis, profil startowy i 0 zasobów demonstracyjnych. EXE ma 2 805 760 B. Z POCO usunięto 2 pakiety, Kosz debug, 37 katalogów i 36 wpisów MediaStore. Pozostało 0 nowych katalogów w zakresie prób. Przywrócono ustawienie ekranu. target/ 4 296 457 743 B. Najdłuższe zadanie CI 46093757793 trwało 6:57, a Release 46093757902 trwało 6:55.
- G1 (2026-11-27): Podpisany APK 5 342 724 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, Kosz debug, 22 katalogi i 21 wpisów MediaStore. W zakresie sprzątania zostało 0 nowych katalogów. Przywrócono ustawienie ekranu. target/ 25 887 809 B.
- F4 (2026-11-27): opublikowany APK 5 290 860 B ma ważny podpis, profil startowy i 0 zasobów demonstracyjnych. Ciemnia ma 2 805 760 B. Z POCO usunięto 2 pakiety, Kosz debug, 34 puste foldery i osierocone wpisy MediaStore. W zakresie sprzątania zostało 0 nowych folderów i wpisów katalogów. Przywrócono ustawienie ekranu. target/ zmalał z 5 200 014 395 B do 25 887 809 B po `cargo clean` i odtworzeniu strażnika. Najdłuższe zadanie CI 45929065663 trwało 7:48.

## Znane odstępstwa od planu (najwyżej 8)

- D-305: odwrócenie przeniesienia dotyczącego Prywatnych wymaga ponownego wskazania albumu. Wyjęcie wymaga odblokowania.
- D-288: na POCO przy 120 Hz już sam CPU przekroczył 8,3 ms w 11,11% klatek podczas przewijania albumu. Cel D-034 to mniej niż 1%.
- D-285: Otwarcie Przeglądarki w trzech próbach zaczęło ruch w trzeciej klatce (47,99–75,08 ms od obsługi tapnięcia). Cel D-034 pozostaje bez zmian.
- D-275: tło aktywnej ikonki dźwięku ma krycie 42% przy 40% w DS-EKRANY-6. Stan bez ścieżki używa 65%. Oba stany osiągają kontrast 3:1 na białej klatce.
- D-266: bez obrazu w RAM Przeglądarka otwiera się od razu. Jeśli kafelek bieżącego zdjęcia jest poza ekranem, zamknięcie wygasza podgląd i zachowuje miejsce w siatce.
- D-262: przy 10 000 rekordów i speed-profile mediana gotowej siatki to 626,24 ms (cel ≤400 ms), a sam CPU przekraczał 8,3 ms w 10,98%/100% klatek przewijania 4/12 (cel <1%). Prawdziwa galeria przy 120 Hz osiągnęła 897 ms i 42,46%/100% pełnych klatek >8,3 ms.
- D-209/D-211/D-212: Android 13 sprawdza usunięcia przez porównanie ID. Pełne metadane są czytane przy pierwszym odczycie, zmianie wersji i migracji właściciela. Bez pełnego dostępu brak mediów nie potwierdza braku folderu. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.

## Dług techniczny (najwyżej 5)
- F4: W pełnej regresji G2 wznowienie usuwania albumu raz zostawiło jeden z dwóch potwierdzonych elementów. Powtórka klasy przeszła. Przy kolejnym wystąpieniu zebrać stan generacji MediaStore, wpisu indeksu i zapisu zamiaru.
- E1 (D-288): Rozdzielić czas głównego wątku i renderowania w śladach przewijania albumu, a następnie powtórzyć trzy próby.
- D7 (D-285): Rozdzielić koszt pierwszej kompozycji Przeglądarki i oczekiwania na pierwszy krok animacji. Powtórzyć oba pomiary na POCO po poprawce.
- C7 (D-262): uchwyt przy 4 kolumnach dwukrotnie zatrzymał Macrobenchmark na odczycie widoczności po geście. Dwa ślady ukończonych iteracji dały agregaty, a testy zachowania uchwytu przeszły. Potrzebna stabilna seria trzech prób. Pomiar przewijania albumu w E1.
