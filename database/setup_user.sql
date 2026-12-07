-- Run once as the MySQL administrator (root) to create a database and a user for BankFlow.
CREATE DATABASE IF NOT EXISTS bankflow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'bankflow'@'localhost' IDENTIFIED BY 'ChangeMe123!';
GRANT ALL PRIVILEGES ON bankflow.* TO 'bankflow'@'localhost';
FLUSH PRIVILEGES;
