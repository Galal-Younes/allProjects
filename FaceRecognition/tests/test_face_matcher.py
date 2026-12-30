import unittest
import numpy as np
from core.face_matcher import cosine_similarity, match_face, normalize
from tests.test_database import vector


class MatcherTests(unittest.TestCase):
    def test_cosine(self):
        self.assertAlmostEqual(cosine_similarity(vector() * 4, vector()), 1)
        self.assertAlmostEqual(cosine_similarity(vector(), vector(1)), 0)
        self.assertAlmostEqual(cosine_similarity(vector(), -vector()), -1)

    def test_invalid_vectors(self):
        for bad in (np.zeros(512), np.zeros(3), np.full(512, np.inf)):
            with self.assertRaises(ValueError):
                normalize(bad)

    def test_match_and_reject(self):
        gallery = {1: [vector(), vector()], 2: [vector(1)]}
        self.assertEqual(match_face(vector(), gallery, .5, .05).person_id, 1)
        self.assertIsNone(match_face(vector(2), gallery, .5, .05).person_id)
        self.assertIsNone(match_face(vector(), {}, .5, .05).score)

    def test_ambiguity(self):
        query = normalize(vector() + vector(1))
        match = match_face(query, {1: [vector()], 2: [vector(1)]}, .5, .05)
        self.assertIsNone(match.person_id)
        self.assertEqual(match.reason, "Ambiguous match")

    def test_centroid_uses_all_samples(self):
        query = normalize(vector() + vector(1))
        result = match_face(query, {1: [vector(), vector(1)]}, .9, .05)
        self.assertEqual(result.person_id, 1)
