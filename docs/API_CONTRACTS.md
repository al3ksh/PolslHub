# PolslHub API Contracts (USOS API + Polsl Moodle)

> **Verified:** 2026-11-28 against live `https://usosapi.polsl.pl/` (USOS API `7.3.1.0-1`) and live `https://platforma.polsl.pl/` (Moodle `4.5.13` / `2024100713.01`).
> **Provenance note:** All USOS API method signatures, field selectors, error payloads, and Moodle instance discovery/public config/`login/token.php`/`webservice/rest/server.php` error envelopes below were observed directly from live unauthenticated endpoints. Authenticated Moodle REST payloads (`core_webservice_get_site_info`, etc.) follow standard Moodle 4.5 core external function schemas (no user credentials were used during probing).

---

## Key Surprises & Deltas vs `PLAN.md`

1. **Moodle faculty slugs differ from guesses in `PLAN.md`:**
   - Architecture is **`rar`** (not `arch`)
   - Mining, Safety Engineering & Industrial Automation is **`rg`** (not `rgi`)
   - Biomedical Engineering is **`rib`** (not `rbi`)
   - Organization & Management is **`roz`** (not `ro`)
   - Foreign Languages Center is **`sjo`** (no `cjo`)
   - `rr9` redirects to **`bkzp`** (mobile WS disabled), and **`ks`** / **`cos`** also have `enablemobilewebservice: 0`.
2. **Moodle returns HTTP `200` for API errors**, with two different JSON shapes:
   - `login/token.php` errors: `{"error": "...", "errorcode": "invalidlogin" | "missingparam" | "enablewsdescription", ...}`
   - `webservice/rest/server.php` errors: `{"exception": "core\\exception\\moodle_exception", "errorcode": "invalidtoken", "message": "..."}`
3. **USOS missing/invalid auth can return HTTP `400` as well as `401`:** Calling `services/tt/user` without an Access Token returns **HTTP 400** with `{"error": "method_forbidden", "reason": "user_missing", "message": "..."}` (while expired/revoked tokens or bad OAuth signatures return **HTTP 401**). Handle **both** `401` and `method_forbidden` (`user_missing` / `scope_missing`) as re-auth triggers.
4. **USOS `services/tt/user` `lecturer_ids` is `List<Int>`** (explicitly documented legacy quirk), whereas `services/users/users` takes pipe-separated IDs and returns JSON object keys as **strings**.
5. **USOS `services/users/search_current_teachers` is deprecated** (uses `name=` param). Prefer `services/users/search2` with `lang=pl&among=current_teachers&query=...`.
6. **USOS `services/geo/rooms` only looks up known `room_ids`** (no search query; `building_id`/`building_name` fields are deprecated in favor of `building[id|name]`). To discover/browse rooms by building, use `services/geo/building_index` + `services/geo/building2?building_id=...&fields=id|name|rooms[id|number|type|capacity]`.
7. **USOS `services/grades/terms2` restricts `fields` to primary `grade` fields only** (so `course_edition` cannot be requested there), and nests grades under `term_id -> course_id -> { course_grades: List<Map<sessionStr, Grade?>>, course_units_grades: Map<unitIdStr, List<Map<sessionStr, Grade?>>> }`. By contrast, `services/grades/latest` supports secondary fields like `course_edition[course_id|course_name|term_id]`.
8. **USOS `services/terms/terms_index` returns `order_key` as a JSON float** (e.g., `95.0` in live output) despite docs saying "long int" — deserialize `order_key` as `Double` (or ignore).

---

## Part 1: USOS API (`https://usosapi.polsl.pl/`)

Base URL: `https://usosapi.polsl.pl/` (UTF-8 everywhere; default `format=json`).

### 1.1 Common Data Types & Error Format

- **`LangDict`**: `{"pl": String, "en": String}` — values may be `""` (empty string) or a key may be omitted; parse defensively with `val pl: String = "", val en: String = ""` and helper `localized(preferPl: Boolean)`.
- **Date / Time strings** (always local time `Europe/Warsaw`, **no** timezone suffix):
  - `date`: `"yyyy-MM-dd"` (e.g., `"2026-10-01"`)
  - `time`: `"HH:mm:ss"`
  - `datetime`: `"yyyy-MM-dd HH:mm:ss"` (space separator, e.g., `"2026-10-01 08:15:00"`)
