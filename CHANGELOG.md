# Changelog

## 1.8.0 — 2026-12-21

- **Motyw:** aplikacja jest jasna albo ciemna tak jak telefon lub system, można też wybrać na stałe „Jasny” lub „Ciemny”. Do tego sześć akcentów: Mono, Niebieski, Zielony, Fioletowy, Pomarańczowy i Bursztynowy. Zastępują dziesięć dawnych motywów; dotychczasowy wybór przechodzi na najbliższy odpowiednik. Ciemny motyw jest neutralny, bez granatowego odcienia.
- **Ikona aplikacji:** cztery warianty: Klasyczna (domyślna, bez zmian), Czarna, Biała i Ciemna. Dawna Minimalna przechodzi na Białą, a Szmaragd, Ametyst i Brzoskwinia na Klasyczną.
- **Ustawienia:** nowy układ z podstronami Konta, Plany zajęć, Powiadomienia, Synchronizacja, Wygląd i O aplikacji. Na górze widać konto i stan synchronizacji, a rzadsze akcje są pod „⋯”.
- **Wolny dzień:** nowe rysunki w kolorach motywu oraz sceny na Juwenalia, Halloween, Boże Narodzenie, Nowy Rok i Wielkanoc.
- **Plan na komputerze:** cały tydzień mieści się w oknie bez przewijania.
- **Listy:** podświetlony i przytrzymany wiersz wygląda wszędzie tak samo: zaokrąglony, z jedną krawędzią. Przytrzymane zajęcia w Planie nie wychodzą już poza ekran telefonu.
- **Zasobnik na komputerze:** pokazuje najbliższe zajęcia także wtedy, gdy są dopiero w kolejnych dniach, np. w sobotę te z poniedziałku.
- **Notatki:** zmiany zapisane w trakcie synchronizacji nie giną; wybór przedmiotu wyłącza filtr „Przypięte”.
- **Aktualizacje:** instalator jest sprawdzany z sumą kontrolną wydania, a nieudane sprawdzenie nie udaje już, że wersja jest najnowsza.
- **Drobne poprawki:** polskie i specjalne znaki w treściach z Moodle, pamiętanie powiadomień o terminach, sprawdziany przy częściowych błędach USOS, spójne przyciski i wyszukiwarki w Kursach i Poczcie.

## 1.7.0 — 2026-12-20

- **Prawdziwe rozmycie:** dolny pasek nawigacji, dzwonek, ustawienia, przycisk „Nowa” i przyciski wstecz rozmywają przewijaną pod nimi treść; lista przewija się pod paskiem aż do krawędzi ekranu.
- **Spójny wygląd przycisków:** pigułki, chipy i przyciski bez udawanego połysku i gradientu; płaskie akcje tekstowe („Edytuj”, „Otwórz w Notatkach”) podświetlają się po najechaniu.
- **Przycisk wstecz:** na telefonie podstrony (Ustawienia, Zmiany, kurs, wiadomość w poczcie) mają ten sam pływający przycisk w prawym górnym rogu, w rzędzie z pozostałymi akcjami; na podstronach nie ma dolnego paska.
- **Powiadomienia:** kliknięcie powiadomienia na telefonie otwiera właściwy ekran. Filtry historii zmian to przełącznik jak w Ocenach, a kosz jest okrągłym przyciskiem obok ustawień.
- **Plan:** zwarty widok tygodnia na telefonie mieści cały tydzień bez przewijania; cyfry dni pozostają czytelne podczas przesuwania między dniami.
- **Puste stany:** bez kart i pigułek, z neutralnymi podpisami; nowy pad w ilustracji „Konsola”.
- **Notatki:** wyszukiwarka w nowym, płaskim stylu (także w Kursach i Poczcie); filtr „Wszystkie | Przypięte | Przedmiot” z listą przedmiotów. W szczegółach zajęć notatkę można rozwinąć i otworzyć w Notatkach.
- **Oceny i Kursy:** zwinięte semestry i sekcje są zapamiętywane po ponownym uruchomieniu; odstęp przy „Oznacz jako przeczytane” i wyrównane wiersze nowych ocen.
- **Poczta (telefon):** wyszukiwarka w osobnym wierszu, „W przeglądarce” w wierszu filtrów zamiast w górnym pasku.
- **Klawiatura:** pola w oknach i arkuszach (logowanie do Moodle, notatki, klucze API, wyszukiwanie sal) pozostają widoczne nad klawiaturą; przy dłuższej notatce linia z kursorem nie chowa się pod klawiaturą. Po wyborze wydziału Moodle lista wydziałów zwija się („Zmień wydział”).
- **Aktualizacje:** jeden wiersz w Ustawieniach, który pokazuje sprawdzanie, dostępną wersję, pobieranie i instalację.

