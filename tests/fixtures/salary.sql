-- Test-only payroll table; integration uses Lucas's final schema.
CREATE TABLE sys_salary (
    id INT AUTO_INCREMENT PRIMARY KEY,
    emp_id INT NOT NULL,
    salary_month VARCHAR(7) NOT NULL,
    base_pay DECIMAL(10,2) NOT NULL,
    bonus DECIMAL(10,2) DEFAULT 0,
    deduction DECIMAL(10,2) DEFAULT 0,
    actual_pay DECIMAL(10,2) NOT NULL,
    FOREIGN KEY (emp_id) REFERENCES sys_employee(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
