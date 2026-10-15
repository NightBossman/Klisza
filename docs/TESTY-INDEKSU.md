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

Testy uruchamia się przez `tools/test-android-device.ps1` po zbudowaniu debug i instrumentacji. Korzystają wyłącznie z oddzielnej bazy aplikacji `.debug` i syntetycznych rekordów, bez dostępu do galerii właściciela.

Wynik kroku Room (2026-10-15): build modułu danych, debug aplikacji i instrumentacji przeszedł; 10 testów telefonu zaliczonych, w tym 6 nowych testów modelu. Pierwsza próba wykryła pomijanie konfliktu przez Upsert i konflikt serializacji; D-204 opisuje poprawki, a wszystkie pierwotne asercje pozostają.
