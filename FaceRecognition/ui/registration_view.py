import tkinter as tk
from tkinter import filedialog, messagebox
from core.image_processor import load_image
from ui.common import Page, Preview, StreamController


class RegistrationView(Page):
    def __init__(self, app, person=None):
        super().__init__(app, "Register Person", "Enroll a consenting participant using local images or a camera.")
        self.person = person
        self.samples, self.results = [], []
        self.selected = self.current_frame = self.image = None
        self.saved = False
        profile = self.card()
        self.heading(profile, "01  Profile", "Enter the participant's name and confirm informed consent.")
        self.label(profile, "Full name", bold=True).pack(anchor="w")
        self.name = tk.StringVar(value=person["full_name"] if person else "")
        entry = tk.Entry(profile, textvariable=self.name, bg=self.c["field"], fg=self.c["text"],
                         insertbackground=self.c["text"], relief="flat", bd=0, highlightthickness=1,
                         highlightbackground=self.c["line"], highlightcolor=self.c["accent"],
                         font=("TkDefaultFont", 12))
        entry.pack(fill="x", ipady=8, pady=(5, 9))
        if person:
            entry.configure(state="disabled", disabledbackground=self.c["field"], disabledforeground=self.c["muted"])
        self.consent = tk.BooleanVar(value=False)
        tk.Checkbutton(profile, text="The participant has consented to storing and using these face embeddings.",
                       variable=self.consent, bg=self.c["panel"], fg=self.c["text"], selectcolor=self.c["field"],
                       activebackground=self.c["panel"], activeforeground=self.c["text"],
                       bd=0, highlightthickness=1, highlightbackground=self.c["panel"], highlightcolor=self.c["accent"],
                       font=("TkDefaultFont", 11), wraplength=700).pack(anchor="w")

        card = self.card()
        self.heading(card, "02  Capture samples", "Choose a local image or capture a frame. Select the intended face if several appear.")
        row = tk.Frame(card, bg=self.c["panel"])
        row.pack(fill="x", pady=(0, 10))
        self.button(row, "Browse image", self.choose, True, "folder").pack(side="left", padx=(0, 7))
        self.button(row, "Start camera", self.start_camera, icon="camera").pack(side="left", padx=(0, 7))
        self.button(row, "Capture", self.capture, icon="image").pack(side="left", padx=(0, 7))
        self.button(row, "Stop", self.stop_camera, icon="stop").pack(side="left")
        self.preview = Preview(card, self.c, height=260, on_select=self.select,
                               empty="No sample selected", hint="Browse an image or start the camera")
        self.preview.pack(fill="x")
        self.status = tk.StringVar(value="Choose an image or capture a camera frame.")
        self.label(card, "", muted=True, textvariable=self.status, wraplength=700).pack(anchor="w", pady=(9, 0))
        self.add_button = self.button(card, "Add selected sample", self.add_sample, icon="layers")
        self.add_button.pack(anchor="w", pady=(8, 0))
        self.add_button.set_enabled(False)
        self.stream = StreamController(self, self.on_frame, self.camera_error)

        footer = self.card()
        self.heading(footer, "03  Save enrollment")
        self.count = tk.StringVar(value="0 samples ready")
        self.label(footer, "", muted=True, textvariable=self.count).pack(anchor="w")
        actions = tk.Frame(footer, bg=self.c["panel"])
        actions.pack(fill="x", pady=(8, 0))
        self.remove_button = self.button(actions, "Remove last sample", self.remove_sample, icon="close")
        self.remove_button.pack(side="left", padx=(0, 8))
        self.save_button = self.button(actions, "Save enrollment", self.save, True, "check")
        self.save_button.pack(side="left")
        self.remove_button.set_enabled(False)
        self.save_button.set_enabled(False)
        self.name.trace_add("write", lambda *_: self.update_actions())
        self.consent.trace_add("write", lambda *_: self.update_actions())

    def update_actions(self):
        self.add_button.set_enabled(bool(self.results and self.selected is not None and self.consent.get()))
        self.remove_button.set_enabled(bool(self.samples))
        self.save_button.set_enabled(bool(self.samples and self.name.get().strip() and self.consent.get()))
        self.count.set(f"{len(self.samples)} samples ready")

    def choose(self):
        path = filedialog.askopenfilename(parent=self, filetypes=[("Images", "*.jpg *.jpeg *.png *.bmp *.webp"),
                                                                  ("All files", "*")])
        if path:
            try:
                self.stop_camera()
                self.analyze(load_image(path))
            except Exception as exc:
                self.error(exc)

    def analyze(self, image):
        self.results, self.selected, self.image = [], None, None
        self.preview.show(None)
        self.update_actions()
        results = self.app.engine().detect(image)
        self.results, self.image = results, image
        self.selected = 0 if len(results) == 1 else None
        self.preview.show(image, [r.box for r in results], self.selected)
        self.update_actions()
        if not results:
            self.status.set("No face detected. Try a clearer image.")
        elif len(results) == 1:
            self.status.set("One face detected. Confirm consent to add it.")
        else:
            self.status.set(f"{len(results)} faces detected. Select the consenting participant's box.")

    def select(self, index):
        if self.results:
            self.selected = index
            self.preview.show(self.image, [r.box for r in self.results], index)
            self.status.set(f"Face {index+1} selected.")
            self.update_actions()

    def add_sample(self):
        try:
            if not self.consent.get():
                raise ValueError("Confirm consent before adding a sample.")
            sample = self.app.registration.select_sample(
                self.results, self.selected, lambda face: self.app.engine().encode(self.image, face))
            self.samples.append(sample)
            self.results, self.selected, self.image = [], None, None
            self.preview.show(None)
            self.status.set("Sample added. Choose another image or save enrollment.")
            self.update_actions()
        except Exception as exc:
            self.error(exc)

    def remove_sample(self):
        if self.samples:
            self.samples.pop()
            self.update_actions()

    def save(self):
        try:
            person_id = self.person["id"] if self.person else None
            self.app.registration.save(self.name.get(), self.samples, self.consent.get(), person_id)
            self.saved = True
            messagebox.showinfo("Enrollment saved", "The selected samples were saved locally.", parent=self)
            self.app.navigate("People Database")
        except Exception as exc:
            self.error(exc)

    def start_camera(self):
        self.results, self.selected, self.image = [], None, None
        self.current_frame = None
        self.update_actions()
        self.stream.start(self.app.settings.camera_index)
        self.status.set("Camera starting…")

    def on_frame(self, frame):
        self.current_frame = frame
        self.preview.show(frame)
        self.status.set("Camera active. Capture a frame to select a face.")

    def capture(self):
        if self.current_frame is None:
            self.error("Start the camera and wait for a frame first.")
            return
        try:
            frame = self.current_frame.copy()
            self.stop_camera()
            self.analyze(frame)
        except Exception as exc:
            self.error(exc)

    def stop_camera(self):
        self.stream.stop()
        self.current_frame = None
        self.status.set("Camera stopped.")

    def camera_error(self, error):
        self.current_frame = None
        self.status.set("Camera unavailable.")
        self.error(error)

    def can_leave(self):
        if self.saved or not (self.samples or self.results or (not self.person and self.name.get().strip())):
            return True
        return messagebox.askyesno("Discard enrollment?", "Leave this page and discard unsaved enrollment changes?",
                                 parent=self)

    def on_close(self):
        self.stream.stop()
