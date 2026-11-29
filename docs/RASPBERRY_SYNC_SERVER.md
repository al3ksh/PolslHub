# Własny serwer synchronizacji notatek (Raspberry Pi / VPS)

PolslHub przechowuje notatki lokalnie w bazie SQLite (`student_note`) i może opcjonalnie synchronizować je z własnym serwerem metodą **Własne API (POST JSON)** albo z dowolnym serwerem **WebDAV (plik JSON)** (np. Nextcloud, Caddy WebDAV).

## Protokół `REST_JSON` (`POST /notes`)

PolslHub wysyła żądanie `POST` z nagłówkiem `Content-Type: application/json` (oraz opcjonalnie `Authorization: Bearer <TOKEN>`):

```json
{
  "version": 1,
  "notes": [
    {
      "id": "note_1795850000000_a1b2c3",
      "title": "Kolokwium AiSD",
      "body": "Drzewa AVL, kopce, grafy",
      "lessonId": null,
      "courseId": "INF-101",
      "courseName": "Algorytmy i struktury danych",
      "pinned": true,
      "updatedAtEpochMs": 1795850000000,
      "deleted": false,
      "syncedAtEpochMs": null
    }
  ]
}
```

Serwer scala notatki według `updatedAtEpochMs` (**Last-Write-Wins**) i zwraca zaktualizowany JSON `{"version": 1, "notes": [...]}`.

---

## Gotowy skrypt Python (~60 linii, bez zewnętrznych zależności)

Zapisz jako `/opt/polslhub-notes/server.py` na Raspberry Pi (wymaga wyłącznie Python 3.9+ ze standardową biblioteką `http.server` i `sqlite3`):

```python
#!/usr/bin/env python3
import hmac, json, os, sqlite3, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DB_PATH = os.environ.get("NOTES_DB", "/opt/polslhub-notes/notes.db")
API_TOKEN = os.environ.get("NOTES_TOKEN", "zmien-ten-sekretny-token")
PORT = int(os.environ.get("NOTES_PORT", "8080"))
LOCK = threading.Lock()

def init_db():
    with sqlite3.connect(DB_PATH) as conn:
        conn.execute("""
            CREATE TABLE IF NOT EXISTS notes (
                id TEXT PRIMARY KEY,
                payload TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
        """)

class NotesHandler(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path.rstrip("/") != "/notes":
            return self.send_error(404)
        auth = self.headers.get("Authorization", "")
        expected = f"Bearer {API_TOKEN}"
        if not API_TOKEN or not hmac.compare_digest(auth, expected):
            return self.send_error(401, "Unauthorized")
        length = int(self.headers.get("Content-Length", "0"))
        data = json.loads(self.rfile.read(length).decode("utf-8"))
        incoming = data.get("notes", []) if isinstance(data, dict) else data

        with LOCK, sqlite3.connect(DB_PATH) as conn:
            existing = {
                row[0]: json.loads(row[1])
                for row in conn.execute("SELECT id, payload FROM notes")
            }
            for note in incoming:
                nid = str(note["id"])
                cur = existing.get(nid)
                if cur is None or int(note["updatedAtEpochMs"]) > int(cur["updatedAtEpochMs"]):
                    existing[nid] = note
                    conn.execute(
                        "INSERT OR REPLACE INTO notes(id, payload, updated_at) VALUES (?, ?, ?)",
                        (nid, json.dumps(note, ensure_ascii=False), int(note["updatedAtEpochMs"])),
                    )
            conn.commit()
            merged = list(existing.values())

        body = json.dumps({"version": 1, "notes": merged}, ensure_ascii=False).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

if __name__ == "__main__":
    init_db()
    ThreadingHTTPServer(("0.0.0.0", PORT), NotesHandler).serve_forever()
```

---

## Uruchomienie jako usługa `systemd`

1. Utwórz katalog i plik bazy:
   ```bash
   sudo mkdir -p /opt/polslhub-notes
   sudo useradd -r -s /bin/false polslhub || true
   sudo chown -R polslhub:polslhub /opt/polslhub-notes
   ```

2. Utwórz `/etc/systemd/system/polslhub-notes.service`:
   ```ini
   [Unit]
   Description=PolslHub Notes Sync Server
   After=network-online.target

   [Service]
   User=polslhub
   WorkingDirectory=/opt/polslhub-notes
   Environment=NOTES_TOKEN=WSTAW_DLUGI_LOSOWY_TOKEN
   Environment=NOTES_PORT=8080
   ExecStart=/usr/bin/python3 /opt/polslhub-notes/server.py
   Restart=always
   RestartSec=3

   [Install]
   WantedBy=multi-user.target
   ```

3. Włącz usługę:
   ```bash
   sudo systemctl daemon-reload
   sudo systemctl enable --now polslhub-notes
   ```

---

## HTTPS w sieci lub na własnej domenie (Caddy / Nginx)

- **W sieci lokalnej / Tailscale / WireGuard**: w PolslHub możesz podać bezpośrednio `http://malinka.local:8080/notes` lub `http://100.x.y.z:8080/notes`.
- **Na własnej domenie przez Internet**: użyj **Caddy** jako reverse proxy z automatycznym certyfikatem Let's Encrypt (`/etc/caddy/Caddyfile`):
  ```caddyfile
  notes.moja-domena.pl {
      reverse_proxy 127.0.0.1:8080
  }
  ```
  Lub w **Nginx**:
  ```nginx
  server {
      listen 443 ssl;
      server_name notes.moja-domena.pl;
      location /notes {
          proxy_pass http://127.0.0.1:8080/notes;
          proxy_set_header Host $host;
      }
  }
  ```
  W aplikacji PolslHub (Ustawienia -> Synchronizacja notatek) wybierz **Własne API (POST JSON)**, wpisz `https://notes.moja-domena.pl/notes` i wklej `NOTES_TOKEN`.
