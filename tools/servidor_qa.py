"""Servidor de demostracion local, sin dependencias externas.
Estado en memoria durante la ejecucion. Un solo cliente de prueba.
"""
import json
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlsplit

records = {}

class Handler(BaseHTTPRequestHandler):
    def reply(self, status, data=None):
        body = b"" if data is None else json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        if body:
            self.wfile.write(body)

    def route(self):
        parts = urlsplit(self.path).path.strip("/").split("/")
        if parts == ["recordatorios"]:
            return True, None
        if len(parts) == 2 and parts[0] == "recordatorios" and parts[1].isdigit():
            return True, int(parts[1])
        return False, None

    def read_record(self):
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 65536:
                return None
            data = json.loads(self.rfile.read(length))
            if not isinstance(data, dict) or type(data.get("id")) is not int or data["id"] <= 0:
                return None
            for key in ("titulo", "descripcion", "categoria", "prioridad", "estado"):
                if not isinstance(data.get(key), str):
                    return None
            if not data["titulo"].strip():
                return None
            return data
        except (ValueError, UnicodeError):
            return None

    def do_GET(self):
        valid, key = self.route()
        if not valid:
            return self.reply(404)
        if key is None:
            return self.reply(200, list(records.values()))
        self.reply(200, records[key]) if key in records else self.reply(404)

    def do_POST(self):
        if self.route() != (True, None):
            return self.reply(404)
        data = self.read_record()
        if data is None:
            return self.reply(400)
        key = data["id"]
        if key in records:
            return self.reply(200, data) if records[key] == data else self.reply(409)
        records[key] = data
        self.reply(201, data)

    def do_PUT(self):
        valid, key = self.route()
        if not valid or key is None or key not in records:
            return self.reply(404)
        data = self.read_record()
        if data is None or data["id"] != key:
            return self.reply(400)
        records[key] = data
        self.reply(200, data)

    def do_DELETE(self):
        valid, key = self.route()
        if not valid or key is None:
            return self.reply(404)
        records.pop(key, None)
        self.reply(204)

if __name__ == "__main__":
    with HTTPServer(("127.0.0.1", 8080), Handler) as server:
        print("Servidor QA: http://127.0.0.1:8080/recordatorios", flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
