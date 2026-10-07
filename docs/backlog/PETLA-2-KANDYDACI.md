# Kandydaci do pętli 2

> **NOTATKI WŁAŚCICIELA. NIE IMPLEMENTOWAĆ.**
> Ten plik nie jest planem. Agent może go czytać wyłącznie dla kontekstu (D-015).
> Pozycje trafiają do realizacji tylko przez nowy plan `docs/plans/LOOP-2.md`.

## Odłożone podczas planowania

### Selekcja „zostaw / do kosza”
Przegląd zdjęć na pełnym ekranie jedno po drugim: gest w górę „zostaw”, w dół „do kosza”, gest wstecz cofa. Ma stać się krokiem 2 przepływu „Archiwizuj album” (D-102). Fotografowie nazywają ten etap *cullingiem*.

### Lekka edycja zdjęć
Przycinanie, obrót, korekta kolorów. Obrót JPEG może być bezstratny przez zmianę znacznika orientacji EXIF, bez ponownej kompresji. Do decyzji: edycja nadpisuje oryginał czy zawsze tworzy kopię jak znak wodny (D-045).

### Przycinanie filmów
Usuwanie czarnych początków i końców. Media3 Transformer potrafi przekodować tylko fragment do najbliższej klatki kluczowej, a resztę skopiować bez straty jakości. Interfejs: dwa uchwyty na pasku klatek (KL-WIDEO-1). Opcjonalnie automatyczne wykrywanie czarnych fragmentów na podstawie jasności klatek z paska.

### Znak wodny na filmach
Media3 Transformer z nakładką tekstową, z tymi samymi presetami co dla zdjęć (KL-ZNAK-3). Wymaga ponownego kodowania filmu.

### Albumy wirtualne
Element w wielu albumach bez kopiowania pliku. Widoczne tylko w Kliszy, a nie w innych aplikacjach ani w Ciemni.

### Przesunięcie kadru okładki albumu
Wybór fragmentu zdjęcia widocznego w kwadratowej okładce (D-056).

### Ostrzeżenie przy systemowym udostępnianiu Prywatnych
Takie jak przy wysyłce do Ciemni (KL-PRYWATNE-7), ale dla „Udostępnij”.

### Wyszukiwanie semantyczne na urządzeniu
Na przykład „pies na plaży”, bez chmury, przez lekki model osadzeń obrazów (typu MobileCLIP). Indeks budowany w tle podczas ładowania.

### Widok mapy
Zdjęcia na mapie według GPS z EXIF. Uprawnienie `ACCESS_MEDIA_LOCATION` jest już w pętli 1 (D-023).

### Dodatkowe dekodery
JPEG XL, TIFF i RAW, jeśli nie weszły w pętli 1 (D-029).

### Ultra HDR
Wyświetlanie w HDR po zmianie telefonu na Androida 14 lub nowszego (D-021).

## Obserwacje z używania

Tu właściciel notuje, co zauważył w pierwszych tygodniach, zanim powstanie plan pętli 2. Jedna obserwacja na wpis:

```
- RRRR-MM-DD · ekran/funkcja · co się stało · czego oczekiwałem · (kod błędu albo dziennik, jeśli był)
```

Dziennik zdarzeń z Centrum Ciemni („Kopiuj dziennik”) i z Ciemni (`logs\ciemnia.log`) można wkleić bezpośrednio pod wpisem.

- brak wpisów
