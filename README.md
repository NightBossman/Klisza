# Klisza i Ciemnia

**Klisza** to powstająca galeria na Androida, pisana w Kotlinie i Jetpack Compose. **Ciemnia** to jej odbiornik na Windows, pisany w Rust.

## Stan prac

**Klisza 0.10.0** prowadzi przez pierwszy start i wybór własnych folderów. W zakładce Zdjęcia można przeglądać Wstęgę z nagłówkami dat i uchwytem szybkiego przewijania, zmieniać gęstość siatki gestem szczypania (4, 8 lub 12 kolumn), sortować elementy i zaznaczać je przeciąganiem. Galeria uzupełnia daty, wymiary, formaty i źródła elementów w tle. Podpisany `klisza.apk` wymaga Androida 13 lub nowszego.

**Ciemnia 0.10.0** działa w zasobniku Windows, paruje się kodem QR i odbiera pliki przez TLS 1.3 z wznowieniem i deduplikacją. Ogłasza się w sieci przez mDNS, prowadzi dziennik odbiorów i pokazuje powiadomienia. Transfer można sprawdzić narzędziem [`mock-phone`](tools/mock-phone/README.md).

W kodzie Kliszy po wydaniu 0.10.0 Centrum Ciemni umożliwia parowanie kodem QR z własnego skanera i z aparatu systemowego. Wskaźnik w górnym pasku pokazuje dostępność sparowanej Ciemni, a Ustawienia pozwalają podać adres ręczny lub zapomnieć Ciemnię.

„Wyślij do Ciemni” w Przeglądarce i na pasku zaznaczenia dodaje Paczkę do trwałej Kolejki. Elementy z albumu Prywatne wymagają potwierdzenia. W Ustawieniach można wybrać wysyłkę od razu lub ręcznie z Centrum Ciemni. Wysyłka korzysta z Wi-Fi bez limitu danych, pokazuje postęp w powiadomieniu i może działać po zamknięciu Kliszy. Przerwany plik wznawia od miejsca zapisanego przez Ciemnię. Dopiero po potwierdzeniu odbioru element dostaje znacznik „Na PC”.

Powiadomienie o postępie pozwala wstrzymać Paczkę. Przycisk „Wznów” w Centrum Ciemni podejmuje jej wysyłkę. Klisza powiadamia o potwierdzonym odbiorze i błędach wysyłki. Ustawienia → Powiadomienia prowadzą do kanałów Androida i pozwalają włączyć dodatkowe powiadomienie „Ciemnia dostępna”.

Centrum Ciemni pokazuje stan połączenia, wolne miejsce, folder zapisu i postęp wysyłki. W Kolejce można zmienić tryb, wysłać wybrany element, pominąć go lub usunąć z Kolejki. Historia pokazuje sposób odbioru i pozwala sprawdzić, czy odebrany plik nadal jest na PC, albo przejść do elementu w siatce.

Karty błędów pokazują kod, przyczynę, radę i czas lub warunek ponowienia wysyłki. „Testuj połączenie” sprawdza kolejno sieć, dostęp do Ciemni i stan odbierania. Przepustowość można sprawdzić osobnym przyciskiem. „Kopiuj dziennik” kopiuje do schowka do 500 ostatnich zdarzeń transferu i diagnostyki wraz z danymi wersji i modelem telefonu.

Przeglądarka otwiera element z kafelka, pozwala przesuwać między sąsiadami w kolejności siatki i zamyka się gestem w dół. Zdjęcia można powiększać podwójnym tapnięciem i szczypaniem. GIF i animowany WebP odtwarzają się w pętli, a przytrzymanie zdjęcia ruchomego uruchamia osadzony klip. Filmy czekają na przycisk Odtwórz. Pasek klatek pozwala podejrzeć dowolny moment filmu bez odtwarzania. Można też wyciszyć film i zmienić prędkość, a Przeglądarka zapętla filmy do 30 s i pamięta pozycję w dłuższych.

W Opcjach Przeglądarki można otworzyć Szczegóły, udostępnić element, przekazać go do innej aplikacji lub otworzyć systemowe kadrowanie tapety dla zdjęcia. Szczegóły pokazują metadane pliku i osobne daty z oznaczeniem rozbieżności.

