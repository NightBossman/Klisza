# Design Kliszy i Ciemni

Język wizualny obu komponentów. Funkcje opisują `docs/SPEC-KLISZA.md` i `docs/SPEC-CIEMNIA.md`, a ten dokument mówi, jak mają wyglądać, poruszać się i brzmieć.
Wymagania mają identyfikatory `DS-<OBSZAR>-<n>`.

## 1. Kierunek: papier i ciemnia

Klisza żyje w świecie fotografii analogowej, ale go nie udaje. Nie ma tu tekstur, perforacji ani kliszowych ramek. Z tego świata pochodzą tylko materiały i światło:

- **Papier fotograficzny:** neutralna, bardzo jasna biel jasnego motywu.
- **Czerń srebra:** głęboka czerń tekstu i ciemnego motywu.
- **Pomarańcz maski negatywu:** akcent Kliszy.
- **Czerwone światło lampy ciemniowej:** znak Ciemni.

Zasady:

- **DS-KIERUNEK-1 · Zdjęcia są interfejsem.** Powierzchnie są neutralne, a kolor pojawia się tylko tam, gdzie oznacza akcję albo stan. Nic nie konkuruje jasnością ani nasyceniem ze zdjęciami.
- **DS-KIERUNEK-2 · Odwaga w jednym miejscu.** Wyrazistym elementem jest „okno ciemni”, czyli ciemna karta stanu w Centrum Ciemni (DS-EKRANY-9), oraz para ikon. Reszta interfejsu jest spokojna i zdyscyplinowana.
- **DS-KIERUNEK-3 · Pozytyw i negatyw.** Motyw jasny („Papier”) i ciemny („Ciemnia”) to ta sama struktura z odwróconymi tonami, tak jak ikony Kliszy i Ciemni. W ciemnym motywie nie są przemalowywane pojedyncze elementy.
- **DS-KIERUNEK-4 · Ruch odpowiada na dotyk.** Nie ma animacji ozdobnych ani zapętlonych w spoczynku. Animacja pokazuje, co się zmieniło w odpowiedzi na gest (sekcja 8).
- **DS-KIERUNEK-5 · Język prosty i konkretny.** Zdania od wielkiej litery, bez WERSALIKÓW, bez etykiet nad nagłówkami, czasowniki w trybie czynnym (sekcja 11).

## 2. Motywy

- **DS-MOTYW-1** Klisza ma trzy motywy: **Jasny (domyślny)**, Ciemny i Systemowy (D-108). Wybór jest w Ustawieniach → Wygląd → Motyw i działa natychmiast, bez restartu.
- **DS-MOTYW-2** Przeglądarka jest zawsze czarna, niezależnie od motywu (D-041). Pozostałe ekrany pełnoekranowe podlegają motywowi.
- **DS-MOTYW-3** „Kolory z tapety” (D-022) zastępują wyłącznie role `primary*`, `secondary*` i `tertiary*`. Powierzchnie, kolory marki i tokeny specjalne (sekcja 3.3) zostają bez zmian.
- **DS-MOTYW-4** Ikony paska stanu: ciemne w motywie jasnym, jasne w ciemnym i zawsze jasne w przeglądarce.

## 3. Kolor

### 3.1 Kolory marki

| Nazwa | Hex | Rola |
|---|---|---|
| Papier | `#FAFAF7` | Powierzchnia motywu jasnego. Neutralna biel, celowo nie kremowa. |
| Srebro | `#1C1B19` | Tekst i ikony w motywie jasnym. |
| Maska | `#EE9233` (jaśniejsza: `#F7B464`) | Tło ikony Kliszy, ziarno palety akcentu. |
| Atrament | `#22180F` | Znak na ikonie Kliszy. |
| Lampa | `#F2542D` | Znak Ciemni. Tylko w miejscach Ciemni: ikona, okno ciemni, stan „odbiera”. |
| Ciemnia | `#120D0C` (poświata: `#4A150C`) | Tło ikony Ciemni i okna ciemni. |

- **DS-KOLOR-1** Lampa nigdy nie oznacza błędu ani usuwania. Błędy mają rolę `error` (karmazyn), a odróżnienie obu znaczeń jest obowiązkowe.

### 3.2 Role Material 3

Wartości referencyjne. Agent może je wygenerować w Material Theme Builder z ziarna `#EE9233`, pod warunkiem że odcień akcentu i neutralność powierzchni zostaną zachowane, a zmianę odnotuje w dzienniku decyzji.

| Rola | Jasny (Papier) | Ciemny (Ciemnia) |
|---|---|---|
| primary | `#8A4F00` | `#FFB868` |
| onPrimary | `#FFFFFF` | `#4A2800` |
| primaryContainer | `#FFDDB8` | `#693C00` |
| onPrimaryContainer | `#2C1700` | `#FFDDB8` |
| secondary | `#6B5E52` | `#D6C3B3` |
| onSecondary | `#FFFFFF` | `#3A2E24` |
| secondaryContainer | `#F2E1D2` | `#52453A` |
| onSecondaryContainer | `#241A11` | `#F2E1D2` |
| tertiary | `#3F6561` | `#A6CEC9` |
| onTertiary | `#FFFFFF` | `#0A3633` |
| tertiaryContainer | `#C2EAE5` | `#264D49` |
| onTertiaryContainer | `#00201E` | `#C2EAE5` |
| error | `#BA1A1A` | `#FFB4AB` |
| onError | `#FFFFFF` | `#690005` |
| errorContainer | `#FFDAD6` | `#93000A` |
| onErrorContainer | `#410002` | `#FFDAD6` |
| surface | `#FAFAF7` | `#15120F` |
| surfaceDim | `#DBDAD6` | `#15120F` |
| surfaceBright | `#FAFAF7` | `#3C3834` |
| surfaceContainerLowest | `#FFFFFF` | `#100D0B` |
| surfaceContainerLow | `#F4F4F1` | `#1D1A17` |
| surfaceContainer | `#EEEEEB` | `#221E1B` |
| surfaceContainerHigh | `#E8E8E5` | `#2C2825` |
| surfaceContainerHighest | `#E3E2DF` | `#37332F` |
| onSurface | `#1C1B19` | `#ECE6E0` |
| onSurfaceVariant | `#4A4741` | `#CFC7BD` |
| outline | `#7B776F` | `#989087` |
| outlineVariant | `#CBC6BD` | `#4A4741` |
| inverseSurface | `#31302D` | `#ECE6E0` |
| inverseOnSurface | `#F3F0EB` | `#322F2B` |
| inversePrimary | `#FFB868` | `#8A4F00` |
| scrim | `#000000` | `#000000` |

### 3.3 Tokeny specjalne

