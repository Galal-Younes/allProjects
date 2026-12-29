"""Local-only model initialization and replaceable inference facade."""
from dataclasses import dataclass
import os
import numpy as np
from config import DATA_DIR, MODEL_DIR, ROOT, Settings
from core.face_detector import Detection, FaceDetector
from core.face_encoder import FaceEncoder
from core.quality import quality_issue


@dataclass(frozen=True)
class FaceResult:
    detection: Detection
    embedding: np.ndarray | None
    quality_issue: str | None = None


class FaceEngine:
    def __init__(self, settings: Settings):
        required = ("det_10g.onnx", "w600k_r50.onnx")
        missing = [name for name in required if not (MODEL_DIR / name).is_file()]
        if missing:
            raise RuntimeError("Missing local models: " + ", ".join(missing) +
                               ". See models/README.md for setup.")
        try:
            # InsightFace imports Albumentations, which otherwise checks PyPI.
            os.environ["NO_ALBUMENTATIONS_UPDATE"] = "1"
            os.environ.setdefault("MPLCONFIGDIR", str(DATA_DIR / ".cache" / "matplotlib"))
            import onnxruntime
            onnxruntime.disable_telemetry_events()
            from insightface.app import FaceAnalysis
            analysis = FaceAnalysis(name="buffalo_l", root=str(ROOT),
                                    allowed_modules=["detection", "recognition"],
                                    providers=["CPUExecutionProvider"])
            analysis.prepare(ctx_id=-1, det_thresh=settings.detection_threshold, det_size=(640, 640))
            self.detector = FaceDetector(analysis.models["detection"])
            self.encoder = FaceEncoder(analysis.models["recognition"])
        except Exception as exc:
            raise RuntimeError(f"Could not initialize InsightFace models: {exc}") from exc
        self.min_size = settings.min_face_pixels

    def detect(self, image: np.ndarray) -> list[Detection]:
        if image is None or image.ndim != 3 or image.shape[2] != 3 or image.size == 0:
            raise ValueError("Expected a nonempty BGR image.")
        return self.detector.detect(image)

    def encode(self, image: np.ndarray, face: Detection) -> np.ndarray:
        issue = quality_issue(image, face, self.min_size)
        if issue:
            raise ValueError(f"{issue}. Use a closer, clearer image.")
        return self.encoder.encode(image, face)

    def analyze(self, image: np.ndarray) -> list[FaceResult]:
        results = []
        for face in self.detect(image):
            issue = quality_issue(image, face, self.min_size)
            vector = None if issue else self.encoder.encode(image, face)
            results.append(FaceResult(face, vector, issue))
        return results
