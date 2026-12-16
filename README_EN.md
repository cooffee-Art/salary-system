# Employee Salary Management System

> Java Console Edition — university capstone project
>
> **Stack:** Java SE + native JDBC + MySQL
>
> **No Spring Boot, no Vue, no browser, and no web container.**
>
> **Branch status:** `main` is the final console version. Bilingual UI, JDBC authentication, employee/department CRUD, salary persistence/history/CRUD, department reports, My Profile, and My Salary are complete.
>
> The previous Web version is archived on `legacy/main-web` and is no longer developed.
>
> Chinese version: [README.md](README.md)

---

## Table of Contents

1. [Overview](#1-overview)
2. [Features](#2-features)
3. [Tech Stack](#3-tech-stack)
4. [Requirements](#4-requirements)
5. [Quick Start](#5-quick-start)
6. [Project Structure](#6-project-structure)
7. [Database Setup](#7-database-setup)
8. [Database Configuration](#8-database-configuration)
9. [Build and Run](#9-build-and-run)
10. [Running in IntelliJ IDEA](#10-running-in-intellij-idea)
11. [Console Menus](#11-console-menus)
12. [Internationalization](#12-internationalization)
13. [Validation Rules](#13-validation-rules)
14. [Testing](#14-testing)
15. [Troubleshooting](#15-troubleshooting)
16. [Git Branches](#16-git-branches)
17. [Team](#17-team)
18. [Acceptance Status](#18-acceptance-status)
19. [Weekly Progress Tracking](#19-weekly-progress-tracking)

---

## 1. Overview

This project is a terminal-based employee salary management system for a school or small-company scenario. It demonstrates a layered plain-Java application:

- Console input and numbered menus
- Role-based access control
- Native JDBC persistence
- MySQL schema design with foreign keys and unique constraints
- ResourceBundle-based Chinese/English localization
- Reusable validation and calculation logic
- No framework dependency

The application starts with language selection, then login, then a role-specific main menu.

```text
Language selection
      ↓
JDBC login (falls back to in-memory demo accounts when MySQL is unavailable)
      ↓
Admin menu or employee menu
      ↓
Employee / department / salary / report / self-service operations
```

---

## 2. Features

### Implemented

- Admin and employee login with role-based menus
- PBKDF2 password hashing and verification
- Employee CRUD with pagination and keyword/department filters
- Department management
- Salary calculation, persistence, and payslip printing
- Department monthly salary report
- Employee self-service “My Profile”
- Employee self-service “My Salary”
- Salary history and admin salary CRUD (add / edit / delete)
- Chinese/English switching at runtime
- Validation for email, phone, password, dates, IDs, and amounts
- Native JDBC transactions and SQL error translation

### Deliberately excluded

- Spring Boot / Spring MVC / Spring Security
- Vue or any browser frontend
- Maven/Gradle build files
- JPA/MyBatis or any ORM

---

## 3. Tech Stack

| Layer | Technology | Notes |
| --- | --- | --- |
| Language | Java SE 17+ | Tested with JDK 25 |
| Database | MySQL 8.0+ | InnoDB, utf8mb4 |
| Persistence | Native JDBC | `java.sql` + MySQL Connector/J |
| Localization | `ResourceBundle` | `messages_zh.properties`, `messages_en.properties` |
| Input | `Scanner` | UTF-8 console input |
| Build | `javac` / `java` | No Maven or Gradle |
| Testing | Plain `main` test drivers | No JUnit framework |

`pom.xml` is intentionally absent. The project is not a Maven project.

Review check:

```bash
grep -RniE "spring-boot|springframework|org\.springframework|vue" src resources sql scripts
```

The result must be empty.

---

## 4. Requirements

| Software | Requirement |
| --- | --- |
| JDK | 17 / 21 / 25 (21 LTS recommended; 25 tested) |
| MySQL | 8.0 or newer |
| MySQL Connector/J | 8.4+; put the JAR in `lib/` |
| Terminal | Windows PowerShell, macOS Terminal, or Linux shell |
| IDE (optional) | IntelliJ IDEA or VS Code |

### Check the environment

```powershell
java -version
javac -version
mysql --version
```

`java` and `javac` must come from the same JDK.

On Windows, the Oracle `javapath` launcher can be broken. If `javac -version` crashes or prints nothing, set `JAVA_HOME` explicitly:

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
javac -version
```

The scripts in `scripts/` also try to locate a usable JDK automatically.

---

## 5. Quick Start

```powershell
# 1. Enter the project
cd C:\path\to\salary-system

# 2. Create the database and seed data (Windows PowerShell: redirect through cmd)
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < sql\init.sql"

# 3. Create the local connection file
Copy-Item database.properties.example database-local.properties
# Edit database-local.properties and set db.password

# 4. Compile and run
.\scripts\run-console.ps1 -DatabaseProperties database-local.properties
```

Default login after `sql/init.sql`:

| Username | Password | Role | Bound employee |
| --- | --- | --- | --- |
| `admin` | `Admin@123` | ADMIN | none |
| `employee` | `User@123` | EMPLOYEE | E002 Lina |
| `zhangwei` | `Employee@1` | EMPLOYEE | E001 Zhang Wei |
| `machao` | `Employee@1` | EMPLOYEE (former employee) | E012 Ma Chao |

Passwords are stored as PBKDF2 hashes; they cannot be recovered from the database.

---

## 6. Project Structure

```text
salary-system/
├── .gitignore                        # Ignore local passwords, JARs, build output and IDE files
├── src/com/salary/console/
│   ├── Main.java                     # Entry point
│   ├── ConsoleApplication.java       # Language/login/main-menu loop
│   ├── config/
│   │   └── DatabaseConfig.java       # Environment/file/default configuration
│   ├── db/
│   │   ├── DatabaseManager.java      # Connection factory and availability check
│   │   └── JdbcOperations.java       # Transactions and SQLException translation
│   ├── dao/
│   │   ├── DepartmentDao.java
│   │   ├── EmployeeDao.java
│   │   ├── SalaryDao.java
│   │   ├── UserDao.java
│   │   └── UserRecord.java
│   ├── i18n/
│   │   └── I18n.java                 # ResourceBundle wrapper
│   ├── model/
│   │   ├── Department.java
│   │   ├── Employee.java
│   │   ├── EmployeePage.java
│   │   ├── Role.java
│   │   └── Session.java
│   ├── salary/
│   │   ├── model/SalaryRecord.java
│   │   ├── service/SalaryCalculator.java
│   │   ├── util/SalarySlipFormatter.java
│   │   ├── util/SalaryHistoryFormatter.java
│   │   ├── util/ReportFormatter.java
│   │   ├── util/TextAlign.java
│   │   └── SalaryTestMain.java
│   ├── security/
│   │   └── PasswordHasher.java       # PBKDF2-SHA256
│   ├── service/
│   │   ├── AuthService.java
│   │   ├── AuthServiceFactory.java
│   │   ├── DepartmentService.java
│   │   ├── EmployeeService.java
│   │   ├── SalaryService.java
│   │   ├── Permission.java
│   │   ├── PermissionGuard.java
│   │   └── impl/
│   │       ├── InMemoryAuthService.java
│   │       └── JdbcAuthService.java
│   ├── validation/
│   │   ├── Validator.java
│   │   └── ValidationException.java
│   └── ui/
│       ├── EmployeeMenu.java
│       ├── SalaryMenu.java
│       ├── ReportMenu.java
│       ├── InputReader.java
│       ├── Menu.java
│       ├── MenuItem.java
│       └── EndOfInputException.java
├── resources/
│   ├── messages_zh.properties
│   └── messages_en.properties
├── sql/
│   └── init.sql                      # Schema + seed data
├── scripts/
│   ├── run-console.ps1
│   ├── test-console.ps1
│   ├── test-self-service.ps1
│   ├── generate_salary_seed.py
│   └── jdk-common.ps1
├── tests/
│   ├── com/salary/console/EmployeeJdbcTestMain.java
│   ├── com/salary/console/SalaryJdbcTestMain.java
│   ├── com/salary/console/EmployeeSelfServiceTestMain.java
│   ├── com/salary/console/SalarySelfServiceTestMain.java
│   ├── com/salary/console/BilingualStartupTestMain.java
│   ├── com/salary/console/ValidatorTestMain.java
│   └── com/salary/console/TestSupport.java
├── test/
│   └── SelfCheck.java
├── docs/
│   ├── console-employee.md
│   ├── console-self-service.md
│   ├── db-design.md
│   └── test/
├── lib/
│   ├── README.md
│   └── mysql-connector-j-9.7.0.jar   # Local only, ignored by Git
├── database.properties.example
├── database-local.properties         # Local only, ignored by Git
├── README.md                         # Chinese README
└── README_EN.md                      # This English README
```

> The `ConsoleApplication` file is at `src/com/salary/console/ConsoleApplication.java`, not under `ui/`.

---

## 7. Database Setup

### 7.1 Start MySQL

Windows:

```powershell
Get-Service MySQL80
Start-Service MySQL80
```

macOS:

```bash
brew services start mysql
```

Linux:

```bash
sudo systemctl start mysql
```

### 7.2 Create the schema

From the project root:

```powershell
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < sql\init.sql"
```

Database name:

```text
salary_db
```

`sql/init.sql` contains `UNIQUE KEY uk_emp_no (emp_no)`. If an old database lacks it, back up, remove duplicate employee numbers, then run:

```sql
ALTER TABLE sys_employee ADD UNIQUE KEY uk_emp_no (emp_no);
```

Tables:

```text
sys_user
sys_department
sys_employee
sys_salary
```

Seed data:

```text
6 departments
13 employees
4 users
736 salary records
```

> `sql/init.sql` drops and recreates the four tables. Only run it against a local or test database.
>
> This version adds `leave_date` and continuous monthly salary history. If your local database is from an earlier version, re-run `init.sql` to update the schema; this resets data, so back up first.

### 7.3 Verify

```sql
USE salary_db;

SHOW TABLES;

SELECT COUNT(*) FROM sys_department;
SELECT COUNT(*) FROM sys_employee;
SELECT COUNT(*) FROM sys_user;
SELECT COUNT(*) FROM sys_salary;
```

Expected:

```text
6
13
4
736
```

---

## 8. Database Configuration

Configuration is resolved by `DatabaseConfig.load()`.

### Priority

1. Environment variables:
   - `SALARY_DB_URL`
   - `SALARY_DB_USER`
   - `SALARY_DB_PASSWORD`
2. Legacy environment variables:
   - `DB_URL`
   - `DB_USER`
   - `DB_PASSWORD`
3. File specified by `-Dsalary.db.config=...`
4. Automatic discovery: starting from the working directory, search upward for:
   - `database-local.properties`
   - `database.properties`
5. Built-in defaults:
   - `jdbc:mysql://localhost:3306/salary_db...`
   - user `root`
   - empty password

### Example local file

`database.properties.example`:

```properties
db.url=jdbc:mysql://localhost:3306/salary_db?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
db.user=root
db.password=replace_with_your_local_password
```

Copy it to `database-local.properties` and set the real password.

`database-local.properties` is ignored by Git. Do not hardcode passwords in Java source files and do not commit them.

If the password is empty or a placeholder, startup prints a localized warning and does not attempt a database connection. The ignore rules cover `database-local.properties`, `.local/`, `lib/*.jar`, `out/`, `test-out/`, and `.idea/`.

### How passwords work

Application users are stored in `sys_user.password_hash` as PBKDF2-SHA256 hashes:

```text
pbkdf2$sha256$120000$salt$hash
```

The application verifies a submitted password with `PasswordHasher.verify(...)`. The original password cannot be recovered from the hash.

The MySQL `root` password is only used to open the JDBC connection. It is different from the application login passwords.

---

## 9. Build and Run

### 9.1 PowerShell script (recommended)

```powershell
cd C:\path\to\salary-system
.\scripts\run-console.ps1 -DatabaseProperties database-local.properties
```

The script:

1. Finds a usable JDK.
2. Compiles all files under `src/` with `--release 17`.
3. Starts `com.salary.console.Main`.
4. Adds UTF-8 JVM flags.

### 9.2 Manual build

```powershell
cd C:\path\to\salary-system

New-Item -ItemType Directory -Force out | Out-Null

$sources = Get-ChildItem -Recurse -Filter *.java -Path src |
    ForEach-Object { $_.FullName }

javac -encoding UTF-8 --release 17 -cp "lib/*" -d out $sources
```

The compiled classes appear under:

```text
out/com/salary/console/
```

### 9.3 Manual run

```powershell
java "-Dfile.encoding=UTF-8" `
     "-Dstdout.encoding=UTF-8" `
     "-Dstderr.encoding=UTF-8" `
     "-Dsalary.db.config=C:\path\to\salary-system\database-local.properties" `
     -cp "out;resources;lib/*" com.salary.console.Main
```

If you run from the project root, the `-Dsalary.db.config` option can be omitted because `database-local.properties` is discovered automatically.

### 9.4 macOS/Linux

```bash
mkdir -p out
find src -name "*.java" > sources.txt
javac -encoding UTF-8 --release 17 -cp "lib/*" -d out @sources.txt
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
  -cp "out:resources:lib/*" com.salary.console.Main
```

---

## 10. Running in IntelliJ IDEA

The project is a plain Java project, not a Maven project.

1. Open the project root.
2. Mark `src` as **Sources Root**.
3. Mark `resources` as **Resources Root**.
4. Mark `tests` and `test` as **Test Sources Root** if you want to run tests.
5. Add `lib/mysql-connector-j-8.4.0.jar` or `lib/mysql-connector-j-9.7.0.jar` as a module library.
6. Create an **Application** run configuration:
   - Main class: `com.salary.console.Main`
   - Module: `salary-system`
   - Working directory: project root
   - VM options:

```text
-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8
```

7. Run it.

If IDEA still shows an old Spring Boot configuration, delete it. The old class `com.example.salarysystem.SalarySystemApplication` no longer exists.

If the IDE reports “no main class”, run:

```text
File → Invalidate Caches / Restart
```

and confirm `src` is marked as Sources Root.

---

## 11. Console Menus

### Startup language selection

```text
==============================================================
 Employee Salary Management System
 员工薪资管理系统
==============================================================
 1. English
 2. 中文
 0. Exit / 退出
==============================================================
Please select / 请选择:
```

### Admin main menu

```text
1. Employee Management
2. Salary Management
3. Department Report
4. Switch Language
5. Logout
0. Exit
```

### Employee main menu

```text
1. My Profile
2. My Salary
3. Switch Language
4. Logout
0. Exit
```

### Employee Management

```text
1. Search Employees
2. Add Employee
3. Edit Employee
4. Delete / Mark as Left
5. Department Management
6. Switch Language
0. Exit
```

### Salary Management

```text
1. Record and Save Salary
2. Find by Employee / Month
3. Employee salary history
4. Edit Salary
5. Delete Salary
6. Calculate Salary
0. Exit
```

### Department Report

Enter a month in `yyyy-MM` format to print a department-level summary:

- Department
- Headcount
- Total base pay
- Total bonus
- Total deduction
- Total net pay

The report is formatted for the terminal and supports Chinese/English labels.

---

## 12. Internationalization

Localization uses Java `ResourceBundle`.

Files:

```text
resources/messages_zh.properties
resources/messages_en.properties
```

Current size:

```text
156 Chinese keys
156 English keys
0 missing keys
```

Usage:

```java
import com.salary.console.i18n.I18n;
import java.util.Locale;

System.out.println(I18n.get("menu.employee"));
System.out.println(I18n.get("validation.required", "Email"));
I18n.setLocale(Locale.ENGLISH);
```

Rules for contributors:

1. Never hardcode user-facing Chinese or English in Java code.
2. Add every new key to both properties files.
3. Use `{0}`, `{1}` for parameters.
4. Use lowercase dotted keys such as `employee.name.required`.

The language can be switched at startup and from the main menu. All menus, validation errors, payslips, report headers, and prompts are localized.

---

## 13. Validation Rules

Implemented by `com.salary.console.validation.Validator`.

| Field | Rule |
| --- | --- |
| Employee number | Required, max 20 characters |
| Name | Required, max 50 characters |
| Email | Required, valid email shape, max 100 characters |
| Phone | Must match `^1[3-9]\d{9}$`: 11 digits, starts with 1, second digit 3-9 |
| Department | Must exist |
| Date | `yyyy-MM-dd`; cannot be in the future |
| Password | At least 8 characters; upper, lower, digit, special character; no whitespace |
| Username | 4–20 letters, digits, or underscores |
| Amount | Non-negative `BigDecimal`, rounded to two decimal places |
| Deduction | Must not exceed base pay + bonus |

Validation failures become localized `ValidationException` messages.

---

## 14. Testing

### 14.1 Unit and localization tests

```powershell
.\scripts\test-console.ps1
```

Result:

```text
Validator and localization: 578 checks passed.
Bilingual startup: 12 checks passed.
```

### 14.2 JDBC tests

Create a dedicated test database whose name starts with `salary_console_test_`. `sql/init.sql` hard-codes `salary_db`, so do not run it directly against the main database; copy and replace the database name first:

```powershell
$testDb = "salary_console_test_review"
$sql = (Get-Content sql\init.sql -Raw -Encoding UTF8) -replace "salary_db", $testDb
$tmp = Join-Path $env:TEMP "init-test.sql"
[System.IO.File]::WriteAllText($tmp, $sql, (New-Object System.Text.UTF8Encoding($false)))
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < `"$tmp`""
```

Create `.local\console-test.properties` (ignored by Git) pointing to that test database, then run:

```powershell
.\scripts\test-console.ps1 -DatabaseProperties .local\console-test.properties
```

Result:

```text
Salary JDBC: 32 checks passed.
Employee/department JDBC: 56 checks passed.
```

The employee test clears business data before running and drops the test salary table at the end. Use a dedicated database only.

### 14.3 Self-service tests

```powershell
.\scripts\test-self-service.ps1 -DatabaseProperties .local\self-test.properties
```

Result:

```text
Employee self-service and boundaries: 82 checks passed.
Salary self-service: 21 checks passed.
```

### 14.4 White-box self-check

```powershell
javac -encoding UTF-8 -cp "out" -d test-out test/SelfCheck.java

java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" `
  "-Dsalary.db.config=.local\selfcheck.properties" `
  -cp "out;test-out;resources;lib/*" SelfCheck
```

Result:

```text
71 passed, 0 failed
```

### 14.5 Test summary

| Suite | Checks |
| --- | ---: |
| Validation / localization | 578 |
| Bilingual startup | 12 |
| Salary JDBC | 32 |
| Employee/department JDBC | 56 |
| Employee self-service | 82 |
| Salary self-service | 21 |
| Login/permission self-check | 71 |

---

## 15. Troubleshooting

### 15.1 `Access denied for user 'root'@'localhost'`

The MySQL password in `database-local.properties` is wrong, or an environment variable overrides it.

Check:

```powershell
Get-Content database-local.properties
Get-ChildItem Env:SALARY_DB_*
Get-ChildItem Env:DB_*
```

### 15.2 `Unknown database 'salary_db'`

Run:

```powershell
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < sql\init.sql"
```

### 15.3 `No suitable driver found`

Put the Connector/J JAR in `lib/` and make sure the runtime classpath contains:

```text
lib/*
```

There is no `pom.xml`; do not add a Maven dependency.

### 15.4 Chinese characters are garbled

- Compile with `-encoding UTF-8`.
- Run with:

```text
-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8
```

- On Windows, run `chcp 65001` first.
- Use `utf8mb4` for the database, tables, and connection.

### 15.5 `Compilation failed. Use JDK 17 or later.` with no compiler output

This usually means the `javac` on `PATH` is broken (often the Oracle `javapath` launcher).

Test:

```powershell
Get-Command javac
javac -version
```

If `javac -version` crashes, set `JAVA_HOME` to a real JDK:

```powershell
# Use the installed path on your machine; JDK 17/21/25 are supported
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
javac -version
```

The scripts under `scripts/` also probe `JAVA_HOME`, the Windows registry, and common JDK folders.

### 15.6 `Database operation failed`

The normal message is intentionally generic. Add this JVM option temporarily:

```text
-Dsalary.db.debug=true
```

Then reproduce the error. The console prints the real `SQLException`:

| Stack trace | Meaning |
| --- | --- |
| `Access denied for user` | Wrong password |
| `Communications link failure` | MySQL not running / wrong port |
| `Unknown database 'salary_db'` | Database not initialized |
| `No suitable driver found` | JDBC driver not on classpath |

### 15.7 IDEA still runs `SalarySystemApplication`

Delete the old Spring Boot run configuration and create an **Application** configuration with main class `com.salary.console.Main`.

If a Maven tool window is still present, unlink the old Maven project. The project has no `pom.xml`.

### 15.8 `ResourceBundle` cannot find messages

Confirm that `resources` is on the runtime classpath and the files are named exactly:

```text
messages_zh.properties
messages_en.properties
```

---

## 16. Git Branches

```text
main                      # Final console version
└── legacy/main-web       # Archived Web version, no longer developed

feature/console-refactor  # Historical integration branch (merged)
```

Branch policy:

| Branch | Purpose | Status |
| --- | --- | --- |
| `main` | Final console version | Active |
| `legacy/main-web` | Old Web version | Archived |
| `feature/console-*` | Feature branches | Merged, may be deleted |
| `hotfix/*` | Urgent fixes | PR to `main` |
| `docs/*` | Documentation | PR to `main` |

For future changes:

```bash
git switch main
git pull origin main
git switch -c feature/<topic>
```

Open a pull request targeting `main`.

### Commit message examples

```text
feat(console): add salary export
feat(i18n): add report labels
fix(db): improve connection diagnostics
test(validation): add boundary cases
docs: update English README
```

### Release tag

After acceptance:

```bash
git switch main
git pull origin main
git tag -a v1.0-console -m "Console version accepted"
git push origin main --tags
```

---

## 17. Team

| Role | Member | Responsibilities |
| --- | --- | --- |
| Lead / architecture / i18n / Git / weekly summary | **Charles** | Console architecture, main loop, bilingual i18n, Git merges, code review, weekly progress tracking |
| Employee module / validation | **Ming** | Employee and department CRUD, validation, JDBC persistence, self-service “My Profile” |
| Salary / reports | **Leo** | Salary calculation, payslip formatting, salary persistence/history/CRUD, department monthly report |
| Database / authentication / QA | **Lucas** | MySQL schema and `init.sql`, JDBC login and role permissions, session identity binding, self-service testing and black-box testing |

---

## 18. Acceptance Status

- [x] No Spring Boot or Vue dependency
- [x] Native JDBC with MySQL
- [x] `sql/init.sql` runs against an empty database
- [x] Default administrator can log in
- [x] Chinese/English switching works
- [x] Email, phone, password, and amount validation works
- [x] Employee CRUD works
- [x] Salary calculation, persistence, and payslip work
- [x] Department monthly report works
- [x] Employee can only view their own profile and salary
- [x] Admin and employee permissions are separated
- [x] README commands are reproducible
- [ ] Weekly progress records are committed (use the template in section 19)
- [ ] Week 15 completeness reaches 80% (based on real reports, commits/PRs, and test evidence)

Final test baseline:

```text
Validator and localization: 578 checks passed.
Bilingual startup: 12 checks passed.
Salary JDBC: 32 checks passed.
Employee/department JDBC: 56 checks passed.
Employee self-service and boundaries: 82 checks passed.
Salary self-service: 21 checks passed.
SelfCheck: 71 passed, 0 failed.
```

Current database seed:

```text
6 departments
13 employees
4 users
736 salary records
```

---

## 19. Weekly Progress Tracking

Charles summarizes the weekly record and commits it once per week. Each member must provide real commit/PR/test evidence; do not enter only “done”.

| Week | Date | Member | Completed this week | Evidence (commit / PR / test) | Blockers | Next week | Completeness |
| --- | --- | --- | --- | --- | --- | --- | --- |
| W__ | yyyy-MM-dd | Member | Concrete feature or document | commit hash / PR link / test output | None / concrete blocker | Verifiable goal | __% |
| W15 | yyyy-MM-dd | All members | Console features and regression | commit / PR / test result | None / concrete blocker | Acceptance and fixes | Target ≥ 80% |

Acceptance requirements:

- At least one real record per week, reviewed and committed by Charles;
- Completion is measured as accepted items / total acceptance items;
- Week 15 must reach at least 80% before final acceptance;
- Evidence must be verifiable through Git history, PRs, or test output.

---

## Notes

- `database-local.properties` and `lib/*.jar` are local-only and ignored by Git.
- The SQL script is destructive; use it only for local development or dedicated test databases.
- The console is UTF-8; Windows users should use `chcp 65001`.
- The project intentionally has no `pom.xml`; use `javac` and `java` directly.
