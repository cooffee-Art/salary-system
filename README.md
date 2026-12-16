# 员工薪资管理系统（Java Console Edition）

> 大学期末项目 · 纯 Java 控制台应用程序
>
> 技术栈：Java SE + JDBC + MySQL
> **不使用 Spring Boot、Vue、浏览器或任何 Web 容器。**
>
> **Branch status:** `main` — final console version. Bilingual UI, JDBC authentication, employee/department CRUD, salary persistence/history/CRUD, department report, My Profile and My Salary are complete.
>
> **分支状态：** `main` 为最终控制台版本；双语、JDBC 登录、员工/部门 CRUD、薪资入库/历史/增删改查、部门报表、我的信息/我的薪资均已完成。旧版 Web 主分支保留在 `legacy/main-web`。
>
> English version: [README_EN.md](README_EN.md)

---

## 1. 项目简介

本项目是一个面向学校/企业场景的员工薪资管理控制台程序，支持：

- 管理员 / 普通员工登录与角色权限
- 员工信息管理（新增、查询、修改、删除）
- 部门管理
- 薪资计算、薪资入库、历史查询、增删改查与工资条打印
- 部门月度薪资报表
- 普通员工“我的信息 / 我的薪资”
- 中英文双语切换
- 严格的数据验证（邮箱、手机号、密码、金额等）
- MySQL 数据持久化（原生 JDBC）

当前已完整接通：语言选择 → JDBC 登录 → 员工/部门管理 → 薪资入库/工资条 → 部门报表 → 我的信息/我的薪资。

程序通过终端菜单交互，不依赖图形界面或浏览器。

---

## 2. 技术栈

| 层次 | 技术 | 说明 |
| --- | --- | --- |
| 语言 | Java SE 17+ | 纯 Java，无 Spring |
| 数据库 | MySQL 8.0+ | InnoDB / utf8mb4 |
| 持久化 | 原生 JDBC | `java.sql` + MySQL Connector/J |
| 本地化 | `ResourceBundle` | `messages_zh.properties` / `messages_en.properties` |
| 输入 | `Scanner` | 控制台交互 |
| 构建 | `javac` / `java` | 不依赖 Maven/Gradle |

> 项目中不应出现 `spring-boot`、`spring-web`、`vue` 等依赖。
>
> 评审时可执行 `grep -RniE "spring-boot|springframework|org\.springframework|vue" src resources sql scripts` 检查，结果应为空。

---

## 3. 运行环境要求

| 软件 | 版本要求 |
| --- | --- |
| JDK | 17 / 21 / 25（推荐 21 LTS；已验证 25） |
| MySQL | 8.0+ |
| MySQL Connector/J | 8.4.0（放在 `lib/`） |
| 终端 | Windows PowerShell / macOS Terminal / Linux Shell |
| IDE（可选） | IntelliJ IDEA / VS Code |

### 检查环境

```bash
java -version
javac -version
mysql --version
```

确保 `java` 和 `javac` 来自同一个 JDK。

如果 `javac -version` 没有输出、直接崩溃，或脚本提示 `Compilation failed` 但看不到编译器错误，通常是 Windows 的 Oracle `javapath` 启动器损坏。请把 `JAVA_HOME` 指向真实 JDK，例如：

```powershell
# 以本机安装路径为准；JDK 17/21/25 均可
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
javac -version
```

脚本会自动在 `JAVA_HOME`、注册表和常见 JDK 目录中寻找可用 JDK；设置 `JAVA_HOME` 后重新运行即可。

---

## 4. 项目结构

