"""Point d'entrée du moteur Python téléchargé (processus séparé de l'application).

Lancé par l'application avec : engine_main.py <port> <jeton> <mode> <fichier> <dossier> <délai>
Il se connecte à l'application par un socket local et lui parle en lignes JSON :
  moteur -> app : ["W", texte] sortie, ["L"] lecture d'une ligne, ["G", commande] dessin,
                  ["P"] événement tactile, ["D", type, titre, message, défaut] dialogue,
                  ["IMG", chemin] image, ["X", code] fin
  app -> moteur : ["I", ligne], ["E", événement], ["R", réponse]
Le même runner.py que l'application intégrée s'exécute ici, avec un pont par socket.
"""
import json
import os
import socket
import sys


class SocketBridge:
    """Même interface que ConsoleBridge (Kotlin), mais à travers le socket."""

    def __init__(self, sock):
        self._r = sock.makefile("r", encoding="utf-8", newline="\n")
        self._w = sock.makefile("w", encoding="utf-8", newline="\n")

    def _send(self, *msg, flush=True):
        self._w.write(json.dumps(list(msg)) + "\n")
        if flush:
            self._w.flush()

    def _recv(self):
        line = self._r.readline()
        if not line:  # l'application a fermé la connexion : arrêt demandé
            raise SystemExit(130)
        return json.loads(line)

    def write(self, text):
        self._send("W", str(text))

    def readLine(self):
        self._send("L")
        return self._recv()[1]

    def showImage(self, path):
        self._send("IMG", str(path))

    def gfx(self, cmd):
        self._send("G", cmd, flush=(cmd == "present"))

    def pollEvent(self):
        self._send("P")
        return self._recv()[1]

    def dialog(self, kind, title, message, initial):
        self._send("D", kind, title, message, initial)
        return self._recv()[1]

    def close(self, status):
        self._send("X", int(status))


def main():
    port, token, mode, codefile, cwd, timeout = sys.argv[1:7]
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    sock = socket.create_connection(("127.0.0.1", int(port)), timeout=15)
    sock.settimeout(None)
    bridge = SocketBridge(sock)
    bridge._send("HELLO", token)
    import runner

    status = 1
    try:
        if mode == "repl":
            runner.repl(bridge, cwd)
            status = 0
        else:
            with open(codefile, encoding="utf-8") as f:
                code = f.read()
            status = runner.run(code, bridge, cwd, int(timeout))
    finally:
        try:
            bridge.close(status)
        except Exception:
            pass


if __name__ == "__main__":
    main()
