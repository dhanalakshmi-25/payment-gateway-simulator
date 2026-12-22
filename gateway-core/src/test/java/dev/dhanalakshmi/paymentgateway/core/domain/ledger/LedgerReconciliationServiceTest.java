package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryLedgerRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LedgerReconciliationServiceTest {

    @Test
    void passesWhenEveryEntryGroupWasBalancedOnPosting() {
        InMemoryLedgerRepository repository = new InMemoryLedgerRepository();
        LedgerService ledgerService = new LedgerService(repository);
        LedgerReconciliationService reconciliationService = new LedgerReconciliationService(repository);

        ledgerService.postCapture(UUID.randomUUID(), UUID.randomUUID(), Money.of(new BigDecimal("500.00"), "INR"));
        ledgerService.postCapture(UUID.randomUUID(), UUID.randomUUID(), Money.of(new BigDecimal("750.00"), "INR"));

        assertThatCode(() -> reconciliationService.verifyBalanced("INR")).doesNotThrowAnyException();
    }

    @Test
    void failsWhenAnEntryWasWrittenDirectlyBypassingLedgerService() {
        InMemoryLedgerRepository repository = new InMemoryLedgerRepository();
        LedgerReconciliationService reconciliationService = new LedgerReconciliationService(repository);

        repository.postAll(List.of(LedgerEntry.of(
                LedgerAccountId.platformSuspense(), UUID.randomUUID(), EntryDirection.DEBIT, Money.of(new BigDecimal("100.00"), "INR"))));

        assertThatThrownBy(() -> reconciliationService.verifyBalanced("INR")).isInstanceOf(LedgerImbalanceException.class);
    }
}
