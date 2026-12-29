"""Opt-in UI workflow tests with isolated storage and a simulated camera/model."""
import os
from pathlib import Path
import tempfile
import time
import unittest
from unittest.mock import Mock, patch
import numpy as np


@unittest.skipUnless(os.environ.get("FACE_UI_TESTS") == "1", "Enable with FACE_UI_TESTS=1")
class DesktopWorkflowTests(unittest.TestCase):
    def test_enroll_recognize_and_delete(self):
        import tkinter as tk
        from PIL import Image
        from config import Settings
        from core.engine import FaceResult
        from core.face_detector import Detection
        from database.db_manager import Database
        from ui.app import Application

        vector = np.zeros(512, dtype=np.float32)
        vector[0] = 1
        other = np.zeros(512, dtype=np.float32)
        other[1] = 1
        faces = [Detection((0, 0, 60, 60), np.zeros((5, 2)), .9),
                 Detection((65, 0, 125, 60), np.zeros((5, 2)), .9)]
        engine = Mock()
        engine.detect.return_value = faces
        engine.encode.return_value = vector
        engine.analyze.return_value = [FaceResult(faces[0], vector), FaceResult(faces[1], other)]

        with tempfile.TemporaryDirectory() as tmp:
            db = Database(Path(tmp) / "test.sqlite3")
            image_path = Path(tmp) / "texture.png"
            Image.fromarray(np.random.default_rng(1).integers(0, 256, (80, 140, 3), dtype=np.uint8)).save(image_path)
            with patch("ui.app.Database", return_value=db), patch("ui.app.load_settings", return_value=Settings()), \
                 patch("ui.app.save_settings"), patch("tkinter.messagebox.showinfo"), \
                 patch("tkinter.messagebox.askyesno", return_value=True), patch("tkinter.messagebox.showerror", side_effect=AssertionError):
                root = tk.Tk()
                app = Application(root)
                app._engine = engine
                callback_errors = []
                root.report_callback_exception = lambda *args: callback_errors.append(args)
                try:
                    app.navigate("Register Person")
                    page = app.page
                    page.name.set("Test participant")
                    page.analyze(np.zeros((80, 140, 3), dtype=np.uint8))
                    self.assertIsNone(page.selected)
                    page.select(1)
                    self.assertFalse(page.add_button.enabled)
                    page.consent.set(True)
                    self.assertTrue(page.add_button.enabled)
                    page.add_sample()
                    self.assertTrue(page.save_button.enabled)
                    page.save()
                    self.assertEqual(app.current, "People Database")
                    self.assertEqual(db.people()[0]["samples"], 1)

                    app.navigate("Image Recognition")
                    with patch("ui.image_view.filedialog.askopenfilename", return_value=str(image_path)):
                        app.page.choose()
                    self.assertIn("Test participant", app.page.status.get())
                    self.assertIn("Unknown Person", app.page.status.get())
                    self.assertEqual(app.workspace.counts(), (1, 1, 1))
                    app.page.clear()
                    self.assertFalse(app.page.clear_button.enabled)

                    app.navigate("Live Recognition")
                    camera = Mock()
                    camera.isOpened.return_value = True
                    camera.read.return_value = (True, np.zeros((80, 140, 3), dtype=np.uint8))
                    with patch("cv2.VideoCapture", return_value=camera):
                        app.page.start()
                        stream = app.page.stream.stream
                        deadline = time.monotonic() + 5
                        while not app.page.session_recorded and time.monotonic() < deadline:
                            root.update()
                            time.sleep(.02)
                        self.assertTrue(app.page.session_recorded)
                        app.page.stop()
                        stream.thread.join(timeout=5)
                    camera.release.assert_called_once()
                    self.assertEqual(app.workspace.counts(), (1, 1, 2))

                    app.navigate("People Database")
                    person_id = db.people()[0]["id"]
                    app.page.tree.selection_set(str(person_id))
                    root.update()
                    with patch("tkinter.messagebox.askyesno", return_value=False):
                        app.page.delete()
                    self.assertEqual(len(db.people()), 1)
                    app.page.delete()
                    self.assertEqual(db.people(), [])
                    self.assertEqual(db.recent_logs()[0]["result"], "Unknown")

                    for name, value in (("enroll", 10), ("probe", 20), ("unknown", 30)):
                        Image.new("RGB", (64, 64), (value, value, value)).save(Path(tmp) / f"{name}.png")
                    manifest = Path(tmp) / "manifest.csv"
                    manifest.write_text("path,person_id,split\nenroll.png,a,enroll\nprobe.png,a,test\nunknown.png,b,unknown\n")
                    engine.analyze.side_effect = lambda image: [
                        FaceResult(faces[0], other if image[0, 0, 0] == 30 else vector)]
                    app.navigate("Evaluation")
                    app.page.path.set(str(manifest))
                    app.page.consent.set(True)
                    app.page.run()
                    deadline = time.monotonic() + 5
                    while app.page.running and time.monotonic() < deadline:
                        root.update()
                        time.sleep(.02)
                    self.assertFalse(app.page.running)
                    self.assertTrue(app.page.report)
                    self.assertEqual(app.page.metric_values["false_acceptance_rate"].get(), "0.0%")
                    self.assertEqual(app.page.matrix_values[1, 1].get(), "1")
                    app.page.choice.current(0)
                    app.page.change_threshold()
                    app.page.use_threshold()
                    self.assertEqual(app.settings.match_threshold, .35)

                    app.toggle_theme()
                    root.update()
                    self.assertEqual(app.settings.theme, "Light")
                    app.toggle_theme()
                    root.update()
                    self.assertEqual(app.settings.theme, "Dark")
                    self.assertEqual(callback_errors, [])
                finally:
                    app.close()
