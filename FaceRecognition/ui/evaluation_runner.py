"""Run the existing evaluation metrics for the desktop without changing the gallery."""
from dataclasses import asdict
from pathlib import Path
from core.face_matcher import match_face
from core.image_processor import load_image
from evaluation.evaluate_model import read_manifest
from evaluation.metrics import Metrics


class EvaluationCancelled(Exception):
    pass


def evaluate(engine, manifest: Path, thresholds, margin, cancel, progress):
    rows = read_manifest(manifest)
    identities, gallery, probes = {}, {}, []
    for index, (path, identity, split) in enumerate(rows):
        if cancel.is_set():
            raise EvaluationCancelled()
        faces = engine.analyze(load_image(str(path)))
        if len(faces) != 1 or faces[0].embedding is None:
            raise ValueError(f"{path.name}: expected exactly one face passing the quality checks.")
        if split == "enroll":
            person = identities.setdefault(identity, len(identities))
            gallery.setdefault(person, []).append(faces[0].embedding)
        else:
            probes.append((None if split == "unknown" else identity, faces[0].embedding))
        progress(index + 1, len(rows))
    report = []
    for threshold in thresholds:
        if cancel.is_set():
            raise EvaluationCancelled()
        metrics = Metrics()
        for expected, vector in probes:
            match = match_face(vector, gallery, threshold, margin)
            metrics.record(identities[expected] if expected is not None else None, match.person_id)
        report.append({"threshold": threshold, "margin": margin, **asdict(metrics), **metrics.rates()})
    return report
