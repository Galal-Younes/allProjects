"""Conservative image-quality checks for a detected face crop."""
import numpy as np
from core.face_detector import Detection


def quality_issue(image: np.ndarray, face: Detection, min_size: int) -> str | None:
    if face.size < min_size:
        return "Face too small"
    import cv2
    x1, y1, x2, y2 = face.box
    crop = image[y1:y2, x1:x2]
    if crop.size == 0:
        return "Invalid face crop"
    gray = cv2.cvtColor(cv2.resize(crop, (112, 112)), cv2.COLOR_BGR2GRAY)
    if float(gray.mean()) < 25 or float(gray.mean()) > 230:
        return "Face too dark or bright"
    if float(cv2.Laplacian(gray, cv2.CV_64F).var()) < 15:
        return "Face may be blurred"
    return None
