# Synchronizacja indeksu — B4

## Zakres i kontrakt

`AndroidMediaStoreSource` odczytuje zdjęcia i filmy, bez plików oczekujących na publikację i kosza systemowego. Stan wersji/generacji jest osobny dla każdego wolumenu. `IndexSync` pracuje na IO, a `IndexSyncStore` zapisuje porcje i zatwierdza punkt wznowienia w Room. Schemat pozostaje w wersji 1, bez nowych zależności.

Pierwszy odczyt publikuje porcje po 256 elementów. Kolejny pobiera wyłącznie metadane z przedziału `(zapamiętana generacja, generacja przed przebiegiem]`. Usunięcia wykrywa osobne zapytanie tylko o `_ID`; ma koszt liniowy, lecz nie pobiera pełnych metadanych, nie otwiera plików i nie uruchamia skanera systemowego. Braki zachowują własne metadane. Błąd nie przesuwa punktu wznowienia; ponowienie jest idempotentne. Wersja MediaStore jest sprawdzana podczas odczytu i przed zatwierdzeniem. D-209/D-210 opisują reset tożsamości, cykl życia i ograniczenia.

`observeVisibleItems`, `observeVisibleCount` i `observeAlbumSummaries` są zapytaniami Flow Room. Ukrywają brakujące elementy, Prywatne i kosz Kliszy; okładka wskazuje wybrany widoczny element albo najnowszy dostępny. Przeniesienie z zachowanym ID MediaStore zachowuje ID Kliszy i ulubione. Zmiana generacji unieważnia wzbogacone metadane do ponownego obliczenia w B6.

## Pokrycie wymagań

| Wymaganie | Kontrola automatyczna |
|---|---|
| KL-INDEKS-2: postęp i porcje przed zakończeniem | `IndexSyncTest.initialPagesAreVisibleBeforeCompletionAndChangesPreserveMetadata` zatrzymuje źródło między porcjami i sprawdza już widoczny rekord oraz stan Scanning. `OnboardingScreenTest` sprawdza licznik, postęp, blokadę wejścia przed Ready i ponowienie błędu. |
| KL-INDEKS-3: dodanie, przeniesienie i usunięcie bez pełnego ponownego odczytu | `MediaStoreSyncTest.observerAddsMovesAndRemovesRealMediaWithoutAnotherFullRead` zmienia prawdziwe pliki demonstracyjne przez MediaStore; rzeczywisty ContentObserver uruchamia uzgodnienia. Test sprawdza dokładnie jeden pełny odczyt oraz niepuste dolne granice wszystkich późniejszych zapytań. |
| KL-INDEKS-3: przerwa w procesie, publikacja i kosz systemowy | `offlineDeletionPendingAndTrashAreReconciledAfterRestart` sprawdza IS_PENDING, IS_TRASHED, przywrócenie i usunięcie bez obserwatora, a następnie nowy IndexSync korzystający z zapisanego punktu. |
| KL-INDEKS-3: opóźnienie obserwatora | `burstOfNotificationsWaitsThreeHundredMillisecondsAndRunsOnce`: seria zdarzeń w czasie krótszym niż 300 ms nie uruchamia synchronizacji; po ciszy następuje jeden przebieg. |
| KL-INDEKS-3: bezpieczeństwo punktu wznowienia | Testy IndexSync obejmują błąd po porcji, ponowienie, anulowanie, zmianę generacji podczas odczytu, zmianę wersji i ponowne użycie ID. |
| KL-INDEKS-3: odłączony wolumen | `disconnectedVolumeReturnsWithoutFullMetadataRead`: brakujące elementy wracają bez odczytu pełnych metadanych i z zachowanym punktem generacji. |
| KL-INDEKS-4: dane reaktywne | Testy sprawdzają emisje Flow licznika/listy po rzeczywistych zmianach, zmianę albumu i okładek oraz zachowanie ulubionych. Siatka i arkusze będą podłączane w C/E. |
| KL-TEST-2: instrumentacja | Powyższe testy wykonują rzeczywiste SQLite i MediaStore na referencyjnym POCO X3 Pro; utworzone URI pochodzą wyłącznie z demonstracyjnego MP4 i są sprzątane w After. |
| Izolacja benchmark | `syntheticBenchmarkUsesTheSameIndexWithoutRealMedia` sprawdza 10 000 rekordów, w tym 1000 filmów, wyłącznie wolumen synthetic i idempotentne ponowienie. |

## Uruchamianie

Z katalogu android: `./gradlew -q --console=plain :app:assembleDebug :app:assembleDebugAndroidTest`. Następnie z katalogu głównego `./tools/test-android-device.ps1 -TestClass 'pl.nightbosman.klisza.MediaStoreSyncTest,pl.nightbosman.klisza.IndexSyncTest'`. Pełna regresja telefonu: ten sam skrypt bez filtra. D-202 opisuje instalację bez strumieniowania na MIUI.

Testy mają własną bazę w pamięci i własny folder demonstracyjny z losowym sufiksem. Adapter czyta MediaStore telefonu, ale testowy filtr przekazuje do testowej bazy wyłącznie własne rekordy; nie eksportuje danych galerii. Dostępy dotyczą tylko pakietu debug. Testy nie mierzą płynności ani szybkości release. Syntetyczne pliki prywatne benchmark należy usunąć z pakietu debug po pełnej regresji.

## Odbiór właściciela

- W Ustawieniach otwórz ponowne sprawdzenie dostępów i przejdź do Gotowe: porównaj liczbę elementów z Galerią MIUI. Różnice mogą obejmować kosz systemowy i niedokończone pliki.
- Sprawdź czytelność licznika i przycisku ponowienia przy tekście 200% oraz czytniku ekranu, gdy wystąpi błąd dostępu.
- Widoczna siatka podczas napływu danych i aktualizacja otwartych arkuszy wymagają późniejszego odbioru C3/E; B4 udostępnia i testuje strumienie danych.

## Wyniki weryfikacji (2026-10-15)

- Telefon referencyjny: 33 testy przeszły (11 nowych), w tym oba scenariusze rzeczywistego MediaStore i 10 000 rekordów w izolowanym indeksie. Pierwsza próba wykryła wyłącznie podwójne usuwanie już usuniętego URI podczas sprzątania; poprawiono ewidencję własnych plików, zachowując wszystkie asercje.
- Android: debug, podpisany release, oba warianty benchmark, 11 testów JVM, lintDebug i verifyModuleBoundaries przeszły. APK release: 2 134 748 B. Nie wykonywano ani nie oceniano pomiarów płynności.
- Rust: pełna regresja workspace przeszła — 374 testy, bez błędów; release Ciemni, rustfmt, repo-guard oraz sprawdzenie obu generatorów również przeszły. Własny katalog tymczasowy poza repozytorium został usunięty.
- Sprzątanie telefonu: usunięto prywatne pliki syntetyczne debug (99 578 KiB), wszystkie demonstracyjne wpisy MediaStore oraz puste foldery testów. Nie zapisano zdjęć ani zrzutów galerii właściciela.
- Dysk: target ma 4 364 900 966 B, poniżej progu 5 GB. Pod local zostały wyłącznie małe raporty i logi B4; bez kopii mediów, EXE i worktree. Wersja pozostaje 0.3.3 do zamknięcia kategorii B; kolejnym etapem jest B5.
