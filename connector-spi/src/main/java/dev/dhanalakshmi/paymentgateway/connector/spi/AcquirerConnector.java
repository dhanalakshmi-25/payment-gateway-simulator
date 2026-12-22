package dev.dhanalakshmi.paymentgateway.connector.spi;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Contract every acquirer-side connector implements, independent of transport.
 * {@code connector-card-mock} talks REST; {@code connector-iso8583} talks jPOS.
 * Both return the same {@link AuthorizationResult} shape so {@code gateway-core}
 * never has to know which wire protocol settled a payment.
 */
public interface AcquirerConnector {

    String id();

    AuthorizationResult authorize(AuthorizationRequest request);

    record AuthorizationRequest(
            UUID paymentId,
            BigDecimal amount,
            String currency,
            String cardToken) {
    }

    record AuthorizationResult(
            AuthorizationStatus status,
            String acquirerReference,
            String responseCode,
            String declineReason) {
    }

    enum AuthorizationStatus {
        APPROVED,
        DECLINED,
        FAILED
    }
}
