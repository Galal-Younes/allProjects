"""Recognition against the enrolled gallery only."""
from dataclasses import dataclass
import numpy as np
from config import Settings
from core.face_detector import Detection
from core.face_matcher import Match, match_face
from database.db_manager import Database


@dataclass(frozen=True)
class RecognitionResult:
    detection: Detection
    match: Match
    name: str | None

    @property
    def label(self) -> str:
        score = f" {self.match.score:.2f}" if self.match.score is not None else ""
        return f"{self.name or 'Unknown Person'}{score}"


class Recognition:
    def __init__(self, database: Database, settings: Settings):
        self.database = database
        self.settings = settings

    def gallery(self) -> tuple[dict[int, list[np.ndarray]], dict[int, str]]:
        return self.database.embeddings(), {p["id"]: p["full_name"] for p in self.database.people()}

    def compare(self, faces, gallery, names) -> list[RecognitionResult]:
        results = []
        for face in faces:
            match = (match_face(face.embedding, gallery, self.settings.match_threshold,
                                self.settings.ambiguity_margin) if face.embedding is not None
                     else Match(None, None, getattr(face, "quality_issue", None) or "Face quality insufficient"))
            results.append(RecognitionResult(face.detection, match, names.get(match.person_id)))
        return results

    def log_results(self, results: list[RecognitionResult]) -> None:
        for result in results:
            self.database.log(result.match.person_id, result.match.score)
