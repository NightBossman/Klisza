# Znaczki i zaznaczanie — C5

Etap pętli 1, wersja 0.4.0. Decyzje: D-038, D-040, D-094, D-246 i D-247.

## Zakres

Kafelki pokazują typ, Ulubione i Na PC, a w trybie zaznaczania także pole wyboru. Przy 4 kolumnach film ma czas, przy 8 samą ikonę, przy 12 mały symbol. GIF/animacja, zdjęcie ruchome, HDR i RAW zachowują znaczek przy włączonych Oszczędnych znaczkach; to ustawienie ukrywa wyłącznie typ zwykłego zdjęcia. Ikony pochodzą z istniejącego generatora Lucide, teksty z strings.xml, gradient i cień z tokenów DESIGN. Tekst dekoracyjnego znaczka mieści się w kafelku także przy powiększeniu; pełne znaczenie pozostaje w opisie czytnika.

Schemat Room 4 dodaje trzy cechy typu. Kolejka B6 z wersją wzbogacania 2 nadrabia je dla istniejących plików bez ponownego pełnego odczytu MediaStore. Migracja zachowuje wcześniejsze metadane oraz punkt synchronizacji. Nagłówek ImageDecoder rozpoznaje animację; XMP Google zdjęcie ruchome, a XMP Adobe HDR. Kolor HLG/PQ zdjęcia jest odczytywany od Androida 14, filmu także na referencji z Androidem 13. RAW wymaga odpowiedniego MIME; sam TIFF i rozszerzenie nie są dowodem. Nieznany typ pozostaje zwykłym zdjęciem/filmem do otrzymania wiarygodnych danych.

Ulubione i Na PC pochodzą z osobnych tabel indeksu, przez EXISTS. Stan kolejki nie wystarcza do Na PC; wiele odbiorów jednego elementu nie powiela kafelka ani licznika. Rzeczywiste zapisy Ulubionych i odbiorów dołączą w D4/T; C5 testuje ich prezentację na izolowanej bazie.

Przytrzymanie uruchamia wybór, tapnięcie go przełącza, a przeciąganie dodaje albo odejmuje odwracalny zakres. Kolejność ID jest stała na czas gestu. Przy aktywnym zakresie zwykłe przewijanie siatki nie przejmuje pionowego ruchu. Strefa 48 dp uruchamia autoprzewijanie z szybkością do 800 dp/s, na klatkach tylko przy krawędzi i możliwym przewijaniu. Puszczenie, dezaktywacja lub opuszczenie siatki kończy gest. Zmiany metadanych nie zrywają dotyku; wybór usuwa elementy, których już nie ma w siatce.

Nagłówek przełącza cały dzień/miesiąc/Bez daty, a częściowy wybór dopełnia. Licznik zastępuje zakładki, sumuje rozmiar i potwierdzone Na PC, pozostaje widoczny podczas przewijania. Gotowe i wstecz kończą zaznaczanie. Stan należy do nawigacji z C2; zapis i odtworzenie w SavedStateHandle nadal pokrywają testy NavigationStateTest.

Pasek z ikonami i podpisami z DS-EKRANY-4 pojawi się wraz z pierwszą gotową akcją. Zgodnie z kolejnością planu i D-247: udostępnianie D3, Ulubione D4, album E2, usuwanie F, wysyłka T. C5 nie pokazuje zaślepek ani pustej pigułki.

## Mapa wymagań

| Wymaganie | Dowód automatyczny / odbiór |
|---|---|
| KL-SIATKA-3, DS-EKRANY-3, D-038 | TileBadgeTest: zwykłe/specjalne typy, Oszczędne znaczki, czas filmu z godzinami, porównanie projekcji. TileBadgesScreenTest: pięć typów specjalnych/filmu, trzy gęstości, oba motywy i 200% na białym obrazie. Odbiór czytelności poniżej. |
| KL-SIATKA-5, D-040 | SelectionModeTest: oba kierunki, odwracanie i odejmowanie zakresu, wybór grup, sumy i brak przepełnienia. SelectionScreenTest: prawdziwy długi dotyk, tap, wstecz/Gotowe, ciągły zakres po zmianie generacji, autoprzewijanie w obu kierunkach bez ruchów palca podczas oczekiwania, nagłówki dnia/miesiąca/Bez daty, zmiana gęstości i usunięcie elementu z widoku. |
| KL-SIATKA-6, DS-DOSTEP-4 | MediaGridTest zachowuje dosłowną nazwę pliku z interpunkcją i dodaje datę/czas; TileBadgesScreenTest sprawdza Ulubione/Na PC i pełny opis mimo ukrycia zwykłego znaczka. SelectionScreenTest uruchamia wybór akcją czytnika i sprawdza semantykę selected. Odbiór czytnika poniżej. |
| DS-EKRANY-4, DS-RUCH-1–3 | Skala 88%, promień 12 dp, ikony wyboru 22 dp i sprężyny MotionScheme.expressive; przejście natychmiastowe przy wyłączonych animacjach. SelectionScreenTest zapisuje sześć podglądów końcowego stanu i sprawdza licznik/Gotowe przy 200%. Pasek akcji według granicy D-247. Odbiór ruchu poniżej. |
| DS-TYPO-3/4, DS-JEZYK-1–6, DS-DOSTEP-1–3 | Istniejące testy tokenów/formatowania, lint oraz podglądy obu motywów przy 200%. Liczby i rozmiar nie są obcinane, podpis Gotowe ma cel co najmniej 48 dp. Czytelność na rzeczywistych zdjęciach pozostaje w odbiorze. |
| Trwałość / D-094 | MediaIndexTest: migracja 3→4 i łańcuch od 1, brak migracji destrukcyjnej, zachowanie metadanych i synchronizacji. PhotosIndexTest: cechy, Ulubione i wiele potwierdzeń; brak odbioru daje brak Na PC. MediaContentReaderTest: jawne XMP i ich usunięcie. Testy kolejki B6 obejmują nową wersję. |

