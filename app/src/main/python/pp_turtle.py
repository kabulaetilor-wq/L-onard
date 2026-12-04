"""turtle pour Python Plus : même interface que le module standard, dessin sur l'écran Android."""
import math
import time

import ppgfx

_screen = None
_default = None


class Terminator(Exception):
    pass


class _Screen:
    def __init__(self):
        self.w, self.h = 800, 600
        self.bg = "#ffffff"
        self.turtles = []
        self.tracing = True
        self.delay_ms = 10
        self.started = False
        self.quit = False
        self.clicks = []
        self.timers = []
        self.colormode_ = 1.0

    # --- état de l'écran ---
    def ensure(self):
        if not self.started:
            self.started = True
            ppgfx.send("size", self.w, self.h)
            ppgfx.send("bg", self.bg)
            self.refresh()

    def X(self, x):
        return self.w / 2 + x

    def Y(self, y):
        return self.h / 2 - y

    def refresh(self):
        ppgfx.send("ovclear")
        for t in self.turtles:
            t._draw_overlay()
        ppgfx.send("present")

    def line(self, x0, y0, x1, y1, color, width):
        ppgfx.send("line", self.X(x0), self.Y(y0), self.X(x1), self.Y(y1), color, width)

    def pump(self):
        while True:
            ev = ppgfx.poll()
            if not ev:
                break
            p = ev.split("\t")
            if p[0] == "down" and len(p) >= 3:
                x, y = float(p[1]) - self.w / 2, self.h / 2 - float(p[2])
                for fn in list(self.clicks):
                    try:
                        fn(x, y)
                    except Exception:
                        import traceback
                        traceback.print_exc()
        now = time.monotonic()
        for tm in list(self.timers):
            if tm[0] <= now:
                self.timers.remove(tm)
                tm[1]()

    # --- API de l'écran ---
    def bgcolor(self, *c):
        if not c:
            return self.bg
        self.bg = _col(c if len(c) > 1 else c[0])
        if self.started:
            ppgfx.send("bg", self.bg)
            ppgfx.send("present")

    def title(self, t):
        pass

    def setup(self, width=0.5, height=0.75, startx=None, starty=None):
        self.w = int(width) if width > 1 else 800
        self.h = int(height) if height > 1 else 600
        if self.started:
            ppgfx.send("size", self.w, self.h)

    def screensize(self, canvwidth=None, canvheight=None, bg=None):
        if bg is not None:
            self.bgcolor(bg)
        return (self.w, self.h)

    def window_width(self):
        return self.w

    def window_height(self):
        return self.h

    def tracer(self, n=None, delay=None):
        if n is None:
            return 1 if self.tracing else 0
        self.tracing = n != 0
        if delay is not None:
            self.delay_ms = delay
        if self.tracing:
            self.refresh()

    def delay(self, d=None):
        if d is None:
            return self.delay_ms
        self.delay_ms = d

    def update(self):
        self.ensure()
        self.refresh()

    def colormode(self, cmode=None):
        if cmode is None:
            return self.colormode_
        self.colormode_ = float(cmode)

    def mode(self, m=None):
        return "standard"

    def listen(self, *a, **k):
        pass

    def onkey(self, *a, **k):
        pass

    onkeypress = onkeyrelease = onkey

    def onclick(self, fun, btn=1, add=None):
        if fun is not None:
            self.clicks.append(fun)

    onscreenclick = onclick

    def ontimer(self, fun, t=0):
        self.timers.append((time.monotonic() + t / 1000.0, fun))

    def mainloop(self):
        self.ensure()
        self.refresh()
        while not self.quit:
            self.pump()
            time.sleep(0.02)

    done = mainloop

    def exitonclick(self):
        self.ensure()
        got = []
        self.onclick(lambda x, y: got.append(1))
        while not got and not self.quit:
            self.pump()
            time.sleep(0.02)

    def bye(self):
        self.quit = True

    def clearscreen(self):
        ppgfx.send("clear")
        for t in self.turtles:
            t._reset_state()
        self.refresh()

    clear = reset = clearscreen

    def textinput(self, title, prompt):
        r = ppgfx.dialog("text", title, prompt, "")
        return None if r == ppgfx.CANCEL else r

    def numinput(self, title, prompt, default=None, minval=None, maxval=None):
        r = ppgfx.dialog("text", title, prompt, "" if default is None else str(default))
        if r == ppgfx.CANCEL:
            return None
        try:
            v = float(r)
        except ValueError:
            return None
        if (minval is not None and v < minval) or (maxval is not None and v > maxval):
            return None
        return v

    def register_shape(self, *a, **k):
        pass

    addshape = register_shape

    def getcanvas(self):
        return self

    def getshapes(self):
        return ["arrow", "circle", "classic", "square", "triangle", "turtle"]


