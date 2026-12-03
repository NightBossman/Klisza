# Pętla 1

Pierwsza pętla budowy Kliszy i Ciemni, od pustego repozytorium do wersji 1.0.0.
Pojęcia według `docs/SLOWNIK.md`, decyzje według `docs/DECISIONS.md`, wymagania według identyfikatorów w specyfikacjach.

## Zasady wykonywania planu

- **Kolejność:**
  - Kategorie realizuje się w kolejności z tabeli poniżej.
  - Etapy w kategorii realizuje się po kolei, chyba że opis etapu mówi inaczej.
  - Następny etap to pierwszy nieukończony według `STATUS.md`.
- **Sesje:** jedna sesja agenta obejmuje domyślnie jeden etap. Etapy duże (np. C3, D1, D2, E2, R5, T3, T4) mogą zająć kilka sesji. Etapy z wypisanymi „Częściami” realizuje się w podanej kolejności, a jedna część mieści się w jednej sesji. Pozostałe etapy agent dzieli sam, gdy uzna to za potrzebne. W obrębie sesji praca idzie małymi krokami, z commitem i aktualnym „Przekazaniem” w `STATUS.md` po każdym kroku, bo sesję może w dowolnej chwili przerwać limit użycia (AGENTS.md, „Sesja pracy”).
- **Etap ukończony** według D-005:
  - build tego, czego etap dotyczy;
  - testy;
  - strażnik repozytorium bez naruszeń;
  - commit z identyfikatorem etapu;
  - aktualizacja `STATUS.md`;
  - `git push`, jeśli zdalne repozytorium jest dostępne.

  Pole „Gotowe, gdy” w etapie dodaje warunki szczególne.
- **Wynik etapu:** po ukończeniu etapu agent dopisuje pod jego opisem w tym pliku linię `Wynik (RRRR-MM-DD): …`, w 1–3 zdaniach: co działa, ile testów przechodzi, odwołania do decyzji i odstępstw. Kolejne sesje czytają tylko opis bieżącego etapu, więc wyniki nie zwiększają kosztu startu, a właściciel ma w jednym miejscu historię całej pętli.
- **Ukończenie kategorii:**
  1. wpis w `CHANGELOG.md`;
  2. podniesienie wersji według tabeli;
  3. tag `vX.Y.Z`, który przez `release.yml` tworzy wydanie oznaczone jako pre-release dla wersji `0.x`;
  4. lista kontrolna właściciela przepisana do sekcji „Zadania właściciela” w `STATUS.md`.
- **Lista kontrolna właściciela** to ręczny odbiór na telefonie lub komputerze. Agent nie czeka na jej wykonanie, tylko idzie dalej. Uwagi właściciela trafią do kolejnego planu.
- **Pamięć telefonu (D-351):** ręczny odbiór i regresja na referencyjnym POCO obejmują pamięć wewnętrzną. Próba między wolumenami jest dostępna na urządzeniu z kartą SD po użyciu `tools/test-android-device.ps1 -IncludeRemovableStorage`.
- **Odstępstwa:** każdy etap może wymagać decyzji, których plan nie przewidział. Agent podejmuje je sam (D-006), zapisuje w dzienniku decyzji i wpisuje odstępstwo do `STATUS.md`.
- **Pasek akcji zaznaczania** i inne miejsca zbierające akcje z wielu kategorii pokazują tylko akcje już zaimplementowane. Nie ma przycisków-zaślepek.

## Kategorie

| Kolejność | Kategoria | Wersja po ukończeniu | Zależy od |
|---|---|---|---|
| 1 | A · Fundament | 0.1.0 | — |
| 2 | P · Protokół | 0.2.0 | A |
| 3 | R · Ciemnia | 0.3.0; poprawki R11: 0.3.1, R12: 0.3.2, R13: 0.3.3 | P |
| 4 | B · Indeks | 0.4.0 | A |
| 5 | C · Przeglądanie | 0.5.0 | B |
| 6 | D · Podgląd | 0.6.0 | C |
| 7 | E · Albumy i organizacja | 0.7.0 | D |
| 8 | F · Kosz i usuwanie | 0.8.0 | E |
| 9 | G · Statystyki | 0.9.0 | F |
| 10 | H · Sprzątacz | 0.10.0 | F |
| 11 | T · Transfer | 0.11.0 | P, R, F, H |
| 12 | W · Wydanie 1.0 | 1.0.0 | wszystkie |

R jest zaraz po P, bo protokół jest wtedy świeży, a narzędzia testowe gotowe. Transfer jest przedostatni, bo korzysta z kosza (usuwanie po potwierdzeniu odbioru) i ze Sprzątacza (przepływ archiwizacji).


## Wymagania przekrojowe

Te wymagania powstają w jednym etapie i od tego momentu obowiązują w każdym kolejnym. Etap z kolumny „Ustanawia” odpowiada za pierwszą implementację i za test. Późniejsze etapy nie mogą ich naruszyć.