## Weryfikacja na telefonie

Testy używają osobnych baz i pakietu debug; podglądy zawierają syntetyczne białe miniatury oraz testowe opisy. Test autoprzewijania przekazuje jeden ciągły strumień MotionEvent przez okno aktywności i prowadzi zegar Compose bez czekania Espresso w środku gestu. Oczekiwanie na bezczynność podczas celowego ruchu nie może sprawdzić tego scenariusza. Po zwolnieniu palca test sprawdza przyrost zakresu poza początkowy viewport i powrót na początek.

Wynik 2026-11-05: 87 testów JVM i pełne 164 testy telefonu przeszły (303,935 s). Po końcowej korekcie średnicy symbolu zdjęcia do 8 dp i sprężynowego pojawiania się znacznika powtórzono osiem testów ekranów — wszystkie przeszły (46,129 s). Debug, podpisany release, benchmarkRelease, nonMinifiedRelease, lintDebug i verifyModuleBoundaries są poprawne; repo-guard i kontrola lucide-gen nie znalazły naruszeń.

Obejrzano 12 podglądów przy 200%, oba motywy i trzy gęstości. Finalny APK ma 2 880 253 B, poprawny podpis i profil startowy, bez syntetycznych zasobów; zainstalowano go i uruchomiono na referencyjnym telefonie. Usunięto pakiety debug/test z prywatnymi danymi oraz 10 454 KiB cache, siedem pustych folderów testowych i lokalne PNG. Przed odinstalowaniem zapytanie ograniczone do właściciela pakietu debug zwróciło zero wpisów MediaStore; pozostał tylko pakiet release. Target miał 4 605 671 380 B, poniżej 5 GB. Małe raporty i logi są w ignorowanym local/c5-selection/.

Wydajność pozostaje bramką C7 według D-034/D-245; testy debug sprawdzają zachowanie, nie płynność release.

## Lista odbioru właściciela

- [ ] Przy 4/8/12 kolumnach obejrzyj znaczki na jasnych i ciemnych zdjęciach. Film przy 4 ma pełny czas; przy 8/12 pozostaje symbol. Przy 12 sprawdź także rozróżnienie małego symbolu i pola wyboru.
- [ ] W Ustawienia → Wygląd włącz Oszczędne znaczki, wróć do siatki i uruchom aplikację ponownie. Zwykłe zdjęcia tracą znaczek typu, filmy i rozpoznane typy specjalne go zachowują. Serce i Na PC pozostają niezależne; rzeczywiste nadawanie tych znaczników po D4/T.
- [ ] Sprawdź posiadany GIF/animowany WebP, zdjęcie ruchome, HDR i RAW po ukończeniu wzbogacania. Nierozpoznany format zgłoś jako konkretny przypadek; nie udostępniaj prywatnego zdjęcia w repo. Kolor HLG/PQ zdjęć wymaga także odbioru na Androidzie 14+.
- [ ] Przytrzymaj kafelek, przeciągnij przez kilka rzędów, cofnij palec i przytrzymaj go przy dolnej, potem górnej krawędzi. Zakres ma się odwracać, a siatka przewijać bez dalszego poruszania palcem. Powinny być wyczuwalne sygnały wejścia i kolejnych kafelków.
- [ ] Tapnij nagłówek dnia, potem miesiąca przy 8/12 kolumnach i Bez daty. Sprawdź pełny i częściowy wybór, licznik elementów/rozmiaru, Gotowe i gest wstecz. Zaznaczenie blokuje przełączenie zakładki.
- [ ] Obejrzyj kurczenie do 88%, zaokrąglenie i pojawienie znacznika w obu motywach, także przy systemowej skali animacji 0. Przy tekście 200% licznik i Gotowe mają pozostać czytelne.
- [ ] Czytnikiem ekranu sprawdź typ, datę, czas filmu, rozpoznany typ specjalny, Ulubione/Na PC, akcję Zaznacz i stan zaznaczenia. Pozostały odbiór C1–C4 pozostaje aktualny.
