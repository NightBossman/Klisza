# STATUS — Klisza / Ciemnia

Wersja: 0.10.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: T5 — Usuwanie a transfer

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ✅ · E ✅ · F ✅ · G ✅ · H ✅ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- T4 · część 2/2 (2026-12-02): Centrum pokazuje karty błędów i ponawia wybrany błąd Paczki. „Testuj połączenie” pokazuje wyniki kolejnych kontroli i opcjonalną przepustowość. Dziennik udostępnia do 500 zdarzeń (D-348–350). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 157 testów JVM, 57 prób zakresu i 264 próby regresji na POCO. Próbę karty SD pominięto.
- T4 · część 1/2 (2026-12-01): okno ciemni odświeża stan i mierzy opóźnienie. W toku, Kolejka i Historia pokazują Paczki oraz akcje, w tym obecność na PC (D-345–347). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 153 testy JVM, 55 prób zakresu i 262 próby regresji na POCO. Próbę karty SD pominięto.
- T3 · część 3/3 (2026-12-01): Klisza pokazuje postęp z „Wstrzymaj”, potwierdzony odbiór, błędy z kodem i opcjonalne „Ciemnia dostępna”. Ustawienia otwierają kanały Androida (D-342–344). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 152 testy JVM, 64 próby zakresu i 261 prób regresji na POCO. Próbę karty SD pominięto.
- T3 · część 2/3 (2026-11-30): WorkManager wysyła Paczki w tle przez Wi-Fi bez limitu danych i zachowuje stan ponowień. Potwierdzony odbiór aktualizuje „Na PC” i zwalnia wstrzymanie w Koszu (D-339–341). Przeszły buildy, podpis, lint, granice modułów, zasoby, repo-guard, 152 testy JVM, 40 prób zakresu i 259 prób regresji na POCO. Próbę SD pominięto.
- T3 · część 1/3 (2026-11-30): „Wyślij do Ciemni” tworzy Paczki z Przeglądarki i z zaznaczenia. Kolejka zachowuje stałe ID, prosi o zgodę na Prywatne i wznawia transfer od przesunięcia Ciemni (D-336–338). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 150 testów JVM, 37 prób zakresu i 256 prób regresji na POCO po powtórce Sortowania. Próbę SD pominięto.
- T2 (2026-11-29): Klisza paruje się ze skanera i z adresu aparatu systemowego, zapisuje dane i ostatni adres z ochroną Android Keystore oraz pokazuje wskaźnik dostępności. Ustawienia pozwalają podać adres ręczny i zapomnieć Ciemnię (D-333–335). Przeszły buildy, podpis, lint, granice modułów, zasoby, repo-guard, 148 testów JVM, 22 próby nawigacji, 2 próby adresu i 254 próby regresji na POCO. Próbę karty SD pominięto.
- T1 (2026-11-29): klient sprawdza TLS 1.3, odcisk certyfikatu i wersję protokołu. Wykrywa Ciemnię w mDNS, próbuje adresów zapasowych i mapuje błędy Wi-Fi, VPN, uprawnień oraz HTTP (D-331–332). Przeszły buildy, podpis, lint, granice modułów, zasoby, repo-guard, 142 testy JVM, 3 próby zakresu i 254 regresji na POCO. Pominięto próbę karty SD.
- H2 (2026-11-29): Sprzątacz pokazuje osiem kategorii w galerii lub albumie, grupy z „Zostaw”, „Ignoruj”, progi w Ustawieniach i potwierdzenie przeniesienia do Kosza (D-328–329). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 131 testów JVM, 374 Rust, 64 próby zakresu i 254 regresji na POCO. Próbę SD pominięto w obu seriach. Wydanie wstępne v0.10.0 opublikowane, oba pliki pobrane i zweryfikowane.

## Następne
- T5: usuwanie a transfer i ustawienie poziomu ostrzeżeń.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- T5: Ostrzeżenia, poziomy w Ustawieniach i wstrzymanie Kosza są wdrożone. Potwierdzenie odbioru uruchamia retencję.
- Skan wykrywa usunięcie oczekującego pliku spoza Kliszy i zgłasza F1 także przy Kolejce ręcznej.
- POCO: 83 próby zakresu i 267 prób regresji zaliczone. Pozostały podpisany build, testy JVM i zamknięcie etapu.

