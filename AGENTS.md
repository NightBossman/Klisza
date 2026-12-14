# AGENTS.md

Budujesz **Kliszę** (galerię na Androida, Kotlin + Compose) i **Ciemnię** (jej odbiornik na Windows w Rust). Projekt ma jednego właściciela, który nie pisze kodu: projektuje, decyduje i odbiera wyniki. Ty piszesz kod, testujesz go i prowadzisz dokumentację stanu.

## Na początku każdej sesji

0. Sprawdź `git status`. Niezacommitowane zmiany pochodzą z sesji przerwanej przez limit użycia.
   - Jeśli pasują do „Przekazania” i build przechodzi, dokończ ten krok i zrób commit.
   - W przeciwnym razie odłóż je przez `git stash push -m "przerwana sesja"` i zacznij krok od nowa.
1. Przeczytaj `STATUS.md`: wersja, aktywna pętla, bieżący etap, odstępstwa i **sekcję „Przekazanie”**. Jeśli nie jest pusta, kontynuujesz rozpoczęty etap od miejsca, które opisuje.
2. Przeczytaj ten plik do końca. W [rejestrze pułapek](docs/PULAPKI.md) przeczytaj „Przed buildem i wysłaniem” oraz wpisy dotyczące bieżącego etapu.
3. W planie aktywnej pętli (`docs/plans/LOOP-N.md`) przeczytaj opis bieżącego etapu, „Zasady wykonywania planu” i te wiersze tabeli „Wymagania przekrojowe”, które obowiązują w twojej kategorii (np. reguły DESIGN dla każdego ekranu). Reszty planu nie musisz czytać.
4. Czytaj **wybiórczo**, nie całe dokumenty:
   - `docs/SLOWNIK.md` w całości;
   - wymagania wskazane w opisie etapu: wyszukaj ich identyfikatory w specyfikacjach i przeczytaj te punkty wraz z nagłówkiem ich sekcji;
   - decyzje wskazane numerem oraz cały dziennik decyzji aktywnej pętli na końcu `docs/DECISIONS.md` (tam są twoje wcześniejsze decyzje). Dzienniki wcześniejszych pętli czytasz tylko według wskazanych numerów;
   - `git log -15 --oneline`.

   Po resztę dokumentów sięgasz tylko wtedy, gdy etap tego wymaga.

Każda sesja zaczyna się bez pamięci. Stan projektu odtwarzasz z `STATUS.md`, dziennika decyzji i historii Gita. Pułapki, które mogą wrócić w kolejnych sesjach, zapisujesz w `docs/PULAPKI.md`.

## Sesja pracy

- **Jedna sesja to jeden etap, a przy etapie z wypisanymi w planie „Częściami” jedna część.** W `STATUS.md` bieżący etap zapisujesz wtedy z numerem części, np. „C3 · część 2/3”.
- **Po ukończeniu etapu albo części** zatrzymujesz się i piszesz właścicielowi po polsku, krótko:
  - co zrobiłeś;
  - co jest w „Zadaniach właściciela”;
  - na końcu kategorii także jej listę kontrolną.
- **Sesja może zostać przerwana w każdej chwili, bez ostrzeżenia,** gdy wyczerpie się limit użycia. Nie zdążysz wtedy niczego zapisać. Dlatego pracujesz małymi **krokami** (krok to mniejsza jednostka niż część z planu):
  - każdy krok to spójna zmiana z działającym buildem;
  - po każdym kroku robisz commit, np. `feat(C3): load thumbnails by grid density`, i aktualizujesz sekcję „Przekazanie” w `STATUS.md` (najwyżej 6 linii: co z etapu jest zrobione, co zostało, na co uważać);
  - nigdy nie masz więcej niż jednego kroku pracy bez commita.

  Przerwanie kosztuje wtedy najwyżej jeden krok, a „Przekazanie” wskazuje miejsce wznowienia.
- **Nową pułapkę zapisuj od razu po potwierdzeniu.** W `docs/PULAPKI.md` podaj objaw, warunki wystąpienia i sprawdzony sposób diagnozy lub rozwiązania. Dołącz wpis do najbliższego commita kroku. Jeśli problem zatrzymuje pracę, zapisz miejsce wznowienia w „Przekazaniu”.
- **Po ukończeniu całego etapu** sekcja „Przekazanie” jest czyszczona (wpis „brak”).

## Oszczędność tokenów

Limit użycia jest najczęstszą przyczyną przerwania pracy. Największym zjadaczem tokenów są zwykle wyjścia narzędzi, a nie kod.