## 1.6.1 — 2026-12-13

- **Przycisk aktualizacji:** „Pobierz”/„Zainstaluj” był nieczytelny w motywie Grafit (jasnoszara wypełniona akcja z białym tekstem). Kolor tekstu na przyciskach akcentu dobierany jest teraz według kontrastu (co najmniej 4,5:1) we wszystkich motywach.
- **Aktualizacja w Ustawieniach:** dostępna wersja nie wstawia już sekcji na samą górę. Wiersz aktualizacji jest w sekcji „Zaawansowane”, a w nagłówku pojawia się mała plakietka z kropką (np. „Aktualizacja 1.6.0”), która otwiera szczegóły; postęp pobierania i „Zainstaluj” są dostępne z plakietki i z wiersza.
- **Opis zmian w oknie aktualizacji:** formatowanie Markdown (punktory z wcięciem, pogrubienia, kod, nagłówki) zamiast surowych znaków `**` i `-`.
- **Okna dolne (Zmień kurs, Przypisz przedmiot, Wygląd):** tło okna sięga teraz do samego dołu ekranu, także za paskiem nawigacji (wcześniej na telefonie z nawigacją gestami pod ostatnim wierszem prześwitywała zawartość ekranu); zawartość pozostaje nad paskiem gestów.

## 1.6.0 — 2026-12-13

- **Wolny dzień:** zamiast suchego „Brak zajęć” losowa ilustracja studencka z podpisem (skrzynka, klub, kanapa, łóżko, kawa, hamak, konsola, komputer); na telefonie nad napisem „Wolne”, na komputerze po lewej stronie karty.
- **Sprawdzanie w tle co godzinę** (6:00–24:00, z losowym przesunięciem na urządzeniu; w nocy bez zapytań): plan, oceny, Moodle, poczta i sprawdziany. Cały semestr nadal pobierany rzadko lub ręcznie.
- **Sprawdziany:** nowy kanał powiadomień „Sprawdziany” (domyślnie włączony) — nowe punkty, plusy, minusy i oceny cząstkowe, np. „Bazy Danych — Kolokwium 1: 18/20 pkt”. Wiele zmian trafia do jednego powiadomienia, a kliknięcie na komputerze otwiera kartę Oceny. Pierwsze sprawdzenie po instalacji lub zalogowaniu nie powiadamia.
- **Oszczędne zapytania do USOS:** godzinne sprawdzanie pobiera tylko punkty i oceny zapisanych sprawdzianów; pełne dane pobierane są tylko dla zmienionych kursów.
- **Ograniczenie przez USOS:** po odpowiedzi 429/503 aplikacja sprawdza co 6 godzin przez następną dobę.
- **Komputer:** „Styl powiadomień” domyślnie „Systemowe”; wcześniejsze „Automatycznie” działa jak „Systemowe”. Dymek w aplikacji pozostaje zapasowym.
- **Plan (komputer):** kilka gestów touchpadem pod rząd przewija kolejne tygodnie — bez blokowania i bez potrzeby ruszania kursorem.
- **Pliki z Moodle:** przycisk pobierania zapisuje plik w folderze Pobrane (z „Pokaż w folderze” i „Otwórz”), osobny przycisk „Otwórz plik” otwiera go od razu.

## 1.5.3 — 2026-12-11

