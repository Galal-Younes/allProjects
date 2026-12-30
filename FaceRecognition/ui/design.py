"""Reusable Tk widgets for the application design system."""
import tkinter as tk
from tkinter import font as tkfont
from ui.icons import draw_icon

DARK = {"bg": "#080D18", "side": "#101C30", "panel": "#142238", "field": "#101C30",
        "text": "#F4F7FF", "muted": "#8295B1", "line": "#293A53", "accent": "#36A9FF",
        "active": "#1B3550", "hover": "#20334C", "good": "#46C99A", "warn": "#E5B466",
        "button_text": "#081525", "disabled": "#53657D", "accent_hover": "#69BDFF"}
LIGHT = {"bg": "#EDF3FA", "side": "#E1EBF6", "panel": "#FFFFFF", "field": "#F1F5FA",
         "text": "#17263C", "muted": "#506580", "line": "#C5D3E3", "accent": "#126DB8",
         "active": "#D0E4F8", "hover": "#D8E5F3", "good": "#167A59", "warn": "#926017",
         "button_text": "#FFFFFF", "disabled": "#8797AB", "accent_hover": "#095A9D"}
FONT = "TkDefaultFont"


def round_rect(canvas, x1, y1, x2, y2, radius, **kwargs):
    r = max(0, min(radius, (x2 - x1) / 2, (y2 - y1) / 2))
    points = (x1+r, y1, x2-r, y1, x2, y1, x2, y1+r, x2, y2-r,
              x2, y2, x2-r, y2, x1+r, y2, x1, y2, x1, y2-r,
              x1, y1+r, x1, y1)
    return canvas.create_polygon(points, smooth=True, splinesteps=24, **kwargs)


def mix_color(widget, first, second, amount):
    a, b = widget.winfo_rgb(first), widget.winfo_rgb(second)
    return "#" + "".join(f"{round((x*(1-amount)+y*amount)/257):02x}" for x, y in zip(a, b))


class RoundedCard(tk.Canvas):
    """A responsive rounded surface with a normal Tk frame for content."""
    def __init__(self, parent, colors, padding=18):
        super().__init__(parent, bg=parent.cget("bg"), highlightthickness=0, height=2, width=1)
        self.colors = colors
        self.padding = padding
        self.inner = tk.Frame(self, bg=colors["panel"])
        self.window = self.create_window(padding, padding, anchor="nw", window=self.inner)
        self.bind("<Configure>", self._resize)
        self.inner.bind("<Configure>", self._queue_height)
        self._height_job = self.after(25, self._sync_height)

    def _resize(self, event):
        self.delete("surface")
        round_rect(self, 1, 1, max(2, event.width-1), max(2, event.height-1), 14,
                   fill=self.colors["panel"], outline=self.colors["line"], width=1, tags="surface")
        self.tag_lower("surface")
        self.itemconfigure(self.window, width=max(1, event.width - 2*self.padding))
        self._queue_height()

    def _queue_height(self, _=None):
        if self._height_job is None:
            self._height_job = self.after_idle(self._sync_height)

    def _sync_height(self):
        self._height_job = None
        height = max(2, self.inner.winfo_reqheight() + 2*self.padding)
        if int(float(self.cget("height"))) != height:
            self.configure(height=height)

    def destroy(self):
        if self._height_job is not None:
            self.after_cancel(self._height_job)
            self._height_job = None
        super().destroy()


