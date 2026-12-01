package com.example.demo.service;

import com.example.demo.entity.User;
import com.example.demo.enums.Role;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;

@Service
public class ResidentRegistrationService {
    private final ResidentRepository residents;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final RegistrationOtpService otp;

    public ResidentRegistrationService(ResidentRepository residents, UserRepository users,
                                       PasswordEncoder passwords, RegistrationOtpService otp) {
        this.residents = residents;
        this.users = users;
        this.passwords = passwords;
        this.otp = otp;
    }

    @Transactional(readOnly = true)
    public PendingRegistration begin(String username, String email, String password) {
        String passwordHash = passwords.encode(password);
        var identity = findIdentity(normalizeEmail(email));
        if (identity == null || users.existsByResidentId(identity.id())) {
            return new PendingRegistration(null, null, null, null);
        }
        return new PendingRegistration(identity, username, passwordHash,
                new RegistrationOtpService.Challenge(identity.email().trim()));
    }

    public void send(PendingRegistration pending) {
        if (pending.identity != null && stillAvailable(pending.identity)) {
            otp.send(pending.challenge);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean complete(PendingRegistration pending, String code) {
        if (pending.identity == null || !otp.consume(pending.challenge, code)) {
            return false;
        }

        Identity identity = pending.identity;
        var profile = residents.lockRegistrationProfile(identity.id()).orElse(null);
        if (profile == null || !Objects.equals(profile.getEmail(), identity.email())
                || profile.getRole() == Role.ADMIN || !stillAvailable(identity)
                || users.existsByName(pending.username)) {
            return false;
        }

        var account = new User();
        account.setName(pending.username);
        account.setPassword(pending.passwordHash);
        account.setResidentId(identity.id());
        account.setRole("USER");
        account.setActivation(true);
        users.saveAndFlush(account);
        return true;
    }

    private boolean stillAvailable(Identity identity) {
        return identity.equals(findIdentity(normalizeEmail(identity.email())))
                && !users.existsByResidentId(identity.id());
    }

    private Identity findIdentity(String normalizedEmail) {
        var matches = residents.findRegistrationProfiles(normalizedEmail).stream()
                .filter(profile -> normalizedEmail.equals(normalizeEmail(profile.getEmail())))
                .limit(2)
                .toList();
        if (matches.size() != 1 || matches.get(0).getRole() == Role.ADMIN) {
            return null;
        }
        var profile = matches.get(0);
        return new Identity(profile.getId(), profile.getEmail());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private record Identity(Long id, String email) {}

    public static final class PendingRegistration {
        private final Identity identity;
        private final String username;
        private final String passwordHash;
        private final RegistrationOtpService.Challenge challenge;

        private PendingRegistration(Identity identity, String username, String passwordHash,
                                    RegistrationOtpService.Challenge challenge) {
            this.identity = identity;
            this.username = username;
            this.passwordHash = passwordHash;
            this.challenge = challenge;
        }
    }
}
