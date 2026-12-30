-- Create one isolated schema and dedicated user per microservice
CREATE DATABASE IF NOT EXISTS auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS book_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS borrow_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS fine_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'auth_user'@'%' IDENTIFIED BY 'auth_pass_change_me';
CREATE USER IF NOT EXISTS 'book_user'@'%' IDENTIFIED BY 'book_pass_change_me';
CREATE USER IF NOT EXISTS 'borrow_user'@'%' IDENTIFIED BY 'borrow_pass_change_me';
CREATE USER IF NOT EXISTS 'fine_user'@'%' IDENTIFIED BY 'fine_pass_change_me';
CREATE USER IF NOT EXISTS 'notification_user'@'%' IDENTIFIED BY 'notification_pass_change_me';

GRANT ALL PRIVILEGES ON auth_db.* TO 'auth_user'@'%';
GRANT ALL PRIVILEGES ON book_db.* TO 'book_user'@'%';
GRANT ALL PRIVILEGES ON borrow_db.* TO 'borrow_user'@'%';
GRANT ALL PRIVILEGES ON fine_db.* TO 'fine_user'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'notification_user'@'%';

FLUSH PRIVILEGES;
