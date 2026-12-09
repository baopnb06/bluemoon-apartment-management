package com.example.demo.controller;

import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.AdminAccountService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@CrossOrigin
public class AdminController {
    private final AdminAccountService accounts;
    private final UserController profile;

    public AdminController(AdminAccountService accounts, UserController profile) {
        this.accounts = accounts;
        this.profile = profile;
    }

    @GetMapping("/home")
    public List<AdminAccountService.AccountView> getAllUsers(@AuthenticationPrincipal AccountPrincipal account) {
        return accounts.list(account, null, null);
    }

    @GetMapping("/change-password")
    public Map<String, Long> getUserId(@AuthenticationPrincipal AccountPrincipal account) {
        return profile.getUserId(account);
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal AccountPrincipal account,
                                                              @Valid @RequestBody UserController.PasswordChange request,
                                                              BindingResult validation) {
        return profile.changePassword(account, request, validation);
    }
}
