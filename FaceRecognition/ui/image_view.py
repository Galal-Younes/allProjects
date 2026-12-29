import tkinter as tk
from tkinter import filedialog
from ui.common import Page, Preview
from modules.image_recognition import ImageRecognition


class ImageView(Page):
    def __init__(self, app):
        super().__init__(app, "Image Recognition", "Compare faces in a local image against enrolled profiles.")
        card = self.card()
        self.heading(card, "Image workspace", "Browse for an image with permission from its subjects.")
        row = tk.Frame(card, bg=self.c["panel"])
        row.pack(fill="x", pady=(0, 12))
        self.button(row, "Browse image", self.choose, True, "folder").pack(side="left", padx=(0, 8))
        self.clear_button = self.button(row, "Clear", self.clear, icon="close")
        self.clear_button.pack(side="left")
        self.clear_button.set_enabled(False)
        self.preview = Preview(card, self.c, height=360)
        self.preview.pack(fill="x")
        self.file_label = tk.StringVar(value="No image selected")
        self.label(card, "", muted=True, textvariable=self.file_label).pack(anchor="w", pady=(8, 0))
        results = self.card()
        self.heading(results, "Recognition results", "Similarity is a cosine score, not a calibrated probability.")
        self.status = tk.StringVar(value="Results appear after an image is processed.")
        self.label(results, "", muted=True, textvariable=self.status, wraplength=700, justify="left").pack(anchor="w")

    def choose(self):
        path = filedialog.askopenfilename(parent=self, filetypes=[("Images", "*.jpg *.jpeg *.png *.bmp *.webp"),
                                                                  ("All files", "*")])
        if not path:
            return
        try:
            service = ImageRecognition(self.app.engine(), self.app.recognition())
            image, results = service.run(path)
            self.app.workspace.record_session("Image")
            self.preview.show(image, [r.detection.box for r in results],
                              labels=[f"{i+1}: {r.label}" for i, r in enumerate(results)])
            from pathlib import Path
            self.file_label.set(Path(path).name)
            self.status.set("\n".join(
                f"{i+1}. {r.name or 'Unknown Person'}  ·  "
                + (f"Similarity {r.match.score:.3f}  ·  " if r.match.score is not None else "")
                + r.match.reason for i, r in enumerate(results)) or "No faces detected.")
            self.clear_button.set_enabled(True)
        except Exception as exc:
            self.error(exc)

    def clear(self):
        self.preview.show(None)
        self.file_label.set("No image selected")
        self.status.set("Results appear after an image is processed.")
        self.clear_button.set_enabled(False)