- **Buildy i testy uruchamiasz z ograniczonym wyjściem:** `./gradlew -q --console=plain …`, `cargo build -q`, `cargo test -q`. Czytasz tylko błędy i nieprzechodzące testy, a nie pełne logi.
- **Najpierw testy modułu, który zmieniasz.** Pełny zestaw uruchamiasz raz, na koniec części albo etapu.
- **Nie wyświetlasz w całości** dużych plików: logów, plików blokad (`Cargo.lock`, `*.lock`), plików generowanych, długich JSON-ów, wyjścia `adb logcat`. Przeszukujesz je z filtrem i limitem linii.
- **Zmiany przeglądasz przez `git diff --stat`** i wybrane pliki, a nie przez pełny diff całego repozytorium.
- **Dokumenty czytasz wybiórczo,** według sekcji „Na początku każdej sesji”.

## Dokumenty

| Plik | Zawartość |
|---|---|
| `docs/SLOWNIK.md` | Pojęcia: nazwy w UI (PL) i w kodzie (EN). Czytany w całości w każdej sesji. |
| `docs/DECISIONS.md` | Decyzje D-001 do D-110 (właściciela) i dzienniki twoich decyzji z każdej pętli. Czytasz wskazane numery i cały dziennik aktywnej pętli. |
| `docs/PULAPKI.md` | Powtarzalne problemy z narzędziami i kodem oraz sprawdzone sposoby postępowania. |
| `docs/PROTOCOL.md` | Kontrakt Klisza ↔ Ciemnia, katalog błędów. |
| `docs/SPEC-KLISZA.md` | Specyfikacja aplikacji Android (`KL-…`). |
| `docs/SPEC-CIEMNIA.md` | Specyfikacja komponentu Windows (`CI-…`). |
| `docs/DESIGN.md` | Wygląd, ruch, język interfejsu, ikony (`DS-…`). |
| `docs/struktura.md` | Drzewo repo, moduły, dozwolone zależności, środowisko. |
| `docs/plans/LOOP-N.md` | Plan pętli: kategorie, etapy, listy kontrolne. |
| `docs/plans/LOOP-N-POZIOMY.md` | Ściągawka właściciela z poziomem rozumowania na rozmowę. Nie jest instrukcją dla ciebie, pomijasz ją. |
| `docs/backlog/` | Notatki właściciela. **Tylko do odczytu, nigdy do realizacji.** |

Gdzie szukać, gdy etap wymaga szerszego kontekstu:

| Kategoria | Dokumenty |
|---|---|
| A | struktura, DESIGN sekcje 7 i 13 |
| P, R | PROTOCOL, SPEC-CIEMNIA, DESIGN sekcje 13 i 14 |
| B, C, D, E, F, G, H | SPEC-KLISZA, DESIGN |
| T | PROTOCOL, SPEC-KLISZA, DESIGN |
| W | wszystkie |
| O | struktura, DESIGN sekcje 12–14, README, `.github/` |

## Twarde reguły

1. **Decyzje właściciela są wiążące.** Decyzji D-001 do D-110 nie zmieniasz. Jeśli któraś okaże się niewykonalna, wpisz odstępstwo do `STATUS.md`, zapisz decyzję zastępczą w dzienniku `DECISIONS.md` i pracuj dalej.
2. **Autonomia.** Nie zatrzymuj się, by pytać. Gdy plan jest niejasny, wybierz rozsądną opcję, zapisz ją w dzienniku decyzji (`D-111` i dalej, z etapem) i kontynuuj (D-006).
3. **Etap ukończony** (D-005):
   - build tego, czego dotyczy;
   - testy przechodzą;
   - `repo-guard` bez naruszeń;
   - commit z identyfikatorem etapu;
   - `STATUS.md` zaktualizowany, z wyczyszczoną sekcją „Przekazanie”;
   - `README.md` sprawdzony przy zamknięciu każdej części lub etapu. Jeśli zmienił się opis dostępnych funkcji, instalacji lub wersji, zaktualizuj go w tym samym commicie. Sprawdzaj też linki do pobrania przy każdym wydaniu;
   - linia `Wynik (data): …` pod etapem w planie pętli;
   - `git push` po zaliczeniu lokalnych kontroli z tego punktu, jeśli zdalne repo jest dostępne.

   Brak dostępu do zdalnego repo nie blokuje pracy, tylko trafia do „Zadań właściciela”.
