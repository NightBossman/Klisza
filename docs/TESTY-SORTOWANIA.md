# Sortowanie — C6

Etap pętli 1, wersja 0.4.0. Decyzje: D-027, D-039, D-248 i D-249.

## Zachowanie

Menu Zdjęć → Sortuj oraz Ustawienia → Wygląd → Domyślne sortowanie otwierają ten sam wybór pięciu kluczy i dwóch kierunków. Zastosuj utrwala oba pola atomowo w istniejącym DataStore. Anuluj i wstecz odrzucają niezapisany wybór. Data malejąco pozostaje wartością początkową. Przy dacie kierunki mają etykiety Od najstarszych/Od najnowszych. Zmiana ustawienia wraca na początek siatki, zachowując zaznaczenie według ID; samo otwarcie ustawień i powrót zachowuje przewinięcie.

Nazwy mają polską kolację niezależną od języka telefonu, normalizację kanoniczną i pomijanie wielkości liter. Ciągi cyfr ASCII porównuje ich wartość: IMG_2 przed IMG_10, również z zerami wiodącymi i liczbami dłuższymi od Long. Remisy rozstrzyga mediaId rosnąco. Wymiary porównuje pole Long, potem szerokość w wybranym kierunku (D-027). Brak daty/wymiarów/długości jest na końcu w obu kierunkach; długość dotyczy tylko filmów.

Poza datą siatka jest płaska, bez nagłówków i znaczników lat. Dymek szybkiego przewijania pokazuje wartość: dosłowną nazwę, rozmiar, pole pikseli lub długość filmu. Brakujące wartości mają etykiety Brak wymiarów/Brak długości. Przy dacie dymek nadal pokazuje miesiąc i rok albo Bez daty. Uchwyt działa w obu kierunkach przy 4/8/12 kolumnach, także po szczypaniu z niepełnym pierwszym rzędem.

Długa nazwa w dymku zajmuje najwyżej trzy wiersze z wielokropkiem; pełny, nieprzekształcony tekst pozostaje w semantyce. Promień najwyżej 28 dp zapobiega wycinaniu pierwszego i ostatniego wiersza przez pełne zaokrąglenie (D-249). Test sprawdza liczbę wierszy i pełny opis, a podglądy pochodzą z UiAutomation, obejmując rzeczywiste okno dialogowe.

Projekcja Room pobiera szerokość i wysokość z obecnego schematu 4. Porządkowanie działa poza głównym wątkiem, bez nowego skanu plików, migracji, zależności lub zmiany protokołu. Filtry Prywatnych, Kosza, ukryć i brakujących mediów pozostają w zapytaniu. Istniejące pola sortowania albumu są trwałe; ich interfejs i użycie dołączają z wnętrzem albumu w E1 (KL-ALBUMY-4).

## Mapa wymagań

| Wymaganie | Dowód automatyczny / odbiór |
|---|---|
| KL-ZDJECIA-6, D-039 | MediaSortTest: pięć kluczy w obu kierunkach, polskie litery przy angielskim języku systemu, wielkość liter, równoważne Unicode, zera i liczby 80-cyfrowe, brak metadanych i stałe remisy. PhotosIndexTest: rzeczywisty SQLite/Android, zmiana ustawień i wymiarów natychmiast zmienia kolejność bez synchronizacji. |
| KL-ZDJECIA-2–5, DS-EKRANY-2 | PhotosScrollTest: płaska geometria wszystkich gęstości, niepełny początek/koniec, pusta lista, odwrotne mapowanie i brak lat. SortingScreenTest: brak nagłówków/lat poza datą, powrót dat, wartości dymka i oba końce przy 4/8/12. Istniejące PhotosTimelineTest/PhotosFastScrollTest chronią wstęgę i ciągły dotyk po aktualizacji metadanych. |
| KL-USTAWIENIA-1 | SettingsRepositoryTest: domyślna para i trwałość po ponownym otwarciu. SettingsScreenTest: zmiana obu pól, zachowanie pozostałych ustawień i ponowne otwarcie wybranego radia przy 200%. MediaIndexTest/AlbumRepositoryTest chronią osobne zapisane pola albumu; wnętrze w E1. |
| DS-DOSTEP-2–4, DS-EKRANY-7, DS-RUCH-3 | SortingScreenTest: wybory radiowe, cele co najmniej 48 dp, przewijana treść przy 200%, Zastosuj/Anuluj, oba motywy i wyłączone animacje. Polskie zasoby i generowana ikona Lucide arrow-up-down. Rzeczywisty czytnik i odbiór wyglądu poniżej. |
| KL-SIATKA-1/5 | SortingScreenTest zachowuje zaznaczone ID po zmianie kolejności i resetuje pozycję. Istniejące GridPinchTest/SelectionScreenTest chronią szczypanie, powroty, zakres i autoprzewijanie. |

## Odbiór właściciela

- [ ] W Zdjęciach otwórz menu → Sortuj i sprawdź każdy klucz rosnąco/malejąco. Nazwy typu IMG_2/IMG_10 oraz L/Ł mają właściwą kolejność. Wymiary oznaczają pole pikseli, długość porządkuje filmy przed elementami bez długości.
- [ ] Zmień Domyślne sortowanie w Wyglądzie, wróć do Zdjęć i ponownie uruchom aplikację. Zapisany wybór ma zostać. Anuluj i wstecz nie zapisują zmiany.
- [ ] Poza datą znikają nagłówki i lata, a dymek uchwytu pokazuje bieżącą wartość. Przywróć Datę, sprawdź oba kierunki i Bez daty na końcu. Przy 4/8/12 przeciągnij do obu końców; sprawdź także po szczypaniu.
- [ ] Obejrzyj wybór i dymki w obu motywach przy 200% tekstu i skali animacji 0. Czytnik ma podawać etykiety oraz stan zaznaczenia radia; pełne nazwy plików nie zmieniają swojej pisowni.

Wydajność jest oceniana w C7 na release urządzenia referencyjnego według D-034/D-245. Testy debug sprawdzają zachowanie.
