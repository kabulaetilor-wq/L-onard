"""tkinter pour Python Plus : sous-ensemble (Tk, Frame, Label, Button, Entry, Canvas, Checkbutton,
Radiobutton, variables, messagebox...). Les widgets sont dessinés sur l'écran Android ;
toucher un champ Entry ouvre une fenêtre de saisie."""
import sys as _sys
import time as _time
import traceback as _tb
import types as _types

import ppgfx as _g

END = "end"
LEFT, RIGHT, TOP, BOTTOM = "left", "right", "top", "bottom"
BOTH, X, Y, NONE = "both", "x", "y", "none"
N, S, E, W, NW, NE, SW, SE, NS, EW, NSEW, CENTER = "n", "s", "e", "w", "nw", "ne", "sw", "se", "ns", "ew", "nsew", "center"
NORMAL, DISABLED, ACTIVE, HIDDEN = "normal", "disabled", "active", "hidden"
RAISED, SUNKEN, FLAT, GROOVE, RIDGE, SOLID = "raised", "sunken", "flat", "groove", "ridge", "solid"
WORD, CHAR = "word", "char"
HORIZONTAL, VERTICAL = "horizontal", "vertical"
YES, NO, TRUE, FALSE = 1, 0, 1, 0
INSERT = "insert"


class TclError(Exception):
    pass


_dirty = [True]
_roots = []


def _touch():
    _dirty[0] = True


_ALIASES = {"background": "bg", "foreground": "fg", "borderwidth": "bd", "highlightbackground": "hb"}


# ------------------------------------------------------------------ variables
class Variable:
    _default = ""

    def __init__(self, master=None, value=None, name=None):
        self._v = self._default if value is None else value

    def get(self):
        return self._v

    def set(self, value):
        self._v = value
        _touch()

    def trace_add(self, *a, **k):
        return "trace"

    trace = trace_variable = trace_add


class StringVar(Variable):
    def get(self):
        return str(self._v)


class IntVar(Variable):
    _default = 0

    def get(self):
        try:
            return int(self._v)
        except (TypeError, ValueError):
            return 0


class DoubleVar(Variable):
    _default = 0.0

    def get(self):
        try:
            return float(self._v)
        except (TypeError, ValueError):
            return 0.0


class BooleanVar(Variable):
    _default = False

    def get(self):
        return bool(self._v)


# ------------------------------------------------------------------ polices
class Event:
    def __init__(self, **kw):
        self.x = self.y = self.x_root = self.y_root = 0
        self.num = 1
        self.keysym = ""
        self.widget = None
        self.__dict__.update(kw)


def _font_px(f):
    size = 10
    if isinstance(f, (tuple, list)) and len(f) > 1:
        size = f[1]
    elif isinstance(f, str):
        for part in f.split():
            if part.lstrip("-").isdigit():
                size = part
    elif hasattr(f, "size"):
        size = f.size
    try:
        size = int(size)
    except (TypeError, ValueError):
        size = 10
    return -size if size < 0 else size * 1.33


def _is_bold(f):
    return "bold" in str(f).lower() if not hasattr(f, "weight") else f.weight == "bold"


def _text_w(text, px):
    lines = str(text).split("\n") or [""]
    return max(len(l) for l in lines) * px * 0.55


def _pad(o):
    def one(v):
        if isinstance(v, (tuple, list)):
            return sum(v[:2]) / 2.0
        return v or 0
    return one(o.get("padx", 0)), one(o.get("pady", 0))


