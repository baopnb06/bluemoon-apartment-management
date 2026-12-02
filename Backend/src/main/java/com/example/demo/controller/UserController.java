package com.example.demo.controller;

import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.ResidentAccountAccess;
import com.example.demo.service.UserService;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@CrossOrigin
public class UserController {
    private final UserService users;
    private final ResidentAccountAccess access;

    public UserController(UserService users, ResidentAccountAccess access) {
        this.users = users;
        this.access = access;
    }

    @GetMapping("/home")
    public Home home(@AuthenticationPrincipal AccountPrincipal account) {
        return new Home(account.username(), access.scope(account).profile());
    }

    @GetMapping("/change-password")
    public Map<String, Long> getUserId(@AuthenticationPrincipal AccountPrincipal account) {
        return Map.of("userId", account.userId());
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal AccountPrincipal account,
                                                               @RequestBody PasswordChange request) {
        if (request.userId() != null && !request.userId().equals(account.userId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Account action is not allowed."));
        }
        if (request.oldPassword() == null || request.newPassword() == null || request.newPassword().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid password input."));
        }
        String result = users.changePassword(account.userId(), request.oldPassword(), request.newPassword());
        return "success".equals(result) ? ResponseEntity.ok(Map.of("message", result))
                : ResponseEntity.badRequest().body(Map.of("error", result));
    }

    public record Home(String username, ResidentAccountAccess.Profile resident) {}

    public record PasswordChange(Long userId,
            @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String oldPassword,
            @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String newPassword) {
        @Override
        public String toString() {
            return "PasswordChange";
        }
    }
}