- **Identifiers**: Prefer `String` (`<= 32` Unicode chars, never contains `|`), except explicitly documented integer IDs (`lecturer_ids`, `related_user_ids`, `group_number`, `slot_number`, `exam_session_number`).
- **Field selectors**: Pipe-separated list `fields=a|b|c`; nested subfield selector `fields=a|sub[x|y]`. Note: some endpoints ignore subfield selectors or restrict nested selections to `primary` fields only.
- **Error Responses** (HTTP `4xx` — usually `400` or `401`, rarely `500`):
  ```json
  {
    "message": "Access to method denied. Access token is required.",
    "error": "method_forbidden",
    "reason": "user_missing"
  }
  ```
  Known `error` codes:
  - `method_forbidden` (+ `reason`: `consumer_missing`, `user_missing`, `secure_required`, `trusted_required`, `scope_missing` with `missing_scopes: List<String>`, `impersonate_required`)
  - `param_missing` / `param_invalid` (+ `param_name`)
  - `param_forbidden` (+ `param_name`, `reason`)
  - `field_not_found` / `field_invalid` / `field_forbidden` (+ `field_name`, `method_name`, optional `reason`)
  - `object_not_found` (+ optional `param_name`, `method_name`)
  - `object_invalid` / `object_forbidden`
  - Optional `user_messages`: `{ "generic_message"?: LangDict, "fields"?: Map<String, LangDict> }`
  - **HTTP `401 Unauthorized`**: Expired Access Token (~2h without `offline_access`), user logged out / revoked consent, or invalid Consumer Key / OAuth signature.

---

### 1.2 OAuth 1.0a Authentication

USOS API uses standard **OAuth 1.0a** with **`HMAC-SHA1`** (`oauth_signature_method=HMAC-SHA1`). Signing supports query/form parameters or `Authorization: OAuth ...` header. Note: Consumer key + secret are required; CAS login happens in the user's browser (`usoscas.polsl.pl`).

| Step | Endpoint | HTTP / SSL | Auth | Parameters | Response |
|---|---|---|---|---|---|
| 1. Request Token | `services/oauth/request_token` | `GET`/`POST`, **SSL required** | Consumer only (2-legged) | `oauth_callback` (**required**: `polslhub://oauth` on Android, `oob` or `http://127.0.0.1:<port>/cb` on Desktop), `scopes` (optional, default `""`; use **`studies\|grades\|offline_access`**) | `application/x-www-form-urlencoded`: `oauth_token=...&oauth_token_secret=...&oauth_callback_confirmed=true` (ignore extra params) |
| 2. User Authorize | `services/oauth/authorize` | Browser `GET` | None (CAS session) | `oauth_token` (**required**), `interactivity` (optional: `minimal` [default] or `confirm_user`) | HTTP 302 redirect to `oauth_callback?oauth_token=...&oauth_verifier=...` (or PIN page if `oob`) |
| 3. Access Token | `services/oauth/access_token` | `GET`/`POST`, **SSL required** | Consumer + Request Token (3-legged) | `oauth_verifier` (**required**) | `application/x-www-form-urlencoded`: `oauth_token=...&oauth_token_secret=...` (ignore extra params) |
| 4. Revoke Token | `services/oauth/revoke_token` | `GET`/`POST` | Consumer + Access Token | `deauthorize` (optional bool, default `false`) | `{"success": true}` |

Notes:
- Request Tokens expire quickly (~30 min).
- Access Tokens expire in ~2 hours or on logout **unless** `offline_access` scope was granted (long-lived until user revokes app in USOSweb).
- Granted Access Token inherits any scopes previously authorized by that user for the same Consumer Key.
- Available relevant scopes: `studies`, `grades`, `offline_access` (basic user `id`/`first_name`/`last_name` is included by default).

---

### 1.3 Timetable (`services/tt/*`)

All timetable methods share `start`, `days`, `fields`, `format`, `callback` and return `List<Activity>`.

**Hard limit:** **`days` max is `7`** (default `"7"`). Requesting `days > 7` returns HTTP 400 `param_invalid`.
**`start`:** `yyyy-MM-dd`, default `"today"`.
**Default `fields`:** `start_time|end_time|name`.

| Method | Auth (`consumer` / `token` / `scopes`) | Specific Required/Optional Params | Notes |
|---|---|---|---|
| `services/tt/user` | `required` / `required` / `["studies"]` | *(none)* | Combined `student` + `staff` activities for token user. |
| `services/tt/student` | `required` / `required` / `["studies"]` | *(none)* | Student activities only (excludes staff teaching). |
| `services/tt/staff` | `optional` / `optional` / `[]` | `user_id` (required if no Access Token) | Public timetable of a staff member. |
| `services/tt/room` | `required` / `ignored` / `[]` | `room_id` (**required**) | Public timetable of a room. May include `type="meeting"`. |
| `services/tt/classgroup` | `ignored` / `ignored` / `[]` | `unit_id` (**required**), `group_number` (**required**) | Public timetable of one class group. |
| `services/tt/upcoming_ical` | `optional` / `optional` / `[]` | `user_id` (**required**), `lang` (**required**: `pl`\|`en`), `key` (optional) | Returns HTTP 200 iCalendar (`text/calendar`) for near-future events. |

