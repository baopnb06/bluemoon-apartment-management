package com.example.demo.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.stereotype.Component;

import com.example.demo.service.JwtService;
import com.example.demo.repository.UserRepository;
import io.jsonwebtoken.JwtException;

import org.springframework.lang.NonNull; 

import java.io.IOException;
import java.util.Collections;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter { 

    private final JwtService jwtService;
    private final UserRepository users;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request, 
            @NonNull HttpServletResponse response, 
            @NonNull FilterChain chain) throws ServletException, IOException {

        String token = request.getHeader("Authorization");

        if (token != null && token.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            token = token.substring(7); 

            try {
                var principal = authenticatedAccount(token);
                if (principal != null) {
                    Authentication authentication = new UsernamePasswordAuthenticationToken(principal, null,
                            Collections.singleton(new SimpleGrantedAuthority("ROLE_" + principal.role())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException e) {
                System.out.println("JWT authentication rejected.");
            }
        }
        chain.doFilter(request, response);
    }

    private AccountPrincipal authenticatedAccount(String token) {
        var claims = jwtService.extractAllClaims(token);
        var username = claims.getSubject();
        var role = claims.get("role", String.class);
        var stamp = claims.get("cs", String.class);
        if (username == null || stamp == null || !("ROLE_ADMIN".equals(role) || "ROLE_USER".equals(role))) {
            return null;
        }
        var accounts = users.findTop2ByName(username);
        if (accounts.size() != 1) {
            return null;
        }
        var account = accounts.get(0);
        if (!account.isActivation() || !username.equals(account.getName())
                || !role.equals("ROLE_" + account.getRole()) || !jwtService.matchesCredentials(stamp, account)) {
            return null;
        }
        return new AccountPrincipal(account.getId(), account.getResidentId(), username, account.getRole(), true);
    }
}
