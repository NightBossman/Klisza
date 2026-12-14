# Bezpieczeństwo

Please do not report security vulnerabilities through public GitHub issues; use “Report a vulnerability” in the Security tab instead.

Proszę nie zgłaszać luk w zabezpieczeniach za pośrednictwem publicznych zgłoszeń w serwisie GitHub. Lukę zgłoś prywatnie: w zakładce **Security** wybierz **Report a vulnerability** albo otwórz [formularz zgłoszenia luki](https://github.com/NightBossman/Klisza/security/advisories/new).

## Wspierane wersje

Poprawki bezpieczeństwa trafiają tylko do najnowszego wydania. Przed zgłoszeniem sprawdź, czy luka występuje w [najnowszej wersji](https://github.com/NightBossman/Klisza/releases/latest).

## Czego się spodziewać

Projekt prowadzi jedna osoba. Odpowiedź przychodzi zwykle w ciągu tygodnia. Potwierdzona luka zostanie naprawiona w kolejnym wydaniu. Jeśli chcesz, w [CHANGELOG.md](CHANGELOG.md) pojawi się podziękowanie dla ciebie.

## Zakres

- Klisza, galeria na Androida.
- Ciemnia, odbiornik na Windows.
- [Protokół Klisza ↔ Ciemnia](docs/PROTOCOL.md): TLS, parowanie kodem QR i połączenia tylko z prywatnymi adresami w sieci lokalnej.

## Poza zakresem

- Telefon z rootem albo zmodyfikowanym systemem.
- Fizyczny dostęp do telefonu lub komputera.
- Właściwości opisane w [README](README.md), np. pliki w Prywatnych przechowywane bez szyfrowania.
- Błędy bibliotek zewnętrznych. Zgłoś je ich autorom. Jeśli Klisza albo Ciemnia używa podatnej wersji biblioteki, napisz o tym tutaj.

## Weryfikacja pobranych plików

Pobieraj `klisza.apk` i `ciemnia.exe` tylko ze strony [Wydania](https://github.com/NightBossman/Klisza/releases). Wszystkie wydania Kliszy są podpisane tym samym kluczem, a Android nie zainstaluje aktualizacji podpisanej innym. Odcisk SHA-256 certyfikatu podpisu APK:

```
9f30882002fbd5c1b2438af4310827de3158773cda2c140f5128e6591250697d
```

Odcisk pokazuje polecenie `apksigner verify --print-certs klisza.apk` z Android SDK Build Tools.

Od wersji 1.1.0 każde wydanie ma atestację pochodzenia: podpisane przez GitHub poświadczenie, że plik zbudował workflow wydania z tego repozytorium. Sprawdzisz je w [GitHub CLI](https://cli.github.com/) w katalogu z pobranymi plikami:

```
gh attestation verify klisza.apk --repo NightBossman/Klisza
gh attestation verify ciemnia.exe --repo NightBossman/Klisza
```

Polecenie kończy się błędem, gdy plik zmieniono po zbudowaniu albo pochodzi spoza tego repozytorium.
