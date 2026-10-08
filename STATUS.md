# STATUS — Klisza / Ciemnia

Wersja: 0.0.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: A2 — Szkielet Androida (w toku)

## Kategorie
A ⏳ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- A2 → A3 → A4 → A5 → A6

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- A2: utworzono moduły Androida, wrapper, Compose Expressive, font, ikony i konfigurację podpisywania.
- Debug i podpisany release budują się; test core:model i kontrola granic modułów przeszły. Zostały testy końcowe/lint i push.
- MIUI odrzuciło instalację (INSTALL_FAILED_USER_RESTRICTED); testy urządzenia i generowanie profilu czekają na opcje USB.
- Klucz i hasła istnieją już w %USERPROFILE%\.klisza\; NIE generować ich ponownie.
- Wysłanie klucza i haseł do GitHub Secrets odrzucone przez automatyczną kontrolę; wymaga osobnej zgody właściciela.

## Zadania właściciela (najwyżej 5)
- Skopiuj keystore i hasła do menedżera haseł.
- Włącz w MIUI „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)”; instalacja przez adb została zablokowana.
- Zgódź się na zapis klucza i haseł w GitHub Secrets repozytorium NightBossman/Klisza (blokada automatycznej kontroli).

## Pomiary (najwyżej 6 linii)
- Środowisko: JDK 21, SDK API 37.0 i Build-Tools 37.0.0; POCO X3 Pro, Android 13, autoryzowany.
- Font Instrument Sans: wdth 75–100, wght 400–700, tnum obecne; SHA-256 w THIRD_PARTY_NOTICES.md.

## Znane odstępstwa od planu (najwyżej 8)
- D-111: do A4 działa przejściowa kontrola hooka; pełny repo-guard jeszcze nie istnieje.
- D-115: szkielet 0.0.0 ma versionCode 1, bo Android odrzuca 0; od 0.1.0 wraca wzór D-008.

## Dług techniczny (najwyżej 5)
- brak
