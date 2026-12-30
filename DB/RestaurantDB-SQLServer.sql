

USE master;
GO

IF DB_ID(N'RestaurantDB') IS NULL
BEGIN
    CREATE DATABASE RestaurantDB;
END
GO

USE RestaurantDB;
GO

CREATE TABLE dbo.Employee
(
    Employee_id   INT           IDENTITY(1,1) NOT NULL,
    Name          NVARCHAR(100) NOT NULL,
    Role          NVARCHAR(20)  NOT NULL,
    Salary        DECIMAL(10,2) NOT NULL,
    Username      NVARCHAR(50)  NOT NULL,
    Password_hash NVARCHAR(255) NOT NULL,
    Phone         NVARCHAR(20)  NULL,
    CONSTRAINT PK_Employee           PRIMARY KEY (Employee_id),
    CONSTRAINT UQ_Employee_Username  UNIQUE (Username),
    CONSTRAINT CK_Employee_Name      CHECK (LEN(LTRIM(RTRIM(Name))) > 0),
    CONSTRAINT CK_Employee_Role      CHECK (Role IN (N'Waiter', N'Admin')),
    CONSTRAINT CK_Employee_Salary    CHECK (Salary >= 0)
);
GO

CREATE TABLE dbo.Customer
(
    Customer_id INT           IDENTITY(1,1) NOT NULL,
    Name        NVARCHAR(100) NOT NULL,
    Phone       NVARCHAR(20)  NULL,
    CONSTRAINT PK_Customer      PRIMARY KEY (Customer_id),
    CONSTRAINT CK_Customer_Name CHECK (LEN(LTRIM(RTRIM(Name))) > 0)
);
GO

CREATE TABLE dbo.Tables
(
    Table_id INT NOT NULL IDENTITY(1,1),
    Capacity INT NOT NULL,
    CONSTRAINT PK_Tables          PRIMARY KEY (Table_id),
    CONSTRAINT CK_Tables_Capacity CHECK (Capacity > 0)
);
GO

CREATE TABLE dbo.Category
(
    Category_id INT           IDENTITY(1,1) NOT NULL,
    Name        NVARCHAR(100) NOT NULL,
    CONSTRAINT PK_Category      PRIMARY KEY (Category_id),
    CONSTRAINT UQ_Category_Name UNIQUE (Name)
);
GO

