# Pętla 2

Druga pętla Kliszy i Ciemni, od wydania 1.0.11. Plan powstaje przyrostowo: właściciel dopisuje kolejne kategorie i etapy, gdy je ustali, zamiast planować całą pętlę z góry (D-408).
Pojęcia według `docs/SLOWNIK.md`, decyzje według `docs/DECISIONS.md`, wymagania według identyfikatorów w specyfikacjach.

## Zasady wykonywania planu

- **Kolejność:**
  - Kategorie realizuje się w kolejności z tabeli poniżej.
  - Etapy w kategorii realizuje się po kolei, chyba że opis etapu mówi inaczej.
  - Następny etap to pierwszy nieukończony według `STATUS.md`.
  - Gdy wszystkie kategorie z tabeli są ukończone, a właściciel nie dopisał następnej, agent nie wymyśla dalszej pracy i nie zamyka pętli. Pisze właścicielowi, że plan się skończył.
- **Sesje:** jak w pętli 1. Jedna sesja agenta obejmuje domyślnie jeden etap, a przy etapie z wypisanymi „Częściami” jedną część. Praca idzie małymi krokami, z commitem i aktualnym „Przekazaniem” w `STATUS.md` po każdym kroku (AGENTS.md, „Sesja pracy”).
- **Etap ukończony** według D-005:
  - build tego, czego etap dotyczy;
  - testy;
  - strażnik repozytorium bez naruszeń;
  - commit z identyfikatorem etapu;
  - aktualizacja `STATUS.md`;
  - `git push`.

  Pole „Gotowe, gdy” w etapie dodaje warunki szczególne.
- **Wynik etapu:** po ukończeniu etapu agent dopisuje pod jego opisem linię `Wynik (RRRR-MM-DD): …`, w 1–3 zdaniach, jak w pętli 1.
- **Ukończenie kategorii:**
  1. wpis w `CHANGELOG.md`;
  2. podniesienie wersji według tabeli;
  3. tag `vX.Y.Z`, który przez `release.yml` tworzy stabilne wydanie;
  4. pobranie opublikowanego `klisza.apk`, sprawdzenie sumy SHA-256, certyfikatu podpisu i `versionCode` oraz instalacja dokładnie tego pliku na POCO, jak przy wydaniach 1.0.x;
  5. lista kontrolna właściciela przepisana do sekcji „Zadania właściciela” w `STATUS.md`.
- **Poprawki poza planem (U · Uwagi).** Poprawki zlecone przez właściciela poza etapami należą do pętli 2, a nie do W3, jak było przy 1.0.1–1.0.11 (D-408).
  - Commity mają zakres `U`, np. `fix(U): keep album order after rename`. Decyzje trafiają do dziennika pętli 2 z dopiskiem „(poprawka U)”.
  - U to stała kategoria bez etapów i bez własnej wersji. Nie stoi w tabeli i nigdy się nie kończy.
  - Wydania poprawek to kolejne patche bieżącej wersji: 1.0.12, 1.0.13 i dalej, a po kategorii O 1.1.1 i dalej. Nie zmieniają numerów z tabeli.
  - Poprawka zrobiona między częściami etapu nie zmienia „Bieżącego etapu” w `STATUS.md`. Trafia do „Ostatnich etapów”.
- **Lista kontrolna właściciela** to ręczny odbiór na telefonie lub komputerze. Agent nie czeka na jej wykonanie, tylko idzie dalej.
- **Punkty zatrzymania.** Wyjątkowo, wbrew D-006, agent czeka na właściciela w dwóch miejscach tej kategorii:
  - zmiana widoczności repozytorium w O2 tylko po wyraźnym „tak” właściciela w rozmowie albo wykonana przez niego samego;
  - wybór wariantu ikon po O3 · części 1/2.

  Do czasu odpowiedzi agent robi pracę, która od niej nie zależy, a brak odpowiedzi wpisuje do „Zadań właściciela”.
- **Odstępstwa:** każdy etap może wymagać decyzji, których plan nie przewidział. Agent podejmuje je sam (D-006), zapisuje w dzienniku decyzji i wpisuje odstępstwo do `STATUS.md`.
- **Dziennik decyzji:** decyzje pętli 2 trafiają do sekcji „Dziennik decyzji pętli 2” na końcu `docs/DECISIONS.md`, z numeracją od D-408. Dziennik pętli 1 czyta się tylko według wskazanych numerów.

