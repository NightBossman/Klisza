# STATUS — Klisza / Ciemnia

Wersja: 0.0.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: A5 — CI i wydania (w toku)

## Kategorie
A ⏳ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A4 (2026-10-08): repo-guard i hook indeksu Gita; 23 testy przeszły, w tym 5 rzeczywistych blokad commitów; release/test/fmt/clippy i strażnik bez błędów.
- A3 (2026-10-08): workspace Rust, manifest i wersja Ciemni, statyczne CRT, szkielety narzędzi; 16 kontroli i 3 próby negatywne przeszły.
- A2 (2026-10-08): szkielet Androida, podpisane APK, warianty testowe, font i ikony; buildy, test JVM i lint przeszły; 4 GitHub Secrets zapisane.
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- A5 → A6

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Workflow CI i wydań, podpisywanie, limit 10 MB i 22 testy reguł gotowe; lokalne buildy przeszły (D-119).
- Linux CI przeszedł; poprawiono ścieżkę sdkmanager, ID pakietu android-37.0 oraz dane testu hooka z CRLF. Testy modułu przeszły.
- Pozostało: pełne zielone CI, próba v0.0.1-test, weryfikacja plików i usunięcie próby.

## Zadania właściciela (najwyżej 5)
- Skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- A4: 13 testów reguł i 10 integracyjnych; hook odrzucił 4 linie komentarza w kt/kts/rs, 61 linii STATUS.md oraz jks; sprawdza indeks przy częściowych zmianach.
- A3: 16 kontroli i 3 próby negatywne; ciemnia.exe 203 264 B, x64/GUI, start 0, statyczne CRT; cargo check rdzenia i narzędzi dla Linuksa przeszedł.
- A2: assembleDebug/assembleRelease/test/lintDebug przeszły; 1 test JVM, 0 błędów lint (15 ostrzeżeń); release podpisany RSA Kliszy.
- Warianty testowe: .benchmark, podpis debug; font wdth 75–100, wght 400–700, tnum; OFL i profile bibliotek obecne w APK.
- POCO X3 Pro: INSTALL_FAILED_USER_RESTRICTED; 3 testy urządzenia, pomiar startu i własny profil czekają na USB.
- GitHub Secrets: KLISZA_KEYSTORE_BASE64, KLISZA_STORE_PASSWORD, KLISZA_KEY_PASSWORD, KLISZA_KEY_ALIAS; zapis potwierdzony 2026-10-08.

## Znane odstępstwa od planu (najwyżej 8)
- D-116: ikona .ico będzie osadzona przez generator w A6; manifest i zasób wersji są już w pliku Ciemni.
- D-115: szkielet 0.0.0 ma versionCode 1, bo Android odrzuca 0; od 0.1.0 wraca wzór D-008.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
