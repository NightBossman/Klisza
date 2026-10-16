# Testy nawigacji C2

Nawigacja używa jednego ViewModel/StateFlow i SavedStateHandle, bez dodatkowej biblioteki. D-225 opisuje granice gotowych ekranów, a D-226 układ dostępnego paska. Wersja pozostaje 0.4.0 do zamknięcia kategorii C.

## Pokrycie wymagań

| Wymaganie | Dowód |
|---|---|
| KL-NAWIGACJA-1: zakładki i przełączanie | NavigationScreenTest sprawdza domyślne Zdjęcia, oba dotknięcia i oba kierunki przesunięcia pagera, zgodność wybranej zakładki oraz powrót z Ustawień i Ciemni. |
| KL-NAWIGACJA-1: ukrywanie paska | Test na prawdziwej przewijanej liście mierzy wysokość paska 64 dp, jej zejście do 0 i odsłonięcie ruchem w drugą stronę. Lista istnieje wyłącznie w teście; produkcyjna siatka dołączy w C3. |
| KL-NAWIGACJA-1: menu | Działające Ustawienia są za menu Lucide. Test sprawdza otwarcie, wejście do Ustawień i zamknięcie menu przez wstecz przed powrotem zakładki. Sprzątacz i Statystyki dołączą w H2/G1 według nadrzędnej reguły planu o gotowych akcjach (D-225). |
| KL-NAWIGACJA-2 | NavigationStateTest sprawdza zaznaczenie → album → Albumy → Zdjęcia → oddanie wstecz systemowi. NavigationScreenTest sprawdza Albumy → Zdjęcia i brak przechwycenia wstecz w Zdjęciach. Wejścia interfejsu zaznaczania i albumu podłączą C5/E1. |
| DS-EKRANY-1 | Test wysokości 64 dp i celów 48 dp; cztery obejrzane podglądy telefonu: oba motywy, tekst 100% i 200%. Podpisy pozostają pełne, segmenty mają 40 dp przy zwykłym tekście, tło surface i primaryContainer. |
| DS-KSZTALT-1, DS-RUCH-1–3 | Podświetlenie ma sprężyny MaterialTheme.motionScheme i morfowanie przy nacisku; test przełączania bez animacji. Pasek jest sterowany przewinięciem, bez animacji czasowej. Odbiór ruchu poniżej. |
| DS-IKONY-1–3, DS-DOSTEP-2–4 | Wyłącznie wygenerowane Lucide i znak Ciemni; testy sprawdzają cele dotyku i opisy „Menu” / „Ciemnia: niesparowana”, semantykę wybranej zakładki i tekst 200%. Odbiór czytnika poniżej. |
| KL-PLATFORMA-3/4/6/7 | Jedna aktywność, niezmienny stan StateFlow i zdarzenia, teksty w strings.xml, polskie formatowanie; bez nowych API powyżej 33. Istniejący PlatformSmokeTest sprawdza edge-to-edge i żądanie 120 Hz. |

## Sprawdzenie

- Zmiana stanu: 4 testy NavigationStateTest na telefonie, w tym odtworzenie wszystkich pól z SavedStateHandle oraz blokada zmiany zakładki poza głównym widokiem.
- Interfejs: 6 testów NavigationScreenTest na POCO X3 Pro / Androidzie 13; oba motywy, tekst 200%, wyłączone animacje, gesty, menu, wstecz, niesparowana Ciemnia i przewijanie.
- KliszaApp zachowuje strony przez SaveableStateHolder, a istniejący test pełnego pierwszego uruchomienia przechodzi przez nowe menu do Ustawień i wyboru folderów.
- Podglądy są tworzone z samych zasobów i syntetycznego licznika 12 345. Nie zawierają zdjęć właściciela i po obejrzeniu są usuwane z telefonu oraz local/.
- Pełna regresja 2026-10-16: 55 testów JVM, 99 telefonu (10 nowych), 374 Rust; buildy debug/release i obu wariantów benchmark, lint, granice modułów, release Ciemni, fmt/clippy, repo-guard i oba generatory przeszły. APK ma poprawny podpis v2, osadzony profil i brak syntetycznych zasobów; kontrole PE/67 ramek ikon oraz 22 kontrole wydań także przeszły.
- Release 0.4.0 zainstalowano i uruchomiono na referencji. APK: 2 730 241 B, EXE: 2 805 760 B. Usunięto 99 578 KiB prywatnych mediów debug, dziewięć podglądów telefonu, cztery puste foldery i cztery lokalne PNG; MediaStore nie ma wpisów testowych. Własny Temp Rust został usunięty. Target 6 368 348 050 B wyczyszczono, po końcowym strażniku miał 25 886 787 B. Pod local/c2-navigation/ zostały wyłącznie małe logi i JSON.

Polecenia: z android/ `./gradlew -q --console=plain :app:assembleDebug :app:assembleDebugAndroidTest`, następnie `tools/test-android-device.ps1 -TestClass pl.nightbosman.klisza.NavigationScreenTest` w PowerShell 7. Pełny zestaw telefonu uruchamia to samo narzędzie bez filtra; pozostałe polecenia są w AGENTS.md.

## Odbiór właściciela

- [ ] Przełącz Zdjęcia i Albumy dotknięciem oraz przesunięciem w obie strony. Wstecz w Albumach wraca do Zdjęć, a kolejne zamyka Kliszę.
- [ ] W Albumach otwórz menu → Ustawienia, a potem wróć; nadal wybrane są Albumy. Otwarte menu zamknij przez wstecz; zakładka się nie zmienia.
- [ ] Dotknij wskaźnika Ciemni. Widać informację o niesparowanym telefonie; wstecz wraca do poprzedniej zakładki. Parowanie dołączy w kategorii T.
- [ ] Obejrzyj oba motywy, tekst 200%, nacisk segmentów i zachowanie przy wyłączonych animacjach. Czytnik odczytuje obie zakładki, ich wybranie, menu i niesparowaną Ciemnię.
- [ ] Przy odbiorze C3/E1 sprawdź chowanie i odsłanianie paska na prawdziwej siatce; po wejściu w Ustawienia i powrocie zostaje miejsce przewinięcia. Pełne wejścia do albumu i zaznaczenia odbierz w E1/C5.

Debug służy tu sprawdzeniu funkcji i wyglądu. Wydajność siatki jest mierzona wyłącznie na release w C7, zgodnie z D-034.
