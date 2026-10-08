# STATUS — Klisza / Ciemnia

Wersja: 0.0.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: A4 — Strażnik repozytorium (w toku)

## Kategorie
A ⏳ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A3 (2026-10-08): workspace Rust, manifest i wersja Ciemni, statyczne CRT, szkielety narzędzi; 16 kontroli i 3 próby negatywne przeszły.
- A2 (2026-10-08): szkielet Androida, podpisane APK, warianty testowe, font i ikony; buildy, test JVM i lint przeszły; 4 GitHub Secrets zapisane.
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- A4 → A5 → A6

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Gotowe: repo-guard, 13 testów reguł i 7 testów CLI; build, clippy i kontrola repo przechodzą.
- Pozostało: hook --staged, testy blokady commitów, pełne testy i zamknięcie A4.
- Terminal wymaga uruchomienia poza piaskownicą z powodu błędu przygotowania środowiska.

## Zadania właściciela (najwyżej 5)
- Skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- A3: release/test workspace/fmt/clippy przeszły; verify-rust: 16 kontroli; 3 negatywne odrzuciły konsolę, dynamiczny CRT i błędny manifest.
- ciemnia.exe: 203 264 B, x64/GUI, start i wyjście 0; bez dynamicznego CRT; cargo check rdzenia i narzędzi dla Linuksa przeszedł.
- A2: assembleDebug/assembleRelease/test/lintDebug przeszły; 1 test JVM, 0 błędów lint (15 ostrzeżeń); release podpisany RSA Kliszy.
- Warianty testowe: .benchmark, podpis debug; font wdth 75–100, wght 400–700, tnum; OFL i profile bibliotek obecne w APK.
- POCO X3 Pro: INSTALL_FAILED_USER_RESTRICTED; 3 testy urządzenia, pomiar startu i własny profil czekają na USB.
- GitHub Secrets: KLISZA_KEYSTORE_BASE64, KLISZA_STORE_PASSWORD, KLISZA_KEY_PASSWORD, KLISZA_KEY_ALIAS; zapis potwierdzony 2026-10-08.

## Znane odstępstwa od planu (najwyżej 8)
- D-118: repo-guard jest wdrożony; hook przejściowy wymaga jeszcze przełączenia na indeks Gita (--staged).
- D-116: ikona .ico będzie osadzona przez generator w A6; manifest i zasób wersji są już w pliku Ciemni.
- D-115: szkielet 0.0.0 ma versionCode 1, bo Android odrzuca 0; od 0.1.0 wraca wzór D-008.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