| Token | Wartość | Użycie |
|---|---|---|
| `viewer.background` | ciemny motyw `#000000`, jasny `#FAFAF7` (tło motywu) | Tło przeglądarki oraz pełne pasy nagłówka i dolnego paska (D-432, D-439) |
| `viewer.content` | ciemny `#FFFFFF`, drugorzędny `#FFFFFFCC`; jasny `#1C1B19`, drugorzędny `#1C1B19CC` | Tekst i ikony nagłówka i dolnego paska |
| `viewer.scrimBottom` | `#000000A6` | Ciemne pigułki kontrolek filmu i tło klatek paska klatek w obu motywach (gradienty pod paskami usunięto, D-439) |
| `badge.content` | `#FFFFFF` | Znaczki na kafelkach |
| `badge.halo` | `#00000099` rozmyte wzdłuż obrysu ikony i tekstu: 3 dp, 2 dp i 1,5 dp przy 4, 8 i 12 kolumnach | Pod znaczkami (D-381) |
| `darkroom.room` | `#120D0C` | Okno ciemni w obu motywach |
| `darkroom.glow` | `#F2542D`, krycie 14% w spoczynku, 32% podczas wysyłki | Poświata okna ciemni |
| `darkroom.content` | `#F3E9E2`, drugorzędny `#C9BDB4` | Tekst w oknie ciemni |
| `status.connected` | jasny `#2E8B57`, ciemny `#73CC94` | Kropka „połączono” we wskaźniku Ciemni |
| `status.addedToday` | jasny `#257A4B`, ciemny `#73CC94` | „+N” pod okładką albumu. W jasnym motywie odcień ciemniejszy od kropki, bo tekst 12 sp wymaga 4,5:1 (D-384) |

## 4. Typografia

- **DS-TYPO-1** Jedna rodzina, **Instrument Sans** (OFL), w wersji zmiennej z osiami szerokości (75–100) i wagi (400–700) (D-109). Plik ma około 194 KB i jest dołączony do aplikacji, a nie pobierany. Sprawdzono, że zawiera polskie znaki i cyfry tabelaryczne (`tnum`). Gdyby przypięta wersja traciła którąś z tych cech, agent przechodzi na Roboto Flex i zapisuje to w dzienniku.
- **DS-TYPO-2** Głos M3 Expressive: nagłówki są lekko zwężone i półgrube, a tekst ciągły ma pełną szerokość. Skala w sp:

| Rola | Rozmiar/interlinia | Waga | Szerokość | Użycie |
|---|---|---|---|---|
| displayMedium | 44/52 | 650 | 80 | Nagłówki pierwszego uruchomienia, wielka liczba w Sprzątaczu |
| headlineMedium | 28/36 | 600 | 88 | Tytuły ekranów: Statystyki, Sprzątacz, Centrum Ciemni |
| headlineSmall | 24/32 | 600 | 90 | Nazwa albumu w nagłówku albumu, wartości w kartach |
| titleLarge | 22/28 | 600 | 92 | Tytuły arkuszy i okienek |
| titleMedium | 16/24 | 600 | 96 | Nagłówki miesięcy, data w przeglądarce |
| titleSmall | 14/20 | 600 | 96 | Nagłówki sekcji, np. „Moje albumy” |
| bodyLarge | 16/24 | 400 | 100 | Treść okienek i pierwszego uruchomienia |
| bodyMedium | 14/20 | 400 | 100 | Nazwy albumów, tekst list |
| bodySmall | 12/16 | 400 | 100 | Źródło w przeglądarce, opisy drugorzędne |
| labelLarge | 14/20 | 550 | 96 | Przyciski, zakładki, nagłówki dni |
| labelMedium | 12/16 | 500 | 96 | Liczby elementów, chipy |
| labelSmall | 11/16 | 550 | 96 | Czas filmu na kafelku, czasy na pasku klatek |

- **DS-TYPO-3** Wszystkie liczby zmieniające się na żywo (liczniki, postęp „9/14”, czasy, rozmiary, prędkość) mają cyfry tabelaryczne. Bez tego tekst skacze na boki przy każdej zmianie cyfry.
- **DS-TYPO-4** Polska typografia:
  - **sieroty:** po jednoliterowych spójnikach i przyimkach (`a`, `i`, `o`, `u`, `w`, `z`) stoi spacja niełamliwa, więc nie zostają na końcu linii;
  - **cudzysłowy** „…”;
  - **wielokropek** jako jeden znak `…`;
  - **liczby i jednostki:** spacja niełamliwa jako separator tysięcy („1 861”) i przed jednostką („312 MB”), przecinek dziesiętny („1,4 GB”).

  Pomocnik formatowania tekstu dodaje spacje niełamliwe automatycznie, a test jednostkowy to sprawdza.

## 5. Kształty

| Element | Promień |
|---|---|
| Kafelek elementu | 0 dp (kwadrat), a zaznaczony 12 dp |
| Okładka albumu | 16 dp |
| Kafelek kolekcji | 20 dp |
| Karta | 20 dp |
| Okno ciemni | 28 dp |
| Arkusz od dołu | 28 dp (góra) |
| Okienko dialogowe | 28 dp |
| Pasek powiadomienia w aplikacji | 12 dp |
| Chip | 8 dp |
| Przycisk, grupa zakładek, plakietka | pełne zaokrąglenie |

- **DS-KSZTALT-1** Przyciski i segmenty grupy zakładek morfują kształt przy naciśnięciu (M3 Expressive): zaokrąglenie pełne zmienia się w 12 dp i wraca z animacją sprężynową.

## 6. Odstępy i siatka

- **DS-ODSTEP-1** Siatka 4 dp. Marginesy ekranu 16 dp. Odstęp między sekcjami 24 dp. Odstęp w siatce elementów 2 dp. Odstęp w siatce albumów 12 dp.
- **DS-ODSTEP-2** Nagłówek dnia ma 40 dp wysokości, a nagłówek miesiąca 48 dp. Tekst jest wyrównany do lewej z marginesem 16 dp, bez tła i bez linii.
- **DS-ODSTEP-3** Treść jest wyrównana do lewej wszędzie poza pierwszym uruchomieniem i stanami pustymi, które są wyśrodkowane.

## 7. Ikony

- **DS-IKONY-1** Lucide (D-046) w przypiętej wersji:
  - grubość linii **1,75** przy 24 dp (rozstrzyga O-2);
  - 2,25 w znaczkach na kafelkach, bo leżą na zdjęciach i muszą być czytelne;
  - rozmiary: 24 dp w paskach i menu, 20 dp w chipach, 16, 12 i 8 dp w znaczkach (DS-EKRANY-3).
- **DS-IKONY-2** Wyjątki od Lucide:
  - **znak Ciemni** (`assets/icons/ui/ciemnia-glyph.svg`), narysowany w konwencji Lucide (siatka 24, linia z okrągłymi końcami), jest używany we wskaźniku Ciemni i na przycisku „Wyślij do Ciemni”;
  - **znak edycji** (`assets/icons/ui/edit-glyph.svg`): ołówek Lucide skrzyżowany z pędzlem, którego środek chowa się pod ołówkiem jak linijka w `pencil-ruler`. Jest używany na przycisku „Edytuj” w Przeglądarce (D-431);
  - **mała ikona powiadomień** to sylwetka znaku Kliszy (`ic_stat_klisza.xml`).