# ------------------------------------------------------------------ base
class Misc:
    _defaults = {}

    def __init__(self, master=None, cnf=None, **kw):
        if master is None and _roots:
            master = _roots[0]
        self.master = master
        self.children = []
        self.cfg = dict(self._defaults)
        self._apply(cnf or {})
        self._apply(kw)
        self._geom = None
        self._binds = {}
        self._rect = (0, 0, 0, 0)
        self._pressed = False
        if master is not None:
            master.children.append(self)
        _touch()

    def _apply(self, opts):
        for k, v in opts.items():
            self.cfg[_ALIASES.get(k, k)] = v

    def configure(self, cnf=None, **kw):
        if cnf is None and not kw:
            return dict(self.cfg)
        self._apply(cnf or {})
        self._apply(kw)
        _touch()

    config = configure

    def cget(self, key):
        return self.cfg.get(_ALIASES.get(key, key))

    __getitem__ = cget

    def __setitem__(self, key, value):
        self.configure(**{key: value})

    def keys(self):
        return list(self.cfg.keys())

    # --- gestionnaires de géométrie ---
    def pack(self, cnf=None, **kw):
        self._geom = ("pack", dict(cnf or {}, **kw))
        _touch()

    pack_configure = pack

    def grid(self, cnf=None, **kw):
        self._geom = ("grid", dict(cnf or {}, **kw))
        _touch()

    grid_configure = grid

    def place(self, cnf=None, **kw):
        self._geom = ("place", dict(cnf or {}, **kw))
        _touch()

    place_configure = place

    def pack_forget(self):
        self._geom = None
        _touch()

    grid_forget = place_forget = pack_forget

    def grid_columnconfigure(self, index, weight=None, **kw):
        if weight is not None:
            self.__dict__.setdefault("_colw", {})[index] = weight

    def grid_rowconfigure(self, index, weight=None, **kw):
        if weight is not None:
            self.__dict__.setdefault("_roww", {})[index] = weight

    columnconfigure = grid_columnconfigure
    rowconfigure = grid_rowconfigure

    def grid_propagate(self, *a):
        pass

    pack_propagate = propagate = grid_propagate

    def destroy(self):
        if self.master is not None and self in self.master.children:
            self.master.children.remove(self)
        _touch()

    # --- événements ---
    def bind(self, sequence=None, func=None, add=None):
        if func is not None:
            self._binds[sequence] = func
        return "bind"

    bind_all = bind_class = bind

    def unbind(self, sequence, funcid=None):
        self._binds.pop(sequence, None)

    def _fire(self, seq, ev):
        fn = self._binds.get(seq)
        if fn:
            self._root()._call(fn, ev)

    def _root(self):
        w = self
        while w.master is not None:
            w = w.master
        return w

    def after(self, ms, func=None, *args):
        return self._root()._after(ms, func, args)

    def after_idle(self, func, *args):
        return self._root()._after(0, func, args)

    def after_cancel(self, ident):
        self._root()._after_cancel(ident)

    def update(self):
        self._root()._update()

    update_idletasks = update

    def focus_set(self):
        pass

    focus = focus_force = lift = tkraise = lower = focus_set

    def winfo_width(self):
        return int(self._rect[2]) or int(self.cfg.get("width", 0) or 0)

    def winfo_height(self):
        return int(self._rect[3]) or int(self.cfg.get("height", 0) or 0)

    def winfo_screenwidth(self):
        return 360

    def winfo_screenheight(self):
        return 800

    def winfo_children(self):
        return list(self.children)

    def winfo_exists(self):
        return 1

    # --- taille demandée et dessin ---
    def _text(self):
        v = self.cfg.get("textvariable")
        return str(v.get()) if v is not None else str(self.cfg.get("text", ""))

    def _px(self):
        return _font_px(self.cfg.get("font", ("TkDefaultFont", 10)))

    def _req(self):
        return (20, 20)

    def _visible(self):
        return self._geom is not None

    def _paint(self, x, y, w, h):
        pass

    def _click(self, x, y):
        pass

    # --- conteneurs ---
    def _kids(self, mode):
        return [c for c in self.children if c._geom and c._geom[0] == mode]

    def _children_req(self):
        packs, grids = self._kids("pack"), self._kids("grid")
        w = h = 0.0
        if packs:
            tbw = tbh = lrw = lrh = 0.0
            for c in packs:
                o = c._geom[1]
                cw, ch = c._req()
                px, py = _pad(o)
                iw, ih = cw + 2 * px + 2 * (o.get("ipadx") or 0), ch + 2 * py + 2 * (o.get("ipady") or 0)
                if o.get("side", TOP) in (TOP, BOTTOM):
                    tbh += ih
                    tbw = max(tbw, iw)
                else:
                    lrw += iw
                    lrh = max(lrh, ih)
            w, h = max(tbw, lrw), tbh + lrh
        if grids:
            cols, rows = {}, {}
            for c in grids:
                o = c._geom[1]
                cw, ch = c._req()
                px, py = _pad(o)
                col, row = o.get("column", 0), o.get("row", 0)
                if (o.get("columnspan") or 1) == 1:
                    cols[col] = max(cols.get(col, 0), cw + 2 * px)
                if (o.get("rowspan") or 1) == 1:
                    rows[row] = max(rows.get(row, 0), ch + 2 * py)
            w, h = max(w, sum(cols.values())), max(h, sum(rows.values()))
        return (w, h)

    def _layout(self, x0, y0, w, h):
        cx0, cy0, cx1, cy1 = x0, y0, x0 + w, y0 + h
        packs = self._kids("pack")
        if packs:
            tb_extra = lr_extra = 0
            tb_exp = [c for c in packs if c._geom[1].get("expand") and c._geom[1].get("side", TOP) in (TOP, BOTTOM)]
            lr_exp = [c for c in packs if c._geom[1].get("expand") and c._geom[1].get("side", TOP) in (LEFT, RIGHT)]
            used_h = used_w = 0.0
            for c in packs:
                o = c._geom[1]
                cw, ch = c._req()
                px, py = _pad(o)
                if o.get("side", TOP) in (TOP, BOTTOM):
                    used_h += ch + 2 * py
                else:
                    used_w += cw + 2 * px
            if tb_exp and h > used_h:
                tb_extra = (h - used_h) / len(tb_exp)
            if lr_exp and w > used_w:
                lr_extra = (w - used_w) / len(lr_exp)
            for c in packs:
                o = c._geom[1]
                side = o.get("side", TOP)
                cw, ch = c._req()
                px, py = _pad(o)
                cw += 2 * (o.get("ipadx") or 0)
                ch += 2 * (o.get("ipady") or 0)
                iw, ih = cw + 2 * px, ch + 2 * py
                if side in (TOP, BOTTOM):
                    if c in tb_exp:
                        ih += tb_extra
                    pw, ph = cx1 - cx0, ih
                    pxx = cx0
                    if side == TOP:
                        pyy = cy0
                        cy0 += ph
                    else:
                        pyy = cy1 - ph
                        cy1 -= ph
                else:
                    if c in lr_exp:
                        iw += lr_extra
                    pw, ph = iw, cy1 - cy0
                    pyy = cy0
                    if side == LEFT:
                        pxx = cx0
                        cx0 += pw
                    else:
                        pxx = cx1 - pw
                        cx1 -= pw
                fill = o.get("fill", NONE)
                ww = pw - 2 * px if fill in (BOTH, X) else cw
                hh = ph - 2 * py if fill in (BOTH, Y) else ch
                if c in tb_exp or c in lr_exp:
                    if fill in (BOTH, X):
                        ww = pw - 2 * px
                    if fill in (BOTH, Y):
                        hh = ph - 2 * py
                a = o.get("anchor", CENTER)
                wx = pxx + px + ((pw - 2 * px - ww) if "e" in a and a != CENTER else 0 if "w" in a else (pw - 2 * px - ww) / 2)
                wy = pyy + py + ((ph - 2 * py - hh) if "s" in a and a != CENTER else 0 if "n" in a and a != CENTER else (ph - 2 * py - hh) / 2)
                c._rect = (wx, wy, max(ww, 1), max(hh, 1))
        grids = self._kids("grid")
        if grids:
            cols, rows = {}, {}
            for c in grids:
                o = c._geom[1]
                cw, ch = c._req()
                px, py = _pad(o)
                col, row = o.get("column", 0), o.get("row", 0)
                if (o.get("columnspan") or 1) == 1:
                    cols[col] = max(cols.get(col, 0), cw + 2 * px)
                if (o.get("rowspan") or 1) == 1:
                    rows[row] = max(rows.get(row, 0), ch + 2 * py)
            colw, roww = getattr(self, "_colw", {}), getattr(self, "_roww", {})
            extra_w, extra_h = w - sum(cols.values()), h - sum(rows.values())
            tw, th = sum(colw.get(k, 0) for k in cols), sum(roww.get(k, 0) for k in rows)
            xs, ys, acc = {}, {}, x0
            widths, heights = {}, {}
            for k in sorted(cols):
                widths[k] = cols[k] + (extra_w * colw.get(k, 0) / tw if tw and extra_w > 0 else 0)
                xs[k] = acc
                acc += widths[k]
            acc = y0
            for k in sorted(rows):
                heights[k] = rows[k] + (extra_h * roww.get(k, 0) / th if th and extra_h > 0 else 0)
                ys[k] = acc
                acc += heights[k]
            for c in grids:
                o = c._geom[1]
                cw, ch = c._req()
                px, py = _pad(o)
                col, row = o.get("column", 0), o.get("row", 0)
                span = o.get("columnspan") or 1
                cell_w = sum(widths.get(col + i, 0) for i in range(span))
                cell_h = sum(heights.get(row + i, 0) for i in range(o.get("rowspan") or 1))
                sticky = str(o.get("sticky", ""))
                ww = cell_w - 2 * px if "e" in sticky and "w" in sticky else cw
                hh = cell_h - 2 * py if "n" in sticky and "s" in sticky else ch
                wx = xs.get(col, x0) + px + ((cell_w - 2 * px - ww) if "e" in sticky and "w" not in sticky else 0 if "w" in sticky else (cell_w - 2 * px - ww) / 2)
                wy = ys.get(row, y0) + py + ((cell_h - 2 * py - hh) if "s" in sticky and "n" not in sticky else 0 if "n" in sticky else (cell_h - 2 * py - hh) / 2)
                c._rect = (wx, wy, max(ww, 1), max(hh, 1))
        for c in self._kids("place"):
            o = c._geom[1]
            cw, ch = c._req()
            ww = o.get("width") or cw
            hh = o.get("height") or ch
            px = x0 + (o.get("x") or 0) + (o.get("relx") or 0) * w
            py = y0 + (o.get("y") or 0) + (o.get("rely") or 0) * h
            a = o.get("anchor", NW)
            px -= ww if "e" in a and a != CENTER else ww / 2 if a in (CENTER, N, S) else 0
            py -= hh if "s" in a and a != CENTER else hh / 2 if a in (CENTER, E, W) else 0
            c._rect = (px, py, ww, hh)
        for c in self.children:
            if c._visible() and isinstance(c, Frame):
                c._layout(*c._rect)

    def _walk(self):
        for c in self.children:
            if c._visible():
                yield c
                for d in c._walk():
                    yield d

    def _paint_tree(self):
        if not self._visible():
            return
        self._paint(*self._rect)
        for c in self.children:
            c._paint_tree()


