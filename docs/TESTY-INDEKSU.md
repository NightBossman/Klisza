# Model indeksu i ustawień Kliszy

## Zakres B2

`core:model` zawiera typy niezależne od Androida. `core:data` odpowiada za bazę Room `MediaIndex` i trwałe ustawienia. MediaStore pozostaje źródłem prawdy o plikach; B2 nie skanuje galerii ani nie wykonuje operacji na jej plikach. Pierwsza synchronizacja i wzbogacanie należą do B4/B6.

Schemat 1 zawiera 14 tabel:

| Dane | Tabele |
|---|---|
| Kopia robocza i albumy | `media_items`, `albums` |
| Stan przyrostowej synchronizacji według wolumenu | `index_sync` |
| Własne metadane elementów | `favorites`, `media_opens`, `cleaner_ignores` |
| Ukrywanie i kosz | `hide_rules`, `trash` |
| Trwały transfer | `batches`, `transfer_queue`, `receipts` |
| Pozostałe metadane | `watermark_presets`, `source_apps`, `event_log` |

Identyfikator elementu Kliszy nie zależy od ścieżki ani identyfikatora MediaStore. Zewnętrzną tożsamość wyznacza para wolumen/identyfikator MediaStore; może być pusta dla plików w koszu lub Prywatnych. Powiązane metadane chronią klucze obce RESTRICT. Źródło aplikacji nie jest kluczem obcym, więc brak lub odinstalowanie pakietu nie unieważnia elementu. Pole okładki jest opcjonalnym wskazaniem, którego aktualizację po operacjach na plikach wdroży odpowiedni etap. Dziennik ma wyłącznie czas, typ zdarzenia i opcjonalny kod błędu; nie ma kolumny na token, adres ani nazwę pliku.

## Migracje od wersji 1

Plik `android/core/data/schemas/pl.nightbosman.klisza.core.data.MediaIndex/1.json` powstaje przez kompilator Room, bez ręcznej edycji. Wtyczka dołącza go do testów jako punkt odniesienia. Pierwsza baza jest wersją 1 i nie ma poprzednika do migracji. Każda późniejsza zmiana schematu wymaga podniesienia wersji, zachowania poprzednich JSON i dodania migracji do fabryki `MediaIndex.open`; test musi otworzyć każdą historyczną wersję od 1, przeprowadzić ją do bieżącej i sprawdzić własne metadane. Nie wolno zastępować tego przez `fallbackToDestructiveMigration`.

## Kontrole automatyczne

| Wymaganie | Dowód |
|---|---|
| KL-INDEKS-1: wszystkie dane i własne metadane | `MediaIndexTest.versionOneSchemaAndEveryMetadataTableSurviveReopen`: baza z eksportu 1, zapis do każdej tabeli, zamknięcie, odczyt i walidacja schematu. BLOB, daty, duże pole pikseli i wartości wyliczeń są sprawdzane niezależnie. |
| KL-INDEKS-1: zachowanie własnych metadanych przy zmianie kopii roboczej | `changingMediaStoreIdentityAndPathPreservesOwnMetadata`: zmiana ścieżki, identyfikatora MediaStore i brak elementu zachowują ulubione, kolejkę oraz okładkę. |
| KL-INDEKS-1: tożsamość i relacje | `mediaStoreIdsAreScopedToVolumeAndUnknownIdsRemainDistinct` i `foreignKeysRejectOrphansAndFlowObservesUpdates`: wolumeny, puste identyfikatory, duplikaty, brakujące rodzice i odświeżenie Flow po zapisie. |
| Migracje od 1 bez utraty danych | `unsupportedVersionFailsWithoutDiscardingMetadata`: nieobsługiwana wersja przerywa otwarcie; bezpośredni odczyt SQLite potwierdza zachowanie wersji i ulubionych. |
| Konflikty dodatkowych kluczy | `secondaryUniqueKeysRejectConflictsWithoutReplacingParents`: konflikt ścieżki albumu, reguły, pozycji kolejki lub odbioru zgłasza błąd; istniejące wpisy pozostają. Test MediaStore potwierdza również wycofanie całej listy zapisów. D-204. |
| KL-INDEKS-1: ustawienia w DataStore, domyślne wartości KL-USTAWIENIA-1 | `SettingsRepositoryTest.defaultsMatchSpecificationAndStoreIsSharedByApplication`: 23 pola, wartości z tabeli specyfikacji i wspólne instancje danych aplikacji. |
| Trwałość ustawień | `everySettingSurvivesReopenIncludingNeverExpire`: wszystkie pola zmienione, ponowne utworzenie DataStore, retencja „Nigdy” i własna liczba dni. |
| Atomowe ustawienia i rozszerzanie | `concurrentUpdatesAreAtomicAndPreserveUnknownKeys`: 40 równoczesnych zmian licznika i osobna zmiana widoczności; brak utraconych zapisów i zachowany nieznany klucz. |
| Odporność preferencji | `invalidValuesFallBackIndividuallyWhileFileCorruptionIsReported`: nieznane wyliczenie, zły typ i wartości poza zakresem przy zachowaniu poprawnej preferencji; uszkodzony plik zgłasza błąd zamiast resetu. |

