"""pygame pour Python Plus : sous-ensemble de l'interface, dessin sur l'écran Android.
Les touches de l'écran deviennent des clics de souris (pas de clavier)."""
import math
import sys
import time
import types

import ppgfx

# ---------------------------------------------------------------- constantes
NOEVENT = 0
QUIT = 256
KEYDOWN = 768
KEYUP = 769
MOUSEMOTION = 1024
MOUSEBUTTONDOWN = 1025
MOUSEBUTTONUP = 1026
USEREVENT = 32768
FULLSCREEN = 1
RESIZABLE = 16
DOUBLEBUF = 1073741824
SRCALPHA = 65536
K_BACKSPACE, K_TAB, K_RETURN, K_ESCAPE, K_SPACE = 8, 9, 13, 27, 32
K_UP, K_DOWN, K_RIGHT, K_LEFT = 1073741906, 1073741905, 1073741903, 1073741904
K_LSHIFT, K_RSHIFT, K_LCTRL, K_RCTRL = 1073742049, 1073742053, 1073742048, 1073742052
for _c in "abcdefghijklmnopqrstuvwxyz0123456789":
    globals()["K_" + _c] = ord(_c)


class error(Exception):
    pass


def _mod(_modname, /, **attrs):
    m = types.ModuleType(_modname)
    m.__dict__.update(attrs)
    return m


# ---------------------------------------------------------------- Rect
class Rect:
    def __init__(self, *a):
        if len(a) == 1:
            a = a[0]
        vals = list(a)
        if len(vals) == 2:
            (x, y), (w, h) = vals
        else:
            x, y, w, h = vals
        self.x, self.y, self.w, self.h = x, y, w, h

    def __iter__(self):
        return iter((self.x, self.y, self.w, self.h))

    def __len__(self):
        return 4

    def __getitem__(self, i):
        return (self.x, self.y, self.w, self.h)[i]

    def __eq__(self, o):
        try:
            return tuple(self) == tuple(Rect(o))
        except Exception:
            return False

    def __repr__(self):
        return "<rect(%s, %s, %s, %s)>" % (self.x, self.y, self.w, self.h)

    def copy(self):
        return Rect(self.x, self.y, self.w, self.h)

    width = property(lambda s: s.w, lambda s, v: setattr(s, "w", v))
    height = property(lambda s: s.h, lambda s, v: setattr(s, "h", v))
    left = property(lambda s: s.x, lambda s, v: setattr(s, "x", v))
    top = property(lambda s: s.y, lambda s, v: setattr(s, "y", v))
    right = property(lambda s: s.x + s.w, lambda s, v: setattr(s, "x", v - s.w))
    bottom = property(lambda s: s.y + s.h, lambda s, v: setattr(s, "y", v - s.h))
    centerx = property(lambda s: s.x + s.w / 2, lambda s, v: setattr(s, "x", v - s.w / 2))
    centery = property(lambda s: s.y + s.h / 2, lambda s, v: setattr(s, "y", v - s.h / 2))
    size = property(lambda s: (s.w, s.h), lambda s, v: (setattr(s, "w", v[0]), setattr(s, "h", v[1])))

    def _setpos(self, px, py):
        self.x, self.y = px, py

    center = property(lambda s: (s.centerx, s.centery),
                      lambda s, v: (setattr(s, "centerx", v[0]), setattr(s, "centery", v[1])))
    topleft = property(lambda s: (s.x, s.y), lambda s, v: s._setpos(v[0], v[1]))
    topright = property(lambda s: (s.right, s.y), lambda s, v: s._setpos(v[0] - s.w, v[1]))
    bottomleft = property(lambda s: (s.x, s.bottom), lambda s, v: s._setpos(v[0], v[1] - s.h))
    bottomright = property(lambda s: (s.right, s.bottom), lambda s, v: s._setpos(v[0] - s.w, v[1] - s.h))
    midtop = property(lambda s: (s.centerx, s.y), lambda s, v: s._setpos(v[0] - s.w / 2, v[1]))
    midbottom = property(lambda s: (s.centerx, s.bottom), lambda s, v: s._setpos(v[0] - s.w / 2, v[1] - s.h))
    midleft = property(lambda s: (s.x, s.centery), lambda s, v: s._setpos(v[0], v[1] - s.h / 2))
    midright = property(lambda s: (s.right, s.centery), lambda s, v: s._setpos(v[0] - s.w, v[1] - s.h / 2))

    def move(self, dx, dy):
        return Rect(self.x + dx, self.y + dy, self.w, self.h)

    def move_ip(self, dx, dy):
        self.x += dx
        self.y += dy

    def inflate(self, dx, dy):
        return Rect(self.x - dx / 2, self.y - dy / 2, self.w + dx, self.h + dy)

    def inflate_ip(self, dx, dy):
        self.x -= dx / 2
        self.y -= dy / 2
        self.w += dx
        self.h += dy

    def colliderect(self, o):
        o = Rect(o)
        return self.x < o.x + o.w and o.x < self.x + self.w and self.y < o.y + o.h and o.y < self.y + self.h

    def collidepoint(self, x, y=None):
        if y is None:
            x, y = x
        return self.x <= x < self.x + self.w and self.y <= y < self.y + self.h

    def contains(self, o):
        o = Rect(o)
        return o.x >= self.x and o.y >= self.y and o.x + o.w <= self.x + self.w and o.y + o.h <= self.y + self.h

    def clamp_ip(self, o):
        o = Rect(o)
        self.x = max(o.x, min(self.x, o.x + o.w - self.w))
        self.y = max(o.y, min(self.y, o.y + o.h - self.h))