- **Poczta w aplikacji (Windows):** Outlook otwiera się wewnątrz okna aplikacji (Edge WebView2). Logujesz się na stronie Microsoftu, logowanie zostaje zapamiętane, a „Wyloguj z Outlooka” je czyści. Pod paletą komend i oknami poczta pozostaje widoczna w rozmyciu. Bez WebView2 poczta otwiera się w osobnym oknie jak dotąd.
- **Powiadomienia systemowe Windows:** gdy aplikacja jest schowana lub w tle, powiadomienia trafiają do centrum powiadomień Windows. Kliknięcie otwiera właściwą kartę. Nowe ustawienie „Styl powiadomień”: Automatycznie / Systemowe / W aplikacji.
- **Menu zasobnika:** następne zajęcia, „Odśwież teraz”, „Przywróć pozycję okna”, „Uruchamiaj z systemem” i „Zakończ”.
- **Plan (komputer):** jeden gest na touchpadzie przewija dokładnie o jeden tydzień, płynnie i bez przeskakiwania siatki dni.
- **Płynniej:** pierwsze otwarcie szczegółów zajęć nie przycina.
- **Poprawki wyglądu:** wyśrodkowane pole wyszukiwania i skrót Ctrl K w pasku bocznym.
- **README:** nowy zrzut ekranu i opis funkcji na komputer.

## 1.5.2 — 2026-12-02

- **Potwierdzenia:** wylogowanie z USOS i Outlooka, odłączenie wydziału Moodle, usunięcie planu i wyczyszczenie historii powiadomień pytają o potwierdzenie.
- **Płynne okna:** okna i arkusze (m.in. „O aplikacji”, Wygląd, notatki, logowanie do Moodle, szczegóły aktualizacji) płynnie się pojawiają i znikają.
- **Status synchronizacji** w Ustawieniach: kiedy ostatnio sprawdzono, kiedy następne sprawdzenie i kiedy była pełna synchronizacja semestru.
- **Komputer (Windows):** opcja „Uruchamiaj z systemem” — aplikacja startuje schowana w zasobniku, więc powiadomienia działają w tle.
- **Komputer:** rozmyty panel szczegółów zajęć i podpowiedź po najechaniu; zmiana ikony aplikacji działa dla okna, paska zadań i zasobnika.
- **Poprawki wyglądu:** wyśrodkowane numery dni, równe „Mój plan”, ikony w Ustawieniach, podsumowanie ocen i napisy przy ikonach; kosz zamiast „Wyczyść”; zaokrąglone podświetlenie powiadomień; odstępy w przełącznikach.

## 1.5.1 — 2026-12-01

- **Sprawdzanie w tle co 6 godzin** (ok. 2:00, 8:00, 14:00, 20:00): plan na najbliższe 3 tygodnie, oceny, Moodle i poczta — powiadomienia o zmianach przychodzą szybciej. Cały semestr nadal pobierany co kilka dni lub ręcznie.
- **Komputer:** po aktualizacji aplikacja sama uruchamia się ponownie.
- **Komputer:** tylko jedna działająca kopia aplikacji — ponowne uruchomienie pokazuje już otwarte okno.
- **Komputer:** zaokrąglone podświetlenie wierszy pod kursorem zamiast kanciastej ramki.

## 1.5.0 — 2026-12-01

- **Nowy wygląd na komputerze:** płaski pasek boczny z wyszukiwarką (Ctrl K), duże nagłówki, płaskie listy bez ramek. Wiersze podświetlają się pod kursorem, a prawy klik otwiera menu kontekstowe.
- **Plan (komputer):** czytelniejsza siatka tygodnia z linią „teraz”, podpowiedź po najechaniu na zajęcia, paski obciążenia dni i informacja o następnych zajęciach.
- **Kursy (komputer):** lista kursów po lewej, szczegóły po prawej — bez przechodzenia tam i z powrotem.
- **Rozmycie tła na komputerze:** menu, kalendarz, wybór planu i paleta komend są matowe.
- **Notatki:** wybrana notatka wyróżniona paskiem akcentu.
- **Poprawki:** po ręcznym sprawdzeniu aktualizacji lista przewija się do samej góry; plan tygodnia na telefonie nie wysypuje się przy zajęciach kończących się późnym wieczorem.

## 1.4.1 — 2026-11-30

- **Rozmycie tła:** szczegóły zajęć (przeciągany arkusz) i paleta komend też są matowe — rozmycie podąża za arkuszem przy przeciąganiu. Pozostałe okna bez rozmycia mają pełne tło, nic nie prześwituje.
- Menu nie zostawiają cienia po zamknięciu.

## 1.4.0 — 2026-11-30

