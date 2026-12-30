"""Evaluate a consented, labeled CSV without altering the application database."""
import argparse
import csv
from dataclasses import asdict
import json
from pathlib import Path
from config import Settings
from core.face_matcher import match_face
from core.image_processor import load_image
from evaluation.metrics import Metrics


def read_manifest(path: Path) -> list[tuple[Path, str, str]]:
    with path.open(newline="", encoding="utf-8-sig") as handle:
        reader = csv.DictReader(handle)
        if not reader.fieldnames or not {"path", "person_id", "split"} <= set(reader.fieldnames):
            raise ValueError("CSV must have path, person_id, and split columns.")
        rows = []
        for line, row in enumerate(reader, 2):
            file, identity, split = (row[key].strip() for key in ("path", "person_id", "split"))
            if not file or not identity or split not in {"enroll", "test", "unknown"}:
                raise ValueError(f"Invalid manifest row {line}.")
            rows.append(((path.parent / file).resolve(), identity, split))
    enrolled = {identity for _, identity, split in rows if split == "enroll"}
    if not enrolled or not any(s == "test" for _, _, s in rows) or not any(s == "unknown" for _, _, s in rows):
        raise ValueError("Provide enrollment, genuine test, and unknown test images.")
    if any((split == "test" and identity not in enrolled) or
           (split == "unknown" and identity in enrolled) for _, identity, split in rows):
        raise ValueError("Test identities must be enrolled and unknown identities must be held out.")
    paths = [file for file, _, _ in rows]
    if len(set(paths)) != len(paths):
        raise ValueError("Each image must appear only once in the manifest.")
    return rows


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--thresholds", type=float, nargs="+", default=[0.35, 0.45, 0.55])
    parser.add_argument("--margin", type=float, default=0.05)
    args = parser.parse_args()
    try:
        settings = Settings(ambiguity_margin=args.margin)
        settings.validate()
        if any(not -1 <= t <= 1 for t in args.thresholds):
            raise ValueError("Thresholds must be between -1 and 1.")
        rows = read_manifest(args.manifest)
        from core.engine import FaceEngine
        engine = FaceEngine(settings)
        gallery = {}
        identities = {}
        queries = []
        for path, identity, split in rows:
            faces = engine.analyze(load_image(str(path)))
            if len(faces) != 1 or faces[0].embedding is None:
                raise ValueError(f"{path.name}: expected exactly one face passing the quality checks.")
            vector = faces[0].embedding
            if split == "enroll":
                person_id = identities.setdefault(identity, len(identities))
                gallery.setdefault(person_id, []).append(vector)
            else:
                queries.append((None if split == "unknown" else identity, vector))
        report = []
        for threshold in args.thresholds:
            metrics = Metrics()
            for expected, vector in queries:
                match = match_face(vector, gallery, threshold, args.margin)
                metrics.record(identities[expected] if expected is not None else None, match.person_id)
            report.append({"threshold": threshold, "margin": args.margin, **asdict(metrics), **metrics.rates()})
        print(json.dumps(report, indent=2))
        return 0
    except Exception as exc:
        parser.exit(1, f"Evaluation failed: {exc}\n")


if __name__ == "__main__":
    raise SystemExit(main())