# ---------------------------------------------------------------- Color
class Color(tuple):
    def __new__(cls, r, g=None, b=None, a=255):
        if g is None:
            h = ppgfx.color(r)
            r, g, b = int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16)
        return tuple.__new__(cls, (int(r), int(g), int(b), int(a)))

    r = property(lambda s: s[0])
    g = property(lambda s: s[1])
    b = property(lambda s: s[2])
    a = property(lambda s: s[3])


# ---------------------------------------------------------------- Surface
def _shift(cmd, dx, dy):
    op = cmd[0]
    if op == "line":
        return (op, cmd[1] + dx, cmd[2] + dy, cmd[3] + dx, cmd[4] + dy) + tuple(cmd[5:])
    if op in ("rect", "oval", "text"):
        return (op, cmd[1] + dx, cmd[2] + dy) + tuple(cmd[3:])
    if op == "poly":
        pts = list(cmd[4:])
        for i in range(0, len(pts) - 1, 2):
            pts[i] += dx
            pts[i + 1] += dy
        return tuple(cmd[:4]) + tuple(pts)
    return cmd


def _scale(cmd, sx, sy):
    op = cmd[0]
    k = (sx + sy) / 2
    if op == "line":
        return (op, cmd[1] * sx, cmd[2] * sy, cmd[3] * sx, cmd[4] * sy, cmd[5], cmd[6] * k)
    if op in ("rect", "oval"):
        return (op, cmd[1] * sx, cmd[2] * sy, cmd[3] * sx, cmd[4] * sy, cmd[5], cmd[6], cmd[7] * k)
    if op == "poly":
        pts = list(cmd[4:])
        for i in range(0, len(pts) - 1, 2):
            pts[i] *= sx
            pts[i + 1] *= sy
        return (op, cmd[1], cmd[2], cmd[3] * k) + tuple(pts)
    if op == "text":
        return (op, cmd[1] * sx, cmd[2] * sy, cmd[3], cmd[4], cmd[5] * sy) + tuple(cmd[6:])
    return cmd


