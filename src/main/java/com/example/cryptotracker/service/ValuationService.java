package com.example.cryptotracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.cryptotracker.dto.ApiTypes.HoldingValue;
import com.example.cryptotracker.dto.ApiTypes.Portfolio;
import com.example.cryptotracker.model.Holding;
import com.example.cryptotracker.model.Price;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

@Service
public class ValuationService {
    private static final Decimal128 ZERO = new Decimal128(BigDecimal.ZERO);
    private final MongoTemplate mongo;

    public ValuationService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Map<String, Price> latestPrices(Collection<String> coinIds) {
        if (coinIds.isEmpty()) {
            return Map.of();
        }
        return mongo.getCollection(mongo.getCollectionName(Price.class)).aggregate(List.of(
                new Document("$match", new Document("coinId", new Document("$in", List.copyOf(coinIds)))),
                new Document("$sort", new Document("coinId", 1).append("date", -1)),
                new Document("$group", new Document("_id", "$coinId")
                        .append("latest", new Document("$first", "$$ROOT"))),
                new Document("$replaceWith", "$latest")))
                .map(document -> mongo.getConverter().read(Price.class, document))
                .into(new ArrayList<>())
                .stream()
                .collect(Collectors.toMap(Price::coinId, Function.identity()));
    }

    public HoldingValue value(Holding holding, Price price) {
        BigDecimal invested = holding.quantity().multiply(holding.buyPrice());
        BigDecimal current = price == null ? null : holding.quantity().multiply(price.price());
        BigDecimal gain = current == null ? null : current.subtract(invested);

        return new HoldingValue(holding.id(), holding.userId(), holding.coinId(), holding.quantity(),
                holding.buyPrice(), holding.buyDate(), invested, price == null ? null : price.price(),
                price == null ? null : price.date(), current, gain, percentage(gain, invested));
    }

    public Portfolio summarize(String userId) {
        // Match the user before joining. An indexed lookup returns at most one price per holding.
        Document latestPrice = new Document("from", mongo.getCollectionName(Price.class))
                .append("localField", "coinId")
                .append("foreignField", "coinId")
                .append("pipeline", List.of(
                        new Document("$sort", new Document("date", -1)),
                        new Document("$limit", 1)))
                .append("as", "latest");
        Document amounts = new Document("invested", multiply("$quantity", "$buyPrice"))
                .append("priced", new Document("$gt", List.of(new Document("$size", "$latest"), 0)))
                .append("value", multiply("$quantity",
                        new Document("$arrayElemAt", List.of("$latest.price", 0))));
        Document totals = new Document("_id", null)
                .append("holdingCount", sum(1))
                .append("pricedHoldingCount", sum(whenPriced(1, 0)))
                .append("totalInvested", sum("$invested"))
                .append("pricedInvested", sum(whenPriced("$invested", ZERO)))
                .append("currentValue", sum(whenPriced("$value", ZERO)));

        Document result = mongo.getCollection(mongo.getCollectionName(Holding.class)).aggregate(List.of(
                new Document("$match", new Document("userId", userId)),
                new Document("$lookup", latestPrice),
                new Document("$project", amounts),
                new Document("$group", totals))).first();

        if (result == null) {
            return new Portfolio(userId, "USD", 0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, null);
        }
        long count = ((Number) result.get("holdingCount")).longValue();
        long pricedCount = ((Number) result.get("pricedHoldingCount")).longValue();
        BigDecimal invested = result.get("totalInvested", Decimal128.class).bigDecimalValue();
        BigDecimal pricedInvested = result.get("pricedInvested", Decimal128.class).bigDecimalValue();
        BigDecimal value = result.get("currentValue", Decimal128.class).bigDecimalValue();
        BigDecimal gain = value.subtract(pricedInvested);
        return new Portfolio(userId, "USD", count, pricedCount, count - pricedCount, invested,
                pricedInvested, value, gain, percentage(gain, pricedInvested));
    }

    private Document multiply(Object left, Object right) {
        return new Document("$multiply", List.of(left, right));
    }

    private Document sum(Object value) {
        return new Document("$sum", value);
    }

    private Document whenPriced(Object ifPriced, Object otherwise) {
        return new Document("$cond", List.of("$priced", ifPriced, otherwise));
    }

    private BigDecimal percentage(BigDecimal gain, BigDecimal invested) {
        if (gain == null || invested.signum() == 0) {
            return null;
        }
        return gain.movePointRight(2).divide(invested, 4, RoundingMode.HALF_UP);
    }
}
