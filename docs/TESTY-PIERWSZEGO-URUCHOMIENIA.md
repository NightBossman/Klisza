# Pierwsze uruchomienie — mapa kontroli B3

B3 obejmuje kroki 1–6 i 8 z KL-START-1. Od B4 synchronizacja dostarcza rzeczywisty postęp i liczbę elementów, a Gotowe wymaga zakończenia indeksowania oraz umożliwia ponowienie błędu. B5 doda wybór własnych folderów. Przejściowe zachowanie B3 opisane w D-207 zastąpiła integracja D-209/D-210; testy indeksowania są w [TESTY-SYNCHRONIZACJI.md](TESTY-SYNCHRONIZACJI.md).

## Pokrycie wymagań

| Wymaganie | Kontrola |
|---|---|
| KL-START-1, kroki 1–2 | OnboardingTest: oba uprawnienia są wymagane, częściowy dostęp nie wystarcza, brak pomijania. OnboardingScreenTest: wyjaśnienie i akcja po odmowie. OnboardingStateTest: odmowa, częściowy i pełny dostęp, wznowienie kroku. Rzeczywisty dialog odmowy na telefonie. |
| KL-START-1, kroki 3–5 | Polityka pomijania w JVM; systemowe intencje i ich zapasowe przejścia w OnboardingStateTest. Kontrola rzeczywistych paneli na telefonie. |
| KL-START-1, krok 6 | Krok tylko przy obecnym panelu MIUI. OnboardingScreenTest sprawdza trzy odrębne potwierdzenia, brak potwierdzenia po samym otwarciu i możliwość cofnięcia. SettingsRepositoryTest sprawdza zapis oraz ponowne otwarcie wszystkich potwierdzeń. |
| KL-START-1, krok 8 | OnboardingScreenTest sprawdza postęp 100/200, wynik 10 000 i blokadę przejścia podczas pracy. Od B4 stan nieuruchomiony również blokuje przejście, błąd ma ponowienie, a aplikacja otrzymuje rzeczywisty postęp i licznik z Room. |
| KL-START-2 | Kroki 3–6 można pominąć; brak uprawnienia pozostaje w MediaAccess, nie jest zastępowany flagą zakończenia. Baner „Nadaj dostęp” w miejscu użycia odbierają etapy implementujące Kosz, Prywatne, ukrywanie, nazwy folderów, lokalizację i pracę w tle; tych funkcji B3 jeszcze nie udostępnia. Odbiór poniżej. |
| KL-START-3 | Dla każdego panelu: ActivityNotFoundException i SecurityException prowadzą do szczegółów aplikacji. Jeśli także one nie działają, UI pokazuje dalszy krok. OnboardingStateTest wykonuje wszystkie warianty; bez zmieniania ustawień systemu. |
| KL-START-4, D-023 | AndroidPermissionAccess zwraca w pierwszym starcie brakujące uprawnienia do mediów albo ACCESS_MEDIA_LOCATION, z READ_MEDIA_VISUAL_USER_SELECTED od API 34 (D-208). Test wyklucza POST_NOTIFICATIONS/CAMERA dla 33/34/37; rzeczywisty przepływ pozostawia oba bez dostępu. Wywołania w kontekście należą do F/T. |
| KL-START-5 | Test całej nawigacji: Gotowe → Zdjęcia → Ustawienia → System → ten sam przepływ → spełniony dostęp. State test sprawdza też ponowny start po zakończeniu i po odebraniu uprawnienia. |
| DS-EKRANY-8 | Kontrola na telefonie: ikona Kliszy 96 dp, ikony Lucide 32 dp w okręgu 72 dp, wyśrodkowany displayMedium/bodyLarge, dolny przycisk pełnej szerokości, Pomiń nad nim i kropki z pigułką. OnboardingScreenTest sprawdza dostępność akcji przy skali tekstu 200%. |
| KL-PLATFORMA-2–4, 6–7 | Jeden ViewModel/StateFlow, SavedStateHandle dla kroku i ponownego otwarcia; brak przechowywania aktywności w ViewModel. Teksty w strings.xml, liczby pl-PL. PlatformSmokeTest zachowuje edge-to-edge, 120 Hz i font offline; build/lint/granice modułów. Uprawnienie wybranych zdjęć jest żądane warunkowo od API 34. |
| DS-KIERUNEK-1–5, DS-KOLOR-1, DS-TYPO-1–4 | Neutralne powierzchnie, tokeny Papier/Maska, błąd w roli error; Instrument Sans, nagłówek 44/52, waga 650 i szerokość 80. Liczniki mają tnum i polskie formatowanie; jednoliterowe wyrazy w tekstach chronią spacje niełamliwe. Odbiór wyglądu poniżej; pełne motywy i test tokenów w C1. |
| DS-KSZTALT-1, DS-ODSTEP-1–3, DS-IKONY-1–3 | Przycisk M3 Expressive z morfowaniem, marginesy 16 dp/odstępy 24 dp, wyśrodkowanie pierwszego startu. Wyłącznie wygenerowane Lucide oraz wygenerowana ikona aplikacji; kontrola generatorów. |
| DS-RUCH-1–3 | Animacje przycisku i wskaźnika pochodzą z M3 Expressive, bez animacji dekoracyjnej w spoczynku; odbiór przy wyłączonych animacjach poniżej. |
| DS-JEZYK-1–6, DS-DOSTEP-1–4 | Zdania i etykiety z strings.xml; opisy błędów podają akcję. Akcje tekstowe/checkboxy mają semantykę, kropki opis kroku. Test 200% sprawdza widoczne przyciski, przewijalne wyjaśnienie i cel dotyku ≥48 dp. Odbiór kontrastu i czytnika poniżej. |

