# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R3 — dziennik odbiorów i albumy (w toku)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R2 (2026-10-10): trwały zapis i wznowienie, 4 układy, mapa albumów, atomowe zatwierdzanie, kopie/dowiązania i daty Windows; 175 testów Rust przeszło, 1 czeka na R3 (D-129–D-131).
- R1 (2026-10-10): strażnik 14 typów, przyrostowe sygnatury ftyp/EBML, NFC i bezpieczne nazwy; E-F3 przez HTTPS, osobne zdarzenia nazw; 149 testów Rust przeszło, 1 czeka na R2–R3 (D-127/D-128).
- P5 (2026-10-09): 14 scenariuszy zgodności, 2 regresje i mapa PR-TEST-3; 15 testów przeszło, 2 oczekują na R1–R3; wydana wersja 0.2.0 i aktualny README (D-126).
- P4 (2026-10-09): mock-ciemnia bez UI, wszystkie awarie PR-TEST-2, symulowany magazyn i trwała tożsamość; 21 testów (D-125).
- P3 (2026-10-09): wszystkie polecenia mock-phone, przypięty TLS, trwała paczka, przerwanie i wznowienie; 22 testy parsera/CLI/HTTPS (D-124).
- P2 (2026-10-09): serwer TLS 1.3, stały certyfikat P-256, parowanie i autoryzacja, diagnostyka, końcówki Storage, jeden wątek i kanały UI (D-122/D-123).
- P1 (2026-10-09): typy JSON i wersja protokołu, 23 błędy z klasami/HTTP/radami; testy 22 przykładów i katalogu bezpośrednio z PROTOCOL.md (D-121).
- A6 (2026-10-09): przypięte 46 SVG Lucide i znak Ciemni → Compose; 11 ICO i 2 PNG; kontrola zmian generatorów w CI; Fundament wydany jako v0.1.0 (D-120).

## Następne
- R3 → R4 → R5; w R3 indeks odbiorów, query/presence i rename oraz wszystkie scenariusze PR-TEST-3 na DiskStorage.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R3: indeks skrótów i query/presence są gotowe; szczegóły odbiorów czytane z pozycji JSONL (D-132).
- Test 100 000 odbiorów sprawdza 4 000 000 bajtów indeksu; obecność zależy tylko od istnienia i rozmiaru.
- R3: trwałe rename aktualizuje mapę, dziennik i rozpoczęte pliki; 6 granic awarii i native Win32 sprawdzone (D-133).
- Pozostało: wszystkie scenariusze zgodności na DiskStorage, mapa wymagań i pełne kontrole końcowe.

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R2: 175 testów Rust przeszło (26 nowych), 1 scenariusz query/presence czeka na R3; release workspace, fmt/clippy, repo-guard, generatory i kontrole PE/ikon przeszły; Ciemnia 225792 bajty.
- R2: mock-phone/HTTPS wznowił z 73 bajtów po restarcie magazynu; kopia i deduplikacja na dysku, awarie przed/po przeniesieniu i oba czasy Windows sprawdzone; mapa docs/TESTY-ZAPISU.md.
- R1: 149 testów Rust przeszło, 1 czeka na trwały restart w R2–R3; release workspace, fmt/clippy, repo-guard, generatory i 9 kontroli PE przeszły.
- R1: 20 testów zgodności przeszło, 1 oczekuje; MZ udające JPEG odrzucone bez odbioru, typów nie omija deduplikacja/kopia; mapa w docs/TESTY-STRAZNIKA.md.
- P5: oba APK 0.2.0, 4 testy JVM, granice modułów i lint przeszły; podpis release zweryfikowany, versionCode 200; Ciemnia 225792 bajty.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
