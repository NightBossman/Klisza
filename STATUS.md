# STATUS — Klisza / Ciemnia

Wersja: 0.0.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: A2 — Szkielet Androida (lokalnie zweryfikowany; oczekuje na GitHub Secrets)

## Kategorie
A ⏳ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- Domknięcie A2 → A3 → A4 → A5 → A6

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- A2: moduły, Compose Expressive, font, ikony, R8 i podpisywanie gotowe. Debug/release oraz oba warianty testowe budują się.
- Test JVM, lint, granice modułów (także próba niedozwolonej zależności), podpisy APK i limity komentarzy sprawdzone.
- MIUI blokuje instalację. Trzy testy urządzenia, pomiar startu i własny profil czekają na USB; APK ma profile bibliotek.
- Profil: :app:generateBaselineProfile; pomiar: :benchmark:connectedBenchmarkAndroidTest. Graf zadań sprawdzony.
- Klucz i hasła istnieją w %USERPROFILE%\.klisza\; NIE generować ponownie. Eksport do GitHub Secrets wymaga zgody po blokadzie kontroli.
- Po zapisie Secrets domknąć A2: wynik w planie, wyczyścić Przekazanie, commit/push. Testy telefonu ponowić po odblokowaniu MIUI.

## Zadania właściciela (najwyżej 5)
- Skopiuj keystore i hasła do menedżera haseł.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.
- Zgódź się na zapis klucza i haseł w GitHub Secrets repozytorium NightBossman/Klisza (blokada automatycznej kontroli).

## Pomiary (najwyżej 6 linii)
- A2 (2026-10-08): assembleDebug/assembleRelease/test/lintDebug przeszły; 1 test JVM, 0 błędów lint (15 ostrzeżeń).
- APK release: pakiet pl.nightbosman.klisza, SDK 33/37, podpis RSA Kliszy; oba testowe: .benchmark, podpis debug.
- Font: wdth 75–100, wght 400–700, tnum; licencja OFL i profile bibliotek obecne w APK.
- POCO X3 Pro: INSTALL_FAILED_USER_RESTRICTED; brak pomiarów wydajności i wyników testów urządzenia.

## Znane odstępstwa od planu (najwyżej 8)
- D-111: do A4 działa przejściowy hook; pełny repo-guard jeszcze nie istnieje.
- D-115: szkielet 0.0.0 ma versionCode 1, bo Android odrzuca 0; od 0.1.0 wraca wzór D-008.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.

## Dług techniczny (najwyżej 5)
- brak
