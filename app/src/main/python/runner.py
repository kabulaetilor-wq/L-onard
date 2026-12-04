import builtins
import os
import sys
import time
import traceback

_stop = False
_deadline = 0
_timed_out = False
_last_globals = {}
_STOP = "__PYTHON_PLUS_STOP__"


def _read(bridge):
    """Lit une ligne ; le temps d'attente ne compte pas dans le délai maximal."""
    global _deadline
    t = time.monotonic()
    line = bridge.readLine()
    if _deadline:
        _deadline += time.monotonic() - t
    return line


class _Stream:
    encoding = "utf-8"

    def __init__(self, bridge):
        self._b = bridge

    def write(self, s):
        s = str(s)
        if s:
            self._b.write(s)
        return len(s)

    def flush(self):
        pass

    def isatty(self):
        return False


class _Stdin:
    def __init__(self, bridge):
        self._b = bridge

    def readline(self):
        line = _read(self._b)
        if _stop or line == _STOP:
            raise KeyboardInterrupt
        return line + "\n"


def _make_input(bridge):
    def _input(prompt=""):
        if prompt:
            sys.stdout.write(str(prompt))
        line = _read(bridge)
        if _stop or line == _STOP:
            raise KeyboardInterrupt
        return line

    return _input


_real_sleep = time.sleep


def _check():
    global _timed_out
    if _stop:
        raise KeyboardInterrupt
    if _deadline and time.monotonic() > _deadline:
        _timed_out = True
        raise KeyboardInterrupt


def _sleep(seconds):
    end = time.monotonic() + seconds
    while True:
        _check()
        left = end - time.monotonic()
        if left <= 0:
            return
        _real_sleep(min(left, 0.1))


def _tracer(frame, event, arg):
    _check()
    return _tracer


_preloaded = set()


def _preload_native(libs):
    """Charge les .so partagés (OpenBLAS...) des roues installées depuis le plugin."""
    try:
        import ctypes
    except ImportError:
        return
    dirs = [os.path.join(libs, "chaquopy", "lib")]
    try:
        dirs += [os.path.join(libs, d) for d in os.listdir(libs) if d.endswith(".libs")]
    except OSError:
        pass
    pending = []
    for d in dirs:
        if os.path.isdir(d):
            pending += [os.path.join(d, f) for f in sorted(os.listdir(d)) if f.endswith(".so")]
    for _ in range(2):  # deux passes : certaines bibliothèques dépendent d'autres
        for path in list(pending):
            if path in _preloaded:
                continue
            try:
                ctypes.CDLL(path, mode=ctypes.RTLD_GLOBAL)
                _preloaded.add(path)
            except OSError:
                pass


def _prepare_paths(cwd):
    import importlib

    libs = os.path.join(os.path.dirname(cwd), "libs")
    if os.path.isdir(libs):
        if libs not in sys.path:
            sys.path.append(libs)
        _preload_native(libs)
    importlib.invalidate_caches()


def variables():
    """Variables globales du dernier script : liste de [nom, type, valeur]."""
    out = []
    for name, value in list(_last_globals.items()):
        if name.startswith("__"):
            continue
        try:
            text = repr(value)
        except Exception:
            text = "<non affichable>"
        if len(text) > 80:
            text = text[:77] + "..."
        out.append([name, type(value).__name__, text])
    return out


def _setup_env(cwd):
    """Variables d'environnement pour matplotlib (rendu en image, cache accessible)."""
    base = os.path.dirname(cwd)
    os.environ["MPLBACKEND"] = "Agg"
    os.environ.setdefault("HOME", base)
    mpl = os.path.join(base, "mpl")
    try:
        os.makedirs(mpl, exist_ok=True)
        os.environ["MPLCONFIGDIR"] = mpl
    except OSError:
        pass


def _flush_figures(bridge, cwd):
    """Enregistre les figures matplotlib ouvertes et les envoie à l'écran de sortie."""
    plt = sys.modules.get("matplotlib.pyplot")
    if plt is None:
        return
    out_dir = os.path.join(os.path.dirname(cwd), "figures")
    os.makedirs(out_dir, exist_ok=True)
    stamp = int(time.time() * 1000) % 100000000
    for num in plt.get_fignums():
        path = os.path.join(out_dir, "fig_%d_%d.png" % (stamp, num))
        try:
            plt.figure(num).savefig(path, dpi=110, bbox_inches="tight")
            bridge.showImage(path)
        except Exception:
            pass
    plt.close("all")


_TRANSLATE = [
    ("undefined name", "nom non défini"),
    ("imported but unused", "importé mais inutilisé"),
    ("assigned to but never used", "assignée mais jamais utilisée"),
    ("local variable", "variable locale"),
    ("redefinition of unused", "redéfinition de"),
    ("invalid syntax", "syntaxe invalide"),
    ("unexpected EOF", "fin de fichier inattendue"),
    ("unterminated string literal", "chaîne non terminée"),
    ("expected ':'", "« : » attendu"),
    ("unexpected indent", "indentation inattendue"),
    ("unindent does not match", "indentation incohérente"),
    ("expected an indented block", "bloc indenté attendu"),
    ("was never closed", "jamais fermé"),
    ("f-string", "f-string"),
]