## Kategorie

| Kolejność | Kategoria | Wersja po ukończeniu | Zależy od |
|---|---|---|---|
| 1 | O · Otwarcie | 1.1.0 | pętla 1 |

Kolejne kategorie dopisuje właściciel. Litery z pętli 1 (A, P, R, B, C, D, E, F, G, H, T, W) są zajęte, U oznacza poprawki poza planem, a „O-1” do „O-4” w sekcji 14 `docs/DECISIONS.md` to dawne kwestie otwarte, nie etapy tej pętli.

## Wymagania przekrojowe

Wymagania przekrojowe pętli 1 (tabela w `docs/plans/LOOP-1.md`) obowiązują dalej. Nowe wymagania tej pętli:

| Wymagania | Ustanawia | Uwagi |
|---|---|---|
| Repozytorium publiczne: reguła 10 AGENTS.md i D-103 bez zmian, żadnych wyzwalaczy workflow z forków z dostępem do sekretów | O1 (przegląd), O2 (ustawienia) | Każdy kolejny commit powstaje z myślą o publicznym repozytorium |
| `SECURITY.md` aktualny | O1 | Zmiana certyfikatu podpisu, zakresu albo sposobu zgłaszania aktualizuje plik w tym samym commicie |
| Ikony aplikacji z głębią i płaskie wyjątki (nowy identyfikator w DESIGN 13) | O3 (Klisza), O4 (Ciemnia) | Warstwa monochromatyczna, ikona powiadomień, znak Ciemni w interfejsie i ikony zasobnika zostają płaskie |
| Zgodność ikon Androida w `res/` z `assets/icons/klisza/android/` | O3 | Kontrola w CI |
| Strona projektu (nowy identyfikator w DESIGN) | O6 | Bez przewijania w rozmiarach z O6, bez zewnętrznych zasobów i śledzenia |

---

## O · Otwarcie

Przygotowanie projektu do pracy w pętli 2: publiczne repozytorium z uporządkowanymi plikami i ustawieniami, ikony z głębią, aktualne README i strona projektu.
Kolejność: O1 i O2 idą przed ikonami, bo publiczne repozytorium ma minuty GitHub Actions bez limitu na standardowych runnerach. O5 i O6 idą po ikonach, bo pokazują nowe ikony.

