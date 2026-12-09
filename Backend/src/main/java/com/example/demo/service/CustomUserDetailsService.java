package com.example.demo.service;

import com.example.demo.repository.UserRepository;
import com.example.demo.security.LoginAccount;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final JwtService jwt;

    public CustomUserDetailsService(UserRepository users, JwtService jwt) {
        this.users = users;
        this.jwt = jwt;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        var accounts = users.findTop2ByName(username);
        if (accounts.size() != 1) {
            throw new UsernameNotFoundException("Account not available.");
        }

        var account = accounts.get(0);
        if (!account.isActivation() || account.getPassword() == null) {
            throw new UsernameNotFoundException("Account not available.");
        }

        return new LoginAccount(account, jwt.credentialStamp(account));
    }
}
