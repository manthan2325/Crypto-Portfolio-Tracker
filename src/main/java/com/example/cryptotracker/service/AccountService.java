package com.example.cryptotracker.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

import com.example.cryptotracker.dto.ApiTypes.Profile;
import com.example.cryptotracker.dto.ApiTypes.ProfileUpdate;
import com.example.cryptotracker.dto.ApiTypes.Register;
import com.example.cryptotracker.exception.ApiException;
import com.example.cryptotracker.model.Account;
import com.example.cryptotracker.model.Alert;
import com.example.cryptotracker.model.Holding;
import com.example.cryptotracker.repository.AccountRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final AccountRepository accounts;
    private final MongoTemplate mongo;
    private final PasswordEncoder passwords;

    public AccountService(AccountRepository accounts, MongoTemplate mongo, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.mongo = mongo;
        this.passwords = passwords;
    }

    public Profile register(Register input) {
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("Password must fit within 72 UTF-8 bytes");
        }
        Account account = new Account(UUID.randomUUID().toString(), input.name().strip(),
                normalizeEmail(input.email()), passwords.encode(input.password()), Instant.now().truncatedTo(ChronoUnit.MILLIS));
        try {
            return Profile.from(accounts.insert(account));
        } catch (DuplicateKeyException exception) {
            throw ApiException.conflict("Email is already registered");
        }
    }

    public Profile get(String userId) {
        return accounts.findById(userId).map(Profile::from)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    public Profile update(String userId, ProfileUpdate input) {
        Update update = new Update();
        if (input.name() != null) {
            if (input.name().isBlank()) {
                throw ApiException.badRequest("Name must contain a non-whitespace character");
            }
            update.set("name", input.name().strip());
        }
        if (input.email() != null) {
            if (input.email().isBlank()) {
                throw ApiException.badRequest("Email must contain a non-whitespace character");
            }
            update.set("email", normalizeEmail(input.email()));
        }
        if (update.getUpdateObject().isEmpty()) {
            throw ApiException.badRequest("Provide a name or email to update");
        }
        try {
            Account result = mongo.findAndModify(byId(userId), update,
                    FindAndModifyOptions.options().returnNew(true), Account.class);
            if (result == null) {
                throw ApiException.notFound("User not found");
            }
            return Profile.from(result);
        } catch (DuplicateKeyException exception) {
            throw ApiException.conflict("Email is already registered");
        }
    }

    public void delete(String userId) {
        Query owned = Query.query(Criteria.where("userId").is(userId));
        mongo.remove(owned, Holding.class);
        mongo.remove(owned, Alert.class);
        if (mongo.remove(byId(userId), Account.class).getDeletedCount() == 0) {
            throw ApiException.notFound("User not found");
        }
    }

    public static void requireOwner(String requestedId, String authenticatedId) {
        if (!authenticatedId.equals(requestedId)) {
            throw ApiException.notFound("User not found");
        }
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private Query byId(String userId) {
        return Query.query(Criteria.where("id").is(userId));
    }
}