W Przeglądarce i w trybie zaznaczania przycisk Ulubione dodaje lub zdejmuje serce. Siatka pokazuje zapisane serca na kafelkach. Przy mieszanym zaznaczeniu pierwszy tap uzupełnia brakujące serca, a kolejny zdejmuje je z całej grupy.

Znak wodny w Opcjach Przeglądarki i w trybie zaznaczania otwiera edytor tekstu z podglądem i presetami. Klisza zapisuje kopie obok oryginałów. Zapis wielu zdjęć można przerwać, a filmy są pomijane.

Menedżer plików i inne aplikacje mogą otworzyć zdjęcie lub film w Kliszy. Przeglądarka pozwala przesuwać między elementami tego samego albumu, gdy rozpozna otwarty element w indeksie i ma dostęp do sąsiadów. Plik spoza indeksu otwiera się samodzielnie.

Zakładka Albumy pokazuje kolekcje i grupuje foldery w sekcjach Aparat, Moje albumy i Pozostałe. Okładki można przeglądać w dwóch lub trzech kolumnach albo na liście. Wnętrze albumu ma własne sortowanie i korzysta z tej samej gęstości siatki co Zdjęcia. Zrzuty ekranu łączą zdjęcia i nagrania ekranu oraz pozwalają filtrować według aplikacji źródłowej.

„Dodaj do albumu” w zaznaczeniu i Opcjach Przeglądarki pokazuje miniatury, foldery i ostatnio używane cele. W Ustawieniach można wybrać „Pytaj”, „Zawsze przenoś” albo „Zawsze kopiuj”. Okienko w trybie „Pytaj” pokazuje pomijane duplikaty i wolne miejsce. Po operacji przez osiem sekund można ją cofnąć lub przejść do albumu. Wybranie Ulubionych dodaje znaczniki z opcją „Cofnij”.

„Nowy album” jest dostępny w Albumach i w arkuszu „Dodaj do albumu”. Można użyć zaznaczonych elementów, wybrać je z siatki lub zostawić album pusty. Folder w `Pictures` powstaje przy zapisie pierwszego elementu.

Własny folder można przemianować z menu albumu. Opcje Przeglądarki pozwalają zmienić nazwę pliku z zachowaniem rozszerzenia. Okładkę można wybrać z siatki albumu albo ustawić z Przeglądarki. Klisza usuwa pusty własny folder po przeniesieniu ostatniego elementu, a „Cofnij” odtwarza folder razem z ustawieniami albumu.

Menu albumu pozwala ukryć folder w Kliszy lub w całym telefonie. Przy jednym rozpoznanym właścicielu można też ukryć pliki tej aplikacji. Widoczność przywraca się w Ustawieniach w „Ukrytych folderach”. Albumy proponują ukrycie wykrytych folderów pamięci podręcznej, a opcjonalny filtr małych obrazków oczyszcza Wstęgę według wybranego progu.

„Dodaj do albumu” przenosi pliki do Prywatnych na pamięci telefonu. Album otwiera się odciskiem palca lub blokadą ekranu telefonu i zamyka się po wyjściu, wygaszeniu ekranu albo 15 sekundach w tle. „Wyjmij z Prywatnych” pozwala wskazać album docelowy po odblokowaniu. Blokada chroni widok albumu w Kliszy. Pliki są przechowywane bez szyfrowania. Przed przesiadką z Galerii MIUI wyjmij pliki z jej albumu prywatnego, aby Klisza mogła je zobaczyć.

W bieżącym kodzie Kliszy akcja „Usuń” w Przeglądarce i na pasku zaznaczenia przenosi elementy do kosza. Pasek „Przeniesiono do kosza” pozwala wybrać „Cofnij”. Przenoszenie wymaga dostępu do wszystkich plików, a w Prywatnych także odblokowania albumu.

