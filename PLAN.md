# PolslHub: USOS + Moodle Politechniki Śląskiej w jednej aplikacji

Prywatna aplikacja (Android + Windows), która łączy:
- **USOS** (oficjalne USOS API `usosapi.polsl.pl`): przede wszystkim **cały plan zajęć**, pobierany raz na jakiś czas i trzymany offline, do tego oceny.
- **Moodle** (Platforma Zdalnej Edukacji, platforma.polsl.pl/<wydział>/): kursy, zadania z terminami, oceny i pliki.

Wszystko działa **lokalnie na urządzeniu**, bez własnego serwera. Do USOS-a logujesz się na stronie USOS-a (OAuth), więc aplikacja w ogóle nie zna hasła USOS.

---

## 0. Ustalone fakty (sprawdzone 2026-11-28)

| Co | Stan |
|---|---|
| **USOS API** | **jest: `https://usosapi.polsl.pl/`** (USOS API 7.3.1). Tak działa apka „UOSOŚ plan” (ekran zgody na udostępnienie danych) |
| Klucz aplikacji | samodzielna rejestracja: `https://usosapi.polsl.pl/developers/` (nazwa aplikacji + e-mail daje Consumer Key i Secret) |
| Logowanie | OAuth 1.0a; użytkownik loguje się przez CAS PŚ (`usoscas.polsl.pl`) w przeglądarce i akceptuje zgodę |
| Scope'y potrzebne | `studies` (plan, przedmioty), `grades` (oceny), `offline_access` (token bez wygasania) |
| Metody planu | `services/tt/user` (max 7 dni na zapytanie), `tt/staff`, `tt/room`, `tt/classgroup`, `tt/student`, `tt/upcoming_ical` |
| Moodle mobile API | włączone na instancjach wydziałowych (`rm`, `rau`, `rmt`, `rt`, `rch`, `sjo` …): `enablemobilewebservice: 1`, `typeoflogin: 1` (login i hasło w aplikacji) |
| Moodle: strona główna | `platforma.polsl.pl/` to tylko portal (loguje się tam admin); kursy są na `/<wydział>/` |

