package com.example.demo.security;

import com.example.demo.entity.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/** Carries the credential stamp from the same account snapshot used to verify the password. */
public final class LoginAccount extends org.springframework.security.core.userdetails.User {
    private final String credentialStamp;

    public LoginAccount(User account, String credentialStamp) {
        super(account.getName(), account.getPassword(), List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole())));
        this.credentialStamp = credentialStamp;
    }

    public String credentialStamp() {
        return credentialStamp;
    }
}
