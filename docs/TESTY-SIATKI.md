# Testy siatki i miniatur

Etap C3 · części 1/3 i 2/3. Dane testowe pochodzą wyłącznie z `tools/demo-media` i `SyntheticMediaSource`; testowe URI MediaStore są usuwane po sprawdzeniu. Nie oceniamy płynności buildu debug. Wersja pozostaje 0.4.0 do zamknięcia kategorii C.

## Wynik 2026-10-17 · część 1/3

Przeszły wszystkie 58 testów JVM i 114 telefonu, w tym 3 nowe JVM oraz 15 nowych telefonu. Buildy debug/release/benchmarkRelease/nonMinifiedRelease, lint, granice modułów i repo-guard są poprawne. Rzeczywiste obrazy i klatki filmów w obu motywach przy tekście 200% obejrzano; podpisany APK 2 746 937 B ma profil startowy i nie zawiera zasobów syntetycznych, jest zainstalowany na referencji. Testy nie stanowią pomiaru płynności; ten należy do C7.

Usunięto 99 578 KiB prywatnych plików syntetycznych debug, 328 KiB cache, 11 podglądów telefonu, puste katalogi, dwa lokalne PNG i własny katalog tymczasowy Rust. Testowe wpisy MediaStore: 0. Target 4 605 671 380 B, poniżej 5 GB. Małe raporty i logi są wyłącznie w ignorowanym `local/c3-grid/`. Nadmiarową regresję Ciemni i korektę przyszłego zakresu zapisano w D-229.

## Wynik 2026-10-17 · część 2/3

Buildy debug/release/benchmarkRelease/nonMinifiedRelease, lint, granice modułów i repo-guard są poprawne.

Przeszły wszystkie 61 testów JVM i 124 telefonu, w tym 3 nowe JVM i 10 nowych telefonu. Gęstości 4/8/12 współdzielą trwałe ustawienie; szczypanie zachowuje punkt zaczepienia, animuje przejście i rozdziela gest od przewijania oraz pagera. Testy obejmują błąd zapisu i ponowienie, odtworzenie stanu, granice listy oraz wyłączone animacje. Sześć podglądów rzeczywistych miniatur (trzy gęstości × dwa motywy) przy tekście 200% obejrzano. D-230/D-231 opisują kompromis pierwszego wiersza i animację na istniejących bitmapach; pomiar płynności należy do C7.

Podpisany APK release 2 763 713 B zawiera profil startowy, nie zawiera zestawu syntetycznego i został zainstalowany oraz uruchomiony na referencji. Usunięto 99 578 KiB syntetycznych mediów debug, 2 000 KiB pamięci miniatur, 17 podglądów telefonu, siedem lokalnych PNG i puste katalogi testowe. MediaStore nie zawiera wpisów aplikacji testowej. Target 4 605 671 380 B, poniżej 5 GB. Pod `local/c3-density/` pozostają wyłącznie małe logi i raport JSON.

## Pokrycie

| Wymaganie | Automatyczny dowód / dalszy zakres |
|---|---|
| KL-SIATKA-1, D-037 | `GridZoomTest`: progi 0,8/1,25, sąsiedni poziom i granice, kolumna/offset dla wszystkich gęstości i zaokrąglenia pikseli. `GridPinchTest`: prawdziwe dwa palce, wszystkie cztery przejścia z tym samym ID i wysokością pod palcami, mały/anulowany gest, jeden przeskok na gest, granice listy, nieaktywna siatka i zachowanie po Ustawieniach/Albumach. Pozioma tolerancja obejmuje wyłącznie odstęp 2 dp między kafelkami. |
| KL-USTAWIENIA-1, D-037 | `SettingsScreenTest`: wszystkie trzy wybory przy tekście 200%, cele ≥48 dp i zapis przez ViewModel/DataStore. `OnboardingStateTest`: nowy ViewModel odczytuje tę samą gęstość, inne preferencje pozostają, błąd zapisu nie zmienia układu/ustawienia i można ponowić. `SettingsRepositoryTest`: zamknięcie/ponowne otwarcie rzeczywistego pliku DataStore i zapis 4/8/12. |
| DS-RUCH-1–3, DESIGN 9 | `GridPinchTest`: zatrzymany zegar pokazuje warstwę przejścia, po ukończeniu znika, punkt zaczepienia pozostaje i przewijanie znów działa; pozostałe gesty pracują przy wyłączonych animacjach. Sprężyny i haptyka korzystają ze wspólnych komponentów C1. Odbiór dotykowy i wizualny poniżej. |
| KL-SIATKA-1–2 (4 kolumny) | `MediaGridTest`: rzeczywiste położenia czterech kwadratów w wierszu i odstępy 2 dp, stałe klucze po usunięciu elementu, zachowanie miejsca po Ustawieniach i Albumach. |
| KL-SIATKA-2, D-033 | `ThumbnailTest`: 270/135/90 px, odrębne klucze dla gęstości. `ThumbnailLoaderTest`: rzeczywiste obrazy i filmy przez prywatny plik oraz MediaStore, kwadrat i sprzętowy format dla każdej gęstości. |
| KL-SIATKA-1–2 (4/8/12) | `MediaGridTest`: zmiana liczby kolumn i rozmiaru żądania razem, kwadraty i odstępy przy każdej gęstości; prawdziwe miniatury 4/8/12 w jasnym/ciemnym motywie przy tekście 200%, sześć podglądów syntetycznych. |
| KL-SIATKA-4, D-033 | `ThumbnailLoaderTest`: RAM → dysk → źródło, zmieniona generacja, restart, LRU według dostępu i twardy limit, uszkodzony cache, niedostępny dysk, anulowanie blokującego dostawcy, brak publikacji po anulowaniu, najwyżej 4 odczyty, ponowienie błędu i bitmapa nadal używana po wyrzuceniu z RAM. `ThumbnailTest`: budżet RAM i wszystkie pola wersji. |
| KL-SIATKA-4 (pozostała część) | ThumbHash, wstępne ładowanie i zmierzony próg szybkiego przewijania należą do części 3/3. |
| D-033 (indeks i widoczność) | `PhotosIndexTest`: zapisany indeks bez synchronizacji, deterministyczna kolejność i Bez daty, wykluczenia ukrytych/Prywatnych/Kosza/brakujących/odłączonych, reaktywne zmiany dat i obecności w ViewModelu. `MediaGridTest`: anulowanie po scrollu i zmianie zakładki, brak odczytu kafelków samego prefetch Compose. |
| DS-KIERUNEK-1–5, DS-KOLOR-1, DS-TYPO-1–4, DS-KSZTALT-1, DS-ODSTEP-1–3, DS-IKONY-1–3, DS-RUCH-1–3, DS-JEZYK-1–6, DS-DOSTEP-1–4 | Wspólne tokeny i komponenty C1/C2; opis każdego kafelka, neutralny zastępnik, kwadratowe rogi i odstęp 2 dp. Poniższy odbiór obejmuje oba motywy i tekst 200%; znaczki/zaznaczanie dochodzą w C5. |

