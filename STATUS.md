# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R4 · część 2/2 — zdarzenia wybudzenia i sieci (w toku)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R4 · część 1/2 (2026-10-10): mDNS/TTL 0 i prywatne IPv4, warunki nasłuchu, rzeczywisty port i trwały stan błędu; 199 testów Rust bez pominięć (D-134/D-135).
- R3 (2026-10-10): indeks JSONL, query/presence i trwałe rename; 186 testów Rust bez pominięć, wszystkie 14 scenariuszy PR-TEST-3 na DiskStorage (D-132/D-133).
- R2 (2026-10-10): trwały zapis i wznowienie, 4 układy, mapa albumów, atomowe zatwierdzanie, kopie/dowiązania i daty Windows; 175 testów Rust przeszło, 1 czeka na R3 (D-129–D-131).
- R1 (2026-10-10): strażnik 14 typów, przyrostowe sygnatury ftyp/EBML, NFC i bezpieczne nazwy; E-F3 przez HTTPS, osobne zdarzenia nazw; 149 testów Rust przeszło, 1 czeka na R2–R3 (D-127/D-128).
- P5 (2026-10-09): 14 scenariuszy zgodności, 2 regresje i mapa PR-TEST-3; 15 testów przeszło, 2 oczekują na R1–R3; wydana wersja 0.2.0 i aktualny README (D-126).
- P4 (2026-10-09): mock-ciemnia bez UI, wszystkie awarie PR-TEST-2, symulowany magazyn i trwała tożsamość; 21 testów (D-125).
- P3 (2026-10-09): wszystkie polecenia mock-phone, przypięty TLS, trwała paczka, przerwanie i wznowienie; 22 testy parsera/CLI/HTTPS (D-124).
- P2 (2026-10-09): serwer TLS 1.3, stały certyfikat P-256, parowanie i autoryzacja, diagnostyka, końcówki Storage, jeden wątek i kanały UI (D-122/D-123).

## Następne
- R4 · część 2/2: zdarzenia wybudzenia i zmiany interfejsów Windows, odświeżenie adresów i ogłoszenia; następnie R5 · część 1/3.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R4 część 2/2: rdzeń i adapter Windows gotowe; 5 testów odświeżania i 4 natywne testy zdarzeń przechodzi (D-136/D-137).
- Pozostało: pełna weryfikacja Rust/release, test ponownej publikacji rzeczywistego multicastu, aktualizacja mapy wymagań i zakończenie etapu.
- NetworkRefresh jest klonowalnym sygnałem Notify; scala zdarzenia także przy pełnej kolejce poleceń, kończy zdarzeniem NetworkRefreshed.
- MdnsDiscovery przy odświeżeniu wycofuje usługę i tworzy nowy daemon z aktualnymi prywatnymi IPv4; okresowy IP check jest wyłączony.
- NetworkEvents::new(server.network_refresh()) tworzy ukryte okno najwyższego poziomu i oba callbacki IPv4; wymaga pętli komunikatów UI z R5–R7.
- Składanie konfiguracji, zasobnika, powiadomień i procesu pozostaje w R5–R7; obecna binarka nie uruchamia jeszcze serwera.

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R4 część 1/2: 199 testów Rust przeszło, 0 pominiętych; release workspace, fmt/clippy, repo-guard, generatory i kontrole PE/ikon/rozmiaru przeszły; Ciemnia 225792 bajty.
- R4 część 1/2: rzeczywisty multicast/SRV/TXT i TTL 0 na loopback, 31 testów serwera oraz nazwa Windows; zamknięcie bezczynnego TLS po 2 s; mapa docs/TESTY-WYKRYWANIA.md.
- R3: 186 testów Rust przeszło, 0 pominiętych; 21 testów zgodności na DiskStorage; release workspace, fmt/clippy, repo-guard, generatory i kontrole PE/ikon/rozmiaru przeszły; Ciemnia 225792 bajty.
- R3: indeks 100 000 odbiorów zajmuje 4 000 000 bajtów; 8 granic awarii rename, wznowienie i native MoveFileExW sprawdzone; mapa docs/TESTY-ODBIOROW.md; pełna pamięć procesu w R8.
- P5: oba APK 0.2.0, 4 testy JVM, granice modułów i lint przeszły; podpis release zweryfikowany, versionCode 200; Ciemnia 225792 bajty.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
