# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R2 — zapis i układy (w toku)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R1 (2026-10-10): strażnik 14 typów, przyrostowe sygnatury ftyp/EBML, NFC i bezpieczne nazwy; E-F3 przez HTTPS, osobne zdarzenia nazw; 149 testów Rust przeszło, 1 czeka na R2–R3 (D-127/D-128).
- P5 (2026-10-09): 14 scenariuszy zgodności, 2 regresje i mapa PR-TEST-3; 15 testów przeszło, 2 oczekują na R1–R3; wydana wersja 0.2.0 i aktualny README (D-126).
- P4 (2026-10-09): mock-ciemnia bez UI, wszystkie awarie PR-TEST-2, symulowany magazyn i trwała tożsamość; 21 testów (D-125).
- P3 (2026-10-09): wszystkie polecenia mock-phone, przypięty TLS, trwała paczka, przerwanie i wznowienie; 22 testy parsera/CLI/HTTPS (D-124).
- P2 (2026-10-09): serwer TLS 1.3, stały certyfikat P-256, parowanie i autoryzacja, diagnostyka, końcówki Storage, jeden wątek i kanały UI (D-122/D-123).
- P1 (2026-10-09): typy JSON i wersja protokołu, 23 błędy z klasami/HTTP/radami; testy 22 przykładów i katalogu bezpośrednio z PROTOCOL.md (D-121).
- A6 (2026-10-09): przypięte 46 SVG Lucide i znak Ciemni → Compose; 11 ICO i 2 PNG; kontrola zmian generatorów w CI; Fundament wydany jako v0.1.0 (D-120).
- A5 (2026-10-08): zielone CI Android/Windows/Linux; podpisana para w próbnym wydaniu odebrana i usunięta wraz z tagiem; 22 testy reguł wydań (D-119).

## Następne
- R2 → R3 → R4; w R3 wszystkie scenariusze PR-TEST-3 mają przejść na pełnym Storage.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R2 kroki 1–2: układy i adapter Windows; trwałe .part/metadane, wznowienie skrótu, zatwierdzanie bez nadpisania i dziennik przed potwierdzeniem (D-129/D-130).
- Przeszły: 4 testy układów, 8 magazynu, 1 natywnego adaptera; build, clippy i repo-guard.
- Pozostało: kopie lokalne, próby awarii zatwierdzania, integracja HTTPS i pełna weryfikacja R2.
- Dziennik zapisu potrzebny R2; indeks odbiorów, query i rename pozostają zakresem R3.

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R1: 149 testów Rust przeszło, 1 czeka na trwały restart w R2–R3; release workspace, fmt/clippy, repo-guard, generatory i 9 kontroli PE przeszły.
- R1: 20 testów zgodności przeszło, 1 oczekuje; MZ udające JPEG odrzucone bez odbioru, typów nie omija deduplikacja/kopia; mapa w docs/TESTY-STRAZNIKA.md.
- P5: 132 testy Rust przeszły, 2 oczekują; release workspace, fmt/clippy, repo-guard, generatory, kontrole ikon/PE i 22 kontrole wydań przeszły.
- P5: oba APK 0.2.0, 4 testy JVM, granice modułów i lint przeszły; podpis release zweryfikowany, versionCode 200; Ciemnia 225792 bajty.
- P5: CI 37926977015 i Release 37925874258 zielone; v0.2.0 opublikowano z klisza.apk oraz ciemnia.exe; mapa w docs/TESTY-PROTOKOLU.md.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
