package com.example.demo.controller;

import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.AdminAccountService;
import com.example.demo.service.AdminAccountService.AccountView;
import com.example.demo.validation.ValidPassword;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@CrossOrigin
public class AdminListUserController {
    private final AdminAccountService accounts;

    public AdminListUserController(AdminAccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public List<AccountView> getAllUsers(@AuthenticationPrincipal AccountPrincipal actor,
                                         @RequestParam(required = false) String q,
                                         @RequestParam(required = false) Boolean active) {
        return accounts.list(actor, q, active);
    }

    @PostMapping("/add")
    public ResponseEntity<?> addUser(@AuthenticationPrincipal AccountPrincipal actor,
                                     @Valid @RequestBody AccountCreate request, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errors = new HashMap<>();
            for (FieldError error : result.getFieldErrors()) {
                errors.put(error.getField(), error.getDefaultMessage());
            }
            return ResponseEntity.badRequest().body(errors);
        }
        accounts.add(actor, request.residentId(), request.name(), request.password(), request.role());
        return ResponseEntity.ok("Đã tạo tài khoản.");
    }

    @GetMapping("/edit/{id}")
    public Map<String, AccountView> getUserDetails(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable Long id) {
        return Map.of("resident", accounts.get(actor, id));
    }

    @GetMapping("/resident-info/{id}")
    public AccountView getResidentInfo(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable Long id) {
        return accounts.get(actor, id);
    }

    @PostMapping("/edit/{id}")
    public ResponseEntity<String> editUser(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable Long id,
                                           @Valid @RequestBody AccountEdit request) {
        accounts.edit(actor, id, request.role());
        return ResponseEntity.ok("updated");
    }

    @PostMapping("/activate/{id}")
    public ResponseEntity<String> activateUser(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable Long id) {
        accounts.setActive(actor, List.of(id), true);
        return ResponseEntity.ok("success");
    }

    @PostMapping({"/deactivate/{id}", "/delete/{id}"})
    public ResponseEntity<String> deactivateUser(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable Long id) {
        accounts.setActive(actor, List.of(id), false);
        return ResponseEntity.ok("success");
    }

    @PostMapping("/batch/activate")
    public Map<String, Object> batchActivate(@AuthenticationPrincipal AccountPrincipal actor,
                                             @Valid @RequestBody AccountIds request) {
        accounts.setActive(actor, request.ids(), true);
        return Map.of("success", true, "activatedCount", request.ids().stream().distinct().count());
    }

    @PostMapping({"/batch/deactivate", "/batch/delete"})
    public Map<String, Object> batchDeactivate(@AuthenticationPrincipal AccountPrincipal actor,
                                               @Valid @RequestBody AccountIds request) {
        accounts.setActive(actor, request.ids(), false);
        return Map.of("success", true, "deactivatedCount", request.ids().stream().distinct().count());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<String> rejected(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(error.getReason());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> invalid() {
        return ResponseEntity.badRequest().body("Dữ liệu tài khoản không hợp lệ.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> conflict() {
        return ResponseEntity.status(409).body("Thông tin tài khoản trùng với dữ liệu hiện có.");
    }

    public record AccountIds(@NotEmpty List<@NotNull @Positive Long> ids) {}

    public record AccountCreate(
            @NotNull(message = "Chọn hồ sơ nhân khẩu.") @Positive Long residentId,
            @NotBlank(message = "Nhập tên đăng nhập.") String name,
            @NotBlank(message = "Nhập mật khẩu.") @ValidPassword String password,
            @NotNull @Pattern(regexp = "ADMIN|USER", message = "Vai trò không hợp lệ.") String role) {
        @Override public String toString() { return "AccountCreate"; }
    }

    public record AccountEdit(@Pattern(regexp = "ADMIN|USER", message = "Vai trò không hợp lệ.") String role) {}
}
