"""InsightFace aligns five landmarks before running the recognition model."""
import numpy as np
from core.face_detector import Detection
from core.face_matcher import normalize


class FaceEncoder:
    def __init__(self, recognizer):
        self.recognizer = recognizer

    def encode(self, image: np.ndarray, detection: Detection) -> np.ndarray:
        from insightface.app.common import Face
        face = Face(bbox=np.asarray(detection.box, dtype=np.float32), kps=detection.landmarks)
        self.recognizer.get(image, face)
        return normalize(face.embedding)