Klisza ostrzega przed usunięciem elementów czekających na wysyłkę lub z błędem. W Ustawieniach → Pliki można rozszerzyć ostrzeżenia na niewysłane elementy z albumów archiwizowanych lub na wszystkie bez odbioru. „Usuń po potwierdzeniu odbioru” od razu przenosi elementy do Kosza. Klisza może je wysłać z Kosza, a retencja rusza po odbiorze. Gdy oczekujący plik zostanie usunięty przez inną aplikację, Kolejka sygnalizuje brak kodem F1.

W menu albumu można włączyć „Archiwizuj w Ciemni”, wysłać brakujące elementy albo przejść przez Sprzątacza, wysyłkę i opcjonalne zwolnienie miejsca. Przy nowych plikach Klisza może wyświetlać przypomnienie na okładce lub wysyłać je automatycznie. Statystyki → Kopia zapasowa pokazują postęp i datę ostatniego potwierdzonego odbioru. Przy pierwszym połączeniu z Ciemnią Klisza odtwarza znaczniki „Na PC” dla dostępnych kopii. W układzie „Według albumu” można po zmianie nazwy albumu zlecić zmianę nazwy folderu także na PC.

Kosz w Albumach pokazuje pozostałe dni i stan Ciemni. „Przywróć” odtwarza oryginalny folder i zachowuje datę pliku. Elementy z Prywatnych są zebrane pod jednym kafelkiem z blokadą. Manifest na każdym wolumenie pozwala odtworzyć wpisy Kosza po ponownej instalacji Kliszy.

W Ustawieniach → Pliki można zmienić retencję Kosza. Klisza ostrzega, jeśli skrócenie terminu od razu usunie część elementów. Przed upływem retencji pokazuje baner i, po uzyskaniu zgody, powiadomienie z akcjami „Otwórz kosz” i „Przywróć wszystkie”. Automatyczne wygasanie pomija elementy czekające na wysyłkę do Ciemni.

„Usuń album” pokazuje liczbę i rozmiar elementów, okres retencji i stan odbioru w Ciemni. Klisza zachowuje folder systemowy lub folder aplikacji oraz pliki spoza siatki. Zaznaczenie w Koszu można usunąć na zawsze albo opróżnić bieżący widok po potwierdzeniu. Usunięcie elementów Prywatnych wymaga odblokowania ich części Kosza.

W Kliszy Statystyki z menu galerii pokazują liczbę zdjęć i filmów, zajmowane miejsce, rekordy z miniaturami oraz informacje o Koszu i podejrzanych datach. Rekord można otworzyć w Przeglądarce albo wskazać w siatce jego albumu. Przełącznik „Uwzględnij ukryte” ma wspólną wartość ze swoim odpowiednikiem w Ustawieniach.

Statystyki pokazują też rzeczywiste formaty elementów, rozdzielczości i klatkaż filmów, modele aparatów, największe foldery oraz źródła zrzutów ekranu. Wykresy obejmują lata, miesiące, dni tygodnia i godziny. Tapnięcie miesiąca przenosi do Wstęgi, a modele aparatów i klatkaż uzupełniają się w tle z widocznym postępem.

Sprzątacz pokazuje osiem kategorii i szacuje, ile miejsca można odzyskać w całej galerii albo w wybranym albumie. W grupach Duplikatów i Podobnych oznacza egzemplarz do zachowania, a tapnięcie miniatury otwiera Przeglądarkę w obrębie grupy. Sugestie można ignorować, pokazać w siatce albumu albo po potwierdzeniu przenieść do kosza. Progi kategorii i czyszczenie listy ignorowanych są w Ustawieniach.

