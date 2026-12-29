"""Interactive evaluation report for consented local datasets."""
from dataclasses import replace
from pathlib import Path
import queue
import threading
import tkinter as tk
from tkinter import filedialog, ttk, messagebox
from ui.common import Page
from ui.design import AdaptiveGrid, RoundedCard
from ui.evaluation_runner import evaluate, EvaluationCancelled


class RateChart(tk.Canvas):
    def __init__(self, parent, colors):
        super().__init__(parent, height=230, bg=colors["panel"], highlightthickness=0)
        self.colors, self.report = colors, []
        self.bind("<Configure>", lambda _: self.draw())

    def show(self, report):
        self.report = report
        self.draw()

    def draw(self):
        self.delete("all")
        if not self.report:
            return
        c = self.colors
        w, h = max(1, self.winfo_width()), max(1, self.winfo_height())
        left, top, right, bottom = 48, 30, max(60, w-14), h-38
        if right <= left or bottom <= top:
            return
        for tick in range(5):
            y = bottom - (bottom-top)*tick/4
            self.create_line(left, y, right, y, fill=c["line"])
            self.create_text(left-7, y, text=f"{tick*25}%", fill=c["muted"], anchor="e", font=("TkDefaultFont", 9))
        colors = (c["accent"], c["good"])
        for i, (name, color) in enumerate(zip(("FAR", "FRR"), colors)):
            x = left + i*80
            self.create_rectangle(x, 4, x+12, 16, fill=color, outline="")
            self.create_text(x+18, 10, text=name, fill=c["text"], anchor="w", font=("TkDefaultFont", 10))
        span = (right-left)/len(self.report)
        bar = min(24, span*.25)
        for i, row in enumerate(self.report):
            center = left + span*(i+.5)
            for j, key in enumerate(("false_acceptance_rate", "false_rejection_rate")):
                value = row[key]
                if value is None:
                    continue
                x = center + (j-1)*bar
                y = bottom - (bottom-top)*value
                self.create_rectangle(x+1, y, x+bar-1, bottom, fill=colors[j], outline="")
            self.create_text(center, bottom+16, text=f"{row['threshold']:.3g}", fill=c["muted"],
                             font=("TkDefaultFont", 9))
        self.create_text(right, h-5, text="Match threshold", fill=c["muted"], anchor="se",
                         font=("TkDefaultFont", 9))