Dokumentacja USOS API jest na żywo: `https://usosapi.polsl.pl/developers/api/`, a w formie JSON:
`https://usosapi.polsl.pl/services/apiref/method?name=services/tt/user` (argumenty, zwracane pola, scope'y).

---

## 1. Stack

Android i desktop to oba JVM, więc da się współdzielić prawie wszystko.

- **Kotlin Multiplatform + Compose Multiplatform**: targety `androidTarget()` i `jvm("desktop")`
- **Ktor Client** (silnik OkHttp)
- **OAuth 1.0a**: podpis HMAC-SHA1. Napisz sam (ok. 60 linijek) albo użyj `com.github.scribejava:scribejava-core` (JVM, działa i na Androidzie, i na desktopie)
- **kotlinx.serialization** do JSON-a (USOS API i Moodle)
- **SQLDelight** jako lokalna baza (plan, zmiany, oceny, zadania, kursy)
- **kotlinx-datetime** (strefa `Europe/Warsaw`)
- **Sekrety** (tokeny):
  - Android: Android Keystore (klucz AES) + DataStore z zaszyfrowanym blobem
  - Windows: Windows Credential Manager (np. `com.github.javakeyring:java-keyring`)
- **Tło**:
  - Android: WorkManager (okresowa synchronizacja)
  - Desktop: sync przy starcie + timer, gdy aplikacja jest otwarta
- **Widget Android**: Jetpack Glance, „Najbliższe zajęcia”

## 2. Struktura projektu

```
PolslHub/
  composeApp/
    src/commonMain/      UI (Compose), ViewModel-e, modele domenowe, klienci USOS API / Moodle
    src/androidMain/     Keystore, OAuth callback (Custom Tabs + intent-filter), WorkManager, Glance, powiadomienia
    src/desktopMain/     Credential Manager, OAuth PIN (oob), timer, tray (opcjonalnie)
  shared-db/             SQLDelight (.sq)
  fixtures/              zapisane odpowiedzi API (JSON) do testów (w .gitignore!)
  local.properties       USOS_CONSUMER_KEY / USOS_CONSUMER_SECRET (w .gitignore!)
```

## 3. Moduł USOS (najważniejszy: plan zajęć)

Baza: `https://usosapi.polsl.pl/`

### 3.1 Klucz aplikacji (raz, ręcznie)
- Wejdź na `https://usosapi.polsl.pl/developers/` i podaj nazwę (np. „PolslHub (prywatna)”) oraz swój e-mail. Dostajesz **Consumer Key + Consumer Secret**.
- Trzymaj je w `local.properties` i wstrzykuj do builda (BuildConfig). **Nigdy nie commituj sekretu.** Jeśli wycieknie, unieważnisz go formularzem „Revoke” na tej samej stronie.

### 3.2 Logowanie OAuth 1.0a (bez hasła w aplikacji)
1. `services/oauth/request_token` z `oauth_callback` i `scopes=studies|grades|offline_access` zwraca request token + secret.
2. Otwórz w przeglądarce `https://usosapi.polsl.pl/services/oauth/authorize?oauth_token=...`. Użytkownik loguje się przez CAS PŚ i widzi ekran zgody USOS-a.
   - **Android:** callback `polslhub://oauth`, otwierany przez Custom Tabs; intent-filter odbiera `oauth_verifier`.
   - **Desktop:** `oauth_callback=oob`. USOS pokazuje PIN (verifier), użytkownik wkleja go w aplikacji. Druga opcja: lokalny serwer `http://127.0.0.1:<port>/cb`.
3. `services/oauth/access_token` z `oauth_verifier` daje access token + secret. Dzięki `offline_access` token **nie wygasa**.
4. Token zapisz w bezpiecznym magazynie. „Wyloguj” = usuń token (zgodę można też cofnąć w USOSweb).

Bierz tylko te trzy scope'y, żadnych innych.

### 3.3 Plan zajęć: cały semestr naraz
- `services/tt/user?start=YYYY-MM-DD&days=7&fields=start_time|end_time|name|course_id|course_name|classtype_name|group_number|building_name|room_number|lecturer_ids|type`
  zwraca **maks. 7 dni** na zapytanie (sprawdź dokładne nazwy pól w apiref).
- **Pełne pobranie** = pętla tydzień po tygodniu od początku do końca semestru. Granice weź z `services/terms/terms` / `services/terms/term` albo po prostu od dziś do +20 tygodni. To ok. 20 zapytań, **sekwencyjnie**.
- Prowadzący: zbierz `lecturer_ids` i rozwiąż je jednym `services/users/users?user_ids=a|b|c&fields=id|first_name|last_name|titles`.
- Kiedy: przy pierwszym logowaniu, **co 7 dni** (WorkManager, wymaga sieci) i przyciskiem „Odśwież”.

Model w bazie:
```
plan(id PK, name, kind /* me | group | lecturer | room */, source /* id prowadzącego/sali/grupy */)
lesson(id TEXT PK /* hash: plan+course_id+type+start */, plan_id, course_name, class_type, group_no,
       start INTEGER, end INTEGER, room, building, lecturers, fetched_at)
change(id, plan_id, kind /* added|removed|moved|room */, before_json, after_json, detected_at, seen)
```
- **Diff** ze starą wersją: nowe, odwołane, zmiana sali lub godziny. Zapis do `change` i powiadomienie „Zmiana w planie: …”.
- Offline na ostatniej wersji. Opcjonalny eksport do `.ics` do kalendarza telefonu.
- Błędy: 5xx/timeout dają 2 ponowienia (po 2 s i 5 s), potem komunikat, a **stara wersja planu zostaje**. `401` / „invalid token” oznacza ponowną autoryzację.

**Gotowe, gdy:** po autoryzacji cały semestr planu jest w bazie, aplikacja działa w trybie samolotowym, a test jednostkowy na zapisanym JSON-ie z `tt/user` (fixture) pokazuje poprawny diff.

### 3.4 Plany innych (prowadzący, sale, grupy)
- `services/tt/staff` (prowadzący), `services/tt/room` (sala), `services/tt/classgroup` (grupa zajęciowa). Argumenty sprawdź w apiref.
- Wyszukiwanie: `services/users/search2` / `search_current_teachers` (osoby), `services/geo/rooms` (sale).
- Kilka planów naraz z przełączaniem.
- Zapas bez API: publiczny katalog USOSweb (wzór parsera: [Loop-hash/plan-app](https://github.com/Loop-hash/plan-app), MIT, `www/usos.js`).

### 3.5 Oceny
- `services/grades/latest?days=30` daje nowe oceny (do powiadomień), a `services/grades/terms2?term_ids=...` wszystkie oceny z semestru.
- Odświeżanie raz dziennie; nowa ocena daje powiadomienie.

## 4. Moduł Moodle (po USOS; stabilny i oficjalny)

1. Użytkownik wybiera instancję/instancje wydziału (rau, rm, rmt, rt, rch, sjo, bps…; zapisz jako base URL).
2. Token:
   `POST {base}/login/token.php` z `username`, `password`, `service=moodle_mobile_app` daje `{"token": "..."}`
   Zapisz **tylko token** (bez hasła).
3. Wywołania: `POST {base}/webservice/rest/server.php` z `wstoken`, `wsfunction`, `moodlewsrestformat=json`:
   - `core_webservice_get_site_info`: userid, nazwa
   - `core_enrol_get_users_courses` (userid): kursy
   - `core_calendar_get_action_events_by_timesort` (timesortfrom=teraz): **terminy zadań**
   - `mod_assign_get_assignments`: szczegóły zadań
   - `gradereport_user_get_grade_items` (courseid, userid): oceny
   - `core_course_get_contents` (courseid): sekcje i pliki (pobieranie plików: `fileurl` + `?token=`)
4. Błędy: `{"exception": ..., "errorcode": "invalidtoken"}` oznacza ekran ponownego logowania.

**Gotowe, gdy:** po zalogowaniu widać kursy i nadchodzące terminy, w bazie, offline.

## 5. UI (Compose, wspólne)
- **Dziś / Tydzień**: plan z USOS z nałożonymi terminami z Moodle (inny kolor), dotknięcie pokazuje szczegóły (sala, prowadzący)
- **Zmiany**: co się zmieniło w planie po ostatnim odświeżeniu
- **Terminy**: nadchodzące zadania z Moodle
- **Oceny**: zakładki USOS / Moodle
- **Kursy**: Moodle, sekcje i pliki
- **Ustawienia**: konto USOS (zaloguj/wyloguj), dodatkowe plany (grupa/prowadzący/sala), instancje Moodle, częstotliwość synchronizacji

## 6. Android
- widget Glance „Najbliższe zajęcia” (następne 2–3 zajęcia z salą, odświeżany po syncu i co godzinę)
- powiadomienia: zmiana w planie, nowa ocena, termin zadania za 24 h

## 7. Kolejność pracy (kamienie milowe)
1. Szkielet KMP (Android + Desktop) z pustymi ekranami i SQLDelight
2. **USOS OAuth** (najpierw desktop z PIN-em `oob`, potem Android z callbackiem)
3. **Plan z `tt/user`**: pełne pobranie semestru, baza, widok Dziś/Tydzień, offline
4. Sync co 7 dni + „Odśwież”, diff, zakładka Zmiany, powiadomienia
5. Widget Android „Najbliższe zajęcia”
6. Oceny USOS
7. Moodle: logowanie tokenem, kursy, terminy (nakładane na plan)
8. Plany prowadzących, sal i grup

## 8. Zasady (wklej agentowi)
- Żadnego backendu ani telemetrii. Ruch idzie tylko do `usosapi.polsl.pl` (i `usoscas.polsl.pl` w przeglądarce przy logowaniu) oraz `platforma.polsl.pl`.
- Consumer Secret, tokeny i hasło do Moodle nigdy nie trafiają do repo ani do logów.
- `fixtures/` (zapisane odpowiedzi z Twoimi danymi), `*.db`, `local.properties` trzymaj w `.gitignore`.
- Parsowanie odporne: brak pola daje czytelny błąd, a nie crash.
- Do serwera zapytania sekwencyjnie, bez częstego odpytywania.
- Projekt do własnego użytku: nie publikuj go jako „oficjalnej aplikacji PŚ”, nie używaj logo uczelni.

---

## Prompt startowy do Antigravity
> Przeczytaj PLAN.md. Zacznij od kamieni milowych 1–3: utwórz projekt Kotlin Multiplatform z Compose Multiplatform (Android + Desktop JVM), SQLDelight i Ktorem, zaimplementuj logowanie OAuth 1.0a do `https://usosapi.polsl.pl/` (sekcja 3.2; klucze czytaj z `local.properties`) i pełne pobranie planu z `services/tt/user` (sekcja 3.3). Zanim napiszesz klienta, pobierz opis metod z `services/apiref/method?name=...`. Trzymaj się zasad z sekcji 8. Po każdym kamieniu milowym zatrzymaj się, uruchom build i testy i pokaż mi wynik.