class Surface:
    def __init__(self, size=(0, 0), flags=0, depth=0, display=False):
        self._w, self._h = int(size[0]), int(size[1])
        self._display = display
        self._cmds = []

    def _emit(self, *cmd):
        if self._display:
            ppgfx.send(*cmd)
        else:
            self._cmds.append(cmd)

    def fill(self, color, rect=None):
        c = ppgfx.color(color)
        if rect is None:
            if self._display:
                ppgfx.send("clear")
                ppgfx.send("bg", c)
            else:
                self._cmds = [("rect", 0, 0, self._w, self._h, c, "", 0)]
        else:
            r = Rect(rect)
            self._emit("rect", r.x, r.y, r.w, r.h, c, "", 0)
        return Rect(0, 0, self._w, self._h)

    def blit(self, source, dest=(0, 0), area=None, special_flags=0):
        if isinstance(dest, Rect):
            dx, dy = dest.x, dest.y
        else:
            dx, dy = dest[0], dest[1]
        for cmd in source._cmds:
            self._emit(*_shift(cmd, dx, dy))
        return Rect(dx, dy, source._w, source._h)

    def get_width(self):
        return self._w

    def get_height(self):
        return self._h

    def get_size(self):
        return (self._w, self._h)

    def get_rect(self, **kw):
        r = Rect(0, 0, self._w, self._h)
        for k, v in kw.items():
            setattr(r, k, v)
        return r

    def copy(self):
        s = Surface((self._w, self._h))
        s._cmds = list(self._cmds)
        return s

    def convert(self, *a):
        return self

    convert_alpha = convert

    def set_colorkey(self, *a):
        pass

    set_alpha = set_colorkey

    def get_at(self, pos):
        raise NotImplementedError("Surface.get_at n'est pas pris en charge dans Python Plus")


# ---------------------------------------------------------------- display
_display_surface = None
_frame_t = [0.0]


def _set_mode(size=(0, 0), flags=0, depth=0, display=0, vsync=0):
    global _display_surface
    w, h = int(size[0]) or 640, int(size[1]) or 480
    ppgfx.send("size", w, h)
    ppgfx.send("bg", "#000000")
    _display_surface = Surface((w, h), display=True)
    return _display_surface


def _flip():
    ppgfx.send("present")
    time.sleep(0.001)


display = _mod(
    "pygame.display",
    set_mode=_set_mode,
    set_caption=lambda *a, **k: None,
    get_caption=lambda: ("", ""),
    set_icon=lambda *a: None,
    flip=_flip,
    update=lambda *a: _flip(),
    get_surface=lambda: _display_surface,
    get_init=lambda: _display_surface is not None,
    init=lambda: None,
    quit=lambda: None,
    toggle_fullscreen=lambda: 0,
    get_window_size=lambda: _display_surface.get_size() if _display_surface else (0, 0),
)


# ---------------------------------------------------------------- draw
def _c(color):
    return ppgfx.color(color)


def _d_rect(surface, color, rect, width=0, border_radius=0, **kw):
    r = Rect(rect)
    if width == 0:
        surface._emit("rect", r.x, r.y, r.w, r.h, _c(color), "", 0)
    else:
        surface._emit("rect", r.x, r.y, r.w, r.h, "", _c(color), width)
    return r


def _d_circle(surface, color, center, radius, width=0, **kw):
    cx, cy = center[0], center[1]
    if width == 0:
        surface._emit("oval", cx - radius, cy - radius, 2 * radius, 2 * radius, _c(color), "", 0)
    else:
        surface._emit("oval", cx - radius, cy - radius, 2 * radius, 2 * radius, "", _c(color), width)
    return Rect(cx - radius, cy - radius, 2 * radius, 2 * radius)


def _d_ellipse(surface, color, rect, width=0):
    r = Rect(rect)
    if width == 0:
        surface._emit("oval", r.x, r.y, r.w, r.h, _c(color), "", 0)
    else:
        surface._emit("oval", r.x, r.y, r.w, r.h, "", _c(color), width)
    return r


def _d_line(surface, color, start, end, width=1):
    surface._emit("line", start[0], start[1], end[0], end[1], _c(color), width)
    return Rect(min(start[0], end[0]), min(start[1], end[1]), abs(end[0] - start[0]), abs(end[1] - start[1]))


def _d_lines(surface, color, closed, points, width=1):
    pts = [tuple(p) for p in points]
    if closed and pts:
        pts.append(pts[0])
    for a, b in zip(pts, pts[1:]):
        _d_line(surface, color, a, b, width)


def _d_polygon(surface, color, points, width=0):
    flat = []
    for p in points:
        flat += [p[0], p[1]]
    if width == 0:
        surface._emit("poly", _c(color), "", 0, *flat)
    else:
        surface._emit("poly", "", _c(color), width, *flat)


def _d_arc(surface, color, rect, start_angle, stop_angle, width=1):
    r = Rect(rect)
    cx, cy, rx, ry = r.centerx, r.centery, r.w / 2, r.h / 2
    n = 24
    if stop_angle < start_angle:
        stop_angle += 2 * math.pi
    pts = []
    for i in range(n + 1):
        a = start_angle + (stop_angle - start_angle) * i / n
        pts.append((cx + rx * math.cos(a), cy - ry * math.sin(a)))
    for a, b in zip(pts, pts[1:]):
        _d_line(surface, color, a, b, max(1, width))


