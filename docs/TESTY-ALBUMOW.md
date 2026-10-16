# Albumy i klasy folderów — B5

Stan: 2026-10-16. Wymagania KL-ALBUM-1–4, krok 7 KL-START-1, D-031, D-032 i D-107. Decyzje wykonawcze: D-211–D-213. Dane testowe są syntetyczne, a rzeczywiste URI tworzy i sprząta MediaStoreSyncTest z filmu tools/demo-media. Żaden test nie zmienia albumów ani zdjęć właściciela.

## Mapa wymagań

| Wymaganie | Dowód automatyczny | Odbiór właściciela / granica etapu |
|---|---|---|
| KL-ALBUM-1 | AlbumRepositoryTest: ta sama ścieżka/wolumen przywraca ID i ustawienia; inny wolumen ich nie przejmuje; pusty istniejący folder nie jest brakujący; granica 90 dni; reset ustawień i reguły ukrycia bez usuwania elementów/ulubionych; atomowe relocateAlbum zachowuje ID, archiwizację i ścieżki, a konflikt cofa całą transakcję. MediaIndexTest sprawdza ponowne otwarcie i migrację 1→2. | Fizyczne przenoszenie i zmiana nazwy folderu oraz powiadomienie Ciemni powstaną w E/T. Nie zgadujemy zewnętrznej zmiany nazwy po podobieństwie plików. |
| KL-ALBUM-2 | FolderPolicyTest sprawdza wszystkie osiem dokładnych ścieżek SYSTEM, pierwszeństwo ochrony i brak dziedziczenia przez zwykłe podfoldery. | Sprawdź obecność swoich albumów z Galerii MIUI na ekranie wyboru. |
| KL-ALBUM-3 | FolderPolicyTest: całe segmenty Android/media/pakiet, znana lista aplikacji z podfolderami, ścisła większość >50%, remis, rozproszone pakiety, puste dane i wyjątki galerii/menedżerów. AlbumRepositoryTest sprawdza przeliczenie po zmianie elementów. MediaStoreSyncTest odczytuje rzeczywisty pakiet pliku demonstracyjnego. | Nieznany pakiet galerii lub menedżera może wymagać rozszerzenia jawnej listy neutralPackages z decyzją. Brak widocznego właściciela pozostawia UNKNOWN. |
| KL-ALBUM-4, D-107 | ClaimFoldersStateTest: hurtowe oznaczenie, cofnięcie i przywrócenie zaznaczenia; odświeżenie odrzuca brakujące/chronione wybory. AlbumRepositoryTest sprawdza atomową odmowę, gdy choć jeden folder jest chroniony. OnboardingScreenTest sprawdza ostrzeżenie, Anuluj, Pomiń oraz pełny przepływ Ustawienia → oznaczenie → menu albumu → cofnięcie. | W Ustawieniach → Widoczność → Które foldery są twoje? wybierz własny folder, potwierdź i ponownie otwórz ekran; w menu albumu cofnij oznaczenie. Pełne menu albumu powstanie w C/E. |
| KL-START-1 krok 7, KL-START-5 | OnboardingTest i OnboardingStateTest sprawdzają kolejność, pominięcie, warunkowe MIUI i powrót po przywróceniu. Ekran czeka na rzeczywiste Ready przed zatwierdzeniem, przy błędzie pozwala ponowić lub pominąć. | Sprawdź krok po MIUI, przed Gotowe, i ponowne otwarcie bez pozostałych kroków przez Ustawienia. |
| DS-EKRANY-8, DS-ODSTEP-1/3, DS-TYPO-3/4 | Ekran używa istniejących tokenów pierwszego startu, kropek, Instrument Sans, przycisku u dołu, okładek 16 dp i odstępów 12 dp. Liczniki mają tnum i polski format. | Odbierz wygląd i zwykłe okładki; pełne tokeny motywów są zakresem C1. |
| DS-DOSTEP-2–4, DS-JEZYK-1–6 | Test ekranu przy 200% potwierdza dostępność nazwy, menu, cofnięcia i przycisku ≥48 dp. Zaznaczanie ma semantykę Checkbox, menu nazwę albumu, błędy liveRegion. Wszystkie stałe napisy pochodzą ze strings.xml. Zrzuty testowe zawierają wyłącznie demonstracyjne nazwy. | Sprawdź czytnikiem nazwę, stan zaznaczenia, licznik i menu. Nazwy/ścieżki mogą kończyć się wielokropkiem; licznik pozostaje widoczny. |

## Zasady danych

