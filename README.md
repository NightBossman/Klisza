<h1>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/img/banner-dark.png">
  <img src="docs/img/banner-light.png" width="100%" alt="Klisza i Ciemnia. Galeria zdjęć i filmów na Androida i jej domowy odbiornik na Windows">
</picture>
</h1>

[![Stan buildu CI](https://github.com/NightBossman/Klisza/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/NightBossman/Klisza/actions/workflows/ci.yml)
[![Wersja 1.1.5](https://img.shields.io/badge/wersja-1.1.5-b56a26)](https://github.com/NightBossman/Klisza/releases/tag/v1.1.5)
![Android 13+](https://img.shields.io/badge/Android-13%2B-3d7450)
![Windows 10 i 11](https://img.shields.io/badge/Windows-10%20%2F%2011-3368a1)
[![Licencja GPL-3.0-or-later](https://img.shields.io/badge/licencja-GPL--3.0--or--later-6b5e52)](LICENSE)

**Klisza** to galeria zdjęć i filmów na Androida, a **Ciemnia** odbiera z niej pliki na komputerze z Windowsem. Klisza porządkuje zdjęcia i filmy zapisane na telefonie. Gdy chcesz zachować kopię, wysyła wybrane elementy lub nowe pliki z albumów archiwizowanych do Ciemni w sieci lokalnej. Kopie trafiają do wybranego folderu na PC i są dostępne w Eksploratorze plików. Galeria działa samodzielnie, a połączenie z Ciemnią jest potrzebne do wysyłki i sprawdzania kopii.

Na [stronie projektu](https://nightbossman.github.io/Klisza/) wybierz kadr na pasku filmu i wypróbuj wysyłkę do Ciemni. Pokaz działa w przeglądarce bez dostępu do Twoich zdjęć. Znajdziesz tam też ekrany obu aplikacji i przyciski pobierania najnowszego wydania.

## Funkcje

### Klisza na Androida

- **Zdjęcia i Przeglądarka.** Wstęga z nagłówkami dat, uchwyt szybkiego przewijania z dymkiem daty, siatka 4/8/12 kolumn zmieniana szczypaniem oraz zaznaczanie przeciąganiem (w tym zbiorcze udostępnianie). Przeglądarka obsługuje zdjęcia ruchome, animowane GIF i WebP oraz filmy z Paskiem klatek i regulacją prędkości. Przeciągnięcie w górę otwiera Szczegóły, a zdjęcie można skopiować do schowka opcją „Kopiuj” albo przytrzymując je przez 1,5 s.
- **Albumy.** Sekcja „Aparat, filmy i zrzuty”, własne foldery i okładki, liczba elementów dodanych od północy, Ulubione, sortowanie w kolekcjach, „Dodaj album”, przenoszenie i kopiowanie z opcją „Cofnij”, ukrywanie folderów (także podpowiedź ukrycia pamięci podręcznej aplikacji) oraz Znak wodny zapisywany na kopii zdjęcia.
- **Prywatne i Kosz.** Dostęp do Prywatnych przez odcisk palca lub blokadę ekranu telefonu. Pliki w Prywatnych są przechowywane bez szyfrowania. Kosz przywraca element w oryginalnym folderze i ma konfigurowalną retencję.
- **Statystyki i Sprzątacz.** Rekordy galerii, podziały według źródeł i formatów oraz wykresy. Sprzątacz wyszukuje Duplikaty, Podobne, Duże i nieotwierane, Stare zrzuty ekranu, Bardzo ciemne, Rozmazane, Malutkie obrazki i Największe filmy, z podglądem przed przeniesieniem do Kosza.
- **Centrum Ciemni.** Parowanie kodem QR, także zeskanowanym aparatem systemowym, trwała Kolejka Paczek, Historia, powiadomienia, „Testuj połączenie” i Dziennik zdarzeń. Znacznik „Na PC” pojawia się po potwierdzonym odbiorze. Albumy archiwizowane mogą automatycznie wysyłać nowe pliki, a „Usuń po potwierdzeniu odbioru” wstrzymuje retencję w Koszu do czasu odebrania pliku. „Rozłącz Kliszę” usuwa sparowanie.

### Ciemnia na Windows

- **Zasobnik i parowanie.** Włączanie i wstrzymywanie odbierania, jednorazowy kod QR, nazwa handlowa telefonu, powiadomienia (domyślnie tylko o zakończeniu odbioru, z rodzajem i rozmiarem plików) i opcjonalny autostart.
- **Odbieranie w sieci lokalnej.** Wykrywanie przez mDNS, przesyłanie przez TLS 1.3, wznowienie od zapisanego miejsca, sprawdzenie SHA-256 i deduplikacja.
- **Zapis na PC.** Wybór folderu zapisu i układu podfolderów według daty lub albumu. Dziennik odbiorów pozwala Kliszy sprawdzić, czy kopia nadal jest na dysku.

## Zrzuty ekranu

### Klisza

<table>
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/klisza-zdjecia-dark.png"><img src="docs/img/klisza-zdjecia-light.png" width="230" alt="Zakładka Zdjęcia: wstęga z nagłówkami dni, siatka czterech kolumn i znaczniki Na PC"></picture><br>Zdjęcia</td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/klisza-albumy-dark.png"><img src="docs/img/klisza-albumy-light.png" width="230" alt="Zakładka Albumy: skróty Ulubione, Prywatne, Dodaj album i Kosz oraz okładki albumów"></picture><br>Albumy</td>
    <td align="center"><img src="docs/img/klisza-przegladarka.png" width="230" alt="Przeglądarka: zdjęcie na całym ekranie z datą, źródłem i dolnym paskiem akcji"><br>Przeglądarka</td>
  </tr>
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/klisza-sprzatacz-dark.png"><img src="docs/img/klisza-sprzatacz-light.png" width="230" alt="Sprzątacz: miejsce do odzyskania i kategorie Duplikaty, Podobne, Bardzo ciemne, Rozmazane i Malutkie obrazki"></picture><br>Sprzątacz</td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/klisza-statystyki-dark.png"><img src="docs/img/klisza-statystyki-light.png" width="230" alt="Statystyki: liczby, rekordy i podziały galerii"></picture><br>Statystyki</td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/klisza-centrum-dark.png"><img src="docs/img/klisza-centrum-light.png" width="230" alt="Centrum Ciemni: okno ciemni z połączonym komputerem, Kolejka i Historia z odebraną Paczką"></picture><br>Centrum Ciemni</td>
  </tr>
</table>

### Ciemnia

<table>
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/img/ciemnia-parowanie-dark.png"><img src="docs/img/ciemnia-parowanie-light.png" width="300" alt="Okno Sparuj Kliszę z kodem QR, nazwą komputera, adresami, portem i odliczaniem"></picture><br>Okno parowania</td>
    <td align="center"><img src="docs/img/ciemnia-menu.png" width="277" alt="Menu zasobnika Ciemni z odbieraniem, folderem zapisu, ustawieniami i parowaniem"><br>Menu zasobnika</td>
  </tr>
</table>

Zrzuty pokazują jasny albo ciemny motyw, zależnie od motywu GitHuba. Klisza pochodzi z wydania 1.0.12 na emulatorze Androida 13 z danymi z [generatora demonstracyjnego](tools/demo-media/README.md), a Przeglądarka jest zawsze ciemna. Okno parowania i menu Ciemni rysują testy z przykładową nazwą komputera, adresami, folderem i telefonem.

## Architektura

```mermaid
flowchart LR
    subgraph Android["Android · Klisza"]
        direction TB
        Library["MediaStore i pliki"] --> Index["Indeks Room"]
        Index --> Gallery["Galeria w Jetpack Compose"]
        Gallery --> Queue["Kolejka Paczek i WorkManager"]
    end
    subgraph Windows["Windows · Ciemnia"]
        direction TB
        Receiver["Odbiornik w Rust"] --> Folder["Folder zapisu"]
        Receiver --> Journal["Dziennik odbiorów"]
    end
    Queue -->|"Paczki przez TLS 1.3"| Receiver
    Receiver -->|"Potwierdzenia odbioru"| Queue
    Receiver -.->|"Wykrywanie przez mDNS"| Queue
```

Przy parowaniu Klisza zapamiętuje odcisk certyfikatu Ciemni. Zasady wykrywania, parowania i wznowienia opisuje [protokół Klisza ↔ Ciemnia](docs/PROTOCOL.md).

## Wymagania

- **Klisza** wymaga Androida 13 lub nowszego.
- **Ciemnia** działa na Windows 10 22H2 i Windows 11 (x86_64). Pakiet Visual C++ Redistributable jest zbędny.
- **Transfer** wymaga wspólnej sieci lokalnej. Telefon korzysta z Wi-Fi bez limitu danych. Komputer może być połączony z tą samą siecią przewodowo.

## Instalacja i aktualizacja

**Pobierz Kliszę i Ciemnię z tego samego wydania i aktualizuj obie razem.** Pliki `klisza.apk` i `ciemnia.exe` są na stronie [Wydania](https://github.com/NightBossman/Klisza/releases). Jak sprawdzić pobrany APK, opisuje [SECURITY.md](SECURITY.md#weryfikacja-pobranych-plików). Od wersji 1.1.0 pochodzenie obu plików potwierdza też [GitHub CLI](https://cli.github.com/):

```powershell
gh attestation verify klisza.apk --repo NightBossman/Klisza
gh attestation verify ciemnia.exe --repo NightBossman/Klisza
```

### Klisza z wydania GitHub

1. Na telefonie otwórz wybrane wydanie i pobierz `klisza.apk` z sekcji **Assets**.
2. Otwórz APK. Jeśli Android zapyta o zgodę na instalowanie z tego źródła, zezwól aplikacji, z której otwierasz plik.
3. Nowszy podpisany APK instaluj na obecnej Kliszy, aby zachować jej dane.

### Klisza przez Obtainium

1. Zainstaluj [Obtainium z oficjalnego wydania](https://github.com/ImranR98/Obtainium/releases).
2. W Obtainium dodaj aplikację z adresem `https://github.com/NightBossman/Klisza`. Obtainium pobiera najnowsze wydanie stabilne bez tokenu GitHuba.
3. Wybierz **Instaluj** lub **Aktualizuj**. Przy pierwszej instalacji Android może poprosić o zgodę na instalowanie APK przez Obtainium.

### Klisza przez ADB

Zainstaluj [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools), włącz **Debugowanie USB**, podłącz telefon i zaakceptuj komunikat o zaufaniu do komputera. Polecenia uruchom w katalogu z pobranym APK.

```powershell
adb devices
adb install -r klisza.apk
```

Na Xiaomi przed instalacją sprawdź opcje z sekcji [MIUI](#miui). Potwierdź instalację na ekranie telefonu, gdy system wyświetli monit. [Dokumentacja ADB](https://developer.android.com/tools/adb)

### Ciemnia z wydania GitHub

1. Pobierz i uruchom `ciemnia.exe`. Ciemnia kopiuje się do `%LOCALAPPDATA%\Ciemnia\`, włącza autostart i uruchamia zainstalowaną kopię.
2. Jeżeli SmartScreen zgłosi nierozpoznaną aplikację, upewnij się, że plik pochodzi z właściwego wydania. Jeśli Windows daje taką możliwość, wybierz **Więcej informacji → Uruchom mimo to**. [Dokumentacja SmartScreen](https://learn.microsoft.com/windows/apps/package-and-deploy/smartscreen-reputation)
3. Gdy Windows pyta o dostęp do sieci, zezwól Ciemni w sieciach prywatnych. Domyślny folder zapisu to `Obrazy\Ciemnia`. Ustawienia i dzienniki znajdziesz w `%APPDATA%\Ciemnia\`. [Pomoc dotycząca Zapory Windows](https://support.microsoft.com/en-us/windows/security/firewall/risks-of-allowing-apps-through-windows-firewall)

Żeby zaktualizować Ciemnię, zakończ odbieranie i uruchom nowszy `ciemnia.exe`. Polecenie `ciemnia.exe --uninstall` usuwa program, autostart i nazwę nadawcy powiadomień zapisaną w rejestrze. O usunięcie ustawień pyta osobno, a odebrane pliki pozostają w folderze zapisu.

## Pierwsze uruchomienie i parowanie

1. Otwórz Kliszę. Nadaj dostęp do zdjęć i filmów. **Dostęp do wszystkich plików** jest potrzebny m.in. do Kosza, Prywatnych i zmiany nazw folderów. W kroku **Które foldery są twoje?** wskaż własne foldery i poczekaj na przygotowanie galerii.
2. Jeśli przechodzisz z Galerii MIUI, Klisza zobaczy zwykłe zdjęcia i filmy z pamięci współdzielonej. Wyjmij wcześniej zdjęcia z prywatnego albumu Galerii MIUI do zwykłego folderu. W Kliszy możesz potem dodać je do Prywatnych.
3. Kliknij ikonę Ciemni przy zegarze Windows i wybierz **Sparuj nowe urządzenie…**. Jeśli ikony nie widać, rozwiń ukryte ikony strzałką obok zegara.
4. W Kliszy otwórz **Centrum Ciemni → Skanuj kod**, zeskanuj kod QR i wybierz **Sparuj** po sprawdzeniu nazwy komputera. Możesz też zeskanować kod aparatem systemowym i otworzyć go w Kliszy. Kod jest ważny 5 minut.
5. Otwórz zdjęcie demonstracyjne w Przeglądarce i wybierz **Wyślij do Ciemni**. W trybie ręcznym użyj **Wyślij kolejkę** w Centrum Ciemni. Po odbiorze sprawdź znacznik **Na PC** i plik w folderze zapisu.

Aby odłączyć telefon od komputera, wybierz w **Centrum Ciemni** przycisk **Rozłącz Kliszę** i potwierdź. Ciemnia zapomni telefon, a przed kolejną wysyłką trzeba go sparować ponownie. To samo robi **Ustawienia → Ciemnia → Zapomnij Ciemnię**.

Windows 11 domyślnie umieszcza nowe ikony aplikacji wśród ukrytych ikon. Aby ikona Ciemni była zawsze widoczna, rozwiń ukryte ikony strzałką i przeciągnij ikonę Ciemni obok zegara. [Pomoc Microsoft dotycząca paska zadań](https://support.microsoft.com/en-us/windows/experience/personalization/customize-the-taskbar-in-windows)

## MIUI

W czasie pierwszego uruchomienia Klisza prowadzi do trzech ustawień. Włącz **Autostart**, wybierz dla baterii **Bez ograniczeń** i włącz **powiadomienia wyskakujące**, w tym dla kanału **Błędy wysyłania**. Zaznacz w Kliszy potwierdzenie każdego ustawienia po jego sprawdzeniu.

Przy instalacji przez ADB na Xiaomi w opcjach programistycznych sprawdź **Instaluj przez USB**. Do sterowania telefonem przez ADB może być też potrzebne **Debugowanie USB (ustawienia zabezpieczeń)**. Na MIUI 14 włączenie tych opcji wymaga zalogowania do konta Mi. Jeżeli instalacja została odrzucona, sprawdź także, czy monit na telefonie został potwierdzony na czas.

## Rozwiązywanie problemów

W **Centrum Ciemni** wybierz **Testuj połączenie**, aby sprawdzić sieć, dostęp do Ciemni i stan odbierania. **Dziennik zdarzeń** w menu ⋮ i jego **Kopiuj dziennik** zbierają ostatnie zdarzenia potrzebne do diagnozy. Kody w Kliszy są wyświetlane bez prefiksu `E-`.

| Kod w Kliszy | Co sprawdzić |
|---|---|
| N1, N2 | Połącz telefon z domowym Wi-Fi. Jeśli korzystasz z VPN, zezwól w nim na ruch w sieci lokalnej. |
| N3, N4 | Sprawdź, czy komputer działa, Ciemnia odbiera, a zapora dopuszcza ją w sieciach prywatnych. Gdy wykrywanie nie działa, użyj **Ustawienia → Ciemnia → Adres ręczny**. |
| N5 | Przywróć połączenie. Klisza może wznowić wysyłkę od miejsca przerwania. |
| S1, S2, S4 | Jeśli zmieniła się tożsamość zaufanej Ciemni, parowanie usunięto albo kod wygasł, otwórz nowy kod na właściwym PC i sparuj ponownie. |
| S3 | Zaktualizuj Kliszę i Ciemnię z tego samego wydania. |
| C1–C4 | Sprawdź, czy odbieranie jest włączone, a folder zapisu ma wolne miejsce i pozwala zapisywać pliki. |
| F1 | Wyślij aktualną wersję elementu lub usuń poprzednią z Kolejki. |

Pełne znaczenie kodów i warunki wznowienia są w [katalogu błędów protokołu](docs/PROTOCOL.md#9-katalog-błędów).

## Budowanie ze źródeł

Polecenia poniżej uruchom w PowerShellu 7 z katalogu głównego repozytorium. Klisza wymaga JDK 21, Android SDK 37 i Build Tools 37.0.0. Ciemnia wymaga MSVC Build Tools i Windows SDK. Rust i Gradle używają wersji przypiętych w repozytorium. [Konfiguracja środowiska i podpisywanie](docs/struktura.md#budowanie-androida-od-a2)

```powershell
git config core.hooksPath .githooks

pwsh -NoProfile -File tools/run-local.ps1 gradle -q --console=plain assembleDebug test verifyModuleBoundaries :app:lintDebug
pwsh -NoProfile -File tools/run-local.ps1 cargo build -q --locked --release -p ciemnia
pwsh -NoProfile -File tools/run-local.ps1 cargo test -q --locked --workspace
pwsh -NoProfile -File tools/run-local.ps1 cargo run -q --locked -p repo-guard
```

Debug APK powstaje w `android/app/build/outputs/apk/debug/`, a Ciemnia w `target/release/ciemnia.exe`. Androidowe `assembleRelease` wymaga klucza podpisującego. Do aktualizacji zainstalowanej Kliszy użyj podpisanego APK z wydania.

## Struktura repozytorium

| Katalog | Zawartość |
|---|---|
| [`android/`](android/) | Klisza, moduły Kotlin i Compose, testy oraz Baseline Profile. |
| [`desktop/`](desktop/) | Ciemnia, przenośny rdzeń odbiornika i integracja z Windowsem. |
| [`tools/`](tools/) | Generatory, strażnik repozytorium i narzędzia do prób protokołu. |
| [`assets/`](assets/) | Źródła ikon, banerów README i obrazu podglądu repozytorium. |
| [`site/`](site/) | Strona projektu na GitHub Pages: HTML, CSS, font i kopie grafik. |
| [`docs/`](docs/) | Specyfikacje, decyzje, dokumentacja testów i plan prac. |

## Dokumentacja i pętle

Prace są podzielone na pętle, kategorie oraz etapy z warunkami ukończenia i listami kontrolnymi właściciela. [STATUS.md](STATUS.md) wskazuje bieżący etap, a [plan pętli 2](docs/plans/LOOP-2.md) opisuje bieżący zakres. [Plan pętli 1](docs/plans/LOOP-1.md) opisuje pierwszą wersję, a [CHANGELOG.md](CHANGELOG.md) zbiera zmiany widoczne w wydaniach.

[Raport zgodności pętli 1](docs/plans/LOOP-1-RAPORT.md) łączy wymagania z testami, próbami odbioru i wynikami pomiarów.

- [Specyfikacja Kliszy](docs/SPEC-KLISZA.md), [specyfikacja Ciemni](docs/SPEC-CIEMNIA.md) i [testy protokołu](docs/TESTY-PROTOKOLU.md)
- [Wygląd i język interfejsu](docs/DESIGN.md), [słownik](docs/SLOWNIK.md) i [decyzje](docs/DECISIONS.md)
- [Instrukcje pracy w repozytorium](AGENTS.md) i [struktura modułów](docs/struktura.md)

## Zgłoszenia

Błąd albo propozycję zgłoś w zakładce [Issues](https://github.com/NightBossman/Klisza/issues/new/choose), wybierając formularz **Błąd** lub **Propozycja**. Nie wklejaj prywatnych danych: nazw plików i albumów, adresów IP, nazw sieci ani zdjęć. Projekt prowadzi jedna osoba, dlatego pull requesty spoza projektu nie są przyjmowane.

## Bezpieczeństwo

Luk w zabezpieczeniach nie zgłaszaj publicznie. Sposób prywatnego zgłoszenia, zakres i odcisk certyfikatu podpisu APK opisuje [SECURITY.md](SECURITY.md).

## Licencja i podziękowania

Klisza i Ciemnia są wolnym oprogramowaniem na licencji GNU General Public License w wersji 3 lub dowolnej późniejszej (GPL-3.0-or-later). Pełny tekst licencji jest w pliku [LICENSE](LICENSE).

Podziękowania dla autorów Lucide i Feather za ikony, Instrument Sans za krój pisma oraz twórców bibliotek i narzędzi użytych w obu aplikacjach. [Licencje i źródła zależności](THIRD_PARTY_NOTICES.md)
