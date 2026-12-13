package com.example.demo.validation;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

public final class BusinessInput {
    public static final String APARTMENT_CODE = "(?=.{1,50}$)[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*";
    public static final String ROOM_CODE = "[A-Za-z0-9]+(?:[-_][A-Za-z0-9]+)*";
    public static final String HOUSEHOLD_CODE = "[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*";
    public static final String USERNAME = "[A-Za-z0-9][A-Za-z0-9._-]{0,254}";

    private BusinessInput() {}

    public static String name(String input) {
        String value = input == null ? "" : input.replaceAll("(?U)\\s+", " ").strip();
        if (value.length() > 120 || !value.matches("\\p{L}[\\p{L}\\p{M}]*(?:[ '’\\p{Pd}]\\p{L}[\\p{L}\\p{M}]*)*")) {
            throw invalid("Họ tên phải gồm chữ cái và dấu phân cách hợp lệ, tối đa 120 ký tự.");
        }
        return value;
    }

    public static String phone(String input, boolean allowLandline) {
        String value = input == null ? "" : input.strip();
        if (value.isEmpty()) return null;
        if (!value.matches("(?:\\+84|0)[0-9]+(?:[ .-]+[0-9]+)*")) {
            throw invalid("Số điện thoại không đúng định dạng.");
        }
        value = value.replaceAll("[ .-]", "");
        if (value.startsWith("+84")) value = "0" + value.substring(3);
        if (!value.matches("0[35789][0-9]{8}") && !(allowLandline && value.matches("02[0-9]{9}"))) {
            throw invalid("Số điện thoại không đúng định dạng.");
        }
        return value;
    }

    public static String email(String input) {
        return input == null || input.isBlank() ? null : input.strip();
    }

    public static String code(String input, String pattern, int max, String message) {
        String value = input == null ? "" : input.strip();
        if (value.length() > max || !value.matches(pattern)) throw invalid(message);
        return value;
    }

    public static int roomCount(String input) {
        if (input == null || !input.strip().matches("[0-9]{1,10}")) {
            throw invalid("Số phòng phải là số nguyên không âm.");
        }
        try {
            return Integer.parseInt(input.strip());
        } catch (NumberFormatException exception) {
            throw invalid("Số phòng vượt giới hạn cho phép.");
        }
    }

    public static BigDecimal area(BigDecimal value) {
        if (value != null && (value.stripTrailingZeros().scale() > 2
                || value.compareTo(new BigDecimal("99999999.99")) > 0)) {
            throw invalid("Diện tích tối đa 99.999.999,99 m² và có tối đa hai chữ số thập phân.");
        }
        return value;
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
