<h1 align="center">PolslHub</h1>

<p align="center">
  <b>USOS + Moodle + poczta Politechniki Śląskiej w jednej aplikacji</b><br>
  Android · Windows · Linux. Działa offline i bez własnego serwera, w jasnym i ciemnym motywie
</p>

<p align="center">
  <a href="https://github.com/al3ksh/PolslHub/releases/latest"><img alt="Najnowsze wydanie" src="https://img.shields.io/github/v/release/al3ksh/PolslHub?label=wydanie"></a>
  <img alt="Kotlin Multiplatform" src="https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Compose Multiplatform" src="https://img.shields.io/badge/Compose-Multiplatform-4285F4?logo=jetpackcompose&logoColor=white">
  <a href="LICENSE.md"><img alt="Licencja: PolyForm Noncommercial 1.0.0" src="https://img.shields.io/badge/licencja-PolyForm%20Noncommercial-555"></a>
</p>

<p align="center">
  <img src="docs/screenshots/hero.png" width="100%" alt="PolslHub na komputerze i telefonie: plan tygodnia i plan dnia">
</p>
<p align="center">
  <img src="docs/screenshots/look.png" width="100%" alt="PolslHub na telefonie: Ustawienia, Oceny, wolny dzień z rysunkiem i wybór wyglądu">
</p>
<p align="center">
  <img src="docs/screenshots/widget.png" width="80%" alt="Widget Najbliższe zajęcia na ekranie telefonu, w motywie ciemnym i jasnym">
</p>
<p align="center"><sub>Zrzuty z przykładowymi danymi.</sub></p>

> **Nieoficjalna aplikacja.** Prywatny projekt studencki, niepowiązany z Politechniką Śląską.

---

## Pobierz

