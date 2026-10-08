# STATUS — Klisza / Ciemnia

Wersja: 0.0.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: A3 — Szkielet Rust (w toku)

## Kategorie
A ⏳ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A2 (2026-10-08): szkielet Androida, podpisane APK, warianty testowe, font i ikony; buildy, test JVM i lint przeszły; 4 GitHub Secrets zapisane.
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- A3 → A4 → A5 → A6

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Utworzono workspace, manifest i zasoby wersji Ciemni oraz szkielety narzędzi (D-116–D-117).
- Build release i testy pakietów Ciemni przeszły; dumpbin nie wykazał dynamicznego CRT.

- Pozostały automatyczna weryfikacja artefaktu i granic pakietów, pełne testy oraz zakończenie A3.

## Zadania właściciela (najwyżej 5)
- Skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- A2: assembleDebug/assembleRelease/test/lintDebug przeszły; 1 test JVM, 0 błędów lint (15 ostrzeżeń).
- APK release: pakiet pl.nightbosman.klisza, SDK 33/37, podpis RSA Kliszy; oba testowe: .benchmark, podpis debug.
- Font: wdth 75–100, wght 400–700, tnum; licencja OFL i profile bibliotek obecne w APK.
- POCO X3 Pro: INSTALL_FAILED_USER_RESTRICTED; 3 testy urządzenia, pomiar startu i własny profil czekają na USB.
- GitHub Secrets: KLISZA_KEYSTORE_BASE64, KLISZA_STORE_PASSWORD, KLISZA_KEY_PASSWORD, KLISZA_KEY_ALIAS; zapis potwierdzony 2026-10-08.

## Znane odstępstwa od planu (najwyżej 8)
- D-111: do A4 działa przejściowy hook; pełny repo-guard jeszcze nie istnieje.
- D-115: szkielet 0.0.0 ma versionCode 1, bo Android odrzuca 0; od 0.1.0 wraca wzór D-008.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
