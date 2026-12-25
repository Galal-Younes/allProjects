# Database - RestaurantDB

| File | What it is |
| --- | --- |
| `RestaurantDB-SQLServer.sql` | One script that builds the whole database: 11 tables, 12 foreign keys, 18 CHECK constraints, 3 UNIQUE constraints, 12 indexes, 6 views and sample data |
| `ERD-v2.png` | Entity relationship diagram (Chen notation), 11 entities |
| `DB-Schema-v2.png` | The same model as a relational schema: tables, columns, primary keys and the foreign key arrows |

The script matches the ERD: the column names, the keys and the nullability are the ones the ERD
draws, plus the columns the requirements need (login, availability, order status, the employee who
recorded a payment, and the prices copied at ordering time).

The server login and its password are not part of this repository. Create the login on your own SQL
Server and give the application the password through the `RESTAURANT_DB_PASSWORD` environment
variable (see `../Gui/README.md`).
