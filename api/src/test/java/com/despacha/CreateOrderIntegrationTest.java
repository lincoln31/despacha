package com.despacha;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "despacha.api-key=test-key")
class CreateOrderIntegrationTest {

    private static final String PRODUCT = "0b6f7c2a-1d34-4f7e-8b2a-9c5d3e1f6a70";

    @LocalServerPort
    int port;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    JsonMapper json;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM outbox");
        jdbc.update("UPDATE products SET stock = 100");
    }

    private HttpRequest request(String key, String apiKey, int quantity) {
        var body = """
                {"customerEmail":"cliente@example.com","items":[{"productId":"%s","quantity":%d}]}"""
                .formatted(PRODUCT, quantity);
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/orders"))
                .header("Content-Type", "application/json")
                .header("X-API-Key", apiKey)
                .header("Idempotency-Key", key)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private HttpResponse<String> post(String key, int quantity) throws Exception {
        return http.send(request(key, "test-key", quantity), HttpResponse.BodyHandlers.ofString());
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void requiresApiKey() throws Exception {
        var response = http.send(request("k", "wrong", 1), HttpResponse.BodyHandlers.ofString());

        assertEquals(401, response.statusCode());
    }

    @Test
    void repeatedRequestCreatesOneOrder() throws Exception {
        var first = post("same-key", 2);
        var second = post("same-key", 2);

        assertEquals(201, first.statusCode());
        assertEquals(200, second.statusCode());
        assertEquals(json.readTree(first.body()), json.readTree(second.body()));
        assertEquals(422, post("same-key", 3).statusCode());
        assertEquals(1, count("SELECT count(*) FROM orders"));
        assertEquals(98, count("SELECT stock FROM products WHERE id = '" + PRODUCT + "'"));
    }

    private HttpResponse<String> get(String id, String apiKey) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/orders/" + id))
                .header("X-API-Key", apiKey)
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void returnsTheStoredOrder() throws Exception {
        var created = json.readTree(post("read", 2).body());

        var response = get(created.get("id").asString(), "test-key");

        assertEquals(200, response.statusCode());
        var order = json.readTree(response.body());
        assertEquals(created.get("total"), order.get("total"));
        assertEquals(created.get("createdAt"), order.get("createdAt"));
        assertEquals("cliente@example.com", order.get("customerEmail").asString());
        assertEquals(2, order.get("items").get(0).get("quantity").asInt());
    }

    @Test
    void rejectsUnknownInvalidAndUnauthorizedReads() throws Exception {
        var unknown = UUID.randomUUID().toString();

        assertEquals(404, get(unknown, "test-key").statusCode());
        assertEquals(400, get("no-es-uuid", "test-key").statusCode());
        assertEquals(401, get(unknown, "wrong").statusCode());
    }

    @Test
    void listsProductsWithTheirCurrentStock() throws Exception {
        post("list", 2);
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/products"))
                .header("X-API-Key", "test-key")
                .build();

        var response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        var products = json.readTree(response.body());
        assertEquals(2, products.size());
        assertEquals("DEMO-001", products.get(0).get("sku").asString());
        assertEquals(98, products.get(0).get("stock").asInt());
        assertEquals(100, products.get(1).get("stock").asInt());
    }

    private HttpResponse<String> list(String query) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/orders" + query))
                .header("X-API-Key", "test-key")
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void listsOrdersByPageFromNewestToOldest() throws Exception {
        var first = json.readTree(post("p1", 1).body()).get("id").asString();
        var second = json.readTree(post("p2", 2).body()).get("id").asString();
        var third = json.readTree(post("p3", 3).body()).get("id").asString();

        var page0 = json.readTree(list("?size=2").body());
        var page1 = json.readTree(list("?size=2&page=1").body());

        assertEquals(3, page0.get("total").asInt());
        assertEquals(2, page0.get("items").size());
        assertEquals(third, page0.get("items").get(0).get("id").asString());
        assertEquals(second, page0.get("items").get(1).get("id").asString());
        assertEquals(1, page1.get("items").size());
        assertEquals(first, page1.get("items").get(0).get("id").asString());
        assertEquals(1, page1.get("items").get(0).get("items").size());
    }

    @Test
    void filtersOrdersByStatus() throws Exception {
        var id = json.readTree(post("s1", 1).body()).get("id").asString();
        post("s2", 1);
        jdbc.update("UPDATE orders SET status = 'CONFIRMED' WHERE id = ?::uuid", id);

        var confirmed = json.readTree(list("?status=CONFIRMED").body());

        assertEquals(1, confirmed.get("total").asInt());
        assertEquals(id, confirmed.get("items").get(0).get("id").asString());
        assertEquals(2, json.readTree(list("").body()).get("total").asInt());
    }

    @Test
    void rejectsInvalidListParameters() throws Exception {
        for (var query : List.of("?status=OTRO", "?page=-1", "?size=0", "?size=101", "?page=abc")) {
            assertEquals(400, list(query).statusCode(), query);
        }
    }

    @Test
    void onlyOneBuyerGetsTheLastUnit() {
        jdbc.update("UPDATE products SET stock = 1");

        List<CompletableFuture<Integer>> calls = List.of("a", "b").stream()
                .map(key -> http.sendAsync(
                                request(key + UUID.randomUUID(), "test-key", 1),
                                HttpResponse.BodyHandlers.ofString())
                        .thenApply(HttpResponse::statusCode))
                .toList();
        var statuses = calls.stream().map(CompletableFuture::join).sorted().toList();

        assertEquals(List.of(201, 409), statuses);
        assertEquals(1, count("SELECT count(*) FROM outbox"));
    }

    @Test
    void storedEventMatchesTheContract() throws Exception {
        post("contract", 2);

        var payload = jdbc.queryForObject("SELECT payload::text FROM outbox", String.class);
        assertEquals(List.of(), Contracts.errors("order.created", payload));

        var stored = json.readTree(payload);
        var example = json.readTree(
                Files.readString(Path.of("../contracts/examples/order.created.json")));

        assertEquals(fields(example), fields(stored));
        assertEquals(fields(example.get("data")), fields(stored.get("data")));
        assertEquals(fields(example.get("data").get("items").get(0)),
                fields(stored.get("data").get("items").get(0)));
    }

    private static List<String> fields(JsonNode node) {
        return node.propertyNames().stream().sorted().toList();
    }
}
