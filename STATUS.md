# STATUS — Klisza / Ciemnia

Wersja: 0.5.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: D7 — Wydajność Przeglądarki

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- D6 (2026-11-22): Znak wodny ma edytor z podglądem i presetami w Opcjach zdjęcia oraz w zaznaczeniu. Kopie zachowują datę i mają normalną orientację EXIF (D-282–283). Przeszło 27 testów zakresu i wszystkie 202 na POCO. Po korekcie odczytu komunikatu przeszły 106 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i CI 6/6.
- D5 (2026-11-22): Klisza otwiera zdjęcia i filmy z innych aplikacji. Przeglądarka pokazuje widoczne strony albumu rozpoznanego elementu lub pojedynczy plik (D-281). Przeszło 106 testów JVM, 196 testów na POCO i dodatkowa seria 21 testów zakresu. Próba ACTION_VIEW z ADB otworzyła film i zamknęła podgląd po Wstecz. Buildy debug, release i benchmark, lint, granice modułów, repo-guard oraz Lucide przeszły. CI 6/6, najdłuższe zadanie 5:29.
- D4 (2026-11-22): Ulubione działają w Przeglądarce i zaznaczeniu (D-280). Przeszło 27 testów zakresu i wszystkie 193 testy na POCO. Pierwsza seria zaliczyła 172 przed limitem 5 minut, druga pozostałe 21. Przeszły 103 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i CI 6/6 (najdłuższe 7:30).
- D3 (2026-11-22): Opcje otwierają Szczegóły, kadrowanie tapety dla zdjęcia i dwa systemowe wybory aplikacji. Szczegóły pokazują dane pliku i oznaczają rozbieżności dat (D-278–279). Przed korektą tekstu komunikatu 190 testów na POCO i 17 prób zakresu. Po korekcie 103 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i CI 6/6 (najdłuższe 5:09).
- D2 · część 2/2 (2026-11-21): Pasek klatek pokazuje 15 próbek z klatek kluczowych i korzysta z pamięci RAM oraz dysku. Przewijanie działa na pauzie, z haptyką przy pełnych sekundach, dokładną klatką po puszczeniu i zmianą pozycji przez czytnik ekranu (D-276–277). 101 JVM, 187 na POCO i 14 dodatkowych prób zakresu. Buildy Androida, lint, granice modułów, repo-guard i Lucide OK. CI 6/6, najdłuższe zadanie 6:30.
- D2 · część 1/2 (2026-11-21): Filmy czekają na Odtwórz. Przeglądarka obsługuje trzy stany dźwięku, globalne wyciszenie, cztery prędkości, pętlę do 30 s i zapis pozycji dłuższych filmów (D-274–275). 101 JVM, 182/184 na POCO w pełnej serii i 9/9 testów indeksu po korekcie. Buildy Androida, lint, granice modułów, repo-guard i Lucide OK.
- D1 · część 3/3 (2026-11-21): Przeglądarka powiększa zdjęcia podwójnym tapnięciem i szczypaniem, dekoduje widoczne fragmenty, zapętla GIF i animowany WebP oraz odtwarza klip po przytrzymaniu zdjęcia ruchomego (D-270–272). 99 JVM, 181 na POCO i 13 powtórzonych po korekcie gestu. Buildy Androida, lint, granice modułów, repo-guard i Lucide OK.
- D1 · część 2/3 (2026-11-20): Przeglądarka animuje otwarcie od miniatury i wraca do kafelka bieżącego zdjęcia. Przeciąganie w dół przesuwa, pomniejsza i wygasza zdjęcie, a krótki gest cofa ruch. 97 JVM, 177 na POCO i 9 w próbie nawigacji. Buildy debug/release/benchmark, lint, granice modułów, repo-guard i Lucide OK. D-266/D-267.

## Następne
- D7: Benchmark otwarcia i zamknięcia Przeglądarki oraz zamknięcie kategorii D.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- D7: Dwa scenariusze Macrobenchmark mierzą pierwszą klatkę z ruchem oraz czas i płynność obu przejść (D-284). Zostały pomiar na POCO po uzgodnieniu dwóch instalacji, pełna weryfikacja i wydanie 0.6.0.

## Zadania właściciela (najwyżej 5)
- Odbiór D1–D6 na podpisanym APK release. D6: sprawdź podgląd, pozycję i presety Znaku wodnego, kopie obok oryginałów oraz przerwanie zapisu zaznaczenia ze zdjęciami i filmem. Sprawdź oba motywy, czytnik ekranu i 200% tekstu. D5: otwórz zdjęcie i film z menedżera plików, sprawdź sąsiadów z albumu, pojedynczy plik spoza indeksu i powrót po Wstecz. D4: sprawdź serce, haptykę, znaczek w siatce po ponownym uruchomieniu i stan mieszanego zaznaczenia w czytniku ekranu przy 200% tekstu. D3: sprawdź systemowe kadrowanie tapety, Udostępnij i Otwórz za pomocą oraz Szczegóły zdjęcia i filmu, w tym daty, GPS, HDR i stan Na PC. Przewiń arkusz przy 200% tekstu w obu motywach i sprawdź czytnik ekranu. D2: sprawdź Pasek klatek po ponownym otwarciu, dokładną klatkę i pauzę po tapnięciu lub przeciągnięciu, haptykę, tryb immersyjny oraz czytnik ekranu przy 200% tekstu. Sprawdź też trzy stany ikonki dźwięku, podpowiedź przy zerowej głośności, prędkości, pętlę i powrót do pozycji. D1: sprawdź płynność powiększania zdjęcia ≥50 MP, podwójne tapnięcie poza środkiem, szczypanie, zapętlanie GIF/WebP i odtwarzanie klipu po przytrzymaniu zdjęcia ruchomego. Sprawdź też otwarcie i powrót do kafelka, gest w dół, skalę animacji 0, tryb immersyjny, czarne tło oraz nagłówek przy 200% tekstu. Szczegóły są na liście D w docs/plans/LOOP-1.md.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)

