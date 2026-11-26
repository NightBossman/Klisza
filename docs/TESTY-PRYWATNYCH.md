# Odbiór Prywatnych (E5)

Próby wykonaj na podpisanym APK z własnymi plikami demonstracyjnymi z `tools/demo-media`. Na potrzeby testów wybierz pliki, które można przenieść z powrotem albo usunąć.

- **KL-PRYWATNE-1** Zaznacz zdjęcie i film, wybierz „Dodaj do albumu” i „Prywatne”. Sprawdź, że źródła zniknęły z Galerii MIUI. Jeśli jest karta SD, powtórz próbę ze zdjęciem z karty. Sprawdź, że Prywatne leżą w pamięci telefonu.
- **KL-PRYWATNE-2** Otwórz Prywatne odciskiem palca i osobno PIN-em telefonu. Anulowanie monitu pozostawia zamknięty album. Sprawdź możliwość ponowienia.
- **KL-PRYWATNE-3** Wyjdź z albumu i spróbuj wejść ponownie. Wygaszaj ekran przy otwartej siatce, Przeglądarce i zaznaczeniu. Wróć z tła raz przed upływem 15 sekund i raz po nim. Po wymaganym odblokowaniu Klisza wraca do siatki.
- **KL-PRYWATNE-4** Otwórz ostatnie aplikacje z siatki i Przeglądarki Prywatnych. Karta Kliszy ma ukryty podgląd. Zrzut ekranu z siatki nadal działa.
- **KL-PRYWATNE-5** Sprawdź, że kafelek Prywatnych ma kłódkę, bez okładki i licznika. Elementy znikają ze Zdjęć, Ulubionych, Filmów, Zrzutów ekranu, okładek albumów i celów „Dodaj do albumu”. Wypróbuj też widok z włączonym „Pokaż ukryte”.
- **KL-PRYWATNE-6** Otwórz zdjęcie i film z siatki. Zaznacz kilka plików. Użyj „Wyjmij z Prywatnych” z Opcji Przeglądarki i z zaznaczenia. Wybierz album i sprawdź, że pliki się w nim pojawiły.
- Powtórz otwieranie, wybór folderu i wyjmowanie w jasnym i ciemnym motywie, z tekstem 200%, TalkBack i systemową skalą animacji 0.

Próby Kosza, Statystyk, Sprzątacza oraz kolejki i powiadomień Ciemni należą do F, G, H i T. Test instrumentacyjny E5 sprawdza obecne projekcje indeksu, odrzucenie ścieżki Prywatnych z MediaStore i otwarcia z menedżera plików, zachowanie zawartości i metadanych oraz odmowę przeniesienia przy zamkniętym albumie.
