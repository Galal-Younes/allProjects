"""Profile management operations."""
from database.db_manager import Database


class PeopleManager:
    def __init__(self, database: Database):
        self.database = database

    def search(self, name: str = "") -> list[dict]:
        return self.database.people(name)

    def delete(self, person_id: int, confirmed: bool) -> bool:
        if not confirmed:
            raise ValueError("Deletion must be confirmed.")
        return self.database.delete_person(person_id)
