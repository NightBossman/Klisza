# STATUS — Klisza / Ciemnia

Wersja: 0.1.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: P1 — Kontrakt w kodzie (nierozpoczęty)

## Kategorie
A ✅ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A6 (2026-10-09): przypięte 46 SVG Lucide i znak Ciemni → Compose; 11 ICO i 2 PNG; kontrola zmian generatorów w CI; Fundament wydany jako v0.1.0 (D-120).
- A5 (2026-10-08): zielone CI Android/Windows/Linux; podpisana para w próbnym wydaniu odebrana i usunięta wraz z tagiem; 22 testy reguł wydań (D-119).
- A4 (2026-10-08): repo-guard i hook indeksu Gita; 23 testy przeszły, w tym 5 rzeczywistych blokad commitów; release/test/fmt/clippy i strażnik bez błędów.
- A3 (2026-10-08): workspace Rust, manifest i wersja Ciemni, statyczne CRT, szkielety narzędzi; 16 kontroli i 3 próby negatywne przeszły.
- A2 (2026-10-08): szkielet Androida, podpisane APK, warianty testowe, font i ikony; buildy, test JVM i lint przeszły; 4 GitHub Secrets zapisane.
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- P1 → P2

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- brak

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie i zielone CI; wydanie v0.1.0 zawiera klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- A6: 34 testy Rust (11 generatorów) i 4 testy JVM; pełne buildy Android/Rust, lint/fmt/clippy, repo-guard oraz oba --check przeszły.
- A6: 9 kontroli CLI, w tym 5 odrzuconych zmian/braków; 7 klatek ikony identycznych w ICO i PE; 9 kontroli Rust/PE i 22 reguł wydań przeszły.
- CI 37869248303 i Release 37869251077 zielone: generatory zgodne bajtowo na Windows/Linux, podpisany APK, komplet plików w pre-release v0.1.0.
- Wydanie 0.1.0: APK 1 277 569 B, versionCode 100, podpis zgodny z lokalnym; ciemnia.exe 225 792 B / limit 10 000 000 B, ikona PE sprawdzona także w pobranym pliku.
- A2: APK zawiera profile bibliotek; własny profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