- **O1 · Przegląd przed upublicznieniem** (repozytorium jest jeszcze prywatne).
  - Zawartość:
    - **Audyt historii i plików:** wszystkie gałęzie, tagi i bieżące pliki.
      - Szuka się sekretów, kluczy, tokenów i haseł, adresów IP i nazw sieci, ścieżek z dysku właściciela, adresów e-mail oraz zdjęć z telefonu właściciela, także w zrzutach i wynikach testów.
      - Narzędzia: wzorce `git log --all -G` jak w przeglądzie z 2026-12-13. Skaner sekretów (np. gitleaks) tylko w przypiętej wersji, pobrany za zgodą właściciela i zapisany w dzienniku (reguła 16).
      - Audyt obejmuje też to, co upublicznienie odsłoni na GitHubie: logi i artefakty Actions, opisy wydań, zdalne gałęzie i tagi, istniejące zgłoszenia.
      - Nazwa albumu, liczby z galerii i model telefonu w bieżących plikach zostają, a historii się nie przepisuje (D-409).
      - Wynik audytu trafia do dziennika decyzji bez cytowania znalezionych wartości.
    - **`LICENSE`:** pełny tekst GPL-3.0-or-later z linią praw autorskich NightBossman (D-409).
      - Najpierw sprawdzenie zgodności licencji wszystkich zależności z `THIRD_PARTY_NOTICES.md`. Jeśli któraś nie pozwala na GPL-3.0, agent zatrzymuje zmianę licencji i opisuje to właścicielowi.
      - Sprawdzenie, czy teksty aplikacji (np. „O programie Ciemnia”, ekran licencji Kliszy) nie mówią o zastrzeżonych prawach.
    - **`SECURITY.md`:** krótko, po polsku, z jednym zdaniem po angielsku na górze.
      - Zdanie właściciela: „Proszę nie zgłaszać luk w zabezpieczeniach za pośrednictwem publicznych zgłoszeń w serwisie GitHub.” oraz zgłaszanie prywatne przyciskiem „Report a vulnerability” w zakładce Security.
      - Wsparcie: tylko najnowsze wydanie.
      - Oczekiwania: projekt jednej osoby, odpowiedź zwykle w ciągu tygodnia, poprawka w kolejnym wydaniu, podziękowanie w `CHANGELOG.md`, jeśli zgłaszający chce.
      - Zakres: Klisza, Ciemnia i protokół (TLS, parowanie, tylko prywatne adresy w sieci lokalnej).
      - Poza zakresem: telefon z rootem, fizyczny dostęp do urządzenia, właściwości opisane w README (np. Prywatne bez szyfrowania) i błędy bibliotek zewnętrznych.
      - Weryfikacja pobranych plików: pobieranie tylko z Releases, pełny odcisk SHA-256 certyfikatu podpisu APK.
    - **Zgłoszenia:** `.github/ISSUE_TEMPLATE/` z polskimi formularzami „Błąd” i „Propozycja”, `config.yml` bez pustych zgłoszeń i z odnośnikiem do prywatnego zgłaszania luk.
      - Formularz błędu pyta o wersje Kliszy i Ciemni, telefon i Androida, kroki, wynik oczekiwany i faktyczny oraz fragment Dziennika zdarzeń z Centrum Ciemni.
      - Formularz ostrzega, żeby nie wklejać prywatnych danych (nazw plików, adresów, zdjęć).
    - **README** (tylko to, czego nie może być w publicznym repozytorium, a pełna przebudowa w O5):
      - usunięty krok z tokenem w instrukcji Obtainium i sekcja „Ustawienia GitHuba dla właściciela”;
      - nowe sekcje „Bezpieczeństwo” (odnośnik do `SECURITY.md`) i „Zgłoszenia”: błędy przez formularz, PR-y z zewnątrz nie są przyjmowane;
      - licencja według nowego `LICENSE`.
    - **Porządki w `STATUS.md`:** listy odbioru wersji 0.4.0–1.0.11 z „Zadań właściciela” przeniesione bez zmian do `docs/plans/LOOP-1-ODBIOR.md`. W `STATUS.md` zostaje odnośnik i bieżące zadania. Nieaktualne „Następne” przepisane.
    - **Filtr CI:** pliki, których build nie czyta (np. szablony zgłoszeń, `LICENSE`), dopisane do wyjątków `paths` w `ci.yml` po sprawdzeniu, że żaden krok ich nie używa (reguła 21).
  - Gotowe, gdy:
    - audyt nie ma otwartych pozycji: każde znalezisko jest usunięte z bieżących plików albo rozstrzygnięte w dzienniku;
    - `LICENSE`, `SECURITY.md` i szablony zgłoszeń są w repozytorium;
    - README nie zawiera instrukcji dla prywatnego repozytorium.

  Wynik (2026-12-14): Audyt historii, plików i GitHuba nie zostawił otwartych pozycji, a jedyne znalezisko, imię w przykładzie testu, zastąpiono fikcyjnym (D-413). Po sprawdzeniu zgodności wszystkich zależności `LICENSE` zawiera tekst GPL-3.0 z linią praw autorskich, a Cargo i wykaz licencji podają GPL-3.0-or-later (D-414). `SECURITY.md`, formularze „Błąd” i „Propozycja”, README bez instrukcji dla prywatnego repozytorium, `docs/plans/LOOP-1-ODBIOR.md` i filtr `paths` są w repozytorium (D-415).

