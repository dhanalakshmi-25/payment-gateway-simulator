package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import dev.dhanalakshmi.paymentgateway.core.infrastructure.memory.InMemoryLedgerRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LedgerServiceTest {

    private final InMemoryLedgerRepository repository = new InMemoryLedgerRepository();
    private final LedgerService ledgerService = new LedgerService(repository);

    @Test
    void postCaptureCreditsMerchantAndDebitsSuspense() {
        UUID merchantId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        Money amount = Money.of(new BigDecimal("1000.00"), "INR");

        ledgerService.postCapture(merchantId, paymentId, amount);

        assertThat(repository.balanceOf(LedgerAccountId.merchant(merchantId))).isEqualTo(amount);
        assertThat(repository.balanceOf(LedgerAccountId.platformSuspense()).amount())
                .isEqualByComparingTo(amount.amount().negate());
    }

    @Test
    void rejectsAnUnbalancedEntryGroup() {
        UUID paymentId = UUID.randomUUID();
        LedgerEntry onlyDebit = LedgerEntry.of(
                LedgerAccountId.platformSuspense(), paymentId, EntryDirection.DEBIT, Money.of(new BigDecimal("100.00"), "INR"));

        assertThatThrownBy(() -> ledgerService.post(List.of(onlyDebit))).isInstanceOf(UnbalancedLedgerEntryException.class);
    }
}