```text
salary-system/
├── .gitignore                        # 忽略密码配置、驱动 JAR、构建产物和 IDE 文件
├── README.md                         # 中文说明
├── README_EN.md                      # 英文说明
├── database.properties.example       # 本地数据库配置模板
├── src/com/salary/console/
│   ├── Main.java                     # 程序入口
│   ├── ConsoleApplication.java       # 语言选择/登录/主菜单循环
│   ├── config/
│   │   └── DatabaseConfig.java       # JDBC 配置（环境变量/配置文件）
│   ├── db/
│   │   ├── DatabaseManager.java      # 连接管理与可用性探测
│   │   └── JdbcOperations.java       # 事务、异常转换
│   ├── dao/                          # Employee/Department/User/Salary JDBC DAO
│   ├── i18n/I18n.java                # ResourceBundle 封装
│   ├── model/                        # Employee/Department/Session/Role
│   ├── salary/
│   │   ├── model/SalaryRecord.java
│   │   ├── service/SalaryCalculator.java
│   │   └── util/                     # 工资条、历史、部门报表格式化
│   ├── security/PasswordHasher.java  # PBKDF2
│   ├── service/                      # 业务服务、权限、登录工厂
│   ├── validation/                   # 邮箱/手机号/密码/日期校验
│   └── ui/                           # Menu、InputReader、员工/薪资/报表菜单
├── resources/
│   ├── messages_zh.properties        # 中文语言包
│   └── messages_en.properties        # 英文语言包
├── sql/
│   └── init.sql                      # 建库、建表、测试数据（唯一初始化脚本）
├── scripts/
│   ├── run-console.ps1               # 编译并启动
│   ├── test-console.ps1              # 校验/薪资/员工 JDBC 回归
│   ├── test-self-service.ps1         # 我的信息/我的薪资自助查询回归
│   ├── generate_salary_seed.py       # 连续月度薪资种子生成脚本
│   └── jdk-common.ps1                # 自动查找可用 JDK
├── tests/                            # 员工/薪资/自助查询 JDBC 测试
├── test/SelfCheck.java               # 登录/权限/哈希白盒自检
├── docs/
│   ├── console-employee.md           # 员工模块交付与复现说明
│   ├── console-self-service.md       # 自助查询交付与复现说明
│   ├── db-design.md                  # 数据库设计与约束说明
│   └── test/                         # 控制台测试用例、报告与证据
├── lib/
│   ├── README.md                     # JDBC 驱动下载说明
│   └── mysql-connector-j-8.4.0.jar   # 本地放入，不提交（8.4+ 可用）
├── out/                              # 编译输出（git 忽略）
└── .idea/                            # 本地 IDE 配置（git 忽略）
```

> `sql/init.sql` 是唯一的数据库初始化脚本；员工/部门、JDBC 登录、薪资入库/历史/增删改查、部门报表、我的信息/我的薪资均已接入。
>
> `database-local.properties`、`lib/*.jar`、`out/`、`test-out/`、`.idea/` 均为本地文件，不提交 Git。

---

## 5. 初始化数据库

### 5.1 启动 MySQL

确保 MySQL 服务已启动：

```bash
# Windows（管理员 PowerShell）
net start MySQL80

# macOS（Homebrew）
brew services start mysql
```

### 5.2 执行初始化脚本

在项目根目录执行：

Windows PowerShell（`<` 重定向必须交给 `cmd`）：

```powershell
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < sql\init.sql"
```

