# RestaurantApp - Restaurant Management System (Java Swing + SQL Server)

A complete, runnable desktop client: a login screen and a main window with six screens (tables,
order, payment and invoice, menu, reports, employees), all connected to the `RestaurantDB` database
on SQL Server.

The project is one of three parts of the same system: the specification is in `../swe/`, the data
model and the SQL script are in `../DB/`, and this folder is the code that runs it. The user
interface is Arabic (right to left); the code comments are Arabic too. This README is in English.

---

## 1. How to run

Do these in order. SQL Server first, then the script, then the connection settings, then the
program. The application will not start before step 3 is done, because every screen reads from the
database.

1. **Install SQL Server** (Express is enough) and enable **TCP/IP** on port **1433**: SQL Server
   Configuration Manager -> SQL Server Network Configuration -> Protocols for your instance ->
   TCP/IP -> Enabled, then restart the service.
2. **Install a JDK, version 11 or newer.** Check with `java -version` and `javac -version`.
3. **Run the database script** `DB/RestaurantDB-SQLServer.sql` (paths in this section are from the
   repository root). It creates the database, the 11 tables, the views and the sample data. Open it
   in SSMS and press Execute, or from a command prompt:

   ```bat
   sqlcmd -S localhost -E -i "DB\RestaurantDB-SQLServer.sql"
   ```

   (that path is from the repository root; adjust it if you are in another folder)

   See `../DB/README.md` for the details and for what to do if you need to start over.
4. **Create the database login the application uses.** The script does not create it, and the
   password is not in the repository, so pick your own here. In SSMS, connected as an
   administrator:

   ```sql
   USE master;
   GO
   CREATE LOGIN restaurant_app WITH PASSWORD = N'ChangeThisPassword1', CHECK_POLICY = OFF;
   GO
   USE RestaurantDB;
   GO
   CREATE USER restaurant_app FOR LOGIN restaurant_app;
   GO
   ALTER ROLE db_datareader ADD MEMBER restaurant_app;
   ALTER ROLE db_datawriter ADD MEMBER restaurant_app;
   GO
   ```

   This is a SQL Server login, not a Windows account, so the instance must allow **SQL Server and
   Windows Authentication mode** (Server Properties -> Security). If it is set to Windows
   Authentication only, the login exists but the application is refused at connection time.

5. **Give the application the password through an environment variable.** It is read at startup and
   is never stored in the code or in the repository:

   ```bat
   set RESTAURANT_DB_PASSWORD=ChangeThisPassword1
   ```

   On Linux or macOS:

   ```bash
   export RESTAURANT_DB_PASSWORD=ChangeThisPassword1
   ```

   Use the same value you put in step 4.

6. **Run the application.**

   - Windows: double click `run.bat` (it compiles, then runs).
   - Linux / macOS: `bash run.sh`.
   - IntelliJ IDEA: see "Running from IntelliJ" below.

7. **Log in.** The sample employees have a placeholder hash, not a password, so the first login
   needs one `UPDATE` (see section 4). After that, `ahmed.admin` / `demo123`.

### Running by hand

```bat
javac -encoding UTF-8 -cp "lib\mssql-jdbc-13.6.3.jre11.jar;lib\flatlaf-3.5.4.jar" -d out src\*.java
java  -cp "out;lib\mssql-jdbc-13.6.3.jre11.jar;lib\flatlaf-3.5.4.jar" LoginFrame
```

