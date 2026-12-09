package com.example.cryptotracker.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.example.cryptotracker.dto.ApiTypes.AlertCheck;
import com.example.cryptotracker.dto.ApiTypes.AlertInput;
import com.example.cryptotracker.dto.ApiTypes.AlertValue;
import com.example.cryptotracker.dto.ApiTypes.PageResult;
import com.example.cryptotracker.exception.ApiException;
import com.example.cryptotracker.model.Alert;
import com.example.cryptotracker.model.Price;
import com.example.cryptotracker.repository.AlertRepository;
import com.example.cryptotracker.repository.PriceRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class AlertService {
    private final AlertRepository alerts;
    private final PriceRepository prices;
    private final CoinsAndPrices coins;
    private final MongoTemplate mongo;

    public AlertService(AlertRepository alerts, PriceRepository prices, CoinsAndPrices coins, MongoTemplate mongo) {
        this.alerts = alerts;
        this.prices = prices;
        this.coins = coins;
        this.mongo = mongo;
    }

    public AlertValue create(String userId, AlertInput input) {
        String coinId = coins.get(input.coinId()).id();
        Alert alert = new Alert(UUID.randomUUID().toString(), userId, coinId, input.targetPrice(),
                input.condition(), Alert.Status.ACTIVE, null, null);
        return AlertValue.from(alerts.insert(alert));
    }

    public PageResult<AlertValue> list(String userId, Pageable page) {
        return PageResult.from(alerts.findByUserId(userId, page).map(AlertValue::from));
    }

    public AlertValue get(String id, String userId) {
        return AlertValue.from(findOwned(id, userId));
    }

    public AlertValue update(String id, String userId, AlertInput input) {
        Alert old = findOwned(id, userId);
        String coinId = coins.get(input.coinId()).id();
        Alert replacement = new Alert(id, userId, coinId, input.targetPrice(), input.condition(),
                Alert.Status.ACTIVE, null, old.version());
        return AlertValue.from(alerts.save(replacement));
    }

    public void delete(String id, String userId) {
        Query owned = Query.query(Criteria.where("id").is(id).and("userId").is(userId));
        if (mongo.remove(owned, Alert.class).getDeletedCount() == 0) {
            throw ApiException.notFound("Alert not found");
        }
    }

    public AlertCheck check() {
        long checked = 0;
        long triggered = 0;
        Map<String, Optional<Price>> latestByCoin = new HashMap<>();
        try (Stream<Alert> active = alerts.findByStatus(Alert.Status.ACTIVE)) {
            var iterator = active.iterator();
            while (iterator.hasNext()) {
                Alert alert = iterator.next();
                checked++;
                Optional<Price> price = latestByCoin.computeIfAbsent(
                        alert.coinId(), prices::findFirstByCoinIdOrderByDateDesc);
                if (price.isPresent() && alert.condition().matches(price.get().price(), alert.targetPrice())) {
                    Query unchanged = Query.query(Criteria.where("id").is(alert.id())
                            .and("status").is(Alert.Status.ACTIVE).and("version").is(alert.version()));
                    Update markTriggered = new Update().set("status", Alert.Status.TRIGGERED)
                            .set("triggeredAt", Instant.now()).inc("version", 1);
                    triggered += mongo.updateFirst(unchanged, markTriggered, Alert.class).getModifiedCount();
                }
            }
        }
        return new AlertCheck(checked, triggered);
    }

    private Alert findOwned(String id, String userId) {
        return alerts.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Alert not found"));
    }
}
