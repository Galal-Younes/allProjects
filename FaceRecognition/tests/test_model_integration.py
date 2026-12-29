"""Opt-in checks using installed pretrained models and optional consented data."""
import os
import unittest
import numpy as np
from config import Settings


@unittest.skipUnless(os.environ.get("FACE_MODEL_TESTS") == "1", "Enable with FACE_MODEL_TESTS=1")
class ModelIntegrationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        from core.engine import FaceEngine
        cls.engine = FaceEngine(Settings())

    def test_blank_image_has_no_faces(self):
        image = np.zeros((480, 640, 3), dtype=np.uint8)
        self.assertEqual(self.engine.analyze(image), [])

    def test_alignment_and_encoder_on_synthetic_texture(self):
        # This checks inference wiring only. It does not measure recognition.
        from insightface.utils.face_align import arcface_dst
        from core.face_detector import Detection
        image = np.random.default_rng(42).integers(60, 180, (112, 112, 3), dtype=np.uint8)
        face = Detection((0, 0, 112, 112), arcface_dst.copy(), 1.0)
        embedding = self.engine.encode(image, face)
        self.assertEqual(embedding.shape, (512,))
        self.assertTrue(np.isfinite(embedding).all())
        self.assertAlmostEqual(float(np.linalg.norm(embedding)), 1.0, places=5)

    @unittest.skipUnless(os.environ.get("FACE_CONSENTED_IMAGE"), "Provide a consented image path")
    def test_consented_image_encoding(self):
        from core.image_processor import load_image
        image = load_image(os.environ["FACE_CONSENTED_IMAGE"])
        results = self.engine.analyze(image)
        self.assertTrue(results, "Expected at least one face")
        for result in results:
            self.assertIsNotNone(result.embedding)
            self.assertEqual(result.embedding.shape, (512,))
            self.assertAlmostEqual(float(np.linalg.norm(result.embedding)), 1.0, places=5)
