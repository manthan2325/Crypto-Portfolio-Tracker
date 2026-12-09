package com.example.cryptotracker.controller;

import java.net.URI;

import com.example.cryptotracker.config.AccountPrincipal;
import com.example.cryptotracker.dto.ApiTypes.Profile;
import com.example.cryptotracker.dto.ApiTypes.ProfileUpdate;
import com.example.cryptotracker.dto.ApiTypes.Register;
import com.example.cryptotracker.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/register")
    ResponseEntity<Profile> register(@Valid @RequestBody Register input) {
        Profile profile = accounts.register(input);
        return ResponseEntity.created(URI.create("/users/" + profile.id())).body(profile);
    }

    @PostMapping("/login")
    Profile login(@AuthenticationPrincipal AccountPrincipal principal) {
        return accounts.get(principal.id());
    }

    @GetMapping("/{id}")
    Profile get(@PathVariable String id, @AuthenticationPrincipal AccountPrincipal principal) {
        AccountService.requireOwner(id, principal.id());
        return accounts.get(id);
    }

    @PutMapping("/{id}")
    Profile update(@PathVariable String id, @Valid @RequestBody ProfileUpdate input,
                   @AuthenticationPrincipal AccountPrincipal principal) {
        AccountService.requireOwner(id, principal.id());
        return accounts.update(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @AuthenticationPrincipal AccountPrincipal principal) {
        AccountService.requireOwner(id, principal.id());
        accounts.delete(id);
    }
}
