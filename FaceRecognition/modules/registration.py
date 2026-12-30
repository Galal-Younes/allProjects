"""Consent-gated enrollment. Only explicitly selected embeddings are retained."""
import numpy as np
from core.face_matcher import normalize
from database.db_manager import Database


class Registration:
    def __init__(self, database: Database):
        self.database = database

    def select_sample(self, detections, index: int | None, encode) -> np.ndarray:
        if not detections:
            raise ValueError("No face detected. Try a clearer image.")
        if index is None:
            if len(detections) != 1:
                raise ValueError("Select the consenting person's face.")
            index = 0
        if not 0 <= index < len(detections):
            raise ValueError("Select a valid face.")
        return normalize(encode(detections[index]))

    def save(self, name: str, samples: list[np.ndarray], consent: bool,
             person_id: int | None = None) -> int:
        if not consent:
            raise ValueError("Explicit consent is required before saving.")
        if not name.strip():
            raise ValueError("Enter the person's full name.")
        if person_id is None:
            return self.database.add_person(name, samples)
        self.database.add_samples(person_id, samples)
        return person_id
