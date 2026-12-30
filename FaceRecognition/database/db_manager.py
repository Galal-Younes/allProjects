"""SQLite persistence. Embeddings are stored as validated little-endian float32."""
from contextlib import contextmanager
from pathlib import Path
import sqlite3
from typing import Iterator, Sequence
import numpy as np
from core.face_matcher import EMBEDDING_DIM, normalize
from config import DB_PATH

MODEL_ID = "buffalo_l/w600k_r50"


def serialize_embedding(vector: np.ndarray) -> bytes:
    return normalize(vector).astype("<f4").tobytes()


def deserialize_embedding(blob: bytes) -> np.ndarray:
    if len(blob) != EMBEDDING_DIM * 4:
        raise ValueError("Stored embedding has an invalid byte length.")
    return normalize(np.frombuffer(blob, dtype="<f4"))


class Database:
    def __init__(self, path: Path = DB_PATH):
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True)
        with self.connection() as conn:
            conn.executescript(Path(__file__).with_name("schema.sql").read_text(encoding="utf-8"))

    @contextmanager
    def connection(self) -> Iterator[sqlite3.Connection]:
        conn = sqlite3.connect(self.path, timeout=10)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON")
        conn.execute("PRAGMA secure_delete = ON")
        try:
            with conn:
                yield conn
        finally:
            conn.close()

    def add_person(self, name: str, vectors: Sequence[np.ndarray], model_id: str = MODEL_ID) -> int:
        name = name.strip()
        if not name or len(name) > 200:
            raise ValueError("Enter a name of 1 to 200 characters.")
        blobs = [serialize_embedding(v) for v in vectors]
        if not blobs:
            raise ValueError("At least one enrollment sample is required.")
        with self.connection() as conn:
            cursor = conn.execute("INSERT INTO persons(full_name) VALUES (?)", (name,))
            person_id = int(cursor.lastrowid)
            conn.executemany("INSERT INTO face_embeddings(person_id, embedding, model_id) VALUES (?, ?, ?)",
                             [(person_id, blob, model_id) for blob in blobs])
            return person_id

    def add_samples(self, person_id: int, vectors: Sequence[np.ndarray], model_id: str = MODEL_ID) -> None:
        blobs = [serialize_embedding(v) for v in vectors]
        if not blobs:
            raise ValueError("At least one sample is required.")
        with self.connection() as conn:
            if not conn.execute("SELECT 1 FROM persons WHERE id = ?", (person_id,)).fetchone():
                raise ValueError("Profile no longer exists.")
            conn.executemany("INSERT INTO face_embeddings(person_id, embedding, model_id) VALUES (?, ?, ?)",
                             [(person_id, blob, model_id) for blob in blobs])

    def people(self, search: str = "") -> list[dict]:
        with self.connection() as conn:
            rows = conn.execute("""SELECT p.id, p.full_name, p.created_at, count(e.id) AS samples
                FROM persons p LEFT JOIN face_embeddings e ON e.person_id = p.id
                GROUP BY p.id ORDER BY p.full_name COLLATE NOCASE""").fetchall()
        return [dict(row) for row in rows if search.casefold() in row["full_name"].casefold()]

    def embeddings(self, model_id: str = MODEL_ID) -> dict[int, list[np.ndarray]]:
        result: dict[int, list[np.ndarray]] = {}
        with self.connection() as conn:
            for row in conn.execute("SELECT person_id, embedding FROM face_embeddings WHERE model_id = ?", (model_id,)):
                result.setdefault(row["person_id"], []).append(deserialize_embedding(row["embedding"]))
        return result

    def delete_person(self, person_id: int) -> bool:
        with self.connection() as conn:
            return conn.execute("DELETE FROM persons WHERE id = ?", (person_id,)).rowcount > 0

    def log(self, person_id: int | None, score: float | None) -> None:
        with self.connection() as conn:
            conn.execute("INSERT INTO recognition_logs(person_id, result, similarity_score) VALUES (?, ?, ?)",
                         (person_id, "Matched" if person_id is not None else "Unknown", score))
            conn.execute("""DELETE FROM recognition_logs WHERE id NOT IN
                (SELECT id FROM recognition_logs ORDER BY id DESC LIMIT 100)""")

    def recent_logs(self, limit: int = 8) -> list[dict]:
        with self.connection() as conn:
            rows = conn.execute("""SELECT l.result, l.similarity_score, l.timestamp, p.full_name
                FROM recognition_logs l LEFT JOIN persons p ON p.id = l.person_id
                ORDER BY l.id DESC LIMIT ?""", (limit,)).fetchall()
            return [dict(row) for row in rows]
