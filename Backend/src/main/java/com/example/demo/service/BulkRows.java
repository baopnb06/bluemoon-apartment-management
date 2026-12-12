package com.example.demo.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class BulkRows {
    private BulkRows() {}

    public record Error(int row, String field, String message) {}

    public static final class Invalid extends RuntimeException {
        private final List<Error> errors;

        public Invalid(List<Error> errors) {
            super("Vui lòng sửa dữ liệu của lô.");
            this.errors = List.copyOf(errors);
        }

        public List<Error> errors() { return errors; }
    }

    public static <T, R> List<R> prepare(List<T> rows, Function<T, R> prepare) {
        List<R> values = new ArrayList<>();
        List<Error> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            try {
                values.add(prepare.apply(rows.get(i)));
            } catch (ResponseStatusException error) {
                errors.add(new Error(i + 1, field(error), error.getReason()));
            }
        }
        if (!errors.isEmpty()) throw new Invalid(errors);
        return values;
    }

    public static <T, R> List<R> persist(List<T> rows, Function<T, R> persist) {
        List<R> values = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            try {
                values.add(persist.apply(rows.get(i)));
            } catch (ResponseStatusException error) {
                throw new Invalid(List.of(new Error(i + 1, field(error), error.getReason())));
            } catch (DataIntegrityViolationException error) {
                throw new Invalid(List.of(new Error(i + 1, "", "Bản ghi bị trùng hoặc dữ liệu liên quan vừa thay đổi.")));
            }
        }
        return values;
    }

    public static void unique(Set<String> seen, String value, String field, String message) {
        if (value != null && !seen.add(value.toUpperCase(Locale.ROOT))) throw invalid(field, message);
    }

    public static ResponseStatusException invalid(String field, String message) {
        return error(HttpStatus.BAD_REQUEST, field, message);
    }

    public static ResponseStatusException error(HttpStatus status, String field, String message) {
        var error = new ResponseStatusException(status, message);
        error.getBody().setProperty("field", field);
        return error;
    }

    public static <T> T field(String field, Supplier<T> value) {
        try { return value.get(); }
        catch (ResponseStatusException error) {
            error.getBody().setProperty("field", field);
            throw error;
        }
    }

    private static String field(ResponseStatusException error) {
        var properties = error.getBody().getProperties();
        return properties == null ? "" : (String) properties.getOrDefault("field", "");
    }
}
