package com.example.cryptotracker.config;

import java.util.Collection;
import java.util.List;

import com.example.cryptotracker.model.Account;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record AccountPrincipal(String id, String email, String passwordHash) implements UserDetails {
    public static AccountPrincipal from(Account account) {
        return new AccountPrincipal(account.id(), account.email(), account.password());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }
}
