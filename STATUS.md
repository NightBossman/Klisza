# STATUS — Klisza / Ciemnia

Wersja: 0.2.0 · Aktywna pętla: 1 (`docs/plans/LOOP-1.md`)
Bieżący etap: R6 · część 2/2 — powiadomienia (w toku)

## Kategorie
A ✅ · P ✅ · R ⏳ · B ⏳ · C ⏳ · D ⏳ · E ⏳ · F ⏳ · G ⏳ · H ⏳ · T ⏳ · W ⏳

## Ostatnie etapy (najwyżej 8, najnowsze na górze)
- R6 część 1/2 i poprawka CI (2026-10-11): okno Win32 z QR, DPI, Mica, odliczaniem i klawiaturą; stałe odstępy cyfr niezależne od metryk fontu, 15 testów parowania i 280 testów Rust (D-150–D-153; docs/TESTY-PAROWANIA.md).
- CI poza etapem (2026-10-10): Windows dzieli się na równoległe release `-p ciemnia` i testy, z actions/cache oraz pamięcią Gradle; ciemnia.exe z CI nie zawiera już test-faults. Najdłuższe zadanie 7:26 bez cache i 4:24 z cache, wcześniej 11:27 (D-149).
- R5 poprawka CI (2026-10-10): test folderu uwzględnia aliasy 8.3; wstrzyknięty E-S4 odczytuje JSON przed zamknięciem TLS, z regresją 10053 w CI obu systemów (D-148).
- R5 część 3/3 i etap R5 (2026-10-10): natywne menu i kliknięcia, folder/autostart, trwałe ustawienia oraz złożony odbiornik; 264 testy Rust i 4097 odbiorów po restarcie (D-144–D-147); test folderu porównuje lokalizację po rozwinięciu aliasów 8.3 w Windows CI.
- R5 poprawka CI (2026-10-10): konflikt 409 odczytuje odrzucony kawałek bez zapisu i zachowuje TLS do ponowienia; dwie regresje odtwarzają 10053 oraz sprawdzają C1/S2; 248 testów Rust (D-143).
- R5 część 2/3 (2026-10-10): pięć stanów zasobnika, motyw paska i DPI, podpowiedzi UTF-16, powrót po TaskbarCreated i skrzynka bez odpytywania; 246 testów Rust (D-141/D-142).
- R5 część 1/3 (2026-10-10): konfiguracja TOML i zapis atomowy, DPAPI, trwałe urządzenie i tożsamość, folder Obrazy oraz wykrywanie OneDrive; 232 testy Rust (D-138–D-140).
- R4 (2026-10-10): mDNS/TTL 0, prywatne IPv4, warunki nasłuchu i błędy; natywne zdarzenia Windows odświeżają sieć i ponawiają nasłuch bez przerywania HTTPS; 210 testów Rust (D-134–D-137).

## Następne
- R6 · część 2/2: powiadomienia Shell_NotifyIcon z CI-POWIAD-2 i obsługa kliknięć; wykorzystaj StartupNotice, zdarzenia serwera i tryb powiadomień.

## Przekazanie (najwyżej 6 linii; czyszczone po ukończeniu etapu)
- R6 2/2: trwały magazyn emituje start i koniec paczki z wynikiem, rozmiarem oraz folderem; odrzucenia deklaracji F3/F4 są trwałe i liczone raz, także po restarcie.
- NIF_INFO, ikona aplikacji, kolejka, tryby, kliknięcia, błędy krytyczne i informacje startowe działają; 54 testy biblioteki Ciemni i 6 danych przeszło.
- Test rzeczywistego HTTPS potwierdził parowanie, start paczki, odbiór, duplikat i powtarzane F3/F4 w jednym końcowym komunikacie.
- Release/PE/ikony i clippy przeszły. Pełna regresja ujawniła fragmentację portów testowych; reserve_ports szuka poza zakresem efemerycznym (D-159). Została ponowna regresja i końcowa dokumentacja.

## Zadania właściciela (najwyżej 5)
- Odbierz okno parowania: jasny/ciemny motyw, Mica na Windows 11 22H2+, DPI, QR, odliczanie i Anuluj; szczegóły w docs/TESTY-PAROWANIA.md. Skanowanie Kliszą po T2.
- Lista A: odbierz prywatne repozytorium na GitHubie, zielone CI i najnowsze wydanie v0.2.0 z klisza.apk oraz ciemnia.exe.
- Lista A: skopiuj keystore i hasła z %USERPROFILE%\.klisza\ do menedżera haseł; klucz jest stały, nigdy go nie generować ponownie.
- Włącz „Instaluj przez USB” i „Debugowanie USB (ustawienia zabezpieczeń)” w MIUI; zaakceptuj instalację, jeśli pojawi się pytanie.

## Pomiary (najwyżej 6 linii)
- R6 1/2 po poprawce CI: lokalnie 280 testów Rust, 0 pominiętych; release Ciemni, fmt/clippy workspace, repo-guard, generatory i PE przeszły. 67 ramek ikon; EXE 2248192 bajty; pamięć i CPU w R8.
- R5: 14 nowych testów zasobnika, 60 natywnie załadowanych wariantów DPI i 67 ramek zgodnych z generatorem w PE; 1000 aktualizacji → 1 komunikat UI, test sprzecznych motywów systemu/aplikacji i odtwarzania ikony.
- R5 część 1/3: konfiguracja, sekrety i foldery Windows mają 22 nowe kontrole; 6 granic publikacji tożsamości, rzeczywiste DPAPI i restart, OneDrive dla różnych zapisów ścieżki; mapa docs/TESTY-DANYCH.md.
- R3: indeks 100 000 odbiorów zajmuje 4 000 000 bajtów; 8 granic awarii rename, wznowienie i native MoveFileExW sprawdzone; mapa docs/TESTY-ODBIOROW.md; pełna pamięć procesu w R8.
- P5: oba APK 0.2.0, 4 testy JVM, granice modułów i lint przeszły; podpis release zweryfikowany, versionCode 200; Ciemnia 225792 bajty.
- A2: profil, 3 testy urządzenia i pomiar startu czekają na odblokowanie USB w MIUI; nie dotyczy to P5.

## Znane odstępstwa od planu (najwyżej 8)
- D-151: timer tylko w otwartym parowaniu; Mica przez publiczne DWM od Windows 11 22H2, na starszych systemach tło jednolite.
- D-120: Lucide 1.50.0 używa fingerprint-pattern zamiast fingerprint i trash zamiast trash-2; API Kotlin zachowuje nazwy z DESIGN.
- D-114: wariant benchmark jest nazwany benchmarkRelease zgodnie z wtyczką; polecenie z planu działa przez alias.
- D-022: kontrole telefonu z A2 należy ponowić po odblokowaniu instalacji w MIUI; przygotowano testy i generator profilu.

## Dług techniczny (najwyżej 5)
- brak