## Zadania właściciela (najwyżej 5)
- Lista T4 · część 2/2: na danych demonstracyjnych odbierz karty błędów i „Ponów”, diagnostykę z pierwszym błędem oraz osobnym pomiarem 10 MiB i kopię Dziennika zdarzeń. Szczegóły w liście T w docs/plans/LOOP-1.md. Lista T4 · część 1/2: na danych demonstracyjnych odbierz okno ciemni, W toku, Kolejkę i Historię z akcjami według listy T w docs/plans/LOOP-1.md. Sprawdź oba motywy, tekst 200%, czytnik i skalę animacji 0. Lista T3 · część 3/3: na danych demonstracyjnych odbierz cztery powiadomienia, wstrzymanie i wznowienie Paczki, ustawienia kanałów oraz ekran blokady według listy T w docs/plans/LOOP-1.md. Lista T3 · część 2/3: na danych demonstracyjnych sprawdź postęp po przejściu do innej aplikacji, wznowienie po wyłączeniu i włączeniu Wi-Fi oraz znacznik „Na PC” po odbiorze. Sprawdź, że na sieci taryfowej Paczka czeka. Lista T3 · część 1/3: odbierz tryb ręczny i ostrzeżenie z albumu Prywatne na danych demonstracyjnych. Sprawdź trzy wybory, oba motywy, tekst 200%, czytnik i skalę animacji 0. Lista T2: sprawdź skan fizycznego kodu QR w Kliszy i aparacie systemowym, zachowanie parowania po ponownym uruchomieniu, wskaźnik, adres ręczny i „Zapomnij Ciemnię”. Lista H (0.10.0): sprawdź karty, sumę i odliczanie „Duże i nieotwierane”, egzemplarz „Zostaw” i Przeglądarkę grupy. Sprawdź „Pokaż w siatce”, „Uprzątnij album”, ignorowanie, cztery progi i przeniesienie do Kosza. Odbierz oba motywy, tekst 200%, czytnik ekranu i skalę animacji 0. Pełne listy w docs/plans/LOOP-1.md.
- Lista G (0.9.0): sprawdź rekordy, przejścia „Otwórz” i „Pokaż w siatce”, wspólny przełącznik ukryć oraz izolację Prywatnych. Sprawdź podziały, aktualizację postępu i skok z miesiąca do Wstęgi. Wykresy i akcje odbierz w obu motywach, z tekstem 200%, czytnikiem ekranu i skalą animacji 0. Lista F (0.8.0): przywróć element na jego miejsce i sprawdź datę, skrócenie retencji i ostrzeżenia w debug, działanie albumów systemowych i klasy Aplikacji, przerwanie, opróżnianie Kosza i blokadę Prywatnych. Szczegóły w docs/plans/LOOP-1.md.
- Lista E (0.7.0): sprawdź sekcje Albumów z Galerii MIUI, przenoszenie, kopiowanie, Cofnij i ostatnie cele w Dodaj do albumu, Nowy album, zmianę nazwy i okładkę oraz sugestię ukrycia grafik gry. Odbierz Prywatne odciskiem palca i PIN-em, blokadę po powrocie oraz izolację. Szczegóły w docs/TESTY-ZAKLADKI-ALBUMY.md i docs/TESTY-PRYWATNYCH.md, w tym oba motywy, tekst 200%, czytnik i skala animacji 0.
- Lista D (0.6.0): sprawdź na podpisanym APK kolejność i powrót do kafelka, tryb immersyjny, czarne tło, skalę animacji 0, zdjęcie ≥50 MP, GIF/WebP i zdjęcie ruchome. Sprawdź Pasek klatek z pamięcią i haptyką, dźwięk, prędkość, pętlę i pozycję filmu, nagłówek zrzutu, Opcje i Szczegóły, Ulubione, Znak wodny oraz otwieranie z menedżera plików. Powtórz wskazane próby w obu motywach, z czytnikiem i tekstem 200%. Pełna lista D w docs/plans/LOOP-1.md. Na POCO zainstalowano podpisaną Kliszę 0.5.0 z Przeglądarką D1–D6.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0. Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+. Listy R i A są w docs/plans/LOOP-1.md. Odbiór EXE v0.3.3 według docs/TESTY-ZASOBNIKA.md, odbiór repozytorium, CI i wydania v0.2.0 oraz zabezpieczenie keystore i haseł pozostają do wykonania.

## Pomiary (najwyżej 6 linii)

