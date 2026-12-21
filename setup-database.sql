-- 1. Tạo Database
CREATE DATABASE PharmacyManagementSOA;
GO

USE PharmacyManagementSOA;
GO

-- 2. Tạo các Schema
CREATE SCHEMA auth;
GO
CREATE SCHEMA catalog;
GO
CREATE SCHEMA purchase;
GO
CREATE SCHEMA sales;
GO
CREATE SCHEMA inventory;
GO
CREATE SCHEMA report;
GO

-- 3. Tạo user (nếu chưa có)
-- CREATE LOGIN pharmacy_user WITH PASSWORD = 'YourPassword123!';
-- CREATE USER pharmacy_user FOR LOGIN pharmacy_user;
-- GRANT CONTROL ON DATABASE::PharmacyManagementSOA TO pharmacy_user;

PRINT 'Database setup completed!';
