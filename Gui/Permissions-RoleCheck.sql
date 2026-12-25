USE RestaurantDB;
GO

SELECT Role AS الدور, COUNT(*) AS عدد_الموظفين
FROM dbo.Employee
GROUP BY Role;
GO

SELECT CASE
           WHEN EXISTS (SELECT 1 FROM dbo.Employee WHERE Role = N'Admin')
                THEN N'تمام: فيه مدير واحد على الأقل'
           ELSE N'خطر: مفيش أي مدير في الجدول'
       END AS فحص_الصلاحية;
GO

SELECT e.Employee_id AS الكود,
       e.Name        AS الاسم,
       e.Role        AS الدور,
       CASE WHEN EXISTS (SELECT 1 FROM dbo.Orders  o WHERE o.Employee_id = e.Employee_id)
              OR EXISTS (SELECT 1 FROM dbo.Payment p WHERE p.Employee_id = e.Employee_id)
            THEN N'ليه حركة — الحذف مرفوض'
            ELSE N'ينفع يتحذف'
       END AS حالة_الحذف
FROM dbo.Employee AS e
ORDER BY e.Name;
GO
