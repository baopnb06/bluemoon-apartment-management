package com.example.demo.controller;

import com.example.demo.dto.ManualUserDTO;
import com.example.demo.dto.ResidentDTO;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.AdminAccountService;
import com.example.demo.service.AdminAccountService.AccountView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
                                     @Valid @RequestBody ManualUserDTO request, BindingResult result) {
        if (result.hasErrors()) {
            Map<String, String> errors = new HashMap<>();
            for (FieldError error : result.getFieldErrors()) {
                errors.put(error.getField(), error.getDefaultMessage());
            }
            return ResponseEntity.badRequest().body(errors);
        }
        accounts.add(actor, request);
        return ResponseEntity.ok("User added successfully");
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
                                           @Valid @RequestBody ResidentDTO request) {
        accounts.edit(actor, id, request);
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
        return ResponseEntity.badRequest().body("Invalid account input.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> conflict() {
        return ResponseEntity.status(409).body("Account information conflicts with an existing record.");
    }

    public record AccountIds(@NotEmpty List<@NotNull @Positive Long> ids) {}
}
