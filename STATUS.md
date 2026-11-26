# STATUS — Klisza / Ciemnia

Wersja: 0.7.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: F1 — Koordynator usuwania

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ✅ · E ✅ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- E5 (2026-11-26): Prywatne mają systemowe odblokowanie, siatkę z miniaturami w RAM, Przeglądarkę i przenoszenie w obie strony (D-303–305). Przeszło 115 JVM, 20 prób zakresu i 228 regresji na POCO, w tym izolacja i przywrócenie pliku. Próbę SD pominięto. Buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide zaliczone. CI 6/6 i Release 8/8. Wydanie wstępne v0.7.0 opublikowane, oba pliki pobrane i sprawdzone.
- E4 (2026-11-25): Ukrywanie folderu w Kliszy i w całym telefonie, reguły właścicieli, przywracanie, sugestie pamięci podręcznej i filtr Wstęgi (D-299–302). Przeszło 115 testów JVM, 49 prób zakresu i 226 regresji na POCO, podpis, lint, granice modułów, repo-guard i Lucide. Próbę SD pominięto.
- E3 (2026-11-25): Menu albumu pozwala zmienić nazwę własnego folderu i wybrać okładkę. Przeglądarka zmienia nazwę pliku i ustawia okładkę. Klisza sprząta puste własne foldery, a Cofnij przywraca je z ustawieniami (D-297–298). Przeszło 112 JVM, 30 prób zakresu i 222 próby regresji na POCO, buildy, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6. Próbę SD pominięto.
- E2 · część 3/3 (2026-11-25): Przenoszenie i kopiowanie mają Cofnij i Przejdź, zapamiętaną domyślną akcję oraz Nowy album z zaznaczenia albo siatki (D-294–296). Przeszło 111 JVM, 51 prób zakresu i 218 prób regresji na POCO. Próbę SD pominięto. Buildy Androida, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6 przeszły.
- E2 · część 2/3 (2026-11-24): Dodaj do albumu przenosi i kopiuje, liczy duplikaty i miejsce oraz rozwiązuje konflikty nazw. Przeniesienie zachowuje powiązania indeksu (D-292–293). Przeszło 109 JVM, 26 prób zakresu i 214 regresji na POCO, buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide. Próbę SD pominięto. CI 6/6.
- E2 · część 1/3 (2026-11-24): Dodaj do albumu otwiera się z zaznaczenia i Opcji Przeglądarki. Pokazuje stos miniatur, sekcje folderów, bieżący album i ostatnie cele. Ulubione dodają znaczniki z opcją Cofnij (D-290–291). Przed korektą odczytu tekstu komunikatu przeszły 32 testy zakresu i 212 pełnej regresji na POCO. Po korekcie przeszły 106 JVM, buildy Androida, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6.
- E1 (2026-11-23): Albumy pokazują kolekcje, okładki i liczniki w siatce lub na liście. Wnętrze albumu ma osobne sortowanie, a Zrzuty ekranu filtrują źródła (D-286–287). Przeszło 106 JVM i 207 testów na POCO łącznie: 206 w pełnej serii i pozostały po doprecyzowaniu przewijania w teście. Buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide OK. Odstępstwo przewijania D-288. CI 6/6.
- D7 (2026-11-23): Macrobenchmark zmierzył po trzy otwarcia i zamknięcia Przeglądarki na POCO. Ruch w trzeciej klatce, mediana 62,90/53,79 ms od akcji. W zwykłej galerii wszystkie próby wróciły do tego samego kafelka. Cel D-034 ma zmierzone odstępstwo D-285. Przeszło 106 JVM, buildy Androida, lint, granice modułów, CI 6/6 i Release 8/8. Wydanie wstępne v0.6.0 opublikowane, pobieranie i wersje obu plików sprawdzone.

## Następne
- F1: Koordynator usuwania z testem architektonicznym.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- F1: test architektoniczny obejmuje produkcyjne zestawy źródeł Androida (D-306). Koordynator ma przenoszenie i cofanie na wolumenie, zapis zdarzeń i odzyskiwanie rozpoczętej zmiany ścieżki (D-307).
- Przeglądarka i zaznaczenie mają Usuń oraz Cofnij. Buildy, podpis, 116 JVM i lint zaliczone. Na aktualnych APK na POCO przeszło 28 prób zakresu, jedną próbę SD pominięto. Pozostała pełna regresja na tych samych APK.
- Po testach usuń pakiety debug i testowy oraz potwierdzone dane demonstracyjne. Przywróć `stay_on_while_plugged_in` z 2 do 0. Folder Kosza przed próbami nie istniał.