draw = _mod("pygame.draw", rect=_d_rect, circle=_d_circle, ellipse=_d_ellipse, line=_d_line,
            lines=_d_lines, aaline=_d_line, aalines=_d_lines, polygon=_d_polygon, arc=_d_arc)


# ---------------------------------------------------------------- événements
class Event:
    def __init__(self, type, dict=None, **kw):
        self.type = type
        if dict:
            self.__dict__.update(dict)
        self.__dict__.update(kw)

    def __repr__(self):
        return "<Event(%s %s)>" % (self.type, {k: v for k, v in self.__dict__.items() if k != "type"})


_queue = []
_mouse = {"pos": (0, 0), "down": False}


def _pump():
    while True:
        ev = ppgfx.poll()
        if not ev:
            break
        p = ev.split("\t")
        if len(p) < 3:
            continue
        pos = (int(float(p[1])), int(float(p[2])))
        rel = (pos[0] - _mouse["pos"][0], pos[1] - _mouse["pos"][1])
        _mouse["pos"] = pos
        if p[0] == "down":
            _mouse["down"] = True
            _queue.append(Event(MOUSEBUTTONDOWN, pos=pos, button=1))
        elif p[0] == "move":
            _queue.append(Event(MOUSEMOTION, pos=pos, rel=rel, buttons=(1 if _mouse["down"] else 0, 0, 0)))
        elif p[0] == "up":
            _mouse["down"] = False
            _queue.append(Event(MOUSEBUTTONUP, pos=pos, button=1))


def _ev_get(eventtype=None, *a, **k):
    _pump()
    out = list(_queue)
    _queue.clear()
    if eventtype is not None:
        wanted = eventtype if isinstance(eventtype, (list, tuple)) else [eventtype]
        out = [e for e in out if e.type in wanted]
    return out


def _ev_poll():
    _pump()
    return _queue.pop(0) if _queue else Event(NOEVENT)


def _ev_wait(timeout=0):
    while True:
        _pump()
        if _queue:
            return _queue.pop(0)
        time.sleep(0.01)


event = _mod("pygame.event", get=_ev_get, poll=_ev_poll, wait=_ev_wait, pump=_pump,
             clear=lambda *a: (_pump(), _queue.clear()) and None, post=lambda e: _queue.append(e),
             Event=Event, EventType=Event, set_allowed=lambda *a: None, set_blocked=lambda *a: None,
             peek=lambda *a: bool((_pump(), _queue)[1]))


class _NoKeys:
    def __getitem__(self, k):
        return False


key = _mod("pygame.key", get_pressed=lambda: _NoKeys(), set_repeat=lambda *a: None,
           name=lambda k: chr(k) if 32 <= k < 127 else "", get_mods=lambda: 0)

mouse = _mod("pygame.mouse", get_pos=lambda: (_pump(), _mouse["pos"])[1],
             get_pressed=lambda *a: (_pump(), (_mouse["down"], False, False))[1],
             set_visible=lambda *a: True, get_rel=lambda: (0, 0))


# ---------------------------------------------------------------- temps
class Clock:
    def __init__(self):
        self._last = time.monotonic()
        self._dt = 0
        self._fps = 0.0

    def tick(self, framerate=0):
        now = time.monotonic()
        if framerate:
            wait = 1.0 / framerate - (now - self._last)
            if wait > 0:
                time.sleep(wait)
                now = time.monotonic()
        dt = now - self._last
        self._last = now
        self._dt = int(dt * 1000)
        if dt > 0:
            self._fps = 1.0 / dt if not self._fps else 0.9 * self._fps + 0.1 / dt
        return self._dt

    tick_busy_loop = tick

    def get_time(self):
        return self._dt

    def get_fps(self):
        return self._fps


_t0 = time.monotonic()
time_mod = _mod(
    "pygame.time", Clock=Clock,
    get_ticks=lambda: int((time.monotonic() - _t0) * 1000),
    delay=lambda ms: time.sleep(ms / 1000.0) or ms,
    wait=lambda ms: time.sleep(ms / 1000.0) or ms,
    set_timer=lambda *a, **k: None,
)