- **DS-IKONY-3** Przypisanie ikon do akcji. Nazwy pochodzą z Lucide; gdy w przypiętej wersji ikona ma inną nazwę, agent bierze najbliższą i zapisuje to w dzienniku.

| Akcja lub znaczenie | Ikona |
|---|---|
| Wyślij do Ciemni, Wyślij brakujące, wskaźnik Ciemni | znak Ciemni (własny) |
| Ulubione | `heart` (wypełnione, gdy aktywne) |
| Usuń, Kosz | `trash-2` |
| Opcje / menu | `ellipsis` / `ellipsis-vertical` |
| Zamknij komunikat | `x` |
| Dodaj do albumu, Dodaj album / Nowy album | `folder-plus` / `plus` |
| Oznacz jako mój folder / Cofnij oznaczenie | `folder-check` / `undo-2` |
| Przenieś / Kopiuj | `folder-input` / `copy` |
| Ustaw jako okładkę / tapetę | `image` / `wallpaper` |
| Szczegóły | `info` |
| Znak wodny | `stamp` |
| Udostępnij / Otwórz za pomocą | `share-2` / `square-arrow-out-up-right` |
| Zmień nazwę | `pencil` |
| Edytuj | znak edycji (własny) |
| Przywróć / Ponów / Cofnij | `rotate-ccw` / `refresh-cw` / `undo-2` |
| Ukryj / Pokaż | `eye-off` / `eye` |
| Prywatne / odblokuj | `lock` / `fingerprint` |
| Filmy / Zrzuty ekranu | `clapperboard` / `smartphone` |
| Sprzątacz, Uprzątnij album / Statystyki / Ustawienia | `sparkles` / `chart-column` / `settings` |
| Układ i sortowanie albumów / Pokaż w siatce / Ignoruj | `layout-grid` / `grid-3x3` / `ban` |
| Archiwizuj w Ciemni, Ustawienia archiwizacji / Archiwizuj album | `archive` / `package` |
| Sortuj | `arrow-up-down` |
| Wstecz | `arrow-left` |
| Odtwórz / Wstrzymaj / Prędkość | `play` / `pause` / `gauge` |
| Dźwięk: włączony / wyciszony / brak ścieżki | `volume-2` / `volume-x` / `volume-off` |
| Na PC / Czeka / Błąd | `monitor-check` / `clock` / `triangle-alert` |
| Wi-Fi / VPN / Testuj połączenie | `wifi` / `shield` / `radar` |
| Skanuj kod / Kopiuj dziennik / Paczka, Pokaż całą historię / Kolejka / Dziennik zdarzeń | `scan-qr-code` / `copy` / `package` / `clock` / `info` |
| Zaznaczony / niezaznaczony | `circle-check` (wypełnione) / `circle` |
| Znaczek: film / zdjęcie / zdjęcie ruchome | `play` (wypełnione) / `image` / `circle-play` |
| Znaczek: GIF, HDR, RAW | tekst w labelSmall, bez ikony |

## 8. Ruch

- **DS-RUCH-1** Specyfikacje ruchu pochodzą z `KliszaMotionScheme` (D-404), zwartszej odmiany `MotionScheme.expressive()` Material 3: animacje przestrzenne (pozycja, rozmiar) korzystają ze sprężyn przestrzennych, a efekty (krycie, kolor) ze sprężyn efektów. Przejścia ekranów, okien, pasków i Przeglądarki biorą sprężyny z `KliszaMotion` z jawnym progiem widoczności, bez niewidocznych ogonów animacji. Zmiany wartości agent zapisuje w dzienniku.
- **DS-RUCH-2** Kluczowe animacje:
  - **otwarcie elementu:** przejście współdzielonego elementu z kafelka do przeglądarki. To jedyny „wielki moment” ruchu w aplikacji;
  - **zamknięcie przeciągnięciem:** zdjęcie zmniejsza się i blednie proporcjonalnie do przeciągnięcia, a po puszczeniu leci sprężyną na swój kafelek;
  - **zmiana gęstości siatki:** kafelki skalują się względem punktu pod palcami, z przenikaniem do nowego układu;
  - **zaznaczenie:** kafelek kurczy się do 88% z zaokrągleniem 12 dp, a znacznik pojawia się ze sprężyną;
  - **ulubione:** serce wypełnia się ze skalą 1 → 1,2 → 1;
  - **zakładki:** podświetlenie segmentu przesuwa się i morfuje;
  - **górny pasek:** chowa się razem z przewijaniem, sterowany przewinięciem w stosunku 1:1 bez przyspieszania kafelków ani przesuwania układu siatki (D-398);
  - **przewijanie (bezwładność):** po puszczeniu palca treść hamuje wykładniczo i liniowo względem prędkości gestu, zbliżenie do Galerii MIUI (D-398), bez gwałtownego urywania krótkich ruchów i bez nieczytelnego rozpędzania długich machnięć;
  - **wysyłka:** wskaźnik Ciemni pokazuje falisty wskaźnik postępu M3 Expressive, a poświata okna ciemni przechodzi z 14% do 32% krycia. Lampa się zapala, gdy „wywołuje”;
  - **ładowanie bez znanego postępu**, np. pierwsze indeksowanie: wskaźnik z morfującymi kształtami M3 Expressive.
- **DS-RUCH-3** Przy wyłączonych animacjach w systemie (skala animacji 0) przejścia są natychmiastowe albo krótkie przenikania, a falisty wskaźnik staje się zwykłym paskiem.

## 9. Haptyka

| Zdarzenie | Typ (Compose `HapticFeedbackType`) |
|---|---|
| Wejście w tryb zaznaczania | `LongPress` |
| Każdy nowy kafelek przy zaznaczaniu przeciągnięciem | `SegmentFrequentTick` |
| Przeskok gęstości siatki | `GestureThresholdActivate` |
| Ulubione włączone / wyłączone | `ToggleOn` / `ToggleOff` |
| Pełna sekunda na pasku klatek | `SegmentFrequentTick` |
| Potwierdzenie operacji (przeniesiono, wysłano) | `Confirm` |
| Odrzucenie (błąd, akcja niedostępna) | `Reject` |

Gdy przypięta wersja nie zna danego typu, agent używa najbliższego dostępnego.

## 10. Ekrany

### DS-EKRANY-1 · Górny pasek i zakładki

```
┌──────────────────────────────────────────────┐
│ ( Zdjęcia │ Albumy )             [◫•]   [⋮] │
└──────────────────────────────────────────────┘
```

