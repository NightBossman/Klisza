# STATUS — Klisza / Ciemnia

Wersja: 0.1.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: P5 — zestaw testów zgodności (w toku)

## Kategorie
A ✅ · P ⏳ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- P4 (2026-10-09): mock-ciemnia bez UI, wszystkie awarie PR-TEST-2, symulowany magazyn i trwała tożsamość; 21 testów (D-125).
- P3 (2026-10-09): wszystkie polecenia mock-phone, przypięty TLS, trwała paczka, przerwanie i wznowienie; 22 testy parsera/CLI/HTTPS (D-124).
- P2 (2026-10-09): serwer TLS 1.3, stały certyfikat P-256, parowanie i autoryzacja, diagnostyka, końcówki Storage, jeden wątek i kanały UI (D-122/D-123).
- P1 (2026-10-09): typy JSON i wersja protokołu, 23 błędy z klasami/HTTP/radami; testy 22 przykładów i katalogu bezpośrednio z PROTOCOL.md (D-121).
- A6 (2026-10-09): przypięte 46 SVG Lucide i znak Ciemni → Compose; 11 ICO i 2 PNG; kontrola zmian generatorów w CI; Fundament wydany jako v0.1.0 (D-120).
- A5 (2026-10-08): zielone CI Android/Windows/Linux; podpisana para w próbnym wydaniu odebrana i usunięta wraz z tagiem; 22 testy reguł wydań (D-119).
- A4 (2026-10-08): repo-guard i hook indeksu Gita; 23 testy przeszły, w tym 5 rzeczywistych blokad commitów; release/test/fmt/clippy i strażnik bez błędów.
- A3 (2026-10-08): workspace Rust, manifest i wersja Ciemni, statyczne CRT, szkielety narzędzi; 16 kontroli i 3 próby negatywne przeszły.

## Następne
- P5 → R1

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Zestaw P5: 14 scenariuszy PR-TEST-3 oraz 2 regresje przerwania żądań przez wyłączenie odbierania.
- Poprawiono natychmiastowe E-C1 dla oczekujących wysyłek i throughput; epoka odbierania blokuje stare żądania po ponownym włączeniu.
- Wygasanie testowane przez skrócenie czasu tylko w test-faults; restart danych i strażnik typów czekają na R1–R3.
- Pozostały: dokumentacja pokrycia, jawny krok CI, pełne kontrole, wersja 0.2.0 i wydanie kategorii P.

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie i zielone CI; wydanie v0.1.0 zawiera klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- P4: 21 testów narzędzia i pełne 117 testów Rust, release workspace, fmt/clippy, repo-guard, generatory i 9 kontroli PE przeszły.
- P4: dokładny prefiks przed zerwaniem TLS, wznowienie, HTTP/klasy błędów, E-F2 bez odbioru, zapas 1 GiB, limity i sterowanie podczas opóźnienia.
- P3: 22 testy narzędzia i pełne 96 testów Rust, build release workspace, fmt/clippy, repo-guard, oba generatory i 9 kontroli PE przeszły.
- P2: 26 nowych testów (certyfikat, parowanie i 20 HTTPS); pełne 74 testy Rust, release, fmt/clippy, repo-guard i 9 kontroli PE przeszły.
- A6: 4 testy JVM i pełne buildy Android; lint i generatory przeszły; CI 37869248303 oraz wydanie 37869251077 zielone.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P4.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak