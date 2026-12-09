package com.example.cryptotracker.model;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("coins")
public record Coin(@MongoId String id, String name, String symbol, String category) {}