- Wysokość 64 dp, tło `surface`.
- Zakładki to połączona grupa przycisków z segmentami po 40 dp wysokości. Wybrany segment ma tło `primaryContainer`, a tekst labelLarge.
- `[◫•]` to wskaźnik Ciemni (znak Ciemni z kropką stanu lub pierścieniem postępu), z celem dotyku 48 dp. Kropka stanu ma 8 dp i obwódkę 2 dp w kolorze `surface`, a jej środek leży na prawym górnym rogu znaku, który zakrywa (D-377). Ten sam wskaźnik jest w nagłówku albumu.
- „Dodaj album” jest w rzędzie skrótów zakładki Albumy, a nie w pasku (DS-EKRANY-5, D-383).
- `[⋮]` stoi na prawo od wskaźnika Ciemni na każdym ekranie, który ma wskaźnik: w galerii, w albumie i w kolekcjach Ulubione, Filmy, Zrzuty ekranu i Prywatne. Kolekcja ma w menu „Sortuj”, a jej kolejność jest zapamiętana osobno (D-380).
- **Menu trzech kropek:** otwarcie przyciemnia ekran płynnie, tak samo jak okno dialogowe (czarna warstwa z `backgroundDimAmount` motywu, sprężyna efektów M3). Każda pozycja ma ikonę Lucide 24 dp. W menu albumu pozycje są w porządku alfabetycznym, a „Usuń album” stoi na końcu pod linią 1 dp `outlineVariant` (D-380).
- Ekrany otwierane z galerii (Centrum Ciemni, Ustawienia, album, Kosz, Statystyki, Sprzątacz i pozostałe) mają w linii nagłówka strzałkę `arrow-left` z celem dotyku 48 dp. Strzałka stoi przy lewej krawędzi treści. Tekstowego przycisku „Wstecz” nie ma nigdzie w aplikacji (D-375).

### DS-EKRANY-2 · Zdjęcia

```
Sobota, 3 października
┌────┬────┬────┬────┐
│    │    │    │  ▶ │
├────┼────┼────┼────┤
│ ♥  │    │
└────┴────┘
Piątek, 2 października
┌────┬────┬────┬────┐
```

- Nagłówki dni (labelLarge 600, `onSurface`) i miesięcy (titleMedium), bez tła i linii.
- Uchwyt szybkiego przewijania to smukła kapsuła 12×44 dp, 4 dp od prawej krawędzi, z celem dotyku 48×52 dp, na delikatnej szynie 2 dp (`outlineVariant`). W spoczynku ma neutralne tło motywu z cienkim obrysem i pionowym rdzeniem `primary` (Maska); po chwyceniu lub fokusie morfuje sprężyną przestrzenną M3 w asymetryczną zakładkę 22×52 dp w kolorze `primary` z parą szewronów `onPrimary` i lekką haptyką. Pojawia się bez opóźnienia (sprężyna `fastEffectsSpec`), znika po 0,9 s bezczynności (`defaultEffectsSpec`), a asymetryczny dymek z datą/sortowaniem (`surfaceContainerHigh`, akcent `primary` 3 dp, `titleSmall`) płynnie się pojawia i znika po puszczeniu palca (D-399).
- Pozostałe ekrany przewijane (Albumy, Kosz, Sprzątacz, Statystyki, Centrum Ciemni, Dziennik zdarzeń, Ustawienia, foldery ukryte i oznaczane oraz arkusz „Dodaj do albumu”) pokazują spójny, smukły pasek krawędziowy 4 dp w kolorze `primary` z obwódką `surface` na szynie 2 dp, pojawiający się i znikający bez opóźnień (D-399).
- Nagłówek albumu i kolekcji (strzałka, nazwa, wskaźnik Ciemni, menu) ma 48 dp wysokości, tak samo pasek zaznaczenia w albumie (D-393).
- Przy 12 kolumnach na torze uchwytu są znaczniki lat (labelSmall).

### DS-EKRANY-3 · Kafelek i znaczki

- **Rozmiar znaczka według gęstości:**

  | | 4 kolumny | 8 kolumn | 12 kolumn |
  |---|---|---|---|
  | Ikona | 16 dp | 12 dp | symbol 8 dp: trójkąt dla filmu, kropka dla zdjęcia |
  | Odsunięcie od krawędzi | 6 dp | 4 dp | 3 dp |
  | Czas filmu | obok ikony, labelSmall | brak | brak |

- **Rogi:** lewy dolny to typ (ikona, a obok czas filmu), prawy dolny serce, lewy górny „na PC”, prawy górny pole zaznaczenia (D-381).
- **Tło znaczka:** zamiast tła w rogu `badge.halo`, czyli miękka ciemna poświata wzdłuż obrysu ikony i tekstu. Znaczek nie ma obrysu ani przesuniętego cienia, a róg zdjęcia nie jest przyciemniany (D-381).
- **Rozmiar:** wszystkie kolumny siatki mają tę samą krawędź w całych pikselach, a kafelek jest kwadratem. Resztę szerokości ekranu dzielą zewnętrzne marginesy (D-382).
- **Kosz:** w lewym dolnym rogu plakietka „3 dni” albo „czeka na wysyłkę” (pigułka `#000000A6`, labelSmall).

### DS-EKRANY-4 · Zaznaczanie

- Zaznaczony kafelek: skala 88%, zaokrąglenie 12 dp i `circle-check` 22 dp na tle `primary`.
- Niezaznaczony w trybie zaznaczania: pusty okrąg 22 dp z białym obrysem i cieniem.
- Licznik zastępuje zakładki w górnym pasku.
- Pasek akcji pływa nad dolną krawędzią: pigułka `surfaceContainerHigh` z ikonami i podpisami labelMedium.

### DS-EKRANY-5 · Albumy

```
 ┌────┐   ┌────┐   ┌────┐   ┌────┐
 │ ♥  │   │ 🔒 │   │ +▭ │   │ 🗑 │   ← skróty, równo rozmieszczone
 └────┘   └────┘   └────┘   └────┘
 Ulubione Prywatne  Dodaj    Kosz
                    album
                                        ← większy odstęp, bez nagłówka
 ┌───────┐ ┌───────┐ ┌───────┐
 │okładka│ │okładka│ │okładka│
 │       │ │       │ │       │
 └───────┘ └───────┘ └───────┘
 Aparat     Filmy     Zrzuty ekranu
 412 +3     96        58 +1

 Moje albumy
 ┌───────┐ ┌───────┐ ┌───────┐
 │okładka│ │okładka│ │okładka│
 │  412/430  │       │ │       │
 └───────┘ └───────┘ └───────┘
 F1 memy,   3D        Ukr-Ros
 reakcje i… 84        memy
 568                  302
```

