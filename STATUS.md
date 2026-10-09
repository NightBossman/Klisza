# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: P5 — weryfikacja i publikacja wydania 0.2.0

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- P5 (2026-10-09): 14 scenariuszy zgodności, 2 regresje i mapa PR-TEST-3; 15 testów przeszło, 2 oczekują na R1–R3; wersja 0.2.0 (D-126).
- P4 (2026-10-09): mock-ciemnia bez UI, wszystkie awarie PR-TEST-2, symulowany magazyn i trwała tożsamość; 21 testów (D-125).
- P3 (2026-10-09): wszystkie polecenia mock-phone, przypięty TLS, trwała paczka, przerwanie i wznowienie; 22 testy parsera/CLI/HTTPS (D-124).
- P2 (2026-10-09): serwer TLS 1.3, stały certyfikat P-256, parowanie i autoryzacja, diagnostyka, końcówki Storage, jeden wątek i kanały UI (D-122/D-123).
- P1 (2026-10-09): typy JSON i wersja protokołu, 23 błędy z klasami/HTTP/radami; testy 22 przykładów i katalogu bezpośrednio z PROTOCOL.md (D-121).
- A6 (2026-10-09): przypięte 46 SVG Lucide i znak Ciemni → Compose; 11 ICO i 2 PNG; kontrola zmian generatorów w CI; Fundament wydany jako v0.1.0 (D-120).
- A5 (2026-10-08): zielone CI Android/Windows/Linux; podpisana para w próbnym wydaniu odebrana i usunięta wraz z tagiem; 22 testy reguł wydań (D-119).
- A4 (2026-10-08): repo-guard i hook indeksu Gita; 23 testy przeszły, w tym 5 rzeczywistych blokad commitów; release/test/fmt/clippy i strażnik bez błędów.

## Następne
- R1 → R2 → R3; w R3 wszystkie scenariusze PR-TEST-3 mają przejść na pełnym Storage.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- Wydanie v0.2.0 opublikowano; Release 37925874258 jest zielony, zawiera klisza.apk i ciemnia.exe; opublikowanego tagu nie przestawiać.
- CI gałęzi 37925873930 wykryło stary test P2 wysyłający dalsze bajty po natychmiastowym E-S2; test teraz czyta odpowiedź bez wysyłania.
- Prefiks po zapomnieniu musi pozostać 4-bajtowy, kod HTTP i klasa E-S2 są sprawdzane; test P3 czeka na cały prefiks TLS.
- Po zielonym CI gałęzi zamknąć P5, wyczyścić Przekazanie, wskazać R1 i zapisać wynik CI w dokumentacji.

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- P5: 132 testy Rust przeszły, 2 oczekują; release workspace, fmt/clippy, repo-guard, generatory, kontrole ikon/PE i 22 kontrole wydań przeszły.
- P5: oba APK 0.2.0, 4 testy JVM, granice modułów i lint przeszły; podpis release zweryfikowany, versionCode 200; Ciemnia 225792 bajty.
- P5: szybkie E-C1 bez dalszych bajtów, brak przywrócenia żądania po włączeniu; zestaw ma osobny krok CI Windows/Linux i mapę docs/TESTY-PROTOKOLU.md.
- P4: dokładny prefiks przed zerwaniem TLS, wznowienie, HTTP/klasy błędów, E-F2 bez odbioru, zapas 1 GiB, limity i sterowanie podczas opóźnienia.
- P3: 22 testy narzędzia i pełne 96 testów Rust, build release workspace, fmt/clippy, repo-guard, oba generatory i 9 kontroli PE przeszły.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
