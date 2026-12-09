package com.example.cryptotracker.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.example.cryptotracker.dto.ApiTypes;
import com.example.cryptotracker.dto.ApiTypes.HoldingInput;
import com.example.cryptotracker.dto.ApiTypes.HoldingUpdate;
import com.example.cryptotracker.dto.ApiTypes.HoldingValue;
import com.example.cryptotracker.dto.ApiTypes.PageResult;
import com.example.cryptotracker.exception.ApiException;
import com.example.cryptotracker.model.Holding;
import com.example.cryptotracker.model.Price;
import com.example.cryptotracker.repository.HoldingRepository;
import org.bson.types.Decimal128;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class HoldingService {
    private final HoldingRepository holdings;
    private final CoinsAndPrices coins;
    private final ValuationService valuation;
    private final MongoTemplate mongo;

    public HoldingService(HoldingRepository holdings, CoinsAndPrices coins, ValuationService valuation,
                          MongoTemplate mongo) {
        this.holdings = holdings;
        this.coins = coins;
        this.valuation = valuation;
        this.mongo = mongo;
    }

    public HoldingValue create(String userId, HoldingInput input) {
        String coinId = coins.get(input.coinId()).id();
        Holding holding = new Holding(UUID.randomUUID().toString(), userId, coinId, input.quantity(),
                input.buyPrice(), input.buyDate());
        return value(holdings.insert(holding));
    }

    public PageResult<HoldingValue> list(String userId, BigDecimal minQuantity, Pageable page) {
        if (minQuantity != null && (minQuantity.signum() < 0 || minQuantity.scale() > ApiTypes.AMOUNT_FRACTION_DIGITS
                || (long) minQuantity.precision() - minQuantity.scale() > ApiTypes.AMOUNT_INTEGER_DIGITS)) {
            throw ApiException.badRequest("minQuantity must be nonnegative with at most 9 integer and 8 fractional digits");
        }
        Page<Holding> result = minQuantity == null ? holdings.findByUserId(userId, page)
                : holdings.findByUserIdAndQuantityAbove(userId, new Decimal128(minQuantity), page);
        Map<String, Price> prices = valuation.latestPrices(result.stream().map(Holding::coinId).distinct().toList());
        return PageResult.from(result.map(holding -> valuation.value(holding, prices.get(holding.coinId()))));
    }

    public HoldingValue get(String id, String userId) {
        return holdings.findByIdAndUserId(id, userId).map(this::value)
                .orElseThrow(() -> ApiException.notFound("Holding not found"));
    }

    public HoldingValue update(String id, String userId, HoldingUpdate input) {
        Update update = new Update();
        if (input.quantity() != null) {
            update.set("quantity", new Decimal128(input.quantity()));
        }
        if (input.buyPrice() != null) {
            update.set("buyPrice", new Decimal128(input.buyPrice()));
        }
        if (update.getUpdateObject().isEmpty()) {
            throw ApiException.badRequest("Provide a quantity or buyPrice to update");
        }
        Holding result = mongo.findAndModify(ownedHolding(id, userId), update,
                FindAndModifyOptions.options().returnNew(true), Holding.class);
        if (result == null) {
            throw ApiException.notFound("Holding not found");
        }
        return value(result);
    }

    public void delete(String id, String userId) {
        if (mongo.remove(ownedHolding(id, userId), Holding.class).getDeletedCount() == 0) {
            throw ApiException.notFound("Holding not found");
        }
    }

    private HoldingValue value(Holding holding) {
        return valuation.value(holding, valuation.latestPrices(List.of(holding.coinId())).get(holding.coinId()));
    }

    private Query ownedHolding(String id, String userId) {
        return Query.query(Criteria.where("id").is(id).and("userId").is(userId));
    }
}