#### `Activity` JSON Shape

**Recommended `fields` selector for PolslHub:**
`start_time|end_time|name|type|url|course_id|course_name|classtype_name|group_number|building_id|building_name|room_id|room_number|lecturer_ids|unit_id|frequency`

Common fields (present on all types when requested):
- `type`: `String` — `"classgroup"`, `"classgroup2"`, `"meeting"`, `"exam"` (unknown future values possible; fall back to `name`)
- `start_time`: `String` (`"yyyy-MM-dd HH:mm:ss"`, local time)
- `end_time`: `String` (`"yyyy-MM-dd HH:mm:ss"`, local time)
- `name`: `LangDict`
- `url`: `String?` (`null` if none)

Extra fields by `type` (make ALL nullable with defaults in `@Serializable` DTOs; USOS API may omit fields inapplicable to a given `type` or return extra fields):
- **`classgroup` / `classgroup2`**:
  - `course_id`: `String?`
  - `course_name`: `LangDict?`
  - `classtype_name`: `LangDict?` (e.g., `{"pl": "Wykład", "en": "Lecture"}`)
  - `classtype_id`: `String?`
  - `lecturer_ids`: `List<Int>?` (**integers, not strings!**)
  - `group_number`: `Int?`
  - `classgroup_profile_url`: `String?`
  - `building_name`: `LangDict?` (**empty `{}`** if unknown!)
  - `building_id`: `String?` (`null` if unknown)
  - `room_number`: `String?` (**empty string `""`** if unknown!)
  - `room_id`: `String?` (`null` if unknown)
  - `unit_id`: `String?`
  - `cgwm_id`: `String?` (only on `classgroup`)
  - `frequency`: `String?` (only on `classgroup`, **absent on `classgroup2`**; values include `every_week`, `every_fortnight`, `every_fortnight_odd`, `every_fortnight_even`, `every_month`, `every_working_day`, `every_weekend`, `every_day`, `other`, `once`. Note: `other`/`once` may expand to all possible dates in term!)
  - `sm_id`: `String?` (only on `classgroup2`, confirmed single meeting)
- **`exam`**:
  - `course_id`, `course_name`, `group_number`, `slot_number: Int?`, `building_id`, `building_name`, `room_id`, `room_number` (no `classtype_name` or `lecturer_ids`)
- **`meeting`** (mostly on `tt/room`):
  - `related_user_ids: List<Int>?` (no `course_id` / `lecturer_ids`)

---

### 1.4 Academic Terms (`services/terms/*`)

All term methods have `consumer: ignored`, `token: ignored` (public, no auth needed), and **no `fields` parameter**.

| Method | Parameters | Return Shape |
|---|---|---|
| `services/terms/terms_index` | `term_type` (`year`\|`semester`\|`trimester`\|`""`), `active_only` (`"true"`\|`"false"`, default `"false"`) | `List<Term>` ordered by `order_key` ascending |
| `services/terms/term` | `term_id` (**required**, e.g. `"2026/2027-Z"`) | `Term` (HTTP 400 if not found) |
| `services/terms/terms` | `term_ids` (**required**, pipe-separated) | `Map<String, Term?>` (unknown ID -> `null`) |
| `services/terms/search` *(BETA)* | `query`, `min_finish_date` (`YYYY-MM-DD`), `max_start_date` (`YYYY-MM-DD`) | `List<Term>` |

`Term` object (verified live via `services/terms/terms_index?active_only=true`):
```json
{
  "id": "2026/2027-Z",
  "name": { "pl": "Semestr zimowy 2026/2027", "en": "Winter semester 2026/2027" },
  "start_date": "2026-10-01",
  "end_date": "2027-02-28",
  "finish_date": "2027-02-28",
  "order_key": 95.0,
  "is_active": true
}
```
- `end_date` = last day of classes; `finish_date` = last day of term (inclusive).
- `order_key` is a **JSON float** (`Double`) in live responses.
- Term IDs at Polsl follow `"YYYY/YYYY"` (year), `"YYYY/YYYY-Z"` (winter), `"YYYY/YYYY-L"` (summer).

