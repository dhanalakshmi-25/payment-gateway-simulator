package dev.dhanalakshmi.paymentgateway.connector.iso8583;

import dev.dhanalakshmi.paymentgateway.connector.spi.AcquirerConnector;
import dev.dhanalakshmi.paymentgateway.mockswitch.MockSwitchServer;
import org.jpos.iso.ISOException;
import org.jpos.iso.ISOPackager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class Iso8583CardConnectorIntegrationTest {

    private MockSwitchServer mockSwitch;
    private ISOPackager packager;
    private Iso8583ChannelPool pool;
    private Iso8583CardConnector connector;

    @BeforeEach
    void startSwitchAndPool() throws ISOException {
        mockSwitch = MockSwitchServer.startOnRandomPort();
        packager = MockSwitchServer.loadPackager();
        pool = new Iso8583ChannelPool("localhost", mockSwitch.port(), 4, packager);
        connector = new Iso8583CardConnector(pool, packager);
    }

    @AfterEach
    void stopSwitchAndPool() {
        pool.close();
        mockSwitch.stop();
    }

    @Test
    void approvesAnOrdinaryCardToken() {
        AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_abc123"));

        assertThat(result.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.APPROVED);
        assertThat(result.acquirerReference()).isNotBlank();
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
    void rejectsAnUnsupportedCurrencyWithoutTouchingTheSwitch() {
        AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                UUID.randomUUID(), new BigDecimal("500.00"), "USD", "tok_abc123"));

        assertThat(result.status()).isEqualTo(AcquirerConnector.AuthorizationStatus.FAILED);
        assertThat(result.declineReason()).contains("unsupported currency");
    }

    @Test
    void poolServesManyConcurrentAuthorizationsWithoutCrossTalk() throws InterruptedException {
        int requestCount = 50;
        ExecutorService executor = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger approved = new AtomicInteger();
        AtomicInteger notApproved = new AtomicInteger();

        for (int i = 0; i < requestCount; i++) {
            executor.submit(() -> {
                try {
                    start.await();
                    AcquirerConnector.AuthorizationResult result = connector.authorize(new AcquirerConnector.AuthorizationRequest(
                            UUID.randomUUID(), new BigDecimal("500.00"), "INR", "tok_abc123"));
                    if (result.status() == AcquirerConnector.AuthorizationStatus.APPROVED) {
                        approved.incrementAndGet();
                    } else {
                        notApproved.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        start.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(15, TimeUnit.SECONDS)).isTrue();

        assertThat(notApproved.get()).isZero();
        assertThat(approved.get()).isEqualTo(requestCount);
    }

    @Test
    void heartbeatEstablishesLivenessOnIdleChannelsWithoutAnyBusinessTraffic() throws InterruptedException {
        pool.startHeartbeat(Duration.ofMillis(100));

        Thread.sleep(400);

        List<SynchronousIso8583Channel> channels = pool.allChannels();
        boolean anyConnected = channels.stream().anyMatch(SynchronousIso8583Channel::isConnected);
        assertThat(anyConnected).isTrue();
    }
}
