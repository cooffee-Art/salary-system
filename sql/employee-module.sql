-- Employee/department module baseline. Run against a NEW console schema selected by the caller.
-- Does not drop tables, create accounts, or change existing Web-version tables.
-- Lucas owns the final sql/init.sql and sys_user/sys_salary definitions.
CREATE TABLE IF NOT EXISTS sys_department (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    dept_name VARCHAR(50) NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_department_name (dept_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS sys_employee (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    emp_no VARCHAR(20) NOT NULL,
    name VARCHAR(50) NOT NULL,
    gender CHAR(1) DEFAULT NULL COMMENT 'M/F; NULL=unspecified',
    email VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    dept_id INT NOT NULL,
    hire_date DATE DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    UNIQUE KEY uk_employee_number (emp_no),
    UNIQUE KEY uk_employee_email (email),
    UNIQUE KEY uk_employee_phone (phone),
    CONSTRAINT fk_console_employee_department FOREIGN KEY (dept_id) REFERENCES sys_department(id),
    CONSTRAINT ck_employee_status CHECK (status IN (0,1)),
    CONSTRAINT ck_employee_gender CHECK (gender IS NULL OR gender IN ('M','F'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
