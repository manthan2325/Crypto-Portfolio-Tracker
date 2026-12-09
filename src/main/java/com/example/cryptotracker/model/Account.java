package com.example.cryptotracker.model;

import java.time.Instant;

import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("users")
public record Account(
        @MongoId String id,
        String name,
        @Indexed(unique = true) String email,
        String password,
        Instant createdAt) {}
