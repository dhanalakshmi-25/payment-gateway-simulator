package dev.dhanalakshmi.paymentgateway.connector.iso8583;

import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;
import dev.dhanalakshmi.paymentgateway.mockswitch.MockSwitchServer;
import org.jpos.iso.ISOPackager;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class Iso8583ReconnectAfterSwitchRestartTest {

    @Test
    void aRealPaymentSucceedsAfterTheSwitchDropsAndComesBackOnTheSamePort() throws Exception {
        MockSwitchServer firstSwitch = MockSwitchServer.startOnRandomPort();
        int port = firstSwitch.port();
        ISOPackager packager = MockSwitchServer.loadPackager();

        try (Iso8583ChannelPool pool = new Iso8583ChannelPool("localhost", port, 2, packager)) {
            Iso8583CardConnector connector = new Iso8583CardConnector(pool, packager);

            AcquirerConnector.AuthorizationResult firstResult = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                    UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_abc123"));
            assertThat(firstResult.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.APPROVED);

            firstSwitch.stop();
            MockSwitchServer secondSwitch = MockSwitchServer.startOnPort(port);
            try {
                AcquirerConnector.AuthorizationResult secondResult = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                        UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_abc123"));

                assertThat(secondResult.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.APPROVED);
            } finally {
                secondSwitch.stop();
            }
        }
    }
}
