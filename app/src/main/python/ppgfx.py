"""Pont graphique commun à turtle, pygame et tkinter (versions Python Plus).

Les modules envoient des commandes de dessin à l'application Android, qui les affiche
dans une vue au-dessus de la console. Les touches de l'écran reviennent sous forme
d'événements (down / move / up).
"""
_b = None
STOP = "__PYTHON_PLUS_STOP__"
CANCEL = "__PP_CANCEL__"


def attach(bridge):
    global _b
    _b = bridge


def send(*parts):
    if _b is None:
        raise RuntimeError("Graphismes indisponibles ici : lancez le script depuis l'onglet Code.")
    _b.gfx("\t".join(str(p) for p in parts))


def poll():
    """Retourne l'événement suivant ('down\\tx\\ty'...) ou une chaîne vide."""
    if _b is None:
        return ""
    return str(_b.pollEvent())


def dialog(kind, title="", message="", initial=""):
    """Fenêtre de dialogue Android : kind = 'info', 'yesno' ou 'text'. Bloque jusqu'à la réponse."""
    if _b is None:
        raise RuntimeError("Dialogues indisponibles ici.")
    r = str(_b.dialog(kind, str(title), str(message), str(initial)))
    if r == STOP:
        raise KeyboardInterrupt
    return r


_NAMES = {
    "black": "#000000", "white": "#ffffff", "red": "#ff0000", "green": "#008000",
    "blue": "#0000ff", "yellow": "#ffff00", "cyan": "#00ffff", "magenta": "#ff00ff",
    "gray": "#808080", "grey": "#808080", "lightgray": "#d3d3d3", "lightgrey": "#d3d3d3",
    "darkgray": "#a9a9a9", "darkgrey": "#a9a9a9", "orange": "#ffa500", "pink": "#ffc0cb",
    "purple": "#800080", "brown": "#a52a2a", "gold": "#ffd700", "silver": "#c0c0c0",
    "navy": "#000080", "teal": "#008080", "lime": "#00ff00", "maroon": "#800000",
    "olive": "#808000", "aqua": "#00ffff", "fuchsia": "#ff00ff", "violet": "#ee82ee",
    "indigo": "#4b0082", "beige": "#f5f5dc", "coral": "#ff7f50", "crimson": "#dc143c",
    "darkgreen": "#006400", "darkblue": "#00008b", "darkred": "#8b0000", "lightblue": "#add8e6",
    "lightgreen": "#90ee90", "lightyellow": "#ffffe0", "skyblue": "#87ceeb", "tomato": "#ff6347",
    "turquoise": "#40e0d0", "salmon": "#fa8072", "khaki": "#f0e68c", "orchid": "#da70d6",
    "chocolate": "#d2691e", "tan": "#d2b48c", "wheat": "#f5deb3", "ivory": "#fffff0",
    "snow": "#fffafa", "firebrick": "#b22222", "forestgreen": "#228b22", "royalblue": "#4169e1",
    "steelblue": "#4682b4", "slategray": "#708090", "slategrey": "#708090", "dimgray": "#696969",
    "transparent": "", "": "",
}


def color(c):
    """Convertit un nom, '#rgb', '#rrggbb' ou un tuple (r, g, b[, a]) en '#rrggbb' ('' = aucune)."""
    if c is None:
        return ""
    if isinstance(c, str):
        s = c.strip().lower().replace(" ", "")
        if s in _NAMES:
            return _NAMES[s]
        if s.startswith("#"):
            if len(s) == 4:
                return "#" + "".join(ch * 2 for ch in s[1:])
            if len(s) >= 7:
                return s[:7]
        return "#000000"
    try:
        vals = list(c)[:3]
    except TypeError:
        return "#000000"
    if len(vals) < 3:
        return "#000000"
    if all(isinstance(v, float) and v <= 1.0 for v in vals):
        vals = [v * 255 for v in vals]
    r, g, b = (max(0, min(255, int(v))) for v in vals)
    return "#%02x%02x%02x" % (r, g, b)