Testy uruchamia się przez `tools/test-android-device.ps1` po zbudowaniu debug i instrumentacji. Korzystają wyłącznie z oddzielnej bazy aplikacji `.debug` i syntetycznych rekordów, bez dostępu do galerii właściciela.

Wynik kroku Room (2026-10-15): build modułu danych, debug aplikacji i instrumentacji przeszedł; 10 testów telefonu zaliczonych, w tym 6 nowych testów modelu. Pierwsza próba wykryła pomijanie konfliktu przez Upsert i konflikt serializacji; D-204 opisuje poprawki, a wszystkie pierwotne asercje pozostają.

## Ustawienia i granice wdrożenia

DataStore Preferences przechowuje nazwy wartości wyliczeń oraz proste typy, bez dodatkowego serializatora. Retencja 0 oznacza „Nigdy”, a dodatnia liczba oznacza dni. Odczyt nieprawidłowego pojedynczego pola przywraca jego domyślną wartość; uszkodzenie pliku i błędy I/O nie są zamieniane na pusty stan. Zmiana ustawień odbywa się wewnątrz `edit`, a Flow zwraca niezmienny AppSettings. Zależności żyją w KliszaApplication i powstają dopiero przy pierwszym użyciu. D-205 opisuje te wybory.

B2 tworzy zapis danych i wartości domyślne. Ekran ustawień i jego grupy należą do C1, a zachowania poszczególnych pozycji do etapów wdrażających funkcje. Nie powstały przyciski ani ekrany zastępcze.

Wynik kroku DataStore (2026-10-15): build debug i instrumentacji przeszedł; 14 testów telefonu zaliczonych (6 Room, 4 DataStore, 4 wcześniejsze). Próba złego typu preferencji wykryła rzutowanie poza przechwytywaniem błędu; odczyt surowej mapy z bezpiecznym rzutowaniem naprawił przypadek, zachowując test oraz zgłaszanie uszkodzenia pliku.

## Wynik końcowy B2 (2026-10-15)

- Buildy Androida: debug, podpisany release i oba warianty benchmark; 8 testów JVM, lintDebug i verifyModuleBoundaries przeszły. APK release ma 1 572 812 B.
- Telefon: 14 testów przeszło, w tym 10 nowych. Żaden test nie czytał MediaStore ani prywatnej galerii. Zestaw 10 000 plików w prywatnym pakiecie debug usunięto po testach (99 578 KiB według du); pozostał wyłącznie mały znacznik instalacji profilu.
- Rust: 374 testy zaliczone. Testy Windows wymagały wykonania poza piaskownicą; strażnik ponowiono z katalogiem tymczasowym poza repozytorium, aby wykrywanie projektu Git i Cargo nie odziedziczyło projektu nadrzędnego. Oba katalogi tymczasowe są usunięte.
- repo-guard, rustfmt i sprawdzenie obu generatorów przeszły. Podpis APK i testy dokumentacji Rust są poprawne. Target ma 3 994 285 183 B, poniżej progu 5 GB. Nie tworzono worktree ani kopii mediów lub EXE; pod local pozostały małe logi.
- B2 nie dodał zadań właściciela. Kolejny etap to B3; wersja pozostaje 0.3.3 do zamknięcia kategorii B.
