import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from config import Settings
from database.db_manager import Database
from modules.recognition import Recognition
from tests.test_database import vector


class RecognitionTests(unittest.TestCase):
    def test_multiple_faces_and_unknown(self):
        with tempfile.TemporaryDirectory() as tmp:
            db = Database(Path(tmp) / "test.sqlite3")
            person = db.add_person("Test profile", [vector()])
            service = Recognition(db, Settings())
            gallery, names = service.gallery()
            faces = [SimpleNamespace(detection=None, embedding=v) for v in (vector(), vector(1), None)]
            results = service.compare(faces, gallery, names)
            self.assertEqual(results[0].match.person_id, person)
            self.assertEqual(results[0].name, "Test profile")
            self.assertIsNone(results[1].name)
            self.assertEqual(results[2].match.reason, "Face quality insufficient")
            service.log_results(results)
            self.assertEqual(len(db.recent_logs()), 3)
