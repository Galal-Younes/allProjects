"""Local paths and application settings."""
from dataclasses import asdict, dataclass, fields
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent
DATA_DIR = ROOT / "data"
DB_PATH = DATA_DIR / "faces.sqlite3"
SETTINGS_PATH = DATA_DIR / "settings.json"
MODEL_DIR = ROOT / "models" / "buffalo_l"


@dataclass(frozen=True)
class Settings:
    match_threshold: float = 0.45
    ambiguity_margin: float = 0.05
    detection_threshold: float = 0.5
    min_face_pixels: int = 48
    camera_index: int = 0
    theme: str = "Dark"

    def validate(self) -> None:
        if not -1 <= self.match_threshold <= 1:
            raise ValueError("Similarity threshold must be between -1 and 1.")
        if not 0 <= self.ambiguity_margin <= 2:
            raise ValueError("Ambiguity margin must be between 0 and 2.")
        if not 0 < self.detection_threshold <= 1:
            raise ValueError("Detection threshold must be greater than 0 and at most 1.")
        if not 16 <= self.min_face_pixels <= 4096 or self.camera_index < 0:
            raise ValueError("Use a face size of at least 16 pixels and a nonnegative camera index.")
        if self.theme not in ("Dark", "Light"):
            raise ValueError("Theme must be Dark or Light.")


def load_settings(path: Path = SETTINGS_PATH) -> Settings:
    if not path.exists():
        return Settings()
    raw = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(raw, dict):
        raise ValueError("Settings file must contain an object.")
    known = {field.name for field in fields(Settings)}
    settings = Settings(**{k: v for k, v in raw.items() if k in known})
    settings.validate()
    return settings


def save_settings(settings: Settings, path: Path = SETTINGS_PATH) -> None:
    settings.validate()
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(".tmp")
    temporary.write_text(json.dumps(asdict(settings), indent=2), encoding="utf-8")
    temporary.replace(path)
