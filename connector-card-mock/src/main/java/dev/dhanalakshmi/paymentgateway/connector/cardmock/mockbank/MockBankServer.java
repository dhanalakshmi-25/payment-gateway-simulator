package dev.dhanalakshmi.paymentgateway.connector.cardmock.mockbank;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.dhanalakshmi.paymentgateway.connector.cardmock.json.SimpleJson;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * Standalone bundled mock bank, speaking this repo's own authorize wire shape.
 * Decision is driven entirely by the card token prefix: {@code tok_decline*} always
 * declines, {@code tok_fail*} always simulates an issuer-unreachable failure, anything
 * else approves — same convention real test-mode gateways (Stripe, Razorpay) use.
 */
public class MockBankServer {

    private final HttpServer server;

    private MockBankServer(HttpServer server) {
        this.server = server;
    }

    public static MockBankServer startOnPort(int port) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
            server.setExecutor(Executors.newFixedThreadPool(4));
            server.createContext("/mock-bank/authorize", MockBankServer::handleAuthorize);
            server.start();
            return new MockBankServer(server);
        } catch (IOException e) {
            throw new IllegalStateException("failed to start mock bank server on port " + port, e);
        }
    }

    public static MockBankServer startOnRandomPort() {
        return startOnPort(0);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
    }

    private static void handleAuthorize(HttpExchange exchange) throws IOException {
        try {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> fields = SimpleJson.parseFlatObject(requestBody);
            String cardToken = fields.getOrDefault("cardToken", "");

            Map<String, Object> response;
            if (cardToken.startsWith("tok_decline")) {
                response = Map.of(
                        "status", "DECLINED",
                        "referenceId", "MOCKBANK-" + UUID.randomUUID(),
                        "responseCode", "51",
                        "declineReason", "insufficient_funds");
            } else if (cardToken.startsWith("tok_fail")) {
                response = Map.of(
                        "status", "FAILED",
                        "responseCode", "96",
                        "declineReason", "issuer_unreachable");
            } else {
                response = Map.of(
                        "status", "APPROVED",
                        "referenceId", "MOCKBANK-" + UUID.randomUUID(),
                        "responseCode", "00");
            }

            byte[] bytes = SimpleJson.toJson(response).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        } finally {
            exchange.close();
        }
    }
}
