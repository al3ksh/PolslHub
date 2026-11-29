# PolslHub

Prywatna, działająca offline aplikacja **USOS + Moodle** dla studentów Politechniki Śląskiej na **Androida** oraz **Windows (Desktop)**, zbudowana w **Kotlin Multiplatform + Compose Multiplatform** ze stylistyką **One UI 9.5 Frosted Glass**.

> **Uwaga:** Jest to prywatny projekt typu open/personal-use — **nie jest to oficjalna aplikacja Politechniki Śląskiej** i nie jest w żaden sposób powiązana z uczelnią.

> **Historia zmian:** zobacz [`CHANGELOG.md`](CHANGELOG.md). Tak, repozytorium zaczyna się od wersji 1.0 — wcześniejsza historia gita zaginęła w akcji (*user issue*, zgłoszenie zamknięte jako `wontfix`).

---

## Możliwości

- **Plan zajęć USOS offline (`usosapi.polsl.pl`)**:
  - Bezpieczne logowanie **OAuth 1.0a** przez przeglądarkę i CAS PŚ (`usoscas.polsl.pl`) — aplikacja nigdy nie poznaje Twojego hasła USOS.
  - Pobieranie całego semestru z `services/tt/user` (tydzień po tygodniu, sekwencyjnie) i zapis lokalny w bazie **SQLite (SQLDelight)**.
  - Wykrywanie zmian w planie (nowe, odwołane, przeniesione zajęcia, zmiana sali) w zakładce **Zmiany** oraz powiadomienia.
  - Dodatkowe plany (prowadzący, sale, grupy zajęciowe) i eksport do pliku kalendarza **`.ics`**.
- **Moodle (`platforma.polsl.pl/<wydział>/`)**:
  - Obsługa 26 aktywnych instancji wydziałowych PŚ.
  - Kursy, sekcje, materiały i pobieranie plików, oceny oraz **terminy zadań** nakładane bezpośrednio na plan zajęć i zbierane w zakładce **Terminy**.
- **Oceny**: zakładki **USOS** i **Moodle** z oznaczaniem nowych ocen.
- **Android**: widget **Jetpack Glance** („Najbliższe zajęcia”), cykliczna synchronizacja w tle (**WorkManager**) oraz powiadomienia (zmiany w planie, nowe oceny, terminy za 24 h).
- **Prywatność i bezpieczeństwo**: brak własnego backendu i telemetrii. Tokeny OAuth/Moodle i klucze zapisywane są w **Android Keystore + DataStore** (Android) lub **Windows Credential Manager** (Windows). Hasło Moodle nie jest nigdy zapisywane na dysku.

---

## Szybka konfiguracja

1. Zarejestruj prywatną aplikację OAuth 1.0a na stronie [`https://usosapi.polsl.pl/developers/`](https://usosapi.polsl.pl/developers/) (otrzymasz `Consumer Key` i `Consumer Secret`).
2. Skopiuj plik [`local.properties.example`](local.properties.example) do `local.properties` w katalogu głównym projektu i uzupełnij dane:

```properties
sdk.dir=C:\\Users\\DELL\\AppData\\Local\\Android\\Sdk
USOS_CONSUMER_KEY=twoj_consumer_key
USOS_CONSUMER_SECRET=twoj_consumer_secret
```

> Plik `local.properties` znajduje się w `.gitignore` — nigdy nie dodawaj kluczy ani tokenów do repozytorium. Klucze API można też wprowadzić lub nadpisać bezpośrednio w ekranie **Ustawienia** w aplikacji.

3. Upewnij się, że Gradle korzysta z **JDK 21** (np. JBR z Android Studio):

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
```

---

## Komendy Gradle

### Uruchomienie aplikacji Desktop (Windows)

```powershell
.\gradlew.bat :composeApp:run
```

### Paczka instalacyjna / wykonywalna Windows (`.exe`)

```powershell
.\gradlew.bat :composeApp:createDistributable
```

Jeśli `JAVA_HOME` wskazuje na Android Studio JBR (który nie zawiera `jpackage.exe`), wskaż JDK posiadające `jpackage`:

```powershell
.\gradlew.bat :composeApp:createDistributable "-Ppolslhub.jpackage.javaHome=C:\Program Files\Java\jdk-25"
```

Wynikowy katalog z plikiem `PolslHub.exe` znajduje się w:
`composeApp\build\compose\binaries\main\app\PolslHub\`

### Zbudowanie pakietu Android Debug APK

```powershell
.\gradlew.bat :composeApp:assembleDebug
```

Wynikowy plik APK znajduje się w:
`composeApp\build\outputs\apk\debug\composeApp-debug.apk`

### Uruchomienie wszystkich testów jednostkowych

```powershell
.\gradlew.bat :shared-db:desktopTest :composeApp:desktopTest :composeApp:testDebugUnitTest
```
