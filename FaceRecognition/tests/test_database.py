import tempfile
import unittest
from pathlib import Path
import numpy as np
from core.face_matcher import EMBEDDING_DIM
from database.db_manager import Database, serialize_embedding, deserialize_embedding


def vector(index=0):
    v = np.zeros(EMBEDDING_DIM, dtype=np.float32)
    v[index] = 1
    return v


class DatabaseTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db = Database(Path(self.temp.name) / "test.sqlite3")

    def tearDown(self):
        self.temp.cleanup()

    def test_round_trip(self):
        np.testing.assert_array_equal(deserialize_embedding(serialize_embedding(vector())), vector())
        with self.assertRaises(ValueError):
            deserialize_embedding(b"broken")
        with self.assertRaises(ValueError):
            serialize_embedding(np.full(EMBEDDING_DIM, np.nan))

    def test_add_search_samples_and_delete(self):
        person = self.db.add_person("  Example Person  ", [vector()])
        self.db.add_samples(person, [vector(1)])
        self.assertEqual(self.db.people("EXAMPLE")[0]["samples"], 2)
        self.assertEqual(len(self.db.embeddings()[person]), 2)
        self.db.log(person, 0.8)
        self.db.log(None, None)
        self.assertTrue(self.db.delete_person(person))
        self.assertEqual(self.db.people(), [])
        self.assertEqual(self.db.embeddings(), {})
        self.assertEqual(len(self.db.recent_logs()), 1)
        self.assertFalse(self.db.delete_person(person))

    def test_invalid_enrollment_is_atomic(self):
        with self.assertRaises(ValueError):
            self.db.add_person("", [vector()])
        with self.assertRaises(ValueError):
            self.db.add_person("Example", [])
        with self.assertRaises(ValueError):
            self.db.add_person("Example", [vector(), np.zeros(3)])
        self.assertEqual(self.db.people(), [])
        with self.assertRaises(ValueError):
            self.db.add_samples(999, [vector()])

    def test_model_separation(self):
        self.db.add_person("Example", [vector()], model_id="other")
        self.assertEqual(self.db.embeddings(), {})
        self.assertEqual(len(self.db.embeddings("other")), 1)
