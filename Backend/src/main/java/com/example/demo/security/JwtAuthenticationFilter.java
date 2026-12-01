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
                String username = jwtService.extractUsername(token);
                String role = jwtService.extractRole(token);

                var principals = username == null ? Collections.<AccountPrincipal>emptyList()
                        : users.findAccountPrincipals(username);
                if (principals.size() == 1 && principals.get(0).active()
                        && ("ROLE_ADMIN".equals(role) || "ROLE_USER".equals(role))
                        && role.equals("ROLE_" + principals.get(0).role())) {
                    Authentication authentication =
                            new UsernamePasswordAuthenticationToken(principals.get(0), null,
                                    Collections.singleton(new SimpleGrantedAuthority(role)));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException e) {
                System.out.println("JWT authentication rejected.");
            }
        }
        chain.doFilter(request, response);
    }
}