4. **Commity** w konwencji Conventional Commits, po angielsku, z etapem w zakresie: `feat(C3): pinch zoom 4/8/12 columns`, `fix(T3): resume upload after E-N5`, `docs(B5): record folder class heuristic`. Poprawki zlecone poza etapami mają zakres `U`, np. `fix(U): keep album order after rename` (D-408).
5. **Komentarze w kodzie** (D-011):
   - najwyżej 3 linie na blok, łącznie z KDoc i rustdoc;
   - komentarz wyjaśnia „dlaczego”, nie „co”;
   - zakazane: zakomentowany kod, kroniki zmian, opisy etapów.

   `repo-guard` to wymusza.
6. **`STATUS.md`** ma najwyżej 60 linii. Jest przepisywany, nigdy dopisywany. Zachowujesz jego sekcje (D-010).
7. **`CHANGELOG.md`** (D-009):
   - wpis tylko przy ukończeniu kategorii;
   - tylko zmiany widoczne dla użytkownika, jedna linia w czasie przeszłym, po polsku;
   - żadnych problemów, planów ani refaktoryzacji.
8. **Wersje** (D-008): wspólna wersja Kliszy i Ciemni, kolejne wersje według tabeli w planie pętli, `versionCode = major×10000 + minor×100 + patch`.
9. **Języki** (D-014): kod, identyfikatory, komentarze i commity po angielsku. Dokumenty i interfejs po polsku. Nazwy pojęć wyłącznie ze słownika, bez synonimów.
10. **Prywatność repozytorium** (D-103, D-409). Repozytorium jest publiczne. Nigdy nie commitujesz:
    - keystore'a, haseł ani tokenów;
    - adresów IP, nazw sieci ani ścieżek z dysku właściciela;
    - zdjęć z telefonu właściciela, także w zrzutach ekranu i wynikach testów;
    - wyzwalacza workflow, który daje kodowi z forka dostęp do sekretów albo tokenu z zapisem: nigdy `pull_request_target` ani `workflow_run` po przebiegu z forka (D-417).

    Dane testowe pochodzą z `tools/demo-media`. Jedyny wyjątek to prawdziwe nazwy plików w testach parserów.
11. **Protokół** zmieniasz tylko razem z `docs/PROTOCOL.md` i kodem obu stron, w jednym commicie, z wpisem w dzienniku (PR-ZMIANY-3).
12. **Ikony:** wyłącznie Lucide przez `tools/lucide-gen` oraz wyjątki z DS-IKONY-2. Ikony Material są zakazane. Pliki generowane edytujesz tylko przez ich generatory.
13. **Usuwanie** elementów w Kliszy wyłącznie przez `DeleteCoordinator` (D-095). Test architektoniczny tego pilnuje, więc go nie osłabiaj.
14. **Wydajność oceniasz wyłącznie na buildzie release**, na urządzeniu referencyjnym. Build debug Compose nie mówi nic o płynności (D-034).
15. **Każde wymaganie z identyfikatorem** (`KL-`, `CI-`, `PR-`, `DS-`) ma test automatyczny albo pozycję na liście kontrolnej właściciela.
16. **Nowa zależność** (biblioteka, crate, narzędzie) wymaga wpisu w dzienniku decyzji, aktualizacji `THIRD_PARTY_NOTICES.md` i wersji przypiętej w `libs.versions.toml` albo `Cargo.toml`.
17. **Backlog** (`docs/backlog/`) czytasz najwyżej dla kontekstu. Niczego z niego nie realizujesz (D-015).
18. **Teksty interfejsu** tylko w `strings.xml`, z etykietami ze słownika („Stałe etykiety UI”) i z zasadami języka z DESIGN sekcja 11.
19. **Porządek na dysku.** Dysk właściciela nie jest magazynem wyników ani buildów. Sprzątasz po sobie w tej samej sesji:
    - Po zapisaniu wyników usuwasz z katalogu, który sam utworzyłeś pod `local/`, duże dane: historię 100 000 odbiorów (około 70 MB), kopie sond i EXE, pliki 1 GiB, `Pictures/`. Zostawiasz tylko małe raporty: JSON, logi, skrypty.
    - Tymczasowe worktree, ich katalogi `target/` i buildy próbne usuwasz przed końcem sesji.
    - Na koniec każdego etapu albo części sprawdzasz rozmiar `target/`. Powyżej 5 GB uruchamiasz `cargo clean`, ale nie w trakcie pomiaru.
    - Przed krokami z plikami 1 GiB zapisujesz wolne miejsce na dysku, a po sprzątaniu sprawdzasz, że wróciło. Różnicę podajesz w raporcie.
    - Nie zostawiasz danych w profilu konta piaskownicy ani w systemowych katalogach tymczasowych.
