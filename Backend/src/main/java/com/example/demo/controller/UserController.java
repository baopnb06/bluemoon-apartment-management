package com.example.demo.controller;

import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.ResidentAccountAccess;
import com.example.demo.service.UserService;
import com.example.demo.validation.ValidPassword;
import com.example.demo.validation.BusinessInput;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.BindingResult;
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

    @GetMapping("/profile")
    public Profile profile(@AuthenticationPrincipal AccountPrincipal account) {
        return new Profile(account.username(), access.scope(account).profile(),
                users.canChangeUsername(users.findById(account.userId())));
    }

    @PutMapping("/profile")
    public ResponseEntity<Map<String, String>> updateProfile(@AuthenticationPrincipal AccountPrincipal account,
            @Valid @RequestBody ProfileChange request, BindingResult validation) {
        if (validation.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "error_invalid_profile");
        }
        String result = users.changeUsername(account, request.username(), request.currentPassword());
        return switch (result) {
            case "success", "unchanged" -> ResponseEntity.ok(Map.of("message", result));
            case "error_username_edit_forbidden" -> error(HttpStatus.FORBIDDEN, result);
            case "error_username_unavailable" -> error(HttpStatus.CONFLICT, result);
            default -> error(HttpStatus.BAD_REQUEST, result);
        };
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> usernameConflict() {
        return error(HttpStatus.CONFLICT, "error_username_unavailable");
    }

    @GetMapping("/change-password")
    public Map<String, Long> getUserId(@AuthenticationPrincipal AccountPrincipal account) {
        return Map.of("userId", account.userId());
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal AccountPrincipal account,
                                                               @Valid @RequestBody PasswordChange request,
                                                               BindingResult validation) {
        if (request.userId() != null && !request.userId().equals(account.userId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Account action is not allowed."));
        }
        if (validation.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "error_invalid_password");
        }
        String result = users.changePassword(account, request.oldPassword(), request.newPassword());
        return "success".equals(result) ? ResponseEntity.ok(Map.of("message", result))
                : ResponseEntity.badRequest().body(Map.of("error", result));
    }

    public record Home(String username, ResidentAccountAccess.Profile resident) {}

    public record Profile(String username, ResidentAccountAccess.Profile resident, boolean canChangeUsername) {}

    public record ProfileChange(@NotBlank @Pattern(regexp = BusinessInput.USERNAME) String username,
            @NotBlank @Size(max = 255) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String currentPassword) {
        public ProfileChange {
            username = username == null ? null : username.strip();
        }

        @Override
        public String toString() {
            return "ProfileChange";
        }
    }

    public record PasswordChange(Long userId,
            @NotBlank @Size(max = 255) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String oldPassword,
            @ValidPassword @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String newPassword) {
        @Override
        public String toString() {
            return "PasswordChange";
        }
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String code) {
        return ResponseEntity.status(status).body(Map.of("error", code));
    }
}
