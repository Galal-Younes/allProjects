# allProjects

College projects, one folder per course.

| Folder | What is in it |
| --- | --- |
| `swe/` | Software Engineering: the SRS and the use case, class, activity and sequence diagrams of the Restaurant Management System |
| `DB/` | The database: the SQL Server script and the ERD and relational schema drawings |
| `Gui/` | The application itself: Java Swing desktop client (RestaurantApp) for the same system |
| `intro-ai/` | Introduction to AI: the XOR cipher task, an interactive XOR cipher written in Python |
| `ai/` | Artificial Intelligence: sentiment classification of IMDb movie reviews, three notebooks and the report |
| `FaceRecognition/` | Face recognition desktop application in Python |

The `swe/`, `DB/` and `Gui/` folders describe one project: `swe/` is the specification, `DB/` is
the data model behind it, and `Gui/` is the code that runs it. `intro-ai/` and `ai/` are separate courses.

No credentials are stored in this repository. The application reads its database password from
the `RESTAURANT_DB_PASSWORD` environment variable; see `Gui/README.md`.
