package com.salary.console.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** 配置优先级：环境变量 > -Dsalary.db.config 指定文件 > 默认值。 */
public record DatabaseConfig(String url, String user, String password) {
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
        return new DatabaseConfig(value("DB_URL", properties, "db.url",
                "jdbc:mysql://localhost:3306/salary_db?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai"),
                value("DB_USER", properties, "db.user", "root"),
                value("DB_PASSWORD", properties, "db.password", ""));
    }

    private static String value(String environment, Properties properties, String key, String fallback) {
        String value = System.getenv(environment);
        return value == null ? properties.getProperty(key, fallback) : value;
    }
}
