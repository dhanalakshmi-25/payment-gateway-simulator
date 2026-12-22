package dev.dhanalakshmi.paymentgateway.core.domain.idempotency;

import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryIdempotencyKeyRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotencyGuardTest {

    private final InMemoryIdempotencyKeyRepository repository = new InMemoryIdempotencyKeyRepository();
    private final IdempotencyGuard guard = new IdempotencyGuard(repository);

    @Test
    void firstUseOfAKeyProceeds() {
        UUID candidateId = UUID.randomUUID();

        IdempotencyGuard.Decision decision = guard.claim("key-1", "hash-a", candidateId);

        assertThat(decision.outcome()).isEqualTo(IdempotencyGuard.Outcome.PROCEED);
        assertThat(decision.existingPaymentId()).isEqualTo(candidateId);
    }

    @Test
    void replayingTheSameKeyAndBodyReturnsTheOriginalPaymentId() {
        UUID firstAttemptId = UUID.randomUUID();
        guard.claim("key-1", "hash-a", firstAttemptId);

        IdempotencyGuard.Decision decision = guard.claim("key-1", "hash-a", UUID.randomUUID());

        assertThat(decision.outcome()).isEqualTo(IdempotencyGuard.Outcome.REPLAY);
        assertThat(decision.existingPaymentId()).isEqualTo(firstAttemptId);
    }

    @Test
    void reusingAKeyWithADifferentRequestBodyIsRejected() {
        guard.claim("key-1", "hash-a", UUID.randomUUID());

        assertThatThrownBy(() -> guard.claim("key-1", "hash-b", UUID.randomUUID()))
                .isInstanceOf(IdempotencyKeyConflictException.class);
    }

    @Test
    void concurrentFirstUseOfTheSameKeyNeverProceedsTwice() throws InterruptedException {
        int attempts = 100;
        ExecutorService executor = Executors.newFixedThreadPool(32);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger proceedCount = new AtomicInteger();

        for (int i = 0; i < attempts; i++) {
            executor.submit(() -> {
                try {
                    start.await();
                    IdempotencyGuard.Decision decision = guard.claim("race-key", "same-hash", UUID.randomUUID());
                    if (decision.outcome() == IdempotencyGuard.Outcome.PROCEED) {
                        proceedCount.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        start.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(proceedCount.get()).isEqualTo(1);
    }
}
