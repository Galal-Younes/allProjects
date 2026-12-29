"""Normalized cosine matching with an explicit rejection and ambiguity rule."""
from dataclasses import dataclass
from typing import Mapping, Sequence
import numpy as np

EMBEDDING_DIM = 512


def normalize(vector: np.ndarray) -> np.ndarray:
    array = np.asarray(vector, dtype=np.float32)
    if array.shape != (EMBEDDING_DIM,) or not np.isfinite(array).all():
        raise ValueError("Embedding must contain 512 finite values.")
    norm = float(np.linalg.norm(array))
    if not np.isfinite(norm) or norm < 1e-8:
        raise ValueError("Embedding has an invalid length.")
    return array / norm


def cosine_similarity(first: np.ndarray, second: np.ndarray) -> float:
    return float(np.clip(np.dot(normalize(first), normalize(second)), -1, 1))


@dataclass(frozen=True)
class Match:
    person_id: int | None
    score: float | None
    reason: str


def match_face(embedding: np.ndarray, samples: Mapping[int, Sequence[np.ndarray]],
               threshold: float, margin: float) -> Match:
    if not -1 <= threshold <= 1 or not 0 <= margin <= 2:
        raise ValueError("Invalid matching settings.")
    query = normalize(embedding)
    scores = []
    for person_id, vectors in samples.items():
        if not vectors:
            continue
        centroid = normalize(np.mean([normalize(v) for v in vectors], axis=0))
        scores.append((float(np.clip(np.dot(query, centroid), -1, 1)), person_id))
    if not scores:
        return Match(None, None, "No enrolled profiles")
    scores.sort(reverse=True)
    best, person_id = scores[0]
    if best < threshold:
        return Match(None, best, "Below threshold")
    if len(scores) > 1 and (best == scores[1][0] or best - scores[1][0] < margin):
        return Match(None, best, "Ambiguous match")
    return Match(person_id, best, "Matched")