def _fr(msg):
    for a, b in _TRANSLATE:
        msg = msg.replace(a, b)
    return msg


def check(code, warnings_on=True):
    """Analyse le code. Retourne une liste de [ligne, 'erreur'|'avertissement', message]."""
    out = []
    try:
        compile(code, "main.py", "exec")
    except SyntaxError as e:
        return [[e.lineno or 1, "erreur", _fr(e.msg or "syntaxe invalide")]]
    except Exception:
        return []
    if not warnings_on:
        return out
    try:
        import pyflakes.api
    except ImportError:
        return out

    class _Reporter:
        def unexpectedError(self, filename, msg):
            pass

        def syntaxError(self, filename, msg, lineno, offset, text):
            out.append([lineno or 1, "erreur", _fr(str(msg))])

        def flake(self, message):
            try:
                text = message.message % message.message_args
            except Exception:
                text = str(message)
            out.append([message.lineno, "avertissement", _fr(text)])

    try:
        pyflakes.api.check(code, "main.py", _Reporter())
    except Exception:
        pass
    return out


def stop():
    global _stop
    _stop = True


def run(code, bridge, cwd, timeout=0):
    """Exécute le script. Retourne 0 (ok), 1 (erreur), 130 (arrêté) ou 124 (délai dépassé)."""
    global _stop, _deadline, _timed_out, _last_globals
    _stop = False
    _timed_out = False
    _deadline = time.monotonic() + timeout if timeout else 0
    saved = (sys.stdout, sys.stderr, sys.stdin, sys.argv, builtins.input, time.sleep)
    old_cwd = os.getcwd()
    sys.stdout = sys.stderr = _Stream(bridge)
    sys.stdin = _Stdin(bridge)
    sys.argv = ["main.py"]
    builtins.input = _make_input(bridge)
    time.sleep = _sleep
    try:
        os.chdir(cwd)
    except OSError:
        pass
    sys.path.insert(0, cwd)
    _prepare_paths(cwd)
    _setup_env(cwd)
    try:
        import ppgfx
        import pp_shims

        ppgfx.attach(bridge)
        pp_shims.install()
    except Exception:
        traceback.print_exc()
    status = 0
    try:
        compiled = compile(code, "main.py", "exec")
        sys.settrace(_tracer)
        g = {"__name__": "__main__", "__file__": "main.py"}
        _last_globals = g
        import warnings

        with warnings.catch_warnings():
            warnings.filterwarnings("ignore", message=".*non-interactive.*")
            exec(compiled, g)
    except SystemExit:
        pass
    except KeyboardInterrupt:
        status = 124 if _timed_out else 130
    except BaseException:
        sys.settrace(None)
        traceback.print_exc()
        status = 1
    finally:
        sys.settrace(None)
        try:
            _flush_figures(bridge, cwd)
        except Exception:
            pass
        _deadline = 0
        shims = sys.modules.get("pp_shims")
        if shims is not None:
            try:
                shims.uninstall()
            except Exception:
                pass
        sys.stdout, sys.stderr, sys.stdin, sys.argv, builtins.input, time.sleep = saved
        try:
            sys.path.remove(cwd)
        except ValueError:
            pass
        for name, mod in list(sys.modules.items()):
            path = getattr(mod, "__file__", None) or ""
            if path.startswith(cwd):
                del sys.modules[name]
        try:
            os.chdir(old_cwd)
        except OSError:
            pass
    return status


def repl(bridge, cwd):
    """Session interactive (>>>). Se termine quand la console est redémarrée."""
    import code

    global _stop, _deadline
    _stop = False
    _deadline = 0
    saved = (sys.stdout, sys.stderr, sys.stdin, builtins.input, time.sleep)
    old_cwd = os.getcwd()
    sys.stdout = sys.stderr = _Stream(bridge)
    sys.stdin = _Stdin(bridge)
    builtins.input = _make_input(bridge)
    time.sleep = _sleep
    try:
        os.chdir(cwd)
    except OSError:
        pass
    sys.path.insert(0, cwd)
    _prepare_paths(cwd)
    _setup_env(cwd)
    shell = code.InteractiveConsole({"__name__": "__main__"})
    out = sys.stdout
    out.write("Python %s sur Android\n" % sys.version.split()[0])
    out.write("Tapez help(), copyright, credits ou license pour plus d\u2019informations.\n")
    more = False
    try:
        while True:
            out.write("... " if more else ">>> ")
            line = bridge.readLine()
            if line == _STOP:
                break
            _stop = False
            sys.settrace(_tracer)
            try:
                more = shell.push(line)
            except SystemExit:
                break
            finally:
                sys.settrace(None)
    finally:
        sys.settrace(None)
        sys.stdout, sys.stderr, sys.stdin, builtins.input, time.sleep = saved
        try:
            sys.path.remove(cwd)
        except ValueError:
            pass
        try:
            os.chdir(old_cwd)
        except OSError:
            pass