- **Skróty:** Ulubione, Prywatne, „Dodaj album” (`folder-plus`) i Kosz w jednym rzędzie, każdy w równej części szerokości. Kafelki 72 dp z zaokrągleniem 20 dp. Ulubione ma miniaturę najnowszego elementu z ikoną na pigułce. Kosz, Prywatne i „Dodaj album” mają samą ikonę na `surfaceContainerHigh` (D-383).
- Pod każdym skrótem jest miejsce na linię liczby, także gdy jej nie ma, więc rząd skrótów ma stałą wysokość. Kafelek skrótu ma u dołu zaokrąglenie 4 dp, żeby nie ucinał podpisu (D-391).
- **Aparat, Filmy i Zrzuty ekranu** to pierwsza sekcja, bez nagłówka: albumy aparatu, a po nich Filmy i Zrzuty ekranu jako okładki albumów z miniaturą najnowszego elementu, bez ikony na okładce. Od skrótów i od „Moje albumy” dzieli ją około 40 dp zamiast zwykłych 12 dp. Na telefonie referencyjnym trzeci rząd „Moje albumy” zaczyna się pod paskiem nawigacji (D-376, D-383, D-391).
- **Okładka ma miniaturę w swoim rozmiarze:** okładka większa od kafelka 4 kolumn zamawia krawędź zaokrągloną w górę do 90 px. Gdy miniatura MediaStore jest mniejsza, Klisza dekoduje oryginał zamiast ją rozciągać (D-385).
- **Okładki albumów:**
  - zaokrąglenie 16 dp; obszar dotyku ma u dołu zaokrąglenie 4 dp, żeby nie ucinał podpisu;
  - nazwa w titleSmall (pogrubiona), najwyżej 2 linie, a pod nią liczba w labelMedium `onSurfaceVariant` z kryciem 78% (kontrast co najmniej 4,5:1 w obu motywach);
  - obok liczby „+N” w labelMedium z wagą 600 w `status.addedToday`: elementy, które trafiły do folderu od lokalnej północy (nowe pliki i przeniesione do albumu). Filmy i Zrzuty ekranu liczą nowe pliki. O północy, także przy otwartej zakładce, „+N” zanika liniowo przez 2 s. Doba to dzień kalendarzowy według zegara telefonu, więc przy zmianie czasu trwa 23 albo 25 godzin (D-384);
  - album archiwizowany ma w lewym dolnym rogu okładki pigułkę z małym pierścieniem postępu i „412/430” (cyfry tabelaryczne);
  - plakietka „18 nowych” ma tło `primaryContainer`.

### DS-EKRANY-6 · Przeglądarka

```
┌──────────────────────────────────────┐
│ Sobota, 3 października 2026 · 03:50 ⋮│  ← titleMedium, viewer.content; ⋮ Opcje
│ [ig] Zrzut ekranu · Instagram        │  ← bodySmall, viewer.content 80%
│                                      │
│              (zdjęcie)               │
│                                      │
│ ▕▒▒▒▒▒▒▒▒▒▒▒│▒▒▒▒▒▒▒▒▒▒▕   0:03 / 0:42│  ← pasek klatek (film)
│   [✎]    [♥]    [◫]    [🗑]    [ⓘ]   │
└──────────────────────────────────────┘
```

- **Tło i nagłówek:** tło `viewer.background`. Nagłówek to pełny pas tego koloru z ostrą krawędzią, bez gradientu: zaczyna się pod paskiem stanu, data stoi 16 dp niżej, a pod podpisem jest 12 dp; ⋮ jest wyśrodkowane w pionie. W jasnym motywie tło, pasy i paski systemu są jasne, a w ciemnym czarne (D-432, D-439). Ikona aplikacji źródłowej ma 16 dp i zaokrąglenie 4 dp. Opcje to pionowe trzy kropki `ellipsis-vertical` w prawym górnym rogu, jak na innych ekranach (D-392). Arkusz Opcji nie ma nagłówka (D-431).
- **Dolny pasek** to pełny pas `viewer.background`, który przechodzi w pasek nawigacji systemu; ikony stoją 4 dp pod jego górną krawędzią i 12 dp nad paskiem nawigacji. Oba pasy mogą zasłonić brzeg zdjęcia lub filmu (D-439). Pasek ma zawsze pięć ikon 24 dp z celem 48 dp, równo rozmieszczonych, od lewej: Edytuj (znak edycji), Ulubione, Wyślij do Ciemni (znak Ciemni), Kosz i Szczegóły (`info`). Akcja niedostępna w danym miejscu jest wyszarzona, ale zostaje na swoim miejscu. „Edytuj” na razie pokazuje komunikat, że edycja zdjęć albo filmów pojawi się w kolejnej wersji. Przycisku ukrywania interfejsu nie ma: interfejs chowa tapnięcie zdjęcia (D-392, D-431).
- **Chowanie interfejsu:** nagłówek wyjeżdża w górę, a dolny pasek w dół, razem z przenikaniem. Ruch podąża za animacją pasków systemu, więc interfejs Kliszy i paski telefonu chowają się i wracają jednocześnie. Kontrolki mają stałe wcięcia, więc nie skaczą przy zmianie pasków (D-392).
- **Kopiowanie przytrzymaniem:** przytrzymanie zdjęcia przez 1,5 s kopiuje je do schowka. Po 0,25 s zdjęcie płynnie się wciska (do 96%), a po skopiowaniu wraca sprężyście i nad zdjęciem przechodzi biały błysk (60% krycia, 0,5 s), z haptyką potwierdzenia. Nie dotyczy filmów ani Prywatnych (D-392).
- **Pasek klatek:**
  - leży nad dolnym pasem, na obrazie, i przesuwa się w bok razem ze stroną filmu, tak jak prędkość, ikonka dźwięku i przycisk odtwarzania (D-440);
  - wysokość 48 dp, klatki w kontenerze z zaokrągleniem 8 dp;
  - znacznik pozycji: biała linia 3 dp z cieniem i uchwytem 12 dp;
  - czasy w labelSmall, cyfry tabelaryczne.
- **Ikonka dźwięku:** 32 dp na pigułce `#00000066` w prawym dolnym rogu obszaru filmu, nad paskiem klatek.
- **Odtwarzanie:** przycisk `play` na pigułce stoi na środku tylko przy zatrzymanym filmie, także bez interfejsu. Tapnięcie odtwarzanego filmu go wstrzymuje. Przy zamknięciu do kafelka leci bieżąca klatka filmu (D-440, D-441).

### DS-EKRANY-7 · Arkusze i okienka

- **Arkusze:** modalne arkusze M3 z uchwytem i zaokrągleniem 28 dp na górze. Tytuł titleLarge.
- **„Dodaj do albumu”:**
  - stos miniatur zaznaczenia: do 3 warstw przesuniętych o 6 dp;
  - plakietka liczby w kolorze `primary`;
  - pasek „Nowy album” i ostatnich celów z kafelkami 72 dp.