- T4 · część 2/2 (2026-12-02): podpisany APK 7129738 B zawiera profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, Kosz debug, 23 katalogi i 22 wpisy MediaStore. Przywrócono ustawienie ekranu. Pozostało 0 nowych katalogów testowych. target/ 25888177 B.
- T4 · część 1/2 (2026-12-01): podpisany APK 7068854 B zawiera profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto 2 pakiety, Kosz debug, 23 katalogi i 22 wpisy MediaStore. Przywrócono ustawienie ekranu. Pozostało 0 nowych katalogów testowych. target/ 25888177 B.
- T3 · część 3/3 (2026-12-01): Podpisany APK 7 000 146 B zawiera profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto dwa pakiety, Kosz debug, 23 katalogi i 22 wpisy MediaStore. Przywrócono ustawienie ekranu. Pozostało 0 nowych katalogów testowych. target/ 25888177 B.
- T3 · część 2/3 (2026-11-30): podpisany APK 6 982 314 B zawiera profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto dwa pakiety, Kosz debug, 23 katalogi i 22 wpisy MediaStore. Ustawienie ekranu przywrócono. Pozostało 0 nowych katalogów testowych. target/ 25 888 177 B.
- T3 · część 1/3 (2026-11-30): podpisany APK 6 947 514 B zawiera profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto dwa pakiety, Kosz debug, 23 katalogi i 22 wpisy MediaStore. Ustawienie ekranu przywrócono. Pozostało 0 nowych katalogów testowych. target/ 25 888 177 B.
- T2 (2026-11-29): podpisany APK 6 879 890 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto dwa pakiety, Kosz debug, 23 katalogi i 22 wpisy MediaStore. Przywrócono ustawienie ekranu. Pozostało 0 nowych katalogów testowych. target/ 25 888 177 B.

## Znane odstępstwa od planu (najwyżej 8)

- D-347: Centrum pokazuje ikonę zastępczą dla wpisów z Kosza oraz dla plików niedostępnych w galerii.
- D-332: na Androidzie 13 Klisza zamyka nasłuch mDNS po zejściu z pierwszego planu przy pustej kolejce. System może jeszcze kończyć pojedyncze rozpoczęte rozwiązywanie adresu.
- D-305: odwrócenie przeniesienia dotyczącego Prywatnych wymaga ponownego wskazania albumu. Wyjęcie wymaga odblokowania.
- D-288: na POCO przy 120 Hz już sam CPU przekroczył 8,3 ms w 11,11% klatek podczas przewijania albumu. Cel D-034 to mniej niż 1%.
- D-285: Otwarcie Przeglądarki w trzech próbach zaczęło ruch w trzeciej klatce (47,99–75,08 ms od obsługi tapnięcia). Cel D-034 pozostaje bez zmian.
- D-275: tło aktywnej ikonki dźwięku ma krycie 42% przy 40% w DS-EKRANY-6. Stan bez ścieżki używa 65%. Oba stany osiągają kontrast 3:1 na białej klatce.
- D-266: bez obrazu w RAM Przeglądarka otwiera się od razu. Jeśli kafelek bieżącego zdjęcia jest poza ekranem, zamknięcie wygasza podgląd i zachowuje miejsce w siatce.
- D-262: przy 10 000 rekordów i speed-profile mediana gotowej siatki to 626,24 ms (cel ≤400 ms), a sam CPU przekraczał 8,3 ms w 10,98%/100% klatek przewijania 4/12 (cel <1%). Prawdziwa galeria przy 120 Hz osiągnęła 897 ms i 42,46%/100% pełnych klatek >8,3 ms.

## Dług techniczny (najwyżej 5)
- C6: W regresji T3 pierwsze otwarcie Sortowania raz nie znalazło węzła „Menu”. Powtórka wszystkich czterech prób przeszła. Przy kolejnym wystąpieniu sprawdź aktywność i widoczność paska po renderowaniu.
- F4: W pełnej regresji G2 wznowienie usuwania albumu raz zostawiło jeden z dwóch potwierdzonych elementów. Powtórka klasy przeszła. Przy kolejnym wystąpieniu zebrać stan generacji MediaStore, wpisu indeksu i zapisu zamiaru.
- E1 (D-288): Rozdzielić czas głównego wątku i renderowania w śladach przewijania albumu, a następnie powtórzyć trzy próby.
- D7 (D-285): Rozdzielić koszt pierwszej kompozycji Przeglądarki i oczekiwania na pierwszy krok animacji. Powtórzyć oba pomiary na POCO po poprawce.
- C7 (D-262): uchwyt przy 4 kolumnach dwukrotnie zatrzymał Macrobenchmark na odczycie widoczności po geście. Dwa ślady ukończonych iteracji dały agregaty, a testy zachowania uchwytu przeszły. Potrzebna stabilna seria trzech prób. Pomiar przewijania albumu w E1.
