package com.example.demo.config;

import com.example.demo.entity.Apartment;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.repository.ApartmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(20)
@ConditionalOnProperty(name = "app.demo.seed-business", havingValue = "true")
public class BusinessDemoSeed implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(BusinessDemoSeed.class);
    private static final String DEMO_APARTMENT = "DB02-DEMO-APT";
    private static final String DEMO_HOUSEHOLD = "DB02-DEMO-HH";
    private static final String DEMO_INVOICE = "AUDIT-DEMO-INV-01";

    private final ApartmentRepository apartments;
    private final JdbcTemplate jdbc;

    public BusinessDemoSeed(ApartmentRepository apartments, JdbcTemplate jdbc) {
        this.apartments = apartments;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Lock a shared catalog row until commit so concurrent seed runners cannot both insert the fixture.
        jdbc.queryForObject("SELECT code FROM fee_types WHERE code = 'SERVICE' FOR UPDATE", String.class);
        var existingApartment = jdbc.queryForList("""
                SELECT a.apartment_number
                FROM households h JOIN apartments a ON a.id = h.apartment_id
                WHERE h.household_code = ?
                """, String.class, DEMO_HOUSEHOLD);
        if (existingApartment.isEmpty()) {
            if (apartments.existsByApartmentNumber(DEMO_APARTMENT)) {
                throw new IllegalStateException("Demo apartment code is already in use");
            }
            Apartment apartment = ApartmentConfig.demoApartment(DEMO_APARTMENT, 2, 80.0, "3", ApartmentType.STANDARD);
            apartment.setStatus(ApartmentStatus.OCCUPIED);
            apartments.saveAndFlush(apartment);
            runScript("business-demo.sql");
        } else if (!DEMO_APARTMENT.equals(existingApartment.get(0))) {
            throw new IllegalStateException("Demo household code is already in use");
        }

        var invoiceHousehold = jdbc.queryForList("""
                SELECT h.household_code FROM invoices i JOIN households h ON h.id = i.household_id
                WHERE i.invoice_number = ?
                """, String.class, DEMO_INVOICE);
        if (invoiceHousehold.isEmpty()) {
            runScript("schema-freeze-demo.sql");
            log.info("Schema freeze demo fixture installed.");
        } else if (!DEMO_HOUSEHOLD.equals(invoiceHousehold.get(0))) {
            throw new IllegalStateException("Demo invoice code is already in use");
        } else {
            log.info("Schema freeze demo fixture already installed.");
        }
    }

    private void runScript(String resource) {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/demo/" + resource));
            return null;
        });
    }
}