- **Okienka:** M3, zaokrąglenie 28 dp, tytuł titleLarge, treść bodyLarge. Akcja domyślna jest wypełniona, pozostałe tekstowe. Akcja niszcząca („Usuń”, „Usuń na zawsze”, „Usuń album”, „Anuluj Paczkę”, „Rozłącz Kliszę”, „Zapomnij Ciemnię”) jest wypełnionym przyciskiem w kolorze `error` (D-445).
- **Paski komunikatów:** akcja („Otwórz centrum”, „Cofnij”, „Przejdź”) jest wypełnionym przyciskiem `inversePrimary` z tekstem `inverseSurface`; zamknięcie ma ikonę `x` (D-442).
- **Ostrzeżenia z miniaturami** (niewysłane, prywatne): rząd do 6 miniatur 48 dp z zaokrągleniem 8 dp i „+N” na ostatniej.

### DS-EKRANY-8 · Pierwsze uruchomienie

- Ekrany wyśrodkowane, z jednym nagłówkiem displayMedium i jednym akapitem bodyLarge.
- Pierwszy ekran pokazuje ikonę Kliszy 96 dp.
- Kolejne kroki mają ikonę Lucide 32 dp w okręgu 72 dp `primaryContainer`.
- Przycisk główny jest u dołu, na pełną szerokość, a „Pomiń” jako przycisk tekstowy nad nim.
- Postęp kroków to rząd kropek, a bieżąca kropka jest wydłużona w pigułkę.

### DS-EKRANY-9 · Centrum Ciemni i okno ciemni

```
╭──────────────────────────────────────╮
│  [ikona Ciemni 32]  NIGHT-PC         │  ← darkroom.room + poświata lampy
│                                      │     (w obu motywach!)
│  ● Połączono · Wi-Fi · 4 ms          │
│  Wolne 412 GB · Ciemnia 0.6.0        │
│                                      │
│  (Testuj połączenie) (Rozłącz Kliszę)│
╰──────────────────────────────────────╯
 W toku
 [miniatury]  9/14 · 46 MB/s · ~12 s  ═══〰〰〰═══
```

- **Okno ciemni** to karta z zaokrągleniem 28 dp i tłem `darkroom.room`.
  - Poświata to gradient promienisty koloru Lampy od prawego górnego narożnika, z kryciem według DS-RUCH-2.
  - Tekst ma kolor `darkroom.content`: nazwa komputera titleLarge, reszta bodySmall. Znak Ciemni 32 dp stoi w jednej linii przed nazwą komputera, 8 dp od niej (D-430).
  - Przyciski stoją w jednym rzędzie, 12 dp pod tekstem, z lewą krawędzią na linii tekstu; przy dużym tekście drugi przechodzi do nowej linii.
  - „Testuj połączenie” ma obrys w kolorze Lampy i tło Lampy z kryciem 16%. „Rozłącz Kliszę” jest obrysowany w `darkroom.content` i pyta o potwierdzenie (D-374).
- **Reszta Centrum** podlega motywowi.
- **Menu Centrum** to `ellipsis-vertical` w linii tytułu z pozycjami „Dziennik zdarzeń”, „Kolejka”, „Pokaż całą historię” i „Skanuj kod” (D-443). „Kolejka” otwiera stronę z trybem kolejki, przyciskiem „Wyślij kolejkę” i oczekującymi Paczkami. Przycisk „Skanuj kod” stoi pod oknem ciemni tylko przed pierwszym parowaniem (D-430).
- **Historia** pokazuje 4 ostatnio zakończone Paczki. „Pokaż całą historię” w menu otwiera stronę ze wszystkimi Paczkami od najnowszej (D-430, D-443).
- **Postęp paczki** to falisty pasek postępu M3 Expressive w kolorze `primary`.
- **Karty błędów** mają tło `errorContainer`, a kod błędu jest w pigułce obok tytułu.

### DS-EKRANY-10 · Statystyki, Sprzątacz, Kosz

- **Statystyki:**
  - karty na `surfaceContainerLow`;
  - rekordy jako wiersze z miniaturą 56 dp (zaokrąglenie 12 dp), wartością titleMedium i opisem bodySmall;
  - wykresy słupkowe w kolorze `primary`, słupki zaokrąglone 4 dp u góry, odstęp 2 dp, etykiety labelSmall;
  - lista rozdzielczości filmów pokazuje 10 najczęstszych. Przycisk tekstowy „Pokaż wszystkie (N)” pod listą rozwija ją, a „Zwiń” zwija (D-434).
- **Sprzątacz:**
  - na górze wyśrodkowany kontener `primaryContainer` z zaokrągleniem 28 dp: wielka liczba odzyskiwanego miejsca (displayMedium) i pod nią „Możesz odzyskać” (bodyLarge), 24 dp od pierwszej karty;
  - karty kategorii na `surfaceContainer` ze stosem 3 miniatur przesuniętych o 8 dp, liczbą i zyskiem; „Duże i nieotwierane” przez pierwsze X dni ma pod opisem „Otwarcia liczone od 4 grudnia” (D-390);
  - plakietka „Zostaw” ma tło `tertiaryContainer`.
- **Kosz:**
  - baner o jutrzejszym usunięciu na `secondaryContainer`;
  - kafelek „Prywatne · N” z kłódką na `surfaceContainerHigh`.

### DS-EKRANY-11 · Stany puste i ładowanie

- Ikona Lucide 48 dp w okręgu 96 dp `surfaceContainerHigh`, pod nią jedno zdanie bodyLarge i, jeśli ma sens, przycisk.
- Wcześniej niezaładowane miniatury zastępuje ThumbHash, a nie szare kwadraty ani migający szkielet.

## 11. Język interfejsu

- **DS-JEZYK-1** Zdania od wielkiej litery. Żadnych wersalików, także w nagłówkach sekcji.
- **DS-JEZYK-2** Akcja ma tę samą nazwę w całym przepływie. Przycisk „Przenieś” daje komunikat „Przeniesiono”, a „Wyślij do Ciemni” daje „Wysyłanie do Ciemni” (albo „Dodano do kolejki”, gdy Paczka czeka) i „Odebrano na komputerze” (D-442).
- **DS-JEZYK-3** Błędy mówią, co się stało i co zrobić. Nie przepraszają i nie są ogólnikowe: „Komputer nieosiągalny (N4). Zezwól Ciemni w zaporze dla sieci prywatnych.”, a nie „Coś poszło nie tak”.
- **DS-JEZYK-4** Stan pusty zaprasza do działania: „Tu pojawią się twoje zdjęcia i filmy”, „Nic do posprzątania”, „Kosz jest pusty”.
- **DS-JEZYK-5** Separator `·` jest dozwolony tylko w zwięzłych liniach stanu (liczniki, metadane), najwyżej dwa razy w linii.
- **DS-JEZYK-6** Zwracanie się do użytkownika na „ty”, bez form grzecznościowych i bez wykrzykników.

## 12. Dostępność

