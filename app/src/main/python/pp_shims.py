"""Installe (puis retire) les versions Python Plus de turtle, tkinter et pygame."""
import sys

_OWN = ("pp_turtle", "pp_pygame", "pp_tkinter")


def install():
    import pp_pygame
    import pp_tkinter
    import pp_turtle

    sys.modules["turtle"] = pp_turtle
    pp_tkinter.install()
    pp_pygame.install()


def uninstall():
    for name in list(sys.modules):
        if name == "turtle" or name == "tkinter" or name.startswith("tkinter.") \
                or name == "pygame" or name.startswith("pygame.") or name in _OWN:
            del sys.modules[name]
