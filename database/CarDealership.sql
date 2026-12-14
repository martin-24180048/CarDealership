-- Курсова работа "Автокъща": база данни, таблица и примерни записи.
-- Изпълнява се веднъж в SQL Server Management Studio (бутон Execute).

IF DB_ID('CarDealership') IS NULL
    CREATE DATABASE CarDealership;
GO

USE CarDealership;
GO

IF OBJECT_ID('cars', 'U') IS NULL
BEGIN
    CREATE TABLE cars (
        id        INT IDENTITY(1,1) PRIMARY KEY,  -- номерът се задава автоматично
        brand     NVARCHAR(50)  NOT NULL,         -- марка
        model     NVARCHAR(50)  NOT NULL,         -- модел
        year_made INT           NOT NULL,         -- година на производство
        mileage   INT           NOT NULL,         -- пробег в километри
        fuel      NVARCHAR(20)  NOT NULL,         -- вид гориво
        price     DECIMAL(10,2) NOT NULL          -- цена в евро
    );

    INSERT INTO cars (brand, model, year_made, mileage, fuel, price) VALUES
        (N'Toyota',     N'Corolla', 2019,  85000, N'Бензин',        14500),
        (N'Volkswagen', N'Golf',    2017, 142000, N'Дизел',         11900),
        (N'BMW',        N'320d',    2020,  98000, N'Дизел',         23900),
        (N'Skoda',      N'Octavia', 2018, 156000, N'Газ',           10800),
        (N'Tesla',      N'Model 3', 2022,  41000, N'Електрически',  28500);
END
GO
