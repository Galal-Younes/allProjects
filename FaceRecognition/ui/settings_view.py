import tkinter as tk
from tkinter import messagebox
from config import Settings, DB_PATH, MODEL_DIR
from ui import __version__
from ui.common import Page


class SettingsView(Page):
    def __init__(self, app):
        super().__init__(app, "Settings", "Configure recognition, camera and local workspace preferences.")
        recognition = self.card()
        self.heading(recognition, "Recognition", "Thresholds require evaluation on representative, consented data.")
        self.values = {}
        self.fields(recognition, (("match_threshold", "Match threshold  ·  −1 to 1"),
                                  ("ambiguity_margin", "Minimum lead over second profile  ·  0 to 2"),
                                  ("detection_threshold", "Detection threshold  ·  0 to 1"),
                                  ("min_face_pixels", "Minimum face size  ·  pixels")))
        camera = self.card()
        self.heading(camera, "Camera")
        self.fields(camera, (("camera_index", "Camera index"),))
        self.button(camera, "Save recognition and camera settings", self.save, True, "check").pack(
            anchor="w", pady=(12, 0))
        appearance = self.card()
        self.heading(appearance, "Appearance")
        self.original_values = {key: var.get() for key, var in self.values.items()}
        self.label(appearance, "Current theme", muted=True).pack(anchor="w")
        self.button(appearance, "Switch to " + ("Light" if app.settings.theme == "Dark" else "Dark"),
                    app.toggle_theme, icon="sun" if app.settings.theme == "Dark" else "moon").pack(
                        anchor="w", pady=(5, 0))
        info = self.card()
        self.heading(info, "Workspace information")
        people, samples, sessions = app.workspace.counts()
        self.label(info, f"Database connected  ·  {people} profiles  ·  {samples} samples  ·  {sessions} sessions",
                   muted=True, wraplength=700).pack(anchor="w")
        self.label(info, str(DB_PATH), muted=True, wraplength=700, justify="left").pack(anchor="w", pady=(3, 9))
        self.label(info, f"InsightFace buffalo_l  ·  ONNX Runtime CPU\n{app.model_status()[0]}\n{MODEL_DIR}",
                   muted=True, wraplength=700, justify="left").pack(anchor="w")
        data = self.card()
        self.heading(data, "Data management", "Manage profiles or clear recognition history and recorded sessions.")
        row = tk.Frame(data, bg=self.c["panel"])
        row.pack(fill="x")
        self.button(row, "Manage profiles", lambda: app.navigate("People Database"), icon="database").pack(
            side="left", padx=(0, 8))
        self.button(row, "Clear activity", self.clear_activity, icon="trash").pack(side="left")
        self.label(data, f"Face Recognition  ·  Version {__version__}  ·  Local desktop workspace", muted=True).pack(
            anchor="w", pady=(12, 0))

    def fields(self, parent, fields):
        for key, title in fields:
            row = tk.Frame(parent, bg=self.c["panel"])
            row.pack(fill="x", pady=4)
            self.label(row, title).pack(side="left")
            var = tk.StringVar(value=str(getattr(self.app.settings, key)))
            self.values[key] = var
            tk.Entry(row, textvariable=var, width=10, bg=self.c["field"], fg=self.c["text"],
                     insertbackground=self.c["text"], relief="flat", bd=0, highlightthickness=1,
                     highlightbackground=self.c["line"], highlightcolor=self.c["accent"],
                     font=("TkDefaultFont", 11)).pack(
                         side="right", ipady=5)

    def save(self):
        try:
            v = self.values
            settings = Settings(match_threshold=float(v["match_threshold"].get()),
                                ambiguity_margin=float(v["ambiguity_margin"].get()),
                                detection_threshold=float(v["detection_threshold"].get()),
                                min_face_pixels=int(v["min_face_pixels"].get()),
                                camera_index=int(v["camera_index"].get()), theme=self.app.settings.theme)
            self.app.apply_settings(settings)
            self.original_values = {key: var.get() for key, var in self.values.items()}
            messagebox.showinfo("Settings saved", "Local settings were saved.", parent=self.app.root)
        except Exception as exc:
            self.error(exc)

    def can_leave(self):
        if any(var.get() != self.original_values[key] for key, var in self.values.items()):
            return messagebox.askyesno("Discard settings?", "Leave without saving the changed settings?", parent=self)
        return True

    def clear_activity(self):
        if messagebox.askyesno("Clear activity", "Delete all recognition logs and recorded sessions? Profiles will remain.",
                               parent=self, icon="warning"):
            try:
                self.app.workspace.clear_activity()
                messagebox.showinfo("Activity cleared", "Recognition history and sessions were cleared.", parent=self)
                self.app.navigate("Settings")
            except Exception as exc:
                self.error(exc)
