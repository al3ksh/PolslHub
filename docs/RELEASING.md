# Wydawanie nowej wersji PolslHub

Wydania buduje GitHub Actions (`.github/workflows/release.yml`) po wypchnięciu tagu `v*`.
Aplikacja sprawdza `releases/latest` w repozytorium `al3ksh/PolslHub` i proponuje aktualizację.

## 1. Jednorazowa konfiguracja podpisu Androida

Wygeneruj keystore (pole `-validity 36500` to ok. 100 lat):

```powershell
keytool -genkeypair -v -keystore polslhub-release.jks -alias polslhub -keyalg RSA -keysize 4096 -validity 36500
```

Zakoduj go do Base64 (PowerShell) i skopiuj wynik do schowka:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("polslhub-release.jks"))
```

W repozytorium GitHub: **Settings -> Secrets and variables -> Actions -> New repository secret**. Dodaj dokładnie:

| Sekret | Wartość |
| --- | --- |
| `POLSLHUB_KEYSTORE_BASE64` | wynik komendy Base64 powyżej |
| `POLSLHUB_KEYSTORE_PASSWORD` | hasło keystore |
| `POLSLHUB_KEY_ALIAS` | `polslhub` (alias z komendy keytool) |
| `POLSLHUB_KEY_PASSWORD` | hasło klucza (to samo co keystore, jeśli nie podano innego) |
| `USOS_CONSUMER_KEY` | klucz aplikacji OAuth 1.0a z `usosapi.polsl.pl/developers/` (wbudowywany w paczki wydaniowe) |
| `USOS_CONSUMER_SECRET` | sekret aplikacji OAuth 1.0a z `usosapi.polsl.pl/developers/` |

> **UWAGA: zrób kopię zapasową `polslhub-release.jks` i haseł (np. w menedżerze haseł) i NIGDY nie commituj pliku.**
> Android przyjmie aktualizację tylko wtedy, gdy jest podpisana tym samym kluczem. Utrata keystore oznacza, że
> użytkownicy będą musieli odinstalować aplikację (tracąc dane lokalne) i zainstalować ją od nowa.
> `.gitignore` ignoruje `*.jks` i `*.keystore`.

Lokalny build podpisany kluczem wydania: ustaw zmienne środowiskowe `POLSLHUB_KEYSTORE_PATH`,
`POLSLHUB_KEYSTORE_PASSWORD`, `POLSLHUB_KEY_ALIAS`, `POLSLHUB_KEY_PASSWORD` i uruchom
`./gradlew :composeApp:assembleRelease`. Do szybkich testów lokalnych można użyć podpisu debug:
`-Ppolslhub.debugSignRelease=true`.

## 2. Wydanie wersji

1. Zaktualizuj `CHANGELOG.md`: dodaj sekcję `## 1.1.0 — RRRR-MM-DD` (nagłówek musi zaczynać się od `## <wersja>`).
   Jej treść trafi do opisu wydania i do okna "Szczegóły" w aplikacji.
2. Zacommituj zmiany na `main`.
3. Utwórz i wypchnij tag (wersja w tagu = wersja aplikacji, bez `v` w Gradle):

   ```bash
   git tag v1.1.0 && git push origin v1.1.0
   ```

4. Poczekaj na workflow **Release**. Wersja jest brana z tagu (`-Ppolslhub.version=1.1.0`), więc nie trzeba jej
   zmieniać w plikach. `versionCode` Androida to `major*10000 + minor*100 + patch`.

Wydanie zawiera pliki:

- `PolslHub-<wersja>.msi` (Windows, `upgradeUuid` jest stały, więc MSI aktualizuje poprzednią instalację),
- `PolslHub-<wersja>.deb` oraz `PolslHub-<wersja>-linux-x64.tar.gz` (Linux),
- `PolslHub-<wersja>.apk` (Android, podpisany),
- `SHA256SUMS.txt` (aplikacja weryfikuje nim pobrany plik przed instalacją).

Tag z myślnikiem (np. `v1.2.0-rc.1`) tworzy pre-release, którego aplikacja nie proponuje użytkownikom.

## 3. Jak działa aktualizacja w aplikacji

- Sprawdzanie przy starcie najwyżej raz na dobę (można wyłączyć w Ustawieniach -> Zaawansowane i informacje) oraz
  ręcznie przyciskiem "Sprawdź aktualizacje". "Pomiń tę wersję" ukrywa baner dla danej wersji.
- Windows: pobranie `.msi`, weryfikacja SHA-256, `msiexec /i ... /passive`, zamknięcie aplikacji.
- Android: pobranie `.apk`, instalacja przez PackageInstaller. Przy pierwszej aktualizacji system poprosi o zgodę
  "Instaluj nieznane aplikacje" dla PolslHub.
- Linux: przycisk otwiera stronę wydania (instalacja ręczna `.deb` lub rozpakowanie `tar.gz`).

## 4. Co przetestować po wydaniu

1. Zainstaluj poprzednią wersję, uruchom ją i sprawdź, czy pojawia się baner "Dostępna wersja ...".
2. Windows: "Aktualizuj" pobiera, uruchamia instalator i zamyka aplikację; po instalacji sprawdź wersję w Ustawieniach.
3. Android: "Aktualizuj" -> zgoda na nieznane źródła (jeśli potrzebna) -> ekran instalacji systemu.
4. Sprawdź, że po aktualizacji ręczne "Sprawdź aktualizacje" zwraca "Masz najnowszą wersję".
