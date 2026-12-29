import tkinter as tk
from tkinter import ttk, messagebox
from ui.common import Page
from ui.design import SlimScrollbar


class PeopleView(Page):
    def __init__(self, app):
        super().__init__(app, "People Database", "Manage enrolled profiles and their locally stored samples.")
        card = self.card()
        self.heading(card, "Enrolled profiles", "Search by name, then select a profile to view or manage it.")
        self.search = tk.StringVar()
        self.label(card, "Search profiles", bold=True).pack(anchor="w")
        tk.Entry(card, textvariable=self.search, bg=self.c["field"], fg=self.c["text"],
                 insertbackground=self.c["text"], relief="flat", bd=0, highlightthickness=1,
                 highlightbackground=self.c["line"], highlightcolor=self.c["accent"], font=("TkDefaultFont", 11)).pack(
                     fill="x", ipady=8, pady=(5, 12))
        table = tk.Frame(card, bg=self.c["panel"])
        table.pack(fill="x")
        self.tree = ttk.Treeview(table, columns=("name", "samples", "created"), show="headings", height=4,
                                 selectmode="browse")
        for key, title, width in (("name", "Full name", 240), ("samples", "Samples", 80),
                                  ("created", "Registered (UTC)", 200)):
            self.tree.heading(key, text=title)
            self.tree.column(key, width=width, minwidth=65, stretch=True)
        scroll = SlimScrollbar(table, self.c, self.tree.yview)
        scroll.pack(side="right", fill="y")
        self.tree.configure(yscrollcommand=scroll.set)
        self.tree.pack(side="left", fill="x", expand=True)
        self.empty = tk.StringVar()
        self.label(card, "", muted=True, textvariable=self.empty).pack(anchor="w", pady=(7, 0))
        row = tk.Frame(card, bg=self.c["panel"])
        row.pack(fill="x", pady=(10, 0))
        self.details_button = self.button(row, "View details", self.details)
        self.details_button.pack(side="left", padx=(0, 7))
        self.add_button = self.button(row, "Add samples", self.add, True, "add")
        self.add_button.pack(side="left", padx=(0, 7))
        self.delete_button = self.button(row, "Delete profile", self.delete, icon="trash")
        self.delete_button.pack(side="left")
        self.tree.bind("<<TreeviewSelect>>", lambda _: self.update_actions())
        self.search.trace_add("write", lambda *_: self.refresh())
        self.refresh()

    def refresh(self):
        self.tree.delete(*self.tree.get_children())
        self.records = {p["id"]: p for p in self.app.people.search(self.search.get())}
        for p in self.records.values():
            self.tree.insert("", "end", iid=str(p["id"]), values=(p["full_name"], p["samples"], p["created_at"]))
        self.tree.configure(height=min(12, max(4, len(self.records))))
        self.empty.set(f"{len(self.records)} profiles shown" if self.records else
                       "No matching profiles." if self.search.get() else "No profiles enrolled yet.")
        self.update_actions()

    def update_actions(self):
        for button in (self.details_button, self.add_button, self.delete_button):
            button.set_enabled(bool(self.tree.selection()))

    def selected(self):
        selection = self.tree.selection()
        return self.records[int(selection[0])] if selection else None

    def details(self):
        p = self.selected()
        if p:
            messagebox.showinfo("Profile details", f"Name: {p['full_name']}\nProfile ID: {p['id']}\n"
                                f"Registered (UTC): {p['created_at']}\nSamples: {p['samples']}", parent=self)

    def add(self):
        p = self.selected()
        if p:
            self.app.navigate("Register Person", person=p)

    def delete(self):
        p = self.selected()
        if p and messagebox.askyesno("Delete profile", f"Delete {p['full_name']} and all associated embeddings and logs?",
                                    parent=self, icon="warning"):
            try:
                self.app.people.delete(p["id"], confirmed=True)
                self.refresh()
                messagebox.showinfo("Profile deleted", "The profile and associated records were removed.", parent=self)
            except Exception as exc:
                self.error(exc)