- **O2 · Upublicznienie i ustawienia repozytorium.**
  - Zawartość:
    - **Widoczność:** zmiana na publiczną po wyraźnym „tak” właściciela w rozmowie (`gh repo edit --visibility public`) albo przez właściciela w ustawieniach. Upublicznienie odsłania całą historię, dotychczasowe wydania i logi Actions.
    - **Metadane:** opis repozytorium i tematy, np. `android`, `kotlin`, `jetpack-compose`, `material-design`, `photo-gallery`, `gallery-app`, `windows`, `rust`, `local-network`, `file-transfer`. Adres strony ustawia O6.
    - **Bezpieczeństwo:**
      - prywatne zgłaszanie luk;
      - skanowanie sekretów z blokadą wypychania;
      - wykres zależności i alerty Dependabota, bez automatycznych PR-ów, bo gałęzie Dependabota nie dostają sekretów podpisu i ich CI zawsze padałoby na podpisie. Sprawdzić, które zależności GitHub widzi (Cargo z `Cargo.lock`, Gradle). Bez akcji przesyłania zależności nie dodawać.
    - **Reguły (rulesets):**
      - `main`: zakaz wymuszonego wypychania i usuwania, bez wymogu PR-ów i statusów CI, bo agent wypycha bezpośrednio, a push samej dokumentacji nie uruchamia CI;
      - tagi `v*`: zakaz usuwania i przenoszenia. Nieudane wydanie naprawia się kolejnym numerem patch, a nie przeniesieniem tagu jak przy 1.0.4. Dopisek w `docs/PULAPKI.md`.
    - **Actions:**
      - domyślny token tylko do odczytu, bez tworzenia i zatwierdzania PR-ów przez Actions;
      - zatwierdzanie uruchomień workflow z forków dla wszystkich zewnętrznych współtwórców;
      - wymóg przypinania akcji do pełnego SHA, jeśli GitHub to oferuje;
      - nigdy `pull_request_target` ani wyzwalacz dający kodowi z forka dostęp do sekretów (dopisek do reguły 10 AGENTS.md).
    - **Atestacje buildów:** `release.yml` tworzy atestację pochodzenia dla `klisza.apk` i `ciemnia.exe` (`actions/attest-build-provenance` przypięte do SHA, reguła 16). README i `SECURITY.md` pokazują `gh attestation verify`. Sprawdzenie przy wydaniu 1.1.0.
    - **Wyłączone:** Projects (nieużywane). Wiki i Discussions zostają wyłączone, a Issues włączone.
    - **Bez zmian w tej kategorii:** niezmienne wydania i CodeQL. Właściciel może je zlecić później.
    - **Reguła 20 AGENTS.md i D-330:** nowe uzasadnienie, bo limit minut znika. CI skraca się nadal tylko na zlecenie właściciela. Ponowne uruchomienie zadania, które padło z przyczyny niezwiązanej ze zmianą (np. zajęty plik w teście instalacji), jest dozwolone.
  - Gotowe, gdy:
    - repozytorium jest publiczne, a `gh api` potwierdza ustawienia z listy;
    - `releases/latest/download/klisza.apk` i `ciemnia.exe` odpowiadają bez uwierzytelnienia (tylko nagłówki, bez pobierania pliku);
    - instrukcja Obtainium w README działa bez tokenu.

  Wynik (2026-12-14): Po zgodzie właściciela repozytorium jest publiczne, a `gh api` potwierdza opis, tematy, prywatne zgłaszanie luk, skanowanie sekretów z blokadą wypychania, alerty Dependabota bez PR-ów, reguły dla `main` i tagów `v*`, token tylko do odczytu, zatwierdzanie przebiegów z forków i wymóg przypinania akcji do SHA (D-417). `klisza.apk` i `ciemnia.exe` z `releases/latest` odpowiadają bez logowania, a anonimowe API wydań, z którego korzysta Obtainium, pokazuje 1.0.12 jako stabilne. `release.yml` tworzy atestacje pochodzenia przez `actions/attest`, sprawdzane przy 1.1.0 (D-416). Po zatwierdzeniu przez właściciela reguła 20 ma nowe uzasadnienie i pozwala ponownie uruchomić zadanie CI, które padło z przyczyny niezwiązanej ze zmianą (D-418).

