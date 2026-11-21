# STATUS — Klisza / Ciemnia

Wersja: 0.5.0 · Aktywna pętla: 1 (docs/plans/LOOP-1.md)
Bieżący etap: D2 · część 2/2 — Pasek klatek

## Kategorie
A ✅ · P ✅ · R ✅ · B ✅ · C ✅ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)

- D2 · część 1/2 (2026-11-21): Filmy czekają na Odtwórz. Przeglądarka obsługuje trzy stany dźwięku, globalne wyciszenie, cztery prędkości, pętlę do 30 s i zapis pozycji dłuższych filmów (D-274–275). 101 JVM, 182/184 na POCO w pełnej serii i 9/9 testów indeksu po korekcie. Buildy Androida, lint, granice modułów, repo-guard i Lucide OK.
- D1 · część 3/3 (2026-11-21): Przeglądarka powiększa zdjęcia podwójnym tapnięciem i szczypaniem, dekoduje widoczne fragmenty, zapętla GIF i animowany WebP oraz odtwarza klip po przytrzymaniu zdjęcia ruchomego (D-270–272). 99 JVM, 181 na POCO i 13 powtórzonych po korekcie gestu. Buildy Androida, lint, granice modułów, repo-guard i Lucide OK.
- D1 · część 2/3 (2026-11-20): Przeglądarka animuje otwarcie od miniatury i wraca do kafelka bieżącego zdjęcia. Przeciąganie w dół przesuwa, pomniejsza i wygasza zdjęcie, a krótki gest cofa ruch. 97 JVM, 177 na POCO i 9 w próbie nawigacji. Buildy debug/release/benchmark, lint, granice modułów, repo-guard i Lucide OK. D-266/D-267.
- D1 · część 1/3 (2026-11-20): Przeglądarka otwiera się z siatki, ładuje sąsiadów i przewija w kolejności sortowania. Nagłówek pokazuje datę i źródło, dolny pasek ukrywa interfejs, stan startowy zapamiętuje DataStore. Poprawiono regresję przytrzymania (D-265). 97 JVM, 175 telefonu i dodatkowe 13 nawigacji/zaznaczania, buildy Androida, lint/granice, repo-guard i Lucide OK. D-263–265.
- C7 · część 2/2 (2026-11-19): spójny odczyt dużego indeksu, mniej pracy kafelka i kolejki, pomiary release 60/120 Hz i Macrobenchmark demo-media. 95 JVM, 172 telefonu, 374 Rust, buildy Androida/Ciemni, lint/granice i guard OK. Zamknięto C w 0.5.0 z odstępstwem D-262. Wyniki: docs/TESTY-WYDAJNOSCI-SIATKI.md.
- C7 · część 1/2 (2026-11-16): TTFD gotowej siatki, JankStats tylko wewnętrznie, scenariusze 4/12/szczypania i profile gestów/startu. 95 JVM, 171 telefonu, wszystkie buildy, lint/granice, guard i Lucide OK; 7 Macrobenchmark po 3 próby bez reinstalacji według D-258. TTFD z profilem mediana 627,97 ms; cele płynności niespełnione, dalsza praca w 2/2. Zwykły release zainstalowano, dane posprzątano. D-251–258, docs/TESTY-WYDAJNOSCI-SIATKI.md; wersja 0.4.0.
- C6 (2026-11-06): pięć kluczy w obu kierunkach, naturalne liczby/polska kolacja, Sortuj i Domyślne sortowanie; płaska siatka, dymki 4/8/12, reset pozycji i zachowanie zaznaczonych ID. 93 JVM, 170 telefonu i 24/9 prób zakresu, wszystkie buildy Androida, lint/granice, guard i Lucide OK. D-248–250, docs/TESTY-SORTOWANIA.md; 10 podglądów 200%, release zainstalowano, dane posprzątano. Wersja 0.4.0.
- C5 (2026-11-05): znaczki 4/8/12, typy specjalne i Oszczędne znaczki; przytrzymanie, odwracalny zakres, autoprzewijanie i nagłówki, licznik/wstecz/Gotowe oraz dostępność. 87 JVM, 164 telefonu + 8 po korekcie wyglądu, wszystkie buildy Androida, lint/granice, guard i Lucide OK. D-246/D-247, docs/TESTY-ZNACZKOW-I-ZAZNACZANIA.md; release zainstalowano, dane testowe posprzątano. Akcje według D3/D4/E/F/T, wersja 0.4.0.

## Następne
- D2 2/2: generowanie i pamięć podręczna paska klatek, przeciąganie znacznika pozycji, dokładna klatka i haptyka.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- D2 2/2: Pasek klatek i przewijanie na pauzie (D-276–277), 101 testów JVM, 14 prób zakresu i 187 w pełnej serii na POCO. Pakiety i dane testowe usunięte. Zostały podpisany release, warianty benchmark, lint, kontrola Lucide i zamknięcie etapu.