CREATE TABLE dbo.MenuItem
(
    MenuItem_id    INT           IDENTITY(1,1) NOT NULL,
    Name           NVARCHAR(100) NOT NULL,
    MenuItem_price DECIMAL(10,2) NOT NULL,
    Category_id    INT           NOT NULL,
    Is_available   BIT           NOT NULL CONSTRAINT DF_MenuItem_Is_available DEFAULT (1),
    CONSTRAINT PK_MenuItem          PRIMARY KEY (MenuItem_id),
    CONSTRAINT CK_MenuItem_Name     CHECK (LEN(LTRIM(RTRIM(Name))) > 0),
    CONSTRAINT CK_MenuItem_Price    CHECK (MenuItem_price >= 0),
    CONSTRAINT FK_MenuItem_Category FOREIGN KEY (Category_id)
        REFERENCES dbo.Category (Category_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION
);
GO

CREATE TABLE dbo.Addition
(
    Addition_id INT           IDENTITY(1,1) NOT NULL,
    Name        NVARCHAR(100) NOT NULL,
    Price       DECIMAL(10,2) NOT NULL,
    CONSTRAINT PK_Addition       PRIMARY KEY (Addition_id),
    CONSTRAINT CK_Addition_Name  CHECK (LEN(LTRIM(RTRIM(Name))) > 0),
    CONSTRAINT CK_Addition_Price CHECK (Price >= 0)
);
GO

CREATE TABLE dbo.Orders
(
    Order_id     INT IDENTITY(1,1) NOT NULL,
    Customer_id  INT NULL,
    Table_id     INT NULL,
    Employee_id  INT NOT NULL,
    Is_take_away BIT NOT NULL CONSTRAINT DF_Orders_Is_take_away DEFAULT (0),
    Order_date   DATETIME2(0) NOT NULL CONSTRAINT DF_Orders_Order_date DEFAULT (SYSDATETIME()),
    Status       NVARCHAR(10) NOT NULL CONSTRAINT DF_Orders_Status DEFAULT (N'Open'),
    CONSTRAINT PK_Orders PRIMARY KEY (Order_id),
    CONSTRAINT FK_Orders_Customer FOREIGN KEY (Customer_id)
        REFERENCES dbo.Customer (Customer_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION,
    CONSTRAINT FK_Orders_Table FOREIGN KEY (Table_id)
        REFERENCES dbo.Tables (Table_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION,
    CONSTRAINT FK_Orders_Employee FOREIGN KEY (Employee_id)
        REFERENCES dbo.Employee (Employee_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION,

    CONSTRAINT CK_Orders_Table CHECK
    (
        (Is_take_away = 1 AND Table_id IS NULL)
        OR
        (Is_take_away = 0 AND Table_id IS NOT NULL)
    ),
    CONSTRAINT CK_Orders_Status CHECK (Status IN (N'Open', N'Paid', N'Cancelled'))
);
GO

CREATE TABLE dbo.Payment
(
    Order_id    INT           NOT NULL,
    Payment_no  INT           NOT NULL,
    Method      NVARCHAR(10)  NOT NULL,
    Amount      DECIMAL(10,2) NOT NULL,
    Paid_at     DATETIME2(0)  NOT NULL CONSTRAINT DF_Payment_Paid_at DEFAULT (SYSDATETIME()),
    Employee_id INT           NOT NULL,
    CONSTRAINT PK_Payment PRIMARY KEY (Order_id, Payment_no),
    CONSTRAINT CK_Payment_No     CHECK (Payment_no > 0),
    CONSTRAINT CK_Payment_Method CHECK (Method IN (N'Cash', N'Card')),
    CONSTRAINT CK_Payment_Amount CHECK (Amount > 0),
    CONSTRAINT UQ_Payment_One_Per_Order UNIQUE (Order_id),
    CONSTRAINT FK_Payment_Order FOREIGN KEY (Order_id)
        REFERENCES dbo.Orders (Order_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION,
    CONSTRAINT FK_Payment_Employee FOREIGN KEY (Employee_id)
        REFERENCES dbo.Employee (Employee_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION
);
GO

CREATE TABLE dbo.OrderItem
(
    Order_id    INT           NOT NULL,
    MenuItem_id INT           NOT NULL,
    Quantity    INT           NOT NULL,
    Main_Price  DECIMAL(10,2) NOT NULL,
    Notes       NVARCHAR(200) NULL,
    CONSTRAINT PK_OrderItem PRIMARY KEY (Order_id, MenuItem_id),
    CONSTRAINT CK_OrderItem_Quantity   CHECK (Quantity > 0),
    CONSTRAINT CK_OrderItem_Main_Price CHECK (Main_Price >= 0),
    CONSTRAINT FK_OrderItem_Order FOREIGN KEY (Order_id)
        REFERENCES dbo.Orders (Order_id)
        ON DELETE CASCADE
        ON UPDATE NO ACTION,
    CONSTRAINT FK_OrderItem_MenuItem FOREIGN KEY (MenuItem_id)
        REFERENCES dbo.MenuItem (MenuItem_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION
);
GO

CREATE TABLE dbo.MenuItemAddition
(
    MenuItem_id INT NOT NULL,
    Addition_id INT NOT NULL,
    CONSTRAINT PK_MenuItemAddition PRIMARY KEY (MenuItem_id, Addition_id),
    CONSTRAINT FK_MenuItemAddition_MenuItem FOREIGN KEY (MenuItem_id)
        REFERENCES dbo.MenuItem (MenuItem_id)
        ON DELETE CASCADE
        ON UPDATE NO ACTION,
    CONSTRAINT FK_MenuItemAddition_Addition FOREIGN KEY (Addition_id)
        REFERENCES dbo.Addition (Addition_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION
);
GO

CREATE TABLE dbo.OrderItemAddition
(
    Order_id    INT           NOT NULL,
    MenuItem_id INT           NOT NULL,
    Addition_id INT           NOT NULL,
    Quantity    INT           NOT NULL,
    Extra_Price DECIMAL(10,2) NOT NULL,
    CONSTRAINT PK_OrderItemAddition PRIMARY KEY (Order_id, MenuItem_id, Addition_id),
    CONSTRAINT CK_OrderItemAddition_Quantity    CHECK (Quantity > 0),
    CONSTRAINT CK_OrderItemAddition_Extra_Price CHECK (Extra_Price >= 0),
    CONSTRAINT FK_OrderItemAddition_OrderItem FOREIGN KEY (Order_id, MenuItem_id)
        REFERENCES dbo.OrderItem (Order_id, MenuItem_id)
        ON DELETE CASCADE
        ON UPDATE NO ACTION,
    CONSTRAINT FK_OrderItemAddition_MenuItemAddition FOREIGN KEY (MenuItem_id, Addition_id)
        REFERENCES dbo.MenuItemAddition (MenuItem_id, Addition_id)
        ON DELETE NO ACTION
        ON UPDATE NO ACTION
);
GO

CREATE UNIQUE INDEX UQ_Orders_OneOpenPerTable
    ON dbo.Orders (Table_id)
    WHERE Status = N'Open' AND Table_id IS NOT NULL;

CREATE INDEX IX_Orders_Table_id    ON dbo.Orders (Table_id) WHERE Table_id IS NOT NULL;
CREATE INDEX IX_Orders_Customer_id ON dbo.Orders (Customer_id);
CREATE INDEX IX_Orders_Employee_id ON dbo.Orders (Employee_id);
CREATE INDEX IX_Orders_Status      ON dbo.Orders (Status) INCLUDE (Table_id);

CREATE INDEX IX_Payment_Paid_at ON dbo.Payment (Paid_at) INCLUDE (Amount, Method);
CREATE INDEX IX_Payment_Employee_id ON dbo.Payment (Employee_id);

CREATE INDEX IX_OrderItem_MenuItem_id ON dbo.OrderItem (MenuItem_id);
CREATE INDEX IX_MenuItem_Category_id  ON dbo.MenuItem (Category_id);
CREATE INDEX IX_MenuItemAddition_Addition_id ON dbo.MenuItemAddition (Addition_id);
CREATE INDEX IX_OrderItemAddition_Addition_id ON dbo.OrderItemAddition (Addition_id);
CREATE INDEX IX_Customer_Phone ON dbo.Customer (Phone);
GO

CREATE VIEW dbo.vw_OrderLine
AS
SELECT
    oi.Order_id,
    oi.MenuItem_id,
    mi.Name          AS MenuItem_name,
    oi.Quantity,
    oi.Main_Price,
    ISNULL(ex.ExtraTotal, 0) AS ExtraTotal,
    oi.Quantity * (oi.Main_Price + ISNULL(ex.ExtraTotal, 0)) AS LineTotal,
    oi.Notes
FROM dbo.OrderItem AS oi
JOIN dbo.MenuItem AS mi ON mi.MenuItem_id = oi.MenuItem_id
OUTER APPLY
(
    SELECT SUM(oia.Extra_Price * oia.Quantity) AS ExtraTotal
    FROM dbo.OrderItemAddition AS oia
    WHERE oia.Order_id    = oi.Order_id
      AND oia.MenuItem_id = oi.MenuItem_id
) AS ex;
GO

CREATE VIEW dbo.vw_OrderTotal
AS
SELECT l.Order_id, SUM(l.LineTotal) AS Total
FROM dbo.vw_OrderLine AS l
GROUP BY l.Order_id;
GO

CREATE VIEW dbo.vw_OpenOrder
AS
SELECT
    o.Order_id, o.Table_id, o.Customer_id, o.Employee_id, o.Is_take_away,
    o.Order_date,
    ISNULL(t.Total, 0) AS Total
FROM dbo.Orders AS o
LEFT JOIN dbo.vw_OrderTotal AS t ON t.Order_id = o.Order_id
WHERE o.Status = N'Open';
GO

CREATE VIEW dbo.vw_TableStatus
AS
SELECT
    tb.Table_id,
    tb.Capacity,
    CAST(CASE WHEN EXISTS
         (SELECT 1 FROM dbo.Orders AS o
          WHERE o.Table_id = tb.Table_id AND o.Status = N'Open')
         THEN 1 ELSE 0 END AS BIT) AS IsOccupied
FROM dbo.Tables AS tb;
GO

CREATE VIEW dbo.vw_DailySales
AS
SELECT
    CAST(p.Paid_at AS DATE) AS Sales_date,
    COUNT(*)                AS PaidOrders,
    SUM(p.Amount)           AS Revenue,
    SUM(CASE WHEN p.Method = N'Cash' THEN p.Amount ELSE 0 END) AS CashTotal,
    SUM(CASE WHEN p.Method = N'Card' THEN p.Amount ELSE 0 END) AS CardTotal,
    CAST(AVG(p.Amount) AS DECIMAL(10,2)) AS AvgOrderValue
FROM dbo.Payment AS p
GROUP BY CAST(p.Paid_at AS DATE);
GO

CREATE VIEW dbo.vw_SalesByItem
AS
SELECT
    CAST(p.Paid_at AS DATE) AS Sales_date,
    l.MenuItem_id,
    l.MenuItem_name,
    SUM(l.Quantity)  AS QuantitySold,
    SUM(l.LineTotal) AS Revenue
FROM dbo.vw_OrderLine AS l
JOIN dbo.Payment AS p ON p.Order_id = l.Order_id
GROUP BY CAST(p.Paid_at AS DATE), l.MenuItem_id, l.MenuItem_name;
GO

IF NOT EXISTS (SELECT 1 FROM dbo.Employee)
BEGIN

    INSERT dbo.Employee (Name, Role, Salary, Username, Password_hash, Phone)
    VALUES (N'أحمد مصطفى', N'Admin', 9000.00, N'ahmed.admin', N'HASH_PLACEHOLDER', N'01000000001');
    DECLARE @Admin INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.Employee (Name, Role, Salary, Username, Password_hash, Phone)
    VALUES (N'كريم عبد الله', N'Waiter', 5500.00, N'karim.waiter', N'HASH_PLACEHOLDER', N'01000000002');
    DECLARE @Waiter INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.Tables (Capacity) VALUES (2);
    DECLARE @T1 INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Tables (Capacity) VALUES (4);
    DECLARE @T2 INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Tables (Capacity) VALUES (4);
    DECLARE @T3 INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Tables (Capacity) VALUES (6);
    DECLARE @T4 INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.Customer (Name, Phone) VALUES (N'محمود السيد', N'01001234567');
    DECLARE @Cust1 INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Customer (Name, Phone) VALUES (N'هدى فتحي', N'01112345678');
    DECLARE @Cust2 INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Customer (Name, Phone) VALUES (N'عمرو حسن', N'01223456789');
    DECLARE @Cust3 INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Customer (Name, Phone) VALUES (N'Walk-in', NULL);
    DECLARE @Walkin INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.Category (Name) VALUES (N'مشروبات');
    DECLARE @CatDrinks INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Category (Name) VALUES (N'مشويات');
    DECLARE @CatGrill INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Category (Name) VALUES (N'حلويات');
    DECLARE @CatSweets INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) VALUES (N'شاي', 15.00, @CatDrinks, 1);
    DECLARE @ItemTea INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) VALUES (N'قهوة تركي', 25.00, @CatDrinks, 1);
    DECLARE @ItemCoffee INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) VALUES (N'عصير مانجو', 35.00, @CatDrinks, 1);
    DECLARE @ItemMango INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) VALUES (N'كباب', 180.00, @CatGrill, 1);
    DECLARE @ItemKebab INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) VALUES (N'شيش طاووق', 160.00, @CatGrill, 1);
    DECLARE @ItemShish INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) VALUES (N'أم علي', 60.00, @CatSweets, 0);
    DECLARE @ItemOmAli INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.Addition (Name, Price) VALUES (N'جبنة زيادة', 10.00);
    DECLARE @AddCheese INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Addition (Name, Price) VALUES (N'صوص حار', 5.00);
    DECLARE @AddSauce INT = CAST(SCOPE_IDENTITY() AS INT);
    INSERT dbo.Addition (Name, Price) VALUES (N'حجم كبير', 20.00);
    DECLARE @AddLarge INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.MenuItemAddition (MenuItem_id, Addition_id) VALUES (@ItemKebab, @AddCheese);
    INSERT dbo.MenuItemAddition (MenuItem_id, Addition_id) VALUES (@ItemKebab, @AddSauce);
    INSERT dbo.MenuItemAddition (MenuItem_id, Addition_id) VALUES (@ItemShish, @AddSauce);
    INSERT dbo.MenuItemAddition (MenuItem_id, Addition_id) VALUES (@ItemShish, @AddLarge);
    INSERT dbo.MenuItemAddition (MenuItem_id, Addition_id) VALUES (@ItemMango, @AddLarge);

    INSERT dbo.Orders (Customer_id, Table_id, Employee_id, Is_take_away, Order_date, Status)
    VALUES (@Cust1, @T2, @Waiter, 0, DATEADD(MINUTE, -110, SYSDATETIME()), N'Open');
    DECLARE @Order1 INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.OrderItem (Order_id, MenuItem_id, Quantity, Main_Price, Notes)
    VALUES (@Order1, @ItemKebab, 2, 180.00, N'مشوي زيادة');
    INSERT dbo.OrderItem (Order_id, MenuItem_id, Quantity, Main_Price, Notes)
    VALUES (@Order1, @ItemTea, 2, 15.00, NULL);
    INSERT dbo.OrderItemAddition (Order_id, MenuItem_id, Addition_id, Quantity, Extra_Price)
    VALUES (@Order1, @ItemKebab, @AddCheese, 1, 10.00);

    INSERT dbo.Payment (Order_id, Payment_no, Method, Amount, Paid_at, Employee_id)
    VALUES (@Order1, 1, N'Cash', 410.00, DATEADD(MINUTE, -90, SYSDATETIME()), @Waiter);
    UPDATE dbo.Orders SET Status = N'Paid' WHERE Order_id = @Order1;

    INSERT dbo.Orders (Customer_id, Table_id, Employee_id, Is_take_away, Order_date, Status)
    VALUES (@Walkin, NULL, @Waiter, 1, DATEADD(MINUTE, -20, SYSDATETIME()), N'Open');
    DECLARE @Order2 INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.OrderItem (Order_id, MenuItem_id, Quantity, Main_Price, Notes)
    VALUES (@Order2, @ItemMango, 1, 35.00, N'بدون سكر');
    INSERT dbo.OrderItemAddition (Order_id, MenuItem_id, Addition_id, Quantity, Extra_Price)
    VALUES (@Order2, @ItemMango, @AddLarge, 1, 20.00);

    INSERT dbo.Orders (Customer_id, Table_id, Employee_id, Is_take_away, Order_date, Status)
    VALUES (@Cust3, @T4, @Waiter, 0, DATEADD(MINUTE, -150, SYSDATETIME()), N'Cancelled');
    DECLARE @Order3 INT = CAST(SCOPE_IDENTITY() AS INT);

    INSERT dbo.OrderItem (Order_id, MenuItem_id, Quantity, Main_Price, Notes)
    VALUES (@Order3, @ItemShish, 1, 160.00, NULL);

    PRINT N'تم إدخال البيانات التجريبية.';
END
ELSE
BEGIN
    PRINT N'توجد بيانات بالفعل، تم تخطي القسم التجريبي.';
END
GO

SELECT N'Employee' AS Table_name, COUNT(*) AS Rows_count FROM dbo.Employee
UNION ALL SELECT N'Customer',           COUNT(*) FROM dbo.Customer
UNION ALL SELECT N'Tables',             COUNT(*) FROM dbo.Tables
UNION ALL SELECT N'Category',           COUNT(*) FROM dbo.Category
UNION ALL SELECT N'MenuItem',           COUNT(*) FROM dbo.MenuItem
UNION ALL SELECT N'Addition',           COUNT(*) FROM dbo.Addition
UNION ALL SELECT N'MenuItemAddition',   COUNT(*) FROM dbo.MenuItemAddition
UNION ALL SELECT N'Orders',             COUNT(*) FROM dbo.Orders
UNION ALL SELECT N'OrderItem',          COUNT(*) FROM dbo.OrderItem
UNION ALL SELECT N'OrderItemAddition',  COUNT(*) FROM dbo.OrderItemAddition
UNION ALL SELECT N'Payment',            COUNT(*) FROM dbo.Payment;
GO

SELECT o.Order_id, o.Table_id, o.Is_take_away, o.Status,
       o.Order_date, ISNULL(t.Total, 0) AS Order_total,
       p.Method, p.Amount, p.Paid_at, p.Employee_id AS Paid_by
FROM dbo.Orders AS o
LEFT JOIN dbo.vw_OrderTotal AS t ON t.Order_id = o.Order_id
LEFT JOIN dbo.Payment AS p       ON p.Order_id = o.Order_id
ORDER BY o.Order_id;
GO

SELECT * FROM dbo.vw_TableStatus ORDER BY Table_id;
SELECT * FROM dbo.vw_DailySales;
GO


use RestaurantDB
select * from employee