- **O3 · Ikona Kliszy z głębią.**
  - **Część 1/2 · Warianty obu ikon.**
    - 2–3 warianty Kliszy i odpowiadające im warianty Ciemni, pokazane razem, bo spójność obu ikon jest celem.
    - Zostaje cały kształt i układ: kadr, wzgórze z krzywą S, słońce, proporcje i kolory bazowe. Zmienia się płaskość: gradienty, odblaski, półprzezroczyste kształty i dodatki.
    - Przykładowe dodatki:
      - Klisza: perforacja kliszy na krawędziach kadru, odblask górnej krawędzi, cień pod kadrem;
      - Ciemnia: czerwona poświata lampy ciemniowej wokół słońca, przyciemnione brzegi tła.
    - Technika: ikona Androida zostaje grafiką wektorową (VectorDrawable z gradientami liniowymi i radialnymi), bez rastrowych mipmap. VectorDrawable nie ma rozmyć ani filtrów cienia. Warstwy przednia i tylna ikony adaptacyjnej mogą dać dodatkową głębię przez paralaksę launchera.
    - Arkusz podglądu w `local/o3/`, poza repozytorium:
      - rozmiary launchera 48–192 px i maski: koło, squircle, zaokrąglony kwadrat;
      - jasna i ciemna tapeta oraz porównanie ze starą ikoną;
      - Ciemnia w rozmiarach 16, 24, 32, 48 i 256 px na jasnym i ciemnym pasku zadań.
    - Punkt zatrzymania: właściciel wybiera wariant. Wybór zastępuje zatwierdzenie z O-3 (D-007) i trafia do dziennika.
  - **Część 2/2 · Wdrożenie Kliszy.**
    - Źródła w `assets/icons/klisza/`: `klisza-icon.svg`, `adaptive-background.svg`, `adaptive-foreground.svg` oraz ich wersje XML w `assets/icons/klisza/android/`. Nowe SVG są bez osadzonych metadanych C2PA.
    - Warstwa monochromatyczna i ikona powiadomień zostają płaskie. Agent sprawdza tylko, czy ich sylwetka nadal pasuje.
    - Pliki `res/` ikon zgodne z `assets/icons/klisza/android/`, a kontrola tej zgodności (`icon-gen --check` albo test) działa w CI.
    - Wszystkie miejsca ze starą ikoną:
      - launcher (`mipmap-anydpi-v26`);
      - ekran powitania (`OnboardingScreen.kt` rysuje warstwy osobno);
      - systemowy ekran startowy Androida 12+;
      - `docs/img/klisza-icon.png` z `icon-gen`;
      - `assets/icons/podglad-ikon.png`;
      - tabela ikon w DESIGN 13.3–13.4 z nowym wymaganiem (głębia i płaskie wyjątki).

      Makieta `assets/design-makieta.png` zostaje jako historyczna.
    - Zrzuty ekranu z telefonu właściciela służą tylko do sprawdzenia i nie trafiają do repozytorium (reguła 10).
  - Gotowe, gdy:
    - wybrany wariant jest we wszystkich miejscach z listy;
    - kontrola zgodności `res/` z `assets/` przechodzi w CI i łapie ręczną zmianę;
    - build, testy (w tym `PlatformSmokeTest`) i `icon-gen --check` przechodzą.

  Wynik (2026-12-14): Część 1/2 ukończona: trzy warianty obu ikon, A · Odblask, B · Perforacja i C · Okno, zachowują kształt, układ i kolory bazowe, a głębię budują wyłącznie środkami VectorDrawable (D-420). Arkusze podglądu w `local/o3/` pokazują Kliszę w rozmiarach 48–192 px w trzech maskach na jasnej i ciemnej tapecie, warstwy adaptacyjne z paralaksą, porównanie z obecną ikoną oraz Ciemnię w rozmiarach 16–256 px na obu paskach zadań. Właściciel wybrał wariant C · Okno, który wdraża część 2/2 (D-421).

  Wynik (2026-12-14): Etap ukończony: wariant C · Okno (D-421) jest w źródłach SVG bez metadanych C2PA, w VectorDrawable launchera, na ekranie powitania, w `docs/img/klisza-icon.png`, w `assets/icons/podglad-ikon.png` i w DESIGN 13 z nowym DS-GRAFIKA-4. `icon-gen` generuje warstwy launchera z SVG i kopiuje pięć plików ikon do `res/`, a `--check` w CI łapie ręczną zmianę (D-422). Przeszły testy `icon-gen`, pełny build Androida z lintem, `PlatformSmokeTest` i `OnboardingScreenTest` na POCO (13/13), pełna regresja na POCO (296/296) i CI 7/7 na `e225d79`.