# ------------------------------------------------------------------ widgets
def _rect(x, y, w, h, fill, stroke="", sw=0):
    _g.send("rect", x, y, w, h, fill, stroke, sw)


def _label(x, y, s, color, size, anchor="center", bold=False):
    _g.send("text", x, y, str(s).replace("\t", "    "), color, size, anchor, "1" if bold else "0")


class Frame(Misc):
    _defaults = {}

    def _req(self):
        w, h = self._children_req()
        cw, ch = self.cfg.get("width") or 0, self.cfg.get("height") or 0
        return (cw or w, ch or h)

    def _paint(self, x, y, w, h):
        bg = self.cfg.get("bg")
        if bg:
            _rect(x, y, w, h, _g.color(bg))
        if self.cfg.get("relief") in (RAISED, SUNKEN, GROOVE, RIDGE, SOLID) or self.cfg.get("bd"):
            _rect(x, y, w, h, "", "#8a8a8a", 1)


LabelFrame = Frame
Toplevel_ = Frame


class Label(Misc):
    def _req(self):
        px = self._px()
        t = self._text()
        wc = self.cfg.get("width")
        wd = wc * px * 0.55 if wc else _text_w(t, px)
        n = len(str(t).split("\n"))
        return (wd + 2 * (self.cfg.get("padx", 1) or 1) + 4, (self.cfg.get("height") or n) * px * 1.3 + 2 * (self.cfg.get("pady", 1) or 1))

    def _paint(self, x, y, w, h):
        bg = self.cfg.get("bg")
        if bg:
            _rect(x, y, w, h, _g.color(bg))
        a = self.cfg.get("anchor", CENTER)
        ax = x + (w - 2 if "e" in a and a != CENTER else 2 if "w" in a else w / 2)
        ay = y + (h - 1 if "s" in a and a != CENTER else 1 if "n" in a and a != CENTER else h / 2)
        _label(ax, ay, self._text(), _g.color(self.cfg.get("fg", "black")), self._px(),
               a if a != CENTER else "center", _is_bold(self.cfg.get("font", "")))