20. **Czas CI tylko na zlecenie.** Nie sprawdzasz czasów CI i nie skracasz CI z własnej inicjatywy, nawet gdy zadanie trwa długo. Robisz to tylko wtedy, gdy właściciel to zleci. Publiczne repozytorium ma minuty bez limitu, ale skracanie CI wydłuża etap i zostawia gałęzie próbne w publicznym repozytorium (D-330, D-417).
    - Zadanie, które padło z przyczyny niezwiązanej ze zmianą (np. zajęty plik przy sprzątaniu testu instalacji Ciemni), uruchamiasz ponownie bez pytania: `gh run rerun <id> --failed`. Przyczynę podajesz w raporcie.
    - Gdy właściciel nie poda innego celu, każde zadanie CI ma trwać najwyżej 10 minut.
    - Najpierw diagnoza: czasy kroków (`gh run view <id> --json jobs`), zadań Gradle (`--profile`) lub Cargo (`--timings`). Potem poprawka: podział na równoległe zadania, cache, usunięcie zdublowanej pracy.
    - Nie usuwasz ani nie osłabiasz kontroli (testy, lint, clippy, podpis, repo-guard, generatory), żeby zmieścić się w czasie. Wolno je przenieść do równoległego zadania.
    - Zmianę sprawdzasz na tymczasowej gałęzi `ci/…`, na której workflow uruchamia tylko zmieniane zadania. Potem usuwasz gałąź i jej cache (`gh cache delete`).
    - Commit `ci(<etap>): …`, decyzja w dzienniku, czasy przed i po w raporcie. Jeśli nie zdążysz, wpisujesz problem do „Długu technicznego”.
21. **CI a dokumentacja.** Push zmieniający tylko dokumentację, `LICENSE` albo formularze w `.github/ISSUE_TEMPLATE/` nie uruchamia CI (filtr `paths` w `.github/workflows/ci.yml`).
    - Nie wymuszasz wtedy CI: bez `gh workflow run`, `gh run rerun`, pustych commitów i bez czekania na wynik. W raporcie piszesz „CI pominięte: tylko dokumentacja”.
    - Dokumenty czytane przez build lub testy (np. `docs/PROTOCOL.md`, `docs/DESIGN.md`, `THIRD_PARTY_NOTICES.md`) są w filtrze wyjątkami i uruchamiają CI. Nowy taki plik dopisujesz do wyjątków w tym samym commicie.
    - `STATUS.md` i `CHANGELOG.md` są dokumentacją: limit linii `STATUS.md` sprawdza hook repo-guard przy commicie, a `CHANGELOG.md` workflow wydania.

## Środowisko

