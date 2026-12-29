import importlib.util
import unittest
import numpy as np
from core.face_detector import Detection
from core.quality import quality_issue


class QualityTests(unittest.TestCase):
    def setUp(self):
        self.face = Detection((0, 0, 100, 100), np.zeros((5, 2), dtype=np.float32), 1.0)

    def test_size_checked_before_processing(self):
        self.assertEqual(quality_issue(np.zeros((100, 100, 3), dtype=np.uint8), self.face, 101), "Face too small")

    @unittest.skipUnless(importlib.util.find_spec("cv2"), "OpenCV required")
    def test_dark_blurred_and_detailed_crops(self):
        dark = np.zeros((100, 100, 3), dtype=np.uint8)
        flat = np.full_like(dark, 120)
        detail = np.random.default_rng(42).integers(60, 180, dark.shape, dtype=np.uint8)
        self.assertEqual(quality_issue(dark, self.face, 48), "Face too dark or bright")
        self.assertEqual(quality_issue(flat, self.face, 48), "Face may be blurred")
        self.assertIsNone(quality_issue(detail, self.face, 48))