class Button(Misc):
    def _req(self):
        px = self._px()
        t = self._text()
        wc = self.cfg.get("width")
        wd = wc * px * 0.55 if wc else _text_w(t, px)
        return (wd + 2 * (self.cfg.get("padx") or 10), (self.cfg.get("height") or 1) * px * 1.3 + 2 * (self.cfg.get("pady") or 5))

    def _paint(self, x, y, w, h):
        disabled = self.cfg.get("state") == DISABLED
        base = _g.color(self.cfg.get("bg", "#e1e1e1"))
        fill = "#bdbdbd" if self._pressed else base
        _rect(x, y, w, h, fill, "#8a8a8a", 1)
        _label(x + w / 2, y + h / 2, self._text(), "#a0a0a0" if disabled else _g.color(self.cfg.get("fg", "black")),
               self._px(), "center", _is_bold(self.cfg.get("font", "")))

    def invoke(self):
        cmd = self.cfg.get("command")
        if callable(cmd) and self.cfg.get("state") != DISABLED:
            self._root()._call(cmd)

    def flash(self):
        pass

    def _click(self, x, y):
        self.invoke()


class Entry(Misc):
    def __init__(self, master=None, cnf=None, **kw):
        Misc.__init__(self, master, cnf, **kw)
        self._val = ""

    def get(self):
        v = self.cfg.get("textvariable")
        return str(v.get()) if v is not None else self._val

    def _set(self, s):
        v = self.cfg.get("textvariable")
        if v is not None:
            v.set(s)
        self._val = s
        _touch()

    def insert(self, index, string):
        cur = self.get()
        i = len(cur) if index == END else int(index)
        self._set(cur[:i] + str(string) + cur[i:])

    def delete(self, first, last=None):
        cur = self.get()
        a = 0 if first in (0, "0") else (len(cur) if first == END else int(first))
        b = a + 1 if last is None else (len(cur) if last == END else int(last))
        self._set(cur[:a] + cur[b:])

    def icursor(self, *a):
        pass

    def select_range(self, *a):
        pass

    def _req(self):
        px = self._px()
        return ((self.cfg.get("width") or 20) * px * 0.55 + 10, px * 1.3 + 8)

    def _paint(self, x, y, w, h):
        _rect(x, y, w, h, _g.color(self.cfg.get("bg", "white")), "#7a7a7a", 1)
        t = self.get()
        if self.cfg.get("show"):
            t = str(self.cfg["show"]) * len(t)
        _label(x + 4, y + h / 2, t, _g.color(self.cfg.get("fg", "black")), self._px(), "w")

    def _click(self, x, y):
        if self.cfg.get("state") in (DISABLED, "readonly"):
            return
        r = _g.dialog("text", "Saisie", "", self.get())
        if r != _g.CANCEL:
            self._set(r)
            self._fire("<Return>", Event(widget=self))


