# STATUS — Klisza / Ciemnia

Wersja: 1.0.1 · Aktywna pętla: brak · Pętla 1 zamknięta (docs/plans/LOOP-1.md)
Bieżący etap: brak · W3 zakończony

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ✅ · E ✅ · F ✅ · G ✅ · H ✅ · T ✅ · W ✅

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- Wydanie 1.0.1 (2026-12-04): opublikowano [v1.0.1](https://github.com/NightBossman/Klisza/releases/tag/v1.0.1) z poprawką nagłówka powiadomień Ciemni. Toasty mają nadawcę zapisanego w rejestrze, więc nagłówek „Ciemnia” nie zależy od istnienia ikony. Ikona ma GUID wyliczany ze ścieżki EXE, a odinstalowanie usuwa wpis i plik ikony (D-366–367). Zaliczone testy Ciemni (także z czterema wątkami), clippy, rustfmt, repo-guard, kontrole EXE release, 22 kontrole wydania, CI i workflow Release. Prawdziwy dymek potwierdził identyfikator nadawcy. Pobrany APK ma `versionCode` 10001 i ten sam certyfikat podpisu co 1.0.0.
- W3 (2026-12-04): opublikowano stabilne [v1.0.0](https://github.com/NightBossman/Klisza/releases/tag/v1.0.0) z podpisanym APK i `ciemnia.exe`. Zaliczone buildy, testy JVM i Rust, 23 testy strażnika, 22 kontrole wydania i workflow Release. Sprawdzono pobrane pliki oraz zgodność podpisu Kliszy z v0.11.0 (D-365).
- W2 (2026-12-03): raport zgodności obejmuje 323 wymagania, 15 pozycji z odstępstwem, dowody i próby odbioru oraz zestawienie pomiarów (D-364). Zaliczone 23 testy repo-guard i kontrola kompletności raportu oraz odnośników.
- W1 (2026-12-03): pełne README z instrukcjami, diagramem i trzema zrzutami z wydania 0.11.0, LICENSE, wykaz licencji i instrukcja ustawień GitHuba (D-362). Zaliczone 31 testów narzędzi, kontrole generatorów, repo-guard i podpis APK. Poprawka CI porządkuje zdarzenia ponownego parowania Ciemni (D-363).
- T7 (2026-12-03): 14 scenariuszy zgodności na emulatorze i pełna Paczka z POCO do Ciemni (D-360–361). Zaliczone 375 testów Rust, testy JVM, podpis, lint, granice modułów, zasoby i repo-guard. Wersja 0.11.0.
- T6 (2026-12-02): Klisza zapisuje ustawienia archiwizacji albumu, prowadzi przez Sprzątacza, wysyłkę i zwolnienie miejsca, zbiera nowe elementy w automatycznych Paczkach, odtwarza znaczniki „Na PC” i kolejkuje zmianę nazwy folderu na PC. Statystyki pokazują „Kopię zapasową” (D-355–359). Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby, repo-guard, migracja Room 13→14 w SQLite, 160 uruchomień testów JVM, 84 próby zakresu i 270 prób regresji na POCO w pamięci telefonu.
- T5 (2026-12-02): Klisza ostrzega przed usunięciem, wysyła z Kosza ze wstrzymaną retencją i zgłasza F1 po usunięciu oczekującego pliku spoza Kliszy (D-352–354). Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby, repo-guard, 68 uruchomień testów JVM, 83 próby zakresu i 267 prób regresji na POCO w pamięci telefonu.
- T4 · część 2/2 (2026-12-02): Centrum pokazuje karty błędów i ponawia wybrany błąd Paczki. „Testuj połączenie” pokazuje wyniki kolejnych kontroli i opcjonalną przepustowość. Dziennik udostępnia do 500 zdarzeń (D-348–350). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 157 testów JVM, 57 prób zakresu i 264 próby regresji na POCO. Próbę karty SD pominięto.

## Następne
- Odbiór wydania 1.0.0 i obserwacje z pierwszego tygodnia używania.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- brak

## Zadania właściciela (najwyżej 5)
- Zaktualizuj Ciemnię do 1.0.1 (uruchom nowy `ciemnia.exe` z wydania) i sprawdź, że toasty i grupa w Centrum akcji mają nagłówek „Ciemnia” z ikoną, także gdy zakończysz Ciemnię zaraz po powiadomieniu. Jeśli ikona zniknie z widocznej części zasobnika, przypnij ją ponownie (D-366). Lista W (1.0.0): obejrzyj README na GitHubie, w tym diagram, zrzuty i ikony. Sprawdź instalację Kliszy przez Obtainium lub ADB oraz aktualizację Ciemni z tego samego wydania. Ustaw opis, tematy i obraz podglądu według instrukcji z README. Pierwszy tydzień używania zapisz w sekcji „Obserwacje” w `docs/backlog/PETLA-2-KANDYDACI.md`. Pozostałe próby odbioru są wskazane przy wymaganiach w `docs/plans/LOOP-1-RAPORT.md`. Lista T (0.11.0): na danych demonstracyjnych odbierz parowanie z obu aparatów, wskaźnik, adres ręczny i zapominanie. Sprawdź Paczki, wznowienie po przerwaniu Wi-Fi, „Na PC”, powiadomienia, Centrum Ciemni i diagnostykę. Odbierz ostrzeżenia usuwania, Kosz, archiwizację, zmianę folderu na PC i „Kopię zapasową”. Powtórz wskazane próby w obu motywach, przy tekście 200%, z czytnikiem i skalą animacji 0. Szczegóły w liście T w docs/plans/LOOP-1.md. POCO ma podpisaną kompilację 0.10.0 użytą w próbie. Lista H (0.10.0): sprawdź karty, sumę i odliczanie „Duże i nieotwierane”, egzemplarz „Zostaw” i Przeglądarkę grupy. Sprawdź „Pokaż w siatce”, „Uprzątnij album”, ignorowanie, cztery progi i przeniesienie do Kosza. Odbierz oba motywy, tekst 200%, czytnik ekranu i skalę animacji 0. Pełne listy w docs/plans/LOOP-1.md.
- Lista G (0.9.0): sprawdź rekordy, przejścia „Otwórz” i „Pokaż w siatce”, wspólny przełącznik ukryć oraz izolację Prywatnych. Sprawdź podziały, aktualizację postępu i skok z miesiąca do Wstęgi. Wykresy i akcje odbierz w obu motywach, z tekstem 200%, czytnikiem ekranu i skalą animacji 0. Lista F (0.8.0): przywróć element na jego miejsce i sprawdź datę, skrócenie retencji i ostrzeżenia w debug, działanie albumów systemowych i klasy Aplikacji, przerwanie, opróżnianie Kosza i blokadę Prywatnych. Szczegóły w docs/plans/LOOP-1.md.
- Lista E (0.7.0): sprawdź sekcje Albumów z Galerii MIUI, przenoszenie, kopiowanie, Cofnij i ostatnie cele w Dodaj do albumu, Nowy album, zmianę nazwy i okładkę oraz sugestię ukrycia grafik gry. Odbierz Prywatne odciskiem palca i PIN-em, blokadę po powrocie oraz izolację. Szczegóły w docs/TESTY-ZAKLADKI-ALBUMY.md i docs/TESTY-PRYWATNYCH.md, w tym oba motywy, tekst 200%, czytnik i skala animacji 0.
- Lista D (0.6.0): sprawdź na podpisanym APK kolejność i powrót do kafelka, tryb immersyjny, czarne tło, skalę animacji 0, zdjęcie ≥50 MP, GIF/WebP i zdjęcie ruchome. Sprawdź Pasek klatek z pamięcią i haptyką, dźwięk, prędkość, pętlę i pozycję filmu, nagłówek zrzutu, Opcje i Szczegóły, Ulubione, Znak wodny oraz otwieranie z menedżera plików. Powtórz wskazane próby w obu motywach, z czytnikiem i tekstem 200%. Pełna lista D w docs/plans/LOOP-1.md. Na POCO zainstalowano podpisaną Kliszę 0.5.0 z Przeglądarką D1–D6.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0. Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+. Listy R i A są w docs/plans/LOOP-1.md. Odbiór EXE v0.3.3 według docs/TESTY-ZASOBNIKA.md, odbiór repozytorium, CI i wydania v0.2.0 oraz zabezpieczenie keystore i haseł pozostają do wykonania.

## Pomiary (najwyżej 6 linii)

- 1.0.1 (2026-12-04): opublikowany `ciemnia.exe` ma 2 814 976 B, a `klisza.apk` 7 265 862 B, tyle samo co w 1.0.0. Oba pobrane APK usunięto. Katalog `target/` ma 1 937 552 907 B.
- W3 (2026-12-04): opublikowany `klisza.apk` ma 7 265 862 B, a `ciemnia.exe` ma 2 805 760 B. Usunięto kopie pobranych plików. Katalog `target/` miał 7 914 345 780 B przed `cargo clean`.
- W2 (2026-12-03): raport zebrał pomiary z C, D, E, R i T. Katalog `target/` ma 4 343 548 929 B.
- W1 (2026-12-03): 23 elementy demonstracyjne w emulatorze Androida 13, trzy PNG 720 × 1600, obraz podglądu 1280 × 640. Usunięto tymczasowe SDK, AVD i pliki demonstracyjne. target/ 881862121 B.
- T7 (2026-12-03): podpisana Klisza 0.10.0 na POCO i izolowana natywna Ciemnia release 0.10.0. Wi-Fi: 3 elementy, 524 409 B, 466 ms od rozpoczęcia do zakończenia Paczki, 1,125 MB/s. Zgodne SHA-256, 3 znaczniki „Na PC”, zero błędów. Uprzątnięto 3 demonstracyjne pliki, wpisy MediaStore i testowe parowanie. target/ 25886805 B.
- T6 (2026-12-02): podpisany APK 7265858 B zawiera profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, 42 katalogi i 41 wpisów MediaStore. Usunięto pusty Kosz debug. Przywrócono ustawienie ekranu. Pozostało 0 nowych katalogów testowych. target/ 25888177 B.

## Znane odstępstwa od planu (najwyżej 8)

- D-347: Centrum pokazuje ikonę zastępczą dla wpisów z Kosza oraz dla plików niedostępnych w galerii.
- D-332: na Androidzie 13 Klisza zamyka nasłuch mDNS po zejściu z pierwszego planu przy pustej kolejce. System może jeszcze kończyć pojedyncze rozpoczęte rozwiązywanie adresu.
- D-305: odwrócenie przeniesienia dotyczącego Prywatnych wymaga ponownego wskazania albumu. Wyjęcie wymaga odblokowania.
- D-288 i D-285: przewijanie albumu przy 120 Hz ma 11,11% klatek z samym CPU >8,3 ms. Otwarcie Przeglądarki zaczęło ruch w trzeciej klatce (47,99–75,08 ms).
- D-364: pełne zestawienie odstępstw w raporcie pętli, w tym zakres instrumentacji galerii, pracownicy zapisu Ciemni i krótkie timery obsługi zasobnika oraz parowania.
- D-275: tło aktywnej ikonki dźwięku ma krycie 42% przy 40% w DS-EKRANY-6. Stan bez ścieżki używa 65%. Oba stany osiągają kontrast 3:1 na białej klatce.
- D-266: bez obrazu w RAM Przeglądarka otwiera się od razu. Jeśli kafelek bieżącego zdjęcia jest poza ekranem, zamknięcie wygasza podgląd i zachowuje miejsce w siatce.
- D-262: przy 10 000 rekordów i speed-profile mediana gotowej siatki to 626,24 ms (cel ≤400 ms), a sam CPU przekraczał 8,3 ms w 10,98%/100% klatek przewijania 4/12 (cel <1%). Prawdziwa galeria przy 120 Hz osiągnęła 897 ms i 42,46%/100% pełnych klatek >8,3 ms.

## Dług techniczny (najwyżej 5)
- C6: W regresji T3 pierwsze otwarcie Sortowania raz nie znalazło węzła „Menu”. Powtórka wszystkich czterech prób przeszła. Przy kolejnym wystąpieniu sprawdź aktywność i widoczność paska po renderowaniu.
- F4: W pełnej regresji G2 wznowienie usuwania albumu raz zostawiło jeden z dwóch potwierdzonych elementów. Powtórka klasy przeszła. Przy kolejnym wystąpieniu zebrać stan generacji MediaStore, wpisu indeksu i zapisu zamiaru.
- E1 (D-288): Rozdzielić czas głównego wątku i renderowania w śladach przewijania albumu, a następnie powtórzyć trzy próby.
- D7 (D-285): Rozdzielić koszt pierwszej kompozycji Przeglądarki i oczekiwania na pierwszy krok animacji. Powtórzyć oba pomiary na POCO po poprawce.
- C7 (D-262): uchwyt przy 4 kolumnach dwukrotnie zatrzymał Macrobenchmark na odczycie widoczności po geście. Dwa ślady ukończonych iteracji dały agregaty, a testy zachowania uchwytu przeszły. Potrzebna stabilna seria trzech prób. Pomiar przewijania albumu w E1.
