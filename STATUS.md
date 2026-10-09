# STATUS — Klisza / Ciemnia

Wersja: 0.1.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: A6 — Generatory (w toku)

## Kategorie
A ⏳ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- A5 (2026-10-08): zielone CI Android/Windows/Linux; podpisana para w próbnym wydaniu odebrana i usunięta wraz z tagiem; 22 testy reguł wydań (D-119).
- A4 (2026-10-08): repo-guard i hook indeksu Gita; 23 testy przeszły, w tym 5 rzeczywistych blokad commitów; release/test/fmt/clippy i strażnik bez błędów.
- A3 (2026-10-08): workspace Rust, manifest i wersja Ciemni, statyczne CRT, szkielety narzędzi; 16 kontroli i 3 próby negatywne przeszły.
- A2 (2026-10-08): szkielet Androida, podpisane APK, warianty testowe, font i ikony; buildy, test JVM i lint przeszły; 4 GitHub Secrets zapisane.
- A1 (2026-10-07): dokumenty, README, historia main, hook i prywatne repozytorium GitHub; 4 kontrole hooka przeszły.

## Następne
- A6 → P1

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Generatory Lucide i ICO/PNG działają; 11 testów oraz kompilacja modułu Compose przeszły (D-120).
- Ciemnia ma osadzoną ikonę; źródła Lucide i licencje są przypięte, wyniki generowane są w repo.
- CI sprawdza generatory na Windows/Linux; 9 kontroli CLI (5 negatywnych), 3 testy Compose i kontrola 7 klatek PE przeszły.
- Wersja 0.1.0/kod 100 gotowa: pełne buildy/testy Android/Rust, lint/fmt/clippy i repo-guard przeszły.
- Zostało: git push, tag v0.1.0, odbiór zdalnego CI/wydania i zamknięcie kategorii A.

## Zadania właściciela (najwyżej 5)
- Skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- A5: CI 37775021376 i Release 37775092682 zielone; 23 testy Rust i 22 testy wydań na obu systemach, 9 kontroli PE; Android build/test/lint i podpis poprawne.
- Próba A5: klisza.apk 1 275 925 B, stały certyfikat zgodny z lokalnym; ciemnia.exe 203 264 B / limit 10 000 000 B. Wydanie i tag v0.0.1-test usunięte.
- A4: 13 testów reguł i 10 integracyjnych; hook blokuje 4 linie komentarza w kt/kts/rs, 61 linii STATUS.md i jks; w A5 dane testu uodporniono na checkout CRLF.
- A3: 16 kontroli i 3 próby negatywne; ciemnia.exe x64/GUI, start 0, statyczne CRT; rdzeń i narzędzia kompilują się dla Linuksa.
- A2: buildy debug/release/testowe, test JVM i lint przeszły; font i profile bibliotek w APK; cztery GitHub Secrets zapisane i użyte w A5.
- POCO X3 Pro: INSTALL_FAILED_USER_RESTRICTED; 3 testy urządzenia, pomiar startu i własny profil czekają na USB.

## Znane odstępstwa od planu (najwyżej 8)
- D-119: próbny tag A5 używał wersji aplikacji 0.0.0 i istniejącej sekcji „Nieopublikowane”; bez przedwczesnego changeloga i zmiany wersji. Próba uprzątnięta.
- D-116: ikona .ico będzie osadzona przez generator w A6; manifest i zasób wersji są już w pliku Ciemni.
- D-115: szkielet 0.0.0 ma versionCode 1, bo Android odrzuca 0; od 0.1.0 wraca wzór D-008.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
