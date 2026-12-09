
package com.example.demo.service;

import java.util.Date;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.function.Function;

import javax.crypto.SecretKey;
import javax.crypto.Mac;

import com.example.demo.entity.User;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long jwtExpiration;

    public JwtService(
            @Value("${app.jwt.secret}") String secretKey,
            @Value("${app.jwt.expiration}") long jwtExpiration
    ) {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT secret must not be empty"
            );
        }

        if (jwtExpiration <= 0) {
            throw new IllegalArgumentException(
                    "JWT expiration must be greater than zero"
            );
        }

        byte[] keyBytes = Decoders.BASE64.decode(secretKey);

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.jwtExpiration = jwtExpiration;
    }

    public String credentialStamp(User account) {
        return credentialStamp(account.getId(), account.getPassword());
    }

    public String credentialStamp(Long userId, String passwordHash) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(signingKey);
            var input = ("bluemoon:credential:" + userId + ":" + passwordHash).getBytes(StandardCharsets.UTF_8);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(input));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Credential stamp unavailable.", e);
        }
    }

    public boolean matchesCredentials(String stamp, User account) {
        return stamp != null && account.getPassword() != null
                && MessageDigest.isEqual(credentialStamp(account).getBytes(StandardCharsets.UTF_8),
                                         stamp.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String username, String role, String credentialStamp) {
        long currentTime = System.currentTimeMillis();

        return Jwts.builder()
                .claim("role", role)
                .claim("cs", credentialStamp)
                .subject(username)
                .issuedAt(new Date(currentTime))
                .expiration(new Date(currentTime + jwtExpiration))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractRole(String token) {
        return extractClaim(
                token,
                claims -> claims.get("role", String.class)
        );
    }

    public <T> T extractClaim(
            String token,
            Function<Claims, T> claimsResolver
    ) {
        Claims claims = extractAllClaims(token);

        return claimsResolver.apply(claims);
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