- **DS-DOSTEP-1** Kontrast tekstu co najmniej 4,5:1, a dużego tekstu i ikon co najmniej 3:1, w obu motywach. Weryfikuje to test na tokenach z tabeli 3.2.
- **DS-DOSTEP-2** Cel dotyku co najmniej 48 dp wszędzie poza siatką przy 12 kolumnach (D-037).
- **DS-DOSTEP-3** Teksty skalują się do 200% bez ucinania znaczenia: nazwy albumów i podpisy zawijają się albo kończą wielokropkiem, a liczby pozostają widoczne.
- **DS-DOSTEP-4** Każda ikona-akcja ma opis dla czytnika ekranu. Znaczki są czytane w opisie kafelka (KL-SIATKA-6).

## 13. Ikony aplikacji i grafiki

### 13.1 Koncepcja

Obie ikony mają tę samą geometrię: zaokrąglony kadr, który krzywa S dzieli na niebo i ziemię. Krzywa jest symetryczna względem środka, jak w symbolu yin-yang. Na niebie świeci słońce, a w ziemi jest jego odbicie: to samo koło obrócone o 180°, w przeciwnym tonie. Jak kropki yin-yang, każda połowa ma w sobie odrobinę przeciwieństwa.

- **Klisza (pozytyw):** jasne tło w gradiencie Maski, znak w kolorze Atramentu, odbicie prześwituje tłem.
- **Ciemnia (negatyw):** tło Ciemni z poświatą, znak w kolorze Lampy, odbicie prześwituje ciemnością.

Od pętli 2 ikony mają głębię wariantu C · Okno (D-421). Kadr jest oknem z cieniem wewnątrz, przez które widać scenę. Słońce w Kliszy ma ciepłą poświatę, a grzbiet wzgórza jasną krawędź. Odbicie jest wgłębione w ziemi, a kadr rzuca na tło miękki cień. W Ciemni kadr świeci jak lampa ciemniowa: czerwona poświata otacza kadr i wypełnia niebo wokół słońca, a znak ma gradienty Lampy. Kształt, układ i kolory bazowe są takie jak wyżej.

### 13.2 Geometria (płótno 108)

| Element | Wartość |
|---|---|
| Kadr | prostokąt 30–78 × 30–78, zaokrąglenie 12, obrys 4,75 |
| Krzywa S | `M26 67 C43 67 44 54 54 54 C64 54 65 41 82 41`, symetryczna punktowo względem (54, 54) |
| Słońce | koło (43, 43), r 6 |
| Odbicie | koło (65, 65), r 6, wycięte z ziemi |
| Strefa bezpieczna | znak mieści się w okręgu o średnicy 66 wokół środka |
| Głębia Kliszy | światło tła z (30, 24), r 78; cień kadru przesunięty o (1,6; 3,6), 17 pierścieni co 0,4 w warstwie tła; poświata słońca r 20; cień wewnątrz kadru 32,4–39; obrys kadru w gradiencie po przekątnej |
| Głębia Ciemni | winieta tła z (54, 46), r 46; poświata Lampy wokół kadru, 14 pierścieni co 0,45; cień kadru przesunięty o (1,6; 3,6), 17 pierścieni co 0,4; poświata nieba r 22; cień wewnątrz kadru 32,4–39; obrys kadru w gradiencie po przekątnej; całość przycięta do kafla |

### 13.3 Pliki

| Plik | Przeznaczenie |
|---|---|
| `assets/icons/klisza/klisza-icon.svg`, `assets/icons/ciemnia/ciemnia-icon.svg` | Kompozyty 1024 px (obszar widoczny 72 z 108): README, podglądy, źródło `.ico` |
| `assets/icons/ciemnia/ciemnia-icon-small.svg` | Uproszczone źródło klatek ICO 16–24 px: płaska Lampa na tle z winietą |
| `assets/icons/klisza/adaptive-*.svg` | Źródła warstw adaptacyjnych: tło z cieniem kadru, przód z głębią, płaski monochrom |
| `assets/icons/klisza/android/*.xml` | VectorDrawable tła i przodu wygenerowane z SVG przez `icon-gen` oraz ręcznie pisane `ic_launcher.xml`, monochrom i ikona powiadomień. `icon-gen` kopiuje wszystkie do `res/` |
| `assets/icons/klisza/notification-icon.svg`, `android/ic_stat_klisza.xml` | Mała ikona powiadomień |
| `assets/icons/ciemnia/tray/tray-<stan>-<motyw>.svg` | Ikony zasobnika 16×16: stany `idle`, `receiving`, `paused`, `unpaired`, `error` × motyw paska `light`/`dark` |
| `assets/icons/ui/ciemnia-glyph.svg` | Znak Ciemni w konwencji Lucide do interfejsu Kliszy |
| `assets/readme/banner-light.svg`, `banner-dark.svg` | Baner nagłówka README w wersji jasnej i ciemnej, 1600×440, z obiema ikonami osadzonymi przez `<image>` |
| `assets/social/social-preview.svg` i `.png` | Obraz podglądu repozytorium 1280×640 (D-104) z ikonami osadzonymi przez `<image>` |
| `assets/icons/podglad-ikon.png` | Arkusz podglądowy: rozmiary, maski launchera, monochrom, klatki ICO Ciemni na obu paskach zadań, zasobnik w 16/24/32 px |
| `assets/design-makieta.png` | Poglądowa makieta czterech ekranów w palecie z sekcji 3. Wskazuje kierunek, a nie wymiary co do piksela; w razie rozbieżności wiąże tekst tego dokumentu. |

### 13.4 Generowanie przez agenta

- **DS-GRAFIKA-1** `tools/icon-gen`, narzędzie w Rust na bazie `resvg`, generuje:
  - `ciemnia.ico` (16, 20, 24, 32, 48, 64, 256): klatki 32–256 z `ciemnia-icon.svg`, a 16, 20 i 24 z `ciemnia-icon-small.svg`, bo gradienty i cienie zamieniają się tam w szum. Powiadomienia Windows biorą klatkę 64 px z zasobu EXE;
  - ikony zasobnika `.ico` (16, 20, 24, 32, 40, 48) dla każdego stanu i motywu. Windows bierze rozmiar małej ikony według skalowania ekranu: 16 px przy 100%, 20 przy 125%, 24 przy 150% i 32 przy 200%;
  - pliki PNG do README: ikony 512 px oraz banery `docs/img/banner-light.png` i `banner-dark.png`;
  - `assets/social/social-preview.png`. Napisy banerów i obrazu podglądu składa wyłącznie font Instrument Sans z Kliszy, bez fontów systemowych, a tekst, którego nie da się nim złożyć, jest błędem generatora (D-424);
  - VectorDrawable tła i przodu ikony launchera z `adaptive-background.svg` i `adaptive-foreground.svg`. Generator odrzuca funkcje SVG, których VectorDrawable nie rysuje, zamiast je przybliżać;
  - kopie pięciu plików `assets/icons/klisza/android/` w `android/app/src/main/res/`, z nagłówkiem wskazującym źródło. Porównanie XML pomija końce linii CRLF.

  Wynik jest deterministyczny i wchodzi do repo, a CI sprawdza, że ponowne wygenerowanie nie zmienia plików.
