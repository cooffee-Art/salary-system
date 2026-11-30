package com.salary.console.validation;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** 供员工、登录及账号模块复用的纯 Java 校验。 */
public final class Validator {
    private Validator() { }

    public static String required(String value, String fieldKey, int maxLength) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty()) throw new ValidationException("validation.fieldRequired", fieldKey);
        if (normalized.codePointCount(0, normalized.length()) > maxLength)
            throw new ValidationException("validation.tooLong", fieldKey, maxLength);
        return normalized;
    }

    public static String email(String value) {
        String email = required(value, "employee.email", 100);
        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$"))
            throw new ValidationException("validation.email");
        return email;
    }

    public static String phone(String value) {
        String phone = required(value, "employee.phone", 20);
        if (!phone.matches("^1[3-9]\\d{9}$")) throw new ValidationException("validation.phone");
        return phone;
    }

    public static String username(String value) {
        String username = required(value, "login.username", 20);
        if (!username.matches("^[A-Za-z0-9_]{4,20}$")) throw new ValidationException("validation.username");
        return username;
    }

    public static void password(String value) {
        if (value == null || value.length() < 8 || value.chars().anyMatch(Character::isWhitespace)
                || !Pattern.compile("[A-Z]").matcher(value).find()
                || !Pattern.compile("[a-z]").matcher(value).find()
                || !Pattern.compile("[0-9]").matcher(value).find()
                || !Pattern.compile("[^A-Za-z0-9\\s]").matcher(value).find())
            throw new ValidationException("validation.password");
    }

    public static int positiveId(String value) {
        try {
            int id = Integer.parseInt(value);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { }
        throw new ValidationException("validation.id");
    }

    public static LocalDate date(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("format", value, 0);
            LocalDate date = LocalDate.parse(value);
            if (date.isAfter(LocalDate.now())) throw new ValidationException("validation.futureDate");
            return date;
        } catch (DateTimeParseException exception) {
            throw new ValidationException("validation.date");
        }
    }
}