class Checkbutton(Misc):
    def _on(self):
        v = self.cfg.get("variable")
        return v is not None and v.get() == self.cfg.get("onvalue", 1)

    def _req(self):
        px = self._px()
        return (_text_w(self._text(), px) + px + 14, px * 1.4 + 4)

    def _paint(self, x, y, w, h):
        s = 14
        by = y + (h - s) / 2
        _rect(x + 2, by, s, s, "white", "#555555", 1)
        if self._on():
            _g.send("line", x + 5, by + 7, x + 8, by + 11, "#1a73e8", 2)
            _g.send("line", x + 8, by + 11, x + 14, by + 3, "#1a73e8", 2)
        _label(x + s + 8, y + h / 2, self._text(), _g.color(self.cfg.get("fg", "black")), self._px(), "w")

    def _click(self, x, y):
        v = self.cfg.get("variable")
        if v is not None:
            v.set(self.cfg.get("offvalue", 0) if self._on() else self.cfg.get("onvalue", 1))
        cmd = self.cfg.get("command")
        if callable(cmd):
            self._root()._call(cmd)

    def invoke(self):
        self._click(0, 0)


class Radiobutton(Misc):
    def _on(self):
        v = self.cfg.get("variable")
        return v is not None and v.get() == self.cfg.get("value")

    def _req(self):
        px = self._px()
        return (_text_w(self._text(), px) + px + 14, px * 1.4 + 4)

    def _paint(self, x, y, w, h):
        s = 14
        by = y + (h - s) / 2
        _g.send("oval", x + 2, by, s, s, "white", "#555555", 1)
        if self._on():
            _g.send("oval", x + 5, by + 3, s - 6, s - 6, "#1a73e8", "", 0)
        _label(x + s + 8, y + h / 2, self._text(), _g.color(self.cfg.get("fg", "black")), self._px(), "w")

    def _click(self, x, y):
        v = self.cfg.get("variable")
        if v is not None:
            v.set(self.cfg.get("value"))
        cmd = self.cfg.get("command")
        if callable(cmd):
            self._root()._call(cmd)

    def invoke(self):
        self._click(0, 0)


