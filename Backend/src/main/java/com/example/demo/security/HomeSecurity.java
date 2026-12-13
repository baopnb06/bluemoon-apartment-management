package com.example.demo.security;

import java.util.List;
import com.example.demo.config.DemoQrSettings;

import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.MvcRequestMatcher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.servlet.handler.HandlerMappingIntrospector;
@Configuration
@EnableWebSecurity
public class HomeSecurity {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter,
                                            HandlerMappingIntrospector introspector, DemoQrSettings demoQr) throws Exception {
        var paths = new MvcRequestMatcher.Builder(introspector);
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**", "/user/**").permitAll()
                .requestMatchers("/api/admin/**", "/admin/**", "/api/residents/**",
                        "/api/bills/**",
                        "/api/contribution-types/admin/**", "/api/contributions/admin/**").hasAuthority("ROLE_ADMIN")
                .requestMatchers("/api/resident/requests", "/api/resident/requests/**").hasAuthority("ROLE_USER")
                .requestMatchers("/api/parking-rentals/**").permitAll()
                    .requestMatchers("/api/contribution-types/**").permitAll()
                    .requestMatchers("/api/contributions/**").permitAll()
                    .requestMatchers("/api/webhook/sepay").permitAll()
                .anyRequest().authenticated()

            )
            .exceptionHandling(errors -> errors
                    .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                            new OrRequestMatcher(paths.pattern("/api/admin/users/**"),
                                    paths.pattern("/api/user/**"), paths.pattern("/api/residents/**"),
                                    paths.pattern("/api/resident/requests"), paths.pattern("/api/resident/requests/**")))
                    .defaultAuthenticationEntryPointFor(new Http403ForbiddenEntryPoint(), AnyRequestMatcher.INSTANCE))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
            .cors(cors -> cors.configurationSource(corsConfigurationSource(demoQr))); // ✅ Gọi CORS config

        return http.build();
    }
    
    @Bean
    CorsConfigurationSource corsConfigurationSource(DemoQrSettings demoQr) { // ✅ Khai báo corsConfigurationSource() ở đây
        CorsConfiguration config = new CorsConfiguration();
        var origins = demoQr.enabled() ? List.of(demoQr.frontendOrigin()) : List.of("https://front-end-lyart-eight.vercel.app",
                "http://localhost:3000", "http://192.168.2.4:3000", "http://103.255.238.9");
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setExposedHeaders(List.of("Content-Disposition"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    @Bean
    AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