## Zadania właściciela (najwyżej 5)
- Lista E (0.7.0): sprawdź sekcje Albumów z Galerii MIUI, przenoszenie, kopiowanie, Cofnij i ostatnie cele w Dodaj do albumu, Nowy album, zmianę nazwy i okładkę oraz sugestię ukrycia grafik gry. Odbierz Prywatne odciskiem palca i PIN-em, blokadę po powrocie oraz izolację. Szczegóły w docs/TESTY-ZAKLADKI-ALBUMY.md i docs/TESTY-PRYWATNYCH.md, w tym próba SD, oba motywy, tekst 200%, czytnik i skala animacji 0.
- Lista D (0.6.0): sprawdź na podpisanym APK kolejność i powrót do kafelka, tryb immersyjny, czarne tło, skalę animacji 0, zdjęcie ≥50 MP, GIF/WebP i zdjęcie ruchome. Sprawdź Pasek klatek z pamięcią i haptyką, dźwięk, prędkość, pętlę i pozycję filmu, nagłówek zrzutu, Opcje i Szczegóły, Ulubione, Znak wodny oraz otwieranie z menedżera plików. Powtórz wskazane próby w obu motywach, z czytnikiem i tekstem 200%. Pełna lista D w docs/plans/LOOP-1.md. Na POCO zainstalowano podpisaną Kliszę 0.5.0 z Przeglądarką D1–D6.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+.
- Listy R i A pozostają w docs/plans/LOOP-1.md. Uruchom EXE v0.3.3 i sprawdź menu oraz dwuklik według docs/TESTY-ZASOBNIKA.md. Odbierz prywatne repozytorium, CI i wydanie v0.2.0. Zabezpiecz stały keystore i hasła w menedżerze haseł.

## Pomiary (najwyżej 6 linii)

- E5 (2026-11-26): opublikowany APK ma 5 151 324 B, ważny podpis i profil startowy, Ciemnia ma 2 805 760 B. Po próbach usunięto 2 pakiety, 21 pustych katalogów i 22 osierocone wpisy testowe w MediaStore. Pozostało 0 wpisów testowych. target/ 567 130 721 B. Najdłuższe zadanie CI 45730933469 trwało 6:22.
- E4 (2026-11-25): podpisany APK 5116968 B, profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety i 27 pustych katalogów po zaliczonych próbach oraz dane pierwszej próby. MediaStore zwrócił 0 wpisów testowych. target/ 545120869 B.
- E3 (2026-11-25): podpisany APK 5 032 448 B, profil startowy, 0 zasobów demonstracyjnych. Usunięto 2 pakiety i 23 puste foldery testowe z POCO. MediaStore zwrócił 0 wpisów testowych. target/ 147 918 698 B. CI na main 45524312288: najdłuższe zadanie android-release 7:08.
- E2 · część 3/3 (2026-11-25): podpisany APK 4 981 408 B, profil startowy, 0 zasobów demonstracyjnych. Usunięto 2 pakiety i 14 pustych katalogów testowych z POCO. MediaStore zwrócił 0 wpisów testowych. target/ 147 918 698 B. CI na main 45517793137: najdłuższy lint 5:18, release 4:31.
- E2 · część 2/3 (2026-11-24): podpisany APK 4 946 512 B, profil startowy, 0 zasobów demonstracyjnych. Usunięto 2 pakiety i puste foldery testowe z POCO. MediaStore zwrócił 0 wpisów testowych. target/ 147 918 698 B. CI na main 45455463677: najdłuższe zadanie android-release 7:46.
- E2 · część 1/3 (2026-11-24): podpisany APK 4 911 236 B, profil startowy, 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety i 9 pustych katalogów testowych. MediaStore zwrócił 0 wpisów testowych. target/ 147 918 698 B. CI na main 45444675942: release 7:23, lint 5:18. Historyczne 8:12 było z przebiegu sprzed D-289.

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