---

### 1.5 Users & Teacher Search (`services/users/*`)

| Method | Auth (`consumer` / `token` / `scopes`) | Parameters | Return Shape |
|---|---|---|---|
| `services/users/user` | `required` / `optional` / `[]` | `user_id` (optional, default: token issuer), `fields` (default `id\|first_name\|last_name`) | `User?` (`null` if not found) |
| `services/users/users` | `required` / `optional` / `[]` | `user_ids` (**required**, pipe-separated), `fields` (default `id\|first_name\|last_name`) | `Map<String, User?>` (string ID key -> `User` or `null`) |
| `services/users/search2` | `required` / `optional` / `[]` | `lang` (**required**: `"pl"`\|`"en"`), `query` (default `""`), `among` (`all`\|`students`\|`current_students`\|`staff`\|`current_staff`\|`current_teachers`, pipe-separated OR, default `all`), `num` (default `6`, **max `20`**), `start` (default `0`, **max 100 total**), `fields` (default `items\|next_page`, or `items[user[id\|first_name\|last_name\|titles]\|match]\|next_page`) | `{"items": [{"user": User, "match": String}], "next_page": Boolean}` (`match` contains `<b>...</b>` HTML highlight!) |
| `services/users/search_current_teachers` *(DEPRECATED)* | `optional` / `optional` / `[]` | `name` (default `""`), `num` (default `6`, max `20`), `start` (default `0`, max 100) | `{"items": [{"user_id": String, "match": String, ...}], "next_page": Boolean}` — prefer `search2`! |

Useful `User` primary fields (all available without special scopes unless noted):
- `id: String`
- `first_name: String`
- `middle_names: String?`
- `last_name: String`
- `sex: String?` (`"M"` | `"F"`)
- `titles: { "before": String?, "after": String? }`
- `student_status: Int?` (`null` if unauthorized, `0` never, `1` inactive, `2` active)
- `staff_status: Int?` (`0` not staff, `1` non-teaching staff, `2` active academic teacher)
- `profile_url: String?`, `homepage_url: String?`
- `office_hours: LangDict?`, `interests: LangDict?`
- `room: { "id": String, "number": String, ... }?` (primary fields of `services/geo/room`)
- `course_editions_conducted` *(BETA)*: fixed subfields `id|course[id|name]|term[id|name]`
- **Recommended lecturer resolution call:** `services/users/users?user_ids=1|2|3&fields=id|first_name|last_name|titles`

---

### 1.6 Rooms & Buildings (`services/geo/*`)

| Method | Auth (`consumer` / `token`) | Parameters | Return Shape |
|---|---|---|---|
| `services/geo/rooms` | `optional` / `optional` | `room_ids` (**required**, pipe-separated), `fields` (default `id\|number\|building_id\|building_name`) | `Map<String, Room?>` |
| `services/geo/room` | `optional` / `optional` | `room_id` (**required**), `fields` (default `id\|number\|building_id\|building_name`) | `Room` (HTTP 400 `object_not_found` if missing) |
| `services/geo/building_index` | `ignored` / `ignored` | `fields` (primary fields of `building2`, default `id\|name\|location`), `fac_ids` (optional pipe-separated) | `List<Building>` |
| `services/geo/building2` | `ignored` / `ignored` | `building_id` (**required**), `langpref` (`pl`\|`en`), `fields` (default `id\|name\|location`, supports secondary `rooms[...]`) | `Building` |

`Room` fields (note: `building_id` and `building_name` are **deprecated** — prefer `building[id|name]`):
- Primary: `id: String`, `number: String` (e.g. `"104B"`), `building: { "id": String, "name": LangDict, "campus_name": LangDict?, "postal_address": String?, "location": { "long": Double, "lat": Double }? }`, `type: String` (`"D"` didactics, `"P"` office), `capacity: Int?`, `attributes: List<{ "id": String, "description": LangDict, "count": Int? }>`.
- Secondary (needs consumer key for `staff`): `staff`.
- **Room discovery pattern:** Call `services/geo/building_index?fields=id|name` then `services/geo/building2?building_id=<id>&fields=id|name|rooms[id|number|type|capacity]` to list rooms for `services/tt/room`.

---

### 1.7 Grades (`services/grades/*`)

Both endpoints require `consumer: required`, `token: required`, `scopes: ["grades"]`.

#### `services/grades/latest`
- **Arguments:**
  - `days` (optional int, default `7`; e.g., `30` per PLAN.md)
  - `fields` (optional, default `value_symbol|passes|value_description|exam_id|exam_session_number`; supports **primary + secondary** fields of `grade`)