- **O4 · Ikona Ciemni według tego samego wzoru.**
  - Zawartość:
    - `ciemnia-icon.svg` w wariancie wybranym w O3, z głębią w klatkach 32–256 px.
    - Klatki 16, 20 i 24 px z uproszczonego źródła, bo gradienty i cienie zamieniają się tam w szum. `icon-gen` dostaje osobne źródło dla małych klatek, a DS-GRAFIKA-1 dopisek.
    - Ikony zasobnika (5 stanów × 2 motywy, DS-GRAFIKA-2) i znak Ciemni w interfejsie Kliszy zostają płaskie.
    - Wszystkie miejsca:
      - `ciemnia.ico` w EXE;
      - PNG w powiadomieniach Windows, wyciągany z zasobu EXE;
      - `docs/img/ciemnia-icon.png`;
      - `assets/icons/podglad-ikon.png`;
      - DESIGN 13.
  - Gotowe, gdy:
    - `icon-gen --check`, `tools/verify-icons.ps1`, build release `-p ciemnia`, limit rozmiaru i testy przechodzą;
    - klatki ICO odpowiadają źródłom.

  Wynik (2026-12-14): Etap ukończony: `ciemnia-icon.svg` ma głębię wariantu C (D-421), jest przycięty do kafla i nie ma metadanych C2PA, a klatki ICO 16, 20 i 24 px pochodzą z płaskiego `ciemnia-icon-small.svg` (D-423). Nowa ikona jest w `ciemnia.ico` w EXE, w PNG powiadomień z klatki 64 px, w `docs/img/ciemnia-icon.png`, w `assets/icons/podglad-ikon.png` z pasem klatek ICO na obu paskach zadań i w DESIGN 13. Przeszły testy `icon-gen` z porównaniem każdej klatki ICO ze źródłem, `icon-gen --check`, `verify-icons.ps1`, build release Ciemni w limicie rozmiaru, testy Ciemni i CI 7/7 na `2aff466`.

- **O5 · README i grafiki.**
  - Zawartość:
    - Nagłówek README jako baner generowany z SVG przez `icon-gen`, w wersji jasnej i ciemnej (`<picture>` z `prefers-color-scheme`), z obiema ikonami.
    - Nowe zrzuty Kliszy z emulatora Androida 13 na danych z `tools/demo-media`:
      - co najmniej Zdjęcia, Albumy, Przeglądarka, Sprzątacz i Centrum Ciemni;
      - w obu motywach, jeśli pomieści się to czytelnie;
      - zamiast zrzutów z 0.11.0.
    - Zrzuty Ciemni (menu zasobnika, okno parowania) bez ścieżek z dysku właściciela i adresów z jego sieci (reguła 10).
    - Pliki graficzne zoptymalizowane, a stare zrzuty usunięte.
    - Treść README aktualna na wersję 1.0.11 i dalej: funkcje dodane po 1.0.0, instalacja bez tokenu, odnośnik do strony z O6 i odznaka licencji.
    - Nowy obraz podglądu 1280 × 640 z nowymi ikonami (DS-GRAFIKA-3). Wgranie go w ustawieniach repozytorium to zadanie właściciela, bo GitHub nie ma do tego API.
  - Gotowe, gdy:
    - odnośniki lokalne działają, a `icon-gen --check` przechodzi;
    - grafiki zawierają wyłącznie dane demonstracyjne;
    - README wygląda poprawnie na GitHubie w obu motywach.

  Wynik (2026-12-14): Etap ukończony: `icon-gen` renderuje jasny i ciemny baner README oraz nowy obraz podglądu z ikonami z głębią i napisami fontem Instrument Sans z repozytorium (D-424). Zrzuty Kliszy (Zdjęcia, Albumy, Przeglądarka, Sprzątacz, Statystyki, Centrum Ciemni) pochodzą z wydania 1.0.12 na emulatorze Androida 13 z danymi demonstracyjnymi, w obu motywach, a okno parowania i menu Ciemni z testów z danymi demonstracyjnymi (D-425, D-426). README ma baner w `<picture>`, odznakę licencji, funkcje do 1.0.12 i instalację bez tokenu, stare zrzuty usunięto, a odnośnik do strony doda O6 (D-427).

