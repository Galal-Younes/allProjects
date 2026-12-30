"""Opt-in desktop navigation smoke test. Requires a graphical display."""
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch


@unittest.skipUnless(os.environ.get("FACE_UI_TESTS") == "1", "Enable with FACE_UI_TESTS=1")
class DesktopSmokeTests(unittest.TestCase):
    def test_navigation_and_theme(self):
        import tkinter as tk
        import numpy as np
        from config import Settings
        from database.db_manager import Database
        from ui.app import Application, PAGES
        with tempfile.TemporaryDirectory() as tmp:
            db = Database(Path(tmp) / "ui.sqlite3")
            with patch("ui.app.Database", return_value=db), \
                 patch("ui.app.load_settings", return_value=Settings()), \
                 patch("ui.app.save_settings"):
                root = tk.Tk()
                app = Application(root)
                try:
                    for page in PAGES:
                        app.navigate(page)
                        root.update()
                        self.assertEqual(app.current, page)
                    app.navigate("Register Person")
                    app.page.preview.show(np.zeros((80, 120, 3), dtype=np.uint8))
                    root.update()
                    app.navigate("Settings / About")
                    app.apply_settings(Settings(theme="Light"))
                    root.update()
                    self.assertEqual(app.settings.theme, "Light")
                finally:
                    app.close()
