-- Ensure we are using the correct database (Matches your TA's connection string)
CREATE DATABASE IF NOT EXISTS shop_db;
USE shop_db;

-- ==========================================
-- DDL: CREATE TABLES
-- ==========================================

-- Drop tables if they exist to allow clean reruns (Order matters due to foreign keys)
DROP TABLE IF EXISTS Bill_Items;
DROP TABLE IF EXISTS Bills;
DROP TABLE IF EXISTS Cart_Items;
DROP TABLE IF EXISTS Products;
DROP TABLE IF EXISTS Users;

-- 1. Users Table
CREATE TABLE Users (
    user_id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    wallet_balance DECIMAL(10, 2) DEFAULT 0.00
);

-- 2. Products Table
CREATE TABLE Products (
    product_id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    stock_quantity INT NOT NULL
);

-- 3. Cart_Items Table 
-- Uses a composite primary key to ensure a user can only have one cart entry per product
CREATE TABLE Cart_Items (
    user_id INT,
    product_id INT,
    quantity INT NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (user_id, product_id),
    FOREIGN KEY (user_id) REFERENCES Users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES Products(product_id) ON DELETE CASCADE
);

-- 4. Bills Table (Parent)
CREATE TABLE Bills (
    bill_id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT,
    total_amount DECIMAL(10, 2) NOT NULL,
    bill_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES Users(user_id) ON DELETE CASCADE
);

-- 5. Bill_Items Table (Composition: if a bill is deleted, its items are deleted)
CREATE TABLE Bill_Items (
    bill_id INT,
    product_id INT,
    quantity INT NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (bill_id, product_id),
    FOREIGN KEY (bill_id) REFERENCES Bills(bill_id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES Products(product_id) ON DELETE RESTRICT
);

-- ==========================================
-- DML: INSERT INITIAL DATA
-- ==========================================

-- Create the test user (user_id will be 1, matching the hardcoded ID in the Java code)
-- Giving the wallet a healthy balance of 10,000 to test checkouts
INSERT INTO Users (name, wallet_balance) 
VALUES ('Thumu Abhinav', 10000.00);

-- Insert 5 sample products into the inventory
INSERT INTO Products (name, price, stock_quantity) VALUES 
('Wireless Mouse', 850.00, 50),
('Mechanical Keyboard', 2500.00, 30),
('USB-C Hub', 1200.00, 100),
('Monitor Stand', 1500.00, 25),
('Noise Cancelling Headphones', 4500.00, 15);
