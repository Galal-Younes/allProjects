import time
import tkinter as tk
from ui.common import Page, Preview, StreamController


class CameraView(Page):
    def __init__(self, app):
        super().__init__(app, "Live Recognition", "Compare camera frames with enrolled local profiles.")
        card = self.card()
        self.heading(card, "Camera workspace", "Frames stay in memory and are processed locally.")
        row = tk.Frame(card, bg=self.c["panel"])
        row.pack(fill="x", pady=(0, 12))
        self.start_button = self.button(row, "Start camera", self.start, True, "play")
        self.start_button.pack(side="left", padx=(0, 8))
        self.stop_button = self.button(row, "Stop camera", self.stop, icon="stop")
        self.stop_button.pack(side="left")
        self.stop_button.set_enabled(False)
        self.preview = Preview(card, self.c, height=380, empty="Camera is stopped",
                               hint="Start the camera to begin recognition", icon="camera")
        self.preview.pack(fill="x")
        self.status = tk.StringVar(value="Camera stopped")
        self.label(card, "", muted=True, textvariable=self.status).pack(anchor="w", pady=(10, 0))
        details = self.card()
        self.heading(details, "Frame results", "Similarity is a cosine score, not a probability.")
        self.results_text = tk.StringVar(value="No frame results yet.")
        self.label(details, "", muted=True, textvariable=self.results_text,
                   wraplength=700, justify="left").pack(anchor="w")
        self.stream = StreamController(self, self.on_frame, self.camera_error)
        self.active = self.session_recorded = False

    def start(self):
        if self.active:
            return
        try:
            engine = self.app.engine()
            recognition = self.app.recognition()
            gallery, names = recognition.gallery()
            last_log = [0.0]

            def process(frame):
                results = recognition.compare(engine.analyze(frame), gallery, names)
                now = time.monotonic()
                if results and now - last_log[0] >= 5:
                    recognition.log_results(results)
                    last_log[0] = now
                return frame, results

            self.stream.start(self.app.settings.camera_index, process)
            self.active, self.session_recorded = True, False
            self.start_button.set_enabled(False)
            self.stop_button.set_enabled(True)
            self.status.set("Starting camera…")
        except Exception as exc:
            self.error(exc)

    def on_frame(self, value):
        frame, results = value
        if not self.session_recorded:
            self.app.workspace.record_session("Live")
            self.session_recorded = True
        self.preview.show(frame, [r.detection.box for r in results],
                          labels=[f"{i+1}: {r.label}" for i, r in enumerate(results)])
        self.status.set(f"Camera active  ·  {len(results)} faces detected")
        self.results_text.set("\n".join(
            f"{i+1}. {r.name or 'Unknown Person'}  ·  "
            + (f"Similarity {r.match.score:.3f}  ·  " if r.match.score is not None else "")
            + r.match.reason for i, r in enumerate(results)) or "No faces in the current frame.")

    def stop(self):
        self.stream.stop()
        self.active = False
        self.start_button.set_enabled(True)
        self.stop_button.set_enabled(False)
        self.preview.show(None)
        self.status.set("Camera stopped")
        self.results_text.set("No active frame.")

    def camera_error(self, error):
        self.stop()
        self.status.set("Camera unavailable or processing failed")
        self.error(error)

    def on_close(self):
        self.stop()
