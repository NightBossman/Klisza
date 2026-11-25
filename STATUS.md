# STATUS — Klisza / Ciemnia

Wersja: 0.6.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: E2 · część 3/3 — Cofanie, przejście do albumu, domyślna akcja i Nowy album

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ✅ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- E2 · część 2/3 (2026-11-24): Dodaj do albumu przenosi i kopiuje, liczy duplikaty i miejsce oraz rozwiązuje konflikty nazw. Przeniesienie zachowuje powiązania indeksu (D-292–293). Przeszło 109 JVM, 26 prób zakresu i 214 regresji na POCO, buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide. Próbę SD pominięto. CI 6/6.
- E2 · część 1/3 (2026-11-24): Dodaj do albumu otwiera się z zaznaczenia i Opcji Przeglądarki. Pokazuje stos miniatur, sekcje folderów, bieżący album i ostatnie cele. Ulubione dodają znaczniki z opcją Cofnij (D-290–291). Przed korektą odczytu tekstu komunikatu przeszły 32 testy zakresu i 212 pełnej regresji na POCO. Po korekcie przeszły 106 JVM, buildy Androida, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6.
- E1 (2026-11-23): Albumy pokazują kolekcje, okładki i liczniki w siatce lub na liście. Wnętrze albumu ma osobne sortowanie, a Zrzuty ekranu filtrują źródła (D-286–287). Przeszło 106 JVM i 207 testów na POCO łącznie: 206 w pełnej serii i pozostały po doprecyzowaniu przewijania w teście. Buildy Androida, podpis, lint, granice modułów, repo-guard i Lucide OK. Odstępstwo przewijania D-288. CI 6/6.
- D7 (2026-11-23): Macrobenchmark zmierzył po trzy otwarcia i zamknięcia Przeglądarki na POCO. Ruch w trzeciej klatce, mediana 62,90/53,79 ms od akcji. W zwykłej galerii wszystkie próby wróciły do tego samego kafelka. Cel D-034 ma zmierzone odstępstwo D-285. Przeszło 106 JVM, buildy Androida, lint, granice modułów, CI 6/6 i Release 8/8. Wydanie wstępne v0.6.0 opublikowane, pobieranie i wersje obu plików sprawdzone.
- D6 (2026-11-22): Znak wodny ma edytor z podglądem i presetami w Opcjach zdjęcia oraz w zaznaczeniu. Kopie zachowują datę i mają normalną orientację EXIF (D-282–283). Przeszło 27 testów zakresu i wszystkie 202 na POCO. Po korekcie odczytu komunikatu przeszły 106 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i CI 6/6.
- D5 (2026-11-22): Klisza otwiera zdjęcia i filmy z innych aplikacji. Przeglądarka pokazuje widoczne strony albumu rozpoznanego elementu lub pojedynczy plik (D-281). Przeszło 106 testów JVM, 196 testów na POCO i dodatkowa seria 21 testów zakresu. Próba ACTION_VIEW z ADB otworzyła film i zamknęła podgląd po Wstecz. Buildy debug, release i benchmark, lint, granice modułów, repo-guard oraz Lucide przeszły. CI 6/6, najdłuższe zadanie 5:29.
- D4 (2026-11-22): Ulubione działają w Przeglądarce i zaznaczeniu (D-280). Przeszło 27 testów zakresu i wszystkie 193 testy na POCO. Pierwsza seria zaliczyła 172 przed limitem 5 minut, druga pozostałe 21. Przeszły 103 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i CI 6/6 (najdłuższe 7:30).
- D3 (2026-11-22): Opcje otwierają Szczegóły, kadrowanie tapety dla zdjęcia i dwa systemowe wybory aplikacji. Szczegóły pokazują dane pliku i oznaczają rozbieżności dat (D-278–279). Przed korektą tekstu komunikatu 190 testów na POCO i 17 prób zakresu. Po korekcie 103 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i CI 6/6 (najdłuższe 5:09).

