package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

public final class InvoiceTransferReference {
    private static final String PREFIX = "BMHD";
    private static final Pattern CODE = Pattern.compile("(?<![A-Z0-9])" + PREFIX + "([1-9][0-9]{0,18})(?![A-Z0-9])",
            Pattern.CASE_INSENSITIVE);

    private InvoiceTransferReference() {}

    public static String forInvoice(long invoiceId) {
        return PREFIX + invoiceId;
    }

    public static long findInvoiceId(String statementDescription) {
        var match = CODE.matcher(statementDescription);
        if (statementDescription.length() <= 500 && match.find()) {
            String id = match.group(1);
            if (!match.find()) {
                try {
                    return Long.parseLong(id);
                } catch (NumberFormatException ignored) {
                    // The reference does not represent an invoice ID.
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Nhập nội dung sao kê có đúng một mã chuyển khoản BMHD.");
    }
}
