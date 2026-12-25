# allProjects

College projects, one folder per course.

| Folder | What is in it |
| --- | --- |
| `swe/` | Software Engineering: the SRS and the use case, class, activity and sequence diagrams of the Restaurant Management System |
| `DB/` | The database: the SQL Server script and the ERD and relational schema drawings |
| `Gui/` | The application itself: Java Swing desktop client (RestaurantApp) for the same system |

The three folders describe one project: `swe/` is the specification, `DB/` is the data model
behind it, and `Gui/` is the code that runs it.

No credentials are stored in this repository. The application reads its database password from
the `RESTAURANT_DB_PASSWORD` environment variable; see `Gui/README.md`.
