import tempfile
import threading
import unittest
from pathlib import Path
from types import SimpleNamespace
import numpy as np
from PIL import Image
from database.db_manager import Database
from ui.workspace_data import WorkspaceData
from ui.evaluation_runner import evaluate, EvaluationCancelled


class WorkspaceDataTests(unittest.TestCase):
    def test_sessions_are_distinct_from_face_logs(self):
        with tempfile.TemporaryDirectory() as tmp:
            db = Database(Path(tmp) / "test.sqlite3")
            workspace = WorkspaceData(db)
            db.log(None, None)
            self.assertEqual(workspace.counts(), (0, 0, 0))
            workspace.record_session("Image")
            workspace.record_session("Live")
            self.assertEqual(workspace.counts(), (0, 0, 2))
            workspace.clear_activity()
            self.assertEqual(workspace.counts(), (0, 0, 0))
            self.assertEqual(db.recent_logs(), [])

    def test_evaluation_uses_labeled_probes_and_supports_cancel(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name, value in (("enroll", 10), ("test", 20), ("unknown", 30)):
                Image.new("RGB", (64, 64), (value, value, value)).save(root / f"{name}.png")
            manifest = root / "manifest.csv"
            manifest.write_text("path,person_id,split\nenroll.png,a,enroll\ntest.png,a,test\nunknown.png,b,unknown\n")
            a, b = np.zeros(512, dtype=np.float32), np.zeros(512, dtype=np.float32)
            a[0], b[1] = 1, 1
            class Engine:
                def analyze(self, image):
                    return [SimpleNamespace(embedding=b if image[0, 0, 0] == 30 else a)]
            progress = []
            cancel = threading.Event()
            report = evaluate(Engine(), manifest, [.5], .05, cancel, lambda done, total: progress.append((done, total)))
            self.assertEqual(report[0]["false_acceptance_rate"], 0)
            self.assertEqual(report[0]["false_rejection_rate"], 0)
            self.assertEqual(progress[-1], (3, 3))
            cancel.set()
            with self.assertRaises(EvaluationCancelled):
                evaluate(Engine(), manifest, [.5], .05, cancel, lambda *_: None)
