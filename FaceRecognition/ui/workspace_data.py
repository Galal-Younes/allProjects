"""Presentation reporting for local activity and workspace status.

Existing recognition logs contain per-face events. Session starts are recorded
separately from the time this interface is installed.
"""
from config import MODEL_DIR


class WorkspaceData:
    def __init__(self, database):
        self.database = database
        with database.connection() as conn:
            conn.execute("""CREATE TABLE IF NOT EXISTS workspace_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                mode TEXT NOT NULL,
                started_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
            )""")

    def counts(self):
        with self.database.connection() as conn:
            people = conn.execute("SELECT count(*) FROM persons").fetchone()[0]
            samples = conn.execute("SELECT count(*) FROM face_embeddings").fetchone()[0]
            sessions = conn.execute("SELECT count(*) FROM workspace_sessions").fetchone()[0]
        return people, samples, sessions

    def record_session(self, mode):
        if mode not in ("Image", "Live"):
            raise ValueError("Unknown recognition session type.")
        with self.database.connection() as conn:
            conn.execute("INSERT INTO workspace_sessions(mode) VALUES (?)", (mode,))

    def clear_activity(self):
        with self.database.connection() as conn:
            conn.execute("DELETE FROM recognition_logs")
            conn.execute("DELETE FROM workspace_sessions")

    @staticmethod
    def model_files_present():
        return all((MODEL_DIR / name).is_file() for name in ("det_10g.onnx", "w600k_r50.onnx"))