- Schemat 2 dodaje wyłącznie ownerPackageName do media_items. Migracja zachowuje własne metadane i generacje zmienia na -1 dla jednorazowego uzupełnienia nowego pola. Nie ma migracji destrukcyjnej; od B6 test waliduje 1→2→3, odrzuca nieobsługiwaną wersję 4 i zachowuje dane. Przeliczenie dat w schemacie 3 opisuje TESTY-DAT.md.
- SYSTEM i APP ze znanej ścieżki mają pierwszeństwo przed znacznikiem. W pozostałych folderach OWN jest jawnym wyborem i nie znika po zmianie autorstwa plików; cofnięcie ponownie uruchamia klasyfikację.
- Reguły dozwolonych operacji D-032 są w FolderPolicy.operations i mają test wszystkich czterech wierszy tabeli. Interfejsy operacji E/F będą z nich korzystały; B5 nie implementuje usuwania ani nie omija DeleteCoordinator.
- Albumy z ukryciem, brakujące oraz elementy Prywatnych i Kosza nie dostarczają okładek. Lista wyboru wymaga bieżących elementów; pustymi albumami zajmie się ekran Albumów w C/E. Wybrana okładka jest używana, jeśli nadal jest widoczna, w przeciwnym razie najnowszy element.
- Okładka używa loadThumbnail(256×256) poza UI i reaguje na anulowanie. Test na rzeczywistym URI filmu demonstracyjnego potwierdza dekodowanie. Niedostępna okładka ma ikonę Lucide; ThumbHash i pełny pipeline należą do B6/C3.
- Bez dostępu do wszystkich plików sam pusty wynik MediaStore nie rozpoczyna retencji. To jawne ostrożne odstępstwo D-212: ustawienia mogą pozostać dłużej, dopóki nie da się potwierdzić nieobecności. Potwierdzony brak jest liczony od pierwszej udanej obserwacji, bez okresowego timera. Przy pierwszym uzgodnieniu po 90 dniach ustawienia wygasają, lecz minimalna tożsamość pozostaje dla relacji. Po odłączeniu wolumenu album jest brakujący.
- Od Androida 14 zapytanie o właścicieli jest osobne od głównego odczytu mediów, żeby widoczność pakietów nie ograniczyła liczby indeksowanych elementów. Referencja Android 13 sprawdza rzeczywisty odczyt; dodatkowy odbiór na Androidzie 14+ pozostaje wspólnym zadaniem z B3.

## Weryfikacja

Testy modułu: z android/ `./gradlew -q --console=plain :core:model:test :app:assembleDebug :app:assembleDebugAndroidTest`. Telefon: `tools/test-android-device.ps1`, z instalacją --no-streaming i istniejącym obejściem startActivitySync MIUI. Pełna regresja obejmuje buildy Androida debug/release/obu benchmarków, testy JVM, lint i granice modułów oraz testy Rust, release Ciemni, fmt, repo-guard i obie kontrole generatorów. Wyniki końcowe i sprzątanie zapisuje STATUS.md.

## Lista odbioru B5

- [ ] Wybór folderów pokazuje albumy założone wcześniej w Galerii MIUI; Camera/Screenshots i rozpoznane foldery aplikacji nie są proponowane.
- [ ] Zaznaczenie kilku folderów, Anuluj i Pomiń niczego przypadkowo nie oznaczają; zatwierdzenie daje Własny, także po ponownym otwarciu aplikacji.
- [ ] Ustawienia → Widoczność → Które foldery są twoje? pozwalają wrócić do wyboru i cofnąć oznaczenie w menu albumu.
- [ ] Nazwy, okładki, liczniki, tekst 200% i czytnik są wygodne na POCO. Nie przesyłaj zrzutów zawierających prywatne zdjęcia do repozytorium.

Wynik (2026-10-16): 47 testów telefonu, w tym 14 nowych; po końcowej poprawce odróżniającej błąd od pustej listy ponownie przeszło 9 testów ekranów. 16 testów JVM, 374 testy Rust, debug/release/oba benchmark, lint, granice modułów, release Ciemni, fmt, guard i generatory przeszły. Dwa testy repo-guard wymagały przeniesienia katalogu tymczasowego poza nadrzędne repozytorium Git/Cargo; cały moduł przeszedł tam bez zmiany kodu. Obejrzano podglądy demonstracyjne 100/200%, potem je usunięto. Posprzątano 99578 KiB syntetycznych plików debug, wpisy MediaStore, puste foldery oraz oba katalogi tymczasowe testów Rust; target 4370319268 B, poniżej 5 GB. Nie mierzono wydajności Compose na debug.