- **Nowy wygląd całej aplikacji:** duże nagłówki, płaskie listy, plakietki typu zajęć, spokojniejsze karty; dolny pasek bez szklanych efektów.
- **Plan (telefon):** oś czasu dnia z linią „teraz”, pasek tygodnia z obciążeniem dni, inicjały w prawym górnym rogu. Ponowne dotknięcie „Plan” w pasku przewija do dziś. Aplikacja pamięta wybrany widok (Dzień/Tydzień).
- **Przytrzymanie elementów:** menu kontekstowe na zajęciach (także w widoku tygodnia), kursach, plikach i notatkach — kopiowanie sali, otwarcie kursu, notatka do zajęć i inne.
- **Ikona aplikacji do wyboru:** sześć wariantów w Ustawienia → Wygląd (motyw i ikona w jednym arkuszu).
- **Rozmycie tła:** menu, kalendarz, arkusze i dialogi są matowe — rozmywają tylko to, co pod nimi (Android 12+, można wyłączyć w Ustawienia → Wygląd).
- **Kursy:** przycisk „← Wróć” w prawym górnym rogu, zmiana kursu z tytułu, wyraźny przycisk „Otwórz w Moodle”.
- **Oceny i Poczta:** subtelny przełącznik zamiast pigułek.
- **Notatki:** potwierdzenie usuwania, nowy wybór przedmiotu z wyszukiwarką.
- **Wprowadzenie:** odświeżony wygląd z animacjami; przełączniki powiadomień reagują niezawodnie.
- **Poprawki:** „Zarządzaj planami” prowadzi prosto do sekcji planów, komunikaty na Poczcie i popup kalendarza nie prześwitują.

## 1.3.2 — 2026-11-29

- **Aktualizacje bez górnego paska:** o nowej wersji informuje kropka na ikonie Ustawień, a w Ustawieniach jest karta „Aktualizacja”: dostępna wersja → pobieranie z postępem → „Pobrano — gotowe do instalacji” z przyciskiem „Zainstaluj” (instalacja to osobny krok). Przy błędzie można ponowić.
- **Widget na Samsungu:** widget podaje launcherowi pełną listę rozmiarów (od 2×1 do 7×7), więc można go powiększać także w pionie.

## 1.3.1 — 2026-11-29

- **Widget na Samsungu:** w wyborze widgetów jest teraz podgląd (przykładowe zajęcia) zamiast „Nie można dodać widgetu”, a widget da się powiększać w pionie i w poziomie (launcher Samsunga bez jawnego maksymalnego rozmiaru blokował powiększanie).

## 1.3.0 — 2026-11-29

- **Widget – ustawienia:** przytrzymaj widget → ołówek/„Ustawienia”: tło włącz/wyłącz, przezroczystość (4 stopnie, ostatni = pełne tło), kolory (jak w aplikacji / jak w telefonie / jasny / ciemny), plan (aktywny albo konkretny), nagłówek włącz/wyłącz. Podgląd na żywo z rozmytą tapetą, w prawdziwym rozmiarze widgetu.
- **Widget – każdy rozmiar ma własny układ:** 2×1 mini karta (dzień, godziny, przedmiot), 2×2 duża karta „następne zajęcia”, 2×3 i wyżej karta plus kolejne zajęcia, 4×1 jeden wiersz, 4×2 i większe lista (do 7 wierszy, bez nagłówka do 8). Widget można zmniejszyć do 2×1.
- **Licencja:** PolyForm Noncommercial 1.0.0 — kod można używać i zmieniać, ale nie komercyjnie.
- Porządki w kodzie: nowe nazwy klas motywu (`ThemePreset`, `PolslTheme.kt`).

## 1.2.0 — 2026-11-29

- **Komunikaty w aplikacji:** baner u góry (i baner aktualizacji) można odrzucić gestem w górę — palcem albo przeciągnięciem myszą.
- **Plan (desktop):** ikonka notatki w kafelku zajęć stoi przy plakietce typu („Lab”), a nie pośrodku wiersza.
- **Kursy:** lista wyboru kursu wygląda jak wybór planu (zaokrąglony arkusz, nagłówek „KURSY”, podświetlony wybrany kurs) na telefonie i desktopie.
- **Ustawienia (telefon):** „Wróć” przeniesione do wiersza tytułu, po prawej.
- **Desktop:** odświeżanie na Powiadomieniach to ta sama okrągła ikona co na pozostałych kartach; „Nowa notatka” to pływający przycisk w prawym dolnym rogu, jak na telefonie.

