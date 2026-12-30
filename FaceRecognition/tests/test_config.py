import tempfile
import unittest
from pathlib import Path
from config import Settings, load_settings, save_settings


class SettingsTests(unittest.TestCase):
    def test_round_trip(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "settings.json"
            settings = Settings(theme="Light", camera_index=2)
            save_settings(settings, path)
            self.assertEqual(load_settings(path), settings)

    def test_invalid_settings(self):
        for settings in (Settings(match_threshold=2), Settings(detection_threshold=0),
                         Settings(camera_index=-1), Settings(min_face_pixels=2),
                         Settings(ambiguity_margin=-1), Settings(theme="Other")):
            with self.assertRaises(ValueError):
                settings.validate()
