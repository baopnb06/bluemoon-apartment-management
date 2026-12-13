package com.example.demo.repository;

import com.example.demo.dto.InvoiceDtos.BillItem;
import com.example.demo.dto.ResidentBillingDtos.ResidentBillView;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Repository
public class CancelledInvoiceLines {
    private final JdbcTemplate jdbc;

    public CancelledInvoiceLines(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void capture(long invoiceId) {
        jdbc.update("""
                INSERT INTO cancelled_invoice_lines
                    (invoice_id, bill_id, household_id, apartment_number, bill_type, description, due_date, bill_status,
                     amount_due, campaign_id, fee_type_code, fee_type_name, billing_month, obligation, calculation_basis,
                     quantity, area_m2, unit_price_snapshot, created_at)
                SELECT b.billing_invoice_id, b.id, b.household_id, b.apartment_number, b.bill_type, b.description, b.due_date,
                       b.status, b.amount_due, b.campaign_id, c.fee_type_code, t.name, c.billing_month, b.obligation,
                       b.calculation_basis, b.quantity, b.area_m2, b.unit_price_snapshot, b.created_at
                FROM bills b LEFT JOIN fee_campaigns c ON c.id = b.campaign_id
                LEFT JOIN fee_types t ON t.code = c.fee_type_code
                WHERE b.billing_invoice_id = ?
                """, invoiceId);
    }

    public List<Long> billIds(long invoiceId) {
        return jdbc.queryForList("SELECT bill_id FROM cancelled_invoice_lines WHERE invoice_id = ? ORDER BY bill_id",
                Long.class, invoiceId);
    }

    public List<BillItem> adminView(long invoiceId) {
        return jdbc.query("SELECT * FROM cancelled_invoice_lines WHERE invoice_id = ? ORDER BY bill_id", (rs, row) -> {
            BigDecimal amount = rs.getBigDecimal("amount_due");
            return new BillItem(rs.getLong("bill_id"), rs.getString("apartment_number"), rs.getString("bill_type"),
                    rs.getString("description"), rs.getObject("due_date", LocalDate.class),
                    BillStatus.valueOf(rs.getString("bill_status")), amount == null ? null : amount.toPlainString(),
                    rs.getString("fee_type_code"), rs.getObject("billing_month", LocalDate.class));
        }, invoiceId);
    }

    public List<ResidentBillView> residentView(long invoiceId) {
        return jdbc.query("SELECT * FROM cancelled_invoice_lines WHERE invoice_id = ? ORDER BY bill_id", (rs, row) -> {
            LocalDate month = rs.getObject("billing_month", LocalDate.class);
            String basis = rs.getString("calculation_basis");
            String obligation = rs.getString("obligation");
            return new ResidentBillView(rs.getLong("bill_id"), rs.getLong("household_id"), rs.getString("apartment_number"),
                    rs.getObject("campaign_id", Long.class), rs.getString("fee_type_code"), rs.getString("fee_type_name"),
                    month == null ? null : YearMonth.from(month),
                    obligation == null ? null : FeeObligation.valueOf(obligation),
                    basis == null ? null : CalculationBasis.valueOf(basis), rs.getObject("quantity", Integer.class),
                    rs.getBigDecimal("area_m2"), rs.getBigDecimal("unit_price_snapshot"), rs.getBigDecimal("amount_due"),
                    rs.getObject("due_date", LocalDate.class), BillStatus.valueOf(rs.getString("bill_status")),
                    rs.getString("description"), invoiceId, rs.getObject("created_at", LocalDateTime.class));
        }, invoiceId);
    }
}