- **O6 · Strona na GitHub Pages.**
  - Zawartość:
    - Strona reklamowa po polsku w `site/`, w czystym HTML i CSS, bez frameworka i z JavaScriptem tylko wtedy, gdy jest niezbędny.
      - Nie w `docs/`, bo Pages opublikowałby wewnętrzne dokumenty.
    - Treść:
      - obie ikony, nazwa i jednozdaniowy opis;
      - 3–4 krótkie zalety (galeria, Ciemnia, przesyłanie w sieci lokalnej, prywatność);
      - zrzuty z O5;
      - przyciski pobierania do `releases/latest/download/…`, żeby strona nie wymagała zmian przy wydaniach;
      - odnośnik do repozytorium.
    - Każda obietnica (np. bez chmury, bez konta, bez reklam, tylko sieć lokalna, Android 13+, Windows 10/11 x64) sprawdzona w kodzie i manifeście przed publikacją.
    - Font Instrument Sans hostowany ze strony, z licencją OFL.
    - Bez Google Fonts, ciasteczek, statystyk i jakichkolwiek zapytań do innych domen. Polityka CSP w meta.
    - Meta Open Graph z obrazem podglądu, favicon z ikony, `lang="pl"`.
    - Oba motywy (`prefers-color-scheme`), `prefers-reduced-motion`, kontrast co najmniej AA i teksty alternatywne.
    - **Bez przewijania:** treść mieści się w oknie bez paska przewijania na komputerze od 1280 × 720 i na telefonie w pionie od 360 × 640. Przy mniejszym oknie albo powiększeniu 200% strona może się przewijać, bo ucinanie treści psuje dostępność.
    - Wdrażanie przez osobny workflow `pages.yml`:
      - oficjalne akcje Pages przypięte do SHA (reguła 16, `workspace.metadata.ci-actions` i `THIRD_PARTY_NOTICES.md`);
      - uruchamiany przy zmianie `site/**` albo samego workflow, a ręcznie przez `workflow_dispatch`;
      - `!site/**` w filtrze `paths` w `ci.yml`.
    - Adres strony ustawiony w polu „Website” repozytorium i w README.
  - Gotowe, gdy:
    - strona jest opublikowana, odpowiada 200 i nie wysyła zapytań do innych domen (panel sieci przeglądarki);
    - w przeglądarce przy 1280 × 720, 1366 × 768, 1920 × 1080, 360 × 640, 390 × 844 i 768 × 1024 w obu motywach `scrollHeight` nie przekracza wysokości okna;
    - przyciski pobierania prowadzą do plików najnowszego wydania.

  Wynik (2026-12-15): Etap ukończony: strona [nightbossman.github.io/Klisza](https://nightbossman.github.io/Klisza/) z `site/` w HTML i CSS bez JavaScriptu ma obie ikony, opis, cztery zalety sprawdzone w kodzie, zrzuty z O5 w obu motywach i przyciski do `releases/latest/download/…`, a `pages.yml` publikuje ją akcjami Pages przypiętymi do SHA (D-428, DS-STRONA-1–4). Opublikowana strona odpowiada 200, pobiera pliki wyłącznie z własnej domeny i w sześciu rozmiarach z planu w obu motywach ma `scrollHeight` równy wysokości okna. Przyciski prowadzą do plików wydania 1.0.12, a adres jest w polu „Website” i w README.

- **Zamknięcie kategorii O.** Wpis `[1.1.0]` w `CHANGELOG.md` (nowe ikony Kliszy i Ciemni, strona projektu), wersja 1.1.0 z `versionCode` 10100, tag `v1.1.0`, stabilne wydanie z atestacjami i sprawdzenie pobranego APK według zasad ukończenia kategorii.

  Wynik (2026-12-15): Kategoria O ukończona wydaniem [v1.1.0](https://github.com/NightBossman/Klisza/releases/tag/v1.1.0) z `versionCode` 10100 (D-429). CI i Release przeszły za pierwszym razem, `gh attestation verify` potwierdza oba pliki, a pobrany APK ma zgodną sumę, certyfikat i wersję i jest zainstalowany na POCO. Lista kontrolna O trafiła do „Zadań właściciela”.

<a name="odbior-o"></a>

**Lista kontrolna właściciela (O):**
- [ ] Repozytorium jest publiczne. Strona repozytorium wygląda profesjonalnie: nagłówek, zrzuty, ikony, opis, tematy i adres strony.
- [ ] Nowy obraz podglądu z `assets/social/social-preview.png` jest wgrany w ustawieniach repozytorium.
- [ ] Zakładka Security pokazuje „Report a vulnerability”, a `SECURITY.md` i formularze zgłoszeń są czytelne.
- [ ] Obtainium aktualizuje Kliszę do 1.1.0 bez tokenu. Token GitHuba z Obtainium jest usunięty z aplikacji i unieważniony na GitHubie.
- [ ] Nowa ikona Kliszy na ekranie głównym MIUI, w szufladzie, w ostatnich aplikacjach, na ekranie startowym i na ekranie powitania wygląda dobrze na jasnej i ciemnej tapecie. Ikona powiadomień się nie zmieniła.
- [ ] Nowa ikona Ciemni w Eksploratorze, na pasku zadań i w powiadomieniach wygląda dobrze w obu motywach Windows, a ikony zasobnika się nie zmieniły. Jeśli Eksplorator pokazuje starą ikonę, winna jest systemowa pamięć ikon.
- [ ] Strona projektu otwiera się na komputerze i telefonie bez przewijania, w obu motywach, a przyciski pobierania działają.