On Linux or macOS replace `;` with `:` and `\` with `/`. The `-encoding UTF-8` flag matters: the
source files contain Arabic comments and Arabic string literals, and without it `javac` fails or
mangles them on a non-UTF-8 default locale.

### Running from IntelliJ IDEA

1. `File -> Open` and choose this `Gui` folder.
2. If the module is not created automatically: `File -> Project Structure -> Modules -> + ->
   Import Module` and choose `RestaurantApp.iml`.
3. Make sure the SDK is JDK 11 or newer.
4. If a jar is not recognised: `Project Structure -> Libraries -> + -> Java` and choose
   `lib/mssql-jdbc-13.6.3.jre11.jar` and `lib/flatlaf-3.5.4.jar`, then `Add to Module`.
5. Run `LoginFrame` (the class with `main`).

The environment variable from step 5 has to be set for the process that starts the application. In
IntelliJ that is the run configuration: `Edit Configurations -> Environment variables`.

---

## 2. What is in the project

```
Gui/
├─ src/
│  ├─ DBConnection.java        connection details in one place (URL + user; password from the environment)
│  ├─ LoginFrame.java          login screen (compares the hash)
│  ├─ MainFrame.java           main window: the tabs, the employee name, logout
│  ├─ TablesPanel.java         tables screen
│  ├─ OrderPanel.java          order screen (the most important one)
│  ├─ PaymentPanel.java        payment screen, invoice and printing
│  ├─ MenuPanel.java           menu screen
│  ├─ ReportsPanel.java        reports screen
│  ├─ EmployeesPanel.java      employees screen
│  ├─ PasswordUtil.java        SHA-256 (used by the login and by adding an employee)
│  ├─ DbErrors.java            turns database errors into readable Arabic messages
│  ├─ Permissions.java         the one place that decides who counts as a manager
│  ├─ Ui.java                  fonts, messages, money formatting, right-to-left direction
│  ├─ CategoryOption.java      one entry in a category combo box
│  └─ RefreshablePanel.java    small interface: every screen knows how to reload itself
├─ lib/
│  ├─ mssql-jdbc-13.6.3.jre11.jar   SQL Server driver
│  └─ flatlaf-3.5.4.jar             look and feel (optional at runtime, on the classpath by default)
├─ run.bat                     compile and run on Windows
├─ run.sh                      compile and run on Linux / macOS
├─ RestaurantApp.iml           IntelliJ module file
├─ Gui.iml                     IntelliJ module file (project-level libraries)
├─ Permissions-RoleCheck.sql   helper script: role distribution and who can be deleted
├─ ملاحظة-التصميم.docx          design note
├─ ملاحظة-الصلاحيات.docx        permissions note
├─ ملاحظة-الصلاحيات.pdf         the same note as PDF
└─ README.md                   this file
```

---

## 3. Requirements

- **JDK 11 or newer**: `java -version` and `javac -version`.
- **SQL Server** running, with **TCP/IP** enabled on port **1433**.
- The database **RestaurantDB**, created by `../DB/RestaurantDB-SQLServer.sql`.
- The login **restaurant_app** with `db_datareader` and `db_datawriter` (section 1, step 4).
- **The password is not stored in the code or in the repository.** The application reads it from
  the environment variable `RESTAURANT_DB_PASSWORD`: on Windows `set RESTAURANT_DB_PASSWORD=...`
  before `run.bat`, on Linux or macOS `export RESTAURANT_DB_PASSWORD=...` before `bash run.sh`.

All the connection details are in `src/DBConnection.java`:

```java
jdbc:sqlserver://localhost:1433;databaseName=RestaurantDB;encrypt=true;trustServerCertificate=true
```

If your instance is not the default one (for example `SQLEXPRESS`) or the port is different, that
is the only line to change. `trustServerCertificate=true` accepts the local server's self-signed
certificate; without it the driver refuses the connection because `encrypt=true` is set.

---

## 4. Before the first login: the employee account

The login screen compares a **hash** of the password, not the password itself. The sample data in
the script has `HASH_PLACEHOLDER` in that column, so it needs a real hash before anyone can log in.

**The password `demo123` hashes to**
`D3AD9315B7BE5DD53B31A273B3B3ABA5DEFE700808305AA16A3062B76658A791`

Run this once in SSMS:

```sql
USE RestaurantDB;
GO