# ---------------------------------------------------------------- texte
class Font:
    def __init__(self, name=None, size=20, bold=False, italic=False):
        self.size_px = float(size)
        self.bold = bold

    def _px(self):
        return self.size_px * 0.7

    def size(self, text):
        return (int(len(text) * self._px() * 0.55), int(self._px() * 1.2))

    def get_height(self):
        return int(self._px() * 1.2)

    get_linesize = get_height

    def render(self, text, antialias=True, color=(255, 255, 255), background=None):
        w, h = self.size(str(text))
        s = Surface((w, h))
        if background is not None:
            s._cmds.append(("rect", 0, 0, w, h, ppgfx.color(background), "", 0))
        s._cmds.append(("text", 0, 0, str(text).replace("\t", "    "), ppgfx.color(color),
                        self._px(), "nw", "1" if self.bold else "0"))
        return s

    def set_bold(self, b):
        self.bold = b

    def set_italic(self, b):
        pass


font = _mod("pygame.font", init=lambda: None, quit=lambda: None, get_init=lambda: True,
            Font=Font, SysFont=lambda name, size, bold=False, italic=False: Font(name, size, bold, italic),
            get_default_font=lambda: "default")


# ---------------------------------------------------------------- son (muet)
class Sound:
    def __init__(self, *a, **k):
        pass

    def play(self, *a, **k):
        return None

    stop = fadeout = set_volume = play


music = _mod("pygame.mixer.music", load=lambda *a: None, play=lambda *a, **k: None, stop=lambda: None,
             pause=lambda: None, unpause=lambda: None, set_volume=lambda v: None,
             get_busy=lambda: False, fadeout=lambda ms: None)
mixer = _mod("pygame.mixer", init=lambda *a, **k: None, quit=lambda: None, get_init=lambda: None,
             pre_init=lambda *a, **k: None, Sound=Sound, music=music, set_num_channels=lambda n: None)


# ---------------------------------------------------------------- images, transformations
def _image_load(*a, **k):
    raise error("Le chargement d'images n'est pas pris en charge dans Python Plus (dessinez avec pygame.draw).")


image = _mod("pygame.image", load=_image_load)


def _t_scale(surface, size, dest_surface=None):
    sx = size[0] / surface._w if surface._w else 1
    sy = size[1] / surface._h if surface._h else 1
    s = Surface(size)
    s._cmds = [_scale(c, sx, sy) for c in surface._cmds]
    return s


def _t_unsupported(name):
    def f(*a, **k):
        raise NotImplementedError("pygame.transform.%s n'est pas pris en charge dans Python Plus" % name)
    return f


transform = _mod("pygame.transform", scale=_t_scale, smoothscale=_t_scale,
                 rotate=_t_unsupported("rotate"), flip=_t_unsupported("flip"),
                 rotozoom=_t_unsupported("rotozoom"))


# ---------------------------------------------------------------- vecteurs
class Vector2:
    __slots__ = ("x", "y")

    def __init__(self, x=0, y=None):
        if y is None:
            if isinstance(x, (tuple, list, Vector2)):
                x, y = x[0], x[1]
            else:
                y = x
        self.x = float(x)
        self.y = float(y)

    def __getitem__(self, i):
        return (self.x, self.y)[i]

    def __iter__(self):
        return iter((self.x, self.y))

    def __len__(self):
        return 2

    def __repr__(self):
        return "<Vector2(%s, %s)>" % (self.x, self.y)

    def __eq__(self, o):
        try:
            return self.x == o[0] and self.y == o[1]
        except Exception:
            return False

    def __add__(self, o):
        return Vector2(self.x + o[0], self.y + o[1])

    __radd__ = __add__

    def __sub__(self, o):
        return Vector2(self.x - o[0], self.y - o[1])

    def __rsub__(self, o):
        return Vector2(o[0] - self.x, o[1] - self.y)

    def __mul__(self, o):
        if isinstance(o, (int, float)):
            return Vector2(self.x * o, self.y * o)
        return self.x * o[0] + self.y * o[1]

    def __rmul__(self, o):
        return self.__mul__(o)

    def __truediv__(self, k):
        return Vector2(self.x / k, self.y / k)

    def __neg__(self):
        return Vector2(-self.x, -self.y)

    def length(self):
        return math.hypot(self.x, self.y)

    magnitude = length

    def length_squared(self):
        return self.x * self.x + self.y * self.y

    def normalize(self):
        n = self.length()
        return Vector2(self.x / n, self.y / n) if n else Vector2(0, 0)

    def normalize_ip(self):
        v = self.normalize()
        self.x, self.y = v.x, v.y

    def distance_to(self, o):
        return math.hypot(self.x - o[0], self.y - o[1])

    def dot(self, o):
        return self.x * o[0] + self.y * o[1]

    def copy(self):
        return Vector2(self.x, self.y)

    def rotate(self, deg):
        a = math.radians(deg)
        return Vector2(self.x * math.cos(a) - self.y * math.sin(a), self.x * math.sin(a) + self.y * math.cos(a))

    def lerp(self, o, t):
        return Vector2(self.x + (o[0] - self.x) * t, self.y + (o[1] - self.y) * t)