- **Widget „Najbliższe zajęcia” od nowa:** prawdziwe matowe szkło (launcher Samsunga rozmywa tapetę pod widgetem), kolory i akcent z wybranego motywu aplikacji (odświeża się od razu po zmianie motywu), pasek w kolorze typu zajęć, plakietka „Teraz” dla trwających zajęć, liczba zajęć dopasowana do rozmiaru widgetu, samoczynne odświeżenie na początku/końcu zajęć i o północy.

## 1.1.2 — 2026-11-29

- **Auto-updater — widoczny postęp pobierania:** po kliknięciu „Aktualizuj” w oknie szczegółów (nawet po wcześniejszym zamknięciu banera) pasek postępu i status instalacji są teraz widoczne od razu w oknie szczegółów, w wierszu Ustawień oraz w górnym banerze (z opcją „Pobieraj w tle”).
- **Desktop — kompaktowy panel szczegółów zajęć:** sekcja „Sprawdź plan” używa zwartych chipów w rzędzie (jak na telefonie), a przycisk „Otwórz kursy Moodle” jest przypięty na dole panelu — całość mieści się bez zbędnego przewijania.

## 1.1.1 — 2026-11-29

- Paczki wydaniowe z GitHub Actions (Windows MSI, Linux DEB/tar.gz, Android APK) mają teraz wbudowane klucze aplikacji USOS API z sekretów CI — logowanie USOS działa od razu po instalacji bez ręcznego wpisywania kluczy.
- Instalator Windows MSI dodaje teraz skrót na Pulpicie, wpis w Menu Start („PolslHub”) oraz wybór katalogu instalacji (a pakiet Linux `.deb` dodaje wpis w menu aplikacji).
- Poprawka rozpoznawania ścieżek Windows w `DesktopAutostart` na CI Linuksa.

## 1.1.0 — 2026-11-29

- **Wydania i auto-updater:** automatyczne paczki w GitHub Actions (Windows MSI, Linux `.deb` i `tar.gz`, podpisany Android APK + `SHA256SUMS.txt`) oraz wbudowany updater w aplikacji (baner „Dostępna wersja”, szczegóły wydania, weryfikacja SHA-256, sprawdzanie raz na dobę i ręcznie w Ustawieniach).
- **Wsparcie Linuksa (Omarchy / Hyprland):** natywne powiadomienia systemowe `notify-send`/D-Bus zamiast kafelkowanych okienek toastów, ukrywanie zasobnika na Waylandzie, autostart `~/.config/autostart/polslhub.desktop`, `xdg-open` dla linków i plików oraz szyfrowany fallback AES-256-GCM (`0600`) w `DesktopSecretStore`, gdy brak Secret Service.
- **Desktop — wydajność i nawigacja:** cache'owanie tła i optymalizacje GC, opcjonalna diagnostyka FPS (`POLSLHUB_FPS=1`), nawigacja Wstecz (boczny przycisk myszy oraz `Alt+←`), gesty poziome na touchpadzie i skróty klawiaturowe planu (`←`/`→`/`T`/`D`/`W`).
- **Android — płynność i UI:** płynny pager na planie z podświetleniem dnia jadącym za palcem, wysuwany arkusz szczegółów zajęć, stały pasek nawigacji, poprawki widoku Kursy/Terminy/Oceny, Ustawień (Poczta Outlook, „O aplikacji”) i kroku Powiadomienia we wprowadzeniu.

## 1.0.0 — 2026-11-29

Pierwsze wydanie z historią w repozytorium.

- Plan zajęć USOS offline (dzień / tydzień), dodatkowe plany prowadzących, sal i grup, eksport `.ics`.
- Historia powiadomień: zmiany w planie, oceny, terminy, poczta.
- Moodle: kursy, materiały, przeglądarka PDF, terminy.
- Oceny USOS + Moodle, notatki, poczta (Outlook Web).
- Desktop: tray, własne powiadomienia, autostart. Android: widget, synchronizacja w tle.
- Wprowadzenie przy pierwszym uruchomieniu, 10 motywów z matowym szkłem.

### Znane problemy

- **Historia gita przed 1.0 zaginęła w akcji.** Wszystkie wcześniejsze commity istniały wyłącznie w wyobraźni autora.
  Status: `wontfix` · Przyczyna: user issue (PEBKAC) · Obejście: udawać, że projekt powstał od razu w wersji 1.0.