class EvaluationView(Page):
    def __init__(self, app):
        super().__init__(app, "Evaluation", "Measure matching performance on a consented, labeled local dataset.")
        self.events = queue.Queue()
        self.cancel_event = threading.Event()
        self.running = False
        self.timer = None
        self.report = getattr(app, "evaluation_report", [])
        setup = self.card()
        self.heading(setup, "Evaluation dataset", "Select a CSV with path, person_id and split columns.")
        self.path = tk.StringVar()
        row = tk.Frame(setup, bg=self.c["panel"])
        row.pack(fill="x", pady=(0, 10))
        tk.Entry(row, textvariable=self.path, bg=self.c["field"], fg=self.c["text"],
                 insertbackground=self.c["text"], relief="flat", bd=0, highlightthickness=1,
                 highlightbackground=self.c["line"], highlightcolor=self.c["accent"], font=("TkDefaultFont", 11)).pack(
                     side="left", fill="x", expand=True, ipady=8, padx=(0, 8))
        self.button(row, "Browse", self.browse, icon="folder").pack(side="left")
        self.label(setup, "Thresholds to evaluate", bold=True).pack(anchor="w")
        self.thresholds = tk.StringVar(value="0.35, 0.45, 0.55")
        tk.Entry(setup, textvariable=self.thresholds, bg=self.c["field"], fg=self.c["text"],
                 insertbackground=self.c["text"], relief="flat", bd=0, highlightthickness=1,
                 highlightbackground=self.c["line"], highlightcolor=self.c["accent"], font=("TkDefaultFont", 11)).pack(
                     fill="x", ipady=7, pady=(4, 8))
        self.consent = tk.BooleanVar(value=False)
        tk.Checkbutton(setup, text="All dataset subjects consented to this evaluation.",
                       variable=self.consent, bg=self.c["panel"], fg=self.c["text"],
                       selectcolor=self.c["field"], activebackground=self.c["panel"],
                       bd=0, highlightthickness=1, highlightbackground=self.c["panel"], highlightcolor=self.c["accent"],
                       activeforeground=self.c["text"], font=("TkDefaultFont", 11)).pack(anchor="w")
        actions = tk.Frame(setup, bg=self.c["panel"])
        actions.pack(fill="x", pady=(10, 0))
        self.run_button = self.button(actions, "Run evaluation", self.run, True, "play")
        self.run_button.pack(side="left", padx=(0, 8))
        self.cancel_button = self.button(actions, "Cancel", self.cancel, icon="stop")
        self.cancel_button.pack(side="left")
        self.cancel_button.set_enabled(False)
        self.status = tk.StringVar(value="No evaluation running.")
        self.label(setup, "", muted=True, textvariable=self.status).pack(anchor="w", pady=(8, 0))
        self.results = tk.Frame(self.body, bg=self.c["bg"])
        self.results.pack(fill="x")
        self.render()

    def browse(self):
        path = filedialog.askopenfilename(parent=self, filetypes=[("CSV manifests", "*.csv"), ("All files", "*")])
        if path:
            self.path.set(path)

    def run(self):
        if self.running:
            return
        try:
            path = Path(self.path.get()).expanduser()
            if not self.path.get().strip() or not path.is_file():
                raise ValueError("Select an existing CSV manifest.")
            if not self.consent.get():
                raise ValueError("Confirm dataset consent before evaluation.")
            thresholds = [float(x.strip()) for x in self.thresholds.get().split(",")]
            if not thresholds or len(thresholds) > 20 or any(not -1 <= x <= 1 for x in thresholds):
                raise ValueError("Enter up to 20 thresholds between −1 and 1.")
            thresholds = sorted(set(thresholds))
            engine = self.app.engine()
        except Exception as exc:
            self.error(exc)
            return
        self.running = True
        self.cancel_event.clear()
        self.run_button.set_enabled(False)
        self.cancel_button.set_enabled(True)
        self.status.set("Starting evaluation…")
        margin = self.app.settings.ambiguity_margin

        def worker():
            try:
                report = evaluate(engine, path, thresholds, margin, self.cancel_event,
                                  lambda done, total: self.events.put(("progress", (done, total))))
                self.events.put(("done", report))
            except EvaluationCancelled:
                self.events.put(("cancelled", None))
            except Exception as exc:
                self.events.put(("error", str(exc)))

        threading.Thread(target=worker, daemon=True).start()
        self.timer = self.after(100, self.poll)

    def poll(self):
        self.timer = None
        while True:
            try:
                kind, value = self.events.get_nowait()
            except queue.Empty:
                break
            if kind == "progress":
                self.status.set(f"Processed {value[0]} of {value[1]} images")
                continue
            self.running = False
            self.run_button.set_enabled(True)
            self.cancel_button.set_enabled(False)
            if kind == "done":
                self.report = self.app.evaluation_report = value
                self.status.set("Evaluation complete. Results are held in this workspace session.")
                self.render()
            elif kind == "cancelled":
                self.status.set("Evaluation cancelled.")
            else:
                self.status.set("Evaluation failed.")
                self.error(value)
            return
        if self.running:
            self.timer = self.after(100, self.poll)

    def cancel(self):
        self.cancel_event.set()
        self.status.set("Cancelling after the current image…")
        self.cancel_button.set_enabled(False)

    def render(self):
        for child in self.results.winfo_children():
            child.destroy()
        if not self.report:
            card = self.card(self.results)
            self.heading(card, "Evaluation results")
            self.label(card, "Run an evaluation to view measured rates and the acceptance matrix.",
                       muted=True, wraplength=700, justify="left").pack(anchor="w")
            return
        chart_card = self.card(self.results)
        self.heading(chart_card, "Rates by threshold", "FAR measures accepted unknowns. FRR measures rejected genuine probes.")
        chart = RateChart(chart_card, self.c)
        chart.pack(fill="x")
        chart.show(self.report)
        detail = self.card(self.results)
        self.heading(detail, "Threshold details")
        options = [str(r["threshold"]) for r in self.report]
        index = min(range(len(self.report)), key=lambda i: abs(self.report[i]["threshold"]-self.app.settings.match_threshold))
        self.selected_index = index
        controls = tk.Frame(detail, bg=self.c["panel"])
        controls.pack(fill="x", pady=(0, 10))
        self.choice = ttk.Combobox(controls, values=options, state="readonly", width=10)
        self.choice.current(index)
        self.choice.pack(side="left", padx=(0, 8))
        self.choice.bind("<<ComboboxSelected>>", self.change_threshold)
        self.button(controls, "Use in recognition", self.use_threshold).pack(side="left")
        metrics = AdaptiveGrid(detail, self.c, min_width=155, max_columns=3)
        metrics.pack(fill="x", pady=(4, 0))
        self.metric_values = {}
        for title, key in (("FAR", "false_acceptance_rate"), ("FRR", "false_rejection_rate"),
                           ("Misidentification", "misidentification_rate")):
            tile = tk.Frame(metrics, bg=self.c["field"], padx=12, pady=10)
            self.label(tile, title, muted=True, size=10).pack(anchor="w")
            value = tk.StringVar()
            self.metric_values[key] = value
            self.label(tile, "", bold=True, size=16, textvariable=value).pack(anchor="w")
            metrics.add(tile)
        matrix = self.card(self.results)
        self.heading(matrix, "Acceptance matrix",
                     "Genuine accepted includes wrong-identity matches. Misidentification is shown separately.")
        table = tk.Frame(matrix, bg=self.c["panel"])
        table.pack(fill="x")
        for column, title in enumerate(("", "Accepted", "Rejected")):
            self.label(table, title, muted=True, bold=True).grid(row=0, column=column, sticky="w", padx=10, pady=4)
            table.columnconfigure(column, weight=1)
        self.matrix_values = {}
        for row_number, title in enumerate(("Genuine", "Unknown"), 1):
            self.label(table, title, bold=True).grid(row=row_number, column=0, sticky="w", padx=10, pady=4)
            for column in (1, 2):
                value = tk.StringVar()
                self.matrix_values[row_number, column] = value
                self.label(table, "", textvariable=value).grid(row=row_number, column=column, sticky="w", padx=10, pady=4)
        self.update_detail()

    def change_threshold(self, _=None):
        self.selected_index = self.choice.current()
        self.update_detail()

    def update_detail(self):
        row = self.report[self.selected_index]
        for key, value in self.metric_values.items():
            value.set(f"{row[key]*100:.1f}%" if row[key] is not None else "Undefined")
        counts = (row["genuine"]-row["rejected_genuine"], row["rejected_genuine"],
                  row["accepted_unknown"], row["unknown"]-row["accepted_unknown"])
        for variable, count in zip(self.matrix_values.values(), counts):
            variable.set(str(count))

    def use_threshold(self):
        try:
            self.app.apply_settings(replace(self.app.settings, match_threshold=self.report[self.selected_index]["threshold"]))
            self.status.set("Recognition threshold updated.")
        except Exception as exc:
            self.error(exc)

    def can_leave(self):
        if self.running:
            return messagebox.askyesno("Cancel evaluation?", "Leave this page and cancel the running evaluation?", parent=self)
        return True

    def on_close(self):
        self.cancel_event.set()
        if self.timer is not None:
            self.after_cancel(self.timer)
            self.timer = None