## Następne
- E2 · część 3/3: Cofnij i Przejdź z paska po operacji, domyślna akcja i Nowy album.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- E2 · część 3/3: wykonanie operacji zwraca dane do cofnięcia udanych zapisów, a cofanie chroni zmienione pliki i zachowuje tożsamość przeniesionych elementów (D-294).
- Pasek pokazuje Cofnij i Przejdź przez osiem sekund. Ustawienie domyślnej akcji omija okienko wyboru przy Przenieś i Kopiuj.
- Nowy album rezerwuje nazwę w indeksie i przyjmuje zaznaczenie lub otwiera siatkę wyboru (D-295–296).
- Przeszły buildy debug, testowy, release i benchmark, 111 testów JVM, podpis, lint, granice modułów, repo-guard oraz Lucide.
- Po korekcie walidacji Room przeszły próby zakresu na POCO (52 zgłoszone, jedna próba bez karty SD pominięta). Zostały pełna regresja, sprzątanie i wysłanie zmian.

## Zadania właściciela (najwyżej 5)
- E2 · części 1–2 i E1: odbierz Dodaj do albumu i Albumy na podpisanym APK. Sprawdź przenoszenie, kopiowanie, duplikaty, konflikty nazw i brak miejsca oraz próbę z kartą SD. Sprawdź też wejścia do arkusza, miniatury, Cofnij w Ulubionych, sekcje, wyszukiwanie, okładki, sortowanie, układy i filtr Zrzutów ekranu. Próby obu motywów, tekstu 200%, czytnika i animacji 0 są w docs/TESTY-ZAKLADKI-ALBUMY.md.
- Lista D (0.6.0): sprawdź na podpisanym APK kolejność i powrót do kafelka, tryb immersyjny, czarne tło, skalę animacji 0, zdjęcie ≥50 MP, GIF/WebP i zdjęcie ruchome. Sprawdź Pasek klatek z pamięcią i haptyką, dźwięk, prędkość, pętlę i pozycję filmu, nagłówek zrzutu, Opcje i Szczegóły, Ulubione, Znak wodny oraz otwieranie z menedżera plików. Powtórz wskazane próby w obu motywach, z czytnikiem i tekstem 200%. Pełna lista D w docs/plans/LOOP-1.md. Na POCO zainstalowano podpisaną Kliszę 0.5.0 z Przeglądarką D1–D6.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+.
- Listy R i A pozostają w docs/plans/LOOP-1.md. Uruchom EXE v0.3.3 i sprawdź menu oraz dwuklik według docs/TESTY-ZASOBNIKA.md. Odbierz prywatne repozytorium, CI i wydanie v0.2.0. Zabezpiecz stały keystore i hasła w menedżerze haseł.

## Pomiary (najwyżej 6 linii)

- E2 · część 2/3 (2026-11-24): podpisany APK 4 946 512 B, profil startowy, 0 zasobów demonstracyjnych. Usunięto 2 pakiety i puste foldery testowe z POCO. MediaStore zwrócił 0 wpisów testowych. target/ 147 918 698 B. CI na main 45455463677: najdłuższe zadanie android-release 7:46.
- E2 · część 1/3 (2026-11-24): podpisany APK 4 911 236 B, profil startowy, 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety i 9 pustych katalogów testowych. MediaStore zwrócił 0 wpisów testowych. target/ 147 918 698 B. CI na main 45444675942: release 7:23, lint 5:18. Historyczne 8:12 było z przebiegu sprzed D-289.
- E1 (2026-11-23): POCO, album Demo-0 (500 elementów), 120 Hz i speed-profile. Trzy próby, 1737 klatek, P95 CPU 10,44 ms, CPU >8,3 ms w 11,11%, po terminie 4,03%. Przywrócono 60 Hz i usunięto cztery pakiety testowe oraz dziewięć pustych folderów. MediaStore: 0 wpisów testowych. Podpisany APK 4 860 952 B, profil startowy, bez danych demonstracyjnych. target/ 147 918 698 B. CI na main: release 7:25, lint 3:01 (D-289).
- D7 (2026-11-23): POCO, dane demonstracyjne i speed-profile, 3+3 próby. P95 CPU otwarcia/zamknięcia 35,28/18,73 ms, klatki po terminie 100%/10,45%. Podpisana 0.5.0 na rzeczywistej galerii: P95 do FrameCompleted 71,48/95,15 ms. Usunięto dwa pakiety testowe i ślady. Podpisany APK 0.6.0: 4 777 648 B z profilem startowym. target/ 135823541 B. Android release w D7: 5:39 przy trafieniu w cache i 7:31 po wersjonowaniu, wobec 8:12 po zmianie klucza w D6. Szczegóły w docs/TESTY-WYDAJNOSCI-PRZEGLADARKI.md.
- D6 (2026-11-22): podpisany APK release 4 777 648 B z profilem startowym i 0 zasobów demonstracyjnych. Z POCO usunięto pakiety i foldery testowe, a MediaStore zwrócił 0 wpisów testowych. target/ 125 908 976 B. Android release w CI po zmianie klucza cache: 8:12 (build z weryfikacją podpisu 7:26), po trafieniu w odnowiony cache: 5:17.
- D5 (2026-11-22): podpisany APK release 4 462 328 B ma profil startowy i 0 zasobów demonstracyjnych. Po przerwaniu przebiegu ADB zweryfikowano wszystkie 196 testów w dziewięciu logach. Z POCO usunięto dwa pakiety i sześć pustych folderów testowych. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.

