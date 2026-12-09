package com.example.cryptotracker;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@EnabledIfEnvironmentVariable(named = "MONGO_TEST_URI", matches = ".+")
class TrackerIntegrationTest {
    private static final String DB_NAME = "crypto_tracker_test_" + UUID.randomUUID().toString().replace("-", "");
    private static final String PASSWORD = "sample-password-17";

    @DynamicPropertySource
    static void configureMongo(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> System.getenv("MONGO_TEST_URI"));
        registry.add("spring.data.mongodb.database", () -> DB_NAME);
    }

    @Autowired TestRestTemplate http;
    @Autowired MongoTemplate mongo;

    @BeforeEach
    void clearAccountsAndPositions() {
        assertThat(mongo.getDb().getName()).isEqualTo(DB_NAME);
        for (String collection : new String[]{"users", "holdings", "alerts"}) {
            mongo.getCollection(collection).deleteMany(new org.bson.Document());
        }
    }

    @AfterAll
    void dropTestDatabase() {
        if (DB_NAME.equals(mongo.getDb().getName())) {
            mongo.getDb().drop();
        }
    }

    @Test
    void seedsHistoricalPricesAndSupportsInclusiveDatesAndPagination() {
        TestRestTemplate client = register("prices").client();
        assertThat(mongo.getCollection("price_history").countDocuments()).isEqualTo(225);
        assertThat(mongo.getCollection("price_history").listIndexes()
                .map(index -> index.getString("name"))).contains("price_coin_date");
        assertThat(get(client, "/actuator/health").path("status").asText()).isEqualTo("UP");
        JsonNode latest = get(client, "/prices/btc/latest");
        amount(latest, "price", "62000");
        assertThat(latest.path("date").asText()).isEqualTo("2026-11-30");

        JsonNode history = get(client, "/prices/BTC?from=2026-11-28&to=2026-11-30&size=2");
        assertThat(history.path("totalItems").asInt()).isEqualTo(3);
        assertThat(history.path("items").get(0).path("date").asText()).isEqualTo("2026-11-30");
        assertThat(get(client, "/prices/BTC?from=2026-11-28&to=2026-11-30&size=2&page=1")
                .path("items").get(0).path("date").asText()).isEqualTo("2026-11-28");
        expect(call(client, HttpMethod.GET, "/prices/BTC?from=2026-11-30&to=2026-11-28", null),
                HttpStatus.BAD_REQUEST);
        expect(call(client, HttpMethod.GET, "/prices/BTC?from=bad&to=2026-11-28", null),
                HttpStatus.BAD_REQUEST);
        expect(call(client, HttpMethod.GET, "/coins?size=101", null), HttpStatus.BAD_REQUEST);
    }

    @Test
    void authenticatesAndProtectsProfilesAndCascadesDeletion() {
        Session owner = register("alice");
        Session other = register("bob");
        String profile = "/users/" + owner.id();
        expect(call(http, HttpMethod.GET, profile, null), HttpStatus.UNAUTHORIZED);
        expect(call(http.withBasicAuth(owner.email(), "wrong"), HttpMethod.POST, "/users/login", null),
                HttpStatus.UNAUTHORIZED);
        expect(call(other.client(), HttpMethod.GET, profile, null), HttpStatus.NOT_FOUND);
        assertThat(get(owner.client(), profile).path("email").asText()).isEqualTo(owner.email());
        expect(call(http, HttpMethod.POST, "/users/register",
                Map.of("name", "Duplicate", "email", "ALICE@EXAMPLE.COM", "password", PASSWORD)), HttpStatus.CONFLICT);
        String hash = mongo.getCollection("users").find(new org.bson.Document("_id", owner.id()))
                .first().getString("password");
        assertThat(hash).startsWith("$2").isNotEqualTo(PASSWORD);

        expect(call(owner.client(), HttpMethod.PUT, profile, Map.of("email", other.email())), HttpStatus.CONFLICT);
        JsonNode renamed = expect(call(owner.client(), HttpMethod.PUT, profile,
                Map.of("name", "Alice Updated", "email", "alice.new@example.com")), HttpStatus.OK);
        assertThat(renamed.path("name").asText()).isEqualTo("Alice Updated");

        TestRestTemplate updatedClient = http.withBasicAuth("alice.new@example.com", PASSWORD);
        expect(call(owner.client(), HttpMethod.POST, "/users/login", null), HttpStatus.UNAUTHORIZED);
        createHolding(updatedClient, owner.id(), "BTC", "1", "45000");
        createAlert(updatedClient, "BTC", "60000", "ABOVE");
        expect(call(updatedClient, HttpMethod.DELETE, profile, null), HttpStatus.NO_CONTENT);
        expect(call(updatedClient, HttpMethod.GET, profile, null), HttpStatus.UNAUTHORIZED);
        assertThat(mongo.getCollection("holdings").countDocuments(new org.bson.Document("userId", owner.id()))).isZero();
        assertThat(mongo.getCollection("alerts").countDocuments(new org.bson.Document("userId", owner.id()))).isZero();
    }

    @Test
    void valuesHoldingsAndAggregatesOnlyPricedPositions() {
        Session user = register("valuations");
        String holdings = "/users/" + user.id() + "/holdings";
        String summary = "/users/" + user.id() + "/portfolio/summary";
        assertThat(get(user.client(), summary).path("holdingCount").asInt()).isZero();

        JsonNode btc = createHolding(user.client(), user.id(), "btc", "0.5", "45000");
        String btcPath = "/holdings/" + btc.path("id").asText();
        amount(btc, "gainLoss", "8500");
        amount(btc, "gainLossPercent", "37.7778");
        amount(get(user.client(), btcPath), "currentValue", "31000");
        createHolding(user.client(), user.id(), "ETH", "2", "4000");
        expect(call(user.client(), HttpMethod.POST, "/coins",
                Map.of("symbol", "TST", "name", "Unpriced Token", "category", "Test")), HttpStatus.CREATED);
        try {
            assertThat(createHolding(user.client(), user.id(), "TST", "1", "10")
                    .path("gainLoss").isNull()).isTrue();

            JsonNode portfolio = get(user.client(), summary);
            assertThat(portfolio.path("holdingCount").asInt()).isEqualTo(3);
            assertThat(portfolio.path("unpricedHoldingCount").asInt()).isEqualTo(1);
            amount(portfolio, "totalInvested", "30510");
            amount(portfolio, "pricedInvested", "30500");
            amount(portfolio, "currentValue", "37500");
            amount(portfolio, "gainLoss", "7000");
            amount(portfolio, "gainLossPercent", "22.9508");
            assertThat(get(user.client(), holdings + "?minQuantity=1").path("totalItems").asInt()).isEqualTo(1);
            assertThat(get(user.client(), holdings + "?size=1").path("totalPages").asInt()).isEqualTo(3);

            JsonNode updated = expect(call(user.client(), HttpMethod.PUT, btcPath,
                    Map.of("quantity", new BigDecimal("0.25"))), HttpStatus.OK);
            amount(updated, "buyPrice", "45000");
            amount(updated, "gainLoss", "4250");
            expect(call(user.client(), HttpMethod.PUT, btcPath, Map.of("quantity", 0)), HttpStatus.BAD_REQUEST);
            expect(call(user.client(), HttpMethod.PUT, btcPath, Map.of()), HttpStatus.BAD_REQUEST);
            expect(call(user.client(), HttpMethod.PUT, btcPath, Map.of("buyPrice", -1)), HttpStatus.BAD_REQUEST);
            Session stranger = register("stranger");
            expect(call(stranger.client(), HttpMethod.GET, btcPath, null), HttpStatus.NOT_FOUND);
            expect(call(stranger.client(), HttpMethod.DELETE, btcPath, null), HttpStatus.NOT_FOUND);
            expect(call(stranger.client(), HttpMethod.GET, summary, null), HttpStatus.NOT_FOUND);
            expect(call(user.client(), HttpMethod.DELETE, btcPath, null), HttpStatus.NO_CONTENT);
            expect(call(user.client(), HttpMethod.GET, btcPath, null), HttpStatus.NOT_FOUND);
        } finally {
            mongo.getCollection("holdings").deleteMany(new org.bson.Document("coinId", "TST"));
            expect(call(user.client(), HttpMethod.DELETE, "/coins/TST", null), HttpStatus.NO_CONTENT);
        }
    }

    @Test
    void supportsCoinCrudAndPreventsDeletingReferencedCoins() {
        Session user = register("coins");
        Map<String, String> input = Map.of("symbol", "demo", "name", "Demo Coin", "category", "Test");
        expect(call(user.client(), HttpMethod.POST, "/coins", input), HttpStatus.CREATED);
        try {
            expect(call(user.client(), HttpMethod.POST, "/coins", input), HttpStatus.CONFLICT);
            assertThat(get(user.client(), "/coins/demo").path("symbol").asText()).isEqualTo("DEMO");
            JsonNode changed = expect(call(user.client(), HttpMethod.PUT, "/coins/demo",
                    Map.of("name", "Demo Updated", "category", "Token")), HttpStatus.OK);
            assertThat(changed.path("name").asText()).isEqualTo("Demo Updated");
            expect(call(user.client(), HttpMethod.GET, "/prices/DEMO/latest", null), HttpStatus.NOT_FOUND);
            assertThat(get(user.client(), "/coins?size=4").path("totalItems").asInt()).isEqualTo(6);
            createHolding(user.client(), user.id(), "demo", "1", "10");
            expect(call(user.client(), HttpMethod.DELETE, "/coins/DEMO", null), HttpStatus.CONFLICT);
        } finally {
            mongo.getCollection("holdings").deleteMany(new org.bson.Document("coinId", "DEMO"));
            expect(call(user.client(), HttpMethod.DELETE, "/coins/demo", null), HttpStatus.NO_CONTENT);
        }
        expect(call(user.client(), HttpMethod.GET, "/coins/demo", null), HttpStatus.NOT_FOUND);
    }

    @Test
    void triggersOnlyMatchingAlertsAndKeepsConcurrentChecksIdempotent() {
        Session user = register("alerts");
        Session other = register("other");
        JsonNode above = createAlert(user.client(), "BTC", "60000", "ABOVE");
        JsonNode equal = createAlert(user.client(), "BTC", "62000", "BELOW");
        String abovePath = "/alerts/" + above.path("id").asText();
        String equalPath = "/alerts/" + equal.path("id").asText();

        assertThat(get(user.client(), "/alerts").path("totalItems").asInt()).isEqualTo(2);
        assertThat(get(other.client(), "/alerts").path("totalItems").asInt()).isZero();
        expect(call(other.client(), HttpMethod.GET, abovePath, null), HttpStatus.NOT_FOUND);
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> check(user.client()));
        CompletableFuture<Integer> second = CompletableFuture.supplyAsync(() -> check(other.client()));
        assertThat(first.join() + second.join()).isEqualTo(1);

        JsonNode triggered = get(user.client(), abovePath);
        assertThat(triggered.path("status").asText()).isEqualTo("TRIGGERED");
        assertThat(triggered.path("triggeredAt").isTextual()).isTrue();
        assertThat(get(user.client(), equalPath).path("status").asText()).isEqualTo("ACTIVE");
        assertThat(check(user.client())).isZero();

        JsonNode edited = expect(call(user.client(), HttpMethod.PUT, abovePath,
                alertBody("BTC", "63000", "BELOW")), HttpStatus.OK);
        assertThat(edited.path("status").asText()).isEqualTo("ACTIVE");
        assertThat(edited.path("triggeredAt").isNull()).isTrue();
        assertThat(check(user.client())).isEqualTo(1);
        expect(call(user.client(), HttpMethod.DELETE, abovePath, null), HttpStatus.NO_CONTENT);
        expect(call(user.client(), HttpMethod.GET, abovePath, null), HttpStatus.NOT_FOUND);
    }

    private Session register(String name) {
        String email = name + "@example.com";
        JsonNode profile = expect(call(http, HttpMethod.POST, "/users/register",
                Map.of("name", name, "email", email, "password", PASSWORD)), HttpStatus.CREATED);
        assertThat(profile.has("password")).isFalse();
        TestRestTemplate client = http.withBasicAuth(email, PASSWORD);
        assertThat(expect(call(client, HttpMethod.POST, "/users/login", null), HttpStatus.OK))
                .isEqualTo(profile);
        return new Session(profile.path("id").asText(), email, client);
    }

    private JsonNode createHolding(TestRestTemplate client, String userId, String coinId, String quantity, String price) {
        return expect(call(client, HttpMethod.POST, "/users/" + userId + "/holdings",
                Map.of("coinId", coinId, "quantity", new BigDecimal(quantity), "buyPrice", new BigDecimal(price),
                       "buyDate", "2026-02-01")), HttpStatus.CREATED);
    }

    private JsonNode createAlert(TestRestTemplate client, String coin, String price, String condition) {
        return expect(call(client, HttpMethod.POST, "/alerts", alertBody(coin, price, condition)), HttpStatus.CREATED);
    }

    private Map<String, Object> alertBody(String coin, String price, String condition) {
        return Map.of("coinId", coin, "targetPrice", new BigDecimal(price), "condition", condition);
    }

    private int check(TestRestTemplate client) {
        return expect(call(client, HttpMethod.POST, "/alerts/check", null), HttpStatus.OK).path("triggered").asInt();
    }

    private JsonNode get(TestRestTemplate client, String path) {
        return expect(call(client, HttpMethod.GET, path, null), HttpStatus.OK);
    }

    private ResponseEntity<JsonNode> call(TestRestTemplate client, HttpMethod method, String path, Object data) {
        return client.exchange(path, method, new HttpEntity<>(data), JsonNode.class);
    }

    private JsonNode expect(ResponseEntity<JsonNode> response, HttpStatus status) {
        assertThat(response.getStatusCode()).as("HTTP response body: %s", response.getBody()).isEqualTo(status);
        return response.getBody();
    }

    private void amount(JsonNode result, String field, String expected) {
        assertThat(result.path(field).isNumber()).as(field).isTrue();
        assertThat(result.path(field).decimalValue()).as(field).isEqualByComparingTo(expected);
    }

    private record Session(String id, String email, TestRestTemplate client) {}
}
