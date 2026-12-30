import tempfile
import unittest
from pathlib import Path
from evaluation.metrics import Metrics
from evaluation.evaluate_model import read_manifest


class EvaluationTests(unittest.TestCase):
    def test_rates_distinguish_rejection_and_wrong_identity(self):
        metrics = Metrics()
        for expected, predicted in [("a", "a"), ("a", None), ("a", "b"), (None, "a"), (None, None)]:
            metrics.record(expected, predicted)
        rates = metrics.rates()
        self.assertEqual(rates["false_acceptance_rate"], .5)
        self.assertAlmostEqual(rates["false_rejection_rate"], 1 / 3)
        self.assertAlmostEqual(rates["misidentification_rate"], 1 / 3)
        self.assertAlmostEqual(rates["false_negative_identification_rate"], 2 / 3)
        self.assertIsNone(Metrics().rates()["false_acceptance_rate"])

    def test_manifest_prevents_identity_and_image_leakage(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "manifest.csv"
            path.write_text("path,person_id,split\na.jpg,a,enroll\nb.jpg,a,test\nc.jpg,c,unknown\n")
            self.assertEqual(len(read_manifest(path)), 3)
            path.write_text("path,person_id,split\na.jpg,a,enroll\nb.jpg,a,test\nc.jpg,a,unknown\n")
            with self.assertRaises(ValueError):
                read_manifest(path)
