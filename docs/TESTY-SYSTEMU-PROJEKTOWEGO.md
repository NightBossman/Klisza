# System projektowy — testy C1

Wspólna wersja pozostaje 0.4.0. C1 ustanawia tokeny i komponenty dla następnych ekranów kategorii C–T; nie zamyka kategorii C. Decyzje: D-223 i D-224.

## Mapa wymagań

| Wymaganie | Sprawdzenie |
|---|---|
| DS-MOTYW-1, D-108 | SettingsScreenTest: Jasny jako domyślny, wybór Ciemnego bez restartu, powrót do Jasnego, Systemowy reagujący na zmianę konfiguracji; OnboardingStateTest i dotychczasowy SettingsRepositoryTest: trwały zapis i zachowanie innych preferencji, błąd zapisu i ponowienie. |
| DS-MOTYW-2 | Niezmienne tokeny czarnego tła i białej treści przeglądarki w KliszaSpecialColors, kontrast w KliszaColorsTest. Użycie przez przeglądarkę i jej paski systemowe zostaje sprawdzone w D1. |
| DS-MOTYW-3 | KliszaColorsTest porównuje wszystkie role przed i po podstawieniu obcej palety; zmieniają się wyłącznie rodziny akcentów. SettingsScreenTest sprawdza rzeczywiste kolory systemowe i ukrycie niedostępnej opcji. |
| DS-MOTYW-4 | SettingsScreenTest odczytuje rzeczywisty kontroler pasków okna po zmianach motywu. Tokeny przeglądarki i pomocnik pasków są przygotowane dla D1. |
| DS-KOLOR-1, DESIGN 3.1–3.3 | KliszaColorsTest porównuje wszystkie 32 role z tabelą DESIGN, bada kontrast tekstu na powierzchniach i kontenerach oraz odróżnienie Lampy od error. Marka i tokeny specjalne pozostają własne także po wyborze tapety. |
| DS-TYPO-1–3, D-109 | KliszaDesignTest sprawdza skalę, wagi i tnum, także 15 ról emphasized. Font każdej roli ma przypięte osie wdth/wght. SettingsScreenTest mierzy równe szerokości dziesięciu cyfr na telefonie i renderowanie polskich znaków. Font i licencja pozostają w APK. |
| DS-TYPO-4, KL-PLATFORMA-4 | PolishTypographyTest i PolishFormatsTest: sieroty, polskie cudzysłowy, pojedynczy wielokropek, niełamliwe tysiące i jednostki, przecinek dziesiętny, niezależność od języka systemu i idempotencja. polishStringResource stosuje pomocnik do tekstów bieżących ekranów. |
| DS-KSZTALT-1, DESIGN 5 | KliszaShapes definiuje kształty komponentów, a KliszaButton i KliszaTextButton używają publicznego ButtonShapes: pełne zaokrąglenie → 12 dp. Odbiór nacisku poniżej; segmenty zakładek użyją tych samych tokenów w C2. |
| DS-ODSTEP-1–3 | Wspólne tokeny KliszaSpacing; Ustawienia stosują margines 16 dp i sekcje 24 dp. Bieżące ekrany mają testy dużego tekstu i podglądy do kontroli. Nagłówki dni/miesięcy i właściwe siatki zostają sprawdzone w C3/C4/E1. |
| DS-IKONY-1–3 | Dotychczasowy GeneratedIconsTest i lucide-gen --check sprawdzają ikony, buforowanie, grubości i wypełnienia. Nowe przyciski C1 używają tekstu. Nie dodano ikon Material ani ręcznych zmian generatora. |
| DS-RUCH-1–3 | KliszaTheme jawnie wybiera MotionScheme.expressive. Domyślna skala Compose steruje sprężynami, a obserwator systemowej skali animacji przełącza ładowanie na statyczny pasek z semantyką nieznanego postępu. SettingsScreenTest sprawdza tę gałąź. Przejścia zdjęć i wysyłki powstają wraz z ich ekranami C3–D2/T4. |
| DESIGN 9 | KliszaDesignTest rejestruje wszystkie zdarzenia pomocnika haptyki i osobno zastępniki Androida 13. Rzeczywista haptyka potwierdzenia jest podłączona do udanego oznaczenia folderów; zaznaczanie, gęstość, ulubione i pasek klatek podłączają C3/C5/D1/D2. |
| DS-DOSTEP-1 | KliszaColorsTest: tekst ≥4,5:1, ikony/kropka stanu ≥3:1, oba motywy; dodatkowo tekst przeglądarki i okna ciemni. outlineVariant jest linią dekoracyjną, a nie kolorem tekstu/ikony. |
| DS-DOSTEP-2–4 | SettingsScreenTest i OnboardingScreenTest: cele ≥48 dp, tekst 200%, osiągalne wybory i akcje. Ustawienia mają semantykę RadioButton/Switch oraz komunikat błędu live region; dekoracyjne elementy nie powielają opisów. Odbiór czytnikiem poniżej. |
| DS-KIERUNEK-1–5, DS-JEZYK-1–6 | Wspólne neutralne powierzchnie i proste teksty z strings.xml, bez dodatkowych animacji w spoczynku. Bieżący ekran nie przedstawia fikcyjnych akcji przyszłych etapów. Kontrola wyglądu i języka w odbiorze poniżej. |
| KL-USTAWIENIA-1, KL-PLATFORMA-2–3/6–7 | Ustawienia → Wygląd zawierają Motyw i Kolory z tapety; Widoczność i System zachowują istniejące przepływy. Jedna aktywność, stan ViewModel/StateFlow i istniejący DataStore; edge-to-edge oraz prośba o 120 Hz zachowane. Pozostałe pozycje pojawią się w etapach implementujących ich funkcje. |

