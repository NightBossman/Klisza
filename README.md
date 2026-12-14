# Klisza i Ciemnia

<table>
  <tr>
    <td><img src="docs/img/klisza-icon.png" width="56" alt=""></td>
    <td><strong>Klisza</strong> to galeria zdjęć i filmów na Androida.</td>
    <td><img src="docs/img/ciemnia-icon.png" width="56" alt=""></td>
    <td><strong>Ciemnia</strong> odbiera pliki z Kliszy na komputerze z Windowsem.</td>
  </tr>
</table>

[![Stan buildu CI](https://github.com/NightBossman/Klisza/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/NightBossman/Klisza/actions/workflows/ci.yml)
[![Wersja 1.0.12](https://img.shields.io/badge/wersja-1.0.12-b56a26)](https://github.com/NightBossman/Klisza/releases/tag/v1.0.12)
![Android 13+](https://img.shields.io/badge/Android-13%2B-3d7450)
![Windows 10 i 11](https://img.shields.io/badge/Windows-10%20%2F%2011-3368a1)

Klisza porządkuje zdjęcia i filmy zapisane na telefonie. Gdy chcesz zachować kopię, wysyła wybrane elementy lub nowe pliki z albumów archiwizowanych do Ciemni w sieci lokalnej. Kopie trafiają do wybranego folderu na PC i są dostępne w Eksploratorze plików. Galeria działa samodzielnie, a połączenie z Ciemnią jest potrzebne do wysyłki i sprawdzania kopii.

## Funkcje

### Klisza na Androida

- **Zdjęcia i Przeglądarka.** Wstęga z nagłówkami dat, szybkie przewijanie, siatka 4/8/12 kolumn i zaznaczanie przeciąganiem. Przeglądarka obsługuje zdjęcia ruchome, animowane GIF i WebP oraz filmy z Paskiem klatek i regulacją prędkości. Zdjęcie można skopiować do schowka, także przytrzymując je przez 1,5 s, i wkleić w innej aplikacji.
- **Albumy.** Własne foldery i okładki, liczba elementów dodanych od północy, Ulubione, Zrzuty ekranu, przenoszenie i kopiowanie z opcją „Cofnij”, ukrywanie folderów oraz Znak wodny zapisywany na kopii zdjęcia.
- **Prywatne i Kosz.** Dostęp do Prywatnych przez odcisk palca lub blokadę ekranu telefonu. Pliki w Prywatnych są przechowywane bez szyfrowania. Kosz przywraca element w oryginalnym folderze i ma konfigurowalną retencję.
- **Statystyki i Sprzątacz.** Rekordy galerii, podziały według źródeł i formatów oraz wykresy. Sprzątacz wyszukuje m.in. Duplikaty, Podobne i stare zrzuty ekranu, z podglądem przed przeniesieniem do Kosza.
- **Centrum Ciemni.** Parowanie kodem QR, trwała Kolejka Paczek, Historia, powiadomienia i diagnostyka. Znacznik „Na PC” pojawia się po potwierdzonym odbiorze. Albumy archiwizowane mogą automatycznie wysyłać nowe pliki, a „Usuń po potwierdzeniu odbioru” wstrzymuje retencję w Koszu do czasu odebrania pliku.

### Ciemnia na Windows

- **Zasobnik i parowanie.** Włączanie i wstrzymywanie odbierania, jednorazowy kod QR, nazwa handlowa telefonu, powiadomienia (domyślnie tylko o zakończeniu odbioru, z rodzajem i rozmiarem plików) i opcjonalny autostart.
- **Odbieranie w sieci lokalnej.** Wykrywanie przez mDNS, przesyłanie przez TLS 1.3, wznowienie od zapisanego miejsca, sprawdzenie SHA-256 i deduplikacja.
- **Zapis na PC.** Wybór folderu zapisu i układu podfolderów według daty lub albumu. Dziennik odbiorów pozwala Kliszy sprawdzić, czy kopia nadal jest na dysku.

## Zrzuty ekranu

<table>
  <tr>
    <td><img src="docs/img/klisza-zdjecia.png" width="240" alt="Wstęga ze zdjęciami i filmami w siatce czterech kolumn"></td>
    <td><img src="docs/img/klisza-przegladarka.png" width="240" alt="Pełnoekranowa Przeglądarka ze zdjęciem i paskiem akcji"></td>
    <td><img src="docs/img/klisza-albumy.png" width="240" alt="Zakładka Albumy z kolekcjami i okładkami folderów"></td>
  </tr>
  <tr>
    <td>Zdjęcia</td>
    <td>Przeglądarka</td>
    <td>Albumy</td>
  </tr>
</table>

Zrzuty pochodzą z emulatora Androida 13 z Kliszą z wydania 0.11.0 i danymi z [generatora demonstracyjnego](tools/demo-media/README.md).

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

**Pobierz Kliszę i Ciemnię z tego samego wydania i aktualizuj obie razem.** Pliki `klisza.apk` i `ciemnia.exe` są na stronie [Wydania](https://github.com/NightBossman/Klisza/releases). Do prywatnego repozytorium trzeba zalogować się kontem z dostępem.

### Klisza z wydania GitHub

1. Na telefonie otwórz wybrane wydanie i pobierz `klisza.apk` z sekcji **Assets**.
2. Otwórz APK. Jeśli Android zapyta o zgodę na instalowanie z tego źródła, zezwól aplikacji, z której otwierasz plik.
3. Nowszy podpisany APK instaluj na obecnej Kliszy, aby zachować jej dane.

### Klisza przez Obtainium

1. Zainstaluj [Obtainium z oficjalnego wydania](https://github.com/ImranR98/Obtainium/releases).
2. W Obtainium dodaj aplikację z adresem `https://github.com/NightBossman/Klisza`. Wydanie 1.0.12 jest dostępne w domyślnym trybie wydań stabilnych.
3. Dopóki repozytorium jest prywatne, ustaw w Obtainium token GitHub ograniczony do tego repozytorium, z uprawnieniem **Contents: Read-only**. [Instrukcja Obtainium dla GitHuba](https://wiki.obtainium.imranr.dev/sources/#github)
4. Wybierz **Instaluj** lub **Aktualizuj**. Przy pierwszej instalacji Android może poprosić o zgodę na instalowanie APK przez Obtainium.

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

W **Centrum Ciemni** wybierz **Testuj połączenie**, aby sprawdzić sieć, dostęp do Ciemni i stan odbierania. **Kopiuj dziennik** zbiera ostatnie zdarzenia potrzebne do diagnozy. Kody w Kliszy są wyświetlane bez prefiksu `E-`.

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
| [`assets/`](assets/) | Źródła ikon i obrazu podglądu repozytorium. |
| [`docs/`](docs/) | Specyfikacje, decyzje, dokumentacja testów i plan prac. |

## Dokumentacja i pętle

Prace są podzielone na pętle, kategorie oraz etapy z warunkami ukończenia i listami kontrolnymi właściciela. [STATUS.md](STATUS.md) wskazuje bieżący etap, [plan pętli 1](docs/plans/LOOP-1.md) opisuje zakres, a [CHANGELOG.md](CHANGELOG.md) zbiera zmiany widoczne w wydaniach.

[Raport zgodności pętli 1](docs/plans/LOOP-1-RAPORT.md) łączy wymagania z testami, próbami odbioru i wynikami pomiarów.

- [Specyfikacja Kliszy](docs/SPEC-KLISZA.md), [specyfikacja Ciemni](docs/SPEC-CIEMNIA.md) i [testy protokołu](docs/TESTY-PROTOKOLU.md)
- [Wygląd i język interfejsu](docs/DESIGN.md), [słownik](docs/SLOWNIK.md) i [decyzje](docs/DECISIONS.md)
- [Instrukcje pracy w repozytorium](AGENTS.md) i [struktura modułów](docs/struktura.md)

### Ustawienia GitHuba dla właściciela

1. Na stronie repozytorium wybierz koło zębate obok **About**. Wpisz opis `Klisza — galeria na Androida. Ciemnia — domowy odbiornik zdjęć i filmów na Windows.` i dodaj tematy `android`, `kotlin`, `jetpack-compose`, `photo-gallery`, `windows`, `rust` i `local-network`. [Pomoc GitHuba dotycząca tematów](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/classifying-your-repository-with-topics)
2. Pobierz [obraz podglądu 1280 × 640](assets/social/social-preview.png). W **Settings → General → Social preview** wybierz **Edit → Upload an image…** i wskaż plik PNG. [Pomoc GitHuba dotycząca obrazu podglądu](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/customizing-your-repositorys-social-media-preview)

## Licencja i podziękowania

Wszelkie prawa do projektu zastrzeżone. [LICENSE](LICENSE)

Podziękowania dla autorów Lucide i Feather za ikony, Instrument Sans za krój pisma oraz twórców bibliotek i narzędzi użytych w obu aplikacjach. [Licencje i źródła zależności](THIRD_PARTY_NOTICES.md)
