# Review mapy albumów i kliknięć Ciemni (R12)

Review z 2026-10-13 jest źródłem hipotez. Zakres realizacji wynika ze zgłoszenia właściciela, specyfikacji i kodu; szkice recenzenta nie są instrukcjami projektu (D-195).

## Zasobnik: przyczyna pominiętego PPM

Poprzedni test version_four_clicks_distinguish_mouse_keyboard_and_double_click używał WM_CONTEXTMENU (0x007b) jako dowodu PPM. Nie wysyłał WM_RBUTTONUP (0x0205). Procedura okna ignorowała ten drugi komunikat. Rozszerzona regresja przed poprawką zwróciła None zamiast Menu; po poprawce PPM od razu kolejkuje Menu, anuluje oczekiwanie lewego kliku i nie pozostawia akcji po spóźnionym WM_TIMER. Sprawdza również PPM po dwukliku, klawiaturę i obcy identyfikator ikony.

WM_CONTEXTMENU i NIN_KEYSELECT pozostają obsługiwane. Dokumentacja [Shell_NotifyIconW](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/nf-shellapi-shell_notifyiconw) opisuje zmiany komunikatów aktywacji klawiaturą przy wersji 4; samo zasymulowanie WM_CONTEXTMENU nie dowodzi obsługi rzeczywistego zwolnienia prawego przycisku. To był brak pokrycia poprzedniej poprawki, nie odwrócona konfiguracja myszy.

CI-ZASOBNIK-3: automatyczna regresja natywnego okna sprawdza oba przyciski, klawiaturę i dwuklik. Odbiór właściciela po instalacji 0.3.2: PPM otwiera menu od razu, LPM po terminie dwukliku, dwuklik otwiera folder.