def _col(c):
    s = _get_screen()
    if isinstance(c, (tuple, list)) and s.colormode_ == 255:
        return ppgfx.color([int(v) for v in c])
    return ppgfx.color(c)


def _get_screen():
    global _screen
    if _screen is None:
        _screen = _Screen()
    return _screen


def Screen():
    return _get_screen()


TurtleScreen = _Screen


class Turtle:
    def __init__(self, shape="classic", undobuffersize=1000, visible=True):
        self.screen = _get_screen()
        self.screen.turtles.append(self)
        self._shape = shape
        self._visible = visible
        self._reset_state()

    def _reset_state(self):
        self.x = 0.0
        self.y = 0.0
        self._heading = 0.0
        self._down = True
        self._pencolor = "#000000"
        self._fillcolor = "#000000"
        self._pensize = 1
        self._speed = 3
        self._filling = False
        self._fill_pts = []
        self._fill_segs = []
        self._ov_line = None

    # ----- dessin -----
    def _draw_overlay(self):
        if not self._visible:
            return
        s = self.screen
        if self._ov_line is not None:
            x0, y0, x1, y1 = self._ov_line
            ppgfx.send("ovline", s.X(x0), s.Y(y0), s.X(x1), s.Y(y1), self._pencolor, self._pensize)
        a = math.radians(self._heading)
        ca, sa = math.cos(a), math.sin(a)
        if self._shape == "circle":
            pts = [(8 * math.cos(2 * math.pi * k / 16), 8 * math.sin(2 * math.pi * k / 16)) for k in range(16)]
        elif self._shape == "square":
            pts = [(8, 8), (-8, 8), (-8, -8), (8, -8)]
        elif self._shape == "triangle":
            pts = [(10, 0), (-8, 7), (-8, -7)]
        else:
            pts = [(14, 0), (-8, 7), (-4, 0), (-8, -7)]
        flat = []
        for px, py in pts:
            rx = self.x + px * ca - py * sa
            ry = self.y + px * sa + py * ca
            flat += [s.X(rx), s.Y(ry)]
        ppgfx.send("ovpoly", self._fillcolor, self._pencolor, 1, *flat)

    def _goto(self, nx, ny):
        s = self.screen
        s.ensure()
        x0, y0 = self.x, self.y
        dist = math.hypot(nx - x0, ny - y0)
        if s.tracing and self._speed > 0 and dist > 0:
            n = max(1, int(dist / (self._speed * 4.0)))
            for i in range(1, n):
                t = i / n
                self.x, self.y = x0 + (nx - x0) * t, y0 + (ny - y0) * t
                self._ov_line = (x0, y0, self.x, self.y) if self._down else None
                s.refresh()
                time.sleep(max(0.004, s.delay_ms / 1000.0))
        self.x, self.y = nx, ny
        self._ov_line = None
        if self._down and dist > 0:
            s.line(x0, y0, nx, ny, self._pencolor, self._pensize)
            if self._filling:
                self._fill_segs.append((x0, y0, nx, ny, self._pencolor, self._pensize))
        if self._filling:
            self._fill_pts.append((nx, ny))
        if s.tracing:
            s.refresh()

    def _turn(self, angle):
        s = self.screen
        s.ensure()
        if s.tracing and self._speed > 0 and abs(angle) > 1:
            n = max(1, int(abs(angle) / (self._speed * 6.0)))
            for _ in range(n):
                self._heading += angle / n
                s.refresh()
                time.sleep(max(0.004, s.delay_ms / 1000.0))
        else:
            self._heading += angle
        self._heading %= 360.0
        if s.tracing:
            s.refresh()

    # ----- mouvements -----
    def forward(self, distance):
        a = math.radians(self._heading)
        self._goto(self.x + distance * math.cos(a), self.y + distance * math.sin(a))

    def backward(self, distance):
        self.forward(-distance)

    def right(self, angle):
        self._turn(-angle)

    def left(self, angle):
        self._turn(angle)

    def goto(self, x, y=None):
        if y is None:
            x, y = x
        self._goto(float(x), float(y))

    def setx(self, x):
        self._goto(float(x), self.y)

    def sety(self, y):
        self._goto(self.x, float(y))

    def setheading(self, to_angle):
        self._turn((to_angle - self._heading + 180) % 360 - 180)

    def home(self):
        self._goto(0.0, 0.0)
        self.setheading(0)

    def circle(self, radius, extent=None, steps=None):
        if extent is None:
            extent = 360
        frac = abs(extent) / 360.0
        if steps is None:
            steps = 1 + int(min(11 + abs(radius) / 6.0, 59.0) * frac)
        w = float(extent) / steps
        w2 = 0.5 * w
        length = 2.0 * radius * math.sin(math.radians(w2))
        if radius < 0:
            length, w, w2 = -length, -w, -w2
        tr = self.screen.tracing
        self.screen.tracing = False
        try:
            self.left(w2)
            for _ in range(steps):
                self.forward(length)
                self.left(w)
            self.left(-w2)
        finally:
            self.screen.tracing = tr
        if tr:
            self.screen.refresh()

    def dot(self, size=None, *color):
        s = self.screen
        s.ensure()
        if size is None:
            size = max(self._pensize + 4, self._pensize * 2)
        c = _col(color if len(color) > 1 else color[0]) if color else self._pencolor
        ppgfx.send("oval", s.X(self.x) - size / 2, s.Y(self.y) - size / 2, size, size, c, "", 0)
        if s.tracing:
            s.refresh()

    def stamp(self):
        s = self.screen
        s.ensure()
        keep = self._ov_line
        self._ov_line = None
        # un tampon = copie permanente de la forme du curseur
        a = math.radians(self._heading)
        ca, sa = math.cos(a), math.sin(a)
        flat = []
        for px, py in [(14, 0), (-8, 7), (-4, 0), (-8, -7)]:
            flat += [s.X(self.x + px * ca - py * sa), s.Y(self.y + px * sa + py * ca)]
        ppgfx.send("poly", self._fillcolor, self._pencolor, 1, *flat)
        self._ov_line = keep
        return 0

    def clearstamps(self, n=None):
        pass

    def write(self, arg, move=False, align="left", font=("Arial", 8, "normal")):
        s = self.screen
        s.ensure()
        size = font[1] if len(font) > 1 else 8
        bold = "1" if len(font) > 2 and "bold" in str(font[2]) else "0"
        anchor = {"left": "sw", "center": "s", "right": "se"}.get(align, "sw")
        text = str(arg)
        ppgfx.send("text", s.X(self.x), s.Y(self.y), text.replace("\t", "    "),
                   self._pencolor, size * 1.4, anchor, bold)
        if move:
            self.x += len(text) * size * 0.8
        if s.tracing:
            s.refresh()

    # ----- crayon -----
    def penup(self):
        self._down = False

    def pendown(self):
        self._down = True

    def isdown(self):
        return self._down

    def pensize(self, width=None):
        if width is None:
            return self._pensize
        self._pensize = width

    def pencolor(self, *c):
        if not c:
            return self._pencolor
        self._pencolor = _col(c if len(c) > 1 else c[0])

    def fillcolor(self, *c):
        if not c:
            return self._fillcolor
        self._fillcolor = _col(c if len(c) > 1 else c[0])

    def color(self, *c):
        if not c:
            return (self._pencolor, self._fillcolor)
        if len(c) == 1:
            self.pencolor(c[0])
            self.fillcolor(c[0])
        elif len(c) == 2:
            self.pencolor(c[0])
            self.fillcolor(c[1])
        else:
            self.pencolor(c)
            self.fillcolor(c)

    def speed(self, speed=None):
        names = {"fastest": 0, "fast": 10, "normal": 6, "slow": 3, "slowest": 1}
        if speed is None:
            return self._speed
        if isinstance(speed, str):
            speed = names.get(speed, 3)
        self._speed = max(0, min(10, int(speed)))

    def hideturtle(self):
        self._visible = False
        if self.screen.started:
            self.screen.refresh()

    def showturtle(self):
        self._visible = True
        if self.screen.started:
            self.screen.refresh()

    def isvisible(self):
        return self._visible

    def shape(self, name=None):
        if name is None:
            return self._shape
        self._shape = name

    def shapesize(self, *a, **k):
        pass

    turtlesize = shapesize

    def begin_fill(self):
        self._filling = True
        self._fill_pts = [(self.x, self.y)]
        self._fill_segs = []

    def end_fill(self):
        if not self._filling:
            return
        self._filling = False
        s = self.screen
        if len(self._fill_pts) >= 3:
            flat = []
            for px, py in self._fill_pts:
                flat += [s.X(px), s.Y(py)]
            ppgfx.send("poly", self._fillcolor, "", 0, *flat)
            for seg in self._fill_segs:
                s.line(*seg)
        self._fill_pts = []
        self._fill_segs = []
        if s.tracing:
            s.refresh()

    def filling(self):
        return self._filling

    def undo(self):
        pass

    def setundobuffer(self, size):
        pass

    def clear(self):
        self.screen.ensure()
        ppgfx.send("clear")
        self.screen.refresh()

    def reset(self):
        self._reset_state()
        self.clear()

    # ----- informations -----
    def position(self):
        return (self.x, self.y)

    pos = position

    def xcor(self):
        return self.x

    def ycor(self):
        return self.y

    def heading(self):
        return self._heading

    def distance(self, x, y=None):
        if y is None:
            if hasattr(x, "position"):
                x, y = x.position()
            else:
                x, y = x
        return math.hypot(x - self.x, y - self.y)

    def towards(self, x, y=None):
        if y is None:
            if hasattr(x, "position"):
                x, y = x.position()
            else:
                x, y = x
        return math.degrees(math.atan2(y - self.y, x - self.x)) % 360

    def degrees(self, fullcircle=360.0):
        pass

    def radians(self):
        pass

    def getscreen(self):
        return self.screen

    def onclick(self, fun, btn=1, add=None):
        self.screen.onclick(lambda x, y: fun(x, y))

    def onrelease(self, *a, **k):
        pass

    def ondrag(self, *a, **k):
        pass

    fd = forward
    bk = back = backward
    rt = right
    lt = left
    setpos = setposition = goto
    seth = setheading
    pu = up = penup
    pd = down = pendown
    width = pensize
    ht = hideturtle
    st = showturtle