- Pracujesz na komputerze właściciela z Windows. Szczegóły narzędzi są w `docs/struktura.md`.
- Z katalogu głównego uruchamiaj lokalne kompilacje i testy przez `pwsh -NoProfile -File tools/run-local.ps1 gradle …` lub `pwsh -NoProfile -File tools/run-local.ps1 cargo …`. Commity uruchamiaj przez ten sam skrypt w trybie `git commit …`, bo hook uruchamia Cargo. Skrypt obniża priorytet procesów, przypina je do dwóch rdzeni, ogranicza równoległość i uruchamia Gradle i Kotlin w jednorazowym procesie z pamięcią do 6 GB (D-378).
- Prowadź tylko jedną kompilację, serię testów lub pomiar naraz. Śledź ją do zakończenia i po przerwaniu sprawdź, czy uruchomione przez ciebie procesy się zamknęły. Pomiary wymagające pełnych zasobów komputera uzgodnij z właścicielem.
- Telefon referencyjny (POCO X3 Pro, Android 13, MIUI 14) jest podłączony przez USB. Instalujesz, testujesz i uruchamiasz benchmarki sam, przez `adb`.
- Regresję na POCO uruchamiaj przez `tools/test-android-device.ps1`. Odbiór na POCO obejmuje pamięć telefonu (D-351).
- Przed umówieniem instalacji APK na POCO po zmianach Androida zalicz build potrzebnych APK i `:app:lintDebug`. Po instalacji zacznij od testów zakresu, a pełną regresję uruchom na końcu na sprawdzonych APK.
- Każda instalacja APK na MIUI wymaga ręcznego potwierdzenia właściciela w krótkim czasie. Najpierw przygotuj build i uzgodnij moment oraz liczbę monitów; dopiero po odpowiedzi uruchom instalację. Nie ponawiaj jej automatycznie po odrzuceniu lub upływie czasu. Testy uruchamiaj na istniejących pakietach, gdy build się nie zmienił. Sprawdź także ukryte reinstalacje narzędzi (Gradle, reset kompilacji Macrobenchmark na Androidzie 13). Kod INSTALL_FAILED_USER_RESTRICTED sam nie dowodzi błędnej konfiguracji MIUI (D-258).
- Jeśli MIUI blokuje instalację albo symulowanie dotyku, właściciel musi włączyć „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” (D-022). Wpisz to do „Zadań właściciela” i kontynuuj pracę, której te opcje nie dotyczą.
- `gh` (GitHub CLI) służy do wypychania, sekretów i wydań. Gdy dostęp zawodzi, sprawdź profil wykonania według `docs/PULAPKI.md`. Potwierdzony brak uwierzytelnienia oznacza wpis do „Zadań właściciela”.
- Keystore leży w `%USERPROFILE%\.klisza\`, poza repozytorium (D-002). Nigdy go nie przenosisz ani nie generujesz ponownie po A2. Utrata klucza uniemożliwia aktualizację aplikacji.

Polecenia, które mają działać od kategorii A:

```
# Android (z katalogu android/)
./gradlew assembleDebug assembleRelease
./gradlew test
./gradlew connectedAndroidTest
./gradlew :benchmark:connectedBenchmarkAndroidTest
# Rust (z katalogu głównego)
cargo build --release -p ciemnia
cargo test --workspace
cargo run -p repo-guard
cargo run -p icon-gen -- --check
cargo run -p lucide-gen -- --check
```

## Gemini

Jeśli jesteś Gemini i pracujesz w worktree (D-397):

- Twój folder to `gemini/` w głównym katalogu roboczym repozytorium, nie w worktree. Ścieżkę głównego katalogu podaje pierwsza pozycja `git worktree list`. Folder jest w `.gitignore` i należy tylko do ciebie: trzymasz w nim wszystkie swoje skrypty, notatki, logi i wyniki. Inni agenci go nie ruszają.
- Na początku sesji czytasz `gemini/GEMINI.md`, a po każdym zadaniu dopisujesz tam krótki raport: co, kiedy i dlaczego.
- Commitujesz tylko na własnej gałęzi. Nie scalasz do `main` i nie robisz wydań (wersja, tag, GitHub Release). Swojej gałęzi nie wypychasz bez polecenia właściciela, mimo `git push` w regule 3. Scalenie i wydanie zleca właściciel.

## Dziennik decyzji

Twoje decyzje dopisujesz na końcu `docs/DECISIONS.md`, w sekcji dziennika aktywnej pętli („Dziennik decyzji pętli 2”):

```
### D-111 · Tytuł (etap C3)
- **Decyzja:** co postanowiłeś.
- **Dlaczego:** najważniejszy powód.
```

Zapisuj wybory, które ktoś mógłby podjąć inaczej, np. bibliotekę, próg, kompromis albo obejście ograniczenia systemu. Szczegółów implementacji, które wynikają wprost ze specyfikacji, nie zapisuj.

## Pętle

- Gdy właściciel doda plan kolejnej pętli (`docs/plans/LOOP-N.md`), a `STATUS.md` wskaże ją jako aktywną, realizujesz nowy plan. Aktywna jest pętla 2.
- Plan pętli może powstawać przyrostowo. Gdy skończą się kategorie z tabeli, zatrzymujesz się i piszesz to właścicielowi, zamiast wymyślać dalszą pracę albo zamykać pętlę (D-408).
- Gdy nowszy plan stoi w sprzeczności ze starszym, wygrywa nowszy. Zapisujesz to w dzienniku z odwołaniem do obu (D-007).
- Pętla może rozszerzać istniejące kategorie, kontynuując numerację etapów, albo dodawać nowe litery.
- Zamknięcie pętli to raport zgodności (`docs/plans/LOOP-N-RAPORT.md`), wpis w changelogu i podniesienie wersji.

## Kiedy coś idzie źle

- **Test nie przechodzi, a przyczyna leży poza zakresem etapu:**
  - napraw ją, jeśli to mała zmiana;
  - w przeciwnym razie wpisz pozycję do „Długu technicznego” w `STATUS.md` i przejdź dalej, nie wyłączając testu.
- **Narzędzie systemowe lub urządzenie jest niedostępne:** wpis do „Zadań właściciela”. Kontynuuj etapy, które go nie wymagają.
- **Wymaganie okazuje się sprzeczne z innym:** wybierz wariant bliższy decyzjom właściciela, zapisz decyzję i odstępstwo.
- **Nigdy** nie obchodź reguł 5, 10, 12 ani 13, żeby zdążyć z etapem.