class Canvas(Misc):
    def __init__(self, master=None, cnf=None, **kw):
        Misc.__init__(self, master, cnf, **kw)
        self._items = {}
        self._next = 1

    def _req(self):
        return (self.cfg.get("width") or 300, self.cfg.get("height") or 200)

    def _flat(self, args):
        out = []
        for a in args:
            if isinstance(a, (tuple, list)):
                out += self._flat(a)
            else:
                out.append(float(a))
        return out

    def _create(self, kind, args, kw):
        i = self._next
        self._next += 1
        self._items[i] = {"type": kind, "coords": self._flat(args), "opts": dict(kw)}
        _touch()
        return i

    def create_line(self, *a, **k):
        return self._create("line", a, k)

    def create_rectangle(self, *a, **k):
        return self._create("rect", a, k)

    def create_oval(self, *a, **k):
        return self._create("oval", a, k)

    def create_polygon(self, *a, **k):
        return self._create("poly", a, k)

    def create_text(self, *a, **k):
        return self._create("text", a, k)

    def _ids(self, tag):
        if tag == "all":
            return list(self._items)
        if isinstance(tag, int):
            return [tag] if tag in self._items else []
        return [i for i, it in self._items.items() if tag in str(it["opts"].get("tags", "")).split()]

    def delete(self, *tags):
        for t in tags:
            for i in self._ids(t):
                self._items.pop(i, None)
        _touch()

    def move(self, tag, dx, dy):
        for i in self._ids(tag):
            c = self._items[i]["coords"]
            for k in range(0, len(c) - 1, 2):
                c[k] += dx
                c[k + 1] += dy
        _touch()

    def coords(self, tag, *new):
        ids = self._ids(tag)
        if not ids:
            return []
        if new:
            self._items[ids[0]]["coords"] = self._flat(new)
            _touch()
        return list(self._items[ids[0]]["coords"])

    def itemconfigure(self, tag, **kw):
        for i in self._ids(tag):
            self._items[i]["opts"].update(kw)
        _touch()

    itemconfig = itemconfigure

    def find_all(self):
        return tuple(self._items)

    def _paint(self, x, y, w, h):
        _rect(x, y, w, h, _g.color(self.cfg.get("bg", "white")), "#7a7a7a" if self.cfg.get("bd") else "", 1)
        for it in self._items.values():
            c, o = it["coords"], it["opts"]
            t = it["type"]
            width = o.get("width", 1)
            if t == "line" and len(c) >= 4:
                col = _g.color(o.get("fill", "black"))
                for k in range(0, len(c) - 3, 2):
                    _g.send("line", x + c[k], y + c[k + 1], x + c[k + 2], y + c[k + 3], col, width)
            elif t in ("rect", "oval") and len(c) >= 4:
                x1, y1, x2, y2 = c[:4]
                _g.send(t if t == "oval" else "rect", x + min(x1, x2), y + min(y1, y2), abs(x2 - x1), abs(y2 - y1),
                        _g.color(o.get("fill", "")), _g.color(o.get("outline", "black")) if width else "", width)
            elif t == "poly" and len(c) >= 6:
                pts = []
                for k in range(0, len(c) - 1, 2):
                    pts += [x + c[k], y + c[k + 1]]
                _g.send("poly", _g.color(o.get("fill", "black")), _g.color(o.get("outline", "")), width, *pts)
            elif t == "text" and len(c) >= 2:
                f = o.get("font", ("TkDefaultFont", 10))
                _label(x + c[0], y + c[1], o.get("text", ""), _g.color(o.get("fill", "black")), _font_px(f),
                       o.get("anchor", CENTER), _is_bold(f))


