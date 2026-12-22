package dev.dhanalakshmi.paymentgateway.connector.cardmock;

import dev.dhanalakshmi.paymentgateway.connector.cardmock.json.SimpleJson;
import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

public class RestCardConnector implements AcquirerConnector {

    private final String baseUrl;
    private final HttpClient httpClient;

    public RestCardConnector(String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public String id() {
        return "card-mock-rest";
    }

    @Override
    public AuthorizationResult authorize(AuthorizationRequest request) {
        String body = SimpleJson.toJson(Map.of(
                "paymentId", request.paymentId().toString(),
                "amount", request.amount().toPlainString(),
                "currency", request.currency(),
                "cardToken", request.cardToken()));

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/mock-bank/authorize"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            return toResult(SimpleJson.parseFlatObject(response.body()));
        } catch (IOException e) {
            return new AuthorizationResult(AuthorizationStatus.FAILED, null, null, "mock bank unreachable: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new AuthorizationResult(AuthorizationStatus.FAILED, null, null, "interrupted while calling mock bank");
        }
    }

    private AuthorizationResult toResult(Map<String, String> fields) {
        String status = fields.get("status");
        if (status == null) {
            return new AuthorizationResult(AuthorizationStatus.FAILED, null, null, "mock bank returned an unparseable response");
        }
        return switch (status) {
            case "APPROVED" ->
                    new AuthorizationResult(AuthorizationStatus.APPROVED, fields.get("referenceId"), fields.get("responseCode"), null);
            case "DECLINED" ->
                    new AuthorizationResult(AuthorizationStatus.DECLINED, fields.get("referenceId"), fields.get("responseCode"), fields.get("declineReason"));
            default ->
                    new AuthorizationResult(AuthorizationStatus.FAILED, fields.get("referenceId"), fields.get("responseCode"), fields.get("declineReason"));
        };
    }
}