## Odbiór właściciela po części 1/3

- [ ] Zdjęcia pokazują siatkę czterech kolumn, zdjęcia i klatki filmów są przycięte do środka, z wąskimi odstępami.
- [ ] Po otwarciu Ustawień i powrocie siatka zachowuje miejsce. Przewijanie chowa i odsłania pasek; przejście do Albumów i powrót zachowuje miejsce.
- [ ] Jasny i ciemny motyw oraz tekst 200% zachowują czytelne etykiety paska; kafelki mają opisy dla czytnika.
- [ ] Po zamknięciu i ponownym otwarciu Kliszy miniatury pojawiają się także z zapisanej pamięci; brakujący plik nie zamyka ekranu.
- [ ] Przy odbiorze B6 obejrzyj kolejność po ukończeniu wzbogacania oraz po przerwie MIUI lub zmianie zasilania; szczegóły w `TESTY-WZBOGACANIA.md`.

## Granice

Podgląd po dotknięciu kafelka powstaje w D1, nagłówki i szybkie przewijanie w C4, a znaczki i zaznaczanie w C5. Do części 3/3 oczekiwanie na miniaturę pokazuje neutralną powierzchnię z własnej palety; nie ma wskaźników animowanych dla każdego kafelka. Schemat Room i protokół pozostają bez zmian. Cache prywatnych i Kosza nie jest używany przez siatkę Zdjęć; przyszłe ekrany tych zbiorów dodadzą własne reguły dostępu.

## Odbiór właściciela po części 2/3

- [ ] Zbliż palce: 4→8→12; rozsuń: 12→8→4. Jeden gest daje jeden przeskok, krótkie drgnięcie nie zmienia układu.
- [ ] W środku galerii ten sam kafelek zostaje pod środkiem palców, z animacją skali/przenikania i pojedynczą haptyką. Przy skrajach listy zdjęcia pozostają dostępne; po szczypaniu pierwszy wiersz może być niepełny (D-230).
- [ ] Jednym palcem nadal przewijasz, a poziomym ruchem przechodzisz do Albumów. Szczypanie nie zmienia zakładki. Powrót z Ustawień i Albumów zachowuje miejsce.
- [ ] Ustawienia → Wygląd → Gęstość siatki pokazują wybór z gestu. Po zamknięciu procesu i otwarciu Kliszy pozostaje 4/8/12 według ostatniego wyboru.
- [ ] Przy wyłączonych animacjach zmiana jest natychmiastowa. W obu motywach i przy tekście 200% wybór w Ustawieniach jest czytelny; czytnik ma dostęp do trzech opcji i aktualnego opisu gęstości siatki.

W części 2/3 wspólny komponent obsługuje jedyną gotową siatkę elementów (Zdjęcia). Siatki albumów, kolekcji, Kosza i Prywatnych dołączą w swoich etapach do tego samego ustawienia; okładki albumów mają osobną liczbę kolumn z KL-USTAWIENIA-1. D-230/D-231 opisują geometrię i animację bez dodatkowego I/O.