- **DS-GRAFIKA-2** Stany zasobnika:
  - `receiving`: ziemia i słońce w kolorze Lampy, bo lampa w ciemni się zapala;
  - `paused`: cały znak z kryciem 45%;
  - `unpaired`: pusty kadr z konturem słońca;
  - `error`: czerwona kropka z „!” w prawym dolnym rogu, z obwódką w kolorze paska.
- **DS-GRAFIKA-3** Obraz podglądu repozytorium: lewa górna część w kolorze Papieru z ikoną i nazwą Kliszy, prawa dolna w kolorze Ciemni z ikoną i nazwą Ciemni, rozdzielone tą samą krzywą S co w ikonach. PNG renderuje `icon-gen` z SVG z fontem Instrument Sans. Wgranie obrazu w ustawieniach repozytorium jest zadaniem właściciela na liście kontrolnej, a nie instrukcją w README (D-415, D-424).
  - Baner README ma wersję jasną (karta w kolorze Papieru z ciepłym światłem) i ciemną (karta w kolorze Ciemni z poświatą). Obie pokazują ikony Kliszy i Ciemni, nazwę „Klisza i Ciemnia”, dwuwierszowy opis i krzywą S w prawym dolnym rogu, a README wybiera wersję przez `<picture>` i `prefers-color-scheme`.
- **DS-GRAFIKA-4** Ikony aplikacji z głębią i płaskie wyjątki (D-410, D-421):
  - Głębię budują wyłącznie środki VectorDrawable: gradienty liniowe i kołowe radialne, półprzezroczyste kształty i przycinanie ścieżką. Miękki cień i poświata to nałożone pierścienie o kryciu kilku procent, bo VectorDrawable nie ma rozmyć.
  - Cień kadru leży w warstwie tła, a znak w warstwie przedniej, więc paralaksa launchera przesuwa znak względem cienia.
  - Płaskie zostają: warstwa monochromatyczna, ikona powiadomień, znak Ciemni w interfejsie Kliszy i ikony zasobnika, bo system je przebarwia. Klatki ICO Ciemni 16–24 px mają uproszczone źródło z płaską Lampą na tle z winietą.
  - Kompozyt `ciemnia-icon.svg` jest przycięty do kafla, więc cień i poświata nie zabarwiają przezroczystych narożników klatek ICO.
  - Kompozyt `klisza-icon.svg` odpowiada złożeniu warstw adaptacyjnych.

## 14. Ciemnia: wygląd w Windows

- **DS-WINDOWS-1** Menu zasobnika jest natywne i tekstowe, bez rysowania własnego (D-046).
- **DS-WINDOWS-2** Okno parowania:
  - czcionka systemowa (Segoe UI Variable, bo to Windows, a nie Klisza);
  - na Windows 11 tło Mica, ustawiane jednym atrybutem DWM;
  - ciemny pasek tytułu w ciemnym motywie aplikacji;
  - u góry ikona Ciemni 32 px i tytuł „Sparuj Kliszę”;
  - kod QR na białym panelu z zaokrągleniem 16 px, zawsze ciemny na jasnym (CI-PAROWANIE-2);
  - pod nim instrukcja, adresy i odliczanie z cyframi tabelarycznymi.
- **DS-WINDOWS-3** Powiadomienia Ciemni używają ikony aplikacji, a tekst według CI-POWIAD-2.

## 15. Strona projektu

- **DS-STRONA-1** Strona projektu leży w `site/` i trafia na GitHub Pages przez workflow `pages.yml` pod adres `https://nightbossman.github.io/Klisza/` (D-428, D-449). To HTML i CSS po polsku (`lang="pl"`) bez frameworka. Lokalny `site.js` obsługuje pasek filmu, okna i symulację wysyłki. Bez skryptu pozostają opis, oba przyciski pobierania i odnośniki do README i repozytorium. Strona pokazuje
  - obie ikony, nazwę „Klisza i Ciemnia” i jednozdaniowy opis;
  - cztery zalety: Galeria, Ciemnia, Sieć lokalna i Prywatność. Każda obietnica wynika z kodu, manifestu albo protokołu, np. „tylko w sieci lokalnej” z PR-OGOLNE-10;
  - w oknie „Funkcje” zrzuty Zdjęć, Albumów, Sprzątacza, Centrum Ciemni i parowania z O5 w motywie systemu;
  - przyciski pobierania prowadzące do `releases/latest/download/klisza.apk` i `ciemnia.exe`, więc strona nie zmienia się przy wydaniach;
  - odnośniki do repozytorium, instalacji, wydań i licencji.
- **DS-STRONA-2** Strona nie pobiera niczego z innych domen i niczego nie śledzi: bez ciasteczek, statystyk i fontów z zewnątrz. Font Instrument Sans z Kliszy i jego licencja OFL leżą w `site/fonts/`, a ikony, zrzuty i obraz podglądu w `site/img/` jako kopie z `assets/` i `docs/img/`. Zmiana źródła wymaga zmiany kopii w tym samym commicie. W `site/img/` leżą też kadry WebP, ich miniatury oraz znaki z lucide-gen z licencją Lucide. Polityka CSP w meta ma `default-src 'none'` i dopuszcza tylko obrazy, style, skrypt i font z własnej domeny. Meta Open Graph wskazuje obraz podglądu repozytorium, a favicon to `klisza-icon.svg`.
- **DS-STRONA-3** Bez przewijania: przy 1280 × 720, 1366 × 768, 1920 × 1080, 360 × 640, 390 × 844 i 768 × 1024, w obu motywach, `scrollHeight` nie przekracza wysokości okna. W mniejszym oknie, przy powiększeniu 200% lub w otwartym oknie szczegółów przewijanie zapewnia dostęp do całej treści.
- **DS-STRONA-4** Kadr na ciemnym tle, jasne napisy i akcent dobrany do kadru. Pobieranie Kliszy w gradiencie Maski z tekstem w kolorze Atramentu, Ciemni na ciemnym tle z jasną obwódką. Oba przyciski mają co najmniej 56 px wysokości. Okna i zrzuty reagują na `prefers-color-scheme`. Tekst ma kontrast co najmniej 4,5:1 (DS-DOSTEP-1). Kadry zmienia się miniaturami, strzałkami, klawiaturą i gestem. Pokaz slajdów startuje tylko na żądanie. `prefers-reduced-motion` wyłącza animacje i ruch zdjęcia za kursorem. Symulacja na wybranym kadrze nie odczytuje ani nie wysyła plików odwiedzającego.