## Wynik automatyczny (2026-10-15)

- 22 testy instrumentacyjne telefonu przeszły, w tym 8 nowych testów B3, oraz zapis trzech potwierdzeń MIUI w istniejącym teście DataStore.
- 11 testów JVM przeszło, w tym 3 nowe testy polityki kroków.
- Debug, podpisany release, benchmarkRelease, nonMinifiedRelease, lintDebug i verifyModuleBoundaries przeszły.
- 374 testy Rust, build release Ciemni, fmt, repo-guard i oba generatory przeszły. Testy Windows wymagają dostępu do własnych kluczy rejestru oraz standardowego TEMP poza repozytorium; końcowy pełny przebieg w tych warunkach był zielony.
- Rzeczywisty dialog odmowy i panele dostępu do plików, zarządzania multimediami, Autostartu, baterii i powiadomień przeszły na POCO. Ponowne wejście z Ustawień działa, a POST_NOTIFICATIONS/CAMERA pozostały bez dostępu.

Testy używają odrębnych preferencji w prywatnej pamięci aplikacji debug i czyszczą je po sobie. Żaden test B3 nie skanuje galerii ani nie zmienia uprawnień aplikacji release. Kontrola rzeczywistych paneli używa wyłącznie pakietu debug i nie przełącza ustawień MIUI. Zrzut powitania obejrzano i usunięto po kontroli; małe logi/skrypt są w ignorowanym local/, poza historią Gita.

## Odbiór właściciela

- [ ] Powitanie i długie nagłówki są czytelne; przy tekście 200% wszystkie wyjaśnienia i akcje pozostają osiągalne.
- [ ] Autostart, Bateria: Bez ograniczeń oraz Powiadomienia wyskakujące otwierają właściwe ekrany; po ich sprawdzeniu potwierdzenia można zaznaczyć i cofnąć.
- [ ] Ustawienia → System → Sprawdź uprawnienia i ustawienia MIUI ponownie otwierają ten sam przepływ; istniejące dostępy mają oznaczenie spełnienia.
- [ ] Czytnik ekranu rozróżnia trzy potwierdzenia MIUI i odczytuje bieżący krok; kontrast jest czytelny.
- [ ] Przy systemowej skali animacji 0 przycisk reaguje natychmiast, a przyszły postęp indeksowania nie pozostawia ozdobnego ruchu.
- [ ] Na Androidzie 14 lub nowszym wybór tylko części zdjęć nie przepuszcza obowiązkowego kroku; przy pełnym dostępie do zdjęć i filmów można przejść dalej (referencja ma Androida 13).
- [ ] Gotowe pokazuje liczbę elementów zbliżoną do Galerii MIUI; po B5 wybór folderów pokazuje właściwe albumy.
- [ ] Po dodaniu funkcji F/E/B6/T pominięty dostęp pokazuje przy jej użyciu baner „Nadaj dostęp”; powiadomienia/kamera są żądane dopiero w kontekście pierwszej potrzeby.

## API platformy

Publiczne kontrole i intencje zweryfikowano w dokumentacji [MediaStore](https://developer.android.com/reference/android/provider/MediaStore#canManageMedia(android.content.Context)), [Settings](https://developer.android.com/reference/android/provider/Settings#ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) i [dostępu do mediów](https://developer.android.com/training/data-storage/shared/media). Bezpośrednie panele MIUI są adapterem OEM z obowiązkowym przejściem zapasowym, nie publicznym kontraktem Androida (D-206).

Warunkowe żądanie od API 34 i rozróżnienie pełnego dostępu sprawdzono w dokumentacji [wybranych zdjęć w Androidzie 14](https://developer.android.com/about/versions/14/changes/partial-photo-video-access).