class _Unsupported(Misc):
    def __init__(self, *a, **k):
        raise NotImplementedError("Le widget %s n'est pas pris en charge dans Python Plus." % type(self).__name__)


class Text(_Unsupported):
    pass


class Listbox(_Unsupported):
    pass


class Scrollbar(_Unsupported):
    pass


class Scale(_Unsupported):
    pass


class Spinbox(_Unsupported):
    pass


class Message(_Unsupported):
    pass


class OptionMenu(_Unsupported):
    pass


class PanedWindow(_Unsupported):
    pass


class Toplevel(_Unsupported):
    pass


class Menu:
    def __init__(self, *a, **k):
        pass

    def __getattr__(self, name):
        return lambda *a, **k: None


# ------------------------------------------------------------------ fenêtre principale
class Tk(Frame):
    def __init__(self, screenName=None, baseName=None, className="Tk", useTk=1):
        Misc.__init__(self, None)
        _roots.insert(0, self)
        self.cfg.setdefault("bg", "#f0f0f0")
        self._geometry = None
        self._quit = False
        self._timers = []
        self._timer_id = 0
        self._press = None
        self._size_sent = None
        self._rect = (0, 0, 0, 0)
        self._geom = ("root", {})

    # --- fenêtre ---
    def title(self, s=None):
        return ""

    def geometry(self, newGeometry=None):
        if newGeometry:
            import re
            m = re.match(r"(\d+)x(\d+)", str(newGeometry))
            if m:
                self._geometry = (int(m.group(1)), int(m.group(2)))
                _touch()
        return "%dx%d+0+0" % (self._size())

    def resizable(self, *a):
        pass

    minsize = maxsize = attributes = iconbitmap = iconphoto = wm_title = state = overrideredirect = resizable
    withdraw = deiconify = iconify = option_add = tk_setPalette = resizable

    def protocol(self, name, func=None):
        pass

    def quit(self):
        self._quit = True

    def destroy(self):
        self._quit = True

    def mainloop(self, n=0):
        _touch()
        while not self._quit:
            self._update()
            _time.sleep(0.01)

    # --- minuterie ---
    def _after(self, ms, func, args):
        self._timer_id += 1
        ident = "after#%d" % self._timer_id
        if func is not None:
            self._timers.append((_time.monotonic() + ms / 1000.0, ident, func, args))
        return ident

    def _after_cancel(self, ident):
        self._timers = [t for t in self._timers if t[1] != ident]

    def _call(self, fn, *a):
        try:
            fn(*a)
        except KeyboardInterrupt:
            raise
        except Exception:
            _tb.print_exc()
        _touch()

    # --- boucle ---
    def _size(self):
        if self._geometry:
            return self._geometry
        w, h = self._children_req()
        return (int(max(w, 300)), int(max(h, 100)))

    def _update(self):
        self._pump()
        if _dirty[0]:
            _dirty[0] = False
            self._redraw()

    def _redraw(self):
        W, H = self._size()
        if self._size_sent != (W, H):
            _g.send("size", W, H)
            self._size_sent = (W, H)
        _g.send("clear")
        _g.send("bg", _g.color(self.cfg.get("bg", "#f0f0f0")))
        self._rect = (0, 0, W, H)
        self._layout(0, 0, W, H)
        for c in self.children:
            c._paint_tree()
        _g.send("present")

    def _hit(self, x, y):
        found = None
        for w in self._walk():
            rx, ry, rw, rh = w._rect
            if rx <= x <= rx + rw and ry <= y <= ry + rh:
                found = w
        return found

    def _ev(self, w, x, y):
        rx, ry = (w._rect[0], w._rect[1]) if w is not None else (0, 0)
        return Event(widget=w, x=int(x - rx), y=int(y - ry), x_root=int(x), y_root=int(y))

    def _pump(self):
        while True:
            ev = _g.poll()
            if not ev:
                break
            p = ev.split("\t")
            if len(p) < 3:
                continue
            x, y = float(p[1]), float(p[2])
            if p[0] == "down":
                w = self._hit(x, y)
                self._press = w
                if w is not None:
                    w._pressed = True
                    w._fire("<Button-1>", self._ev(w, x, y))
                self._fire("<Button-1>", self._ev(w, x, y))
                _touch()
            elif p[0] == "move":
                w = self._press
                if w is not None:
                    w._fire("<B1-Motion>", self._ev(w, x, y))
                    w._fire("<Motion>", self._ev(w, x, y))
                self._fire("<B1-Motion>", self._ev(w, x, y))
            elif p[0] == "up":
                w = self._press
                self._press = None
                if w is not None:
                    w._pressed = False
                    w._fire("<ButtonRelease-1>", self._ev(w, x, y))
                    rx, ry, rw, rh = w._rect
                    if rx <= x <= rx + rw and ry <= y <= ry + rh:
                        self._call(w._click, x - rx, y - ry)
                self._fire("<ButtonRelease-1>", self._ev(w, x, y))
                _touch()
        now = _time.monotonic()
        for t in [t for t in self._timers if t[0] <= now]:
            if t in self._timers:
                self._timers.remove(t)
                self._call(t[2], *t[3])