Najnowsze wydanie obu aplikacji jest na stronie [Wydania](https://github.com/NightBossman/Klisza/releases). Bieżący etap i zadania właściciela są w [STATUS.md](STATUS.md), a zmiany w wydaniach w [CHANGELOG.md](CHANGELOG.md).

## Instalacja Ciemni

Ciemnia działa na Windows 10 22H2 i Windows 11 (x86_64) i nie wymaga instalowania Visual C++ Redistributable.

1. Pobierz `ciemnia.exe` z najnowszego wydania na stronie [Wydania](https://github.com/NightBossman/Klisza/releases).
2. Uruchom plik z dowolnego miejsca, np. z folderu Pobrane. Ciemnia kopiuje się do `%LOCALAPPDATA%\Ciemnia\`, włącza autostart, uruchamia zainstalowaną kopię i wita się powiadomieniem.
3. Gdy Windows zapyta o zaporę, zezwól Ciemni na dostęp w sieciach prywatnych.
4. Pliki trafiają domyślnie do `Obrazy\Ciemnia`. Ustawienia, certyfikat, dziennik odbiorów i logi są w `%APPDATA%\Ciemnia\`.

Aktualizacja polega na uruchomieniu nowszego `ciemnia.exe`. Gdy trwa odbieranie, Ciemnia prosi o ponowienie aktualizacji po jego zakończeniu. Polecenie `ciemnia.exe --uninstall` usuwa autostart i program; dane w `%APPDATA%\Ciemnia\` usuwa dopiero po osobnym potwierdzeniu, a odebranych plików nie usuwa nigdy. `ciemnia.exe --version` wypisuje wersję aplikacji i protokołu.

## Ikona Ciemni w Windows

Windows 11 domyślnie ukrywa nowe ikony w obszarze przepełnienia zasobnika. Po uruchomieniu Ciemni kliknij strzałkę obok zegara i przeciągnij jej ikonę na pasek zadań. Możesz też otworzyć **Ustawienia → Personalizacja → Pasek zadań → Inne ikony zasobnika systemowego** i włączyć Ciemnię; nazwy sekcji zależą od wersji Windows. Szczegóły opisuje [pomoc Microsoft](https://support.microsoft.com/pl-pl/windows/experience/personalization/customize-the-taskbar-in-windows).

Prawy przycisk od razu otwiera menu, a lewy otwiera je po upływie czasu dwukliku. Dwuklik otwiera folder zapisu w Eksploratorze. Menu pozwala włączyć lub wstrzymać odbieranie, sparować lub zapomnieć urządzenie, wybrać folder zapisu, układ podfolderów, tryb powiadomień, limit rozmiaru pliku i obsługę duplikatów oraz przełączyć autostart. Wybór nowego folderu nie przenosi plików już odebranych ani rozpoczętych odbiorów.

„Sparuj nowe urządzenie…” otwiera okno z kodem parowania w postaci QR, ważnym przez 5 minut. „O programie Ciemnia” pokazuje wersję aplikacji, protokołu i licencje zależności, a „Otwórz dziennik zdarzeń” otwiera folder logów.

## Struktura

- `docs/` — specyfikacje, decyzje, słownik, plany i mapy testów.
- `assets/` — wzorce ikon i grafiki projektu.
- `android/` — moduły Kliszy, testy i generator Baseline Profile.
- `desktop/` — rdzeń niezależny od Win32 i plik wykonywalny Ciemni.
- `tools/` — generatory ikon, strażnik repozytorium, kontrole buildów oraz narzędzia do testowania protokołu i transferu.

Szczegóły i dozwolone zależności opisuje [struktura repozytorium](docs/struktura.md).

## Dokumentacja

- [Instrukcje pracy](AGENTS.md)
- [Słownik](docs/SLOWNIK.md)
- [Decyzje](docs/DECISIONS.md)
- [Plan pętli 1](docs/plans/LOOP-1.md)
- [Specyfikacja Kliszy](docs/SPEC-KLISZA.md)
- [Specyfikacja Ciemni](docs/SPEC-CIEMNIA.md)
- [Protokół Klisza ↔ Ciemnia](docs/PROTOCOL.md)
- [Testy zgodności protokołu](docs/TESTY-PROTOKOLU.md)
- [Wygląd i język interfejsu](docs/DESIGN.md)
- [Historia zmian](CHANGELOG.md)

## Praca z repozytorium

Po sklonowaniu repozytorium należy włączyć kontrolę przed commitami:

```sh
git config core.hooksPath .githooks
```

Hook uruchamia repo-guard w trybie --staged: sprawdza komentarze, długość STATUS.md i zakazane pliki w indeksie Gita. Generatory Lucide i ICO mają tryb --check, wykonywany także w CI.

Pełna instrukcja instalacji obu aplikacji powstanie w kategorii W, gdy Klisza będzie wysyłać pliki do Ciemni.
