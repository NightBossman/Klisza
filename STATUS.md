# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R5 · część 3/3 — menu i złożenie procesu (nierozpoczęty)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R5 poprawka CI (2026-10-10): konflikt 409 odczytuje odrzucony kawałek bez zapisu i zachowuje TLS do ponowienia; dwie regresje odtwarzają 10053 oraz sprawdzają C1/S2; 248 testów Rust (D-143).
- R5 część 2/3 (2026-10-10): pięć stanów zasobnika, motyw paska i DPI, podpowiedzi UTF-16, powrót po TaskbarCreated i skrzynka bez odpytywania; 246 testów Rust (D-141/D-142).
- R5 część 1/3 (2026-10-10): konfiguracja TOML i zapis atomowy, DPAPI, trwałe urządzenie i tożsamość, folder Obrazy oraz wykrywanie OneDrive; 232 testy Rust (D-138–D-140).
- R4 (2026-10-10): mDNS/TTL 0, prywatne IPv4, warunki nasłuchu i błędy; natywne zdarzenia Windows odświeżają sieć i ponawiają nasłuch bez przerywania HTTPS; 210 testów Rust (D-134–D-137).
- R3 (2026-10-10): indeks JSONL, query/presence i trwałe rename; 186 testów Rust bez pominięć, wszystkie 14 scenariuszy PR-TEST-3 na DiskStorage (D-132/D-133).
- R2 (2026-10-10): trwały zapis i wznowienie, 4 układy, mapa albumów, atomowe zatwierdzanie, kopie/dowiązania i daty Windows; 175 testów Rust przeszło, 1 czeka na R3 (D-129–D-131).
- R1 (2026-10-10): strażnik 14 typów, przyrostowe sygnatury ftyp/EBML, NFC i bezpieczne nazwy; E-F3 przez HTTPS, osobne zdarzenia nazw; 149 testów Rust przeszło, 1 czeka na R2–R3 (D-127/D-128).
- P5 (2026-10-09): 14 scenariuszy zgodności, 2 regresje i mapa PR-TEST-3; 15 testów przeszło, 2 oczekują na R1–R3; wydana wersja 0.2.0 i aktualny README (D-126).

## Następne
- R5 · część 3/3: menu i podmenu, kliknięcia i dwuklik, wybór folderu zapisu, autostart oraz połączenie konfiguracji, serwera i zasobnika.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R5 części 1/3 i 2/3 ukończone; poprawiono konflikt 409 ujawniony w CI f7a3e00 (D-143); mapy danych, zasobnika i protokołu w docs/TESTY-*.md.
- TrayIcon tworzy własne ukryte okno; TraySender scala stany i budzi UI przez PostMessageW. Motyw, DPI i TaskbarCreated są obsługiwane bez timerów.
- Część 3/3 musi złożyć main.rs i pętlę Win32 z AppData, ConfigStore, SecretFiles<Dpapi>, WindowsDisk, MdnsDiscovery oraz NetworkEvents.
- Dodaj obsługę menu/kliknięć i połącz kanał ServerEvent ze stanem zasobnika; postęp paczki i błąd folderu wymagają podłączenia, ListenerFailure już istnieje.
- Teksty Windows tylko w desktop/ciemnia/resources/strings.xml; zasoby ikon 101–110, mapa stanów w tray/status.rs. Binarka nadal jest szkieletem.
- AppData przekazuje ConfigRecovered/OneDriveSaveRoot; powiadomienia w R6, instalacja i pełny cykl życia w R7.

## Zadania właściciela (najwyżej 5)
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R5 po poprawce CI: 248 testów Rust przeszło lokalnie, 0 pominiętych; release Ciemni, fmt/clippy i repo-guard przeszły. Kontrole zasobnika, generatorów i PE z części 2/3: Ciemnia 268288 bajtów.
- R5: 14 nowych testów zasobnika, 60 natywnie załadowanych wariantów DPI i 67 ramek zgodnych z generatorem w PE; 1000 aktualizacji → 1 komunikat UI, test sprzecznych motywów systemu/aplikacji i odtwarzania ikony.
- R5 część 1/3: konfiguracja, sekrety i foldery Windows mają 22 nowe kontrole; 6 granic publikacji tożsamości, rzeczywiste DPAPI i restart, OneDrive dla różnych zapisów ścieżki; mapa docs/TESTY-DANYCH.md.
- R3: indeks 100 000 odbiorów zajmuje 4 000 000 bajtów; 8 granic awarii rename, wznowienie i native MoveFileExW sprawdzone; mapa docs/TESTY-ODBIOROW.md; pełna pamięć procesu w R8.
- P5: oba APK 0.2.0, 4 testy JVM, granice modułów i lint przeszły; podpis release zweryfikowany, versionCode 200; Ciemnia 225792 bajty.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