class ActionButton(tk.Canvas):
    """Rounded, keyboard-operable button with consistent pointer and focus states."""
    def __init__(self, parent, colors, text, command, icon=None, primary=False,
                 navigation=False, active=False, width=None):
        self.colors, self.text, self.command = colors, text, command
        self.icon, self.primary, self.navigation = icon, primary, navigation
        self.active, self.enabled, self.hover, self.focused = active, True, False, False
        self._blend, self._animation = 0.0, None
        self.font = tkfont.Font(root=parent, family=tkfont.nametofont(FONT).actual("family"),
                                size=11 if navigation else 10, weight="bold" if primary else "normal")
        natural = self.font.measure(text) + (30 if icon else 0) + 26
        super().__init__(parent, width=width or natural, height=42 if navigation else 36,
                         bg=parent.cget("bg"), highlightthickness=0, takefocus=1, cursor="hand2")
        self.bind("<Configure>", lambda _: self.redraw())
        self.bind("<Enter>", lambda _: self._hover(True))
        self.bind("<Leave>", lambda _: self._hover(False))
        self.bind("<FocusIn>", lambda _: self._focus(True))
        self.bind("<FocusOut>", lambda _: self._focus(False))
        self.bind("<Button-1>", self._invoke)
        self.bind("<Return>", self._invoke)
        self.bind("<space>", self._invoke)
        self.redraw()

    def _hover(self, value):
        self.hover = value
        if self._animation is not None:
            self.after_cancel(self._animation)
        self._animate(float(value))

    def _animate(self, target):
        self._animation = None
        step = .25 if target > self._blend else -.25
        self._blend = min(1.0, max(0.0, self._blend + step)) if self._blend != target else target
        self.redraw()
        if self._blend != target:
            self._animation = self.after(16, lambda: self._animate(target))

    def destroy(self):
        if self._animation is not None:
            self.after_cancel(self._animation)
            self._animation = None
        super().destroy()

    def _focus(self, value):
        self.focused = value
        self.redraw()

    def _invoke(self, _=None):
        if self.enabled:
            self.focus_set()
            self.command()
        return "break"

    def set_active(self, value):
        self.active = value
        self.redraw()

    def set_enabled(self, value):
        self.enabled = value
        if not value:
            if self._animation is not None:
                self.after_cancel(self._animation)
                self._animation = None
            self._blend = 0.0
        self.configure(cursor="hand2" if value else "arrow", takefocus=int(value))
        self.redraw()

    def redraw(self):
        self.delete("all")
        c = self.colors
        w, h = max(2, self.winfo_width()), max(2, self.winfo_height())
        if self.primary:
            fill = c["accent"] if self.enabled else c["line"]
            fg = c["button_text"] if self.enabled else c["disabled"]
            if self.enabled:
                fill = mix_color(self, fill, c["accent_hover"], self._blend)
        else:
            base = self.cget("bg") if self.navigation else c["field"]
            fill = c["active"] if self.active else mix_color(self, base, c["hover"], self._blend if self.enabled else 0)
            fg = c["accent"] if self.active else c["text"] if self.enabled else c["disabled"]
        border = c["accent"] if self.focused else (c["line"] if not self.navigation and not self.primary else fill)
        round_rect(self, 1, 1, w-1, h-1, 9, fill=fill, outline=border, width=1.5 if self.focused else 1)
        if self.navigation:
            if self.active:
                round_rect(self, 2, 10, 5, h-10, 2, fill=c["accent"], outline=c["accent"])
            x = 15
        else:
            total = self.font.measure(self.text) + (28 if self.icon else 0)
            x = max(10, (w - total) / 2)
        if self.icon:
            draw_icon(self, self.icon, x, (h-20)/2, 20, fg)
            x += 28
        self.create_text(x, h/2, text=self.text, fill=fg, font=self.font, anchor="w")


class AdaptiveGrid(tk.Frame):
    """Reflow cards without changing their contents on window resize."""
    def __init__(self, parent, colors, min_width=170, max_columns=4):
        super().__init__(parent, bg=parent.cget("bg"))
        self.colors, self.min_width, self.max_columns = colors, min_width, max_columns
        self.items, self.columns = [], 0
        self.bind("<Configure>", self._layout)

    def add(self, widget):
        self.items.append(widget)
        self._arrange(max(1, self.columns))

    def _layout(self, event):
        if self.max_columns == 4:
            columns = 4 if event.width >= 680 else 2
        else:
            columns = min(self.max_columns, max(1, (event.width + 10) // (self.min_width + 10)))
        if columns != self.columns:
            self._arrange(columns)

    def _arrange(self, columns):
        self.columns = columns
        for col in range(self.max_columns):
            self.columnconfigure(col, weight=1 if col < columns else 0, uniform="tiles" if col < columns else "")
        for i, widget in enumerate(self.items):
            widget.grid(row=i//columns, column=i%columns, sticky="nsew",
                        padx=(0, 10 if i%columns < columns-1 else 0), pady=(0, 10))


class SlimScrollbar(tk.Canvas):
    """A narrow scrollbar connected to a canvas yview."""
    def __init__(self, parent, colors, command):
        super().__init__(parent, width=12, bg=parent.cget("bg"), highlightthickness=0)
        self.colors, self.command = colors, command
        self.first, self.last, self.offset = 0.0, 1.0, None
        self.bind("<Configure>", lambda _: self.draw())
        self.bind("<Button-1>", self.press)
        self.bind("<B1-Motion>", self.drag)
        self.bind("<ButtonRelease-1>", lambda _: setattr(self, "offset", None))

    def set(self, first, last):
        self.first, self.last = float(first), float(last)
        self.draw()

    def draw(self):
        self.delete("all")
        h = max(1, self.winfo_height()-8)
        if self.last-self.first >= .999:
            return
        y1, y2 = 4+self.first*h, 4+self.last*h
        round_rect(self, 3, y1, 9, max(y1+20, y2), 4, fill=self.colors["line"], outline="")

    def press(self, event):
        h = max(1, self.winfo_height()-8)
        fraction = (event.y-4)/h
        if not self.first <= fraction <= self.last:
            self.command("moveto", max(0, fraction-(self.last-self.first)/2))
        self.offset = fraction-self.first

    def drag(self, event):
        if self.offset is not None:
            fraction = (event.y-4)/max(1, self.winfo_height()-8)
            self.command("moveto", max(0, min(1, fraction-self.offset)))
