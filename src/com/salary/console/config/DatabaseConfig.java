package com.salary.console.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 数据库连接配置。
 *
 * 优先级：
 * 1. 环境变量 SALARY_DB_URL / SALARY_DB_USER / SALARY_DB_PASSWORD
 * 2. 兼容旧变量 DB_URL / DB_USER / DB_PASSWORD
 * 3. -Dsalary.db.config 指定的 properties 文件（db.url / db.user / db.password）
 * 4. 默认值
 */
public record DatabaseConfig(String url, String user, String password) {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/salary_db"
                    + "?useUnicode=true&characterEncoding=UTF-8"
                    + "&serverTimezone=Asia/Shanghai"
                    + "&useSSL=false&allowPublicKeyRetrieval=true";

    public static DatabaseConfig load() {
        Properties properties = new Properties();
        String file = System.getProperty("salary.db.config");
        if (file != null && !file.isBlank()) {
            try (Reader reader = Files.newBufferedReader(Path.of(file), StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException exception) {
                throw new IllegalStateException("db.configError", exception);
            }
        }

        return new DatabaseConfig(
                value("SALARY_DB_URL", "DB_URL", properties, "db.url", DEFAULT_URL),
                value("SALARY_DB_USER", "DB_USER", properties, "db.user", "root"),
                value("SALARY_DB_PASSWORD", "DB_PASSWORD", properties, "db.password", "")
        );
    }

    public boolean usesPlaceholderPassword() {
        return password == null || password.isBlank() || "your_mysql_password".equals(password);
    }

    private static String value(String environment, String legacyEnvironment,
                                Properties properties, String key, String fallback) {
        String value = System.getenv(environment);
        if (value == null) {
            value = System.getenv(legacyEnvironment);
        }
        return value == null ? properties.getProperty(key, fallback) : value;
    }
}
