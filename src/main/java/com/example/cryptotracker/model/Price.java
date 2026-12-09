package com.example.cryptotracker.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("price_history")
@CompoundIndex(name = "price_coin_date", def = "{'coinId': 1, 'date': -1}", unique = true)
public record Price(
        @MongoId String id,
        String coinId,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal price,
        LocalDate date) {}