Kontrast tokenów nie zastępuje kontroli znaczków na zdjęciach ani treści na poświacie. Te miejsca mają osobne wymagania i etapy C5/T4. C1 nie stanowi pomiaru płynności; obowiązuje release i urządzenie referencyjne w C7.

## Polecenia i odbiór właściciela

Testy modułów: `./gradlew -q --console=plain :core:model:test :core:designsystem:testDebugUnitTest` z android/. Telefon: `./tools/test-android-device.ps1 -TestClass 'pl.nightbosman.klisza.SettingsScreenTest,pl.nightbosman.klisza.OnboardingStateTest'`. Pełne kontrole i wynik końcowy są poniżej; małe logi i summary.json pozostają w ignorowanym local/c1-design/.

- [ ] Ustawienia → Wygląd → Motyw zmienia od razu Jasny/Ciemny/Systemowy; po zamknięciu aplikacji pozostaje wybrany wariant.
- [ ] Kolory z tapety zmieniają akcenty, a neutralne tła, Lampa i kolor błędu zachowują swoje znaczenie.
- [ ] Przytrzymaj przycisk: pełne zaokrąglenie zmienia się w 12 dp i wraca sprężyną. Przy wyłączonych animacjach ładowanie ma postać nieruchomego paska.
- [ ] Tekst 200% i czytnik ekranu: wybory motywu, przełącznik tapety, powrót i obie istniejące grupy ustawień są czytelne i osiągalne.
- [ ] Pierwsze uruchomienie i wybór folderów wyglądają poprawnie w obu motywach. Udane oznaczenie folderów daje potwierdzenie haptyczne zgodnie z ustawieniami systemu.

## Wynik końcowy

Wynik (2026-10-16): 55 testów JVM (11 nowych), 89 testów telefonu (9 nowych) i 374 testy Rust przeszły bez błędów i pominięć. Android debug/release/benchmarkRelease/nonMinifiedRelease, lintDebug, granice modułów, release Ciemni, fmt/clippy, repo-guard, oba generatory, 9 kontroli PE, 67 klatek ikon i 22 kontrole wydań są poprawne. Podpisany APK ma 2 664 213 B, zawiera font, licencje i profil startowy, bez syntetycznych mediów; EXE ma 2 805 760 B. Release został zaktualizowany na telefonie.

Podglądy jasnego/ciemnego motywu i tekstu 200% obejrzano; nie znaleziono ucięć ani nakładania tekstu. Po pierwszym udanym przebiegu 12 testów MIUI dwukrotnie odrzuciło następną instalację. Po potwierdzeniu gotowości telefonu przez właściciela pełny przebieg 89 testów i instalacja release przeszły; nie ma nierozwiązanej blokady USB.

Usunięto 99 578 KiB syntetycznych plików debug, pięć podglądów telefonu, trzy puste foldery demonstracyjne, trzy lokalne podglądy, pomocniczy JAR i własny katalog tymczasowy Rust. MediaStore ma zero wpisów testów. Target ma 2 341 221 884 B, poniżej 5 GB; lokalnie pozostały małe logi i JSON, bez mediów, kopii EXE ani worktree.