| Wymagania | Ustanawia | Uwagi |
|---|---|---|
| KL-PLATFORMA-2 do KL-PLATFORMA-4, KL-PLATFORMA-6, KL-PLATFORMA-7 | A2 | Stos, architektura, teksty w zasobach, edge-to-edge i 120 Hz, wywołania warunkowe |
| CI-ARCH-1 do CI-ARCH-4 | A3 (crate'y), P2 (wątki i kanały) | |
| PR-OGOLNE-1 do PR-OGOLNE-10, PR-TLS-1 do PR-TLS-5, PR-WERSJA-1 do PR-WERSJA-3 | P1–P2 (Ciemnia), T1 (Klisza) | PR-WERSJA-3 opisuje README w W1 |
| PR-PAROWANIE-1 do PR-PAROWANIE-8 | P2 (serwer), R6 (okno), T2 (Klisza) | |
| PR-TRANSFER-1 do PR-TRANSFER-8 | R2–R3 (Ciemnia), T3 (Klisza) | |
| PR-ZMIANY-1 do PR-ZMIANY-3 | stała reguła | AGENTS.md, reguła 11 |
| CI-SERWER-1, CI-TEST-1 do CI-TEST-4 | R3, R8 i R10 | CI-TEST-4 to lista kontrolna kategorii R; końcowa regresja i wydanie w R10 |
| DS-KIERUNEK-1 do DS-KIERUNEK-5, DS-KOLOR-1, DS-TYPO-1 do DS-TYPO-4, DS-KSZTALT-1, DS-ODSTEP-1 do DS-ODSTEP-3, DS-IKONY-1 do DS-IKONY-3, DS-RUCH-1 do DS-RUCH-3, DS-JEZYK-1 do DS-JEZYK-6, DS-DOSTEP-1 do DS-DOSTEP-4 | C1 | Każdy nowy ekran stosuje je od razu |
| DS-GRAFIKA-1, DS-GRAFIKA-2 | A6 | |
| DS-GRAFIKA-3 | W1 | |
| KL-USTAWIENIA-1 | C1 (ekran i grupy) | Każdy etap dodaje swoje pozycje z wartościami domyślnymi z tabeli |
| KL-NAWIGACJA-4 | G1 | „Pokaż w siatce” używają potem H2 i T4 |
| KL-POWIAD-3 | F3 | Pierwsze powiadomienie w aplikacji |
| KL-ALBUMY-5 | T6 | Arkusz ustawień archiwizacji |
| KL-TEST-2 | B4 | Testy instrumentacyjne rozszerzane w E5, F2 i T7 |
| KL-TEST-5 | każda kategoria | Listy kontrolne właściciela w tym planie |

---

## A · Fundament

- **A1 · Repozytorium i dokumenty.**
  - Zawartość: `git init`, pierwszy commit (gotowy `.gitignore`, `docs/`, `assets/`, pliki z katalogu głównego), wersja początkowa README (D-016), hook `.githooks/pre-commit` i `git config core.hooksPath .githooks`.
  - Gotowe, gdy:
    - pierwszy commit nie zawiera kodu;
    - repo jest wypchnięte do prywatnego repozytorium GitHub właściciela.

    Jeśli dostępu nie ma, pozycja trafia do „Zadań właściciela”.
  Wynik (2026-10-07): Utworzono historię main z pierwszym commitem dokumentów i grafik, początkowy README oraz hook pre-commit. Cztery kontrole hooka przeszły; prywatne repozytorium GitHub jest dostępne i otrzymało dokumenty. Pełny repo-guard powstaje w A4 (D-111); w A1 nie ma aplikacji do budowania.

- **A2 · Szkielet Androida.**
  - Zawartość:
    - Gradle wrapper, katalog wersji, moduły ze `struktura.md`;
    - `app` z pustym ekranem Compose;
    - identyfikator i warianty (KL-PLATFORMA-1, KL-PLATFORMA-5);
    - ikony launchera i powiadomień z `assets/icons/klisza/android/`;
    - font (D-109);
    - konfiguracja R8.
  - **Keystore:** agent generuje go narzędziem `keytool` w `%USERPROFILE%\.klisza\` (poza repo), z losowymi hasłami zapisanymi obok w pliku tekstowym, i ustawia GitHub Secrets przez `gh secret set`.
  - Gotowe, gdy:
    - `assembleDebug` i `assembleRelease` przechodzą lokalnie;
    - w „Zadaniach właściciela” jest pozycja „Skopiuj keystore i hasła do menedżera haseł”.
  Wynik (2026-10-08): Powstał szkielet Androida z Compose Expressive, modułami, ikonami, fontem Instrument Sans, R8, izolowanymi wariantami testowymi i stałym kluczem podpisującym; po zgodzie właściciela zapisano cztery GitHub Secrets (D-112–D-115). Buildy debug/release i wariantów testowych, jeden test JVM, lint (0 błędów), kontrola granic modułów z testem negatywnym oraz weryfikacja podpisów APK przeszły. Testy urządzenia, pomiar startu i własny profil czekają na odblokowanie MIUI (D-022); APK zawiera profile bibliotek, a do A4 obowiązuje hook przejściowy (D-111).

- **A3 · Szkielet Rust.**
  - Zawartość: workspace, `ciemnia-core`, `ciemnia` (plik wykonywalny, który tylko się uruchamia i kończy), szkielety narzędzi, `rust-toolchain.toml`, profil release (D-072), statyczne CRT, manifest (CI-PLATFORMA-*).
  - Gotowe, gdy `cargo build --release` daje `ciemnia.exe` bez zależności od bibliotek Visual C++.
  Wynik (2026-10-08): Powstał workspace ośmiu pakietów Rust i ciemnia.exe (203 264 B), z osadzonym manifestem, wersją i statycznym CRT (D-116–D-117). Build release, cargo test workspace (puste szkielety), fmt, clippy, 16 kontroli artefaktu/architektury/uruchomienia oraz 3 próby negatywne przeszły; rdzeń i narzędzia kompilują się także dla celu Linux. Pełny repo-guard pozostaje w A4, ikona w A6, a do tego czasu obowiązuje sprawdzony hook przejściowy.
- **A4 · Strażnik repozytorium.** `tools/repo-guard` według D-012.
  - Gotowe, gdy test pokazuje, że strażnik:
    - łapie komentarz 4-liniowy w `.kt` i `.rs`;
    - łapie `STATUS.md` o długości 61 linii;
    - łapie plik `*.jks`.
  Wynik (2026-10-08): Wdrożono repo-guard i docelowy hook sprawdzający indeks Gita (D-118), bez nowych zależności. Przeszły 23 testy, w tym 5 rzeczywistych blokad commitów za komentarze czteroliniowe w kt/kts/rs, 61 linii STATUS.md i plik jks; build release oraz testy całego workspace Rust, fmt, clippy i kontrola repo przeszły.
- **A5 · CI i wydania.**
  - Zawartość:
    - `ci.yml`: build i testy Androida, build i testy Rust, strażnik, kontrola rozmiaru `ciemnia.exe` (CI-ZASOBY-3);
    - `release.yml`: na tagu `v*` podpisany APK i `ciemnia.exe` w wydaniu, z opisem z sekcji `CHANGELOG.md` (D-016). Wersje `0.x` są oznaczane jako pre-release.
  - Gotowe, gdy:
    - CI jest zielone;
    - próbny tag `v0.0.1-test` tworzy wydanie z oboma plikami (po sprawdzeniu agent usuwa je razem z tagiem).
  Wynik (2026-10-08): CI Android/Windows/Linux przeszło: buildy, test JVM, 23 testy Rust, 22 kontrole reguł wydań na obu systemach, lint, fmt, clippy, repo-guard i 9 kontroli PE (D-119). Próbny tag v0.0.1-test opublikował pre-release z klisza.apk (1 275 925 B, certyfikat zgodny z lokalnym) i ciemnia.exe (203 264 B, limit CI-ZASOBY-3: 10 000 000 B) oraz opisem z changeloga; po odbiorze usunięto wydanie i tag lokalny/zdalny. Dowody: [CI](https://github.com/NightBossman/Klisza/actions/runs/37775021376), [próba wydania](https://github.com/NightBossman/Klisza/actions/runs/37775092682); przy konfiguracji naprawiono ID SDK android-37.0 i normalizację CRLF w danych testu hooka.
- **A6 · Generatory.**
  - Zawartość:
    - `lucide-gen` przypina wersję Lucide (SVG i LICENSE w `assets/lucide/`) i generuje `ImageVector` dla ikon z DS-IKONY-3 oraz znaku Ciemni;
    - `icon-gen` generuje `.ico` Ciemni i zasobnika (DS-GRAFIKA-1).
  - Gotowe, gdy CI wykrywa ręczną zmianę pliku generowanego.
  Wynik (2026-10-09): Generatory Lucide 1.50.0 i resvg/usvg 0.48.1 utworzyły 47 ikon Compose z wariantami obrysów i wypełnień, 11 ICO oraz 2 PNG; Ciemnia ma osadzoną ikonę, a APK licencje ISC/Feather MIT (D-120). Przeszły pełne buildy i kontrole Android/Rust, 34 testy Rust (11 generatorów), 4 testy JVM, 9 kontroli CLI z 5 próbami negatywnymi oraz porównanie 7 klatek ikony w PE; [CI](https://github.com/NightBossman/Klisza/actions/runs/37869248303) potwierdziło zgodność generatorów na Windows i Linuksie. Kategorię A zamknięto [wydaniem v0.1.0](https://github.com/NightBossman/Klisza/releases/tag/v0.1.0): pobrany APK ma poprawny podpis zgodny z lokalnym, a ciemnia.exe zajmuje 225 792 B; testy telefonu z A2 nadal czekają na odblokowanie MIUI.

<a name="odbior-a"></a>

**Lista kontrolna właściciela (A):**
- [ ] Repozytorium jest na GitHubie, prywatne, a CI jest zielone.
- [ ] Keystore i hasła są w menedżerze haseł.

---

## P · Protokół

- **P1 · Kontrakt w kodzie.** Moduł `protocol` w `ciemnia-core`: typy żądań i odpowiedzi, wersja, katalog błędów z klasami (PROTOCOL sekcje 5–9).
  - Gotowe, gdy:
    - test serializacji pokrywa przykłady JSON z PROTOCOL.md;
    - test katalogu potwierdza, że każdy kod z sekcji 9 istnieje z tytułem, klasą i mapowaniem HTTP.
  Wynik (2026-10-09): Moduł protocol zawiera typy JSON, wersję i katalog 23 błędów z klasami oraz mapowaniem HTTP (D-121); 14 testów P1 sprawdza m.in. 22 przykłady bezpośrednio z PROTOCOL.md. Pełne 48 testów Rust, build release, fmt/clippy, repo-guard i 9 kontroli PE przeszły; kontrola architektury dopuszcza teraz biblioteki przenośne i nadal odrzuca zależność Windows, także pod aliasem.
- **P2 · Serwer w rdzeniu.**
  - Zawartość:
    - TLS z generowanym certyfikatem (PR-TLS-1);
    - autoryzacja (PR-TLS-3, PR-TLS-4);
    - filtr adresów (PR-OGOLNE-10);
    - kontrola wersji (PR-WERSJA-2);
    - końcówki `hello`, `pairing`, `status`, `ping`, `throughput`;
    - szkielet końcówek paczek i plików na abstrakcji magazynu (pełny zapis w R2).
  Wynik (2026-10-09): Serwer rdzenia obsługuje TLS 1.3 ze stałym certyfikatem P-256, parowanie, autoryzację, filtr IPv4, kontrolę wersji i diagnostykę; końcówki transferu delegują do Storage bez fikcyjnych potwierdzeń (D-122/D-123). Jeden wątek sieciowy i nieblokujące kanały UI obsługują ograniczone strumienie oraz dwie równoległe wysyłki. Przeszło 26 nowych testów P2 i pełne 74 testy Rust, release, fmt/clippy, repo-guard oraz 9 kontroli PE; pełny zapis i integracja Windows pozostają w R.
- **P3 · `mock-phone`** ze wszystkimi poleceniami z PR-TEST-1.
  Wynik (2026-10-09): mock-phone obsługuje wszystkie polecenia PR-TEST-1, TLS 1.3 z przypiętym certyfikatem i hello na początku połączenia, trwały manifest paczki oraz przerwanie i wznowienie od offset magazynu (D-124). Przeszły 22 testy P3, w tym rzeczywiste procesy CLI przeciw serwerowi P2, restart serwera, wielokawałkowy transfer, 409, deduplikacja, błędy i ochrona tokenów; pełne 96 testów Rust, build release workspace, fmt/clippy, repo-guard, generatory i 9 kontroli PE również przeszły. Pełny magazyn na dysku pozostaje w R1–R3, a wspólny zestaw zgodności w P5.
- **P4 · `mock-ciemnia`** z przełącznikami błędów z PR-TEST-2.
  Wynik (2026-10-09): mock-ciemnia uruchamia serwer rdzenia bez UI Windows z wszystkimi przełącznikami PR-TEST-2, parowaniem i sterowaniem przez stdin; awarie transportu są izolowane funkcją Cargo test-faults (D-125). Przeszło 21 testów P4 i pełne 117 testów Rust, release workspace, fmt/clippy, repo-guard, generatory oraz 9 kontroli PE. Magazyn jest symulowany w pamięci (64 MiB), a certyfikat i urządzenie trwałe; pełny zapis, strażnik formatów i restart danych pozostają w R1–R3/P5.
- **P5 · Zestaw testów zgodności** dla wszystkich scenariuszy z PR-TEST-3, uruchamiany w CI.
  - Scenariusze zależne od pełnego zapisu mogą być oznaczone jako oczekujące do końca R. Pozostałe przechodzą.
  Wynik (2026-10-09): Zestaw PR-TEST-3 obejmuje 14 scenariuszy przez rzeczywisty TLS między kodem obu narzędzi, dwie regresje przerwania oraz kontrolę mapy pokrycia: 15 testów przeszło, a 2 wykonywalne testy czekają na pełny Storage i strażnik typów w R1–R3 (D-126, docs/TESTY-PROTOKOLU.md). Naprawiono E-C1 dla żądań czekających na bajty, także po szybkim ponownym włączeniu odbierania; CI ma osobny krok zestawu na Windows i Linuksie, a starsze testy P2/P3 zsynchronizowano z natychmiastowym E-S2 i pełnym prefiksem TLS. Pełne 132 testy Rust, release workspace, fmt/clippy, repo-guard, generatory, kontrole PE i wydań oraz oba APK, 4 testy JVM, lint i podpis release przeszły; kategoria P zamknięta ze wspólną wersją 0.2.0, versionCode 200, aktualnym README i wpisem w changelogu, zielonym CI 37926977015 oraz opublikowaną parą klisza.apk/ciemnia.exe w wydaniu v0.2.0 (Release 37925874258).

**Lista kontrolna właściciela (P):** brak, to kategoria techniczna.

---

## R · Ciemnia

- **R1 · Strażnik plików** (CI-STRAZ-1 do CI-STRAZ-6, PROTOCOL sekcja 8).
  Wynik (2026-10-10): Strażnik sprawdza 14 rodzin typów, zgodność rozszerzenia/MIME i przyrostowe sygnatury, marki ftyp oraz DocType MKV/WebM; oczyszcza nazwy przez NFC, neutralizuje nazwy zarezerwowane i egzekwuje limity, a podwójne rozszerzenia mają osobne zdarzenia (D-127/D-128; mapa w docs/TESTY-STRAZNIKA.md). Odrzucanie MZ przemianowanego na JPEG przechodzi przez rzeczywisty HTTPS, bez potwierdzenia i bez obejścia przez deduplikację/kopię; 149 testów Rust i 20 testów zestawu zgodności przeszło, jedyny oczekujący scenariusz dotyczy trwałego restartu w R2–R3. Release workspace, fmt/clippy, repo-guard, oba generatory, 9 kontroli PE i limit rozmiaru Ciemni przeszły; CI-STRAZ-5 ma pozycję na liście właściciela R.
- **R2 · Zapis i układy** (CI-ZAPIS-1 do CI-ZAPIS-7, CI-ALBUMY-1, CI-ALBUMY-3, D-076).
  Wynik (2026-10-10): DiskStorage zapisuje i wznawia pliki .part, odtwarza skrót po restarcie, stosuje 4 układy oraz trwałą mapę albumów; zatwierdza bez nadpisywania, utrwala odbiór po danych i datach, deduplikuje oraz kopiuje lokalnie lub tworzy twarde dowiązanie przez adapter Windows (D-129–D-131; mapa w docs/TESTY-ZAPISU.md). Przeszło 175 testów Rust, w tym 26 nowych: mock-phone/HTTPS wznowił po restarcie od 73 bajtów, awarie zatwierdzania nie dały fałszywego odbioru ani drugiej kopii, a konflikty i ponowienia nie uszkodziły plików źródłowych; ostatni oczekujący scenariusz zgodności obejmuje query/presence z R3. Build release workspace, fmt/clippy, repo-guard, oba generatory i kontrole PE/ikon/rozmiaru przeszły.
- **R3 · Dziennik odbiorów i albumy** (CI-ODBIORY-1 do CI-ODBIORY-3, CI-ALBUMY-2, PROTOCOL 7.5–7.6).
  - Gotowe, gdy wszystkie scenariusze PR-TEST-3 przechodzą na `mock-phone` przeciw prawdziwemu rdzeniowi.
  Wynik (2026-10-10): Indeks JSONL przechowuje tylko skróty i pozycje wpisów (4 000 000 bajtów dla 100 000 odbiorów), query/presence zachowuje historię brakujących plików, a trwałe rename aktualizuje mapę, dziennik i rozpoczęte pliki z odtworzeniem po 8 granicach awarii (D-132/D-133; mapa docs/TESTY-ODBIOROW.md). Przeszło 186 testów Rust bez pominięć, w tym wszystkie 21 testów zgodności i 14 scenariuszy PR-TEST-3 przez mock-phone/TLS na rzeczywistym DiskStorage; poprawiono zachowanie F2 w podsumowaniu paczki po restarcie i sprawdzono natywne MoveFileExW. Release workspace, fmt/clippy, repo-guard, oba generatory i kontrole PE/ikon/rozmiaru przeszły; pełny pomiar pamięci procesu z UI pozostaje w R8.
- **R4 · Wykrywanie i nasłuch** (CI-SERWER-2 do CI-SERWER-6, CI-ZYCIE-7, PR-WYKRYWANIE-*).
  - **Części** (jedna sesja na część):
    1. ogłaszanie i wycofywanie mDNS, nasłuch tylko przy spełnionych warunkach (CI-SERWER-2), wybór portu i stan błędu.
    2. reakcja na wybudzenie i zmianę adresów sieciowych bez odpytywania (CI-ZYCIE-7).
  Wynik (2026-10-10): Część 1/2 ukończona: mDNS ogłasza rzeczywisty port, nazwę komputera i TXT na aktywnych prywatnych IPv4, wycofuje usługę pakietem TTL 0 oraz kończy wątek; nasłuch zależy od odbierania i urządzenia/parowania, a błąd portu lub mDNS pozostaje dostępny dla UI bez ponawiania przy odczycie stanu (D-134/D-135; mapa docs/TESTY-WYKRYWANIA.md). Wszystkie 199 testów Rust przeszło bez pominięć, w tym rzeczywisty multicast, 31 testów serwera i natywna nazwa Windows; release workspace, fmt/clippy, repo-guard, generatory i kontrole PE/ikon/rozmiaru przeszły. Okresowe sprawdzanie adresów jest wyłączone; zdarzenia Windows pozostają w części 2/2, a ikona i powiadomienia w R5/R6.
  Wynik (2026-10-10): Część 2/2 i etap R4 ukończone: WM_POWERBROADCAST/PBT_APMRESUMEAUTOMATIC, NotifyIpInterfaceChange i NotifyUnicastIpAddressChange zgłaszają bez odpytywania odświeżenie aktywnych prywatnych IPv4 oraz ogłoszenia mDNS, zachowując działający HTTPS i ponawiając błędny nasłuch (D-136/D-137; mapa docs/TESTY-WYKRYWANIA.md). Wszystkie 210 testów Rust przeszło bez pominięć, w tym 37 testów serwera, 4 natywne testy zdarzeń, 1000 zgłoszeń przy pełnej kolejce, usunięcie parowania podczas wycofania i rzeczywista ponowna publikacja multicastu po zaniku adresów z TTL 0; release workspace, fmt/clippy, repo-guard, generatory oraz kontrole PE/ikon/rozmiaru przeszły, a integracja adapterów z procesem pozostaje w R5–R7.
- **R5 · Zasobnik i dane** (CI-ZASOBNIK-1 do CI-ZASOBNIK-6, CI-DANE-1 do CI-DANE-5, DS-GRAFIKA-2).
  - **Części** (jedna sesja na część):
    1. konfiguracja i dane: pliki, zapis atomowy, DPAPI, wartości domyślne, folder Obrazy i ostrzeżenie o OneDrive.
    2. ikona w zasobniku: pięć stanów, motyw paska, podpowiedź, powrót po `TaskbarCreated`.
    3. menu z podmenu i wszystkimi akcjami, w tym wybór folderu zapisu i przełącznik autostartu.
  Wynik (2026-10-10): Część 1/3 ukończona: ConfigStore zapisuje i odzyskuje TOML atomowo, SecretFiles przechowuje urządzenie oraz publikuje certyfikat z kluczem chronionym DPAPI użytkownika, a AppPaths odczytuje znane foldery Windows i wykrywa OneDrive (D-138–D-140; mapa docs/TESTY-DANYCH.md). Wszystkie 232 testy Rust przeszły bez pominięć, w tym 22 nowe kontrole konfiguracji, sekretów i natywnego Windows; release workspace, końcowy release Ciemni, fmt/clippy, repo-guard, generatory oraz kontrole PE/ikon/rozmiaru przeszły. Ikona i menu pozostają w częściach 2/3 i 3/3, wyświetlenie powiadomień w R6, a instalacja i złożenie procesu w R5–R7.
  Wynik (2026-10-10): Część 2/3 ukończona: TrayIcon obsługuje pięć stanów, SystemUsesLightTheme, rozmiar według DPI, podpowiedzi do 127 jednostek UTF-16 i ponowne dodanie po TaskbarCreated; TraySender scala aktualizacje bez timera, a teksty pochodzą z strings.xml (D-141/D-142; mapa docs/TESTY-ZASOBNIKA.md). Wszystkie 246 testów Rust przeszły bez pominięć, w tym 14 nowych kontroli zasobnika, 60 załadowanych wariantów DPI, sprzeczne motywy paska/aplikacji oraz 1000 aktualizacji w jednym komunikacie UI; release workspace, końcowy release Ciemni, fmt/clippy, repo-guard, generatory i kontrole PE/ikon/rozmiaru przeszły, z 67 ramkami zgodnymi z generatorem i EXE 268288 bajtów. README opisuje przypięcie ikony; menu, kliknięcia i połączenie adaptera z procesem, serwerem oraz postępem pozostają w części 3/3.
  Wynik (2026-10-10): Poprawka po CI części 2/3: konflikt przesunięcia 409 odczytuje i odrzuca treść do istniejącego limitu kawałka, bez zapisu, zachowując TLS do ponowienia (D-143). Regresja z rozdzielonymi nagłówkami i treścią odtwarzała 10053 przed poprawką, a teraz przechodzi dla Content-Length i chunked; drugi test potwierdza przerwanie przez C1/S2, wszystkie 248 testów Rust przeszły lokalnie, a release Ciemni, fmt/clippy i repo-guard są poprawne.
  Wynik (2026-10-10): Część 3/3 i etap R5 ukończone: natywne menu z 23 akcjami, kliknięcia i dwuklik, systemowy wybór folderu, przełącznik HKCU Run, trwałe ustawienia oraz main z zasobnikiem, DPAPI, DiskStorage, HTTPS/mDNS i NetworkEvents; UI używa nieblokujących poleceń i wraca do bezczynnej kolejki (D-144–D-147, mapa docs/TESTY-ZASOBNIKA.md). Wszystkie 264 testy Rust przeszły bez pominięć, w tym 16 nowych kontroli oraz odtworzenie 4097 odbiorów po restarcie; release workspace, fmt/clippy, repo-guard, generatory i kontrole PE/ikon/rozmiaru przeszły, z 67 ramkami i EXE 2221056 bajtów. Akcja parowania ma tekstowy most URI; pełne okno QR i powiadomienia należą do R6, a instalacja, pełny dziennik i cykl życia do R7.
  Wynik (2026-10-10): Poprawka po CI części 3/3: test natywnego wyboru folderu porównuje kanoniczne lokalizacje, zachowując kontrolę dokładnej nazwy Unicode. Shell rozwija aliasy 8.3 w ścieżce tymczasowej Windows CI; porównanie surowych ścieżek powodowało błędy obu uruchomień #21 i #22. Wszystkie 264 testy Rust przeszły lokalnie bez pominięć; release Ciemni, fmt/clippy i repo-guard przeszły. GitHub CLI działa poza sandboxem; usunięto błędne zadanie ponownego logowania.
  Wynik (2026-10-10): Dalsza poprawka po CI części 3/3: testowe wstrzyknięcie E-S4 następuje po ograniczonym odczycie JSON-a i przed zmianą stanu parowania (D-148). Regresja odtworzyła 10053 przed poprawką, a po niej przeszła dla Content-Length i chunked; CI obu systemów uruchamia ją jawnie. Wszystkie 265 testów Rust przeszło lokalnie bez pominięć; release Ciemni, fmt/clippy i repo-guard przeszły. Build, główne testy i kontrole zasobów Windows CI #23 przeszły; to późniejszy test mock-ciemnia ujawnił tę awarię.
- **R6 · Okno parowania i powiadomienia** (CI-PAROWANIE-1 do CI-PAROWANIE-4, CI-POWIAD-1 do CI-POWIAD-3, DS-WINDOWS-1 do DS-WINDOWS-3).
  - **Części** (jedna sesja na część):
    1. okno parowania: Win32, tło Mica, ciemny pasek tytułu, kod QR, odliczanie, potwierdzenie zastąpienia urządzenia.
    2. powiadomienia: wszystkie zdarzenia z tabeli CI-POWIAD-2 i obsługa kliknięć.
  - Na potrzeby testów przełącznik `--debug-pairing-uri` wypisuje treść kodu QR do dziennika zdarzeń. Działa wyłącznie w buildzie debug.
  Wynik (2026-10-11): Część 1/2 ukończona: natywne okno QR z DPI, motywem aplikacji, Mica przez publiczne DWM (z tłem zastępczym na starszych systemach), odliczaniem, klawiaturą, potwierdzeniem wymiany i zamykaniem według sesji; mapa docs/TESTY-PAROWANIA.md, decyzje D-150–D-152. Wszystkie 278 testów Rust przeszło bez pominięć, w tym 13 nowych testów parowania, niezależne dekodowanie pikseli QR w ośmiu wariantach i rzeczywiste HTTPS; debug/release, fmt/clippy workspace, repo-guard, generatory oraz PE przeszły, EXE ma 2247680 bajtów i nie zawiera przełącznika debug URI. Powiadomienia i kliknięcia pozostają w części 2/2, pełny dziennik w R7, a wizualny odbiór kompozytora Mica na liście właściciela.
  Wynik (2026-10-11): Poprawka CI części 1/2: założenie o równych metrykach cyfr nie sprawdziło się na runnerze Windows dla 785ee60. Renderer wymusza stałe odstępy; 15 testów parowania obejmuje rzeczywiste piksele dla trzech wyborów fontu i czterech DPI oraz aktualizację kontrolki i tekstu dostępności (D-153). Lokalnie wszystkie 280 testów Rust, release Ciemni, fmt/clippy, repo-guard, generatory oraz PE przeszły; EXE ma 2248192 bajty. Zakres części 2/2 pozostaje bez zmian.
  Wynik (2026-10-11): Część 2/2 i etap R6 ukończone: powiadomienia NIF_INFO z ikoną aplikacji, wszystkie tryby i zdarzenia CI-POWIAD-2, akcje folder/menu, powitanie raz oraz błędy krytyczne bez powtarzania; podsumowania korzystają z trwałych odbiorów i odrzuceń, także po anulowaniu i restarcie (D-154–D-159, mapa docs/TESTY-POWIADOMIEN.md). Wszystkie 296 testów Rust przeszły bez pominięć, w tym rzeczywiste HTTPS, kliknięcia na natywnym oknie, odtworzenie po błędzie powłoki i stabilizacja istniejącego testu zajętych portów; debug/release Ciemni, fmt/clippy workspace, repo-guard, generatory, 9 kontroli PE i 67 ramek ikon przeszły, EXE ma 2280960 bajtów. Wizualny odbiór toastów i Nie przeszkadzać pozostają na liście właściciela; instalacja i pełny dziennik należą do R7.
  Wynik (2026-10-11): Poprawka CI po części 2/2: zapomniane urządzenie otrzymuje E-S2 po ograniczonym odczycie odrzuconego JSON-a przed zamknięciem TLS; bez parsowania i Storage, do 1 MiB oraz 30 s. C1 i treść binarna pozostają odrzucane od razu (D-160/D-161; mapa docs/TESTY-PROTOKOLU.md). Regresja odtwarzała Windows 10053 przed poprawką, a teraz sprawdza Content-Length/chunked, nadmiarową treść i pauzę bez treści; istniejący test przerywania throughput nadal przechodzi. Wszystkie 299 testów Rust przeszły bez pominięć; debug/release Ciemni, fmt/clippy workspace, repo-guard, generatory, 9 kontroli PE i 67 ramek ikon poprawne, EXE 2283008 bajtów. Usunięto błędne zadanie ponownego logowania gh: dostęp działa poza sandboxem.
- **R7 · Cykl życia** (CI-ZYCIE-1 do CI-ZYCIE-8, CI-DZIENNIK-1 do CI-DZIENNIK-3).
  - **Części** (jedna sesja na część):
    1. instalacja przy pierwszym uruchomieniu, autostart, jedna instancja, aktualizacja.
    2. zamykanie (Zakończ, wylogowanie), odinstalowanie, `--version`, dziennik zdarzeń z rotacją.
  Wynik (2026-10-11): Część 1/2 ukończona: instalacja z dowolnego miejsca, autostart tylko przy pierwszej instalacji, muteks jednej instancji, dymek drugiego uruchomienia oraz aktualizacja uzgadniana z wątkiem sieciowym i czekająca na zakończenie procesu (D-162/D-163; mapa docs/TESTY-CYKLU-ZYCIA.md). Rzeczywisty EXE instaluje się i aktualizuje w izolowanym teście z zachowaniem DPAPI, powitania i ustawień; starsza wersja, aktywny odbiór i timeout nie zmieniają instalacji, a błąd uruchomienia przywraca poprzednią kopię. Wszystkie 319 testów Rust przeszło bez pominięć, debug/release Ciemni, fmt/clippy workspace, repo-guard, generatory i 9 kontroli PE przeszły; EXE ma 2349056 bajtów i 67 ramek ikon. Część 2/2 oraz pomiary R8 pozostają do wykonania.
  Wynik (2026-10-11): Część 2/2 i etap R7 ukończone: zamykanie menu i systemowe zatrzymuje HTTPS/mDNS, zachowuje konfigurację i prefiks do wznowienia; --uninstall usuwa autostart/program, metadane tylko po osobnym potwierdzeniu i pozostawia odebrane pliki, a --version wypisuje obie wersje (D-164/D-165/D-167). Dziennik logs/ciemnia.log rotuje do trzech plików po 1 MiB, zapisuje nazwy, rozmiary i kody bez tokenów, a akcja zasobnika otwiera logs (D-166; mapa docs/TESTY-CYKLU-ZYCIA.md). Wszystkie 333 testy Rust przeszły bez pominięć, w tym natywne procesy, wznowienie rzeczywistego PUT po obu zamknięciach i kontrola prywatności; debug/release Ciemni, fmt/clippy workspace, repo-guard, generatory i 9 kontroli PE przeszły, EXE ma 2373632 bajty oraz 67 ramek ikon; ręczny odbiór pozostał na liście właściciela, zasoby i wersja 0.3.0 należą do R8.
- **R8 · Zasoby i narzędzia pomiarowe** (CI-ZASOBY-1 do CI-ZASOBY-3, CI-ZASOBY-4 w zakresie pamięci, CI-ZASOBY-5).
  - Zakres po podziale zatwierdzonym przez właściciela: spoczynek, brak odpytywania, rozmiar EXE, pamięć transferu, skrypt pomiarowy i klient rzeczywistego zapisu z SHA-256. Zaimplementowane optymalizacje pozostają objęte testami regresji; nie oznaczają zaliczenia szybkości.
  - Gotowe, gdy pełny pomiar spoczynku 600 s i pamięci transferu mieści się w limitach, kontrola EXE i testy narzędzi przechodzą, a wyniki są w „Pomiarach” w STATUS.md. Szybkość i zamknięcie kategorii należą do R9 (D-181).
  Wynik (2026-10-12): R8 ukończony w podzielonym zakresie: spoczynek po transferach 600,01 s, maksymalnie 14,410 MB i CPU 0,0000% jednego rdzenia; szczyt transferu 19,837 MB, EXE 2761216 bajtów. Release, 341 testów Rust bez pominięć, fmt/clippy, repo-guard, generatory, PE i skrypty przeszły; mapa docs/TESTY-ZASOBOW.md, decyzje D-168–D-181. Próg 200 MB/s pozostaje niezaliczony i jest obowiązkowym warunkiem R9; kategoria R pozostaje otwarta.
- **R9 · Diagnostyka szybkości transferu** (CI-ZASOBY-4 w zakresie szybkości; D-072, D-168–D-187).
  - Zakres po podziale zatwierdzonym przez właściciela (D-187): diagnostyka, poprawki D-182 i D-185 z weryfikacją oraz wybór dalszej przebudowy. Sesja zapisu, zaliczenie szybkości, końcowa kontrola zasobów i zamknięcie kategorii należą do R10.
  - **Części** (jedna sesja na część):
    1. diagnostyka: przejrzyj wyniki R8 w docs/TESTY-ZASOBOW.md i lokalne logi, sprawdź metodę D-171/D-179/D-180, zapisz obciążenie CPU, wolny RAM i stan dysku przed próbą. Wykonaj jedną serię trzech świeżych UPLOAD 1 GiB oraz jeden pomiar rozdzielający TLS, SHA-256 i zapis. Zakończ część raportem w docs/TESTY-ZASOBOW.md: obserwacje, potwierdzone ograniczenie albo jawnie nierozstrzygnięta przyczyna, jeden wybrany następny krok z uzasadnieniem w dzienniku decyzji. Nie powtarzaj serii ani nie wdrażaj kolejnych optymalizacji w tej części.
    2. wybrana poprawka i weryfikacja: zrealizuj wyłącznie krok wybrany w części 1, sprawdź testy zmienionego modułu i trzy świeże transfery. Po zaliczeniu szybkości wykonaj raz pełną regresję, końcowy pomiar spoczynku 600 s i pamięci transferu; następnie zamknij kategorię R według zasad planu: changelog, wspólna wersja 0.3.0, wydanie i lista kontrolna właściciela.
  - **Kontynuacja po nieudanej D-182 (D-183):**
    - Następna sesja: jeden transfer bazowy i jeden z licznikami pełnej ścieżki release. Rozdziel czas HTTP/TLS, obsługi magazynu/sygnatury/postępu, kopiowania, oczekiwania na kolejki, zapisu/SHA-256 pracownika i granic PUT; uwzględnij nakładanie pracy wątków i narzut pomiaru. Wynik: dominujący koszt i jedna poprawka z uzasadnieniem oraz testem poprawności. Liczniki dotyczą tylko sondy, dane pozostają w local/; WPR/WPA są opcjonalnym uzupełnieniem.
    - Kolejna sesja: wdrożenie tej jednej poprawki, testy modułu i jedna seria trzech świeżych UPLOAD 1 GiB. Każda próba musi mieć strumień co najmniej 200 MB/s, zgodne długość/SHA-256 i osobny czas trwałego odbioru. Po zaliczeniu: pełna regresja, końcowe zasoby, changelog, wspólna wersja i wydanie 0.3.0; jeśli zabraknie czasu, zamknięcie ma osobną sesję.
    - Po ponownym niepowodzeniu agent przedstawia konkretny zakres, koszt i dowody dla większej przebudowy oraz wariant formalnej zmiany wymagania do decyzji właściciela. Bez rozpoczęcia następnej serii drobnych optymalizacji; próg nie jest automatycznie obniżany, R pozostaje otwarte.
  - **Budżet:** najwyżej 40 minut na sesję albo krótszy limit podany przez właściciela. Ostatnie 5 minut przeznacz na zakończenie bezpiecznego kroku, dokumentację, commit i push. Gdy wynik nadal nie przechodzi, zapisz „Przekazanie” i zakończ sesję; limit czasu nie zalicza wymagania. Nie zatrzymuj aplikacji właściciela ani nie przenoś na niego diagnostyki.
  - **Gotowe, gdy:** raporty obu części, D-183 i D-185 są w docs/TESTY-ZASOBOW.md, a dalszy zakres zatwierdził właściciel (D-187). Pierwotne kryteria szybkości i zamknięcia kategorii przeszły do R10.
  Wynik (2026-10-12): Część 1/2 ukończona: jedna seria trzech świeżych UPLOAD 1 GiB osiągnęła 218,143 / 163,084 / 164,471 MB/s, cała trwała operacja 133,953 / 126,179 / 111,002 MB/s; wszystkie długości i niezależne SHA-256 zgodne, próg szybkości niezaliczony. Jedno rozdzielenie faz dało TLS 1073,506 MB/s, SHA-256 411,534 MB/s i zapis z SHA-256 290,107 MB/s; warunki CPU/RAM/SSD i jawnie nierozstrzygnięta przyczyna są w docs/TESTY-ZASOBOW.md, jedyny następny krok to obieg buforów 1 MiB (D-182). Release, 341 testów Rust bez pominięć, fmt, repo-guard, generatory oraz kontrole PE/ikon przeszły; szczyt sondy 20,267 MB, EXE 2761216 bajtów; część 2/2, końcowe zasoby i zamknięcie R pozostają do wykonania.

  Wynik (2026-10-12): W części 2/2 wdrożono wyłącznie obieg trzech buforów 1 MiB z D-182; trzy testy ChunkOutput, 25 testów DiskStorage i pełne 343 testy Rust bez pominięć przeszły, podobnie release, fmt/clippy, repo-guard, generatory, PE i CI commita 0deccc3. Jedyna seria świeżych UPLOAD 1 GiB osiągnęła 159,973 / 169,808 / 155,000 MB/s, trwały odbiór 112,349 / 121,363 / 111,438 MB/s; długości i niezależne SHA-256 zgodne, pamięć transferu maksymalnie 20,365 MB, EXE 2775552 bajty (docs/TESTY-ZASOBOW.md). Szybkość nadal niezaliczona; bez kolejnej optymalizacji zakończono sesję z przekazaniem, część 2/2 i R9 pozostają otwarte, końcowy spoczynek oraz zamknięcie R/wydanie 0.3.0 czekają na spełnienie progu.

  Wynik (2026-10-12): Kontynuacja diagnostyczna D-183 ukończona: dokładnie jeden UPLOAD bazowy 146,763 MB/s i jeden z licznikami 146,477 MB/s, trwały odbiór 96,514 / 105,212 MB/s; oba 1 GiB i niezależne SHA-256 zgodne. Potwierdzono blokowanie przez zapis/kolejki pracownika, dwa zatrzymania zapisu po około 0,85 s stanowią 66,3% czasu zapisu; następna jedyna poprawka to wywołania zapisu po ≤64 KiB z zachowaniem buforów/SHA-256 1 MiB (D-184/D-185; raport docs/TESTY-ZASOBOW.md). Release, 343 testy Rust bez pominięć, dodatkowe trzy testy instrumentowanego ChunkOutput, fmt/clippy, repo-guard, generatory i kontrole PE/ikon przeszły; EXE 2775552 bajty, R9/R i wydanie 0.3.0 nadal otwarte.

  Wynik (2026-10-12): Kontynuacja części 2/2 według D-185 została wdrożona i zweryfikowana: zapis pracownika ≤64 KiB, pięć testów ChunkOutput i 26 testów DiskStorage, w tym błąd drugiego zapisu z rzeczywistym prefiksem i poprawnym SHA-256 po restarcie; pełne 346 testów Rust bez pominięć, release, fmt/clippy, guard, generatory i kontrole PE przeszły. Jedyna seria trzech świeżych UPLOAD 1 GiB osiągnęła 130,434 / 120,794 / 125,648 MB/s, trwały odbiór 86,551 / 88,869 / 89,773 MB/s; długości/SHA-256 zgodne, pamięć maksymalnie 20,345 MB, EXE 2775552 bajty. Próg 200 MB/s niezaliczony; R9/R i wydanie 0.3.0 pozostają otwarte, a zgodnie z D-183/D-186 docs/TESTY-ZASOBOW.md zawiera zakres i koszt większej przebudowy oraz wariant formalnej zmiany wymagania do decyzji właściciela, bez kolejnej optymalizacji w tej sesji.

  Wynik (2026-10-12): R9 zamknięty na polecenie właściciela w zakresie diagnostyki (D-187). Samodzielny pomiar 1 GiB wykazał, że zamykanie i otwieranie pliku co 8 MiB, jak przy każdym PUT, obniża zapis z SHA-256 z 288,7–346,9 do 202,1–203,6 MB/s, a samo SHA-256 osiąga 394–396 MB/s (docs/TESTY-ZASOBOW.md). Ostatnia regresja R9: 346 testów Rust bez pominięć i zielone CI 143d6f1; szybkość, końcowe zasoby i zamknięcie kategorii R przechodzą do R10.
- **R10 · Sesja zapisu, szybkość i zamknięcie Ciemni** (CI-ZASOBY-4 w zakresie szybkości, ponowna kontrola CI-ZASOBY-1 do CI-ZASOBY-5, CI-SERWER-1, CI-TEST-1 do CI-TEST-4; D-072, D-168–D-187).
  - Podstawa (D-187): na komputerze pomiarowym SHA-256 zajmuje około 2,7 s z budżetu 5,369 s na 1 GiB. Zapis z SHA-256 na jednym uchwycie nie ma zatrzymań, a ponowne otwieranie pliku na granicach PUT kosztuje około 1,4 s. Usuwamy więc ponowne otwieranie pliku i tworzenie pracownika na każdym PUT, bez rezerwacji alokacji, direct I/O i zmiany protokołu.
  - **Części** (jedna sesja na część; część 1 może zająć dwie sesje z „Przekazaniem”):
    1. sesja zapisu:
       - najpierw rozszerz `resource_transfer diagnose` o zapis z SHA-256 porcjami 1 MiB na jednym uchwycie i z ponownym otwarciem co 8 MiB. Potwierdź różnicę na tym komputerze przed zmianą kodu produkcyjnego; wynik nie zalicza CI-ZASOBY-4. Jeśli różnica się nie potwierdzi, zakończ część raportem zamiast wdrażać resztę;
       - DiskStorage utrzymuje dla aktywnego pliku sesję zapisu: zweryfikowany uchwyt append, pracownika, kontekst SHA-256 i trzy bufory 1 MiB, pomiędzy kolejnymi PUT tego samego pliku. begin_chunk przy otwartej sesji sprawdza stan i przesunięcie bez ponownego otwierania pliku;
       - koniec PUT jest barierą zamiast join: HTTP 200 dopiero po zapisaniu do systemu i policzeniu SHA-256 wszystkich bajtów tego PUT. Natychmiastowy zapis pierwszych 64 KiB i sync_all przy zatwierdzeniu bez zmian;
       - sesję zamykają, z opróżnieniem i przyjęciem SHA-256: commit przed sync_all, cancel, przerwany PUT, błąd zapisu lub sygnatury z odtworzeniem rzeczywistego prefiksu, pauza, zmiana folderu zapisu, rename, koniec połączenia, które ostatnie pisało do pliku, zamknięcie aplikacji oraz potrzeba miejsca dla trzeciego pliku. Najwyżej dwie sesje, bez timerów i odpytywania; w spoczynku nie istnieje żaden pracownik ani uchwyt;
       - pracownik zapisuje porcję 1 MiB jednym wywołaniem (cofnięcie D-185);
       - testy: kolejne PUT bez ponownego otwarcia, zwolnienie natywnego uchwytu Windows w każdym przypadku zamknięcia, limit dwóch sesji, przerwanie i wznowienie z rzeczywistym prefiksem i SHA-256, restart. Testy D-169 zmieniają znaczenie ze zwolnienia po PUT na zwolnienie przy zamknięciu sesji; pozostałych gwarancji nie osłabiamy.
    2. weryfikacja szybkości: jedna seria trzech świeżych UPLOAD 1 GiB metodą D-171/D-179/D-180, z warunkami wstępnymi poniżej. Gdy wszystkie trzy próby osiągną co najmniej 200 MB/s, przejdź do części 3. W przeciwnym razie jedyną dopuszczalną poprawką jest SHA-256 w osobnym wątku sesji, równolegle z zapisem, z tą samą barierą i limitem pamięci; potem jedna nowa seria. Po ponownym niepowodzeniu przedstaw raport do decyzji właściciela, bez dalszych optymalizacji.
    3. zamknięcie R: pełna regresja, końcowy pomiar spoczynku 600 s z historią 100 000 odbiorów, pamięć transferu, CI, changelog, wspólna wersja 0.3.0, wydanie i lista kontrolna właściciela. Po diagnozie D-190 kolejność jest następująca:
       - najpierw jedyna poprawka: wpis indeksu odbiorów najwyżej 8 B zamiast 16 B, z pełną weryfikacją SHA-256 kandydatów, testem granicy zakresu przesunięcia i zaktualizowanym testem rozmiaru indeksu;
       - potem regresja, a następnie Transfer 90 s i Idle 600 s według D-189 i warunków ważności z „Powtórzenia pomiaru” w docs/TESTY-ZASOBOW.md: konto i pulpit właściciela z ikoną, drugie uruchomienie sondy, polityka tylko bibliotek Microsoftu z listą modułów w raporcie, sprzątanie danych sondy;
       - bez innych optymalizacji. Przy ponownym przekroczeniu 15 MB przygotuj raport do decyzji właściciela. Lista „Czego nie robić” jest w docs/TESTY-ZASOBOW.md.
  - **Warunki wstępne próby (D-187):** bezpośrednio przed każdą próbą średnie obciążenie CPU wszystkich rdzeni z 10 odczytów CIM co 1 s jest poniżej 15%, wolny RAM wynosi co najmniej 2 GB i nie działają buildy ani testy. Próba rozpoczęta przy spełnionych warunkach liczy się i nie jest powtarzana. Przy niespełnionych warunkach agent nie rozpoczyna próby i ponawia odczyt najwyżej przez 10 minut; potem zapisuje „Przekazanie” i zadanie właściciela. Nie zatrzymuje aplikacji właściciela.
  - **Budżet:** najwyżej 40 minut na sesję albo krótszy limit podany przez właściciela. Ostatnie 5 minut przeznacz na zakończenie bezpiecznego kroku, dokumentację, commit i push.
  - **Gotowe, gdy:** każda z trzech kolejnych prób zapisu z SHA-256 przez pętlę zwrotną osiąga co najmniej 200 MB/s, każdy plik ma niezależnie zweryfikowane SHA-256 i długość, a osobno zapisano czas trwałego odbioru. Limity pamięci, CPU i EXE nadal obowiązują, testy i CI przechodzą, wyniki są w STATUS.md oraz docs/TESTY-ZASOBOW.md, a kategoria R została zamknięta.
  Wynik (2026-10-12): Część 1/3 ukończona: diagnose potwierdziło 348,522 MB/s na jednym uchwycie i 243,246 MB/s z otwarciem co 8 MiB, przy zgodnych niezależnych SHA-256/długościach. Wdrożono sesję zapisu, barierę po zapisie i SHA-256, porcje 1 MiB oraz wszystkie zamknięcia/limit dwóch sesji (D-187/D-188); release, 351 testów Rust bez pominięć, dodatkowe cztery testy instrumentowane, fmt/clippy, guard, generatory, PE i skrypty przeszły. Szczegóły: docs/TESTY-ZASOBOW.md; seria UPLOAD i zaliczenie szybkości pozostają w części 2/3, R i wersja 0.3.0 nadal czekają.
  Wynik (2026-10-13): Część 2/3 ukończona: jedyna seria trzech świeżych UPLOAD 1 GiB przy spełnionych warunkach D-187 osiągnęła 318,464 / 313,278 / 302,470 MB/s, zaliczając szybkość CI-ZASOBY-4; wszystkie długości i niezależne SHA-256 są zgodne, a trwały odbiór osiągnął 102,596 / 107,561 / 122,910 MB/s (docs/TESTY-ZASOBOW.md). Bez poprawki zapasowej; release, 351 testów Rust bez pominięć, fmt, guard, generatory, PE/ikony i skrypty przeszły, EXE 2780672 bajty. Końcowe zasoby, regresja/CI, zamknięcie R i wydanie 0.3.0 pozostają w części 3/3.
  Diagnoza (2026-10-13): spoczynek 16,503 MB z części 3/3 nie jest regresją kodu. Sonda R8 w tych samych warunkach ma tyle samo pamięci. Zaliczone spoczynki R8 mierzono w piaskownicy, bez ikony i bez nakładki RTSS; wszystkie pomiary trafiały na pierwsze uruchomienie świeżej kopii EXE. Ta sama sonda R10 po UPLOAD i 600 s: 14,541 MB w warunkach piaskownicy, 16,175 MB w warunkach części 3/3, 14,987 MB na pulpicie właściciela bez nakładki i bez świeżej kopii. Dalszy przebieg części 3/3 wyznacza D-190; szczegóły w docs/TESTY-ZASOBOW.md.

  Wynik (2026-10-13): Część 3/3 oraz R10/R ukończone: indeks 8 B (800 000 B przy 100 000 odbiorów), Transfer 90,007 s / 17,469 MB i Idle 600,004 s / maks. 14,246 MB / CPU 0% zaliczone według D-190/D-191. 352 testy Rust bez pominięć, 4 dodatkowe instrumentowane, Android, narzędzia oraz CI Windows/Linux przeszły; dane sondy usunięto, szczegóły w docs/TESTY-ZASOBOW.md. Wspólna wersja 0.3.0 (versionCode 300), changelog i tag v0.3.0 są opublikowane, a [workflow wydania](https://github.com/NightBossman/Klisza/actions/runs/38399024340) udostępnił zweryfikowane klisza.apk oraz ciemnia.exe jako pre-release; lista odbioru R pozostaje właścicielowi.

- **R11 · Poprawki po odbiorze 0.3.0** (CI-ZASOBNIK-3–4, DS-WINDOWS-1, uwaga właściciela z 2026-10-13).
  - Zwykły lewy klik otwiera menu; prawy klik, klawiatura i dwuklik zachowują swoje akcje.
  - „O programie Ciemnia”: tytuł okna i nagłówek z ikoną, czytelna typografia, sformatowane licencje bez surowych znaczników Markdown, przewijanie i odnośniki.
  - Gotowe, gdy regresje natywne kliknięć i treści, release Ciemni oraz repo-guard przechodzą; mapa odbioru w docs/TESTY-ZASOBNIKA.md.
  - Zamknięcie poprawki kategorii R: wspólna wersja 0.3.1, changelog i wydanie przez istniejący workflow (D-193); następny etap B1.
  - Poprawka CI po zgłoszeniu właściciela: dostarczenie F3 przy ponownym PUT odrzuconego pliku, regresja opóźnionej treści oraz zachowanie pauzy i utraty parowania (D-194). Bez zmiany istniejącego wydania.
  Wynik (2026-10-13): Kliknięcia i okno „O programie Ciemnia” poprawiono; cztery regresje treści i okna sprawdzają kompletne licencje, Unicode, pogrubienia, wszystkie zakresy odnośników oraz oba motywy przy 100/125/150/200% (D-192). 355 testów Rust, Android debug/release/test/lint, release Ciemni, fmt/clippy, guard, generatory i PE/67 ramek przeszły; EXE ma 2793984 B. Wspólna 0.3.1 została wydana (D-193), CI i workflow 38410769952 przeszły; target 11,101 GB wyczyszczono, R11 zamknięty, następny B1.
  Wynik (2026-10-13): Poprawka CI R11 odtworzyła Windows 10053 z przebiegu 38410774028 i rozszerzyła ograniczony odczyt odrzuconego PUT na wszystkie błędy begin_chunk (D-194); test sprawdza F3/C2/C3/C4/C6, oba sposoby przesyłania treści i brak zapisu, a przerwanie zachowuje C1/S2. Wszystkie 356 testów Rust, w tym 22 testy zgodności, release Ciemni, fmt/clippy, guard, generatory i 9 kontroli PE przeszły lokalnie; build EXE 2794496 B, target 5351902367 B wyczyszczono. Istniejący tag i artefakty v0.3.1 pozostają bez zmian; poprawka trafia do main, następny B1.

- **R12 · Review mapy albumów i prawy klik zasobnika** (CI-ZASOBNIK-3, CI-DANE-2, CI-ALBUMY-1–3, CI-STRAZ-3, PR-OGOLNE-8; uwaga właściciela z 2026-10-14).
  - Odtworzenie i naprawa rzeczywistego WM_RBUTTONUP, z zachowaniem klawiatury, LPM i dwukliku.
  - Weryfikacja ustaleń dostarczonego review: zapis mapy tylko po zmianie, cofanie jednego wpisu, rezerwacja folderu przed zapisem, kolizje i walidacja mapy.
  - Kontrola nazw Windows, dat, ścieżek kanonicznych i emisji zdarzeń; tylko poprawki potwierdzone kodem oraz testami.
  - Gotowe, gdy testy modułów, pełna regresja Rust, release, fmt/clippy, guard i kontrole wydania przechodzą; raport w docs/TESTY-UKLADOW.md.
  - Wspólna wersja 0.3.2 udostępnia poprawkę instalacji zgodnie z D-163; potem B1.
  Wynik (2026-10-14): R12 ukończony: WM_RBUTTONUP od razu otwiera menu, mapa albumów zapisuje się tylko po zmianie i cofa pojedynczy wpis przy błędzie, folder jest rezerwowany przed mapą, a nazwy Windows i duplikaty są sprawdzane (D-195–197, docs/TESTY-UKLADOW.md). 367 testów Rust + 4 instrumentowane, Android, release, fmt/clippy, guard, generatory i PE/67 ramek przeszły; CI 2e563bd oraz [workflow wydania 38501262788](https://github.com/NightBossman/Klisza/actions/runs/38501262788) zielone, wspólna v0.3.2 opublikowana z EXE 2805248 B i APK 1277569 B. Target 8137353484 B oraz BMP z testów usunięto; następny B1, ręczny odbiór R pozostaje właścicielowi.
  Wynik (2026-10-14): Poprawka review R12 (server/runtime.rs, D-198): anulowanie parowania po zgłoszonej awarii nasłuchu nie zwraca już E-X1, a parowanie bez nasłuchu zwraca E-X1 zamiast paniki wątku sieciowego; oba przypadki odtworzyły nowe testy przed poprawką. Obsługa poleceń jest osobną funkcją, CI uruchamia z test-faults cały tests/server.rs, a README opisuje wydanie 0.3.2. 369 testów Rust, release Ciemni, fmt/clippy i repo-guard przeszły lokalnie; wersja i protokół bez zmian, następny B1.

- **R13 · Kliknięcia zasobnika dostarczane przez Eksplorator** (CI-ZASOBNIK-3; uwaga właściciela z 2026-10-14).
  - Odtworzenie zgłoszenia na rzeczywistej drodze dostarczenia przez Eksplorator i w prawdziwej pętli komunikatów, nie przez SendMessageW z tego samego wątku.
  - PPM i klawiatura od razu otwierają menu, LPM po terminie dwukliku, dwuklik otwiera folder; zamknięcie menu nie otwiera go ponownie.
  - Gotowe, gdy regresja z SendNotifyMessageW i pętlą GetMessageW odtwarza błąd przed poprawką i przechodzi po niej, a pełne testy Rust, release Ciemni, fmt/clippy i repo-guard przechodzą. Wspólna wersja 0.3.3 (D-163, D-199).
  Wynik (2026-10-14): R13 ukończony: Eksplorator dostarcza zdarzenia ikony przez SendNotifyMessage, po którym GetMessageW nie zwraca, więc PPM, klawiatura i dwuklik czekały na niezwiązany komunikat; regresje R11/R12 omijały pętlę. Zapisana akcja budzi teraz pętlę, a zamknięte menu nie otwiera się ponownie (D-199, docs/TESTY-ZASOBNIKA.md). Prawdziwa pętla Runtime z dostarczaniem jak w Eksploratorze: przed poprawką PPM i klawiatura bez menu, po niej 6–27 ms; LPM 502 ms. 371 testów Rust, release Ciemni (2801664 B), fmt/clippy, repo-guard, generatory, 22 reguły wydania i 9 kontroli PE/67 ramek przeszły; wspólna wersja 0.3.3 przygotowana, bez publikacji wydania. Następny B1.

  Wynik (2026-10-14): Na polecenie właściciela opublikowano [v0.3.3](https://github.com/NightBossman/Klisza/releases/tag/v0.3.3) z tagu na fc279ce, sprawdzonego przez CI 38527996853; [workflow wydania 38556328446](https://github.com/NightBossman/Klisza/actions/runs/38556328446) zakończył wszystkie kontrole Androida, Rust na Windows i Linuksie oraz publikację sukcesem. Potwierdzono gotowe pliki ciemnia.exe (2805760 B) i podpisany klisza.apk (1277569 B); README oraz STATUS wskazują wydaną wersję, Przekazanie wyczyszczono. Ręczny odbiór R pozostaje właścicielowi, następny etap B1; target ma 25882711 B, sesja pozostawiła tylko małe raporty i dziennik publikacji w local/.

<a name="odbior-r"></a>

**Lista kontrolna właściciela (R):**
- [ ] Uruchomienie `ciemnia.exe` z folderu Pobrane: ikona w zasobniku i powiadomienie powitalne.
- [ ] Okno zapory Windows: zezwól w sieciach prywatnych.
- [ ] Menu ma wszystkie pozycje z CI-ZASOBNIK-4, a zmiana folderu zapisu działa.
- [ ] „Otwórz folder odebranych” otwiera tylko folder w Eksploratorze; Ciemnia nie otwiera ani nie uruchamia odebranych plików (CI-STRAZ-5).
- [ ] Przełączenie motywu Windows zmienia wariant ikony.
- [ ] Restart Eksploratora w Menedżerze zadań: ikona wraca.
- [ ] Ponowne uruchomienie pliku pokazuje dymek „Ciemnia już działa”.
- [ ] Aktualizacja w bezczynności zachowuje parowanie i ustawienia, podczas odbierania odmawia, a starsza wersja nie zmienia instalacji; szczegóły w docs/TESTY-CYKLU-ZYCIA.md.
- [ ] Po restarcie komputera Ciemnia startuje sama.
- [ ] Po uśpieniu i wybudzeniu PC oraz odłączeniu/podłączeniu sieci odbieranie ponownie działa; wyłączone odbieranie pozostaje wyłączone (CI-ZYCIE-7).
- [ ] Okno parowania wygląda czytelnie w obu motywach i przy zmianie DPI (Mica na Windows 11 22H2+, kod QR, odliczanie); Anuluj, Escape i Tab działają. Szczegóły: docs/TESTY-PAROWANIA.md.
- [ ] Po poprawce R13 (0.3.3) prawy klik i klawiatura (Enter, Shift+F10) od razu otwierają menu, lewy po terminie dwukliku, dwuklik otwiera folder, a zamknięte menu nie otwiera się ponownie; „O programie Ciemnia” ma tytuł, ikony, czytelne licencje i odnośniki, także po zmianie motywu/DPI. Kopiowanie, przewijanie i Escape działają.

---

## B · Indeks

- **B1 · Dane demonstracyjne.**
  - `tools/demo-media` (KL-TEST-4).
  - Syntetyczne źródło danych do testów i do wariantu `benchmark`.
  - Gotowe, gdy generator tworzy zestaw z wszystkimi wzorcami nazw z KL-DANE-1 i folderem udającym pamięć podręczną gry.
  Wynik (2026-10-14): Generator tworzy 87 dekodowalnych plików w 7 formatach, manifest metadanych, wszystkie wzorce nazw i 64 obrazy pamięci podręcznej gry. Syntetyczne źródło 10 000 prywatnych plików/URI jest przygotowywane w wariantach benchmark; zwykły release nie zawiera jego kodu ani danych (D-200/D-201). Przeszły 374 testy Rust, 8 JVM (4 nowe), buildy debug/release/obu benchmark, lint, granice modułów, fmt/clippy, guard, generatory i niezależne dekodowanie wszystkich 87 plików; instrumentacja zbudowana, ale instalację zatrzymało MIUI (INSTALL_FAILED_USER_RESTRICTED, D-022).
  Uzupełnienie wyniku (2026-10-14): Właściciel potwierdził włączone opcje MIUI. Instalacja przez adb --no-streaming działa, a wszystkie 4 testy instrumentacyjne przeszły przez tools/test-android-device.ps1; sprawdzono 10 000 prywatnych plików/URI i dekodowanie 66 wzorców. Poprawiono porównanie kanonicznych ścieżek w teście i dopełnienie AAC w filmie, zachowując dokładną asercję 2000 ms (D-202); brak dalszego zadania właściciela dotyczącego USB.
- **B2 · Model danych** (KL-INDEKS-1): encje Room, migracje od wersji 1, ustawienia w DataStore.
  Wynik (2026-10-15): Room 1 obejmuje 14 tabel z KL-INDEKS-1, stałe ID, ścisłe konflikty i eksport schematu jako początek przyszłych migracji; nieobsługiwana wersja nie kasuje danych. DataStore zapisuje atomowo 23 pola, z wartościami domyślnymi KL-USTAWIENIA-1, a aplikacja ma wspólne leniwe zależności (D-203–205). Przeszły buildy debug/release/obu benchmark, 14 testów telefonu (10 nowych), 8 JVM, 374 Rust, lint, granice modułów, fmt, guard i generatory; docs/TESTY-INDEKSU.md, dane syntetyczne i katalogi tymczasowe posprzątane.
- **B3 · Pierwsze uruchomienie** (KL-START-1 kroki 1–6 i 8, KL-START-2 do KL-START-5, D-023, DS-EKRANY-8).
  Wynik (2026-10-15): Prowadzony start i ponowne sprawdzenie z Ustawień obsługują pełny dostęp do zdjęć/filmów, opcjonalne dostępy, bezpośrednie/zapasowe panele i jawne trwałe potwierdzenia MIUI; stan wznawia się, a odebrany dostęp ponownie blokuje wejście; powiadomienia/kamera pozostają żądane w kontekście, a od API 34 dostęp tylko do wybranych zdjęć jest rozróżniany od pełnego (D-206/D-208). Przeszły 22 testy telefonu (8 nowych), 11 JVM, 374 Rust, wszystkie warianty Androida, release Ciemni, lint, granice, fmt, guard i generatory oraz rzeczywisty dialog odmowy i pięć paneli na POCO; docs/TESTY-PIERWSZEGO-URUCHOMIENIA.md. Według D-207 B4 podłączy rzeczywisty postęp/liczbę indeksowania do Gotowe, B5 doda foldery, a banery dostępu trafią do etapów udostępniających odpowiednie funkcje; dane testowe posprzątano, target >5 GB wyczyszczono.
- **B4 · Synchronizacja** (KL-INDEKS-2 do KL-INDEKS-4).
  - Gotowe, gdy test instrumentacyjny pokazuje, że dodanie, usunięcie i przeniesienie pliku w MediaStore odświeża indeks przyrostowo, bez pełnego skanu.
  Wynik (2026-10-15): Pierwszy odczyt publikuje porcje Room z postępem, a kolejne synchronizacje pobierają przyrostowe metadane, scalają zdarzenia przez 300 ms i wykrywają braki przez porównanie samych ID; rzeczywiste Gotowe, liczniki/okładki i izolowany indeks benchmark są podłączone (D-209/D-210, docs/TESTY-SYNCHRONIZACJI.md). Przeszły 33 testy telefonu (11 nowych, w tym rzeczywiste dodanie/przeniesienie/usunięcie bez drugiego pełnego odczytu), 11 JVM, 374 Rust, debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory; dane demonstracyjne posprzątano, target 4,36 GB. Widoczna siatka i arkusze skorzystają ze sprawdzonych strumieni danych w C/E, a B5 doda klasy folderów i ich wybór.
- **B5 · Albumy i klasy folderów** (KL-ALBUM-1 do KL-ALBUM-4, D-032) oraz krok „Które foldery są twoje?” (D-107).
  Wynik (2026-10-16): FolderPolicy rozpoznaje cztery klasy i reguły D-032, schemat 2 zachowuje dane przez migrację 1→2, a AlbumRepository utrzymuje ID, retencję 90 dni i atomowe oznaczanie/cofnięcie oraz zmianę ścieżki; opcjonalny krok przed Gotowe i ekran Ustawień mają siatkę okładek, ostrzeżenie i menu cofnięcia (D-211–D-213, docs/TESTY-ALBUMOW.md). Przeszły 47 testów telefonu (14 nowych), dodatkowe 9 testów ekranu po poprawce stanu błędu, 16 JVM, 374 Rust, debug/release/oba benchmark, lint, granice, release Ciemni, fmt, guard i generatory. Bez potwierdzonego dostępu do katalogu retencja może zacząć się później; po wygaśnięciu pozostaje minimalna tożsamość dla relacji, operacje plikowe/pełne menu należą do E/F, dane demonstracyjne posprzątano, target 4,37 GB.
- **B6 · Wzbogacanie** (KL-INDEKS-5, KL-INDEKS-6, KL-DANE-1 do KL-DANE-5).
  - **Części** (jedna sesja na część):
    1. polityka dat, parsery nazw i podejrzane daty, z testami z KL-TEST-1.
    2. rzeczywisty format, wymiary z nagłówka, źródło z nazwą i ikoną w pamięci podręcznej, ThumbHash.
    3. kolejka wzbogacania z priorytetami, praca w tle przez WorkManager, nadrabianie przy otwarciu.
  - Gotowe, gdy testy jednostkowe z KL-TEST-1 dla polityki dat i parserów przechodzą, w tym przypadek z prawdziwą nazwą pliku.
  Wynik (2026-10-16): Ukończono część 1/3: DatePolicy, ścisłe parsery nazw i surowych pól EXIF, podejrzane daty, lokalne południe bez znanej godziny, milisekundy zrzutów i oba wystąpienia godziny 25.10.2026; synchronizacja i migracja 1→2→3 przeliczają daty bez ponownego skanu, zachowując własne metadane (D-214/D-215, docs/TESTY-DAT.md). Przeszły 35 testów JVM (19 nowych), 51 telefonu (4 nowe), 374 Rust, debug/release/oba benchmark, lint, granice, release Ciemni, fmt/clippy, guard i generatory; regresja ujawniła i naprawiła mały błąd timera starego testu anulowania folderu Windows (D-216). Dane syntetyczne i katalogi tymczasowe posprzątano, target >5 GB wyczyszczono do 25882711 B po guardzie; odczyt EXIF z plików/kolejka pozostają w części 3/3, a wzorzec Screenrecorder czeka na opcjonalną prawdziwą nazwę.

  Wynik (2026-10-16): Ukończono część 2/3: sygnatury wszystkich rodzin PROTOCOL 8, wymiary i orientacja obrazów/filmów, referencyjny ThumbHash, trwałe nazwy/ikony źródeł oraz transakcyjny zapis dla tej samej wersji pliku, bez zmiany schematu 3 (D-217–219, docs/TESTY-METADANYCH.md). Przeszły 44 testy JVM (9 nowych), 62 telefonu (11 nowych), 374 Rust, debug/release/oba benchmark, lint, granice modułów, release Ciemni, fmt/clippy, guard, generatory i PE; 23 testy strażnika powtórzono po przeniesieniu izolowanego katalogu poza nadrzędny Git/Cargo, bez zmian testów. Dane demonstracyjne i własne katalogi tymczasowe posprzątano, target 4639149858 B (<5 GB); fizyczny odczyt dat EXIF, kolejka i WorkManager pozostają w części 3/3, a prezentacja podglądów oraz metadanych w C3/D3.

  Wynik (2026-10-16): Ukończono część 3/3 i kategorię B: oryginalny EXIF z pliku, atomowy znacznik ukończenia, kolejka widoczne → najnowsze → pozostałe, dwie drogi WorkManagera realizujące OR zasilania i nadrabianie w STARTED, z izolowanym benchmarkiem (D-220–222, docs/TESTY-WZBOGACANIA.md). Przeszły 44 testy JVM, 80 telefonu (18 nowych), 374 Rust, wszystkie warianty/buildy, lint, granice, fmt/clippy, guard, generatory, podpis/profil/R8 APK, PE i 22 testy wydań; podstawowe metadane są gotowe, a obliczenia Sprzątacza pozostają w H1 i prezentacja w C3/D3. Wersja wspólna 0.4.0 (kod 400), changelog i lista odbioru B są zaktualizowane; dane demonstracyjne oraz katalog tymczasowy posprzątano, target >5 GB wyczyszczono do 25886785 B po guardzie.

<a name="odbior-b"></a>

**Lista kontrolna właściciela (B):**
- [ ] Pierwsze uruchomienie przeprowadza przez wszystkie uprawnienia, a przyciski MIUI otwierają właściwe ekrany.
- [ ] Krok „Które foldery są twoje?” pokazuje albumy z Galerii MIUI.
- [ ] Ekran „Gotowe” podaje liczbę elementów zbliżoną do tej z Galerii MIUI.

---

## C · Przeglądanie

- **C1 · System projektowy.**
  - Motywy z przełącznikiem (DS-MOTYW-*, D-108), kolory, typografia, kształty (sekcje 3–5 DESIGN.md).
  - Ikony z `lucide-gen`, pomocnik haptyki (DS sekcja 9).
  - Formatowanie polskiego tekstu (DS-TYPO-4).
  - Test kontrastu (DS-DOSTEP-1).
  Wynik (2026-10-16): Pełne palety Papier/Ciemnia, Instrument Sans z osiami i tnum, kształty/morfowanie, odstępy, haptyka i polskie formatowanie są wspólne; Ustawienia → Wygląd zapisują motyw i kolory z tapety, z natychmiastową zmianą palety oraz pasków systemowych. Przeszło 55 testów JVM (11 nowych), 89 telefonu (9 nowych), 374 Rust oraz wszystkie buildy Androida, lint/granice, release Ciemni, fmt/clippy, guard, generatory, podpis/font/profil APK, PE i kontrole wydań; podglądy obu motywów i tekstu 200% obejrzano, release zainstalowano, a dane testowe posprzątano. D-223/D-224 i docs/TESTY-SYSTEMU-PROJEKTOWEGO.md opisują pokrycie i odbiór; wersja pozostaje 0.4.0, kolejny C2.
- **C2 · Nawigacja** (KL-NAWIGACJA-1, KL-NAWIGACJA-2, DS-EKRANY-1). Wskaźnik Ciemni w stanie „niesparowana” do czasu kategorii T.
  Wynik (2026-10-16): Wspólny stan nawigacji zachowuje zakładkę i kolejność wstecz; pager Zdjęcia/Albumy, segmenty, przewijany pasek, menu z gotowymi Ustawieniami i informacja o niesparowanej Ciemni działają na telefonie, także przy tekście 200% i wyłączonych animacjach. Przeszło 55 testów JVM, 99 telefonu (10 nowych), 374 Rust, wszystkie buildy Androida, lint/granice, release Ciemni, fmt/clippy, guard, generatory, podpis/profil APK, PE i 22 kontrole wydań; release zainstalowano, podglądy obejrzano, a dane testowe i target >5 GB posprzątano. D-225/D-226 i docs/TESTY-NAWIGACJI.md opisują granice C3/C5/E1/G1/H2/T oraz odbiór; wersja pozostaje 0.4.0, kolejny C3 · część 1/3.
- **C3 · Siatka i miniatury** (KL-SIATKA-1, KL-SIATKA-2, KL-SIATKA-4, D-033, D-037).
  - **Części** (jedna sesja na część):
    1. siatka 4 kolumn na danych z indeksu, ładowanie miniatur (dwie pamięci podręczne, bitmapy sprzętowe, rozmiar według gęstości), anulowanie poza ekranem.
    2. gęstości 4/8/12 i szczypanie z punktem zaczepienia pod palcami, animacja przeskoku, zapamiętanie ustawienia.
    3. ThumbHash jako zastępnik, wstępne ładowanie w kierunku przewijania, wstrzymanie przy szybkim przewijaniu z progiem z pomiaru.
  Wynik (2026-10-17): Ukończono część 1/3: czterokolumnowa siatka z lekkiej projekcji Room bez czekania na synchronizację, sprzętowe miniatury z RAM/dyskiem LRU, wersjonowany klucz i anulowanie według rzeczywistego viewportu, zakładki i RESUMED; widoczne ID zasilają B6. Przeszły 58 testów JVM, 114 telefonu (15 nowych), debug/release/oba warianty benchmark, lint, granice modułów i repo-guard; oba motywy przy tekście 200% obejrzano, release zainstalowano, dane demonstracyjne posprzątano, target 4605671380 B (<5 GB). D-227–229 i docs/TESTY-SIATKI.md opisują adapter systemowy zamiast Coil, pokrycie i zakres regresji; wersja pozostaje 0.4.0, a gest/gęstości oraz ThumbHash/prefetch pozostają w częściach 2/3 i 3/3.
  Wynik (2026-10-17): Ukończono część 2/3: wspólne gęstości 4/8/12 w gestach i Wyglądzie, punkt zaczepienia w obu osiach, animacja na istniejących miniaturach i trwały zapis. Przeszły 61 testów JVM, 124 telefonu (10 nowych), debug/release/oba warianty benchmark, lint, granice modułów i repo-guard; sześć podglądów przy tekście 200% obejrzano, release zainstalowano i uruchomiono, dane demonstracyjne posprzątano. D-230/D-231 i docs/TESTY-SIATKI.md opisują geometrię oraz pokrycie; wersja 0.4.0, ThumbHash/prefetch/próg szybkości pozostają w części 3/3.
  Wynik (2026-10-18): Ukończono część 3/3 i cały C3: ThumbHash z indeksu, trzy rzędy wyprzedzenia z pierwszeństwem widocznych i pauza przy 6/6/4 rzędach/s, dobrana z pomiaru release na POCO (D-232/D-233, docs/TESTY-SIATKI.md). Przeszły 66 testów JVM i 130 telefonu, wszystkie buildy Androida, lint/granice oraz repo-guard; podpisany release zainstalowano, dwa podglądy obu motywów przy 200% obejrzano, dane testowe posprzątano. Wersja pozostaje 0.4.0, pełna ocena płynności należy do C7; kolejny C4 · część 1/2.
- **C4 · Wstęga Zdjęcia** (KL-ZDJECIA-1 do KL-ZDJECIA-7, D-105, DS-EKRANY-2, DS-EKRANY-11).
  - **Części** (jedna sesja na część):
    1. nagłówki dni i miesięcy według gęstości, polskie formy miesięcy z testem, grupa „Bez daty”.
    2. szybkie przewijanie z dymkiem i znacznikami lat, stany puste.
  - Gotowe, gdy test form miesięcy (KL-ZDJECIA-3) przechodzi.
  Wynik (2026-10-18): Ukończono część 1/2: lokalne nagłówki dni 4 / miesięcy 8/12, polskie formy wszystkich 12 miesięcy i Bez daty, grupy od lewej oraz mapowanie widoczności/prefetch; szczypanie utrzymuje ID i pion, z jawnym odstępstwem poziomym D-235 wobec początku grupy z D-105. Przeszły 73 testy JVM, pełne 140 telefonu i dodatkowe 10 C4 po zaostrzeniu testu zmiany gęstości poza siatką, debug/release/oba benchmark, lint/granice oraz repo-guard; sześć podglądów obu motywów przy 200% obejrzano, podpisany release zainstalowano i dane testowe usunięto. D-234/D-235 i docs/TESTY-WSTEGI.md opisują pokrycie oraz odbiór; wersja pozostaje 0.4.0, cały C4 pozostaje otwarty do części 2/2.
  Wynik (2026-10-19): Pierwotny przebieg części 2/2 objął uchwyt z dymkiem daty/Bez daty, lata przy 12 kolumnach, stany puste/dostępu/błędu oraz pasek indeksowania z napływem Room; D-236/D-237 i docs/TESTY-WSTEGI.md opisują zakres. Przeszło 78 testów JVM i pełne 152 telefonu, debug/release/oba warianty benchmark, lint/granice i repo-guard; obejrzano 14 podglądów 200%, podpisany release zainstalowano, dane testowe posprzątano. Po zgłoszeniu właściciela cofnięto ocenę ukończenia: test jednego ruchu nie wykrywał urwania gestu przy aktualizacji indeksu, wydajność nie była potwierdzona.
  Wynik (2026-10-19): Poprawka po odbiorze odtwarza i usuwa zerwanie gestu przy aktualizacji generacji/ThumbHash (D-238); D-239 usuwa wymuszony pomiar siatki i powtarzane formatowanie, a ten sam ciągły dotyk, 67 testów modelu i 5 uchwytu oraz buildy debug/release/benchmarkRelease, lint/granice i guard przechodzą. Dwa rzeczywiste gesty release na POCO po 3,5 s dochodzą do obu końców toru; gfxinfo poprawił się z 82,46% do 4,34% jank (P95 81 → 32 ms), zwykłe przesunięcia z 6,01% do 0,34% (P95 31 → 10 ms), docs/TESTY-WSTEGI.md. Poprawka 0.4.0 zainstalowana, dane posprzątane; D-034 nadal niezaliczone i wygląd bez poprawy, więc C4 pozostaje otwarty przed C5.
  Wynik (2026-10-19): Ukończono część 2/2 i cały C4. D-240–242 dopracowały uchwyt, odczyty i geometrię. D-243 rysuje kafelek jednym węzłem ze slotem obrazu i pulami ponownego użycia, a D-244 ogranicza aktualizacje Room przy wzbogacaniu do 2/s. Macrobenchmark na POCO (60 Hz): zwykłe przewijanie P95 CPU 13,38 → 7,29 ms i 0,00% spóźnionych klatek; uchwyt P95 CPU 31,55 → 16,85 ms, spóźnione klatki 80,04 → 9,36%. Przeszło 80 testów JVM, pełne 153 telefonu, wszystkie buildy Androida, lint/granice i repo-guard. Release zainstalowano, dane testowe posprzątano. D-034 (CPU >8,3 ms: uchwyt 85,35%, przewijanie 3,83%) przechodzi do C7 według D-245; docs/TESTY-WSTEGI.md. Kolejny C5.
  Wynik (2026-11-01): Końcowa seria Macrobenchmark na 105bc3d, zmierzona zaraz po bazie e625cee: zwykłe przewijanie P95 CPU 12,38 → 6,66 ms, CPU >8,3 ms 22,55 → 0,94%, spóźnione 1,61 → 0,12%; uchwyt P95 CPU 27,26 → 13,95 ms, spóźnione 70,06 → 3,25%, CPU >8,3 ms 78,12 → 68,08%. CI dla 105bc3d przeszło we wszystkich czterech zadaniach. D-034 nadal w C7.
- **C5 · Znaczki i zaznaczanie** (KL-SIATKA-3, KL-SIATKA-5, KL-SIATKA-6, DS-EKRANY-3, DS-EKRANY-4).
  Wynik (2026-11-05): Znaczki 4/8/12, typy specjalne, Oszczędne znaczki i pełne opisy kafelków działają z migracją do schematu 4. Zaznaczanie obejmuje przytrzymanie, odwracalny zakres, autoprzewijanie obu krawędzi, nagłówki dnia/miesiąca/Bez daty, licznik, Gotowe i wstecz; akcje dochodzą zgodnie z D-247 w D3/D4/E/F/T. Przeszło 87 testów JVM, pełne 164 telefonu i osiem po końcowej korekcie wyglądu, wszystkie buildy Androida, lint/granice, guard oraz kontrola Lucide; obejrzano 12 podglądów 200%, podpisany release zainstalowano i posprzątano dane. D-246/D-247 i docs/TESTY-ZNACZKOW-I-ZAZNACZANIA.md; wersja pozostaje 0.4.0, kolejny C6.
- **C6 · Sortowanie** (D-039, KL-ZDJECIA-6), z sortowaniem naturalnym i polską kolacją.
  Wynik (2026-11-06): Ukończono pięć kluczy w obu kierunkach, naturalne liczby i polską kolację, wspólny trwały wybór Sortuj/Domyślne sortowanie oraz płaską siatkę i dymki wartości poza datą (D-248/D-249). Przeszły 93 testy JVM, pełne 170 telefonu, wszystkie buildy Androida, lint/granice, repo-guard i Lucide; obejrzano 10 podglądów obu motywów przy 200%, poprawiono długą nazwę w dymku i test pierwszej emisji (D-250), podpisany release zainstalowano i posprzątano dane. Wersja pozostaje 0.4.0, docs/TESTY-SORTOWANIA.md; kolejny C7, wnętrze albumu użyje zapisanych ustawień w E1.
- **C7 · Wydajność siatki** (KL-WYDAJNOSC-1 do KL-WYDAJNOSC-5): Baseline Profiles, moduł benchmarków, pomiary na urządzeniu referencyjnym.
  - **Części** (jedna sesja na część, D-251):
    1. wiarygodny koniec startu siatki, JankStats, scenariusze 4/12 kolumn i szczypania, profile oraz pierwsza seria na 10 000 elementów syntetycznych.
    2. pomiar prawdziwej galerii tylko do odczytu, 120 Hz, poprawki wynikające z pomiarów, końcowe wyniki/odstępstwa D-034 i zamknięcie kategorii C.
  - Gotowe, gdy wyniki są w „Pomiarach” w `STATUS.md`, a cele są spełnione albo zapisane jako odstępstwo ze zmierzoną wartością.
  Wynik (2026-11-16): Ukończono część 1/2 (D-251–258): gotowość siatki wyznacza TTFD, JankStats jest tylko w wariantach wewnętrznych, wspólne scenariusze 4/12 i szczypania mają profile gestów/startu (22437/20094 reguły). Przeszły 95 JVM, 171 testów telefonu, wszystkie buildy Androida, lint/granice, guard i Lucide. Po korekcie procedury MIUI wykonano 7 Macrobenchmark po 3 powtórzenia bez reinstalacji; ręczne speed-profile/verify opisano z ograniczeniami w docs/TESTY-WYDAJNOSCI-SIATKI.md. Przy 60 Hz mediana TTFD z profilem 627,97 ms; P95 CPU przewijania 4/12: 23,18/32,16 ms, uchwytu 34,32/131,49 ms, szczypania 45,60 ms. Cele nie są spełnione; D-034, 120 Hz, prawdziwa galeria i poprawki pozostają w części 2/2. Zwykły release zainstalowano w osobno uzgodnionym momencie, dane posprzątano. Wersja 0.4.0, kategoria C otwarta.
  Wynik (2026-11-19): Ukończono C7 i kategorię C w wersji 0.5.0. D-259/D-260 zabezpieczyły odczyt dużego indeksu i zmniejszyły koszt zwykłego kafelka oraz pauzy kolejki. Pomiary syntetyczne i prawdziwej galerii przy 60/120 Hz wykazały odstępstwo D-262 od progów startu i klatek, a 4-kolumnowy pomiar uchwytu wymaga stabilniejszego odczytu położenia. Przeszły 95 testów JVM, 172 telefonu i 374 Rust, buildy Androida/Ciemni, lint, granice modułów i repo-guard. Wyniki, wyjątki i procedury są w docs/TESTY-WYDAJNOSCI-SIATKI.md.

<a name="odbior-c"></a>

**Lista kontrolna właściciela (C):**
- [ ] Wstęga przewija się płynnie, także przy szarpnięciu przez kilka lat zdjęć.
- [ ] Szczypanie przełącza 4, 8 i 12 kolumn bez gubienia miejsca.
- [ ] Nagłówki dni i miesięcy mają poprawną polszczyznę.
- [ ] Motyw jasny, ciemny i systemowy działa.
- [ ] Znaczki są czytelne na jasnych zdjęciach.
- [ ] Zaznaczanie przeciąganiem działa z haptyką.

---

## D · Podgląd

- **D1 · Przeglądarka** (KL-PRZEGLADARKA-1 do KL-PRZEGLADARKA-4, KL-PRZEGLADARKA-6, KL-PRZEGLADARKA-7, DS-EKRANY-6). „Wyślij do Ciemni” pojawia się dopiero w kategorii T.
  - **Części** (jedna sesja na część):
    1. przesuwanie między elementami, stan z interfejsem i immersyjny, nagłówek z datą i źródłem, dolny pasek.
    2. przejście współdzielonego elementu z kafelka i zamykanie przeciągnięciem w dół.
    3. zoom z sub-samplingiem, animowane GIF i WebP, zdjęcia ruchome.
  Wynik (2026-11-20): Ukończono część 1/3 (D-263–265). Przeglądarka otwiera element z miniatury, przesuwa w kolejności siatki, wstępnie ładuje sąsiadów, pokazuje datę i źródło oraz zapamiętuje wybór stanu startowego. Dolny pasek ma akcję ukrycia interfejsu. Przeszło 97 testów JVM, 175 testów na POCO i 13 testów zakresu po naprawieniu przytrzymania. Buildy Androida, lint, granice modułów, repo-guard i Lucide przeszły, a podpisany release jest gotowy do odbioru.
  Wynik (2026-11-20): W części 2/3 Przeglądarka otwiera się od miniatury i wraca do kafelka bieżącej strony (D-266). Krótki gest w dół wraca na środek, a długi zamyka podgląd także przy skali animacji 0 (D-267). Przeszło 97 testów JVM, 177 na POCO i wszystkie kontrole Androida oraz repozytorium, a podpisany APK release jest gotowy do odbioru.
  Wynik (2026-11-21): Ukończono D1 w części 3/3. Przeglądarka powiększa zdjęcia podwójnym tapnięciem i szczypaniem, dekoduje fragmenty dużych zdjęć, zapętla GIF i animowany WebP oraz odtwarza osadzone wideo po przytrzymaniu zdjęcia ruchomego (D-270–272). Przeszło 99 testów JVM, 181 na POCO i 13 powtórzonych po korekcie warstwy odtwarzania, w tym próba JPEG 51,2 MP z obrotem EXIF. Buildy, lint, granice modułów, repo-guard i Lucide przeszły, podpisany APK release jest gotowy do odbioru, a pakiety i dane testowe usunięto z POCO.
- **D2 · Wideo** (KL-WIDEO-1 do KL-WIDEO-4, D-042).
  - **Części** (jedna sesja na część):
    1. odtwarzacz: przycisk odtwarzania, ikonka dźwięku w trzech stanach, zapętlanie, prędkość, pamięć pozycji.
    2. pasek klatek: generowanie i pamięć podręczna, przeciąganie znacznika z dokładną klatką i haptyką.
  Wynik (2026-11-21): W ukończonej części 1/2 Przeglądarka odtwarza film po naciśnięciu Odtwórz, pokazuje trzy stany dźwięku, pamięta globalne wyciszenie, zmienia prędkość, zapętla filmy do 30 s i zapisuje pozycję dłuższych filmów (D-274–275). Przeszło 101 testów JVM, 182/184 na POCO w pełnej serii i komplet 9 testów indeksu po korekcie dwóch starszych prób migracji. Buildy Androida, lint, granice modułów, repo-guard i Lucide przeszły, a podpisany APK release jest gotowy do odbioru.
  Wynik (2026-11-21): W ukończonej części 2/2 Pasek klatek zapamiętuje 15 próbek z klatek kluczowych, a tapnięcie, przeciągnięcie i akcja czytnika zmieniają pozycję na pauzie, z dokładną klatką po puszczeniu i haptyką na pełnych sekundach (D-276–277). Przeszło 101 testów JVM, 187 na POCO i 14 dodatkowych prób zakresu, buildy Androida, lint, granice modułów, repo-guard, Lucide oraz 6 zadań CI (najdłuższe 6:30). Podpisany APK release jest gotowy do odbioru, a pakiety i dane testowe usunięto z POCO.
- **D3 · Opcje** (KL-PRZEGLADARKA-5, KL-PRZEGLADARKA-8): szczegóły, tapeta, udostępnij, otwórz za pomocą. Zmiana nazwy i okładka albumu dochodzą w E3.
  Wynik (2026-11-22): Opcje otwierają systemowe kadrowanie tapety dla zdjęcia, Udostępnij, Otwórz za pomocą i Szczegóły bieżącego elementu, które łączą indeks z metadanymi pliku i oznaczają rozbieżności dat (D-278–279). Przed korektą pobierania tekstu komunikatu przeszło 190 testów na POCO i 17 dodatkowych prób zakresu. Po korekcie przeszły 103 testy JVM, buildy debug, release i benchmark, lint, granice modułów, repo-guard, Lucide oraz 6 zadań CI, z najdłuższym czasem 5:09.
- **D4 · Ulubione:** znacznik w przeglądarce i w zaznaczeniu, z haptyką (DS sekcja 9).
  Wynik (2026-11-22): Ulubione przełączają się w Przeglądarce i w trybie zaznaczania, aktualizują znaczki w siatce i dają haptykę po zapisaniu zmiany (D-280). Przeszło 27 testów zakresu i wszystkie 193 testy na POCO, w tym 172 przed limitem 5 minut i pozostałe 21 w osobnej serii na tych samych APK. Przeszły też 103 testy JVM, buildy debug, release i benchmark, lint, granice modułów, repo-guard, Lucide oraz CI 6/6 z najdłuższym zadaniem 7:30.
- **D5 · Wejścia z zewnątrz:** `ACTION_VIEW` (KL-NAWIGACJA-3, D-024).
  Wynik (2026-11-22): Klisza otwiera zdjęcie lub film w Przeglądarce, z sąsiadami z albumu dla elementu rozpoznanego w indeksie i osobno dla pozostałych (D-281). Na POCO przeszło 196 testów oraz dodatkowa seria 21 testów zakresu, a uruchomienie filmu przez ACTION_VIEW z ADB potwierdziło podgląd i Wstecz. Przeszło też 106 testów JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i 6 zadań CI, z najdłuższym czasem 5:29, a podpisany APK release jest gotowy do odbioru.
- **D6 · Znak wodny** (KL-ZNAK-1 do KL-ZNAK-5, D-045).
  - Gotowe, gdy test potwierdza, że kopia ma EXIF z orientacją „normalna” i datą oryginału.
  Wynik (2026-11-22): Znak wodny ma podgląd na żywo i zapisuje presety, a z zaznaczenia tworzy kopie z postępem, przerwaniem i komunikatem o pominiętych filmach (D-282–283). Na POCO przeszło 202 testy i dodatkowa seria 27 prób zakresu, w tym kopia obróconego JPEG-a z normalną orientacją i oryginalną datą EXIF oraz PNG z przezroczystością. Po korekcie odczytu tekstu komunikatu przeszły 106 JVM, buildy Androida, lint, granice modułów, repo-guard, Lucide i 6 zadań CI, z najdłuższym czasem 5:17.
- **D7 · Wydajność przeglądarki:** benchmark otwarcia i zamknięcia (KL-WYDAJNOSC-2).
  Wynik (2026-11-23): Oba scenariusze Macrobenchmark przeszły po trzy powtórzenia na POCO z speed-profile. Ruch zaczął się w trzeciej klatce, z medianą 62,90 ms przy otwarciu i 53,79 ms przy zamknięciu, a odstępstwo D-285 i próby w rzeczywistej galerii zapisano w docs/TESTY-WYDAJNOSCI-PRZEGLADARKI.md. Przeszło 106 testów JVM, buildy Androida, lint, granice modułów, repo-guard, CI 6/6 i Release 8/8, a kategorię D zamknięto opublikowanym wydaniem wstępnym v0.6.0.

<a name="odbior-d"></a>

**Lista kontrolna właściciela (D):**
- [ ] Przeglądarka zachowuje kolejność sortowania siatki w obu kierunkach, a Wstecz przywraca miejsce w siatce. Tapnięcie ukrywa i przywraca interfejs. W trybie immersyjnym przeciągnięcie od krawędzi chwilowo pokazuje paski systemowe. „Stan startowy przeglądarki” obowiązuje przy ponownym otwarciu (KL-PRZEGLADARKA-1 i -2).
- [ ] Tło Przeglądarki jest czarne w motywie jasnym i ciemnym. Data bez znanej godziny, etykieta aplikacji i akcja dolnego paska są czytelne przy 200% tekstu i w czytniku ekranu (KL-PRZEGLADARKA-3, -7, DS-EKRANY-6, DS-DOSTEP-1 do -4).
- [ ] Zdjęcie rośnie z miniatury kafelka. Podczas przeciągania w dół podąża za palcem, maleje i blednie. Krótki gest wraca na środek, długi wraca do kafelka bieżącego zdjęcia. Sprawdź także powrót po przesunięciu w bok, zamknięcie przy skali animacji 0 i zachowanie pozycji siatki przy kafelku poza ekranem (KL-PRZEGLADARKA-1 i -6, DS-RUCH-1 do -3).
- [ ] Powiększ zdjęcie 50 MP lub większe podwójnym tapnięciem poza środkiem i szczypaniem. Sprawdź ostrość szczegółów, przesuwanie przy powiększeniu i powrót do przewijania stron oraz zamykania w dół po oddaleniu. Powtórz na obróconym zdjęciu, przy skali animacji 0 oraz z akcjami czytnika ekranu (KL-PRZEGLADARKA-6, DS-RUCH-3, DS-DOSTEP-1 do -4).
- [ ] GIF i animowany WebP po otwarciu pokazują kolejne klatki i wracają do początku. Sprawdź, czy animacja podąża za palcem podczas zamykania w dół. Przytrzymaj zdjęcie ruchome z osadzonym klipem i sprawdź powrót do zdjęcia po odtworzeniu. Sprawdź zatrzymanie odtwarzania przy przewinięciu na sąsiada, zamknięciu i przejściu aplikacji do tła (KL-PRZEGLADARKA-6 i -7).
- [ ] Otwórz film ze zmieniającymi się klatkami. Pasek klatek pokazuje jego zawartość, a skrajne etykiety podają bieżący i całkowity czas. Tapnij Pasek klatek, przeciągnij znacznik pozycji przez kilka sekund i puść między pełnymi sekundami. Sprawdź lekką haptykę na granicach sekund, dokładną klatkę po puszczeniu i pauzę po każdym skoku. Zamknij i otwórz film ponownie, żeby sprawdzić odczyt Paska klatek z pamięci podręcznej. Sprawdź też ukrywanie w trybie immersyjnym oraz zmianę pozycji czytnikiem ekranu przy 200% tekstu (KL-WIDEO-1 i -4, DS-EKRANY-6, DS-DOSTEP-1 do -4).
- [ ] Ikonka dźwięku ma trzy stany już przed odtworzeniem, w tym nieaktywny „Brak ścieżki audio” na filmie bez dźwięku. Wyciszenie obowiązuje po przejściu do innego filmu i restarcie Kliszy. Włącz dźwięk przy zerowej głośności multimediów i sprawdź komunikat (KL-WIDEO-2).
- [ ] Film czeka na Odtwórz, a Wstrzymaj zatrzymuje klatkę. Sprawdź cztery prędkości, zapętlenie krótkiego filmu i przywrócenie pozycji długiego po zamknięciu oraz powrocie z tła. Przesunięcie do innego elementu zatrzymuje film. Czytnik ekranu odczytuje przyciski, a tryb immersyjny je chowa (KL-WIDEO-3 i -4, DS-DOSTEP-1 do -4).
- [ ] Nagłówek zrzutu pokazuje „Zrzut ekranu · Instagram” z ikoną.
- [ ] Otwórz Opcje na zdjęciu i filmie po przesunięciu w bok. Udostępnij i Otwórz za pomocą uruchamiają systemowy wybór aplikacji dla bieżącego elementu. Anulowanie wraca na tę samą stronę. Na zdjęciu Ustaw jako tapetę otwiera systemowe kadrowanie i wybór ekranu (KL-PRZEGLADARKA-5, DS-EKRANY-6 i -7).
- [ ] W Szczegółach sprawdź rzeczywisty format pliku demonstracyjnego z innym rozszerzeniem, wymiary po obrocie, rozmiar, pełną ścieżkę, źródło, dane aparatu i GPS, przestrzeń barw, HDR i stan Na PC. Daty mają osobne wiersze, a rozbieżność większa niż minuta jest oznaczona. Sprawdź zdjęcie z datą w nazwie bez godziny. W obu motywach przy 200% tekstu przewiń do końca arkusza, odczytaj akcje czytnikiem ekranu i zamknij arkusz przy skali animacji 0 (KL-PRZEGLADARKA-8, DS-EKRANY-7, DS-RUCH-3, DS-DOSTEP-1 do -4).
- [ ] Na zdjęciu i filmie przełącz Ulubione w Przeglądarce. Sprawdź wypełnienie i animację serca oraz dwa sygnały haptyczne przy włączonej haptyce systemu. Wróć do siatki i sprawdź znaczki po ponownym uruchomieniu Kliszy. Zaznacz elementy z sercem i bez niego. Pierwsze tapnięcie uzupełnia serca, kolejne zdejmuje wszystkie. Sprawdź stan mieszany w czytniku ekranu, pasek zaznaczania przy 200% tekstu w obu motywach i przełączanie przy skali animacji 0 (KL-SIATKA-5 i -6, KL-PRZEGLADARKA-4, DS-EKRANY-4 i -6, DS-RUCH-2 i -3, DS-DOSTEP-1 do -4, DESIGN 9).
- [ ] Otwórz Znak wodny w Opcjach zdjęcia. Sprawdź podgląd tekstu, rozmiaru, przezroczystości, dziewięciu pozycji i przeciągania. Sprawdź kolor automatyczny na jasnym i ciemnym fragmencie oraz tryb kafelkowy ukośny. Zapisz dwa nazwane presety, wybierz pierwszy i otwórz edytor ponownie. Sprawdź klawiaturę i czytnik ekranu przy 200% tekstu w obu motywach (KL-ZNAK-1 do -3, DS-DOSTEP-1 do -4).
- [ ] Zapisz Znak wodny na obróconym JPEG-u z datą EXIF i przezroczystym PNG. Sprawdź, czy kopie znalazły się obok oryginałów i zachowały datę, wygląd orientacji i przezroczystość PNG. Zmień tekst i sprawdź dopisek „ (2)”. Zaznacz kilka zdjęć oraz film, rozpocznij zapis, sprawdź postęp i przerwij. Sprawdź komunikat o pominięciu filmu i zachowanie już zapisanych kopii (KL-ZNAK-4 i -5).
- [ ] Z menedżera plików otwórz zdjęcie i film w Kliszy. Dla elementu w indeksie sprawdź przesuwanie tylko w jego albumie, a dla pliku spoza indeksu pojedynczy podgląd. Wstecz wraca do menedżera plików (KL-NAWIGACJA-3, D-024).

---

## E · Albumy i organizacja

- **E1 · Zakładka Albumy** (KL-ALBUMY-1 do KL-ALBUMY-4, D-060, DS-EKRANY-5).
  - Kosz i Prywatne mają w rzędzie kolekcji kafelki prowadzące do ekranów z F2 i E5.
  - Do czasu ukończenia tamtych etapów kafelki pokazują stan pusty.
  Wynik (2026-11-23): Zakładka Albumy pokazuje rząd kolekcji i sekcje z okładkami w siatce albo na liście, wnętrze ma osobne sortowanie i wspólne gesty, a Zrzuty ekranu filtrują aplikacje źródłowe (D-286–287). Przeszło 106 JVM i 207 testów na POCO łącznie po powtórce testu pierwszego uruchomienia, buildy, podpis, lint, granice modułów, repo-guard i Lucide. Pomiar przewijania przy 120 Hz jest w docs/TESTY-ZAKLADKI-ALBUMY.md (D-288).
- **E2 · Dodaj do albumu** (KL-DODAJ-1 do KL-DODAJ-6, KL-ORG-1, KL-ORG-2, DS-EKRANY-7).
  - **Części** (jedna sesja na część):
    1. arkusz: nagłówek ze stosem miniatur, ostatnio używane, sekcje i ograniczenia, Ulubione jako znacznik.
    2. przenoszenie i kopiowanie (w obrębie wolumenu i między wolumenami), konflikty nazw, okienko z duplikatami i miejscem.
    3. cofanie i „Przejdź”, ustawienie domyślnej akcji, „Nowy album”.
  Wynik (2026-11-24): W części 1/3 Dodaj do albumu pokazuje stos miniatur, ostatnie cele, sekcje folderów i wyszukiwanie przy ponad 20 albumach. Ulubione zapisują znacznik z opcją Cofnij (D-290–291). Przed korektą odczytu tekstu komunikatu przeszły 32 testy zakresu i pełne 212 na POCO, a po niej 106 JVM, buildy debug i podpisany release, lint, granice modułów, repo-guard, Lucide oraz CI 6/6 z najdłuższym zadaniem 7:23.
  Wynik (2026-11-24): W części 2/3 Dodaj do albumu pomija duplikaty, numeruje zajęte nazwy i sprawdza miejsce przed przeniesieniem lub kopiowaniem, a przeniesienie zachowuje identyfikator Kliszy, Ulubione, kolejkę i potwierdzenia odbioru (D-292–293). Przeszło 109 JVM, 26 prób zakresu i 214 regresji na POCO, buildy i podpis, lint, granice modułów, repo-guard, Lucide oraz CI 6/6, z najdłuższym zadaniem 7:46. Próbę między wolumenami pominięto z powodu braku karty SD.
  Wynik (2026-11-25): W części 3/3 po przeniesieniu i kopiowaniu działa osiem sekund na Cofnij lub Przejdź, a Klisza zapamiętuje domyślną akcję i tworzy własne albumy z zaznaczenia albo siatki, również puste (D-294–296). Przeszło 111 JVM, 51 prób zakresu i 218 prób regresji na POCO, buildy, podpis, lint, granice modułów, repo-guard, Lucide i CI 6/6 z najdłuższym zadaniem 5:18. Próbę między wolumenami pominięto z powodu braku karty SD.
- **E3 · Menu albumu i nazwy** (KL-ORG-3 do KL-ORG-6, D-053, D-054, D-056). Pytanie o zmianę nazwy folderu na PC dochodzi w T6.
  Wynik (2026-11-25): Klisza zmienia nazwy własnych folderów i plików, ustawia okładkę z albumu lub Przeglądarki oraz sprząta puste własne foldery z możliwością odtworzenia po wybraniu Cofnij (D-297–298). Przeszło 112 testów JVM, 30 prób zakresu i 222 próby regresji na POCO, podpisany build, lint, granice modułów, repo-guard, Lucide i CI 6/6. Próbę między wolumenami pominięto z powodu braku karty SD.
- **E4 · Ukrywanie** (KL-UKRYJ-1 do KL-UKRYJ-4, D-057 do D-059).
  - Gotowe, gdy test na folderze z `demo-media` wykrywa pamięć podręczną gry, a test na folderze aparatu nie zgłasza fałszywego alarmu.
  Wynik (2026-11-25): Klisza ukrywa foldery w aplikacji lub w systemie oraz według właściciela, przywraca ukrycia, filtruje Wstęgę i z danymi demo-media sugeruje ukrycie grafik gry bez zgłaszania aparatu (D-299–302). Po poprawce znacznika .nomedia przeszło 115 testów JVM, 49 prób zakresu i 226 prób regresji na POCO, podpis, lint, granice modułów, repo-guard i Lucide. Próbę SD pominięto.
- **E5 · Prywatne** (KL-PRYWATNE-1 do KL-PRYWATNE-6, D-061, D-106). Ostrzeżenie przy wysyłce dochodzi w T3.
  - Gotowe, gdy test instrumentacyjny potwierdza izolację na wszystkich ekranach z KL-PRYWATNE-5.
  Wynik (2026-11-26): Prywatne mają systemowe odblokowanie, blokadę po opuszczeniu, wygaszeniu albo 15 s w tle, siatkę z miniaturami w RAM, Przeglądarkę i przenoszenie przez „Dodaj do albumu” (D-303–305). Na POCO zaliczono izolację w dostępnych widokach, wyjęcie i zachowanie pliku oraz 228 prób regresji w dwóch przebiegach. Próbę SD pominięto. Przeszło 115 testów JVM, kompilacje, podpis, lint, granice modułów, CI 6/6 i Release 8/8. Pobrano oba pliki wydania wstępnego v0.7.0 i sprawdzono ich wersje oraz podpis APK.

<a name="odbior-e"></a>

**Lista kontrolna właściciela (E):**
- [ ] Albumy z Galerii MIUI są w odpowiednich sekcjach.
- [ ] „Dodaj do albumu”: przenieś, kopiuj i cofnij działają, a ostatnio używane są na górze.
- [ ] Nowy album, zmiana jego nazwy i okładki działają.
- [ ] Folder z grafikami gry (jeśli się pojawi) jest proponowany do ukrycia.
- [ ] Prywatne otwierają się odciskiem palca albo kodem PIN, a ich elementów nie widać nigdzie indziej.

---

## F · Kosz i usuwanie

- **F1 · Koordynator usuwania** (KL-USUWANIE-1, KL-USUWANIE-3, KL-USUWANIE-7, D-095), z testem architektonicznym.
  - Na tym etapie reguła elementów zagrożonych ma pustą listę stanów transferu. Pełna reguła powstaje w T5.
  - Wynik (2026-11-26): Przeglądarka i zaznaczenie przenoszą elementy do kosza z Cofnij, także w odblokowanych Prywatnych. Koordynator zapisuje zdarzenie i sprząta puste własne foldery, a indeks zapewnia okładkę zastępczą (D-306–307). Zaliczone buildy, podpis, lint, granice modułów, repo-guard, Lucide, 116 testów JVM (w tym architektoniczny), 28 prób zakresu i 230 prób regresji na POCO, z pominięciem próby SD.
- **F2 · Kosz** (KL-KOSZ-1, KL-KOSZ-2, KL-KOSZ-6, KL-KOSZ-7, D-062, D-065, D-106).
  - Gotowe, gdy:
    - test instrumentacyjny pokazuje przywrócenie z zachowaniem daty i folderu;
    - kosz odtwarza się z manifestu po wyczyszczeniu bazy.
  - Wynik (2026-11-26): Kosz pokazuje terminy i stan Ciemni, a dla Prywatnych licznik i blokadę. Przywróć zachowuje datę i folder po odtworzeniu z manifestu w pustym indeksie (D-308–309). Przeszło 116 JVM, 30 prób zakresu i 232 próby regresji na POCO z pominięciem próby SD. Zaliczone buildy, podpis, lint, granice modułów, kontrola zasobów, repo-guard i Lucide.
- **F3 · Retencja i powiadomienie** (KL-KOSZ-3 do KL-KOSZ-5, D-063, D-064, kanał `trash` z KL-POWIAD-1).
  - Build debug ma przyspieszony zegar (jedna doba trwa kilka minut), żeby właściciel i testy mogły sprawdzić powiadomienie i usunięcie bez czekania.
  - Wynik (2026-11-26): Retencja przelicza terminy od daty przeniesienia do Kosza, a skrócenie skutkujące usunięciem wymaga potwierdzenia. Klisza ostrzega banerem i powiadomieniem, a Koordynator usuwa wygasłe pliki z pominięciem wstrzymanych (D-310–312). Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby, repo-guard, Lucide, 119 testów JVM oraz 44 próby zakresu i 235 prób regresji na POCO, z pominiętą próbą SD w każdej serii.
- **F4 · Usuwanie albumu i trwałe usuwanie** (KL-ORG-7, KL-KOSZ-8, D-055).
  - Wynik (2026-11-27): Usunięcie albumu pokazuje konkretne ostrzeżenie i postęp, da się przerwać i wznawia po przerwaniu przez system. Koordynator zachowuje folder systemowy, folder aplikacji i pliki spoza siatki, a Kosz pozwala po potwierdzeniu usunąć zaznaczenie lub opróżnić bieżący widok (D-313–314). Zaliczone buildy, lint, podpis, granice modułów, zasoby, repo-guard, generatory, testy Rust, 119 JVM, 47 prób zakresu i 238 regresji na POCO (po jednej pominiętej próbie SD), CI 6/6 i Release 8/8, oba pliki wydania wstępnego v0.8.0 pobrane i zweryfikowane.

<a name="odbior-f"></a>

**Lista kontrolna właściciela (F):**
- [ ] Usunięcie i przywrócenie zwraca element na swoje miejsce z dawną datą.
- [ ] Na plikach demonstracyjnych ustaw w debug retencję 1 dzień i przenieś elementy do kosza. Po około 2 minutach sprawdź baner i powiadomienie kanału Kosz. Sprawdź „Otwórz kosz”, a przy kolejnej próbie „Przywróć wszystkie”, także po odblokowaniu Prywatnych. Próbę bez przywracania zostaw do wygaśnięcia po około 4 minutach.
- [ ] Skrócenie retencji ostrzega z liczbą elementów przed zapisem. Anuluj pozostawia dotychczasowy termin. Po odmowie zgody na powiadomienia baner nadal działa.
- [ ] Usunięcie albumu pokazuje konkretne ostrzeżenie, a album systemowy zachowuje folder.
- [ ] Sprawdź liczbę elementów, rozmiar, retencję i liczbę niewysłanych w ostrzeżeniu albumu. Dla albumu klasy Aplikacji wybierz „Ukryj zamiast usuwać”. Sprawdź, że inne pliki w folderze zostają, i przerwij przenoszenie dużego albumu po kilku elementach.
- [ ] W Koszu anuluj trwałe usunięcie, potem usuń zaznaczenie i opróżnij resztę po potwierdzeniu. Kafelek Prywatne nadal ma blokadę. Sprawdź ostrzeżenie o braku odbioru w Ciemni, oba motywy, czytnik ekranu i tekst 200%.

---

## G · Statystyki

- **G1 · Liczby i rekordy** (KL-STATY-1, KL-STATY-2, KL-STATY-5, D-066). Sekcja „Kopia zapasowa” dochodzi w T6.
  - Wynik (2026-11-27): Statystyki pokazują liczby, rekordy z miniaturami, Kosz i podejrzane daty, a wspólny przełącznik ukryć respektuje blokadę Prywatnych (D-315–316). „Otwórz” pokazuje rekord w Przeglądarce, a „Pokaż w siatce” przewija album i podświetla kafelek. Przeszły 122 testy JVM, 7 sprawdzeń SQL, 242 próby POCO, buildy, podpis, lint, granice modułów, zasoby i repo-guard, z jedną pominiętą próbą karty SD.
- **G2 · Podziały i wykresy** (KL-STATY-3, KL-STATY-4, DS-EKRANY-10).
  - Wynik (2026-11-28): Statystyki pokazują podziały, postęp analizy i wykresy czasu z przejściem z miesiąca do Wstęgi (D-317–319). Zaliczone 125 testów JVM, 374 testy Rust i 55 prób zakresu na POCO oraz 242 próby regresji i jedna po powtórce, z pominiętą próbą karty SD. Przeszły buildy, podpis, lint, granice modułów, zasoby, repo-guard i zdalne kontrole, a oba pliki wydania wstępnego v0.9.0 zweryfikowano po pobraniu.

<a name="odbior-g"></a>

**Lista kontrolna właściciela (G):**
- [ ] Rekordy mają sens: najstarsze zdjęcie nie pochodzi z 1970 roku, a najmniejsze nie jest ikonką z ukrytego folderu.
- [ ] „Otwórz” pokazuje rekord w Przeglądarce. Wstecz wraca do tego samego miejsca w Statystykach. „Pokaż w siatce” przewija album do rekordu i podświetla kafelek, także przy skali animacji 0.
- [ ] „Uwzględnij ukryte” zmienia liczby po dodaniu folderu ukrytego w Kliszy lub w systemie i ma tę samą wartość w Ustawieniach. Dodanie elementu do Prywatnych wyklucza go z obu wyników. W obu motywach sprawdź wiersze rekordów, przyciski i przełącznik z czytnikiem ekranu oraz tekstem 200%.
- [ ] Sprawdź rzeczywiste formaty, modele aparatów, rozdzielczości i klatkaż filmów, ranking folderów oraz aplikacje w Zrzutach ekranu. Podczas wzbogacania nowych elementów wartości uzupełniają się, a postęp analizy znika po zakończeniu.
- [ ] W Czasie wybierz rok i tapnij niepusty miesiąc przy sortowaniu Zdjęć według nazwy. Wstęga pokazuje właściwy miesiąc. Sprawdź też słupki dni tygodnia i godzin, zaokrąglone górne rogi i czytelne wartości w obu motywach, z tekstem 200%, czytnikiem ekranu i skalą animacji 0.

---

## H · Sprzątacz

- **H1 · Obliczenia** (D-067 do D-070, KL-SPRZATACZ-5, KL-SPRZATACZ-7): duplikaty, podobne, ciemne, rozmazane, malutkie, liczenie otwarć.
  - **Części** (jedna sesja na część):
    1. duplikaty (rozmiar, potem SHA-256) i liczenie otwarć.
    2. hash percepcyjny i grupy podobnych z egzemplarzem do zachowania.
    3. zdjęcia ciemne, rozmazane i malutkie, z progami ustalonymi na `demo-media`.
  - Gotowe, gdy:
    - testy na `demo-media` potwierdzają wykrycie celowych duplikatów, kopii przekompresowanych, zdjęć ciemnych i rozmazanych;
    - progi są w dzienniku decyzji.

  Wynik (2026-11-28): W części 1/3 Klisza grupuje Duplikaty po rozmiarze i SHA-256 oryginału, a Przeglądarka zapisuje otwarcie po sekundzie widoczności elementu (D-320–321). Przeszło 125 testów JVM, 69 prób zakresu i 247 różnych prób regresji na POCO po powtórzeniu zakresu z dostępem do plików. Pominięto próbę karty SD. Buildy Androida, podpis, lint, granice modułów, zasoby i repo-guard zaliczone.

  Wynik (2026-11-28): W części 2/3 Klisza liczy hash percepcyjny, grupuje zdjęcia Podobne i wybiera egzemplarz do zachowania według D-068 (D-322–323). Przeszło 127 testów JVM, 65 prób zakresu i 250 prób regresji na POCO, w tym grupowanie zdjęć demonstracyjnych po kompresji i zmniejszeniu oraz migracja Room 7 → 8. Próbę karty SD pominięto w obu seriach. Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby i repo-guard.

  Wynik (2026-11-28): W części 3/3 Klisza zapisuje jasność i wariancję laplasjanu, wykrywa Bardzo ciemne, Rozmazane i Malutkie obrazki oraz przenosi indeks do schematu 9 (D-325–326). Przeszło 129 testów JVM, trzy próby generatora, 67 prób zakresu i 252 próby regresji na POCO, z pominięciem próby karty SD w obu seriach. Zaliczone buildy Androida, podpis, profil startowy, lint, granice modułów, zasoby, repo-guard i 7/7 zadań CI na `main` (D-327).
- **H2 · Interfejs** (KL-SPRZATACZ-1 do KL-SPRZATACZ-4, KL-SPRZATACZ-6, D-071, DS-EKRANY-10).

  Wynik (2026-11-29): Sprzątacz ma osiem kategorii, zakres albumu, grupy z Przeglądarką, „Ignoruj”, progi w Ustawieniach i przenoszenie do Kosza po potwierdzeniu (D-328–329). Zaliczone buildy 0.10.0, podpis, lint, granice modułów, zasoby, repo-guard, 131 testów JVM, 374 Rust, 64 próby zakresu i 254 próby regresji na POCO, z pominięciem próby karty SD w obu seriach. CI 7/7, Release 9/9, a oba pliki [wydania wstępnego v0.10.0](https://github.com/NightBossman/Klisza/releases/tag/v0.10.0) pobrano i zweryfikowano.

<a name="odbior-h"></a>

**Lista kontrolna właściciela (H):**
- [ ] Duplikaty są prawdziwymi duplikatami, a egzemplarz do zachowania jest sensowny.
- [ ] „Duże i nieotwierane” pokazuje „Zbieram dane, gotowe za N dni”.
- [ ] Usunięte elementy trafiają do kosza.
- [ ] Karty pokazują miniatury i zysk. Puste kategorie są na dole, a suma uwzględnia wspólne sugestie tylko raz.
- [ ] „Zaznacz sugerowane” pomija „Zostaw”, miniatura otwiera grupę w Przeglądarce, a „Pokaż w siatce” podświetla kafelek albumu.
- [ ] „Ignoruj” na elemencie i grupie działa po ponownym otwarciu. Ustawienia pozwalają wyczyścić listę ignorowanych i zmienić cztery progi.
- [ ] „Uprzątnij album” pokazuje w nagłówku nazwę albumu i ogranicza sugestie do jego zawartości.
- [ ] Sprawdź karty, grupy i potwierdzenie przeniesienia w obu motywach, przy tekście 200%, z czytnikiem ekranu i skalą animacji 0.

---

## T · Transfer

- **T1 · Klient protokołu** (KL-POLACZENIE-1, PROTOCOL sekcje 2, 3, 9 i 10): przypinanie certyfikatu, wykrywanie z zapasowymi adresami, wykrywanie VPN i braku Wi-Fi, mapowanie błędów.
  Wynik (2026-11-29): Klient sprawdza odcisk DER i wersję przed wysłaniem tokenu, wykrywa Ciemnię w mDNS, próbuje zapisanych adresów i mapuje błędy sieci i HTTP (D-331–332). Zaliczone buildy debug i release, podpis, lint, granice modułów, zasoby, repo-guard, 142 testy JVM, w tym 11 dla klienta, oraz 3 próby zakresu i 254 próby regresji na POCO, a próbę karty SD pominięto. Weryfikacja mDNS i transferu z fizyczną Ciemnią należy do próby od końca do końca w T7.
- **T2 · Parowanie i wskaźnik** (KL-PAROWANIE-1 do KL-PAROWANIE-4, KL-POLACZENIE-2, PR-PAROWANIE-7).
  Wynik (2026-11-29): Klisza przyjmuje kod z własnego skanera lub z aparatu systemowego, potwierdza nazwę komputera i zapisuje parowanie oraz ostatni adres z ochroną Keystore. Wskaźnik reaguje na wykrycie i połączenie, a Ustawienia udostępniają adres ręczny i zapominanie Ciemni (D-333–335). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 148 testów JVM, 22 próby nawigacji, 2 próby adresu i 254 próby regresji na POCO. Próbę karty SD pominięto z braku karty.
- **T3 · Kolejka i wysyłka** (KL-KOLEJKA-1 do KL-KOLEJKA-5, KL-PRYWATNE-7, kanały transferu z KL-POWIAD-1 i KL-POWIAD-2).
  - **Części** (jedna sesja na część):
    1. model kolejki i paczek, „Wyślij do Ciemni” z ostrzeżeniem o Prywatnych, wysyłka z przerwaniem i wznowieniem.
    2. WorkManager z usługą pierwszoplanową, warunki sieci, ponawianie według klas błędów, potwierdzenia odbioru i znacznik „na PC”.
    3. kanały powiadomień transferu.
  - Przycisk „Wyślij do Ciemni” trafia do przeglądarki i do paska zaznaczania.
  Wynik (2026-11-30): W części 1/3 Przeglądarka i zaznaczenie tworzą trwałe Paczki z ostrzeżeniem o Prywatnych, a Klisza wznawia wysyłkę od przesunięcia Ciemni (D-336–338). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 150 testów JVM, 37 prób zakresu na POCO i 256 prób regresji po powtórce Sortowania. Próbę SD pominięto z braku karty.
  Wynik (2026-11-30): W części 2/3 WorkManager wysyła Paczki w tle przez Wi-Fi bez limitu danych z postępem i ponawianiem według klas błędów. Odbiór aktualizuje „Na PC” i zwalnia wstrzymanie w Koszu (D-339–341). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 152 testy JVM, 40 prób zakresu i 259 prób regresji na POCO, z jedną pominiętą próbą SD.
  Wynik (2026-12-01): W części 3/3 Klisza dodała wstrzymanie Paczki, powiadomienia o odbiorze i błędach, opcjonalne „Ciemnia dostępna” i ustawienia kanałów transferu (D-342–344). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 152 testy JVM, 64 próby zakresu i 261 prób regresji na POCO. Próbę karty SD pominięto z braku karty.
- **T4 · Centrum Ciemni** (KL-CENTRUM-1 do KL-CENTRUM-6, D-090 do D-092, DS-EKRANY-9).
  - **Części** (jedna sesja na część):
    1. okno ciemni oraz sekcje W toku, Kolejka i Historia z akcjami.
    2. karty błędów, „Testuj połączenie” z łańcuchem diagnostyki, dziennik zdarzeń z kopiowaniem.
  Wynik (2026-12-01): Ukończono część 1/2. Okno ciemni odświeża stan i mierzy opóźnienie. W toku pokazuje postęp, prędkość i szacowany czas, Kolejka obsługuje akcje Paczek i elementów, a Historia pokazuje sposób odbioru i sprawdza obecność na PC (D-345–347). Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby, repo-guard, 153 testy JVM, 55 prób zakresu i 262 próby regresji na POCO. Jedną próbę pominięto z powodu braku karty SD.
  Wynik (2026-12-02): Ukończono część 2/2. Karty błędów pokazują przyczyny, rady i stan ponowienia, diagnostyka wyróżnia pierwszy błąd i oferuje osobny pomiar 10 MiB, a Dziennik zdarzeń zachowuje do 500 wpisów i kopiuje je do schowka (D-348–350). Zaliczone buildy, podpis, lint, granice modułów, zasoby, repo-guard, 157 testów JVM, 57 prób zakresu i 264 próby regresji na POCO. Próbę karty SD pominięto z braku karty.
- **T5 · Usuwanie a transfer** (KL-USUWANIE-2, KL-USUWANIE-4 do KL-USUWANIE-6, KL-USUWANIE-8, D-096 do D-099): ustawienie poziomu ostrzeżeń.
  Wynik (2026-12-02): Klisza stosuje trzy poziomy ostrzeżeń, wstrzymuje retencję Kosza do odbioru i zgłasza F1 po usunięciu oczekującego pliku w innej aplikacji (D-352–354). Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby, repo-guard, 68 uruchomień testów JVM, 83 próby zakresu i 267 prób regresji na POCO w pamięci telefonu.
- **T6 · Archiwizacja** (KL-ARCHIWUM-1, KL-ARCHIWUM-2, KL-ORG-4, KL-KOLEJKA-6, D-100 do D-102) oraz sekcja „Kopia zapasowa” w Statystykach.
  Wynik (2026-12-02): Klisza zapisuje ustawienia archiwizacji albumu, prowadzi przez Sprzątacza, wysyłkę i zwolnienie miejsca, zbiera nowe elementy w automatycznych Paczkach, odtwarza znaczniki „Na PC” i kolejkuje zmianę nazwy folderu na PC. Statystyki pokazują „Kopię zapasową” (D-355–359). Zaliczone buildy Androida, podpis, lint, granice modułów, zasoby, repo-guard, migracja Room 13→14 w SQLite, 160 uruchomień testów JVM, 84 próby zakresu i 270 prób regresji na POCO w pamięci telefonu.
- **T7 · Zgodność i test od końca do końca.**
  - Wszystkie scenariusze PR-TEST-3 przechodzą z Kliszy na emulatorze przeciw `mock-ciemnia` (KL-TEST-3).
  - Pełna wysyłka paczki działa z telefonu referencyjnego do prawdziwej Ciemni na komputerze właściciela.
  - Gotowe, gdy wynik testu od końca do końca, z przepustowością, jest w „Pomiarach”.
  Wynik (2026-12-03): Zaliczone wszystkie 14 scenariuszy KL-TEST-3/PR-TEST-3, w tym 13 we wspólnym przebiegu, a wstrzymanie odbierania osobno. POCO wysłał 3 elementy, 524 409 B w 466 ms (1,125 MB/s), z potwierdzeniem SHA-256 i „Na PC” (D-360–361). Zaliczone 375 testów Rust, testy JVM, podpisany APK, build Ciemni, lint, granice modułów, zasoby i repo-guard. Wersja 0.11.0.

<a name="odbior-t"></a>

**Lista kontrolna właściciela (T):**
- [ ] W Centrum Ciemni „Skanuj kod” prosi o aparat dopiero po tapnięciu. Skan z okna Ciemni i ten sam kod otwarty z aparatu systemowego prowadzą do potwierdzenia komputera i parowania (KL-PAROWANIE-1/2, PR-PAROWANIE-7).
- [ ] Kod wygasły i certyfikat z niezgodnym odciskiem pokazują właściwy błąd. Anulowanie zastąpienia pozostawia dotychczasową Ciemnię. Po zakończeniu procesu aplikacji sparowanie nadal działa (KL-PAROWANIE-2/3).
- [ ] Wskaźnik pokazuje „Nowe” do pierwszego otwarcia Centrum, łączy się ze sparowaną Ciemnią i staje się szary po jej zniknięciu z sieci lub po wygaśnięciu ostatniego połączenia. Sprawdź oba motywy, czytnik ekranu, tekst 200% i skalę animacji 0 (KL-POLACZENIE-2, DS-DOSTEP, DS-RUCH).
- [ ] Zapisz i wyczyść adres ręczny. Użyj „Zapomnij Ciemnię” online i przy niedostępnym komputerze. Po potwierdzeniu znika lokalne sparowanie, a po udanym żądaniu Ciemnia zapomina telefon (KL-PAROWANIE-4, KL-USTAWIENIA-1).
- [ ] Dodaj jeden element z Przeglądarki i kilka z paska zaznaczenia. Użyj „Otwórz centrum” z paska potwierdzenia. W trybie ręcznym sprawdź, czy Paczka czeka na „Wyślij” (KL-KOLEJKA-1, D-088).
- [ ] Na danych demonstracyjnych z albumu Prywatne sprawdź ostrzeżenie i trzy wybory. Sprawdź, że „Pomiń prywatne” jest wyróżnione, a „Anuluj” pozostawia Kolejkę bez zmian. Odbierz okienko w obu motywach, z tekstem 200%, czytnikiem ekranu i skalą animacji 0 (KL-PRYWATNE-7, DS-EKRANY-7, DS-DOSTEP, DS-RUCH).
- [ ] Wysyłka jednego zdjęcia i całego albumu: powiadomienia po obu stronach, pliki w folderze albumu na PC z poprawnymi datami.
- [ ] Wyłączenie Wi-Fi w trakcie wysyłki, a potem włączenie: wysyłka wznawia się sama.
- [ ] Podczas wysyłki z Wi-Fi bez limitu danych przejdź do innej aplikacji i sprawdź ciche powiadomienie z postępem. Odczytaj „Na PC” po potwierdzeniu odbioru. Na sieci taryfowej Paczka czeka na połączenie bez limitu (KL-KOLEJKA-4/5).
- [ ] Na danych demonstracyjnych przy pierwszej Paczce sprawdź prośbę o powiadomienia i wysyłkę po odmowie. Po udzieleniu zgody zacznij większą Paczkę, wybierz „Wstrzymaj” i po ponownym otwarciu Kliszy użyj „Wznów” na jej karcie w Centrum Ciemni. Powiadomienie o odbiorze podaje komputer, liczbę i rozmiar, a błąd pokazuje kod i radę. Oba prowadzą do Centrum Ciemni. Sprawdź widoczność obu powiadomień na zablokowanym ekranie, także po wysłaniu z Prywatnych (KL-POWIAD-1/2, KL-POWIAD-3).
- [ ] W Ustawieniach → Powiadomienia otwórz każdy kanał transferu i zmień jego ustawienie w Androidzie. W trybie ręcznym sprawdź „Ciemnia dostępna” po włączeniu przełącznika, z elementami w Kolejce. „Wyślij” uruchamia czekające Paczki, a wstrzymaną Paczkę wznawia się z Centrum Ciemni. Odczytaj ustawienia w obu motywach, przy tekście 200% i z czytnikiem. Na MIUI sprawdź wyskakiwanie błędu (KL-POWIAD-1, KL-USTAWIENIA-1, DS-DOSTEP).
- [ ] W oknie ciemni odczytaj komputer, Wi-Fi, opóźnienie, wolne miejsce, wersję i folder zapisu. Zmień folder w Ciemni i sprawdź odświeżenie na otwartym ekranie. Po wyjściu sprawdź zakończenie cyklicznych odczytów. W toku odczytaj postęp, prędkość i szacowany czas. Sprawdź kartę i falę w obu motywach, z tekstem 200%, czytnikiem i skalą animacji 0 (KL-CENTRUM-1/2, DS-EKRANY-9, DS-DOSTEP, DS-RUCH).
- [ ] Na danych demonstracyjnych dodaj dwie Paczki w trybie ręcznym. Wyślij jeden element przez „Wyślij teraz”, użyj „Pomiń” i „Usuń z kolejki”, następnie „Wyślij kolejkę”. Sprawdź „Wstrzymaj”, „Wznów”, „Anuluj” i „Ponów nieudane”. Rozwiń Historię, odczytaj datę, liczbę, rozmiar i trzy sposoby odbioru. Sprawdź obecność odebranego pliku przed i po usunięciu jego kopii z PC. Użyj „Pokaż w siatce” i sprawdź podświetlenie. Dla elementu z Prywatnych sprawdź kłódkę i etykietę (KL-CENTRUM-1/3, KL-NAWIGACJA-4, D-090).
- [ ] Na danych demonstracyjnych wstrzymaj odbieranie i przerwij wysyłkę. Sprawdź, czy karta pokazuje kod, przyczynę, radę i odliczanie albo warunek oczekiwania. Użyj „Ponów”, sprawdź zakres Paczki i kłódkę zamiast miniatury dla Prywatnych. Odczytaj karty w obu motywach, przy tekście 200% i z czytnikiem (KL-CENTRUM-4, D-092, DS-EKRANY-9).
- [ ] Uruchom „Testuj połączenie” bez Wi-Fi i ze sprawną Ciemnią. Sprawdź wyniki na żywo, wyróżnienie pierwszego błędu i rady. Przy sprawnej Ciemni uruchom osobno pomiar 10 MiB i odczytaj wynik. Sprawdź, czy folder zapisu pozostał bez dodatkowego pliku (KL-CENTRUM-5, D-091).
- [ ] Po błędzie transferu i teście połączenia otwórz Dziennik zdarzeń i wybierz „Kopiuj dziennik”. Wklej tekst lokalnie i odczytaj wersje, model, czasy i kody. Sprawdź, czy w kopii brakuje tokenów, adresów i nazw plików z Prywatnych (KL-CENTRUM-6).
- [ ] Na danych demonstracyjnych wybierz „Wyłączony” i usuń element będący w Kolejce lub z błędem. Sprawdź miniatury, stany, kody i treść dla błędu trwałego. Wybierz „Wszystko” i sprawdź także element bez odbioru spoza Kolejki. Usuń z Przeglądarki, zaznaczenia, albumu i Sprzątacza. Przy mieszanym zaznaczeniu użyj „Usuń tylko te, które już dotarły” i sprawdź pozostałe zaznaczenie. Odbierz Anuluj, „Usuń wszystko mimo to” i zgodę dla Prywatnych w obu motywach, przy tekście 200%, z czytnikiem i skalą animacji 0 (KL-USUWANIE-2/4, KL-USTAWIENIA-1, DS-EKRANY-7, DS-DOSTEP, DS-RUCH).
- [ ] Przy wstrzymanej Ciemni użyj „Usuń po potwierdzeniu odbioru”. Element znika z galerii, jest dostępny w Koszu i ma plakietkę „Czeka na wysyłkę”. Sprawdź ostrzeżenie przed trwałym usunięciem zaznaczenia i opróżnieniem Kosza. Po potwierdzonym odbiorze plakietka znika i rusza retencja (KL-USUWANIE-5/6).
- [ ] W trybie ręcznym usuń demonstracyjny plik z Kolejki za pomocą innej aplikacji. Sprawdź F1 w Centrum Ciemni i powiadomienie, gdy kanał błędów jest włączony. Pozostałe pliki nadal czekają w Kolejce (KL-USUWANIE-8).
- [ ] Na danych demonstracyjnych włącz „Archiwizuj w Ciemni” i sprawdź trzy polityki w ustawieniach albumu. Odczytaj pierścień i przypomnienie na okładce. W trybie ręcznym sprawdź zakres „Wyślij brakujące”. Przy „Wysyłaj automatycznie” dodaj nowe elementy, w tym do ukrytego albumu i do Prywatnych. Sprawdź widoczność, grupowanie najwyżej raz na 10 minut i ponowne uruchomienie (KL-ALBUMY-5, KL-ARCHIWUM-1).
- [ ] W „Archiwizuj album” sprawdź Sprzątacza w obrębie albumu, „Pomiń”, powrót do zapisanego kroku i szacunek czasu po pomiarze przepustowości. Sprawdź „Wyślij i zwolnij miejsce” z wstrzymaną Ciemnią i start retencji Kosza po odbiorze. W Statystykach odczytaj „Kopię zapasową”, z uwzględnianiem ukrytych w obu położeniach. Odbierz ekran w obu motywach, przy tekście 200%, z czytnikiem i skalą animacji 0 (KL-ARCHIWUM-2, KL-STATY-1/5, DS-DOSTEP, DS-RUCH).
- [ ] Po reinstalacji na danych demonstracyjnych sprawdź, czy sparowanie z używaną wcześniej Ciemnią odtwarza „Na PC” tylko dla istniejących kopii i zaczyna od albumów archiwizowanych. W układzie „Według albumu” zmień nazwę albumu przy wyłączonej Ciemni, potwierdź i sprawdź folder po wznowieniu. Sprawdź „Nie”, brak mapowania i kod C5 dla konfliktu w Dzienniku zdarzeń (KL-KOLEJKA-6, KL-ORG-4).

---

## W · Wydanie 1.0

- **W1 · README i pliki repozytorium** (D-104): pełne README, zrzuty z emulatora w `docs/img/`, `LICENSE`, `THIRD_PARTY_NOTICES.md`, instrukcja ustawienia opisu, tematów i obrazu podglądu repozytorium.
  - Wynik (2026-12-03): README opisuje obie aplikacje, instalację i aktualizację z tego samego wydania (PR-WERSJA-3), parowanie, diagnostykę, budowanie oraz konfigurację metadanych GitHuba. Dodano LICENSE, uporządkowano wykaz licencji zależności i wykonano trzy zrzuty z wydania v0.11.0 na emulatorze Androida 13 (D-362). Zaliczone 31 testów narzędzi, kontrole generatorów ikon, repo-guard, podpis APK, odnośniki lokalne i wymiary grafiki podglądu (DS-GRAFIKA-3).
  - Poprawka CI (2026-12-03): usunięto zależność nowej sesji parowania od zaległego zdarzenia zamknięcia poprzedniej. Test natywnego okna odtwarza kolejność zdarzeń i sprawdza ponowne otwarcie (D-363). Lokalnie zaliczono 326 testów zestawu Rust z zadania Windows.
- **W2 · Raport zgodności.** `docs/plans/LOOP-1-RAPORT.md`: tabela wszystkich identyfikatorów `KL-`, `CI-`, `PR-` i `DS-` ze stanem (zrealizowane / odstępstwo / pominięte) i odnośnikiem do testu albo pozycji listy kontrolnej. Na końcu zbiorcze wyniki pomiarów.
  - Wynik (2026-12-03): [Raport](LOOP-1-RAPORT.md) obejmuje wszystkie 323 wymagania, w tym 15 pozycji z odstępstwem. Zawiera dowody, konkretne próby odbioru i zestawienie pomiarów Kliszy, Ciemni i transferu (D-364). Zaliczone 23 testy strażnika repozytorium i kontrola kompletności raportu oraz odnośników. CI pominięte: tylko dokumentacja.
- **W3 · Wydanie 1.0.0.**
  - `CHANGELOG.md` dostaje sekcję `[1.0.0]` z podsumowaniem pętli, `STATUS.md` oznacza pętlę 1 jako zamkniętą, powstaje tag `v1.0.0`, a wydanie nie jest już oznaczone jako pre-release.
  - Gotowe, gdy wydanie zawiera APK i `ciemnia.exe`, a README opisuje instalację przez Obtainium.
  - Wynik (2026-12-04): opublikowano stabilne [v1.0.0](https://github.com/NightBossman/Klisza/releases/tag/v1.0.0) z podpisanym `klisza.apk` (kod wersji 10000) oraz `ciemnia.exe`. Zaliczone buildy, testy JVM i Rust, w tym 23 testy repo-guard, 22 kontrole wydania oraz [workflow Release](https://github.com/NightBossman/Klisza/actions/runs/47230752475). Pobrano oba pliki, potwierdzono ich wersje oraz zgodność podpisu Kliszy z poprzednim wydaniem, zaktualizowano instrukcję Obtainium i zamknięto pętlę (D-365).

<a name="odbior-w"></a>

**Lista kontrolna właściciela (W):**
- [ ] README wygląda profesjonalnie na GitHubie, z diagramem, zrzutami i ikonami. Zaleca aktualizację Kliszy i Ciemni z tego samego wydania (PR-WERSJA-3).
- [ ] Instalacja 1.0.0 przez Obtainium (albo ADB) i aktualizacja Ciemni z wydania działają.
- [ ] Ustawiono opis, tematy i obraz podglądu repozytorium 1280 × 640 według instrukcji z README (DS-GRAFIKA-3).
- [ ] Pierwszy tydzień używania jest notowany w `docs/backlog/PETLA-2-KANDYDACI.md`, w sekcji „Obserwacje”.
