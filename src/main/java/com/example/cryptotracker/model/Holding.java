package com.example.cryptotracker.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("holdings")
@CompoundIndex(name = "holding_user_coin", def = "{'userId': 1, 'coinId': 1}")
public record Holding(
        @MongoId String id,
        String userId,
        @Indexed String coinId,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal quantity,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal buyPrice,
        LocalDate buyDate) {}