## Zadania właściciela (najwyżej 5)
- Odbiór D1 i D2 na przygotowanym APK release. D2: sprawdź trzy stany ikonki dźwięku, podpowiedź przy zerowej głośności, prędkości, pętlę i powrót do pozycji według listy D w docs/plans/LOOP-1.md. D1: sprawdź płynność powiększania zdjęcia ≥50 MP, podwójne tapnięcie poza środkiem, szczypanie, zapętlanie GIF/WebP i odtwarzanie klipu po przytrzymaniu zdjęcia ruchomego. Sprawdź też otwarcie i powrót do kafelka, gest w dół, skalę animacji 0, tryb immersyjny, czarne tło oraz nagłówek przy 200% tekstu. Szczegóły są na liście D w docs/plans/LOOP-1.md.
- Lista C (0.5.0): płynność Wstęgi i uchwyt przez kilka lat, szczypanie 4/8/12 z zachowaniem miejsca, polskie nagłówki dni/miesięcy, trzy motywy, czytelność znaczków na jasnych zdjęciach i zaznaczanie przeciąganiem z haptyką. Sortowanie, dymki, 200%, czytnik i animacje 0 według docs/TESTY-SORTOWANIA.md, TESTY-ZNACZKOW-I-ZAZNACZANIA.md, TESTY-WSTEGI.md i TESTY-SIATKI.md. Na POCO jest sprawdzony kod z metadanymi 0.4.0, wspólna wersja do pobrania to v0.5.0.
- Lista B (0.4.0): pierwszy start prowadzi przez uprawnienia i przyciski MIUI otwierają właściwe ekrany; „Które foldery są twoje?” pokazuje albumy z Galerii MIUI; „Gotowe” podaje zbliżoną liczbę elementów. Pełna lista: docs/plans/LOOP-1.md. B3–B5 także z Ustawień: trzy potwierdzenia MIUI, oznaczanie/cofnięcie folderów, okładki, tekst 200%, czytnik i animacje; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md, TESTY-ALBUMOW.md, TESTY-SYNCHRONIZACJI.md. B6: opcjonalnie podaj prawdziwą nazwę pliku Screenrecorder (docs/TESTY-DAT.md); przy odbiorze C3/D3 obejrzyj metadane po zamknięciu/powrocie, przerwie MIUI lub zmianie zasilania (docs/TESTY-WZBOGACANIA.md). Dialog części zdjęć wymaga Androida 14+.
- Pobierz i uruchom EXE z v0.3.3; sprawdź: PPM i Shift+F10 od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder, zamknięte menu nie wraca; docs/TESTY-ZASOBNIKA.md. Pozostaje odbiór R: 12 punktów w docs/plans/LOOP-1.md, w tym okno informacji, motyw/DPI, restart Eksploratora, aktualizacja/autostart, wybudzenie/sieć i parowanie. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium, zielone CI i wydanie v0.2.0; skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł (klucz jest stały).

## Pomiary (najwyżej 6 linii)

- D2 1/2 (2026-11-21): podpisany APK release 4 145 679 B z profilem i bez zasobów demonstracyjnych. Z POCO usunięto dwa pakiety testowe i pięć pustych folderów. MediaStore: 0 wpisów testowych. target/ 125 908 976 B.
- D1 3/3 (2026-11-21): JPEG 8 000 × 6 400 px z obrotem EXIF przeszedł próbę dekodowania widocznego fragmentu z próbkowaniem i w pełnej rozdzielczości. Podpisany APK release 3 210 659 B zawiera profil i 0 zasobów testowych. Z POCO usunięto dwa pakiety oraz pięć pustych folderów. MediaStore: 0 testowych wpisów. target/ 125 908 976 B.
- D1 2/3 (2026-11-20): podpisany APK release 3 144 903 B z profilem i bez zasobów demonstracyjnych. Z POCO usunięto oba pakiety testowe i 5 pustych folderów. MediaStore: 0 wpisów tych pakietów. target/ 125 908 976 B.
- D1 1/3 (2026-11-20): podpisany APK release 3 128 519 B, profil obecny, 0 zasobów demonstracyjnych. Z POCO usunięto oba pakiety testowe i 7 pustych folderów, w MediaStore zostało 0 wpisów testowych. target/ 125 908 976 B.
- C7 2/2 (2026-11-19): syntetyczne speed-profile 60 Hz, TTFD 626,24 ms, P95 CPU przewijania 4/12: 9,68/26,22 ms, uchwytu 12: 85,80 ms. Prawdziwa galeria po aktywacji profilu: 60 Hz TTFD 942 ms, P95 16,03/38,39 ms; 120 Hz 897 ms i 12,61/28,40 ms. Przywrócono 60 Hz i 4 kolumny. Usunięto cztery pakiety i ślady, 0 wpisów testowych MediaStore. target/ przed sprzątaniem 7 144 863 786 B. Raport: docs/TESTY-WYDAJNOSCI-SIATKI.md.
- C7 1/2 (2026-11-16): ręczne speed-profile, 60 Hz, syntetyczne 10k: TTFD mediana 627,97 ms; CPU >8,3 ms przewijanie 4/12: 77,37/100%, uchwyt 95,03/98,82%, szczypanie 91,89%. Cele niespełnione, D-034 do 2/2. Release 3078203 B, zainstalowany/hash/start OK. Usunięto 4 pakiety testowe, ich media (debug 99586 KiB plików +15769 KiB cache), 110503 KiB śladów i 5 pustych folderów; MediaStore 0 testowych wpisów. Target 4605671380 B (<5 GB); lokalnie tylko małe raporty/logi/skrypty. Pełne liczby i ograniczenia: docs/TESTY-WYDAJNOSCI-SIATKI.md.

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