Wszystkie paczki są w **[Releases → najnowsza wersja](https://github.com/al3ksh/PolslHub/releases/latest)**:

| System | Plik | Uwagi |
|---|---|---|
| Windows | `PolslHub-x.y.z.msi` | skrót na Pulpicie i w Menu Start, wybór folderu instalacji |
| Android | `PolslHub-x.y.z.apk` | zezwól na instalację z tego źródła |
| Linux | `.deb` / `.tar.gz` | wpis w menu aplikacji |

Sumy kontrolne są w `SHA256SUMS.txt`. Aplikacja sama sprawdza nowe wersje i aktualizuje się z poziomu Ustawień, a pobrany instalator porównuje z sumą kontrolną wydania.
Przy pierwszym uruchomieniu logujesz się do USOS-a przez stronę uczelni (OAuth): **aplikacja nigdy nie poznaje Twojego hasła USOS**.

---

## Co potrafi

**Plan zajęć (USOS)**
- cały semestr pobrany i dostępny offline, widok dnia i tygodnia; cały tydzień mieści się na ekranie bez przewijania
- zakładka **Zmiany**: nowe, odwołane i przeniesione zajęcia, zmiana sali, z powiadomieniami
- dodatkowe plany: prowadzący, sale, grupy zajęciowe
- notatki przypięte do zajęć, eksport do kalendarza (`.ics`)
- rysunki na wolny dzień, także świąteczne (Juwenalia, Halloween, Boże Narodzenie, Nowy Rok, Wielkanoc)

**Moodle (Platforma Zdalnej Edukacji)**
- 26 instancji wydziałowych PŚ
- kursy, sekcje, materiały, wbudowana przeglądarka PDF
- **Terminy** zadań, nakładane także na plan

**Oceny i poczta**
- oceny z USOS i Moodle z oznaczaniem nowych, punkty ze sprawdzianów, średnia ważona i symulator średniej
- poczta uczelniana (Outlook) z licznikiem nieprzeczytanych; na Windowsie wbudowana w aplikację (Edge WebView2, logujesz się na stronie Microsoftu), a gdy WebView2 jest niedostępny, otwiera się w osobnym oknie

**Wygląd**
- motyw jak w systemie, jasny albo ciemny
- sześć akcentów: Mono, Niebieski, Zielony, Fioletowy, Pomarańczowy i Bursztynowy
- cztery ikony aplikacji: Klasyczna, Czarna, Biała i Ciemna

**Na co dzień**
- Android: widget „Najbliższe zajęcia” (kolory z motywu aplikacji), synchronizacja w tle, przypomnienia przed zajęciami
- Desktop: paleta poleceń, skróty klawiaturowe (`←` `→` `T` `D` `W`, `Alt+←`), przewijanie tygodni gestem na touchpadzie (jedna strona na gest)
- Windows: menu zasobnika (najbliższe zajęcia, także te dopiero po weekendzie, odśwież teraz, przywróć pozycję okna, uruchamianie z systemem, zakończ); opcja **„Uruchamiaj z systemem”** startuje aplikację schowaną w zasobniku, więc powiadomienia działają w tle
- Powiadomienia na komputerze: natywne powiadomienia Windows lub w aplikacji; ustawienie **„Styl powiadomień”** (Automatycznie / Systemowe / W aplikacji)
- Synchronizacja: lekkie sprawdzanie w tle co godzinę (6:00–24:00, nocą bez zapytań; po ograniczeniu przez USOS co 6 godzin przez dobę), a **status synchronizacji** w Ustawieniach pokazuje ostatnie i następne sprawdzenie oraz ostatnią pełną synchronizację semestru
- notatki z opcjonalną synchronizacją (REST lub WebDAV)

## Prywatność

- Brak własnego backendu i telemetrii. Aplikacja łączy się tylko z serwerami uczelni (`usosapi.polsl.pl`, `platforma.polsl.pl`), Microsoftu (poczta) i GitHuba (sprawdzanie aktualizacji).
- Tokeny są szyfrowane: **Android Keystore** na telefonie, **Windows Credential Manager** / Secret Service na komputerze.
- Hasło do Moodle służy tylko do pobrania tokenu i nie jest zapisywane.

---

## Dla deweloperów

Stack: **Kotlin Multiplatform**, **Compose Multiplatform**, Ktor, SQLDelight, kotlinx.serialization, WorkManager.

1. Zarejestruj własny klucz na [`usosapi.polsl.pl/developers`](https://usosapi.polsl.pl/developers/) (dostaniesz `Consumer Key` i `Consumer Secret`).
2. Skopiuj [`local.properties.example`](local.properties.example) do `local.properties` i uzupełnij:

   ```properties
   sdk.dir=C:\\Users\\<ty>\\AppData\\Local\\Android\\Sdk
   USOS_CONSUMER_KEY=...
   USOS_CONSUMER_SECRET=...
   ```

   `local.properties` jest w `.gitignore`. Klucze można też wpisać w aplikacji (Ustawienia).
3. Gradle potrzebuje **JDK 21** (np. JBR z Android Studio):

   ```powershell
   $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
   ```

| Zadanie | Komenda |
|---|---|
| Uruchom desktop | `.\gradlew.bat :composeApp:run` |
| Paczka Windows (folder z `PolslHub.exe`) | `.\gradlew.bat :composeApp:createDistributable` |
| Android debug APK | `.\gradlew.bat :composeApp:assembleDebug` |
| Testy | `.\gradlew.bat :shared-db:desktopTest :composeApp:desktopTest :composeApp:testDebugUnitTest` |

JBR z Android Studio nie ma `jpackage`. Do paczek wskaż pełne JDK:
`-Ppolslhub.jpackage.javaHome="C:\Program Files\Java\jdk-25"`.

Wydania: [`docs/RELEASING.md`](docs/RELEASING.md) · historia zmian: [`CHANGELOG.md`](CHANGELOG.md).
Repozytorium zaczyna się od wersji 1.0 — wcześniejsza historia gita zaginęła w akcji (*user issue*, zamknięte jako `wontfix`).

## Licencja

[PolyForm Noncommercial 1.0.0](LICENSE.md). Możesz korzystać, forkować i zmieniać kod do celów niekomercyjnych (nauka, użytek własny, uczelnia, projekty hobbystyczne). Użycie komercyjne jest zabronione: płatne wersje, reklamy, sprzedaż, wrzucanie przerobionej aplikacji do sklepów dla zarobku. Kopie i pochodne muszą zawierać treść licencji i linię `Required Notice`.
