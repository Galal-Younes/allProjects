import tkinter as tk
from ui.common import Page
from ui.design import AdaptiveGrid, RoundedCard
from ui.icons import draw_icon


class Dashboard(Page):
    def __init__(self, app):
        super().__init__(app, "Dashboard", "Overview of your local recognition workspace.")
        self.heading(self.body, "Workspace overview")
        grid = AdaptiveGrid(self.body, self.c, min_width=150, max_columns=4)
        grid.pack(fill="x", pady=(10, 4))
        people, samples, sessions = app.workspace.counts()
        model, color = app.model_status()
        for title, value, icon, detail, tone in (
            ("Registered people", str(people), "person", "Local profiles", "accent"),
            ("Face samples", str(samples), "layers", "Stored embeddings", "accent"),
            ("Recognition sessions", str(sessions), "activity", "Session starts", "accent"),
            ("Model status", model, "chip", "Local model files", color),
        ):
            surface = RoundedCard(grid, self.c, padding=15)
            inner = surface.inner
            icon_canvas = tk.Canvas(inner, width=28, height=28, bg=self.c["panel"], highlightthickness=0)
            icon_canvas.pack(anchor="w")
            draw_icon(icon_canvas, icon, 2, 2, 23, self.c[tone])
            self.label(inner, title, muted=True, size=10).pack(anchor="w", pady=(8, 2))
            self.label(inner, value, bold=True, size=19 if icon != "chip" else 13,
                       wraplength=160).pack(anchor="w")
            self.label(inner, detail, muted=True, size=9, wraplength=160).pack(anchor="w", pady=(3, 0))
            grid.add(surface)

        self.heading(self.body, "Quick actions")
        actions = AdaptiveGrid(self.body, self.c, min_width=185, max_columns=3)
        actions.pack(fill="x", pady=(10, 4))
        for title, description, icon, target in (
            ("Register person", "Enroll a consenting participant.", "add", "Register Person"),
            ("Live recognition", "Open the camera workspace.", "camera", "Live Recognition"),
            ("Image recognition", "Compare a local image.", "image", "Image Recognition"),
        ):
            surface = RoundedCard(actions, self.c, padding=16)
            inner = surface.inner
            symbol = tk.Canvas(inner, width=30, height=30, bg=self.c["panel"], highlightthickness=0)
            symbol.pack(anchor="w")
            draw_icon(symbol, icon, 2, 2, 24, self.c["accent"])
            self.label(inner, title, bold=True, size=13).pack(anchor="w", pady=(7, 2))
            self.label(inner, description, muted=True, size=10, wraplength=185, justify="left").pack(anchor="w")
            self.button(inner, "Open", lambda n=target: app.navigate(n)).pack(anchor="w", pady=(10, 0))
            actions.add(surface)

        recent = self.card()
        self.heading(recent, "Recent recognition activity", "Latest recorded face comparisons.")
        logs = app.db.recent_logs()
        if not logs:
            self.label(recent, "No recognition activity yet.", muted=True).pack(anchor="w", pady=6)
        for log in logs:
            score = f"  ·  Similarity {log['similarity_score']:.2f}" if log["similarity_score"] is not None else ""
            self.label(recent, f"{log['full_name'] or 'Unknown Person'}{score}  ·  {log['timestamp']}",
                       muted=True, size=10).pack(anchor="w", pady=3)
        model_info = self.card()
        self.heading(model_info, "Model information")
        self.label(model_info, "InsightFace buffalo_l  ·  ONNX Runtime CPU  ·  512-value embeddings",
                   muted=True, wraplength=700, justify="left").pack(anchor="w")
