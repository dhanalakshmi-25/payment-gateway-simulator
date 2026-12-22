package dev.dhanalakshmi.paymentgateway.connector.cardmock;

import dev.dhanalakshmi.paymentgateway.connector.cardmock.mockbank.MockBankServer;
import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RestCardConnectorIntegrationTest {

    private static MockBankServer mockBank;
    private static RestCardConnector connector;

    @BeforeAll
    static void startMockBank() {
        mockBank = MockBankServer.startOnRandomPort();
        connector = new RestCardConnector("http://localhost:" + mockBank.port());
    }

    @AfterAll
    static void stopMockBank() {
        mockBank.stop();
    }

    @Test
    void approvesAnOrdinaryCardToken() {
        AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_abc123"));

        assertThat(result.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.APPROVED);
        assertThat(result.acquirerReference()).startsWith("MOCKBANK-");
    }

    @Test
    void declinesATokenMarkedForDecline() {
        AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_decline_1"));

        assertThat(result.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.DECLINED);
        assertThat(result.declineReason()).isEqualTo("insufficient_funds");
    }

    @Test
    void failsForATokenMarkedForGatewayFailure() {
        AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_fail_1"));

        assertThat(result.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.FAILED);
    }

    @Test
    void returnsFailedRatherThanThrowingWhenTheBankIsUnreachable() {
        RestCardConnector unreachable = new RestCardConnector("http://localhost:1");

        AcquirerConnector.AuthorizationResult result = unreachable.authorize(new AcquirerConnector.AuthorizationRequest(
                UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_abc123"));

        assertThat(result.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.FAILED);
        assertThat(result.declineReason()).contains("unreachable");
    }
}
