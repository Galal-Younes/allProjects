import tempfile
import unittest
from pathlib import Path
from database.db_manager import Database
from modules.registration import Registration
from modules.people_manager import PeopleManager
from tests.test_database import vector


class RegistrationTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db = Database(Path(self.temp.name) / "test.sqlite3")
        self.service = Registration(self.db)

    def tearDown(self):
        self.temp.cleanup()

    def test_selection_requires_explicit_choice_for_multiple_faces(self):
        faces = [vector(), vector(1)]
        with self.assertRaises(ValueError):
            self.service.select_sample(faces, None, lambda face: face)
        self.assertEqual(self.service.select_sample(faces, 1, lambda face: face)[1], 1)
        with self.assertRaises(ValueError):
            self.service.select_sample([], None, lambda face: face)
        with self.assertRaises(ValueError):
            self.service.select_sample(faces, 3, lambda face: face)

    def test_consent_and_additional_samples(self):
        with self.assertRaises(ValueError):
            self.service.save("Example", [vector()], False)
        self.assertEqual(self.db.people(), [])
        person = self.service.save("Example", [vector()], True)
        self.service.save("Example", [vector(1)], True, person)
        self.assertEqual(self.db.people()[0]["samples"], 2)
        with self.assertRaises(ValueError):
            PeopleManager(self.db).delete(person, False)
        self.assertTrue(PeopleManager(self.db).delete(person, True))