-- (a) give an existing sample employee a usable password
UPDATE dbo.Employee
SET Password_hash = 'D3AD9315B7BE5DD53B31A273B3B3ABA5DEFE700808305AA16A3062B76658A791'
WHERE Username = 'ahmed.admin';

-- or (b) add a new employee
INSERT INTO dbo.Employee (Name, Role, Salary, Username, Password_hash, Phone)
VALUES (N'موظف تجريبي', N'Admin', 5000, N'demo',
        'D3AD9315B7BE5DD53B31A273B3B3ABA5DEFE700808305AA16A3062B76658A791', N'01000000000');
GO
```

Then log in as `ahmed.admin` / `demo123` (or `demo` / `demo123`).

**Alternatively**, create the employee from the **Employees** screen inside the application: it
computes the hash itself. That screen only opens for an `Admin` account, so on a fresh database the
`UPDATE` above is still the way in.

---

## 5. The screens: what each one does and what it touches

| # | Screen | File | What it does | Tables / views |
|---|--------|------|--------------|----------------|
| 1 | Login | `LoginFrame` | Username and password, hashes the password and compares it with the stored hash | `dbo.Employee` |
| 2 | Main | `MainFrame` | The tabs, the employee name and role, logout, status bar | - |
| 3 | Tables | `TablesPanel` | Every table and its state (free / occupied), open an order on a free table, take-away order, open the order that is already on a table, add a customer | `vw_TableStatus`, `dbo.Customer`, `dbo.Orders` |
| 4 | Order | `OrderPanel` | Add items with quantity, notes and additions, change a quantity, delete a line, the total updates itself, confirm the order, cancel the order | `vw_OpenOrder`, `vw_OrderLine`, `vw_OrderTotal`, `dbo.Orders`, `dbo.OrderItem`, `dbo.OrderItemAddition`, `dbo.MenuItem`, `dbo.MenuItemAddition`, `dbo.Addition` |
| 5 | Payment | `PaymentPanel` | Pick an open order, payment method, record the payment, printable invoice, the table is freed | `vw_OpenOrder`, `vw_OrderLine`, `vw_OrderTotal`, `dbo.Payment`, `dbo.Orders`, `dbo.Employee`, `dbo.Addition` |
| 6 | Menu | `MenuPanel` | Categories and items, add or edit an item, stop or resume an item, the additions allowed with an item | `dbo.Category`, `dbo.MenuItem`, `dbo.Addition`, `dbo.MenuItemAddition` |
| 7 | Reports | `ReportsPanel` | Daily sales and best sellers, with a from/to date filter | `vw_DailySales`, `vw_SalesByItem` |
| 8 | Employees | `EmployeesPanel` | List employees, add and delete an employee. **Manager only** (the password is hashed) | `dbo.Employee` |

---

## 6. The screens in detail

### 1. Login

1. Type the `Username` and the password.
2. The program computes `SHA-256` of the password and compares it with the stored `Password_hash`
   (`equalsIgnoreCase`, because the stored text may be upper or lower case hex).
3. On success the main window opens, and the program also keeps the employee **id**
   (`Employee_id`), because orders and payments are recorded under that employee.

The query:

```sql
SELECT Employee_id, Name, Role, CONVERT(VARCHAR(64), Password_hash, 2) AS HashHex
FROM dbo.Employee WHERE Username = ?
```

`CONVERT(..., 2)` turns the column into hex text if it is stored as binary. If the column is text
(`NVARCHAR`) and that conversion is refused, the code runs the same query without the conversion and
reads the column directly. The value is hex text either way.

### 2. Main window

Six tabs, a status bar at the bottom, and a logout button at the top. Every tab loads its data
**when you open it**, not once at startup, so if you open an order from the Tables screen the Order
screen is already up to date. That is what `RefreshablePanel` is for: `MainFrame` calls
`refreshData()` on the tab that was selected.

### 3. Tables

- The table reads from `vw_TableStatus`: table number, number of seats, state.
- The state is **computed**, not stored: a table is occupied if it has an order with
  `Status = 'Open'`. So as soon as the order is paid, the table is free **automatically**, with no
  `UPDATE`.
- **Open an order**: pick a free table, pick a customer (or "no customer"), and a row is inserted
  into `dbo.Orders` with `Status = 'Open'` and `Employee_id` set to the employee who is logged in.
  The program then switches you to the Order screen.
- **Take-away order**: the same, with `Is_take_away = 1` and `Table_id = NULL`.
- **Show the open order**: finds the open order on that table and opens it.
- **New customer**: the customer combo has a "عميل جديد" (new customer) button that inserts a name
  and an optional phone into `dbo.Customer` and selects the new customer in the combo without
  closing the dialog. There is no separate customers screen; the sample customers come from the
  script.
- The combo shows a single "no customer" entry: if the database already has the sample `Walk-in`
  customer it is used as that entry, otherwise a "بدون عميل (زائر)" entry is added.
- If you try to open an order on an occupied table the program refuses and says so, and the
  database refuses too through the unique index `UQ_Orders_OneOpenPerTable`.

### 4. Order (the most important screen)

- Top: the open orders from `vw_OpenOrder` plus the order's own data (number, table, status, date).
- Middle: the order lines from `vw_OrderLine`: item, quantity, unit price, additions, line total,
  notes. The `MenuItem_id` column is in the table model but hidden: it is there so the code can
  identify the line, and it is not shown to the user.
- Bottom: the total from `vw_OrderTotal` and the buttons.
- **Add item**: a dialog where you pick the category, the item, the quantity, the notes and the
  additions (each addition with its own quantity), and the line total is shown before saving. You
  can select more than one item at a time in that list; the same quantity is used for all of them,
  and additions apply only when a single item is selected (additions belong to an item).
  - If the item is already in the order, **the quantity is added** to the existing line, because
    the primary key of `OrderItem` is `(Order_id, MenuItem_id)`.
  - The price is stored in `OrderItem.Main_Price` and the addition price in
    `OrderItemAddition.Extra_Price` **at ordering time**, so changing a menu price tomorrow does not
    change an order placed today.
  - Saving is **one transaction**: if any step fails, everything is rolled back.
- **Change quantity**: `UPDATE dbo.OrderItem SET Quantity = ?`.
- **Delete a line**: `DELETE FROM dbo.OrderItem` (its additions go with it, by `ON DELETE CASCADE`).
- **Confirm order**: checks that the order has lines, asks you, then switches to the Payment
  screen.
  > Worth knowing for the defence: there is no "confirmed" column in the database. The order is
  > written line by line as you add it, and the only statuses are `Open / Paid / Cancelled`. So the
  > confirm button means "I have finished taking the order" and takes you to payment; it does not
  > change anything in the database.
- **Cancel order**: sets `Status = 'Cancelled'` on an open order, with a confirmation. The order is
  not deleted, so it still appears in reports as cancelled, and the table is freed automatically
  because `vw_TableStatus` only counts open orders. The `UPDATE` carries `AND Status = 'Open'`, so
  an order paid on another machine cannot be cancelled by mistake.
- A paid or cancelled order: every button is disabled, and if you try anyway the program says it
  cannot be changed (BR-05).

### 5. Payment

- Top: the open orders and each one's total.
- Bottom: the items of the selected order, the total, the payment method (cash / card) and the
  collect button.
- **Collect** in one transaction:

  ```sql
  INSERT INTO dbo.Payment (Order_id, Payment_no, Method, Amount, Employee_id)
  VALUES (?, 1, ?, ?, ?);

  UPDATE dbo.Orders SET Status = N'Paid' WHERE Order_id = ? AND Status = N'Open';
  ```

  - `Payment_no = 1` always, because an order has one payment (`UQ_Payment_One_Per_Order`).
  - `Employee_id` is the employee who took the money.
  - The total is read from `vw_OrderTotal` (not from the screen) before paying.
  - The `Status = N'Open'` condition prevents paying the same order twice.
  - If the `UPDATE` affects no row, the order was not open, and the transaction is rolled back.
- After payment: an **invoice** with the order number, date, place, employee, items, additions, the
  total and the payment method, and a **print** button that opens the system print dialog.
- The table frees itself, because `vw_TableStatus` computes the state from the open order.

### 6. Menu

- Left: the categories, with an "all categories" row at the top. Right: the items of the selected
  category.
- **New category**: `INSERT INTO dbo.Category`.
- **New item / edit item**: name, price, category, available or not.
- **Stop / resume an item**: changes `Is_available` only. The item is not deleted, because old
  orders point at it (FR-13). A stopped item does not appear in the order screen's item list.
- **Item additions**: mark which additions are allowed with the item (`dbo.MenuItemAddition`).
  Saving deletes the old rows and writes the new ones in one transaction.

### 7. Reports

- **Daily sales** from `vw_DailySales`: date, number of paid orders, revenue, cash, card, average
  bill, and a total for the whole period at the bottom.
- **Best sellers** from `vw_SalesByItem`: item, quantity sold, revenue (highest first).
- Filter by from/to date, defaulting to today. A date can be typed as `2026-12-22`, `2026-12-1`,
  `22-12-2026`, `2026/12/22` or `22/12/2026`: the parser tries the accepted forms in turn. An
  impossible date such as `31-02-2026` is rejected with a message instead of being silently moved
  to the end of the month.
- The reports are built on `Payment`, so an open or cancelled order does not appear in them (FR-32).

### 8. Employees

- **Permission**: only a manager (`Role = 'Admin'`) sees this screen. Any other role gets a short
  "not allowed" card in its place, with no table and no query. The details are in section 12.
- The employee table: id, name, role, username, phone, salary.
- **Add employee**: name, username, phone, role (Waiter/Admin), salary, password and confirmation.
  - Validation: name and username are required, the password is at least 6 characters and matches
    the confirmation, the salary is a positive number.
  - The password is hashed with `SHA-256` (the same `PasswordUtil` the login screen uses) and the
    hex text is what gets stored in `Password_hash`.
  - If the username exists, the database refuses it (`UQ_Employee_Username`) and the program says
    the username is already taken.
- **Delete employee**: select the row and press delete, then confirm, then
  `DELETE FROM dbo.Employee`.
  - You cannot delete the account you are logged in with.
  - If the employee has an order or a payment recorded, the database refuses the delete (foreign
    key, error 547) and the program explains why instead of showing the SQL error code.

---

## 7. The business rules and where they are implemented

| Rule | Where | How |
|------|-------|-----|
| One open order per table | database: `UQ_Orders_OneOpenPerTable`, and `TablesPanel` | a unique filtered index on `Status = 'Open'`, and the program tells the user before trying |
| An order keeps its price | `OrderPanel.saveLine` | it stores `Main_Price` and `Extra_Price` at ordering time |
| A paid or cancelled order cannot be changed | `OrderPanel.checkEditable` and `saveLine` | checks `Status` in the screen and again inside the transaction |
| One payment per order | `UQ_Payment_One_Per_Order`, and `PaymentPanel` | `Payment_no = 1` and `Status = 'Open'` in the `UPDATE` |
| Paying frees the table | `vw_TableStatus` | the state is computed from the open order; there is no state column |
| A stopped item cannot be sold | `OrderPanel.AddItemDialog` | it only loads items with `Is_available = 1` |
| An addition must be allowed for the item | `dbo.MenuItemAddition` and the foreign key | the database refuses any addition not linked to the item |
| The password is never stored as plain text | `PasswordUtil` | SHA-256 hex in `Password_hash` |

---

## 8. How the code is written

- **One connection in one place**: every query gets its `Connection` from `DBConnection.getConnection()`,
  and every screen closes it when it is done (`try-with-resources`).
- **Every query is a `PreparedStatement`** with `?` parameters. No SQL text is built from user input,
  so there is no SQL injection.
- **All database work runs in a `SwingWorker`**: the query runs on another thread so the window does
  not freeze, and the result is applied in `done()` on the event dispatch thread.
- **Arabic errors on screen**: `DbErrors.toArabic()` maps the error code (2627 duplicate, 547
  foreign key, 18456 login failed, 4060 database not open, 515 null, 8152/2628 too long, 208 missing
  object, 1205 deadlock) to a message that says what happened and what to do. No stack trace is
  shown to the user.
- **Arabic comments** in every file: above each class a description of the screen, above each query
  a note on what it does.
- **Right to left**: `Ui.rtl(...)` applies `RIGHT_TO_LEFT` orientation to the content of each window,
  so the layout of an Arabic interface reads correctly. The window decoration is left alone, so the
  close button stays where the operating system puts it.

---

## 9. Testing: what was checked and what was not

**Checked:**

- The project compiles with no errors (`javac --release 11`).
- Every screen was opened and used, against a database with the same table and view names and the
  same sample data, on a database engine compatible with SQL Server (H2 in MSSQLServer mode).
- Every button on all six screens was clicked, once with a row selected and once with nothing
  selected, with an exception trap on the event dispatch thread: no exceptions.
- Opening an order from the Tables screen, adding an item with a quantity and an addition (and the
  quantity being added when the item is already there), and the total being computed correctly.
- Payment: the payment was recorded with `Payment_no = 1` and the right employee, the order became
  `Paid`, the table was freed, the invoice appeared, and the daily report and the best sellers
  updated. A cancel was also recorded end to end; a cancelled order has no payment row, so it
  cannot appear in the revenue reports.
- Adding an employee with the hash, stopping an item, editing an item, and the item additions.

**Not checked (try it on your own machine):**

1. **The connection to SQL Server itself.** There is no SQL Server available in the test
   environment. Every query matches the column names in your script, but the real run is on your
   machine.
2. **The login screen against SQL Server.** Its query is the one that already worked for you
   (`CONVERT(VARCHAR(64), Password_hash, 2)`), with `Employee_id` added. If `Password_hash` is text
   (`NVARCHAR`) and that conversion is refused, the code reads the column directly instead, which is
   the same hex text.
3. **`getGeneratedKeys()` after an `INSERT`**, used to get the new order number. If the driver does
   not return it, the code asks the server with `SELECT CAST(SCOPE_IDENTITY() AS INT)`. Both paths
   were exercised in the test environment, not against a real SQL Server.
4. **Printing.** There is no printer in the test environment. The button opens the system print
   dialog.
5. **The fonts.** The code uses `Tahoma` (present on Windows). If the Arabic looks wrong, change the
   font in `Ui.java`.

---

## 10. Likely defence questions (with short answers)

**Q: Why is the table state computed instead of stored in the `Tables` table?**
A: Because the state is not independent data, it is the answer to "is there an open order on this
table". Storing it would mean updating it with every order and every payment, and one missed update
would make it wrong. `vw_TableStatus` computes it from `Orders` at that moment, so it cannot
contradict itself.

**Q: How did you prevent two orders on the same table?**
A: With a unique filtered index in the database:
`UNIQUE INDEX ON Orders(Table_id) WHERE Status = 'Open' AND Table_id IS NOT NULL`. The index only
covers open orders, so after payment the table can take a new order. The screen also tells the user
before trying.

**Q: Why is the price stored in `OrderItem` instead of read from `MenuItem`?**
A: So the order keeps the price it was placed at (BR-03). If the price of the kebab goes up
tomorrow, an old invoice has to stay as it was.

**Q: How did you make sure the payment cannot be recorded twice?**
A: `UQ_Payment_One_Per_Order` in the database, plus `Payment_no = 1`, plus the `UPDATE` requiring
`Status = 'Open'`, and a rollback if that `UPDATE` affects no row.

**Q: Why `SwingWorker`?**
A: Because a query can take a second, and the server can be down. Run on the event dispatch thread,
it would freeze the window. `SwingWorker` runs it on another thread and hands the result back in
`done()`.

**Q: How is the password protected?**
A: It is stored as SHA-256 hex, not as text, and the comparison happens on the hash. In a real
product a salted bcrypt or PBKDF2 would be better; SHA-256 is what the requirement asks for here and
it matches `HASHBYTES`.

**Q: What is the difference between take-away and dine-in?**
A: `Is_take_away = 1` with `Table_id = NULL` for take-away, and the opposite for dine-in. The
database has a `CHECK` that rejects the wrong combinations.

**Q: Why is there a `RefreshablePanel` interface?**
A: So `MainFrame` can refresh any tab when it is opened, without an `if` for each screen.

---

## 11. Common problems

| What you see | Cause | Fix |
|--------------|-------|-----|
| "درايفر mssql-jdbc مش موجود على الـclasspath" (the driver is not on the classpath) | the jar is missing from the classpath | add `lib/mssql-jdbc-13.6.3.jre11.jar` to the project or the `-cp` |
| "مش قادر أوصل لسيرفر SQL Server" (cannot reach the server) | server stopped, TCP/IP disabled, wrong port, or wrong instance name | start the SQL Server service, enable TCP/IP on 1433, check `DBConnection` |
| "السيرفر رفض اسم المستخدم أو الباسورد" (the server rejected the login) | the `restaurant_app` login does not exist, the password differs, or the instance is Windows-authentication only | create the login (section 1, step 4), use the same password in `RESTAURANT_DB_PASSWORD`, enable mixed mode |
| the password is empty and the connection fails with a login error | `RESTAURANT_DB_PASSWORD` is not set in the environment of the process that started the application | set it in the same shell, or in the IntelliJ run configuration |
| "اسم المستخدم أو الباسورد غلط" (wrong username or password) | `Password_hash` is still `HASH_PLACEHOLDER` | run the `UPDATE` in section 4 |
| "الطرابيزة عليها أوردر مفتوح بالفعل" (the table already has an open order) | an open order on the same table | open that order and pay or cancel it first |
| "الأوردر مش مفتوح" (the order is not open) | the order was paid or cancelled from another screen or machine | press refresh |

---

## 12. Permissions: who can add and delete employees

**The rule:** adding and deleting employees belongs to the **manager** only. Manager means
`Employee.Role = 'Admin'` (or `Manager`). Any other role (`Waiter`) cannot open the Employees
screen at all: the tab shows a "not allowed" card instead of the table, and no query runs.

**Where the role comes from:** the database, not the screen.

1. `LoginFrame` reads `Employee_id, Name, Role` from `dbo.Employee` together with the password.
2. `MainFrame` receives the role and keeps it for the shift.
3. `Permissions.isManager(role)` is the only function that decides who is a manager (`Admin` or
   `Manager`, case-insensitive, surrounding spaces ignored).
4. `EmployeesPanel` asks `main.isManager()` in two places:
   - while building the screen: a non-manager gets the denial view instead of the table and the
     buttons;
   - inside every operation: `allowedToManageEmployees(action)` refuses and shows a message, so the
     rule still holds if a button is ever reachable by another route.

**Delete** goes in this order: permission, a selected row, not your own account, confirmation,
`DELETE`.

**A note for the defence:** this check lives in the user interface. Full protection means preventing
the `DELETE` itself in the database (SQL Server permissions, or a stored procedure that checks the
employee's role). The Java check stops the ordinary mistake, not someone who connects to the
database with another tool.

**Helper script:** `Permissions-RoleCheck.sql` lists the role distribution, checks that there is at
least one manager, and shows which employees can be deleted and which cannot because they have
orders or payments. It needs no new column.