- **Recommended `fields`:**
  `value_symbol|passes|value_description|exam_id|exam_session_number|counts_into_average|comment|grade_type_id|date_modified|date_acquisition|course_edition[course_id|course_name|term_id]|unit[id|classtype_id|course_id|course_name|term_id]`
- **Returns:** `List<Grade>` sorted descending by `date_modified`.

#### `services/grades/terms2`
- **Arguments:**
  - `term_ids` (**required**, pipe-separated term IDs)
  - `course_ids` (optional, pipe-separated)
  - `fields` (optional, default `value_symbol|passes|value_description|exam_id|exam_session_number`; **PRIMARY fields of `grade` ONLY** — secondary fields like `course_edition` are rejected with `field_invalid`!)
- **Recommended `fields`:**
  `value_symbol|passes|value_description|exam_id|exam_session_number|counts_into_average|comment|grade_type_id|date_modified|date_acquisition`
- **Returns:** Nested dictionary:
  ```json
  {
    "2026/2027-Z": {
      "COURSE_ID_1": {
        "course_grades": [
          {
            "1": { "value_symbol": "4.5", "passes": true, "value_description": {"pl": "dobry plus", "en": "good plus"}, "exam_id": "12345", "exam_session_number": 1, "counts_into_average": true, "comment": null, "grade_type_id": "2-5", "date_modified": "2027-02-05 14:20:00", "date_acquisition": "2027-02-05 14:20:00" },
            "2": null
          }
        ],
        "course_units_grades": {
          "UNIT_ID_1": [
            { "1": { ... } }
          ]
        }
      }
    },
    "UNKNOWN_TERM": null
  }
  ```
  - Note: Unknown `term_id` maps to `null`.
  - `course_grades` and each `course_units_grades[unit_id]` value is an **array** of exam dictionaries (`Map<String, Grade?>`, keyed by `exam_session_number` as string e.g. `"1"`, `"2"`).
  - Because `terms2` returns `course_id` keys without `course_name`, resolve course names via `services/courses/course_edition?course_id=...&term_id=...&fields=course_id|course_name|term_id` (or cache from `tt/user` / `courses/user`).

#### `Grade` Primary Fields
- `value_symbol: String` (e.g. `"5.0"`, `"zal"`, `"nb"`)
- `passes: Boolean`
- `value_description: LangDict`
- `exam_id: String`
- `exam_session_number: Int`
- `counts_into_average: Boolean`
- `comment: String?` (nullable if none)
- `grade_type_id: String`
- `date_modified: String` (`"yyyy-MM-dd HH:mm:ss"`)
- `date_acquisition: String?` (`"yyyy-MM-dd HH:mm:ss"` or `null`)
- `modification_author: String?` (user ID)
- **Do NOT request** `private_comment` (requires administrative consumer key -> `field_forbidden`).

---

## Part 2: Polsl Moodle (`https://platforma.polsl.pl/<slug>/`)

