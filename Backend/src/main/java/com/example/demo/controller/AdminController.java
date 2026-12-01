package com.example.demo.controller;

import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.AdminAccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
                                                              @RequestBody UserController.PasswordChange request) {
        return profile.changePassword(account, request);
    }
}