Pen = RawTurtle = Turtle


def _t():
    global _default
    if _default is None:
        _default = Turtle()
    return _default


def _wrap_turtle(name):
    def f(*a, **k):
        return getattr(_t(), name)(*a, **k)
    f.__name__ = name
    return f


for _n in ("forward fd backward bk back right rt left lt goto setpos setposition setx sety "
           "setheading seth home penup pu up pendown pd down isdown pensize width pencolor "
           "fillcolor color speed hideturtle ht showturtle st isvisible begin_fill end_fill "
           "circle dot write clear reset position pos xcor ycor heading distance towards "
           "shape shapesize turtlesize stamp clearstamps filling undo setundobuffer degrees "
           "radians onclick onrelease ondrag").split():
    globals()[_n] = _wrap_turtle(_n)


def _wrap_screen(name):
    def f(*a, **k):
        return getattr(_get_screen(), name)(*a, **k)
    f.__name__ = name
    return f


for _n in ("bgcolor title setup screensize window_width window_height tracer delay update "
           "colormode mode listen onkey onkeypress onkeyrelease onscreenclick ontimer mainloop "
           "done exitonclick bye clearscreen textinput numinput register_shape addshape "
           "getcanvas getshapes").split():
    globals()[_n] = _wrap_screen(_n)


def getscreen():
    return _get_screen()


def getturtle():
    return _t()


getpen = getturtle
