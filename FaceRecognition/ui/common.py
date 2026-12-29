"""Shared pages, previews and camera lifecycle."""
import tkinter as tk
from tkinter import messagebox
from PIL import Image, ImageTk
from core.image_processor import to_pil
from ui.design import ActionButton, RoundedCard, round_rect
from ui.icons import draw_icon


class Page(tk.Frame):
    def __init__(self, app, title, subtitle):
        self.app, self.c = app, app.colors
        super().__init__(app.content, bg=self.c["bg"])
        self.pack(fill="both", expand=True)
        app.set_header(title, subtitle)
        self.body = tk.Frame(self, bg=self.c["bg"])
        self.body.pack(fill="both", expand=True)

    def card(self, parent=None):
        parent = parent if parent is not None else self.body
        surface = RoundedCard(parent, self.c)
        surface.pack(fill="x", pady=(0, 14))
        return surface.inner

    def label(self, parent, text, muted=False, bold=False, size=11, **kwargs):
        kwargs.setdefault("justify", "left")
        label = tk.Label(parent, text=text, bg=parent.cget("bg"),
                         fg=self.c["muted" if muted else "text"],
                         font=("TkDefaultFont", size, "bold" if bold else "normal"),
                         anchor="w", **kwargs)
        if "wraplength" in kwargs:
            limit = kwargs["wraplength"]
            def resize(event):
                width = min(limit, max(120, event.width-4))
                if int(label.cget("wraplength")) != width:
                    label.configure(wraplength=width)
            parent.bind("<Configure>", resize, add="+")
        return label

    def button(self, parent, text, command, primary=False, icon=None):
        return ActionButton(parent, self.c, text, command, icon=icon, primary=primary)

    def heading(self, parent, title, description=None):
        self.label(parent, title, bold=True, size=15).pack(anchor="w")
        if description:
            self.label(parent, description, muted=True, wraplength=700, justify="left").pack(
                anchor="w", pady=(3, 10))

    def error(self, exc):
        messagebox.showerror("Face Recognition", str(exc), parent=self)

    def can_leave(self):
        return True

    def on_close(self):
        pass


class Preview(tk.Canvas):
    """Aspect-fit preview with selectable boxes and readable labels."""
    def __init__(self, parent, colors, height=300, on_select=None, empty="Image preview",
                 hint="Choose an image to begin", icon="image"):
        super().__init__(parent, height=height, bg=colors["field"], highlightthickness=0)
        self.colors = colors
        self.image = self.photo = None
        self.boxes, self.labels = [], []
        self.selected, self.on_select = None, on_select
        self.empty, self.hint, self.icon = empty, hint, icon
        self.transform = (1, 0, 0)
        self.bind("<Configure>", lambda _: self.redraw())
        self.bind("<Button-1>", self.click)

    def show(self, image, boxes=None, selected=None, labels=None):
        self.image = to_pil(image) if image is not None else None
        self.boxes, self.labels = boxes or [], labels or []
        self.selected = selected
        self.redraw()

    def redraw(self):
        self.delete("all")
        w, h = max(2, self.winfo_width()), max(2, self.winfo_height())
        c = self.colors
        round_rect(self, 1, 1, w-1, h-1, 12, fill=c["field"], outline=c["line"])
        if self.image is None:
            if w < 120 or h < 90:
                return
            draw_icon(self, self.icon, w/2-17, h/2-43, 34, c["accent"], 2)
            self.create_text(w/2, h/2+7, text=self.empty, fill=c["text"], font=("TkDefaultFont", 13, "bold"))
            self.create_text(w/2, h/2+29, text=self.hint, fill=c["muted"], font=("TkDefaultFont", 10))
            return
        scale = min((w-4)/self.image.width, (h-4)/self.image.height)
        size = (max(1, int(self.image.width*scale)), max(1, int(self.image.height*scale)))
        ox, oy = (w-size[0])/2, (h-size[1])/2
        self.transform = (scale, ox, oy)
        self.photo = ImageTk.PhotoImage(self.image.resize(size, Image.Resampling.BILINEAR))
        self.create_image(ox, oy, image=self.photo, anchor="nw")
        for i, box in enumerate(self.boxes):
            x1, y1, x2, y2 = box
            coords = (ox+x1*scale, oy+y1*scale, ox+x2*scale, oy+y2*scale)
            color = c["good"] if i == self.selected else c["accent"]
            self.create_rectangle(*coords, outline=color, width=2)
            label = self.labels[i] if i < len(self.labels) else str(i+1)
            item = self.create_text(coords[0]+5, coords[1]+5, text=label, fill="#FFFFFF",
                                    anchor="nw", font=("TkDefaultFont", 10, "bold"))
            bounds = self.bbox(item)
            if bounds:
                bg = self.create_rectangle(bounds[0]-3, bounds[1]-2, bounds[2]+3, bounds[3]+2,
                                           fill="#101C30", outline=color)
                self.tag_lower(bg, item)

    def click(self, event):
        if not self.on_select or self.image is None:
            return
        scale, ox, oy = self.transform
        x, y = (event.x-ox)/scale, (event.y-oy)/scale
        for i, (x1, y1, x2, y2) in enumerate(self.boxes):
            if x1 <= x <= x2 and y1 <= y <= y2:
                self.on_select(i)
                return


class StreamController:
    """Poll the existing camera worker from the Tk event loop."""
    def __init__(self, owner, on_frame, on_error):
        self.owner, self.on_frame, self.on_error = owner, on_frame, on_error
        self.stream = self.timer = None

    def start(self, index, process=None):
        from modules.live_camera import CameraStream
        self.stop()
        self.stream = CameraStream(index, process)
        self.stream.start()
        self.timer = self.owner.after(40, self.poll)

    def poll(self):
        import queue
        self.timer = None
        if not self.stream:
            return
        try:
            kind, value = self.stream.events.get_nowait()
            if kind == "error":
                self.stop()
                self.on_error(value)
                return
            self.on_frame(value)
        except queue.Empty:
            pass
        except Exception as exc:
            self.stop()
            self.on_error(str(exc))
            return
        if self.stream:
            self.timer = self.owner.after(40, self.poll)

    def stop(self):
        if self.timer is not None:
            self.owner.after_cancel(self.timer)
            self.timer = None
        if self.stream:
            self.stream.stop()
            self.stream = None
