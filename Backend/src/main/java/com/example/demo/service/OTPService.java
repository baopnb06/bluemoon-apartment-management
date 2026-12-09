package com.example.demo.service;

import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.RegistrationOtpService.Challenge;
import com.example.demo.service.RegistrationOtpService.Purpose;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.Objects;

@Service
public class OTPService {
    private final UserRepository users;
    private final ResidentRepository residents;
    private final RegistrationOtpService otp;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final TransactionTemplate transaction;
    private final Cache<Long, Recovery> pending = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(15))
            .maximumSize(10_000)
            .build();

    public OTPService(UserRepository users, ResidentRepository residents, RegistrationOtpService otp,
                      PasswordEncoder passwords, JwtService jwt, TransactionTemplate transaction) {
        this.users = users;
        this.residents = residents;
        this.otp = otp;
        this.passwords = passwords;
        this.jwt = jwt;
        this.transaction = transaction;
    }

    public void sendResetPasswordOTP(String username) {
        User account = findEligibleAccount(username);
        if (account == null) {
            return;
        }
        String email = residents.findById(account.getResidentId()).map(Resident::getEmail).orElse(null);
        if (email == null || email.isBlank()) {
            return;
        }
        String destination = email.strip();
        Recovery recovery = pending.asMap().compute(account.getId(), (id, previous) -> {
            if (previous != null && previous.matches(account, destination, jwt)) {
                return previous;
            }
            return new Recovery(account.getResidentId(), account.getName(), destination,
                    jwt.credentialStamp(account), new Challenge(destination, Purpose.RECOVERY));
        });
        otp.send(recovery.challenge);
    }

    public boolean verifyOTPAndChangePassword(String username, String email, String code, String newPassword) {
        User account = findEligibleAccount(username);
        if (account == null) {
            return false;
        }
        Recovery recovery = pending.getIfPresent(account.getId());
        if (recovery == null || (email != null && !recovery.email.equalsIgnoreCase(email.strip()))
                || !otp.consume(recovery.challenge, code)) {
            return false;
        }
        pending.asMap().remove(account.getId(), recovery);

        // Recheck the binding under database locks before updating the password.
        return Boolean.TRUE.equals(transaction.execute(status -> {
            User current = users.lockAccount(account.getId()).orElse(null);
            if (!eligible(current) || users.countByResidentId(current.getResidentId()) != 1) {
                return false;
            }
            String currentEmail = residents.lockRegistrationProfile(current.getResidentId())
                    .map(Resident::getEmail).map(String::strip).orElse(null);
            if (!recovery.matches(current, currentEmail, jwt)) {
                return false;
            }
            current.setPassword(passwords.encode(newPassword));
            return true;
        }));
    }

    private User findEligibleAccount(String username) {
        var matches = users.findTop2ByName(username);
        if (matches.size() != 1 || !eligible(matches.get(0))) {
            return null;
        }
        User account = matches.get(0);
        return users.countByResidentId(account.getResidentId()) == 1 ? account : null;
    }

    private static boolean eligible(User account) {
        return account != null && account.isActivation() && "USER".equals(account.getRole())
                && account.getPassword() != null && account.getResidentId() != null;
    }

    private record Recovery(Long residentId, String username, String email, String credentialStamp, Challenge challenge) {
        boolean matches(User account, String destination, JwtService jwt) {
            return Objects.equals(residentId, account.getResidentId()) && username.equals(account.getName())
                    && email.equals(destination) && jwt.matchesCredentials(credentialStamp, account);
        }
    }
}