macOS / Linux：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/init.sql
```

也可以使用 MySQL Workbench 或 HeidiSQL：

1. 连接本地 MySQL；
2. 打开 `sql/init.sql`；
3. 选择目标数据库；
4. 执行脚本。

脚本会创建：

```text
salary_db
├── sys_user          # 登录用户与角色
├── sys_department    # 部门
├── sys_employee      # 员工
└── sys_salary        # 月度薪资
```

> 警告：`init.sql` 会删除并重建这四张表，仅用于本地练习或测试库。
>
> 本版本新增 `leave_date` 字段与连续月度薪资历史；如果本地还是旧库，需要重新执行 `init.sql` 升级表结构（会重置数据，请先备份）。
>
> `sql/init.sql` 中 `sys_employee` 已有 `UNIQUE KEY uk_emp_no (emp_no)`。若旧库没有该唯一索引，先去重并备份后执行：`ALTER TABLE sys_employee ADD UNIQUE KEY uk_emp_no (emp_no);`
>
> 不要直接对包含正式数据的数据库执行。

### 5.3 默认账号

| 角色 | 用户名 | 密码 | 绑定员工 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `Admin@123` | 无 |
| 普通员工 | `employee` | `User@123` | E002 李娜 |
| 普通员工 | `zhangwei` | `Employee@1` | E001 张伟 |
| 普通员工（离职示例） | `machao` | `Employee@1` | E012 马超 |

> 以上账号与 `sql/init.sql` 的 `sys_user` 数据一致；密码以 PBKDF2 哈希保存，不能从数据库还原明文。
>
> 首次部署后建议修改默认密码；普通员工账号由管理员维护。

---

## 6. 配置数据库连接

配置入口为 `src/com/salary/console/config/DatabaseConfig.java`，不需要把密码写入源码。

复制 `database.properties.example` 为被忽略的 `database-local.properties`，填写连接信息，再运行：

```powershell
.\scripts\run-console.ps1 -DatabaseProperties database-local.properties
```

也可以使用环境变量 `SALARY_DB_URL`、`SALARY_DB_USER`、`SALARY_DB_PASSWORD`（兼容 `DB_URL` / `DB_USER` / `DB_PASSWORD`）；环境变量优先。

没有设置 `-Dsalary.db.config` 时，程序会从当前工作目录向上查找 `database-local.properties` / `database.properties`，因此 IDEA 直接运行 `com.salary.console.Main` 也能自动加载项目根目录的本地配置。

不提供任何配置时默认 localhost:3306/salary_db、root、空密码；启动时检测到空密码或占位符会自动提示，不会静默尝试连接数据库。

**安全约定：** 禁止提交真实密码、`database-local.properties`、`.local/` 或 `lib/*.jar`；`lib/mysql-connector-j-8.4.0.jar` 由成员自行下载放入 `lib/`。忽略规则见 `.gitignore`。

完整的表结构、约束和测试数据统一由 `sql/init.sql` 提供；员工/部门模块、登录权限、薪资历史和报表均已接入。
配置、建表、校验规则与交接说明详见 [员工模块文档](docs/console-employee.md)。

---

## 7. 编译

### Windows PowerShell

```powershell
cd C:\path\to\salary-system

New-Item -ItemType Directory -Force out | Out-Null

javac -encoding UTF-8 -cp "lib/*" -d out `
  (Get-ChildItem -Recurse -Filter *.java -Path src | ForEach-Object { $_.FullName })
```

### macOS / Linux

```bash
cd /path/to/salary-system

mkdir -p out

javac -encoding UTF-8 -cp "lib/*" -d out $(find src -name "*.java")
```

编译成功后，`out/` 下会出现 `com/salary/console/...` 的 `.class` 文件。

### 在 IntelliJ IDEA 中编译（可选）

1. `File` → `Open`，选择项目根目录；
2. 将 `src` 标记为 Sources Root；
3. 将 `resources` 标记为 Resources Root；
4. 将 `lib/mysql-connector-j-8.4.0.jar` 加入 Module Dependencies；
5. 运行 `com.salary.console.Main`。

---

## 8. 运行

### Windows PowerShell

```powershell
chcp 65001

java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" `
  -cp "out;resources;lib/*" com.salary.console.Main
```

### macOS / Linux

```bash
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
  -cp "out:resources:lib/*" com.salary.console.Main
```

说明：

- Windows 的 classpath 分隔符是 `;`，macOS/Linux 是 `:`。
- `resources` 必须在 classpath 中，否则 `ResourceBundle` 找不到语言包。
- `lib/*` 用于加载 MySQL JDBC 驱动。

---

### 8.1 当前验证结果

#### 无数据库基础测试

```powershell
.\scripts\test-console.ps1
```

结果：

```text
Validator and localization: 578 checks passed.
Bilingual startup: 12 checks passed.
```

覆盖：邮箱/手机号/密码正则、边界值、中英文 key 完整性、双语文案可读性。

#### JDBC 集成测试

先准备名称以 `salary_console_test_` 开头的独立测试库。`sql/init.sql` 内固定写入 `salary_db`，不要直接在正式库执行；复制替换库名后导入：

```powershell
$testDb = "salary_console_test_review"
$sql = (Get-Content sql\init.sql -Raw -Encoding UTF8) -replace "salary_db", $testDb
$tmp = Join-Path $env:TEMP "init-test.sql"
[System.IO.File]::WriteAllText($tmp, $sql, (New-Object System.Text.UTF8Encoding($false)))
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < `"$tmp`""
```

然后创建 `.local\console-test.properties`（`.local/` 已被 Git 忽略），把 `db.url` 指向该测试库，再执行：

```powershell
.\scripts\test-console.ps1 -DatabaseProperties .local/console-test.properties
```

结果：

```text
Salary JDBC: 32 checks passed.
Employee/department JDBC: 56 checks passed.
```

覆盖：薪资入库、按员工历史查询、同月唯一、修改/删除、部门月度报表、部门/员工 CRUD、分页、外键、离职保留、SQL 注入、权限拦截。

#### 员工自助查询测试

先准备一个导入最新 `sql/init.sql` 的独立 `salary_console_test_*` 测试库（按上一节方式复制替换库名，使用另一个测试库更稳妥），再执行：

```powershell
.\scripts\test-self-service.ps1 -DatabaseProperties .local/self-test.properties
```

结果：

```text
Employee self-service and boundaries: 82 checks passed.
Salary self-service: 21 checks passed.
```

覆盖：真实登录绑定、多账号隔离、未绑定/失效绑定、超长字段、空值、重复数据、离职员工编辑、双语提示。

#### 登录/权限白盒自检

```powershell
javac -encoding UTF-8 -cp "out" -d test-out test/SelfCheck.java
java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" `
  -cp "out;test-out;resources;lib/*" SelfCheck
```

结果：

```text
结果：通过 71 项，失败 0 项
```

#### 初始化数据规模

```text
部门 6
员工 13
用户 4
薪资 736（在职员工 入职当月 → 2026-12；离职员工 入职当月 → 离职当月，无缺月）
实发金额异常行数 0
扣款超额行数 0
缺月行数 0
```

## 9. 控制台菜单

### 启动后

```text
========================================
 Employee Salary Management System
 员工薪资管理系统
========================================
 1. English
 2. 中文
 0. Exit / 退出
========================================
Please select / 请选择:
```

### 登录后（管理员）

```text
1. Employee Management / 员工管理
2. Salary Management   / 薪资管理
3. Department Report   / 部门报表
4. Switch Language     / 切换语言
5. Logout              / 退出登录
0. Exit                / 退出系统
```

### 登录后（普通员工）

```text
1. My Profile          / 我的信息
2. My Salary           / 我的薪资
3. Switch Language     / 切换语言
4. Logout              / 退出登录
0. Exit                / 退出系统
```

---

## 10. 测试中英文切换

### 测试步骤

1. 启动程序，在语言选择界面输入 `2`，进入中文界面。
2. 使用 `admin / Admin@123` 登录。
3. 进入主菜单，确认所有菜单项、提示、错误信息均为中文。
4. 选择 `4. Switch Language / 切换语言`，输入 `1` 切换英文。
5. 确认主菜单、输入提示、成功/失败提示全部变为英文。
6. 在员工新增页面输入非法邮箱 `bad-email`，确认英文错误提示。
7. 再切回中文，重复输入 `bad-email`，确认中文错误提示。
8. 退出程序并重新启动，确认语言选择界面正常出现。

### 验收标准

- [ ] 启动时可选择 English / 中文
- [ ] 菜单、提示、表头、验证错误均随语言切换
- [ ] 切换语言不需要重启程序
- [ ] 两种语言的输出均无乱码
- [ ] 语言包缺失时程序不崩溃，回退到默认语言

### 语言包文件

```text
resources/messages_zh.properties
resources/messages_en.properties
```

示例：

```properties
# messages_zh.properties
menu.employee=员工管理
menu.salary=薪资管理
validation.email.invalid=邮箱格式不正确
validation.phone.invalid=手机号必须是 11 位，且以 1 开头、第二位为 3-9
validation.password.weak=密码至少 8 位，且包含大小写字母、数字和特殊字符
```

```properties
# messages_en.properties
menu.employee=Employee Management
menu.salary=Salary Management
validation.email.invalid=Invalid email format
validation.phone.invalid=Phone number must be 11 digits, start with 1, and have 3-9 as the second digit
validation.password.weak=Password must be at least 8 characters and include upper/lowercase letters, a digit and a special character
```

### 在 Java 中使用语言包

```java
import com.salary.console.i18n.I18n;
import java.util.Locale;

// 读取普通文案
System.out.println(I18n.get("menu.employee"));

// 带占位符的文案
System.out.println(I18n.get("validation.required", "Email"));

// 运行时切换
I18n.setLocale(Locale.ENGLISH);
```

约定：

- 新增任何面向用户的文本，必须同时补 `messages_zh.properties` 和 `messages_en.properties`。
- Java 代码中不要硬编码中文/英文提示。
- key 使用小写点号命名，例如 `employee.name.required`、`salary.generate.success`。
- 带参数的文案统一用 `{0}`、`{1}` 占位。

---

## 11. 测试数据验证

### 验证规则

| 字段 | 规则 |
| --- | --- |
| 邮箱 | 必须符合 `^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$` |
| 手机号 | 必须符合 `^1[3-9]\d{9}$`：11 位，以 1 开头，第二位为 3-9 |
| 密码 | 至少 8 位，包含大写、小写、数字、特殊字符 |
| 用户名 | 4–20 位字母、数字或下划线，唯一 |
| 金额 | 使用 `BigDecimal`，非负并保留两位小数 |
| 基本工资 | 非负，最多两位小数 |
| 奖金 / 扣款 | 非负，扣款不能大于基本工资 + 奖金 |
| 必填项 | 姓名、部门、邮箱、手机号不能为空 |

### 测试用例

| 编号 | 输入 | 预期结果 |
| --- | --- | --- |
| V-01 | 邮箱 `zhangsan@example.com` | 通过 |
| V-02 | 邮箱 `zhangsan@` | 失败：邮箱格式不正确 |
| V-03 | 手机号 `13800138000` | 通过 |
| V-04 | 手机号 `1380013800` | 失败：手机号必须为 11 位，以 1 开头，第二位为 3-9 |
| V-05 | 密码 `Admin@123` | 通过 |
| V-06 | 密码 `123456` | 失败：密码强度不足 |
| V-07 | 密码 `abcdefgh` | 失败：缺少大写、数字、特殊字符 |
| V-08 | 重复用户名 / 邮箱 / 手机号 | 失败：数据已存在 |
| V-09 | 基本工资 `-100` | 失败：金额不能为负 |
| V-10 | 扣款大于基本工资 + 奖金 | 失败：扣款超额 |
| V-11 | 姓名为空 | 失败：姓名不能为空 |
| V-12 | 新增员工工号 `E001`（已存在） | 立即提示工号已存在并重新输入，不进入姓名输入 |
| V-13 | 工号输入 `0` | 取消新增/修改并返回上级菜单 |

### 黑白盒测试建议

- 黑盒：只通过控制台输入，验证提示和数据库结果。
- 白盒：直接调用 `Validator` 方法，验证正则和边界条件。
- 每次验证分别在中文、英文下各执行一次，确认错误信息已本地化。

---

## 12. 常见问题

### 12.1 `Access denied for user 'root'@'localhost'`

检查本机配置文件或 `SALARY_DB_PASSWORD`（兼容 `DB_PASSWORD`）环境变量是否与 MySQL 密码一致。

### 12.2 `Unknown database 'salary_db'`

先执行：

```powershell
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < sql\init.sql"
```

### 12.3 `No suitable driver found for jdbc:mysql://...`

确认 `lib/mysql-connector-j-8.4.0.jar` 存在，并且运行时 classpath 包含 `lib/*`。

### 12.4 中文乱码

- 编译时加 `-encoding UTF-8`；
- 运行时加 `-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8`；
- Windows 终端执行 `chcp 65001`；
- 数据库、表、连接字符集统一使用 `utf8mb4`。

### 12.5 `ResourceBundle` 找不到语言包

确认 `resources` 在 classpath 中，且文件名严格为：

```text
messages_zh.properties
messages_en.properties
```

### 12.6 找不到 `Main` 类

确认编译输出在 `out/`，运行命令中的主类是：

```text
com.salary.console.Main
```

### 12.7 IDEA 仍运行旧 Spring Boot 配置

如果 IDEA 报：

```text
错误: 找不到或无法加载主类 com.example.salarysystem.SalarySystemApplication
```

说明 IDE 还在使用重构前的 **Spring Boot Run Configuration**，不是控制台程序有问题。旧类已删除，`pom.xml` 也不再存在。

处理步骤：

1. `Run` → `Edit Configurations`，删除 `SalarySystemApplication`（Spring Boot 类型）以及旧的 `FlightManagement`、`TESTJDBC` 配置。
2. `Add New Configuration` → `Application`：
   - Main class：`com.salary.console.Main`
   - Module：`salary-system`
   - Working directory：项目根目录
   - VM options：`-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8`
   - Before launch：`Build`（不要选 Maven）
3. 确认 `src` 是 Sources Root、`resources` 是 Resources Root，并把 `lib/mysql-connector-j-8.4.0.jar` 加入 Module Dependencies。
4. 如果 Maven 工具窗口还在，执行 `Unlink Maven Projects` 或关闭 IDEA 后删除 `.idea/`，重新以普通 Java 项目打开。
5. 最稳妥的方式是直接使用脚本，不经过 IDEA 运行配置：

```powershell
.\scripts\run-console.ps1
```

### 12.8 `数据库操作失败，请检查连接配置及MySQL服务`

这条提示是业务层统一错误文案，真实原因需要打开调试堆栈确认。临时在 IDEA 的 VM options 或命令行加入：

```text
-Dsalary.db.debug=true
```

再次运行，控制台会打印真实的 `SQLException`。

常见对应关系：

| 堆栈关键字 | 原因 | 处理 |
| --- | --- | --- |
| `Access denied for user` | 密码错误 | 修改 `database-local.properties` 的 `db.password` |
| `Communications link failure` | MySQL 未启动/端口不对 | 启动 MySQL80，检查 3306 |
| `Unknown database 'salary_db'` | 数据库不存在 | 执行 `sql/init.sql` |
| `No suitable driver found` | 缺少 JDBC 驱动 | 把驱动 JAR 放入 `lib/` 并加入 classpath |

注意：**本项目是纯 Java 项目，没有 `pom.xml`，也不是 Maven 项目。** JDBC 驱动放在：

```text
lib/mysql-connector-j-8.4.0.jar
```

不要在 `pom.xml` 中加 MySQL 依赖——项目已经不使用 Maven。

---

## 13. Git 分支管理建议

`main` 已是最终控制台版本；旧版 Web 主分支保留在 `legacy/main-web`，只用于查阅，不再开发。

### 13.1 分支模型

```text
main                      # 最终控制台版本（当前）
└── legacy/main-web       # 旧版 Web 版本（归档，不再开发）

feature/console-refactor  # 已完成合并的历史集成分支
├── feature/console-session-emp
├── feature/console-self-service
├── feature/console-salary-persist
└── feature/console-report
```

| 分支 | 用途 | 状态 |
| --- | --- | --- |
| `main` | 最终控制台版本 | 已合并、可验收 |
| `legacy/main-web` | 旧版 Web 版本 | 归档，不再开发 |
| `feature/console-refactor` | 控制台重构集成分支 | 已合并到 `main` |
| `feature/console-*` | 个人短期分支 | 已合并，可删除 |
| `hotfix/*` | 紧急修复 | 从 `main` 创建，PR 回 `main` |
| `docs/*` | 文档修改 | 从 `main` 创建，PR 回 `main` |

### 13.2 初始化分支

```bash
git switch main
git pull origin main
git switch -c feature/<topic>
git push -u origin feature/<topic>
```

### 13.3 成员开发流程

```bash
# 每次开发前同步 main
git switch main
git pull origin main

# 创建自己的短期分支（示例：部门报表）
git switch -c feature/console-report

# 开发、编译、自测
git add .
git commit -m "feat(console-report): 实现部门月度薪资报表"
git push -u origin feature/console-report
```

然后在 GitHub / Gitee 发起 PR，目标分支选择：

```text
main
```

不要直接向 `main` 推送未评审代码。

### 13.4 合并与验收

1. 每个 PR 至少 1 人 review（建议 Charles）。
2. 合并前必须满足：
   - `javac` 编译通过；
   - 程序可启动；
   - 中英文各跑一遍；
   - 数据验证用例通过；
   - `sql/init.sql` 可在空库执行；
   - 没有引入 Spring / Vue 依赖。
3. 每周至少一次从 `main` 同步个人分支，减少冲突。
4. 版本验收后，在 `main` 上打标签：

```bash
git switch main
git pull origin main
git tag -a v1.0-console -m "Console version accepted"
git push origin main --tags
```

### 13.5 提交信息规范

```text
feat(console): 新增控制台主菜单
feat(i18n): 添加中英文语言包
feat(validation): 实现邮箱/手机号/密码校验
feat(salary): 实现工资计算与工资条
fix(console): 修复语言切换后提示未刷新
test(validation): 补充边界测试用例
docs: 更新 README 与数据库脚本
```

### 13.6 注意事项

- 不要直接在 `main` 上提交未评审代码。
- 不要强制推送到共享分支。
- 合并前先 `git pull --rebase origin main`。
- 数据库脚本变更必须同步通知全组。
- `legacy/main-web` 只用于查阅，不再接受新功能或修复。

---

## 14. 团队成员与分工（Console Version）

| 成员角色 | 姓名 | 核心模块 | 具体职责 |
| :--- | :--- | :--- | :--- |
| **组长（架构/本地化）** | Charles | 系统架构<br>双语<br>Git 与进度 | 1. 设计控制台架构与主菜单循环。<br>2. 实现中英文语言包与运行时切换。<br>3. 负责 Git 分支合并、代码审查和每周进度汇总。 |
| **后端开发（核心业务）** | Ming | 员工/部门管理<br>数据验证 | 1. 编写员工与部门控制台 CRUD 交互。<br>2. 实现邮箱、手机号、密码、工号、日期等校验。<br>3. 使用原生 JDBC 持久化，并实现普通员工“我的信息”自助查询。 |
| **业务逻辑（计算引擎）** | Leo | 薪资计算<br>薪资持久化<br>报表 | 1. 编写薪资计算引擎和工资条格式化。<br>2. 实现薪资入库、连续月度历史、修改/删除与部门月度报表。 |
| **数据库与测试（DBA/QA）** | Lucas | 数据库设计<br>登录权限<br>测试 | 1. 设计表结构、外键、唯一约束并维护 `sql/init.sql`。<br>2. 实现 JDBC 登录、角色权限与 `Session.empId` 身份绑定。<br>3. 执行员工/薪资/自服务的黑盒与 JDBC 回归测试。 |

---

## 15. 验收清单

- [x] 不依赖 Spring Boot / Vue
- [x] 使用原生 JDBC 连接 MySQL
- [x] `sql/init.sql` 可在空库执行
- [x] 默认管理员可登录
- [x] 中英文可切换，菜单和错误提示均本地化
- [x] 邮箱、手机号、密码校验生效
- [x] 员工 CRUD 正常
- [x] 薪资计算、入库与工资条正常
- [x] 部门月度报表正常
- [x] 普通员工只能查看“我的信息/我的薪资”
- [x] 管理员/普通员工权限区分
- [x] `README.md` 中的命令可直接运行
- [ ] 每周进度记录已提交（使用第 17 节模板，并附 commit/PR/测试证据）
- [ ] 第 15 周完成度达到 80%（以真实周报、commit/PR 和测试记录为准）

---

## 16. 最终交付状态

| 模块 | 负责人 | 状态 | 验证 |
| --- | --- | --- | --- |
| 控制台架构、双语、Git 合并、代码审查、周进度 | Charles | ✅ 完成 | 菜单、语言切换、i18n key 完整性 |
| 员工/部门 CRUD、数据验证、JDBC 持久化 | Ming | ✅ 完成 | 员工 JDBC 断言 |
| 我的信息自助查询 | Ming | ✅ 完成 | 自助查询断言 |
| 数据库设计、`init.sql`、登录与角色权限、`Session.empId` | Lucas | ✅ 完成 | 自检与 JDBC 登录测试 |
| 薪资计算/工资条 | Leo | ✅ 完成 | 工资条中英文正常 |
| 薪资入库/历史/改删/部门报表 | Leo | ✅ 完成 | 薪资 JDBC 断言 |
| 我的薪资身份绑定与测试、黑盒测试 | Lucas + Ming | ✅ 完成 | 自助查询与黑盒验证 |
| 校验/双语回归 | 全组 | ✅ 完成 | 测试基线见下方 |

最终测试基线：

```text
Validator and localization: 578 checks passed.
Bilingual startup: 12 checks passed.
Salary JDBC: 32 checks passed.
Employee/department JDBC: 56 checks passed.
Employee self-service and boundaries: 82 checks passed.
Salary self-service: 21 checks passed.
SelfCheck: 71 passed, 0 failed.
```

当前 `main` 为最终控制台版本；旧版 Web 主分支归档在 `legacy/main-web`，不再开发。
后续如需修改，从 `main` 创建 `hotfix/*` 或 `feature/*` 分支并走 PR。

---

## 17. 每周进度跟踪

每周由 Charles 汇总并提交一次，成员填写本人工单/commit/PR/测试证据；不得只填写“完成”。

| 周次 | 日期 | 成员 | 本周完成 | 证据（commit / PR / 测试） | 阻塞 | 下周计划 | 完成度 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| W__ | yyyy-MM-dd | 成员名 | 具体功能或文档 | commit hash / PR 链接 / 测试输出 | 无 / 具体阻塞 | 可验收的目标 | __% |
| W15 | yyyy-MM-dd | 全员 | 控制台功能与回归 | commit / PR / 测试结果 | 无 / 具体阻塞 | 验收与修复 | 目标 ≥ 80% |

验收要求：

- 每周至少一条真实记录，并由 Charles 检查提交；
- 第 15 周完成度以已完成验收项 / 总验收项计算，达到 80% 才进入最终验收；
- 证据应能通过 Git 历史、PR 或测试输出复核。
