package com.example.cryptotracker.model;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import org.springframework.data.mongodb.core.mapping.MongoId;

@Document("alerts")
@CompoundIndex(name = "alert_status_coin", def = "{'status': 1, 'coinId': 1}")
public record Alert(
        @MongoId String id,
        @Indexed String userId,
        @Indexed String coinId,
        @Field(targetType = FieldType.DECIMAL128) BigDecimal targetPrice,
        Condition condition,
        Status status,
        Instant triggeredAt,
        @Version Long version) {

    public enum Condition {
        ABOVE, BELOW;

        public boolean matches(BigDecimal price, BigDecimal target) {
            int comparison = price.compareTo(target);
            return this == ABOVE ? comparison > 0 : comparison < 0;
        }
    }

    public enum Status {
        ACTIVE, TRIGGERED
    }
}