Portal root `https://platforma.polsl.pl/` is for admin login only (users log in on their unit's subdirectory instance). Live footer reports Moodle `4.5.13` (`version=2024100713.01`).

### 2.1 Active Polsl Moodle Instances (Live-Probed 2026-11-28)

Probed via `POST {base}/lib/ajax/service.php?info=tool_mobile_get_public_config` and `GET {base}/login/token.php?service=moodle_mobile_app`.

#### Academic Faculties (13 — ALL mobile-enabled, `typeoflogin: 1`)

| Slug | Polish Name | Base URL | Mobile WS (`enablemobilewebservice`) | `typeoflogin` |
|---|---|---|---|---|
| `rar` | Wydział Architektury | `https://platforma.polsl.pl/rar` | `1` (enabled) | `1` (in-app) |
| `rau` | Wydział Automatyki, Elektroniki i Informatyki | `https://platforma.polsl.pl/rau` | `1` (enabled) | `1` (in-app) |
| `rb` | Wydział Budownictwa | `https://platforma.polsl.pl/rb` | `1` (enabled) | `1` (in-app) |
| `rch` | Wydział Chemiczny | `https://platforma.polsl.pl/rch` | `1` (enabled) | `1` (in-app) |
| `re` | Wydział Elektryczny | `https://platforma.polsl.pl/re` | `1` (enabled) | `1` (in-app) |
| `rg` | Wydział Górnictwa, Inżynierii Bezpieczeństwa i Automatyki Przemysłowej | `https://platforma.polsl.pl/rg` | `1` (enabled) | `1` (in-app) |
| `rib` | Wydział Inżynierii Biomedycznej | `https://platforma.polsl.pl/rib` | `1` (enabled) | `1` (in-app) |
| `rm` | Wydział Inżynierii Materiałowej i Cyfryzacji Przemysłu | `https://platforma.polsl.pl/rm` | `1` (enabled) | `1` (in-app) |
| `rie` | Wydział Inżynierii Środowiska i Energetyki | `https://platforma.polsl.pl/rie` | `1` (enabled) | `1` (in-app) |
| `rms` | Wydział Matematyki Stosowanej | `https://platforma.polsl.pl/rms` | `1` (enabled) | `1` (in-app) |
| `rmt` | Wydział Mechaniczny Technologiczny | `https://platforma.polsl.pl/rmt` | `1` (enabled) | `1` (in-app) |
| `roz` | Wydział Organizacji i Zarządzania | `https://platforma.polsl.pl/roz` | `1` (enabled) | `1` (in-app) |
| `rt` | Wydział Transportu i Inżynierii Lotniczej | `https://platforma.polsl.pl/rt` | `1` (enabled) | `1` (in-app) |

#### Institutes, Centers & Other Units (linked on portal)

| Slug | Polish Name | Base URL | Mobile WS (`enablemobilewebservice`) | `typeoflogin` | Notes |
|---|---|---|---|---|---|
| `rif` | Instytut Fizyki - Centrum Naukowo-Dydaktyczne | `https://platforma.polsl.pl/rif` | `1` (enabled) | `1` | Active |
| `sjo` | Studium Języków Obcych | `https://platforma.polsl.pl/sjo` | `1` (enabled) | `1` | Active |
| `bps` | Biblioteka Politechniki Śląskiej | `https://platforma.polsl.pl/bps` | `1` (enabled) | `1` | Active |
| `os` | Ośrodek Sportu | `https://platforma.polsl.pl/os` | `1` (enabled) | `1` | Active |
| `sbiz` | Szkoła Biznesu | `https://platforma.polsl.pl/sbiz` | `1` (enabled) | `1` | Active |
| `sd` | Szkoła Doktorów | `https://platforma.polsl.pl/sd` | `1` (enabled) | `1` | Active |
| `cpn` | Centrum Popularyzacji Nauki | `https://platforma.polsl.pl/cpn` | `1` (enabled) | `1` | Active |
| `cnk` | Centrum Nowoczesnego Kształcenia | `https://platforma.polsl.pl/cnk` | `1` (enabled) | `1` | Active |
| `ckklc` | Centrum Kształcenia Kadr Lotnictwa Cywilnego Europy Środkowo-Wschodniej | `https://platforma.polsl.pl/ckklc` | `1` (enabled) | `1` | Active |
| `cze` | Centrum Zdalnej Edukacji | `https://platforma.polsl.pl/cze` | `1` (enabled) | `1` | Active |
| `bhp` | Inspektorat BHP | `https://platforma.polsl.pl/bhp` | `1` (enabled) | `1` | Active |
| `bk` | Biuro Karier | `https://platforma.polsl.pl/bk` | `1` (enabled) | `1` | Active |
| `rr` | Projekty POWER 3.5 | `https://platforma.polsl.pl/rr` | `1` (enabled) | `1` | Active |
| `ks` | Kolegium Studiów | `https://platforma.polsl.pl/ks` | **`0` (disabled)** | `1` | `enablewebservices: 0` |
| `cos` | Centrum Obsługi Studiów | `https://platforma.polsl.pl/cos` | **`0` (disabled)** | `1` | `enablewebservices: 0` |
| `bkzp` *(via `rr9`)* | Biuro Kontroli Zarządczej i Bezpieczeństwa | `https://platforma.polsl.pl/bkzp` | **`0` (disabled)** | `1` | `rr9/` redirects to `bkzp/`; `enablewebservices: 0` |

---

### 2.2 Public Config Check (Optional / Instance Picker Validation)

`POST {base}/lib/ajax/service.php?info=tool_mobile_get_public_config`
- Body (`Content-Type: application/json`):
  `[{"index": 0, "methodname": "tool_mobile_get_public_config", "args": {}}]`
- Response (`200 OK`):
  ```json
  [
    {
      "error": false,
      "data": {
        "wwwroot": "https://platforma.polsl.pl/rau",
        "httpswwwroot": "https://platforma.polsl.pl/rau",
        "sitename": "Platforma Zdalnej Edukacji Wydziału Automatyki, Elektroniki i Informatyki",
        "enablewebservices": 1,
        "enablemobilewebservice": 1,
        "maintenanceenabled": 0,
        "maintenancemessage": "",
        "typeoflogin": 1,
        "launchurl": "https://platforma.polsl.pl/rau/admin/tool/mobile/launch.php",
        "lang": "pl",
        "identityproviders": null
      }
    }
  ]
  ```
  Note: `moodlerelease` / `moodleversion` are `null` on Polsl instances; `typeoflogin: 1` confirms direct username/password token exchange via `login/token.php` is supported.

---

### 2.3 Token Authentication (`POST {base}/login/token.php`)

- **Content-Type:** `application/x-www-form-urlencoded`
- **Form fields:**
  - `username` (String, required)
  - `password` (String, required — **never persist**; discard immediately after exchange)
  - `service` (`"moodle_mobile_app"`, required)
- **Success (`200 OK`):**
  ```json
  {
    "token": "<wstoken>",
    "privatetoken": "<optional_string_or_null>"
  }
  ```
- **Error (`200 OK`! Live-verified shape):**
  ```json
  {
    "error": "Nieprawidłowa nazwa użytkownika lub hasło",
    "errorcode": "invalidlogin",
    "stacktrace": null,
    "debuginfo": null,
    "reproductionlink": null
  }
  ```
  Other observed `errorcode`s: `"missingparam"`, `"enablewsdescription"` (when `enablewebservices == 0`, as on `ks`/`cos`).

---

### 2.4 REST Web Services (`POST {base}/webservice/rest/server.php`)

- **Content-Type:** `application/x-www-form-urlencoded`
- **Common parameters (always included in form body):**
  - `wstoken`: String
  - `wsfunction`: String
  - `moodlewsrestformat`: `"json"`
- **Error JSON Envelope (`200 OK`! Live-verified on `rau/webservice/rest/server.php`):**
  ```json
  {
    "exception": "core\\exception\\moodle_exception",
    "errorcode": "invalidtoken",
    "message": "Nieprawidłowy token - token nieodnaleziony"
  }
  ```
  Optional field: `debuginfo: String?`.
  **Critical client rule:** Always check JSON for `"exception"` or `"errorcode"` even on HTTP `200`. Treat `errorcode == "invalidtoken"` or `"accessexception"` (when token expired/revoked) as requiring re-login on that Moodle instance.

#### Required Moodle REST Functions (Standard Moodle 4.5 Schemas)

1. **`core_webservice_get_site_info`**
   - **Args:** none (besides common params)
   - **Returns:**
     ```json
     {
       "sitename": "String",
       "username": "String",
       "firstname": "String",
       "lastname": "String",
       "fullname": "String",
       "lang": "String",
       "userid": 12345,
       "siteurl": "https://platforma.polsl.pl/rau",
       "userpictureurl": "String",
       "release": "4.5.13...",
       "version": "2024100713.01",
       "functions": [{ "name": "String", "version": "String" }]
     }
     ```
     Key fields: `userid: Long`, `fullname: String`, `username: String`, `sitename: String`.

2. **`core_enrol_get_users_courses`**
   - **Args:** `userid` (`Long`, from `get_site_info`), `returnusercount` (`0` optional)
   - **Returns:** `List<MoodleCourseDto>`
     ```json
     [
       {
         "id": 101,
         "shortname": "INF-2026Z",
         "fullname": "Algorytmy i struktury danych",
         "displayname": "Algorytmy i struktury danych",
         "idnumber": "String?",
         "visible": 1,
         "summary": "String?",
         "summaryformat": 1,
         "format": "topics",
         "startdate": 1759276800,
         "enddate": 1772323199,
         "isfavourite": false,
         "hidden": false,
         "progress": 0.0
       }
     ]
     ```
     Note: `visible` is `Int` (`1`/`0`), `startdate`/`enddate` are Unix epoch **seconds** (`Long?`).

3. **`core_calendar_get_action_events_by_timesort`**
   - **Args:**
     - `timesortfrom`: `Long` (Unix epoch **seconds**, e.g. `nowEpochSeconds`)
     - `timesortto`: `Long?` (optional upper bound in seconds)
     - `aftereventid`: `Long?` (pagination cursor; pass `lastid` from previous page)
     - `limitnum`: `Int` (max `50`, default `20`)
     - `limittononsuspendedevents`: `1` (recommended)
   - **Returns:**
     ```json
     {
       "events": [
         {
           "id": 999,
           "name": "Laboratorium 3 - oddanie",
           "description": "<p>...</p>",
           "descriptionformat": 1,
           "modulename": "assign",
           "instance": 456,
           "eventtype": "due",
           "timestart": 1764629940,
           "timesort": 1764629940,
           "timeduration": 0,
           "visible": 1,
           "url": "https://platforma.polsl.pl/rau/mod/assign/view.php?id=789",
           "course": {
             "id": 101,
             "fullname": "Algorytmy i struktury danych",
             "shortname": "INF-2026Z"
           },
           "action": {
             "name": "Dodaj zadanie",
             "url": "https://platforma.polsl.pl/rau/mod/assign/view.php?id=789&action=editsubmission",
             "itemcount": 1,
             "actionable": true
           }
         }
       ],
       "firstid": 999,
       "lastid": 1020
     }
     ```
     Note: `timesort` / `timestart` are Unix epoch **seconds** (multiply by `1000` for `epoch_ms`). Paginate while `events.size == limitnum` using `aftereventid = lastid`.

4. **`mod_assign_get_assignments`**
   - **Args:** `courseids[0]=101`, `courseids[1]=102`, ... (optional; omit to fetch for all enrolled courses)
   - **Returns:**
     ```json
     {
       "courses": [
         {
           "id": 101,
           "fullname": "Algorytmy i struktury danych",
           "shortname": "INF-2026Z",
           "timemodified": 1760000000,
           "assignments": [
             {
               "id": 456,
               "cmid": 789,
               "course": 101,
               "name": "Laboratorium 3",
               "intro": "<p>HTML description</p>",
               "introformat": 1,
               "duedate": 1764629940,
               "cutoffdate": 0,
               "allowsubmissionsfromdate": 1763000000,
               "timemodified": 1763000100,
               "grade": 100
             }
           ]
         }
       ],
       "warnings": []
     }
     ```
     Note: `duedate` / `cutoffdate` are Unix epoch **seconds** (`0` means not set -> map `0L` to `null`!). `cmid` is the course module ID used in `.../mod/assign/view.php?id=<cmid>`. (Submission status requires `mod_assign_get_submission_status(assignid)` if needed.)

5. **`gradereport_user_get_grade_items`**
   - **Args:** `courseid` (`Long`, required), `userid` (`Long`, optional; pass `userid` from `get_site_info`)
   - **Returns:**
     ```json
     {
       "usergrades": [
         {
           "courseid": 101,
           "userid": 12345,
           "userfullname": "Jan Kowalski",
           "maxdepth": 2,
           "gradeitems": [
             {
               "id": 555,
               "itemname": "Kolokwium 1",
               "itemtype": "mod",
               "itemmodule": "quiz",
               "iteminstance": 88,
               "graderaw": 18.5,
               "gradeformatted": "18,50",
               "grademin": 0.0,
               "grademax": 20.0,
               "percentageformatted": "92,50 %",
               "feedback": "<p>Dobrze</p>",
               "feedbackformat": 1,
               "gradedategraded": 1764000000
             }
           ]
         }
       ],
       "warnings": []
     }
     ```
     Note: `itemname`, `graderaw`, `feedback`, `gradedategraded` may be `null` (e.g., ungraded items or course total row where `itemtype == "course"`).

6. **`core_course_get_contents`**
   - **Args:** `courseid` (`Long`, required)
   - **Returns:** `List<MoodleSectionDto>`
     ```json
     [
       {
         "id": 2001,
         "name": "Wykłady",
         "visible": 1,
         "summary": "",
         "summaryformat": 1,
         "section": 1,
         "modules": [
           {
             "id": 789,
             "url": "https://platforma.polsl.pl/rau/mod/resource/view.php?id=789",
             "name": "Wykład 01 - Wstęp",
             "instance": 321,
             "modname": "resource",
             "modplural": "Pliki",
             "description": "<p>...</p>",
             "visible": 1,
             "contents": [
               {
                 "type": "file",
                 "filename": "wyklad01.pdf",
                 "filepath": "/",
                 "filesize": 1048576,
                 "fileurl": "https://platforma.polsl.pl/rau/webservice/pluginfile.php/123/mod_resource/content/1/wyklad01.pdf?forcedownload=1",
                 "timemodified": 1759500000,
                 "mimetype": "application/pdf"
               }
             ]
           }
         ]
       }
     ]
     ```
   - **Downloading files:** Append `token=<wstoken>` to `fileurl`. Because Polsl Moodle `fileurl` frequently already includes `?forcedownload=1`, check whether `fileurl` contains `?`:
     `val downloadUrl = if ('?' in fileUrl) "$fileUrl&token=$token" else "$fileUrl?token=$token"`
