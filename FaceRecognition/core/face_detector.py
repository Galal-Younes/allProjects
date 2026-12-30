"""InsightFace detector adapter. Coordinates use the original image."""
from dataclasses import dataclass
import numpy as np


@dataclass(frozen=True)
class Detection:
    box: tuple[int, int, int, int]
    landmarks: np.ndarray
    confidence: float

    @property
    def size(self) -> int:
        x1, y1, x2, y2 = self.box
        return min(x2 - x1, y2 - y1)


class FaceDetector:
    def __init__(self, detector):
        self.detector = detector

    def detect(self, image: np.ndarray) -> list[Detection]:
        boxes, points = self.detector.detect(image, max_num=0, metric="default")
        if points is None:
            return []
        height, width = image.shape[:2]
        faces = []
        for box, landmarks in zip(boxes, points):
            x1, y1, x2, y2 = map(int, box[:4])
            clipped = (max(0, x1), max(0, y1), min(width, x2), min(height, y2))
            if clipped[2] > clipped[0] and clipped[3] > clipped[1]:
                faces.append(Detection(clipped, np.asarray(landmarks, dtype=np.float32), float(box[4])))
        return faces
