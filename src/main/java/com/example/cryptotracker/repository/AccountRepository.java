package com.example.cryptotracker.repository;

import java.util.Optional;

import com.example.cryptotracker.model.Account;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AccountRepository extends MongoRepository<Account, String> {
    Optional<Account> findByEmail(String email);
}
