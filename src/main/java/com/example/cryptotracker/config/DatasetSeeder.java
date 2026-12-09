package com.example.cryptotracker.config;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.example.cryptotracker.model.Coin;
import com.example.cryptotracker.model.Price;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

@Component
public class DatasetSeeder implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(DatasetSeeder.class);

    private final MongoTemplate mongo;
    private final ObjectMapper mapper;

    public DatasetSeeder(MongoTemplate mongo, ObjectMapper mapper) {
        this.mongo = mongo;
        this.mapper = mapper;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (mongo.exists(new Query(), Price.class)) {
            return;
        }

        Dataset dataset;
        try (InputStream file = new ClassPathResource("crypto_prices.json").getInputStream()) {
            dataset = mapper.readValue(file, Dataset.class);
        }
        for (Coin coin : dataset.coins()) {
            mongo.upsert(Query.query(Criteria.where("id").is(coin.id())),
                    new Update().setOnInsert("name", coin.name()).setOnInsert("symbol", coin.symbol())
                            .setOnInsert("category", coin.category()), Coin.class);
        }
        List<Price> prices = dataset.prices().stream()
                .map(row -> new Price(row.coinId() + "-" + row.date(), row.coinId(), row.price(), row.date()))
                .toList();
        mongo.insert(prices, Price.class);
        LOG.info("Seeded {} sample prices across {} coins", prices.size(), dataset.coins().size());
    }

    record Dataset(List<Coin> coins, List<PriceRow> prices) {}
    record PriceRow(String coinId, LocalDate date, BigDecimal price) {}
}
