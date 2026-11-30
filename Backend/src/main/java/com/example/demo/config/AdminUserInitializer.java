
package com.example.demo.config;

import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
public class AdminUserInitializer implements CommandLineRunner {

    private static final Logger log =
            LoggerFactory.getLogger(AdminUserInitializer.class);

    private final ResidentRepository residentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    private final boolean bootstrapEnabled;
    private final String adminUsername;
    private final String adminPassword;
    private final String adminFullName;
    private final String adminPhone;
    private final String adminEmail;

    public AdminUserInitializer(
            ResidentRepository residentRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,

            @Value("${app.admin.enabled:false}")
            boolean bootstrapEnabled,

            @Value("${app.admin.username:admin}")
            String adminUsername,

            @Value("${app.admin.password:}")
            String adminPassword,

            @Value("${app.admin.full-name:System Administrator}")
            String adminFullName,

            @Value("${app.admin.phone:}")
            String adminPhone,

            @Value("${app.admin.email:}")
            String adminEmail
    ) {
        this.residentRepository = residentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;

        this.bootstrapEnabled = bootstrapEnabled;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.adminFullName = adminFullName;
        this.adminPhone = adminPhone;
        this.adminEmail = adminEmail;
    }

    @Override
    @Transactional
    public void run(String... args) {

        if (!bootstrapEnabled) {
            log.info("Admin bootstrap is disabled.");
            return;
        }

        if (adminUsername.isBlank()) {
            throw new IllegalStateException(
                    "Admin username must not be empty."
            );
        }

        if (userRepository.existsByName(adminUsername)) {
            log.info("Admin bootstrap skipped: username already exists.");
            return;
        }

        validateConfiguration();

        Resident adminResident = new Resident();

        adminResident.setFullName(adminFullName);
        adminResident.setPhone(adminPhone);
        adminResident.setEmail(adminEmail);

        Resident savedResident =
                residentRepository.save(adminResident);

        User adminUser = new User();

        adminUser.setResidentId(savedResident.getId());
        adminUser.setName(adminUsername);
        adminUser.setPassword(
                passwordEncoder.encode(adminPassword)
        );

        adminUser.setRole("ADMIN");
        adminUser.setActivation(true);

        adminUser.setDateCreated(
                LocalDate.now().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy")
                )
        );

        userRepository.save(adminUser);

        log.info("Initial admin account created.");
    }

    private void validateConfiguration() {

        if (adminPassword.isBlank()
                || adminPassword.length() < 12) {

            throw new IllegalStateException(
                    "Admin password must contain at least 12 characters."
            );
        }

        if (adminFullName.isBlank()) {
            throw new IllegalStateException(
                    "Admin full name must not be empty."
            );
        }

        if (adminEmail.isBlank()) {
            throw new IllegalStateException(
                    "Admin email must not be empty."
            );
        }

        if (adminPhone.isBlank()) {
            throw new IllegalStateException(
                    "Admin phone must not be empty."
            );
        }
    }
}