Tcl = Tk


# ------------------------------------------------------------------ sous-modules
def _dlg(kind, title, message, initial=""):
    return _g.dialog(kind, title, message, initial)


messagebox = _types.ModuleType("tkinter.messagebox")
messagebox.showinfo = lambda title=None, message=None, **k: (_dlg("info", title or "", message or ""), "ok")[1]
messagebox.showwarning = messagebox.showerror = messagebox.showinfo
messagebox.askyesno = lambda title=None, message=None, **k: _dlg("yesno", title or "", message or "") == "yes"
messagebox.askokcancel = messagebox.askretrycancel = messagebox.askyesno
messagebox.askquestion = lambda title=None, message=None, **k: _dlg("yesno", title or "", message or "")
messagebox.askyesnocancel = lambda title=None, message=None, **k: True if _dlg("yesno", title or "", message or "") == "yes" else False
messagebox.INFO, messagebox.ERROR, messagebox.WARNING, messagebox.QUESTION = "info", "error", "warning", "question"


def _askstring(title=None, prompt=None, initialvalue=None, **k):
    r = _dlg("text", title or "", prompt or "", initialvalue or "")
    return None if r == _g.CANCEL else r


def _asknum(conv):
    def f(title=None, prompt=None, initialvalue=None, **k):
        r = _askstring(title, prompt, "" if initialvalue is None else str(initialvalue))
        try:
            return None if r is None else conv(r)
        except ValueError:
            return None
    return f


simpledialog = _types.ModuleType("tkinter.simpledialog")
simpledialog.askstring = _askstring
simpledialog.askinteger = _asknum(int)
simpledialog.askfloat = _asknum(float)


class Font:
    def __init__(self, root=None, font=None, family="Arial", size=10, weight="normal", slant="roman", **k):
        self.family, self.size, self.weight = family, size, weight

    def measure(self, text):
        return int(_text_w(text, _font_px(self)))

    def metrics(self, *a):
        return int(_font_px(self) * 1.3)


font = _types.ModuleType("tkinter.font")
font.Font = Font
font.BOLD, font.NORMAL = "bold", "normal"


class Style:
    def __init__(self, *a, **k):
        pass

    def __getattr__(self, name):
        return lambda *a, **k: None


ttk = _types.ModuleType("tkinter.ttk")
for _n, _c in (("Button", Button), ("Label", Label), ("Entry", Entry), ("Frame", Frame), ("Checkbutton", Checkbutton),
               ("Radiobutton", Radiobutton), ("LabelFrame", Frame), ("Style", Style)):
    setattr(ttk, _n, _c)
for _n in ("Combobox", "Notebook", "Progressbar", "Treeview", "Scrollbar", "Separator", "Scale", "Spinbox"):
    setattr(ttk, _n, type(_n, (_Unsupported,), {}))

filedialog = _types.ModuleType("tkinter.filedialog")
filedialog.askopenfilename = filedialog.asksaveasfilename = filedialog.askdirectory = lambda *a, **k: ""


def mainloop(n=0):
    if _roots:
        _roots[0].mainloop()


def install():
    me = _sys.modules[__name__]
    for name, mod in (("messagebox", messagebox), ("simpledialog", simpledialog), ("font", font), ("ttk", ttk),
                      ("filedialog", filedialog)):
        setattr(me, name, mod)
        _sys.modules["tkinter." + name] = mod
    _sys.modules["tkinter"] = me
    me.__version__ = "8.6"
    me.TkVersion = 8.6
