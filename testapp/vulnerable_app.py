import json
import sys
from http.server import BaseHTTPRequestHandler, HTTPServer

USERS = {}
NEXT_ID = 1
PROFILE = {"name": "default"}
PATCHED = "--patched" in sys.argv[1:]

ALLOWED_FIELDS = {"name"}


def apply_fields(target, submitted, patched):
    if patched:
        for key, value in submitted.items():
            if key in ALLOWED_FIELDS:
                target[key] = value
    else:
        target.update(submitted)


class Handler(BaseHTTPRequestHandler):
    def _send_json(self, status, payload):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _send_no_content(self):
        self.send_response(204)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def _read_json_body(self):
        length = int(self.headers.get("Content-Length", 0))
        raw = self.rfile.read(length) if length else b"{}"
        return json.loads(raw or b"{}")

    def do_POST(self):
        global NEXT_ID
        if self.path != "/users":
            self._send_json(404, {"error": "not found"})
            return
        try:
            fields = self._read_json_body()
        except json.JSONDecodeError:
            self._send_json(400, {"error": "invalid json"})
            return

        user = {}
        apply_fields(user, fields, PATCHED)
        user.setdefault("role", "user")
        user_id = NEXT_ID
        NEXT_ID += 1
        user["id"] = user_id
        USERS[user_id] = user

        self._send_json(201, user)

    def do_PUT(self):
        if self.path != "/profile":
            self._send_json(404, {"error": "not found"})
            return
        try:
            fields = self._read_json_body()
        except json.JSONDecodeError:
            self._send_json(400, {"error": "invalid json"})
            return

        apply_fields(PROFILE, fields, PATCHED)
        self._send_no_content()

    def do_GET(self):
        if self.path == "/profile":
            self._send_json(200, PROFILE)
            return

        parts = self.path.strip("/").split("/")
        if len(parts) == 2 and parts[0] == "users":
            try:
                user_id = int(parts[1])
            except ValueError:
                self._send_json(400, {"error": "bad id"})
                return
            user = USERS.get(user_id)
            if user is None:
                self._send_json(404, {"error": "not found"})
                return
            self._send_json(200, user)
            return
        self._send_json(404, {"error": "not found"})

    def log_message(self, format, *args):
        sys.stderr.write("%s - %s\n" % (self.address_string(), format % args))


if __name__ == "__main__":
    positional = [a for a in sys.argv[1:] if not a.startswith("--")]
    port = int(positional[0]) if positional else 5000
    server = HTTPServer(("127.0.0.1", port), Handler)
    mode = "PATCHED" if PATCHED else "VULNERABLE"
    print(f"Test app ({mode}) listening on http://127.0.0.1:{port}")
    server.serve_forever()
