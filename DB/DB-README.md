# Database - RestaurantDB

| File | What it is |
| --- | --- |
| `RestaurantDB-SQLServer.sql` | One script that builds the whole database: 11 tables, 12 foreign keys, 18 CHECK constraints, 3 UNIQUE constraints, 12 indexes, 6 views and sample data |
| `ERD-v2.png` | Entity relationship diagram (Chen notation), 11 entities |
| `DB-Schema-v2.png` | The same model as a relational schema: tables, columns, primary keys and the foreign key arrows |

## How to run

Run this **before** the application. The application has no tables of its own and every screen reads
from this database, so it will not start until the script has been executed.

1. **Pick the server.** Any SQL Server instance works, Express included. Note its name: the default
   instance is `localhost`; a named instance is `localhost\SQLEXPRESS`.
2. **Execute the script.** It creates the database `RestaurantDB` if it does not exist, then the
   tables, the indexes, the views and the sample data. Two ways:

   In SSMS: open `RestaurantDB-SQLServer.sql`, connect to the server, press Execute.

   From a command prompt, from the repository root:

   ```bat
   sqlcmd -S localhost -E -i "DB\RestaurantDB-SQLServer.sql"
   ```

   `-E` means Windows authentication; add `-U <user> -P <password>` for a SQL login.

3. **Create the login the application uses.** The script does not create it and its password is not
   in this repository. The steps and the SQL are in `../Gui/README.md`, section 1, step 4. The login
   needs `db_datareader` and `db_datawriter` on `RestaurantDB`.

4. **Start the application** with `RESTAURANT_DB_PASSWORD` set to that login's password. See
   `../Gui/README.md`.

The script prints a row count per table and a few checks at the end, so you can see that it worked.

Two things to know if you run it more than once:

- The tables are created unconditionally, so a second run on the same database fails at the first
  `CREATE TABLE` (the object already exists). To start from scratch, run
  `DROP DATABASE RestaurantDB;` first, then the script again.
- The sample data is wrapped in `IF NOT EXISTS (SELECT 1 FROM dbo.Employee)`, so on a database that
  already has employees that part is skipped and nothing is duplicated.

The sample employees have `HASH_PLACEHOLDER` in `Password_hash`, which is not a usable password.
`../Gui/README.md`, section 4, has the `UPDATE` that sets a real hash so you can log in.

## The model

The script matches the ERD: the column names, the keys and the nullability are the ones the ERD
draws, plus the columns the requirements need (login, availability, order status, the employee who
recorded a payment, and the prices copied at ordering time).

The server login and its password are not part of this repository. Create the login on your own SQL
Server and give the application the password through the `RESTAURANT_DB_PASSWORD` environment
variable (see `../Gui/README.md`).