math_mod = _mod("pygame.math", Vector2=Vector2)


# ---------------------------------------------------------------- sprites
class Sprite:
    def __init__(self, *groups):
        self._groups = []
        self.add(*groups)

    def add(self, *groups):
        for g in groups:
            g.add(self)

    def remove(self, *groups):
        for g in groups:
            g.remove(self)

    def kill(self):
        for g in list(self._groups):
            g.remove(self)

    def alive(self):
        return bool(self._groups)

    def groups(self):
        return list(self._groups)

    def update(self, *a, **k):
        pass


class Group:
    def __init__(self, *sprites):
        self._sprites = []
        self.add(*sprites)

    def add(self, *sprites):
        for s in sprites:
            if s not in self._sprites:
                self._sprites.append(s)
                if hasattr(s, "_groups"):
                    s._groups.append(self)

    def remove(self, *sprites):
        for s in sprites:
            if s in self._sprites:
                self._sprites.remove(s)
                if hasattr(s, "_groups") and self in s._groups:
                    s._groups.remove(self)

    def sprites(self):
        return list(self._sprites)

    def update(self, *a, **k):
        for s in list(self._sprites):
            s.update(*a, **k)

    def draw(self, surface):
        for s in self._sprites:
            surface.blit(s.image, s.rect)

    def empty(self):
        for s in list(self._sprites):
            self.remove(s)

    def has(self, s):
        return s in self._sprites

    def __iter__(self):
        return iter(list(self._sprites))

    def __len__(self):
        return len(self._sprites)

    def __contains__(self, s):
        return s in self._sprites


def _collide_rect(a, b):
    return a.rect.colliderect(b.rect)


def _spritecollide(sprite, group, dokill, collided=None):
    f = collided or _collide_rect
    hits = [s for s in group.sprites() if f(sprite, s)]
    if dokill:
        for s in hits:
            s.kill()
    return hits


sprite = _mod("pygame.sprite", Sprite=Sprite, Group=Group, GroupSingle=Group, spritecollide=_spritecollide,
              collide_rect=_collide_rect)


# ---------------------------------------------------------------- module pygame
def _init():
    return (6, 0)


_consts = {k: v for k, v in list(globals().items()) if (k.isupper() or k.startswith("K_")) and not k.startswith("_")}
locals_mod = _mod("pygame.locals", **_consts)

pygame = _mod(
    "pygame", init=_init, quit=lambda: None, get_init=lambda: True, error=error,
    Rect=Rect, Surface=Surface, Color=Color, Vector2=Vector2, display=display, draw=draw,
    event=event, font=font, key=key, mouse=mouse, time=time_mod, mixer=mixer, math=math_mod,
    transform=transform, image=image, sprite=sprite, locals=locals_mod, Font=Font,
    version=_mod("pygame.version", ver="2.5.0", vernum=(2, 5, 0)), __version__="2.5.0",
    **_consts
)


def install():
    sys.modules["pygame"] = pygame
    for name in ("display", "draw", "event", "font", "key", "mouse", "mixer", "math", "transform",
                 "image", "sprite", "locals", "time"):
        sys.modules["pygame." + name] = getattr(pygame, name)
    sys.modules["pygame.mixer.music"] = music
    sys.modules["pygame.version"] = pygame.version
