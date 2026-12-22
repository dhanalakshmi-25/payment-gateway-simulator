package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import dev.dhanalakshmi.paymentgateway.tokenization.crypto.PayloadCipher;
import dev.dhanalakshmi.paymentgateway.tokenization.infrastructure.InMemoryCardTokenRepository;
import dev.dhanalakshmi.paymentgateway.tokenization.infrastructure.StaticBinLookup;
import org.junit.jupiter.api.Test;

import java.time.Year;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class CardTokenizationServiceConcurrencyTest {

    @Test
    void concurrentDetokenizeAttemptsOnTheSameTokenOnlyEverSucceedOnce() throws InterruptedException {
        CardTokenizationService service = new CardTokenizationService(
                new StaticBinLookup(), new PayloadCipher(PayloadCipher.generateKey()), new InMemoryCardTokenRepository());

        CardTokenizationService.TokenizationResult result = service.tokenize(
                new CardDetails("4111111111111111", 12, Year.now().getValue() + 2, "123"));
        UUID tokenId = result.tokenId();

        int attempts = 100;
        ExecutorService executor = Executors.newFixedThreadPool(32);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejections = new AtomicInteger();

        for (int i = 0; i < attempts; i++) {
            executor.submit(() -> {
                try {
                    start.await();
                    service.detokenize(tokenId);
                    successes.incrementAndGet();
                } catch (CardTokenInvalidException e) {
                    rejections.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        start.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(rejections.get()).isEqualTo(attempts - 1);
    }
}
