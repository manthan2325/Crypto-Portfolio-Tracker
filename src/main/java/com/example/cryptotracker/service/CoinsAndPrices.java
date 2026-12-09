package com.example.cryptotracker.service;

import java.time.LocalDate;
import java.util.Locale;

import com.example.cryptotracker.dto.ApiTypes.CoinInput;
import com.example.cryptotracker.dto.ApiTypes.CoinUpdate;
import com.example.cryptotracker.dto.ApiTypes.PageResult;
import com.example.cryptotracker.dto.ApiTypes.PriceValue;
import com.example.cryptotracker.exception.ApiException;
import com.example.cryptotracker.model.Coin;
import com.example.cryptotracker.repository.AlertRepository;
import com.example.cryptotracker.repository.CoinRepository;
import com.example.cryptotracker.repository.HoldingRepository;
import com.example.cryptotracker.repository.PriceRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class CoinsAndPrices {
    private final CoinRepository coins;
    private final PriceRepository prices;
    private final HoldingRepository holdings;
    private final AlertRepository alerts;
    private final MongoTemplate mongo;

    public CoinsAndPrices(CoinRepository coins, PriceRepository prices, HoldingRepository holdings,
                          AlertRepository alerts, MongoTemplate mongo) {
        this.coins = coins;
        this.prices = prices;
        this.holdings = holdings;
        this.alerts = alerts;
        this.mongo = mongo;
    }

    public PageResult<Coin> list(Pageable page) {
        return PageResult.from(coins.findAll(page));
    }

    public Coin create(CoinInput input) {
        String symbol = normalize(input.symbol());
        try {
            return coins.insert(new Coin(symbol, input.name().strip(), symbol, input.category().strip()));
        } catch (DuplicateKeyException exception) {
            throw ApiException.conflict("Coin symbol already exists");
        }
    }

    public Coin get(String symbol) {
        return coins.findById(normalize(symbol)).orElseThrow(() -> ApiException.notFound("Coin not found"));
    }

    public Coin update(String symbol, CoinUpdate input) {
        Coin result = mongo.findAndModify(bySymbol(symbol),
                new Update().set("name", input.name().strip()).set("category", input.category().strip()),
                FindAndModifyOptions.options().returnNew(true), Coin.class);
        if (result == null) {
            throw ApiException.notFound("Coin not found");
        }
        return result;
    }

    public void delete(String symbol) {
        String coinId = normalize(symbol);
        if (holdings.existsByCoinId(coinId) || alerts.existsByCoinId(coinId)) {
            throw ApiException.conflict("Coin is referenced by a holding or alert");
        }
        if (mongo.remove(bySymbol(coinId), Coin.class).getDeletedCount() == 0) {
            throw ApiException.notFound("Coin not found");
        }
    }

    public PriceValue latest(String symbol) {
        return prices.findFirstByCoinIdOrderByDateDesc(get(symbol).id())
                .map(PriceValue::from)
                .orElseThrow(() -> ApiException.notFound("No price available for this coin"));
    }

    public PageResult<PriceValue> history(String symbol, LocalDate from, LocalDate to, Pageable page) {
        if (from.isAfter(to)) {
            throw ApiException.badRequest("from must be on or before to");
        }
        return PageResult.from(prices.findHistory(
                get(symbol).id(), from, to, page).map(PriceValue::from));
    }

    private Query bySymbol(String symbol) {
        return Query.query(Criteria.where("id").is(normalize(symbol)));
    }

    private String normalize(String symbol) {
        return symbol.toUpperCase(Locale.ROOT);
    }
}
