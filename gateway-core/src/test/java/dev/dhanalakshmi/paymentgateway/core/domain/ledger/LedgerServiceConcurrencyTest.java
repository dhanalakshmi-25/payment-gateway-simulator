package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryLedgerRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerServiceConcurrencyTest {

    @Test
    void concurrentCapturesForTheSameMerchantNeverLoseAnEntry() throws InterruptedException {
        InMemoryLedgerRepository repository = new InMemoryLedgerRepository();
        LedgerService ledgerService = new LedgerService(repository);
        LedgerReconciliationService reconciliationService = new LedgerReconciliationService(repository);

        UUID merchantId = UUID.randomUUID();
        Money amountPerCapture = Money.of(new BigDecimal("10.00"), "INR");
        int captureCount = 200;
        int poolSize = 32;

        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger failures = new AtomicInteger();

        for (int i = 0; i < captureCount; i++) {
            executor.submit(() -> {
                try {
                    start.await();
                    ledgerService.postCapture(merchantId, UUID.randomUUID(), amountPerCapture);
                } catch (Exception e) {
                    failures.incrementAndGet();
                }
            });
        }

        start.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        assertThat(failures.get()).isZero();

        Money expectedMerchantBalance = Money.of(
                amountPerCapture.amount().multiply(BigDecimal.valueOf(captureCount)), "INR");
        assertThat(repository.balanceOf(LedgerAccountId.merchant(merchantId))).isEqualTo(expectedMerchantBalance);
        assertThat(repository.findAll()).hasSize(captureCount * 2);

        reconciliationService.verifyBalanced("INR");
    }
}
