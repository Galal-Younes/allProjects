"""Desktop shell, navigation and theme lifecycle."""
from dataclasses import replace
import tkinter as tk
from tkinter import ttk, messagebox
from config import load_settings, save_settings
from database.db_manager import Database
from modules.registration import Registration
from modules.people_manager import PeopleManager
from modules.recognition import Recognition
from ui import __version__
from ui.design import DARK, LIGHT, ActionButton, SlimScrollbar, round_rect
from ui.icons import draw_icon
from ui.workspace_data import WorkspaceData
from ui.dashboard import Dashboard
from ui.registration_view import RegistrationView
from ui.camera_view import CameraView
from ui.image_view import ImageView
from ui.people_view import PeopleView
from ui.settings_view import SettingsView
from ui.evaluation_view import EvaluationView

PAGES = {"Dashboard": Dashboard, "Register Person": RegistrationView,
         "Live Recognition": CameraView, "Image Recognition": ImageView,
         "People Database": PeopleView, "Evaluation": EvaluationView, "Settings": SettingsView}
ICONS = dict(zip(PAGES, ("dashboard", "add", "camera", "image", "database", "chart", "settings")))


class Application:
    def __init__(self, root):
        self.root = root
        root.title("Face Recognition")
        width = min(1220, max(880, root.winfo_screenwidth() - 40))
        height = min(820, max(600, root.winfo_screenheight() - 80))
        root.geometry(f"{width}x{height}")
        root.minsize(880, 600)
        try:
            self.settings = load_settings()
        except Exception as exc:
            messagebox.showwarning("Settings unavailable", f"Using defaults. Settings could not be read: {exc}", parent=root)
            from config import Settings
            self.settings = Settings()
        self.db = Database()
        self.workspace = WorkspaceData(self.db)
        self.registration = Registration(self.db)
        self.people = PeopleManager(self.db)
        self._engine = None
        self.model_error = False
        self.page = None
        self.current = "Dashboard"
        self.build_shell()
        self.navigate("Dashboard")
        root.protocol("WM_DELETE_WINDOW", self.close)
        root.bind_all("<MouseWheel>", self._wheel, add="+")
        root.bind_all("<Button-4>", self._wheel, add="+")
        root.bind_all("<Button-5>", self._wheel, add="+")

    def model_status(self):
        if self._engine is not None:
            return "Model loaded", "good"
        if self.model_error:
            return "Model load failed", "warn"
        if self.workspace.model_files_present():
            return "Model files present", "good"
        return "Model setup needed", "warn"

    def refresh_status(self):
        text, color = self.model_status()
        if hasattr(self, "model_label"):
            self.model_label.configure(text=text, fg=self.colors[color])
            self.top_model.configure(text=text, fg=self.colors[color])

    def engine(self):
        if self._engine is None:
            from core.engine import FaceEngine
            loading = tk.Toplevel(self.root)
            loading.title("Loading local models")
            loading.transient(self.root)
            loading.resizable(False, False)
            tk.Label(loading, text="Loading local face models. This may take a moment.",
                     padx=24, pady=20).pack()
            loading.update_idletasks()
            try:
                self._engine = FaceEngine(self.settings)
                self.model_error = False
            except Exception:
                self.model_error = True
                raise
            finally:
                loading.destroy()
                self.refresh_status()
        return self._engine

    def recognition(self):
        return Recognition(self.db, self.settings)

    def build_shell(self):
        self.colors = DARK if self.settings.theme == "Dark" else LIGHT
        c = self.colors
        self.root.configure(bg=c["bg"])
        style = ttk.Style(self.root)
        style.theme_use("clam")
        style.configure("Treeview", background=c["panel"], fieldbackground=c["panel"],
                        foreground=c["text"], rowheight=34, borderwidth=0, font=("TkDefaultFont", 11))
        style.configure("Treeview.Heading", background=c["field"], foreground=c["muted"],
                        font=("TkDefaultFont", 10, "bold"), padding=8)
        style.map("Treeview", background=[("selected", c["active"])], foreground=[("selected", c["text"])])
        style.configure("Vertical.TScrollbar", background=c["line"], troughcolor=c["bg"], borderwidth=0)
        self.shell = tk.Frame(self.root, bg=c["bg"])
        self.shell.pack(fill="both", expand=True)
        side = tk.Frame(self.shell, bg=c["side"], width=228, padx=14, pady=18)
        side.pack(side="left", fill="y")
        side.pack_propagate(False)

        brand = tk.Frame(side, bg=c["side"])
        brand.pack(fill="x", pady=(0, 24))
        logo = tk.Canvas(brand, width=42, height=42, bg=c["side"], highlightthickness=0)
        logo.pack(side="left", padx=(0, 9))
        round_rect(logo, 1, 1, 41, 41, 12, fill=c["active"], outline=c["line"])
        draw_icon(logo, "brand", 8, 8, 26, c["accent"], 2)
        brand_text = tk.Frame(brand, bg=c["side"])
        brand_text.pack(side="left")
        tk.Label(brand_text, text="Face Recognition", bg=c["side"], fg=c["text"],
                 font=("TkDefaultFont", 12, "bold"), anchor="w").pack(anchor="w")
        tk.Label(brand_text, text="LOCAL WORKSPACE", bg=c["side"], fg=c["muted"],
                 font=("TkDefaultFont", 8, "bold"), anchor="w").pack(anchor="w")

        footer = tk.Frame(side, bg=c["side"])
        footer.pack(side="bottom", fill="x")
        tk.Frame(footer, height=1, bg=c["line"]).pack(fill="x", pady=(0, 12))
        status, color = self.model_status()
        self.model_label = tk.Label(footer, text=status, bg=c["side"], fg=c[color],
                                    font=("TkDefaultFont", 10), anchor="w")
        self.model_label.pack(fill="x", pady=2)
        tk.Label(footer, text="Database connected", bg=c["side"], fg=c["good"],
                 font=("TkDefaultFont", 10), anchor="w").pack(fill="x", pady=2)
        tk.Label(footer, text=f"Version {__version__}  ·  Local", bg=c["side"], fg=c["muted"],
                 font=("TkDefaultFont", 9), anchor="w").pack(fill="x", pady=(5, 8))
        ActionButton(footer, c, "Switch theme", self.toggle_theme,
                     icon="sun" if self.settings.theme == "Dark" else "moon", navigation=True).pack(fill="x")
        tk.Label(side, text="WORKSPACE", bg=c["side"], fg=c["muted"],
                 font=("TkDefaultFont", 9, "bold"), anchor="w").pack(fill="x", padx=10, pady=(0, 8))
        self.nav_buttons = {}
        for name in PAGES:
            button = ActionButton(side, c, name, lambda n=name: self.navigate(n),
                                  icon=ICONS[name], navigation=True)
            button.pack(fill="x", pady=2)
            self.nav_buttons[name] = button

        area = tk.Frame(self.shell, bg=c["bg"])
        area.pack(side="left", fill="both", expand=True)
        self.header = tk.Frame(area, bg=c["bg"], padx=26, pady=17)
        self.header.pack(fill="x")
        header_text = tk.Frame(self.header, bg=c["bg"])
        header_text.pack(side="left", fill="x", expand=True)
        self.crumb = tk.Label(header_text, bg=c["bg"], fg=c["muted"], font=("TkDefaultFont", 9, "bold"), anchor="w")
        self.crumb.pack(anchor="w")
        self.title_label = tk.Label(header_text, bg=c["bg"], fg=c["text"],
                                    font=("TkDefaultFont", 23, "bold"), anchor="w")
        self.title_label.pack(anchor="w", pady=(2, 0))
        self.subtitle_label = tk.Label(header_text, bg=c["bg"], fg=c["muted"],
                                       font=("TkDefaultFont", 11), anchor="w", justify="left", wraplength=480)
        self.subtitle_label.pack(anchor="w", pady=(2, 0))
        self.header.bind("<Configure>", lambda e: self.subtitle_label.configure(wraplength=max(230, e.width-320)))
        status_box = tk.Frame(self.header, bg=c["bg"])
        status_box.pack(side="right", anchor="n", pady=5)
        self.top_model = tk.Label(status_box, bg=c["bg"], fg=c["good"], font=("TkDefaultFont", 10, "bold"))
        self.top_model.pack(side="left", padx=(0, 10))
        ActionButton(status_box, c, "Theme", self.toggle_theme,
                     icon="sun" if self.settings.theme == "Dark" else "moon").pack(side="left")
        tk.Frame(area, height=1, bg=c["line"]).pack(fill="x")
        scroll_area = tk.Frame(area, bg=c["bg"])
        scroll_area.pack(fill="both", expand=True)
        self.canvas = tk.Canvas(scroll_area, bg=c["bg"], highlightthickness=0)
        scroll = SlimScrollbar(scroll_area, c, self.canvas.yview)
        self.canvas.configure(yscrollcommand=scroll.set)
        scroll.pack(side="right", fill="y")
        self.canvas.pack(side="left", fill="both", expand=True)
        self.content = tk.Frame(self.canvas, bg=c["bg"], padx=26, pady=22)
        self.window = self.canvas.create_window(0, 0, anchor="nw", window=self.content)
        self.content.bind("<Configure>", lambda _: self.canvas.configure(scrollregion=self.canvas.bbox("all")))
        self.canvas.bind("<Configure>", lambda e: self.canvas.itemconfigure(self.window, width=e.width))
        self.refresh_status()

    def set_header(self, title, subtitle):
        self.crumb.configure(text=f"WORKSPACE  /  {title.upper()}")
        self.title_label.configure(text=title)
        self.subtitle_label.configure(text=subtitle)

    def _wheel(self, event):
        if not hasattr(self, "canvas") or not self.canvas.winfo_exists():
            return
        widget = self.root.winfo_containing(self.root.winfo_pointerx(), self.root.winfo_pointery())
        while widget and widget != self.canvas:
            widget = widget.master
        if widget == self.canvas:
            delta = -1 if getattr(event, "num", None) == 4 else 1 if getattr(event, "num", None) == 5 else (
                -1 if event.delta > 0 else 1)
            self.canvas.yview_scroll(delta * 3, "units")

    def navigate(self, name, **kwargs):
        name = "Settings" if name == "Settings / About" else name
        if self.page:
            if not self.page.can_leave():
                return
            self.page.on_close()
            self.page.destroy()
        self.current = name
        for key, button in self.nav_buttons.items():
            button.set_active(key == name)
        self.page = PAGES[name](self, **kwargs)
        self.canvas.yview_moveto(0)
        self.refresh_status()

    def toggle_theme(self):
        try:
            self.apply_settings(replace(self.settings, theme="Light" if self.settings.theme == "Dark" else "Dark"))
        except Exception as exc:
            messagebox.showerror("Theme unavailable", str(exc), parent=self.root)

    def apply_settings(self, settings):
        old = self.settings
        if old.theme != settings.theme and self.page and not self.page.can_leave():
            return
        save_settings(settings)
        self.settings = settings
        if (old.detection_threshold, old.min_face_pixels) != (settings.detection_threshold, settings.min_face_pixels):
            self._engine = None
            self.model_error = False
        if old.theme != settings.theme:
            current = self.current
            if self.page:
                self.page.on_close()
            self.shell.destroy()
            self.page = None
            self.build_shell()
            self.navigate(current)
        self.refresh_status()

    def close(self):
        if self.page:
            if not self.page.can_leave():
                return
            self.page.on_close()
        self.root.destroy()