## Znane odstępstwa od planu (najwyżej 8)

- D-288: na POCO przy 120 Hz już sam CPU przekroczył 8,3 ms w 11,11% klatek podczas przewijania albumu. Cel D-034 to mniej niż 1%.
- D-285: Otwarcie Przeglądarki w trzech próbach zaczęło ruch w trzeciej klatce (47,99–75,08 ms od obsługi tapnięcia). Cel D-034 pozostaje bez zmian.
- D-275: tło aktywnej ikonki dźwięku ma krycie 42% przy 40% w DS-EKRANY-6. Stan bez ścieżki używa 65%. Oba stany osiągają kontrast 3:1 na białej klatce.
- D-266: bez obrazu w RAM Przeglądarka otwiera się od razu. Jeśli kafelek bieżącego zdjęcia jest poza ekranem, zamknięcie wygasza podgląd i zachowuje miejsce w siatce.
- D-262: przy 10 000 rekordów i speed-profile mediana gotowej siatki to 626,24 ms (cel ≤400 ms), a sam CPU przekraczał 8,3 ms w 10,98%/100% klatek przewijania 4/12 (cel <1%). Prawdziwa galeria przy 120 Hz osiągnęła 897 ms i 42,46%/100% pełnych klatek >8,3 ms.
- D-220: enrichmentVersion = 1 obejmuje podstawowe metadane B6; hash percepcyjny, jasność i laplasjan z KL-INDEKS-5 powstają w wyodrębnionym H1, SHA-256 w H1/T3. Prezentacja podglądów/Szczegółów w C3/D3.
- D-211/D-212: migracja jednorazowo uzupełnia właściciela pliku pełnym odczytem. Bez dostępu do wszystkich plików brak mediów nie potwierdza braku folderu; retencja może zacząć się później. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.
- D-209: Android 13 wymaga liniowego porównania samych ID do wykrywania usunięć po przerwie procesu. Pełne metadane są pobierane tylko przy pierwszym odczycie lub zmianie wersji; później przyrostowo. Zmiana wersji odłącza stare ID, bez zgadywania tożsamości po nazwie.

## Dług techniczny (najwyżej 5)
- E1 (D-288): Rozdzielić czas głównego wątku i renderowania w śladach przewijania albumu, a następnie powtórzyć trzy próby.
- D7 (D-285): Rozdzielić koszt pierwszej kompozycji Przeglądarki i oczekiwania na pierwszy krok animacji. Powtórzyć oba pomiary na POCO po poprawce.
- C7 (D-262): uchwyt przy 4 kolumnach dwukrotnie zatrzymał Macrobenchmark na odczycie widoczności po geście. Dwa ślady ukończonych iteracji dały agregaty, a testy zachowania uchwytu przeszły. Potrzebna stabilna seria trzech prób. Pomiar przewijania albumu w E1.