- D6 (2026-11-22): podpisany APK release 4 777 648 B z profilem startowym i 0 zasobów demonstracyjnych. Z POCO usunięto pakiety i foldery testowe, a MediaStore zwrócił 0 wpisów testowych. target/ 125 908 976 B. Android release w CI po zmianie klucza cache: 8:12 (build z weryfikacją podpisu 7:26), po trafieniu w odnowiony cache: 5:17.
- D5 (2026-11-22): podpisany APK release 4 462 328 B ma profil startowy i 0 zasobów demonstracyjnych. Po przerwaniu przebiegu ADB zweryfikowano wszystkie 196 testów w dziewięciu logach. Z POCO usunięto dwa pakiety i sześć pustych folderów testowych. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.
- D4 (2026-11-22): podpisany APK release 4 429 180 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto dwa pakiety i sześć pustych folderów testowych. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.
- D3 (2026-11-22): podpisany APK release 4 412 408 B ma profil startowy i 0 zasobów demonstracyjnych. Z POCO usunięto dwa pakiety oraz sześć pustych folderów testowych. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.
- D2 2/2 (2026-11-21): podpisany APK release 4 162 211 B z profilem startowym, bez zasobów demonstracyjnych. Z POCO usunięto dwa pakiety i sześć pustych folderów testowych. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.
- D2 1/2 (2026-11-21): podpisany APK release 4 145 679 B z profilem i bez zasobów demonstracyjnych. Z POCO usunięto dwa pakiety testowe i pięć pustych folderów. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.

## Znane odstępstwa od planu (najwyżej 8)

- D-275: tło aktywnej ikonki dźwięku ma krycie 42% przy 40% w DS-EKRANY-6. Stan bez ścieżki używa 65%. Oba stany osiągają kontrast 3:1 na białej klatce.
- D-266: bez obrazu w RAM Przeglądarka otwiera się od razu. Jeśli kafelek bieżącego zdjęcia jest poza ekranem, zamknięcie wygasza podgląd i zachowuje miejsce w siatce.
- D-262: przy 10 000 rekordów i speed-profile mediana gotowej siatki to 626,24 ms (cel ≤400 ms), a sam CPU przekraczał 8,3 ms w 10,98%/100% klatek przewijania 4/12 (cel <1%). Prawdziwa galeria przy 120 Hz osiągnęła 897 ms i 42,46%/100% pełnych klatek >8,3 ms.
- D-220: enrichmentVersion = 1 obejmuje podstawowe metadane B6; hash percepcyjny, jasność i laplasjan z KL-INDEKS-5 powstają w wyodrębnionym H1, SHA-256 w H1/T3. Prezentacja podglądów/Szczegółów w C3/D3.
- D-211/D-212: migracja jednorazowo uzupełnia właściciela pliku pełnym odczytem. Bez dostępu do wszystkich plików brak mediów nie potwierdza braku folderu; retencja może zacząć się później. Po 90 dniach wygasają ustawienia, a minimalna tożsamość chroni relacje metadanych.
- D-209: Android 13 wymaga liniowego porównania samych ID do wykrywania usunięć po przerwie procesu. Pełne metadane są pobierane tylko przy pierwszym odczycie lub zmianie wersji; później przyrostowo. Zmiana wersji odłącza stare ID, bez zgadywania tożsamości po nazwie.
- D-190/D-191: zasoby mierzone na pulpicie właściciela z ikoną, przy drugim starcie i bez obcych bibliotek; indeks 8 B, końcowa historia poza zakresem czytana strumieniowo. Limit i metryka bez zmian.
- D-171/D-179/D-181/D-187: R8 objął zasoby i narzędzia, R9 diagnostykę, R10 szybkość i zamknięcie R. Sesja zapisu między PUT zastąpiła D-169/D-178, D-185 cofnięta. Bramka CPU <15% i RAM ≥2 GB, bez powtórek. Osobne wyniki strumienia (próg 200 MB/s) i trwałej operacji (wymagane sync_all).

## Dług techniczny (najwyżej 5)
- C7 (D-262): uchwyt przy 4 kolumnach dwukrotnie zatrzymał Macrobenchmark na odczycie widoczności po geście. Dwa ślady ukończonych iteracji dały agregaty, a testy zachowania uchwytu przeszły. Potrzebna stabilna seria trzech prób. Pomiary Przeglądarki i albumu w D7/E1.
